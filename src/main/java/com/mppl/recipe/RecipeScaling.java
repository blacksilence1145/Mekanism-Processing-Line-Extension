package com.mppl.recipe;

import com.mppl.MPPLConfig;

/**
 * Recipe output scaling for the config ore multipliers.
 *
 * <p>The JSON values are baselines for the default config (plasma base 325, cracking ratio 10,
 * leaching 25): 1 ore -> 325 mB plasma (raw 3 -> 650, block 1 -> 1950), 1 pellet -> 10 fragments,
 * 1 ore -> 25 dirty crystals (raw 3 -> 50, block 1 -> 150). The final plasma-line output is
 * plasma base × every R factor, including cracking ratio.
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
            case "oleum_dissolving", "oleumDissolving" -> base * MPPLConfig.oleumDissolvingMultiplier();
            case "oleum_ratio", "oleumRatio" -> base * MPPLConfig.oleumDissolvingRatio();
            default -> base;
        };
    }

    private RecipeScaling() {
    }
}
