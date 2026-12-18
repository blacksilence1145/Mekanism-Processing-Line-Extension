package com.mppl.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

/** ExtractingRecipe 的序列化器（自己的配方类型对应的序列化器） */
public class ExtractingRecipeSerializer implements RecipeSerializer<ExtractingRecipe> {

    @Override
    public MapCodec<ExtractingRecipe> codec() {
        return ExtractingRecipe.CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ExtractingRecipe> streamCodec() {
        return ExtractingRecipe.STREAM_CODEC;
    }
}
