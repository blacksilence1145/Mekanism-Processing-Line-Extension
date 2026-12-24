package com.mppl.util;

import mekanism.api.Upgrade;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.interfaces.IUpgradeTile;
import mekanism.common.util.MekanismUtils;

/** 本模组机器沿用 Mekanism 原版升级公式的辅助入口。 */
public final class MPPLUpgradeHelper {

    private MPPLUpgradeHelper() {
    }

    /**
     * 每次操作实际消耗的化学品数量。
     *
     * <p>与原版 {@code MekanismUtils.getBaseUsage} 相同：只有同时支持升级和
     * {@link Upgrade#CHEMICAL} 时，才按 {@code maxUpgradeMultiplier^(speedFraction - chemicalFraction)}
     * 缩放；速度升级提高化学品消耗，化学品升级抵消并降低消耗。未支持化学品升级的机器保持不变。</p>
     */
    public static long chemicalUsagePerOperation(IUpgradeTile tile, long baseAmount) {
        if (baseAmount <= 0L || !tile.supportsUpgrades() || !tile.supportsUpgrade(Upgrade.CHEMICAL)) {
            return baseAmount;
        }
        double exponent = MekanismUtils.fractionUpgrades(tile, Upgrade.SPEED)
                - MekanismUtils.fractionUpgrades(tile, Upgrade.CHEMICAL);
        double multiplier = MekanismConfig.general.maxUpgradeMultiplier.get();
        long scaled = Math.round(baseAmount * Math.pow(multiplier, exponent));
        return Math.max(1L, scaled);
    }
}
