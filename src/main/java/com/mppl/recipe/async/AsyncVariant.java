package com.mppl.recipe.async;

import mekanism.api.chemical.Chemical;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 玩家可见的一个处理变体：同一目标 + 同一组停点化学品，内部可以有多个由标签/生产者选择
 * 产生的完整 {@link AsyncPlan}（例如两种氮源）。
 *
 * <p>输入罐与中间体罐按整个变体分配：使用内部所有子方案的叶子/中间体并集，一个化学品占一个
 * 输入罐/中间体罐。机器开始一批时在该变体的子方案中选第一个可执行方案。</p>
 */
public final class AsyncVariant {

    private final String variantId;
    private final Chemical target;
    private final List<Chemical> stopChemicals;
    private final List<AsyncPlan> plans;
    private final List<Chemical> inputChemicals;
    private final Map<Chemical, ChemicalLeafGroup> inputGroups;
    private final List<Chemical> intermediateChemicals;
    private final long operations;
    private final long batchOutput;

    AsyncVariant(String targetId, Chemical target, List<Chemical> stopChemicals,
                 List<AsyncPlan> plans) {
        this.variantId = variantId(targetId, stopChemicals);
        this.target = Objects.requireNonNull(target, "target");
        this.stopChemicals = List.copyOf(stopChemicals);
        List<AsyncPlan> sortedPlans = new ArrayList<>(plans);
        sortedPlans.sort(Comparator.comparingLong(AsyncPlan::totalOperations)
                .thenComparingLong(AsyncPlan::batchOutput)
                .thenComparingInt(AsyncPlan::depth)
                .thenComparing(AsyncPlan::planId));
        this.plans = List.copyOf(sortedPlans);
        if (this.plans.isEmpty()) {
            throw new IllegalArgumentException("variant must contain at least one plan");
        }

        LinkedHashSet<Chemical> inputs = new LinkedHashSet<>();
        LinkedHashMap<Chemical, ChemicalLeafGroup> groups = new LinkedHashMap<>();
        LinkedHashSet<Chemical> intermediates = new LinkedHashSet<>();
        long minOps = Long.MAX_VALUE;
        long maxBatch = 0L;
        for (AsyncPlan plan : this.plans) {
            inputs.addAll(plan.leafChemicals());
            for (Map.Entry<Chemical, ChemicalLeafGroup> entry : plan.leafGroups().entrySet()) {
                Chemical representative = entry.getKey();
                groups.merge(representative, entry.getValue(),
                        (existing, incoming) -> existing.mergeKeeping(representative, incoming));
            }
            intermediates.addAll(plan.intermediateChemicals());
            minOps = Math.min(minOps, plan.totalOperations());
            maxBatch = Math.max(maxBatch, plan.batchOutput());
        }
        List<Chemical> sortedInputs = new ArrayList<>(inputs);
        sortedInputs.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
        List<Chemical> sortedIntermediates = new ArrayList<>(intermediates);
        sortedIntermediates.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
        this.inputChemicals = List.copyOf(sortedInputs);
        this.inputGroups = Map.copyOf(groups);
        this.intermediateChemicals = List.copyOf(sortedIntermediates);
        this.operations = minOps == Long.MAX_VALUE ? 0L : minOps;
        this.batchOutput = maxBatch;
    }

    public String variantId() {
        return variantId;
    }

    public Chemical target() {
        return target;
    }

    /** 本变体显式停掉的中间体（空表示完整展开）。 */
    public List<Chemical> stopChemicals() {
        return stopChemicals;
    }

    public boolean isFullExpansion() {
        return stopChemicals.isEmpty();
    }

    /** 该可见变体下的完整子方案（标签/生产者替代）。 */
    public List<AsyncPlan> plans() {
        return plans;
    }

    /** 变体级输入罐容量分配（内部所有子方案的叶子代表并集，按化学品 ID 排序）。 */
    public List<Chemical> inputChemicals() {
        return inputChemicals;
    }

    /** 某个输入代表对应的标签候选集合；普通叶子返回只含它自己的单例。 */
    public List<Chemical> inputCandidates(Chemical representative) {
        ChemicalLeafGroup group = inputGroups.get(representative);
        return group == null ? List.of(representative) : group.candidates();
    }

    /** 某个输入代表对应的标签组，没有分组时返回 null。 */
    public ChemicalLeafGroup inputGroup(Chemical representative) {
        return inputGroups.get(representative);
    }

    /** 变体级中间体罐分配（内部所有子方案的中间体并集，按化学品 ID 排序）。 */
    public List<Chemical> intermediateChemicals() {
        return intermediateChemicals;
    }

    /** 展示用代表方案（排序第一的可执行子方案）。 */
    public AsyncPlan representativePlan() {
        return plans.get(0);
    }

    public long operations() {
        return operations;
    }

    public long batchOutput() {
        return batchOutput;
    }

    @Override
    public String toString() {
        return "AsyncVariant{" + variantId + ", target=" + ChemicalInfusingGraph.chemicalId(target)
                + ", stops=" + stopChemicals.size() + ", plans=" + plans.size() + "}";
    }

    private static String variantId(String targetId, List<Chemical> stops) {
        StringBuilder canonical = new StringBuilder("variant|").append(targetId);
        List<Chemical> sortedStops = new ArrayList<>(stops);
        sortedStops.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
        for (Chemical stop : sortedStops) {
            canonical.append("|stop:").append(ChemicalInfusingGraph.chemicalId(stop));
        }
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(
                    digest.digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
    }
}
