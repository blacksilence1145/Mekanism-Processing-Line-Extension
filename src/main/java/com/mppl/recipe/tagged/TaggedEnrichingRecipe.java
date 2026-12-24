package com.mppl.recipe.tagged;

import com.mppl.registration.MPPLRegistration;
import mekanism.api.recipes.basic.BasicEnrichingRecipe;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.common.registries.MekanismItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Collections;
import java.util.List;

public class TaggedEnrichingRecipe extends BasicEnrichingRecipe implements TaggedOutputRecipe {

    protected final ItemStackIngredient output;
    protected final String scale;

    public TaggedEnrichingRecipe(ItemStackIngredient input, ItemStackIngredient output, String scale) {
        super(input, MekanismItems.ATOMIC_ALLOY.asStack());
        this.output = output;
        this.scale = scale;
    }

    @SuppressWarnings("unchecked")
    @Override
    public RecipeSerializer<BasicEnrichingRecipe> getSerializer() {
        return (RecipeSerializer<BasicEnrichingRecipe>) (RecipeSerializer<?>) MPPLRegistration.TAG_ENRICHING_SERIALIZER.get();
    }

    @Override
    public ItemStackIngredient getTaggedResult() {
        return this.output;
    }

    @Override
    public String scale() {
        return this.scale;
    }

    @Override
    public ItemStack getOutput(ItemStack input) {
        return this.getItemStackResult().copy();
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider provider) {
        return this.getItemStackResult().copy();
    }

    @Override
    public List<ItemStack> getOutputDefinition() {
        return Collections.singletonList(this.getItemStackResult());
    }

    @Override
    public ItemStack getOutputRaw() {
        return this.getItemStackResult();
    }
}
