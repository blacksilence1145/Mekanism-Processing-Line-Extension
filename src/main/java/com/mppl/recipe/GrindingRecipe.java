package com.mppl.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 研磨配方：1 个矿物粉 + 1 个砂叶粉 → 1 个致密粉（基准输出 1；机器按研磨倍率放大）。
 *
 * <p>配方 JSON 字段与 Mekanism 的 Combiner 对齐（main_input / extra_input / output），
 * 但使用本模组自己的 {@code mekanism_processing_line_extension:grinding} 配方类型。</p>
 */
public class GrindingRecipe implements Recipe<RecipeInput> {

    public static final MapCodec<GrindingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ItemStackIngredient.CODEC.fieldOf("main_input").forGetter(GrindingRecipe::mainInput),
            ItemStackIngredient.CODEC.fieldOf("extra_input").forGetter(GrindingRecipe::extraInput),
            ItemStackCodecs.BIG_STACK.fieldOf("output").forGetter(GrindingRecipe::baseOutput)
    ).apply(instance, GrindingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GrindingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                ItemStackIngredient.STREAM_CODEC.encode(buf, recipe.mainInput);
                ItemStackIngredient.STREAM_CODEC.encode(buf, recipe.extraInput);
                ItemStackCodecs.STREAM.encode(buf, recipe.output);
            },
            buf -> new GrindingRecipe(
                    ItemStackIngredient.STREAM_CODEC.decode(buf),
                    ItemStackIngredient.STREAM_CODEC.decode(buf),
                    ItemStackCodecs.STREAM.decode(buf)
            ));

    private final ItemStackIngredient mainInput;
    private final ItemStackIngredient extraInput;
    private final ItemStack output;

    public GrindingRecipe(ItemStackIngredient mainInput, ItemStackIngredient extraInput, ItemStack output) {
        this.mainInput = mainInput;
        this.extraInput = extraInput;
        this.output = output;
    }

    public ItemStackIngredient mainInput() {
        return mainInput;
    }

    public ItemStackIngredient extraInput() {
        return extraInput;
    }

    public ItemStack baseOutput() {
        return output;
    }

    /** 主输入与额外输入同时匹配时的配方查找入口（供本模组研磨缓存调用）。 */
    public boolean test(ItemStack main, ItemStack extra) {
        return mainInput.test(main) && extraInput.test(extra);
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return output.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return output.copy();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(RecipeInput input) {
        return NonNullList.create();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return MPPLRegistration.GRINDING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return MPPLRegistration.GRINDING_TYPE.get();
    }
}
