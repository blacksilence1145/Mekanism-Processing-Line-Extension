package com.mppl.recipe.async;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ChemicalChemicalToChemicalRecipe;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.chemical.TagChemicalIngredient;
import mekanism.api.recipes.MekanismRecipeTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 运行时 chemical_infusing 配方图。
 *
 * <p>从 RecipeManager 取全部灌注配方，按输出化学品建生产者索引；给定目标时递归
 * 展开为叶子原料，并用精确有理数配平到"所有内部灌注节点都是整数次"的最小批。
 * 这里不读配置文件、不注册任何内容，便于单独测试和缓存重建。</p>
 */
public final class ChemicalInfusingGraph {

    /** 计划生成上限。 */
    public record Limits(int maxDepth, int maxNodesPerPlan, int maxInputChemicals,
                         long maxOperationsPerBatch, int maxVariantsPerTarget) {
    }

    private record IngredientOption(long amount, List<Chemical> candidates, ResourceLocation tagId) {
        private IngredientOption {
            candidates = List.copyOf(candidates);
        }
    }

    private record RecipeOption(ResourceLocation id, Chemical output, long outputAmount,
                                IngredientOption left, IngredientOption right) {
    }

    private record NodeKey(ResourceLocation recipeId, Chemical output, Chemical left, Chemical right) {
    }

    private record NodeDraft(Rational runs, Set<NodeKey> dependencies) {
        private NodeDraft {
            dependencies = Collections.unmodifiableSet(new LinkedHashSet<>(dependencies));
        }
    }

    private record InputPlan(Chemical chemical, DraftPlan plan) {
    }

    private static final class DraftPlan {
        final Map<Chemical, Rational> leaves = new LinkedHashMap<>();
        final Map<Chemical, ChemicalLeafGroup> leafGroups = new LinkedHashMap<>();
        final Map<NodeKey, NodeDraft> nodes = new LinkedHashMap<>();

        static DraftPlan leaf(Chemical chemical) {
            DraftPlan plan = new DraftPlan();
            plan.leaves.put(chemical, Rational.ONE);
            return plan;
        }

        static DraftPlan groupedLeaf(ChemicalLeafGroup group, Rational factor) {
            DraftPlan plan = new DraftPlan();
            plan.addGroupedLeaf(group, factor);
            return plan;
        }

        void addGroupedLeaf(ChemicalLeafGroup group, Rational factor) {
            if (factor.isZero()) {
                return;
            }
            Chemical representative = group.representative();
            leaves.merge(representative, factor, Rational::add);
            leafGroups.merge(representative, group,
                    (existing, incoming) -> existing.mergeKeeping(representative, incoming));
        }

        void mergeScaled(DraftPlan other, Rational factor) {
            if (factor.isZero()) {
                return;
            }
            for (Map.Entry<Chemical, Rational> entry : other.leaves.entrySet()) {
                leaves.merge(entry.getKey(), entry.getValue().multiply(factor), Rational::add);
            }
            for (Map.Entry<Chemical, ChemicalLeafGroup> entry : other.leafGroups.entrySet()) {
                Chemical representative = entry.getKey();
                leafGroups.merge(representative, entry.getValue(),
                        (existing, incoming) -> existing.mergeKeeping(representative, incoming));
            }
            for (Map.Entry<NodeKey, NodeDraft> entry : other.nodes.entrySet()) {
                Rational scaledRuns = entry.getValue().runs().multiply(factor);
                NodeDraft existing = nodes.get(entry.getKey());
                if (existing == null) {
                    nodes.put(entry.getKey(), new NodeDraft(scaledRuns, entry.getValue().dependencies()));
                } else {
                    LinkedHashSet<NodeKey> deps = new LinkedHashSet<>(existing.dependencies());
                    deps.addAll(entry.getValue().dependencies());
                    nodes.put(entry.getKey(), new NodeDraft(existing.runs().add(scaledRuns), deps));
                }
            }
        }

        void addNode(NodeKey key, Rational runs) {
            LinkedHashSet<NodeKey> deps = new LinkedHashSet<>(nodes.keySet());
            // 正常情况下 key 不应已在 nodes 中（那意味着循环依赖）；去掉以防自依赖。
            deps.remove(key);
            NodeDraft existing = nodes.get(key);
            if (existing == null) {
                nodes.put(key, new NodeDraft(runs, deps));
            } else {
                deps.addAll(existing.dependencies());
                nodes.put(key, new NodeDraft(existing.runs().add(runs), deps));
            }
        }
    }

