package com.mppl.recipe;

import fixdol.mekanismelements.api.recipes.AdsorptionRecipe;
import fixdol.mekanismelements.common.recipe.MSRecipeType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Cache for MekanismElements' {@code adsorption} recipes (seawater and high-purity xenon).
 * The recipe type is still owned by MekanismElements; this cache only avoids re-scanning the
 * recipe manager for every factory column on every tick.
 */
public final class AdsorptionRecipeCache {

    private static volatile List<AdsorptionRecipe> all = List.of();

    private AdsorptionRecipeCache() {
    }

    public static void rebuild(RecipeManager manager) {
        List<AdsorptionRecipe> recipes = new ArrayList<>();
        var type = MSRecipeType.ADSORPTION.getMSRecipeType();
        for (RecipeHolder<AdsorptionRecipe> holder : manager.getAllRecipesFor(type)) {
            recipes.add(holder.value());
        }
        all = List.copyOf(recipes);
    }

    public static List<AdsorptionRecipe> all() {
        return all;
    }

    public static AdsorptionRecipe find(FluidStack fluid, ItemStack item) {
        if (fluid == null || fluid.isEmpty() || item == null || item.isEmpty()) {
            return null;
        }
        for (AdsorptionRecipe recipe : all) {
            if (recipe.test(item, fluid)) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isInputFluid(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (AdsorptionRecipe recipe : all) {
            if (recipe.getFluidInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isInputItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (AdsorptionRecipe recipe : all) {
            if (recipe.getItemInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }
}
