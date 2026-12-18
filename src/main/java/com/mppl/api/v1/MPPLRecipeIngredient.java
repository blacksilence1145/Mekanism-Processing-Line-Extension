package com.mppl.api.v1;

import java.util.List;
import java.util.Objects;

/**
 * One recipe input. {@code alternatives} is non-empty and every entry has the same
 * kind and amount; tag-based ingredients expose all resolved concrete options.
 */
public record MPPLRecipeIngredient(MPPLRecipeStackType type, long amount, List<MPPLRecipeStack> alternatives) {
    public MPPLRecipeIngredient {
        Objects.requireNonNull(type, "type");
        if (amount < 1) {
            throw new IllegalArgumentException("amount must be >= 1");
        }
        if (alternatives == null || alternatives.isEmpty()) {
            throw new IllegalArgumentException("alternatives must not be empty");
        }
        alternatives = List.copyOf(alternatives);
    }

    public MPPLRecipeStack primary() {
        return alternatives.get(0);
    }
}
