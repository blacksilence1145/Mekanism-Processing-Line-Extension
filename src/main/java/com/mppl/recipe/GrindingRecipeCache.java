package com.mppl.recipe;

import com.mppl.registration.MPPLRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 研磨配方缓存。
 *
 * <p>配方数量只有每种矿一条（当前最多 56 条），线性查找足够；按配方 ID 排序保证多列工厂
 * 在存在重复配方时的确定性。与现有 ProcessingRecipeCache/ExtractingRecipeCache 一样在
 * 服务器启动与数据重载后重建。</p>
 */
public final class GrindingRecipeCache {

    private static volatile List<GrindingRecipe> recipes = List.of();

    private GrindingRecipeCache() {
    }

    public static void rebuild(RecipeManager manager) {
        if (manager == null) {
            recipes = List.of();
            return;
        }
        try {
            List<RecipeHolder<GrindingRecipe>> holders =
                    new ArrayList<>(manager.getAllRecipesFor(MPPLRegistration.GRINDING_TYPE.get()));
            holders.sort(Comparator.comparing(holder -> holder.id()));
            List<GrindingRecipe> rebuilt = new ArrayList<>(holders.size());
            for (RecipeHolder<GrindingRecipe> holder : holders) {
                rebuilt.add(holder.value());
            }
            recipes = List.copyOf(rebuilt);
        } catch (RuntimeException error) {
            recipes = List.of();
        }
    }

    public static List<GrindingRecipe> all() {
        return recipes;
    }

    public static GrindingRecipe find(ItemStack main, ItemStack extra) {
        if (main == null || main.isEmpty() || extra == null || extra.isEmpty()) {
            return null;
        }
        if (isEternalCatalyst(extra)) {
            ItemStack sandleaf = new ItemStack(MPPLRegistration.SANDLEAF_DUST.get());
            for (GrindingRecipe recipe : recipes) {
                if (recipe.mainInput().test(main) && recipe.extraInput().test(sandleaf)) {
                    return recipe;
                }
            }
            return null;
        }
        for (GrindingRecipe recipe : recipes) {
            if (recipe.test(main, extra)) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isEternalCatalyst(ItemStack stack) {
        return stack != null && stack.is(MPPLRegistration.ETERNAL_SANDLEAF_DUST.get());
    }

    public static boolean isMainInput(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (GrindingRecipe recipe : recipes) {
            if (recipe.mainInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isExtraInput(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (isEternalCatalyst(stack)) {
            return true;
        }
        for (GrindingRecipe recipe : recipes) {
            if (recipe.extraInput().testType(stack)) {
                return true;
            }
        }
        return false;
    }
}
