package com.mppl.recipe.async;

import mekanism.api.chemical.Chemical;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 一个化学标签输入组：计划里作为一个叶子/一个输入罐，机器接受组内任意一个候选化学品。
 *
 * <p>代表化学品只用于计划图、步骤输入和罐位索引；查找/校验/消耗时使用完整候选集合。
 * 这样 {@code c:nitrogen} 这类“多来源但无需再灌注合成”的标签只占一个罐，JEI 也只显示一条方案。</p>
 */
public record ChemicalLeafGroup(List<ResourceLocation> tagIds, List<Chemical> candidates,
                                Chemical representative) {

    public ChemicalLeafGroup {
        Objects.requireNonNull(tagIds, "tagIds");
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(representative, "representative");
        tagIds = List.copyOf(new LinkedHashSet<>(tagIds));
        LinkedHashSet<Chemical> unique = new LinkedHashSet<>(candidates);
        if (unique.isEmpty() || representative.isEmptyType()) {
            throw new IllegalArgumentException("leaf group needs at least one chemical");
        }
        if (!unique.contains(representative)) {
            throw new IllegalArgumentException("representative must be one of the candidates");
        }
        candidates = List.copyOf(unique);
    }

    /** 直接由一条标签配方输入创建；代表取按 ID 排序的第一个候选。 */
    public static ChemicalLeafGroup of(ResourceLocation tagId, List<Chemical> candidates) {
        return of(List.of(tagId), candidates);
    }

    /**
     * 无标签信息的叶子组（客户端同步配方后标签输入可能被展开为具体化学列表）。
     * 仍然按候选集合折叠为一个叶子/一个罐，代表同样取按 ID 排序的第一个候选。
     */
    public static ChemicalLeafGroup ofCandidates(List<Chemical> candidates) {
        return of(List.of(), candidates);
    }

    private static ChemicalLeafGroup of(List<ResourceLocation> tagIds, List<Chemical> candidates) {
        List<Chemical> sorted = new ArrayList<>(new LinkedHashSet<>(candidates));
        sorted.sort(Comparator.comparing(ChemicalInfusingGraph::chemicalId));
        if (sorted.isEmpty()) {
            throw new IllegalArgumentException("empty tag candidates");
        }
        return new ChemicalLeafGroup(tagIds, sorted, sorted.get(0));
    }

    /** 合并两个候选集合同一代表键的组，代表保持不变，候选与标签取并集。 */
    public ChemicalLeafGroup mergeKeeping(Chemical keepRepresentative, ChemicalLeafGroup other) {
        if (!candidates.contains(keepRepresentative) && !other.candidates.contains(keepRepresentative)) {
            throw new IllegalArgumentException("merged group does not contain representative");
        }
        LinkedHashSet<Chemical> mergedCandidates = new LinkedHashSet<>(candidates);
        mergedCandidates.addAll(other.candidates);
        LinkedHashSet<ResourceLocation> mergedTags = new LinkedHashSet<>(tagIds);
        mergedTags.addAll(other.tagIds);
        return new ChemicalLeafGroup(new ArrayList<>(mergedTags), new ArrayList<>(mergedCandidates),
                keepRepresentative);
    }

    public boolean matches(Chemical chemical) {
        return chemical != null && candidates.contains(chemical);
    }
}
