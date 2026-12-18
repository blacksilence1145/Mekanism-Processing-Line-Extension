package com.mppl.recipe.tagged;

import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Collections;
import java.util.List;

/** 溶解配方：输出污浊浆液的数量按 dissolutionMultiplier 缩放。 */
public class ScaledDissolutionRecipe extends BasicChemicalDissolutionRecipe {

    private final String scale;

    public ScaledDissolutionRecipe(ItemStackIngredient itemInput, ChemicalStackIngredient chemicalInput,
                                   ChemicalStack output, boolean perTickUsage, String scale) {
        super(itemInput, chemicalInput, output, perTickUsage);
        this.scale = scale;
    }

    public String scale() {
        return this.scale;
    }

    /** 网络同步/编码时使用未缩放的基础输出量，避免客户端重复缩放。 */
    public ChemicalStack baseOutput() {
        return this.output;
    }

    @SuppressWarnings("unchecked")
    @Override
    public RecipeSerializer<BasicChemicalDissolutionRecipe> getSerializer() {
        return (RecipeSerializer<BasicChemicalDissolutionRecipe>) (RecipeSerializer<?>)
                MPPLRegistration.TAG_DISSOLUTION_SERIALIZER.get();
    }

    @Override
    public ChemicalStack getOutput(ItemStack input, ChemicalStack chemical) {
        return this.getOutputRaw().copy();
    }

    @Override
    public List<ChemicalStack> getOutputDefinition() {
        return Collections.singletonList(this.getOutputRaw());
    }

    @Override
    public ChemicalStack getOutputRaw() {
        long amount = TagOutputResolver.scaledLong(Math.max(1L, this.output.getAmount()), this.scale);
        return this.output.copyWithAmount(Math.max(1L, amount));
    }
}
