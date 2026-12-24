package com.mppl.recipe;

import com.mppl.MPPLConfig;

/**
 * 配方输出数值按 config 里的「倍矿系数」缩放。
 *
 * <p>JSON 里的数值是**默认配置（托卡马克 3250x / 高能反应系数 10x / 浸出 25x）下的基准值**：
 * 1 原矿 → 325 mB 等离子体（raw 3→650、block 1→1950）、1 球 → 10 残片、
 * 1 原矿 → 25 污浊晶体（raw 3→50、block 1→150）。缩放按比例进行：
 * <ul>
 *   <li>tokamak：× (等离子体/原矿) / 325 —— 即倍矿系数 / 高能反应系数 相对 3250/10 的比例；</li>
 *   <li>stellarator：× (高能反应系数) / 10；</li>
 *   <li>leaching：× (浸出倍矿系数) / 25。</li>
 * </ul>
 * 基准值都是 325 / 25 / 10 的整数倍，因此缩放结果始终是整数。</p>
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
            case "tokamak" -> base * MPPLConfig.plasmaPerOre() / BASE_PLASMA_PER_ORE;
            case "stellarator" -> base * MPPLConfig.stellaratorRatio() / BASE_FRAGMENTS_PER_PELLET;
            case "leaching" -> base * MPPLConfig.leachingMultiplier() / BASE_LEACHING_PER_ORE;
            default -> base;
        };
    }

    private RecipeScaling() {
    }
}
