package com.mppl.recipe;

import com.mppl.MPPLMod;
import fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;

/** 无限矿石再处理配方索引（mekanismelements:infinity_ore_reprocessing）。 */
public final class ReprocessingRecipeCache {

    private static volatile List<InfinityOreReprocessingRecipe> all = List.of();
    private static volatile RecipeType<InfinityOreReprocessingRecipe> type;

    private ReprocessingRecipeCache() {
    }

    @SuppressWarnings("unchecked")
    public static RecipeType<InfinityOreReprocessingRecipe> type() {
        if (type == null) {
            var found = BuiltInRegistries.RECIPE_TYPE.get(
                    ResourceLocation.fromNamespaceAndPath("mekanismelements", "infinity_ore_reprocessing"));
            if (found instanceof RecipeType<?> recipeType) {
                type = (RecipeType<InfinityOreReprocessingRecipe>) recipeType;
            }
        }
        return type;
    }

    public static void rebuild(RecipeManager manager) {
        try {
            RecipeType<InfinityOreReprocessingRecipe> t = type();
            if (manager == null || t == null) {
                all = List.of();
                return;
            }
            List<InfinityOreReprocessingRecipe> list = new ArrayList<>();
            for (RecipeHolder<InfinityOreReprocessingRecipe> holder : manager.getAllRecipesFor(t)) {
                list.add(holder.value());
            }
            all = List.copyOf(list);
            MPPLMod.LOGGER.info("[mppl] 再处理配方索引已重建：{} 条", all.size());
        } catch (Throwable throwable) {
            all = List.of();
            MPPLMod.LOGGER.warn("[mppl] 再处理配方索引重建失败（mekanismelements 可能未安装）：{}", throwable.toString());
        }
    }

    public static List<InfinityOreReprocessingRecipe> all() {
        return all;
    }

    public static InfinityOreReprocessingRecipe find(ChemicalStack chemical, ItemStack item) {
        if (item == null || item.isEmpty() || chemical == null || chemical.isEmpty()) {
            return null;
        }
        for (InfinityOreReprocessingRecipe recipe : all) {
            try {
                if (!recipe.getItemInput().testType(item)) {
                    continue;
                }
                boolean chemicalMatches = false;
                for (ChemicalStack representation : recipe.getChemicalInput().getRepresentations()) {
                    if (representation.getChemical() == chemical.getChemical()) {
                        chemicalMatches = true;
                        break;
                    }
                }
                if (chemicalMatches) {
                    return recipe;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static boolean isInputItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (InfinityOreReprocessingRecipe recipe : all) {
            if (recipe.getItemInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isInputChemical(Chemical chemical) {
        if (chemical == null) {
            return false;
        }
        for (InfinityOreReprocessingRecipe recipe : all) {
            try {
                for (ChemicalStack representation : recipe.getChemicalInput().getRepresentations()) {
                    if (representation.getChemical() == chemical) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    public static boolean isInputChemical(ChemicalStack stack) {
        return stack != null && !stack.isEmpty() && isInputChemical(stack.getChemical());
    }
}
