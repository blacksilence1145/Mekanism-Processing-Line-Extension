package com.mppl.api.v1;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Objects;

/**
 * One machine recipe in the public recipe catalog.
 *
 * @param targetId   logical target machine/category: MPPL series target ids (see MPPLApi.targetId)
 *                   or the native Mekanism/vanilla target id (e.g. mekanism:purifying, minecraft:smelting)
 * @param snapshotId recipe snapshot id at the time this entry was built
 */
public record MPPLRecipeEntry(ResourceLocation id, String targetId, ResourceLocation recipeType,
                              List<MPPLRecipeIngredient> inputs, List<MPPLRecipeStack> outputs,
                              String snapshotId) {
    public MPPLRecipeEntry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(targetId, "targetId");
        Objects.requireNonNull(recipeType, "recipeType");
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        Objects.requireNonNull(snapshotId, "snapshotId");
    }
}
