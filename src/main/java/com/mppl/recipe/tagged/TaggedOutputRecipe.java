package com.mppl.recipe.tagged;

import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.world.item.ItemStack;

public interface TaggedOutputRecipe {

    ItemStackIngredient getTaggedResult();

    String scale();

    default ItemStack getItemStackResult() {
        return TagOutputResolver.resolve(getTaggedResult(), scale());
    }
}
