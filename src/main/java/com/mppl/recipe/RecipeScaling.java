package com.mppl.recipe;

import com.mppl.MPPLConfig;

/**
 * Recipe output scaling for the config ore multipliers.
 *
 * <p>The JSON values are baselines for the default config (plasma ionizing 3250x,
 * cracking ratio 10x, leaching 25x): 1 ore -> 325 mB plasma (raw 3 -> 650, block 1 -> 1950),
 * 1 pellet -> 10 fragments, 1 ore -> 25 dirty crystals (raw 3 -> 50, block 1 -> 150).
 * Scaling is proportional:
 * <ul>
 *   <li>plasma ionizing: (plasma per ore) relative to 325;</li>
 *   <li>cracking: cracking ratio relative to 10;</li>
 *   <li>leaching: leaching multiplier relative to 25.</li>
 * </ul>
 * The legacy scale names ({@code tokamak}, {@code stellarator}) are still accepted for
 * compatibility with existing custom recipes.</p>
 */
public final class RecipeScaling {

    public static final long BASE_PLASMA_PER_ORE = 325L;
    public static final long BASE_LEACHING_PER_ORE = 25L;
    public static final long BASE_FRAGMENTS_PER_PELLET = 10L;

    public static long scale(String kind, long base) {
        if (kind == null) {
            return base;
        }
        return switch (kind) {
            case "plasma_ionizing", "plasmaIonizing", "tokamak" ->
                    base * MPPLConfig.plasmaPerOre() / BASE_PLASMA_PER_ORE;
            case "cracking", "stellarator" ->
                    base * MPPLConfig.crackingRatio() / BASE_FRAGMENTS_PER_PELLET;
            case "leaching" -> base * MPPLConfig.leachingMultiplier() / BASE_LEACHING_PER_ORE;
            default -> base;
        };
    }

    private RecipeScaling() {
    }
}
