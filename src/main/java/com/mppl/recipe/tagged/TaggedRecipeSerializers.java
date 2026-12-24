package com.mppl.recipe.tagged;

import com.mojang.datafixers.util.Function3;
import com.mojang.datafixers.util.Function5;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicChemicalCrystallizerRecipe;
import mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe;
import mekanism.api.recipes.basic.BasicItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.basic.BasicItemStackToItemStackRecipe;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import mekanism.common.recipe.serializer.MekanismRecipeSerializer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class TaggedRecipeSerializers {

    public static <R extends BasicItemStackToItemStackRecipe & TaggedOutputRecipe> MekanismRecipeSerializer<R> itemToTaggedOutput(
            Function3<ItemStackIngredient, ItemStackIngredient, String, R> factory) {
        return new MekanismRecipeSerializer<>(
                RecordCodecBuilder.mapCodec(instance -> instance.group(
                        ItemStackIngredient.CODEC.fieldOf("input").forGetter(R::getInput),
                        ItemStackIngredient.CODEC.fieldOf("output").forGetter(R::getTaggedResult),
                        Codec.STRING.fieldOf("scale").forGetter(R::scale)
                ).apply(instance, factory)),
                StreamCodec.composite(
                        ItemStackIngredient.STREAM_CODEC, R::getInput,
                        ItemStackIngredient.STREAM_CODEC, R::getTaggedResult,
                        ByteBufCodecs.STRING_UTF8, R::scale,
                        factory));
    }

    public static <R extends BasicItemStackChemicalToItemStackRecipe & TaggedOutputRecipe> MekanismRecipeSerializer<R> itemChemicalToTaggedOutput(
            Function5<ItemStackIngredient, ChemicalStackIngredient, ItemStackIngredient, Boolean, String, R> factory) {
        return new MekanismRecipeSerializer<>(
                RecordCodecBuilder.mapCodec(instance -> instance.group(
                        ItemStackIngredient.CODEC.fieldOf("item_input").forGetter(R::getItemInput),
                        IngredientCreatorAccess.chemicalStack().codec().fieldOf("chemical_input").forGetter(R::getChemicalInput),
                        ItemStackIngredient.CODEC.fieldOf("output").forGetter(R::getTaggedResult),
                        Codec.BOOL.fieldOf("per_tick_usage").forGetter(R::perTickUsage),
                        Codec.STRING.fieldOf("scale").forGetter(R::scale)
                ).apply(instance, factory)),
                StreamCodec.composite(
                        ItemStackIngredient.STREAM_CODEC, R::getItemInput,
                        IngredientCreatorAccess.chemicalStack().streamCodec(), R::getChemicalInput,
                        ItemStackIngredient.STREAM_CODEC, R::getTaggedResult,
                        ByteBufCodecs.BOOL, R::perTickUsage,
                        ByteBufCodecs.STRING_UTF8, R::scale,
                        factory));
    }

    public static MekanismRecipeSerializer<TaggedCrystallizingRecipe> crystallizing(
            Function3<ChemicalStackIngredient, ItemStackIngredient, String, TaggedCrystallizingRecipe> factory) {
        return new MekanismRecipeSerializer<>(
                RecordCodecBuilder.mapCodec(instance -> instance.group(
                        IngredientCreatorAccess.chemicalStack().codec().fieldOf("input").forGetter(BasicChemicalCrystallizerRecipe::getInput),
                        ItemStackIngredient.CODEC.fieldOf("output").forGetter(TaggedCrystallizingRecipe::getTaggedResult),
                        Codec.STRING.fieldOf("scale").forGetter(TaggedCrystallizingRecipe::scale)
                ).apply(instance, factory)),
                StreamCodec.composite(
                        IngredientCreatorAccess.chemicalStack().streamCodec(), BasicChemicalCrystallizerRecipe::getInput,
                        ItemStackIngredient.STREAM_CODEC, TaggedCrystallizingRecipe::getTaggedResult,
                        ByteBufCodecs.STRING_UTF8, TaggedCrystallizingRecipe::scale,
                        factory));
    }

    public static MekanismRecipeSerializer<ScaledDissolutionRecipe> dissolution(
            Function5<ItemStackIngredient, ChemicalStackIngredient, ChemicalStack, Boolean, String, ScaledDissolutionRecipe> factory) {
        return new MekanismRecipeSerializer<>(
                RecordCodecBuilder.mapCodec(instance -> instance.group(
                        ItemStackIngredient.CODEC.fieldOf("item_input").forGetter(BasicChemicalDissolutionRecipe::getItemInput),
                        IngredientCreatorAccess.chemicalStack().codec().fieldOf("chemical_input").forGetter(BasicChemicalDissolutionRecipe::getChemicalInput),
                        ChemicalStack.CODEC.fieldOf("output").forGetter(ScaledDissolutionRecipe::baseOutput),
                        Codec.BOOL.fieldOf("per_tick_usage").forGetter(BasicChemicalDissolutionRecipe::perTickUsage),
                        Codec.STRING.fieldOf("scale").forGetter(ScaledDissolutionRecipe::scale)
                ).apply(instance, factory)),
                StreamCodec.composite(
                        ItemStackIngredient.STREAM_CODEC, BasicChemicalDissolutionRecipe::getItemInput,
                        IngredientCreatorAccess.chemicalStack().streamCodec(), BasicChemicalDissolutionRecipe::getChemicalInput,
                        ChemicalStack.STREAM_CODEC, ScaledDissolutionRecipe::baseOutput,
                        ByteBufCodecs.BOOL, BasicChemicalDissolutionRecipe::perTickUsage,
                        ByteBufCodecs.STRING_UTF8, ScaledDissolutionRecipe::scale,
                        factory));
    }

    private TaggedRecipeSerializers() {
    }
}
