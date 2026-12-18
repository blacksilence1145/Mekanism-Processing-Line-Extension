package com.mppl.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;

import java.util.concurrent.CompletableFuture;

/**
 * 配方数据生成入口。
 *
 * 工厂升级配方是手写的 mekanism:mek_data JSON（见 src/main/resources/data/mekanism_processing_line_extension/recipe/factory/），
 * 完全照搬 mek / meke / emek / eme 的原生配方，只把中心机器换成我们的上一级机器。
 * 基础机器配方按需求暂时留空，因此这里不生成任何配方。
 */
public class MPPLRecipeProvider extends RecipeProvider {

    public MPPLRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        // 工厂配方为手写 JSON，这里暂不生成
    }
}
