package com.mppl.recipe.tagged;

import com.mppl.MPPLConfig;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.List;

/** 解析标签输出：按 general.recipeOutputPriority 选择物品，并按倍矿系数缩放数量。 */
public final class TagOutputResolver {

    private static final List<String> DEFAULT_PRIORITY = List.of("minecraft", "kubejs", "alltheores", "neoecoae", "modern_industrialization");

    public static ItemStack resolve(ItemStackIngredient ingredient, String scale) {
        List<ItemStack> representations = ingredient.getRepresentations();
        ItemStack best = representations.stream()
                .filter(stack -> !stack.isEmpty())
                .min(TagOutputResolver::compareStacks)
                .orElse(ItemStack.EMPTY);
        if (best.isEmpty()) {
            return ItemStack.EMPTY;
        }
        long count = scaledLong(Math.max(1, best.getCount()), scale);
        return best.copyWithCount((int) Math.max(1L, Math.min(Integer.MAX_VALUE, count)));
    }

    public static int compareStacks(ItemStack first, ItemStack second) {
        ResourceLocation a = BuiltInRegistries.ITEM.getKey(first.getItem());
        ResourceLocation b = BuiltInRegistries.ITEM.getKey(second.getItem());
        if (a == null || b == null) {
            return 0;
        }
        int ia = priorityIndex(a.getNamespace());
        int ib = priorityIndex(b.getNamespace());
        return ia != ib ? Integer.compare(ia, ib) : a.compareNamespaced(b);
    }

    public static int priorityIndex(String namespace) {
        List<String> list = MPPLConfig.recipeOutputPriority();
        if (list == null || list.isEmpty()) {
            list = DEFAULT_PRIORITY;
        }
        if (MPPLRegistration.MODID.equals(namespace)) {
            return list.size() + 1;
        }
        int index = list.indexOf(namespace);
        return index == -1 ? list.size() : index;
    }

    public static long multiplier(String scale) {
        if (scale == null) {
            return 1L;
        }
        return switch (scale) {
            case "enriching", "enrichment" -> MPPLConfig.enrichingMultiplier();
            case "purifying", "purification" -> MPPLConfig.purifyingMultiplier();
            case "injecting", "injection" -> MPPLConfig.injectingMultiplier();
            case "dissolving", "dissolution" -> MPPLConfig.dissolvingMultiplier();
            case "oleum_dissolving", "oleumDissolving" -> MPPLConfig.oleumDissolvingMultiplier();
            case "oleum_ratio", "oleumRatio" -> MPPLConfig.oleumDissolvingRatio();
            default -> 1L;
        };
    }

    public static long scaledLong(long base, String scale) {
        long multiplier = multiplier(scale);
        if (base > Long.MAX_VALUE / multiplier) {
            return Long.MAX_VALUE;
        }
        return base * multiplier;
    }

    private TagOutputResolver() {
    }
}
