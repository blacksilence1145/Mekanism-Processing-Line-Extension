package com.mppl.recipe.async;

import com.mppl.MPPLConfig;
import com.mppl.MPPLMod;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 化学品异步处理工厂的运行时计划/变体缓存。
 *
 * <p>服务器和客户端各自从自己的 RecipeManager 重建；缓存是不可变快照。目标选择界面使用
 * {@link AsyncVariant}（目标 + 停点组），机器执行时再从所选变体内部选一个可执行子方案。</p>
 */
public final class AsyncPlanCache {

    /** 最多对多少种中间体枚举全部停点子集；超过时只生成单停点和完整展开。 */
    private static final int MAX_STOP_ENUMERATION_INTERMEDIATES = 8;

    private record Snapshot(List<Chemical> targets,
                            Map<Chemical, List<AsyncPlan>> plansByTarget,
                            Map<String, AsyncPlan> plansById,
                            Set<Chemical> leafChemicals,
                            List<AsyncPlan> allPlans,
                            List<AsyncVariant> allVariants,
                            Map<String, AsyncVariant> variantsById,
                            Map<Chemical, List<AsyncVariant>> variantsByTarget,
                            int recipeCount, int skippedRecipes) {
    }

    private static final class StopGroup {
        final LinkedHashSet<Chemical> stops = new LinkedHashSet<>();
        final LinkedHashMap<String, AsyncPlan> plans = new LinkedHashMap<>();
    }

    private static final Snapshot EMPTY = new Snapshot(List.of(), Map.of(), Map.of(), Set.of(),
            List.of(), List.of(), Map.of(), Map.of(), 0, 0);

    private static volatile Snapshot snapshot = EMPTY;

    private AsyncPlanCache() {
    }

    public static void rebuild(RecipeManager manager) {
        if (manager == null) {
            snapshot = EMPTY;
            return;
        }
        try {
            ChemicalInfusingGraph graph = ChemicalInfusingGraph.from(manager);
            int maxInputChemicals = Math.min(MPPLConfig.CHEMICAL_ASYNC_MAX_INPUT_CHEMICALS.get(),
                    AsyncProcessingConstants.INPUT_TANKS);
            ChemicalInfusingGraph.Limits limits = new ChemicalInfusingGraph.Limits(
                    MPPLConfig.CHEMICAL_ASYNC_MAX_DEPTH.get(),
                    MPPLConfig.CHEMICAL_ASYNC_MAX_NODES_PER_PLAN.get(),
                    maxInputChemicals,
                    MPPLConfig.CHEMICAL_ASYNC_MAX_OPS_PER_BATCH.get(),
                    MPPLConfig.CHEMICAL_ASYNC_VARIANT_LIMIT.get());

            List<Chemical> targets = new ArrayList<>(graph.targets());
            targets.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));

            Map<Chemical, List<AsyncPlan>> plansByTarget = new LinkedHashMap<>();
            Map<Chemical, List<AsyncVariant>> variantsByTarget = new LinkedHashMap<>();
            List<AsyncVariant> allVariants = new ArrayList<>();
            List<AsyncPlan> allPlans = new ArrayList<>();
            Map<String, AsyncPlan> plansById = new LinkedHashMap<>();
            Map<String, AsyncVariant> variantsById = new LinkedHashMap<>();
            Set<Chemical> leafChemicals = new LinkedHashSet<>();

