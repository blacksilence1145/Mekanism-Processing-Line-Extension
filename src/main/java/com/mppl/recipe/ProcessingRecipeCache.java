package com.mppl.recipe;

import com.mppl.MPPLMod;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 倍产线通用配方索引（按化学品输入分组） */
public final class ProcessingRecipeCache {

    private static volatile Map<Chemical, List<ProcessingRecipe>> byChemical = Map.of();
    private static volatile List<ProcessingRecipe> noChemical = List.of();
    private static volatile List<ProcessingRecipe> all = List.of();

    private ProcessingRecipeCache() {
    }

    public static void rebuild(RecipeManager manager) {
        if (manager == null) {
            byChemical = Map.of();
            noChemical = List.of();
            all = List.of();
            return;
        }
        List<ProcessingRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<ProcessingRecipe> holder : manager.getAllRecipesFor(MPPLRegistration.PROCESSING_TYPE.get())) {
            recipes.add(holder.value());
        }

        Map<Chemical, List<ProcessingRecipe>> map = new HashMap<>();
        List<ProcessingRecipe> withoutChemical = new ArrayList<>();
        for (ProcessingRecipe recipe : recipes) {
            if (recipe.chemicalInput().isPresent()) {
                for (ChemicalStack chemical : recipe.chemicalInput().get().getRepresentations()) {
                    map.computeIfAbsent(chemical.getChemical(), k -> new ArrayList<>()).add(recipe);
                }
            } else {
                withoutChemical.add(recipe);
            }
        }
        byChemical = map;
        noChemical = List.copyOf(withoutChemical);
        all = List.copyOf(recipes);
        MPPLMod.LOGGER.info("[mppl] processing 配方索引已重建：{} 条（{} 种化学品输入）", all.size(), map.size());
    }

    /** 化学品 + 物品是否命中某条配方 */
    public static ProcessingRecipe find(ChemicalStack chemical, ItemStack item) {
        if (item == null || item.isEmpty()) {
            return null;
        }
        List<ProcessingRecipe> candidates = chemical == null || chemical.isEmpty()
                ? noChemical : byChemical.get(chemical.getChemical());
        if (candidates == null) {
            return null;
        }
        for (ProcessingRecipe recipe : candidates) {
            if (recipe.matchesChemicalAndItem(chemical == null ? ChemicalStack.EMPTY : chemical, item)) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isInputItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (ProcessingRecipe recipe : all) {
            if (recipe.itemInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isInputChemical(Chemical chemical) {
        for (ProcessingRecipe recipe : all) {
            if (recipe.chemicalInput().isPresent()) {
                for (ChemicalStack representation : recipe.chemicalInput().get().getRepresentations()) {
                    if (representation.getChemical() == chemical) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isInputChemical(ChemicalStack stack) {
        return stack != null && !stack.isEmpty() && isInputChemical(stack.getChemical());
    }

    /** 只接受属于指定 scale（stellarator/tokamak）的配方所使用的输入化学品。 */
    public static boolean isInputChemical(Chemical chemical, String scale) {
        for (ProcessingRecipe recipe : all) {
            if (scale != null && !scale.equals(recipe.scale())) {
                continue;
            }
            if (recipe.chemicalInput().isPresent()) {
                for (ChemicalStack representation : recipe.chemicalInput().get().getRepresentations()) {
                    if (representation.getChemical() == chemical) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isOutputChemical(Chemical chemical) {
        for (ProcessingRecipe recipe : all) {
            if (recipe.chemicalOutput().isPresent() && recipe.chemicalOutput().get().getChemical() == chemical) {
                return true;
            }
        }
        return false;
    }

    public static List<ProcessingRecipe> all() {
        return all;
    }
}
