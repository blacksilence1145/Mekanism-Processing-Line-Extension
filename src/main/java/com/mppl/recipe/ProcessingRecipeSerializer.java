package com.mppl.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

public class ProcessingRecipeSerializer implements RecipeSerializer<ProcessingRecipe> {

    @Override
    public MapCodec<ProcessingRecipe> codec() {
        return ProcessingRecipe.CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec() {
        return ProcessingRecipe.STREAM_CODEC;
    }
}