            for (Chemical target : targets) {
                List<AsyncVariant> variants;
                try {
                    variants = buildVariants(graph, target, limits);
                } catch (RuntimeException error) {
                    MPPLMod.LOGGER.warn("[mppl] async variant generation failed for {}: {}",
                            ChemicalInfusingGraph.chemicalId(target), error.toString());
                    continue;
                }
                if (variants.isEmpty()) {
                    continue;
                }
                variantsByTarget.put(target, List.copyOf(variants));
                for (AsyncVariant variant : variants) {
                    allVariants.add(variant);
                    variantsById.putIfAbsent(variant.variantId(), variant);
                    leafChemicals.addAll(variant.inputChemicals());
                    for (AsyncPlan plan : variant.plans()) {
                        plansById.putIfAbsent(plan.planId(), plan);
                        allPlans.add(plan);
                    }
                }
                List<AsyncPlan> targetPlans = new ArrayList<>();
                for (AsyncVariant variant : variants) {
                    targetPlans.addAll(variant.plans());
                }
                plansByTarget.put(target, List.copyOf(targetPlans));
            }

            snapshot = new Snapshot(
                    List.copyOf(variantsByTarget.keySet()),
                    Collections.unmodifiableMap(new LinkedHashMap<>(plansByTarget)),
                    Collections.unmodifiableMap(plansById),
                    Collections.unmodifiableSet(new LinkedHashSet<>(leafChemicals)),
                    List.copyOf(allPlans),
                    List.copyOf(allVariants),
                    Collections.unmodifiableMap(new LinkedHashMap<>(variantsById)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(variantsByTarget)),
                    graph.recipeCount(),
                    graph.skippedRecipeCount());
            MPPLMod.LOGGER.info(
                    "[mppl] chemical async graph: recipes={} targets={} variants={} plans={} leafChemicals={} skippedRecipes={}",
                    graph.recipeCount(), variantsByTarget.size(), allVariants.size(), allPlans.size(),
                    leafChemicals.size(), graph.skippedRecipeCount());
        } catch (Throwable error) {
            snapshot = EMPTY;
            MPPLMod.LOGGER.error("[mppl] chemical async graph rebuild failed: {}", error.toString(), error);
        }
    }

    private static List<AsyncVariant> buildVariants(ChemicalInfusingGraph graph, Chemical target,
                                                    ChemicalInfusingGraph.Limits limits) {
        List<AsyncPlan> fullPlans = graph.plansFor(target, limits, Set.of());
        if (fullPlans.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Chemical> intermediateSet = new LinkedHashSet<>();
        for (AsyncPlan plan : fullPlans) {
            intermediateSet.addAll(plan.intermediateChemicals());
        }
        List<Chemical> intermediates = new ArrayList<>(intermediateSet);
        intermediates.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));

        List<List<Chemical>> stopSets = new ArrayList<>();
        stopSets.add(List.of());
        if (!intermediates.isEmpty()) {
            if (intermediates.size() <= MAX_STOP_ENUMERATION_INTERMEDIATES) {
                int count = intermediates.size();
                int limit = 1 << count;
                for (int mask = 1; mask < limit; mask++) {
                    List<Chemical> stops = new ArrayList<>();
                    for (int i = 0; i < count; i++) {
                        if ((mask & (1 << i)) != 0) {
                            stops.add(intermediates.get(i));
                        }
                    }
                    stopSets.add(stops);
                }
            } else {
                for (Chemical intermediate : intermediates) {
                    stopSets.add(List.of(intermediate));
                }
            }
        }

        Map<String, StopGroup> groups = new LinkedHashMap<>();
        for (List<Chemical> stops : stopSets) {
            Set<Chemical> stopSet = Set.copyOf(stops);
            List<AsyncPlan> plans;
            try {
                plans = graph.plansFor(target, limits, stopSet);
            } catch (RuntimeException error) {
                MPPLMod.LOGGER.warn("[mppl] async plan generation failed for {} stops={}: {}",
                        ChemicalInfusingGraph.chemicalId(target), stopSet.size(), error.toString());
                continue;
            }
            for (AsyncPlan plan : plans) {
                LinkedHashSet<Chemical> effectiveStops = new LinkedHashSet<>(stops);
                effectiveStops.retainAll(plan.leafChemicals());
                String key = stopKey(effectiveStops);
                StopGroup group = groups.computeIfAbsent(key, ignored -> new StopGroup());
                if (group.plans.isEmpty()) {
                    group.stops.addAll(effectiveStops);
                }
                group.plans.putIfAbsent(plan.planId(), plan);
            }
        }

        List<AsyncVariant> variants = new ArrayList<>();
        for (StopGroup group : groups.values()) {
            if (group.plans.isEmpty()) {
                continue;
            }
            List<Chemical> stops = new ArrayList<>(group.stops);
            stops.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
            AsyncVariant variant = new AsyncVariant(ChemicalInfusingGraph.chemicalId(target),
                    target, stops, new ArrayList<>(group.plans.values()));
            if (variant.inputChemicals().size() > limits.maxInputChemicals()
                    || variant.intermediateChemicals().size() > AsyncProcessingConstants.INTERMEDIATE_TANKS) {
                continue;
            }
            variants.add(variant);
        }
        variants.sort(Comparator.comparing((AsyncVariant variant) -> !variant.isFullExpansion())
                .thenComparingInt(variant -> variant.stopChemicals().size())
                .thenComparingLong(AsyncVariant::operations)
                .thenComparing(AsyncVariant::variantId));
        if (variants.size() > limits.maxVariantsPerTarget()) {
            variants = new ArrayList<>(variants.subList(0, limits.maxVariantsPerTarget()));
        }
        return variants;
    }

    private static String stopKey(Set<Chemical> stops) {
        List<Chemical> sorted = new ArrayList<>(stops);
        sorted.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
        StringBuilder key = new StringBuilder();
        for (Chemical stop : sorted) {
            key.append(ChemicalInfusingGraph.chemicalId(stop)).append('|');
        }
        return key.toString();
    }

    public static List<Chemical> targets() {
        return snapshot.targets();
    }

    public static boolean hasTarget(Chemical target) {
        return target != null && snapshot.variantsByTarget().containsKey(target);
    }

    /** 该目标下全部可见停点变体；完整展开排第一，随后按停点数/操作数排序。 */
    public static List<AsyncVariant> variantsFor(Chemical target) {
        if (target == null) {
            return List.of();
        }
        return snapshot.variantsByTarget().getOrDefault(target, List.of());
    }

    public static List<AsyncVariant> allVariants() {
        return snapshot.allVariants();
    }

    public static AsyncVariant variantById(String variantId) {
        if (variantId == null || variantId.isEmpty()) {
            return null;
        }
        return snapshot.variantsById().get(variantId);
    }

    /** 该目标下所有子方案（跨全部停点变体），主要用于兼容/内省。 */
    public static List<AsyncPlan> plansFor(Chemical target) {
        if (target == null) {
            return List.of();
        }
        return snapshot.plansByTarget().getOrDefault(target, List.of());
    }

    public static AsyncPlan planById(String planId) {
        if (planId == null || planId.isEmpty()) {
            return null;
        }
        return snapshot.plansById().get(planId);
    }

    public static List<AsyncPlan> allPlans() {
        return snapshot.allPlans();
    }

    /** 当前缓存出现过的全部叶子原料（跨全部变体）。 */
    public static boolean isLeafChemical(Chemical chemical) {
        return chemical != null && !chemical.isEmptyType() && snapshot.leafChemicals().contains(chemical);
    }

    public static boolean isLeafChemical(ChemicalStack stack) {
        return stack != null && !stack.isEmpty() && isLeafChemical(stack.getChemical());
    }

    public static int recipeCount() {
        return snapshot.recipeCount();
    }

    public static int skippedRecipeCount() {
        return snapshot.skippedRecipes();
    }

    public static int planCount() {
        return snapshot.allPlans().size();
    }

    public static int variantCount() {
        return snapshot.allVariants().size();
    }

    public static int leafChemicalCount() {
        return snapshot.leafChemicals().size();
    }

    public static String chemicalId(Chemical chemical) {
        return ChemicalInfusingGraph.chemicalId(chemical);
    }
}
