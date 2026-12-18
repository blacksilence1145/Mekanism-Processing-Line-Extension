package com.mppl.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.function.Supplier;

/** ProcessingRecipe 的序列化器；具体 RecipeType 由注册时注入。 */
public class ProcessingRecipeSerializer implements RecipeSerializer<ProcessingRecipe> {

    private final Supplier<RecipeType<ProcessingRecipe>> recipeType;

    public ProcessingRecipeSerializer(Supplier<RecipeType<ProcessingRecipe>> recipeType) {
        this.recipeType = recipeType;
    }

    @Override
    public MapCodec<ProcessingRecipe> codec() {
        return ProcessingRecipe.codec(recipeType.get());
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec() {
        return ProcessingRecipe.streamCodec(recipeType.get());
    }
}
