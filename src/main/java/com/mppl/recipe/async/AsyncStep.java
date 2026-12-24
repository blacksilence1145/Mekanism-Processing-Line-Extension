package com.mppl.recipe.async;

import mekanism.api.chemical.Chemical;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * 计划中的一个可执行灌注节点：用哪条配方、两个具体输入、单次输入/产出量、运行次数和层号。
 *
 * @param recipeId    来源 chemical_infusing 配方 ID
 * @param left        已解析的具体左侧输入化学品
 * @param leftAmount  单次操作消耗的左侧输入量（>0）
 * @param right       已解析的具体右侧输入化学品
 * @param rightAmount 单次操作消耗的右侧输入量（>0）
 * @param output      该节点的输出化学品
 * @param outputAmount 单次操作产出的输出量（>0）
 * @param operations  最小整数批内的运行次数（>= 1）
 * @param level       配方树层号（从 1 开始，叶子为 0）
 */
public record AsyncStep(ResourceLocation recipeId, Chemical left, long leftAmount,
                        Chemical right, long rightAmount, Chemical output, long outputAmount,
                        long operations, int level) {

    public AsyncStep {
        Objects.requireNonNull(recipeId, "recipeId");
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        Objects.requireNonNull(output, "output");
        if (leftAmount < 1 || rightAmount < 1 || outputAmount < 1) {
            throw new IllegalArgumentException("input/output amounts must be >= 1");
        }
        if (operations < 1) {
            throw new IllegalArgumentException("operations must be >= 1");
        }
        if (level < 1) {
            throw new IllegalArgumentException("level must be >= 1");
        }
    }
}
