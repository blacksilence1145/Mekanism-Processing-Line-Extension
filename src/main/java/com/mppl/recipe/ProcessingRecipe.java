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

import java.util.Optional;

/**
 * 通用产线配方：可选的流体输入、可选的化学品输入、物品输入，以及可选的物品/化学品输出。
 *
 * <p>{@code scale} 字段决定输出数值是否按 config 的倍矿系数缩放：
 * <ul>
 *   <li>{@code tokamak}：化学品输出（等离子体）按托卡马克倍矿系数缩放；</li>
 *   <li>{@code stellarator}：物品输出（残片）按仿星器高能反应系数缩放；</li>
 *   <li>{@code fixed}（默认）：不缩放。</li>
 * </ul>
 * 配方里存的是基准值，{@link #itemOutput()}/{@link #chemicalOutput()} 返回缩放后的实际值。</p>
 */
public class ProcessingRecipe implements Recipe<RecipeInput> {

    public static MapCodec<ProcessingRecipe> codec(RecipeType<ProcessingRecipe> recipeType) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                FluidStackIngredient.CODEC.optionalFieldOf("fluid_input").forGetter(ProcessingRecipe::fluidInput),
                ChemicalStackIngredient.CODEC.optionalFieldOf("chemical_input").forGetter(ProcessingRecipe::chemicalInput),
                ItemStackIngredient.CODEC.fieldOf("item_input").forGetter(ProcessingRecipe::itemInput),
                ItemStackCodecs.CODEC.optionalFieldOf("item_output").forGetter(ProcessingRecipe::baseItemOutput),
                ChemicalStack.CODEC.optionalFieldOf("chemical_output").forGetter(ProcessingRecipe::baseChemicalOutput),
                Codec.STRING.optionalFieldOf("scale", "fixed").forGetter(ProcessingRecipe::scale)
        ).apply(instance, (fluidInput, chemicalInput, itemInput, itemOutput, chemicalOutput, scale) ->
                new ProcessingRecipe(fluidInput, chemicalInput, itemInput, itemOutput, chemicalOutput, scale, recipeType)));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec(RecipeType<ProcessingRecipe> recipeType) {
        return StreamCodec.of(
                (buf, recipe) -> {
                    buf.writeBoolean(recipe.fluidInput.isPresent());
                    recipe.fluidInput.ifPresent(input -> FluidStackIngredient.STREAM_CODEC.encode(buf, input));
                    buf.writeBoolean(recipe.chemicalInput.isPresent());
                    recipe.chemicalInput.ifPresent(input -> ChemicalStackIngredient.STREAM_CODEC.encode(buf, input));
                    ItemStackIngredient.STREAM_CODEC.encode(buf, recipe.itemInput);
                    buf.writeBoolean(recipe.itemOutput.isPresent());
                    recipe.itemOutput.ifPresent(stack -> ItemStackCodecs.STREAM.encode(buf, stack));
                    buf.writeBoolean(recipe.chemicalOutput.isPresent());
                    recipe.chemicalOutput.ifPresent(stack -> ChemicalStack.STREAM_CODEC.encode(buf, stack));
                    ByteBufCodecs.STRING_UTF8.encode(buf, recipe.scale);
                },
                buf -> new ProcessingRecipe(
                        buf.readBoolean() ? Optional.of(FluidStackIngredient.STREAM_CODEC.decode(buf)) : Optional.empty(),
                        buf.readBoolean() ? Optional.of(ChemicalStackIngredient.STREAM_CODEC.decode(buf)) : Optional.empty(),
                        ItemStackIngredient.STREAM_CODEC.decode(buf),
                        buf.readBoolean() ? Optional.of(ItemStackCodecs.STREAM.decode(buf)) : Optional.empty(),
                        buf.readBoolean() ? Optional.of(ChemicalStack.STREAM_CODEC.decode(buf)) : Optional.empty(),
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        recipeType
                ));
    }

    private final Optional<FluidStackIngredient> fluidInput;
    private final Optional<ChemicalStackIngredient> chemicalInput;
    private final ItemStackIngredient itemInput;
    private final Optional<ItemStack> itemOutput;
    private final Optional<ChemicalStack> chemicalOutput;
    private final String scale;
    private final RecipeType<ProcessingRecipe> recipeType;

    public ProcessingRecipe(Optional<FluidStackIngredient> fluidInput, Optional<ChemicalStackIngredient> chemicalInput,
                            ItemStackIngredient itemInput, Optional<ItemStack> itemOutput,
                            Optional<ChemicalStack> chemicalOutput, String scale,
                            RecipeType<ProcessingRecipe> recipeType) {
        this.fluidInput = fluidInput;
        this.chemicalInput = chemicalInput;
        this.itemInput = itemInput;
        this.itemOutput = itemOutput;
        this.chemicalOutput = chemicalOutput;
        this.scale = scale == null ? "fixed" : scale;
        this.recipeType = java.util.Objects.requireNonNull(recipeType, "recipeType");
    }

    public Optional<FluidStackIngredient> fluidInput() {
        return fluidInput;
    }

    public Optional<ChemicalStackIngredient> chemicalInput() {
        return chemicalInput;
    }

    public ItemStackIngredient itemInput() {
        return itemInput;
    }

    /** 配方 JSON 里的基准物品输出（不缩放） */
    public Optional<ItemStack> baseItemOutput() {
        return itemOutput;
    }

    /** 配方 JSON 里的基准化学品输出（不缩放） */
    public Optional<ChemicalStack> baseChemicalOutput() {
        return chemicalOutput;
    }

    public String scale() {
        return scale;
    }

    /** 实际生效的物品输出（按 config 缩放） */
    public Optional<ItemStack> itemOutput() {
        return itemOutput.map(stack -> {
            if (!"cracking".equals(scale) && !"stellarator".equals(scale)) {
                return stack;
            }
            int count = (int) Math.max(1L, RecipeScaling.scale(scale, stack.getCount()));
            return stack.copyWithCount(count);
        });
    }

    /** 实际生效的化学品输出（按 config 缩放） */
    public Optional<ChemicalStack> chemicalOutput() {
        return chemicalOutput.map(stack -> {
            if (!"plasma_ionizing".equals(scale) && !"plasmaIonizing".equals(scale)
                    && !"tokamak".equals(scale)) {
                return stack;
            }
            long amount = Math.max(1L, RecipeScaling.scale(scale, stack.getAmount()));
            return stack.copyWithAmount(amount);
        });
    }

    /** 化学品 + 物品是否匹配（不校验流体） */
    public boolean matchesChemicalAndItem(ChemicalStack chemical, ItemStack item) {
        return chemicalInput.map(input -> input.test(chemical)).orElse(true) && itemInput.test(item);
    }

    public boolean hasFluidInput() {
        return fluidInput.isPresent();
    }

    public boolean hasChemicalOutput() {
        return chemicalOutput.isPresent();
    }

    public boolean hasItemOutput() {
        return itemOutput.isPresent();
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return itemOutput().orElse(ItemStack.EMPTY).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return itemOutput().orElse(ItemStack.EMPTY);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(RecipeInput input) {
        return NonNullList.create();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        if (recipeType == MPPLRegistration.CRACKING_TYPE.get()) {
            return MPPLRegistration.CRACKING_SERIALIZER.get();
        }
        return MPPLRegistration.PLASMA_IONIZING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return recipeType;
    }
}
