package com.mppl.recipe;

import com.mppl.MPPLMod;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 配方索引缓存。
 *
 * Mekanism 的 MekanismRecipeType 构造器私有，第三方无法复用其 InputRecipeCache，
 * 所以自建索引：按化学品分组，机器 tick 时先按化学品 O(1) 取候选，再校验液体与物品。
 * 数据包重载 / 进入服务器时由 CEEvents 调用 rebuild()。
 */
public final class ExtractingRecipeCache {

    private static volatile Map<Chemical, List<ExtractingRecipe>> byChemical = Map.of();
    private static volatile List<ExtractingRecipe> all = List.of();

    private ExtractingRecipeCache() {
    }

    public static void rebuild(RecipeManager manager) {
        if (manager == null) {
            byChemical = Map.of();
            all = List.of();
            return;
        }
        List<ExtractingRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<ExtractingRecipe> holder : manager.getAllRecipesFor(MPPLRegistration.EXTRACTING_TYPE.get())) {
            recipes.add(holder.value());
        }

        Map<Chemical, List<ExtractingRecipe>> map = new HashMap<>();
        for (ExtractingRecipe recipe : recipes) {
            for (ChemicalStack chemical : recipe.chemicalInput().getRepresentations()) {
                map.computeIfAbsent(chemical.getChemical(), k -> new ArrayList<>()).add(recipe);
            }
        }

        byChemical = map;
        all = List.copyOf(recipes);
        MPPLMod.LOGGER.info("[Mekanism:MPPLMod] 配方索引已重建：{} 条配方，{} 种化学输入",
                all.size(), map.size());
    }

    /** 机器调用：三输入同时匹配，未命中返回 null */
    public static ExtractingRecipe find(FluidStack fluid, ChemicalStack chemical, ItemStack item) {
        if (fluid == null || chemical == null || item == null
                || fluid.isEmpty() || chemical.isEmpty() || item.isEmpty()) {
            return null;
        }
        List<ExtractingRecipe> candidates = byChemical.get(chemical.getChemical());
        if (candidates == null) {
            return null;
        }
        for (ExtractingRecipe recipe : candidates) {
            if (recipe.matches(fluid, chemical, item)) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isInputFluid(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (ExtractingRecipe recipe : all) {
            if (recipe.fluidInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isInputChemical(Chemical chemical) {
        for (ExtractingRecipe recipe : all) {
            for (ChemicalStack representation : recipe.chemicalInput().getRepresentations()) {
                if (representation.getChemical() == chemical) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isInputChemical(ChemicalStack stack) {
        return stack != null && !stack.isEmpty() && isInputChemical(stack.getChemical());
    }

    public static boolean isInputItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (ExtractingRecipe recipe : all) {
            if (recipe.itemInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static List<ExtractingRecipe> all() {
        return all;
    }
}
