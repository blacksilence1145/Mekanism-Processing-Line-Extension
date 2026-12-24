package com.mppl.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

/** GrindingRecipe 的序列化器。 */
public class GrindingRecipeSerializer implements RecipeSerializer<GrindingRecipe> {

    @Override
    public MapCodec<GrindingRecipe> codec() {
        return GrindingRecipe.CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, GrindingRecipe> streamCodec() {
        return GrindingRecipe.STREAM_CODEC;
    }
}
