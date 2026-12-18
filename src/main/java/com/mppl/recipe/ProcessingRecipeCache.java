package com.mppl.recipe;

import com.mppl.MPPLMod;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 倍产线通用配方索引：cracking / plasma_ionizing 各自按 RecipeType 建立独立缓存。 */
public final class ProcessingRecipeCache {

    private record Cache(Map<Chemical, List<ProcessingRecipe>> byChemical,
                         List<ProcessingRecipe> noChemical,
                         List<ProcessingRecipe> all) {
    }

    private static final Cache EMPTY = new Cache(Map.of(), List.of(), List.of());
    private static volatile Map<RecipeType<ProcessingRecipe>, Cache> caches = Map.of();

    private ProcessingRecipeCache() {
    }

    private static List<RecipeType<ProcessingRecipe>> types() {
        return List.of(MPPLRegistration.CRACKING_TYPE.get(), MPPLRegistration.PLASMA_IONIZING_TYPE.get());
    }

    public static void rebuild(RecipeManager manager) {
        if (manager == null) {
            caches = Map.of();
            return;
        }
        Map<RecipeType<ProcessingRecipe>, Cache> next = new HashMap<>();
        for (RecipeType<ProcessingRecipe> type : types()) {
            next.put(type, build(manager, type));
        }
        caches = Map.copyOf(next);
    }

    private static Cache build(RecipeManager manager, RecipeType<ProcessingRecipe> type) {
        List<ProcessingRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<ProcessingRecipe> holder : manager.getAllRecipesFor(type)) {
            recipes.add(holder.value());
        }
        Map<Chemical, List<ProcessingRecipe>> byChemical = new HashMap<>();
        List<ProcessingRecipe> noChemical = new ArrayList<>();
        for (ProcessingRecipe recipe : recipes) {
            if (recipe.chemicalInput().isPresent()) {
                for (ChemicalStack chemical : recipe.chemicalInput().get().getRepresentations()) {
                    byChemical.computeIfAbsent(chemical.getChemical(), k -> new ArrayList<>()).add(recipe);
                }
            } else {
                noChemical.add(recipe);
            }
        }
        Map<Chemical, List<ProcessingRecipe>> immutable = new HashMap<>();
        byChemical.forEach((chemical, list) -> immutable.put(chemical, List.copyOf(list)));
        Cache cache = new Cache(Map.copyOf(immutable), List.copyOf(noChemical), List.copyOf(recipes));
        MPPLMod.LOGGER.info("[mppl] {} 配方索引已重建：{} 条（{} 种化学品输入）",
                BuiltInRegistries.RECIPE_TYPE.getKey(type), cache.all().size(), cache.byChemical().size());
        return cache;
    }

    private static Cache cache(RecipeType<ProcessingRecipe> type) {
        return caches.getOrDefault(type, EMPTY);
    }

    /** 化学品 + 物品是否命中指定系列配方。 */
    public static ProcessingRecipe find(RecipeType<ProcessingRecipe> type, ChemicalStack chemical, ItemStack item) {
        if (item == null || item.isEmpty()) {
            return null;
        }
        Cache cache = cache(type);
        List<ProcessingRecipe> candidates = chemical == null || chemical.isEmpty()
                ? cache.noChemical() : cache.byChemical().get(chemical.getChemical());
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

    public static boolean isInputItem(RecipeType<ProcessingRecipe> type, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (ProcessingRecipe recipe : cache(type).all()) {
            if (recipe.itemInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isInputChemical(RecipeType<ProcessingRecipe> type, Chemical chemical) {
        if (chemical == null) {
            return false;
        }
        for (ProcessingRecipe recipe : cache(type).all()) {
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

    public static boolean isInputChemical(RecipeType<ProcessingRecipe> type, ChemicalStack stack) {
        return stack != null && !stack.isEmpty() && isInputChemical(type, stack.getChemical());
    }

    public static List<ProcessingRecipe> all(RecipeType<ProcessingRecipe> type) {
        return cache(type).all();
    }
}