    private final Map<Chemical, List<RecipeOption>> producers;
    private final Map<ResourceLocation, RecipeOption> optionsById;
    private final int recipeCount;
    private final int skippedRecipeCount;

    private ChemicalInfusingGraph(Map<Chemical, List<RecipeOption>> producers,
                                  Map<ResourceLocation, RecipeOption> optionsById,
                                  int recipeCount, int skippedRecipeCount) {
        this.producers = producers;
        this.optionsById = optionsById;
        this.recipeCount = recipeCount;
        this.skippedRecipeCount = skippedRecipeCount;
    }

    public static ChemicalInfusingGraph from(RecipeManager manager) {
        if (manager == null) {
            return new ChemicalInfusingGraph(Map.of(), Map.of(), 0, 0);
        }
        List<RecipeHolder<ChemicalChemicalToChemicalRecipe>> holders =
                new ArrayList<>(manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_CHEMICAL_INFUSING.get()));
        holders.sort(Comparator.comparing(holder -> holder.id()));

        Map<Chemical, List<RecipeOption>> producers = new LinkedHashMap<>();
        Map<ResourceLocation, RecipeOption> optionsById = new LinkedHashMap<>();
        int recipeCount = 0;
        int skipped = 0;
        for (RecipeHolder<ChemicalChemicalToChemicalRecipe> holder : holders) {
            try {
                ChemicalChemicalToChemicalRecipe recipe = holder.value();
                IngredientOption left = ingredient(recipe.getLeftInput());
                IngredientOption right = ingredient(recipe.getRightInput());
                List<ChemicalStack> outputs = recipe.getOutputDefinition();
                if (left == null || right == null || outputs.size() != 1) {
                    skipped++;
                    continue;
                }
                ChemicalStack output = outputs.get(0);
                if (output.isEmpty() || output.getAmount() <= 0 || output.getChemical().isEmptyType()) {
                    skipped++;
                    continue;
                }
                RecipeOption option = new RecipeOption(holder.id(), output.getChemical(),
                        output.getAmount(), left, right);
                producers.computeIfAbsent(output.getChemical(), key -> new ArrayList<>()).add(option);
                optionsById.put(holder.id(), option);
                recipeCount++;
            } catch (RuntimeException error) {
                // 其他模组的坏配方不应让服务器启动失败。
                skipped++;
            }
        }
        producers.replaceAll((chemical, options) -> {
            options.sort(Comparator.comparing(option -> option.id()));
            return List.copyOf(options);
        });
        return new ChemicalInfusingGraph(Collections.unmodifiableMap(producers),
                Collections.unmodifiableMap(optionsById), recipeCount, skipped);
    }

    private static IngredientOption ingredient(ChemicalStackIngredient ingredient) {
        if (ingredient == null || ingredient.amount() <= 0 || ingredient.hasNoMatchingInstances()) {
            return null;
        }
        LinkedHashSet<Chemical> candidates = new LinkedHashSet<>();
        for (ChemicalStack representation : ingredient.getRepresentations()) {
            if (!representation.isEmpty() && representation.getAmount() > 0
                    && !representation.getChemical().isEmptyType()) {
                candidates.add(representation.getChemical());
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        ResourceLocation tagId = ingredient.ingredient() instanceof TagChemicalIngredient tag
                ? tag.tag().location() : null;
        return new IngredientOption(ingredient.amount(), List.copyOf(candidates), tagId);
    }

    /** 全部可作为机器目标的输出化学品（只读）。 */
    public Set<Chemical> targets() {
        return producers.keySet();
    }

    public int recipeCount() {
        return recipeCount;
    }

    public int skippedRecipeCount() {
        return skippedRecipeCount;
    }

    /** 为指定目标生成全部有效方案（已按操作数等排序、去重并按上限截断）。 */
    public List<AsyncPlan> plansFor(Chemical target, Limits limits) {
        return plansFor(target, limits, Set.of());
    }

    /**
     * 指定停点集合生成方案：停点化学品即使有灌注配方也直接作为叶子，不展开其上游子树。
     * 同一目标下不同停点集合/生产者/标签候选都由调用者去重和分组。
     */
    public List<AsyncPlan> plansFor(Chemical target, Limits limits, Set<Chemical> stopChemicals) {
        if (target == null || limits == null || !producers.containsKey(target)) {
            return List.of();
        }
        PlanGenerator generator = new PlanGenerator(limits, stopChemicals == null ? Set.of() : stopChemicals);
        List<DraftPlan> drafts = generator.resolve(target, new ArrayDeque<>(), 0);

        Map<String, AsyncPlan> unique = new LinkedHashMap<>();
        for (DraftPlan draft : drafts) {
            AsyncPlan plan = toPlan(target, draft, limits);
            if (plan != null) {
                unique.putIfAbsent(plan.planId(), plan);
            }
        }
        List<AsyncPlan> plans = new ArrayList<>(unique.values());
        plans.sort(Comparator.comparingLong(AsyncPlan::totalOperations)
                .thenComparingLong(AsyncPlan::batchOutput)
                .thenComparingInt(AsyncPlan::depth)
                .thenComparing(AsyncPlan::planId));
        return List.copyOf(plans);
    }

    private AsyncPlan toPlan(Chemical target, DraftPlan draft, Limits limits) {
        if (draft == null || draft.nodes.isEmpty() || draft.leaves.isEmpty()) {
            return null;
        }
        if (draft.nodes.size() > limits.maxNodesPerPlan()
                || draft.leaves.size() > limits.maxInputChemicals()) {
            return null;
        }

        // 必须先让"每个节点的运行次数"成为整数；只对叶子量配平可能漏掉中间层操作数。
        BigInteger scale = BigInteger.ONE;
        for (NodeDraft node : draft.nodes.values()) {
            scale = lcm(scale, node.runs().denominator());
        }
        for (Rational leaf : draft.leaves.values()) {
            scale = lcm(scale, leaf.denominator());
        }
        BigInteger maxOperations = BigInteger.valueOf(limits.maxOperationsPerBatch());
        if (scale.compareTo(maxOperations) > 0) {
            return null;
        }

        Map<NodeKey, Integer> levels = computeLevels(draft);
        if (levels == null) {
            return null;
        }
        int depth = 0;
        for (int level : levels.values()) {
            depth = Math.max(depth, level);
        }
        if (depth <= 0 || depth > limits.maxDepth()) {
            return null;
        }

        List<AsyncStep> steps = new ArrayList<>(draft.nodes.size());
        TreeMap<Integer, Long> opsByLevel = new TreeMap<>();
        BigInteger totalOps = BigInteger.ZERO;
        for (Map.Entry<NodeKey, NodeDraft> entry : draft.nodes.entrySet()) {
            NodeKey key = entry.getKey();
            RecipeOption option = optionsById.get(key.recipeId());
            if (option == null) {
                return null;
            }
            Rational runs = entry.getValue().runs();
            BigInteger ops = runs.numerator().multiply(scale).divide(runs.denominator());
            if (ops.signum() <= 0 || ops.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
                return null;
            }
            long operationCount = ops.longValueExact();
            int level = levels.get(key);
            steps.add(new AsyncStep(key.recipeId(), key.left(), option.left().amount(),
                    key.right(), option.right().amount(), key.output(), option.outputAmount(),
                    operationCount, level));
            opsByLevel.merge(level, operationCount, (a, b) -> {
                try {
                    return Math.addExact(a, b);
                } catch (ArithmeticException overflow) {
                    return Long.MAX_VALUE;
                }
            });
            totalOps = totalOps.add(ops);
            if (totalOps.compareTo(maxOperations) > 0) {
                return null;
            }
        }
        if (opsByLevel.containsValue(Long.MAX_VALUE)) {
            return null;
        }

        LinkedHashMap<Chemical, Long> leaves = new LinkedHashMap<>();
        List<Map.Entry<Chemical, Rational>> leafEntries = new ArrayList<>(draft.leaves.entrySet());
        leafEntries.sort(Comparator.comparing(entry -> chemicalId(entry.getKey())));
        for (Map.Entry<Chemical, Rational> entry : leafEntries) {
            BigInteger amount = entry.getValue().numerator().multiply(scale)
                    .divide(entry.getValue().denominator());
            if (amount.signum() <= 0 || amount.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
                return null;
            }
            leaves.put(entry.getKey(), amount.longValueExact());
        }

        steps.sort(Comparator.comparingInt(AsyncStep::level)
                .thenComparing(AsyncStep::recipeId)
                .thenComparing(step -> chemicalId(step.left()))
                .thenComparing(step -> chemicalId(step.right()))
                .thenComparing(step -> chemicalId(step.output())));
        LinkedHashMap<Chemical, ChemicalLeafGroup> leafGroups = new LinkedHashMap<>();
        List<Map.Entry<Chemical, ChemicalLeafGroup>> groupEntries =
                new ArrayList<>(draft.leafGroups.entrySet());
        groupEntries.sort(Comparator.comparing(entry -> chemicalId(entry.getKey())));
        for (Map.Entry<Chemical, ChemicalLeafGroup> entry : groupEntries) {
            leafGroups.put(entry.getKey(), entry.getValue());
        }
        long batchOutput = scale.longValueExact();
        long totalOperationCount = totalOps.longValueExact();
        String planId = planId(target, batchOutput, leaves, leafGroups, steps);
        return new AsyncPlan(planId, target, batchOutput, leaves, leafGroups, steps, depth,
                totalOperationCount, opsByLevel);
    }

    private Map<NodeKey, Integer> computeLevels(DraftPlan draft) {
        Map<NodeKey, Integer> levels = new HashMap<>();
        Set<NodeKey> visiting = new HashSet<>();
        for (NodeKey key : draft.nodes.keySet()) {
            if (visitLevel(key, draft, levels, visiting) < 0) {
                return null;
            }
        }
        return levels;
    }

    private int visitLevel(NodeKey key, DraftPlan draft, Map<NodeKey, Integer> levels, Set<NodeKey> visiting) {
        Integer known = levels.get(key);
        if (known != null) {
            return known;
        }
        NodeDraft node = draft.nodes.get(key);
        if (node == null) {
            return -1;
        }
        if (!visiting.add(key)) {
            return -1;
        }
        int maxDependency = 0;
        for (NodeKey dependency : node.dependencies()) {
            int dependencyLevel = visitLevel(dependency, draft, levels, visiting);
            if (dependencyLevel < 0) {
                visiting.remove(key);
                return -1;
            }
            maxDependency = Math.max(maxDependency, dependencyLevel);
        }
        visiting.remove(key);
        int level = maxDependency + 1;
        levels.put(key, level);
        return level;
    }

    private static BigInteger lcm(BigInteger a, BigInteger b) {
        return a.divide(a.gcd(b)).multiply(b);
    }

    static String chemicalId(Chemical chemical) {
        ResourceLocation id = MekanismAPI.CHEMICAL_REGISTRY.getKey(chemical);
        return id == null ? "unknown" : id.toString();
    }

    private static String planId(Chemical target, long batchOutput, Map<Chemical, Long> leaves,
                                 Map<Chemical, ChemicalLeafGroup> leafGroups, List<AsyncStep> steps) {
        StringBuilder canonical = new StringBuilder();
        canonical.append(chemicalId(target)).append('|').append(batchOutput);
        for (Map.Entry<Chemical, Long> entry : leaves.entrySet()) {
            canonical.append("|L:").append(chemicalId(entry.getKey())).append('=').append(entry.getValue());
        }
        for (Map.Entry<Chemical, ChemicalLeafGroup> entry : leafGroups.entrySet()) {
            ChemicalLeafGroup group = entry.getValue();
            canonical.append("|G:").append(chemicalId(entry.getKey())).append('=');
            // 只把候选集合纳入指纹：标签 ID 只在服务端可用，客户端同步后丢失；
            // 这样同一叶子组在服务端和客户端的计划 ID 保持一致。
            for (Chemical candidate : group.candidates()) {
                canonical.append(chemicalId(candidate)).append(',');
            }
        }
        for (AsyncStep step : steps) {
            canonical.append("|S:").append(step.level()).append(':').append(step.recipeId())
                    .append(':').append(chemicalId(step.left())).append("x").append(step.leftAmount())
                    .append(':').append(chemicalId(step.right())).append("x").append(step.rightAmount())
                    .append(':').append(chemicalId(step.output())).append("x").append(step.outputAmount())
                    .append('=').append(step.operations());
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }

    private final class PlanGenerator {
        private static final int MAX_CALLS = 200_000;
        private final Limits limits;
        private final Set<Chemical> stopChemicals;
        private int calls;

        private PlanGenerator(Limits limits, Set<Chemical> stopChemicals) {
            this.limits = limits;
            this.stopChemicals = stopChemicals;
        }

        private List<DraftPlan> resolve(Chemical chemical, Deque<Chemical> stack, int depth) {
            if (++calls > MAX_CALLS) {
                return List.of();
            }
            if (stopChemicals.contains(chemical)) {
                return List.of(DraftPlan.leaf(chemical));
            }
            List<RecipeOption> options = producers.get(chemical);
            if (options == null || options.isEmpty()) {
                return List.of(DraftPlan.leaf(chemical));
            }
            if (stack.contains(chemical) || depth >= limits.maxDepth()) {
                return List.of();
            }
            stack.push(chemical);
            try {
                List<DraftPlan> result = new ArrayList<>();
                for (RecipeOption option : options) {
                    if (result.size() >= limits.maxVariantsPerTarget()) {
                        break;
                    }
                    List<InputPlan> leftPlans = inputPlans(option.left(), option, stack, depth);
                    if (leftPlans.isEmpty()) {
                        continue;
                    }
                    List<InputPlan> rightPlans = inputPlans(option.right(), option, stack, depth);
                    if (rightPlans.isEmpty()) {
                        continue;
                    }
                    Rational rootRuns = Rational.ONE.divide(option.outputAmount());
                    for (InputPlan left : leftPlans) {
                        for (InputPlan right : rightPlans) {
                            if (result.size() >= limits.maxVariantsPerTarget()) {
                                break;
                            }
                            DraftPlan merged = new DraftPlan();
                            merged.mergeScaled(left.plan(), Rational.ONE);
                            merged.mergeScaled(right.plan(), Rational.ONE);
                            if (merged.nodes.size() + 1 > limits.maxNodesPerPlan()
                                    || merged.leaves.size() > limits.maxInputChemicals()) {
                                continue;
                            }
                            merged.addNode(new NodeKey(option.id(), chemical, left.chemical(), right.chemical()),
                                    rootRuns);
                            if (merged.nodes.size() > limits.maxNodesPerPlan()
                                    || merged.leaves.size() > limits.maxInputChemicals()) {
                                continue;
                            }
                            result.add(merged);
                        }
                    }
                }
                return result;
            } finally {
                stack.pop();
            }
        }

        private List<InputPlan> inputPlans(IngredientOption input, RecipeOption option,
                                           Deque<Chemical> stack, int depth) {
            List<InputPlan> plans = new ArrayList<>();
            Rational factor = Rational.ONE.divide(option.outputAmount()).multiply(input.amount());
            if (input.candidates().size() > 1) {
                boolean allLeaves = true;
                for (Chemical candidate : input.candidates()) {
                    if (!stopChemicals.contains(candidate) && producers.containsKey(candidate)) {
                        allLeaves = false;
                        break;
                    }
                }
                if (allLeaves) {
                    // 服务端读 JSON 时能保留标签 ID；客户端同步后的配方 ingredient 往往已经
                    // 展开成具体化学列表（标签 ID 丢失），因此按“候选集合 + 全叶子”判断分组。
                    ChemicalLeafGroup group = input.tagId() != null
                            ? ChemicalLeafGroup.of(input.tagId(), input.candidates())
                            : ChemicalLeafGroup.ofCandidates(input.candidates());
                    plans.add(new InputPlan(group.representative(), DraftPlan.groupedLeaf(group, factor)));
                    return plans;
                }
            }
            for (Chemical candidate : input.candidates()) {
                List<DraftPlan> subPlans = resolve(candidate, stack, depth + 1);
                for (DraftPlan subPlan : subPlans) {
                    if (plans.size() >= limits.maxVariantsPerTarget()) {
                        return plans;
                    }
                    DraftPlan scaled = new DraftPlan();
                    scaled.mergeScaled(subPlan, factor);
                    if (scaled.nodes.size() > limits.maxNodesPerPlan()
                            || scaled.leaves.size() > limits.maxInputChemicals()) {
                        continue;
                    }
                    plans.add(new InputPlan(candidate, scaled));
                }
            }
            return plans;
        }
    }
}
