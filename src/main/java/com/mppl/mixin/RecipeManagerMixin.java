package com.mppl.mixin;

import com.mppl.recipe.MekRecipeOverrides;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

/**
 * 在配方解析前改写原版 Mekanism 的倍矿产线配方：
 * <ul>
 *   <li>按 config 的倍矿系数改写 富集/提纯/压射/溶解 四台机器的产出数量（含粗矿/粗矿块 2x/6x 配平）；</li>
 *   <li>把配方 id 的命名空间从 {@code mekanism:} 改为本模组（JEI 来源显示为本模组）。</li>
 * </ul>
 *
 * <p>参考 Mekanism-Incomparable 的做法：@ModifyVariable 注入 {@code RecipeManager#apply}
 * 的 {@code Map<ResourceLocation, JsonElement>} 参数，在 HEAD 处替换成处理后的 map。</p>
 */
@Mixin(RecipeManager.class)
public class RecipeManagerMixin {

    @ModifyVariable(method = "apply", at = @At("HEAD"), argsOnly = true)
    private Map<ResourceLocation, JsonElement> mppl$overrideOreProcessing(Map<ResourceLocation, JsonElement> original) {
        return MekRecipeOverrides.transform(original);
    }
}
