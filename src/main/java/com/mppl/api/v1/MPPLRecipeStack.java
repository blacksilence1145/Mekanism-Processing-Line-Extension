package com.mppl.api.v1;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

public record MPPLRecipeStack(MPPLRecipeStackType type, ResourceLocation id, long amount) {
    public MPPLRecipeStack {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");
        if (amount < 1) {
            throw new IllegalArgumentException("amount must be >= 1");
        }
    }
}
