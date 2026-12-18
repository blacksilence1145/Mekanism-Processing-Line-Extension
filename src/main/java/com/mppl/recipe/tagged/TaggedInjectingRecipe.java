package com.mppl.recipe.tagged;

import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicInjectingRecipe;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.common.registries.MekanismItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Collections;
import java.util.List;

public class TaggedInjectingRecipe extends BasicInjectingRecipe implements TaggedOutputRecipe {

    protected final ItemStackIngredient output;
    protected final String scale;

    public TaggedInjectingRecipe(ItemStackIngredient itemInput, ChemicalStackIngredient chemicalInput,
                       ItemStackIngredient output, boolean perTickUsage, String scale) {
        super(itemInput, chemicalInput, MekanismItems.ATOMIC_ALLOY.asStack(), perTickUsage);
        this.output = output;
        this.scale = scale;
    }

    @SuppressWarnings("unchecked")
    @Override
    public RecipeSerializer<BasicInjectingRecipe> getSerializer() {
        return (RecipeSerializer<BasicInjectingRecipe>) (RecipeSerializer<?>) MPPLRegistration.TAG_INJECTING_SERIALIZER.get();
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
    public ItemStack getOutput(ItemStack inputItem, ChemicalStack inputChemical) {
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
