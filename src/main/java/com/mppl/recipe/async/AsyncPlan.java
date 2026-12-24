package com.mppl.recipe.async;

import mekanism.api.chemical.Chemical;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 一个可直接交给化学品异步处理工厂执行的最小整数批计划。
 *
 * <p>计划由运行时扫描全部 {@code mekanism:chemical_infusing} 配方得到；这里的数值
 * 已经是"所有内部灌注节点的运行次数均为整数"的最小批，[batchOutput] 是该批
 * 产出的目标化学品 mB 数。</p>
 */
public final class AsyncPlan {

    private final String planId;
    private final Chemical target;
    private final long batchOutput;
    private final Map<Chemical, Long> leaves;
    private final Map<Chemical, ChemicalLeafGroup> leafGroups;
    private final List<AsyncStep> steps;
    private final int depth;
    private final long totalOperations;
    private final Map<Integer, Long> operationsByLevel;

    AsyncPlan(String planId, Chemical target, long batchOutput, Map<Chemical, Long> leaves,
              Map<Chemical, ChemicalLeafGroup> leafGroups, List<AsyncStep> steps, int depth,
              long totalOperations, Map<Integer, Long> operationsByLevel) {
        this.planId = Objects.requireNonNull(planId, "planId");
        this.target = Objects.requireNonNull(target, "target");
        this.batchOutput = batchOutput;
        this.leaves = Collections.unmodifiableMap(new LinkedHashMap<>(leaves));
        this.leafGroups = Collections.unmodifiableMap(new LinkedHashMap<>(leafGroups));
        this.steps = List.copyOf(steps);
        this.depth = depth;
        this.totalOperations = totalOperations;
        this.operationsByLevel = Collections.unmodifiableMap(new LinkedHashMap<>(operationsByLevel));
    }

    /** 确定性方案指纹（由目标、批量、叶子与节点构成）。 */
    public String planId() {
        return planId;
    }

    public Chemical target() {
        return target;
    }

    /** 最小整数批的目标产出（mB）。 */
    public long batchOutput() {
        return batchOutput;
    }

    /** 叶子原料（代表化学品）→ 每批需求量（mB）。 */
    public Map<Chemical, Long> leaves() {
        return leaves;
    }

    /** 出现标签叶子的代表化学品 → 标签候选组；没有分组的叶子不在此表。 */
    public Map<Chemical, ChemicalLeafGroup> leafGroups() {
        return leafGroups;
    }

    /** 某个叶子代表在计划中允许的候选化学品；没有标注标签时就是它自己。 */
    public List<Chemical> leafCandidates(Chemical representative) {
        ChemicalLeafGroup group = leafGroups.get(representative);
        return group == null ? List.of(representative) : group.candidates();
    }

    /** 内部灌注节点（按层号、配方 ID 排序）。 */
    public List<AsyncStep> steps() {
        return steps;
    }

    /** 配方树最大层号（叶子为 0）。 */
    public int depth() {
        return depth;
    }

    /** 每批的总灌注操作次数。 */
    public long totalOperations() {
        return totalOperations;
    }

    /** 层号 → 该层操作次数。 */
    public Map<Integer, Long> operationsByLevel() {
        return operationsByLevel;
    }

    /** 该计划需要的全部叶子化学品（固定集合）。 */
    public java.util.Set<Chemical> leafChemicals() {
        return leaves.keySet();
    }

    /** 节点产物中除目标以外的中间体（去重、保持节点顺序）。 */
    public List<Chemical> intermediateChemicals() {
        LinkedHashSet<Chemical> intermediates = new LinkedHashSet<>();
        for (AsyncStep step : steps) {
            if (step.output() != target) {
                intermediates.add(step.output());
            }
        }
        return List.copyOf(intermediates);
    }

    @Override
    public String toString() {
        return "AsyncPlan{" + planId + ", target=" + target + ", out=" + batchOutput
                + ", ops=" + totalOperations + ", depth=" + depth + ", leaves=" + leaves.size() + "}";
    }
}
