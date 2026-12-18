package com.mppl.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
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
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 化学浸出器配方：1 液体输入 + 1 化学品输入 + 1 物品输入 -> 1 物品输出。
 *
 * <p>{@code scale} 字段：{@code leaching} 表示输出数量按 config 的浸出倍矿系数缩放
 * （基准：1 原矿 → 25 污浊晶体；粗矿 3→50、粗矿块 1→150）；{@code fixed}（默认）不缩放。</p>
 */
public class ExtractingRecipe implements Recipe<RecipeInput> {

    public static final MapCodec<ExtractingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidStackIngredient.CODEC.fieldOf("fluid_input").forGetter(ExtractingRecipe::fluidInput),
            ChemicalStackIngredient.CODEC.fieldOf("chemical_input").forGetter(ExtractingRecipe::chemicalInput),
            ItemStackIngredient.CODEC.fieldOf("item_input").forGetter(ExtractingRecipe::itemInput),
            ItemStackCodecs.BIG_STACK.fieldOf("output").forGetter(ExtractingRecipe::baseOutput),
            Codec.STRING.optionalFieldOf("scale", "fixed").forGetter(ExtractingRecipe::scale)
    ).apply(instance, ExtractingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ExtractingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                FluidStackIngredient.STREAM_CODEC.encode(buf, recipe.fluidInput);
                ChemicalStackIngredient.STREAM_CODEC.encode(buf, recipe.chemicalInput);
                ItemStackIngredient.STREAM_CODEC.encode(buf, recipe.itemInput);
                ItemStackCodecs.STREAM.encode(buf, recipe.output);
                ByteBufCodecs.STRING_UTF8.encode(buf, recipe.scale);
            },
            buf -> new ExtractingRecipe(
                    FluidStackIngredient.STREAM_CODEC.decode(buf),
                    ChemicalStackIngredient.STREAM_CODEC.decode(buf),
                    ItemStackIngredient.STREAM_CODEC.decode(buf),
                    ItemStackCodecs.STREAM.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)
            ));

    private final FluidStackIngredient fluidInput;
    private final ChemicalStackIngredient chemicalInput;
    private final ItemStackIngredient itemInput;
    private final ItemStack output;
    private final String scale;

    public ExtractingRecipe(FluidStackIngredient fluidInput, ChemicalStackIngredient chemicalInput,
                            ItemStackIngredient itemInput, ItemStack output, String scale) {
        this.fluidInput = fluidInput;
        this.chemicalInput = chemicalInput;
        this.itemInput = itemInput;
        this.output = output;
        this.scale = scale == null ? "fixed" : scale;
    }

    public FluidStackIngredient fluidInput() {
        return fluidInput;
    }

    public ChemicalStackIngredient chemicalInput() {
        return chemicalInput;
    }

    public ItemStackIngredient itemInput() {
        return itemInput;
    }

    /** 配方 JSON 里的基准输出（不缩放） */
    public ItemStack baseOutput() {
        return output;
    }

    public String scale() {
        return scale;
    }

    /** 实际生效的输出（浸出配方按 config 倍矿系数缩放） */
    public ItemStack output() {
        if (!"leaching".equals(scale)) {
            return output;
        }
        int count = (int) Math.max(1L, RecipeScaling.scale("leaching", output.getCount()));
        return output.copyWithCount(count);
    }

    /** 三输入是否同时匹配 */
    public boolean matches(FluidStack fluid, ChemicalStack chemical, ItemStack item) {
        return fluidInput.test(fluid) && chemicalInput.test(chemical) && itemInput.test(item);
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return output().copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return output();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(RecipeInput input) {
        return NonNullList.create();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return MPPLRegistration.EXTRACTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return MPPLRegistration.EXTRACTING_TYPE.get();
    }
}
