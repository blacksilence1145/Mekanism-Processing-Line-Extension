package com.mppl.content;

import mekanism.api.Upgrade;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.tile.interfaces.IUpgradeTile;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;

/**
 * 反射对接 Mekanism Extras / EMExtras 的等级属性与升级物品（保持无编译期依赖）。
 * 对应模组未加载时所有方法返回 null。
 */
public final class MekTierCompat {

    private static final String MEKE_ATTR_TIER = "com.jerry.mekextras.common.block.attribute.ExtraAttributeTier";
    private static final String MEKE_ATTR_UPGRADEABLE = "com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeable";
    private static final String EME_ATTR_TIER = "io.github.masyumero.emextras.common.block.attribute.EMExtraAttributeTier";
    private static final String EME_ATTR_UPGRADEABLE = "io.github.masyumero.emextras.common.block.attribute.EMExtraAttributeUpgradeable";
    private static final String EXTRA_UPGRADE = "com.jerry.mekextras.api.ExtraUpgrade";

    private static final Upgrade STACK = resolveUpgrade("STACK");
    private static final Upgrade CREATIVE = resolveUpgrade("CREATIVE");

    private MekTierCompat() {
    }

    /** MEKE 并行升级（ExtraUpgrade.STACK）；未装 MEKE 时为 null。 */
    public static Upgrade stackUpgrade() {
        return STACK;
    }

    /** MEKE 创造升级（ExtraUpgrade.CREATIVE）；未装 MEKE 时为 null。 */
    public static Upgrade creativeUpgrade() {
        return CREATIVE;
    }

    /**
     * 若升级是 MEKE 的 STACK / CREATIVE，则调用 MEKE 的 ExtraUpgradeUtils.getExpScaledInfo
     * 生成与原版 MEKE 工厂一致的提示行（例如 8 级堆叠 → “并行 256x”）。
     * 其它升级原样返回；MEKE 缺失/反射失败时也不影响基础提示。
     */
    public static List<Component> extraUpgradeInfo(List<Component> info, IUpgradeTile tile, Upgrade upgrade) {
        if (upgrade != STACK && upgrade != CREATIVE) {
            return info;
        }
        try {
            Class<?> utils = Class.forName("com.jerry.mekextras.common.util.ExtraUpgradeUtils");
            Method method = utils.getMethod("getExpScaledInfo", List.class, IUpgradeTile.class, Upgrade.class);
            Object result = method.invoke(null, info, tile, upgrade);
            if (result instanceof List<?> list) {
                @SuppressWarnings("unchecked")
                List<Component> cast = (List<Component>) list;
                return cast;
            }
        } catch (Throwable ignored) {
            // MEKE 不可用或版本无此方法：保留基础提示行。
        }
        return info;
    }

    private static Upgrade resolveUpgrade(String field) {
        try {
            Object value = Class.forName(EXTRA_UPGRADE).getField(field).get(null);
            return value instanceof Upgrade upgrade ? upgrade : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** MEKE/EME 的等级属性（ExtraAttributeTier / EMExtraAttributeTier）；其它等级线返回 null。 */
    public static Attribute tierAttribute(ExtractingTier tier) {
        String className = switch (tier.family()) {
            case MEKE -> MEKE_ATTR_TIER;
            case EME -> EME_ATTR_TIER;
            default -> null;
        };
        Object rawTier = tier.rawTier();
        if (className == null || rawTier == null) {
            return null;
        }
        try {
            return (Attribute) Class.forName(className).getConstructors()[0].newInstance(rawTier);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** MEKE 的 ExtraAttributeUpgradeable（MEKE 等级安装器用）。 */
    public static Attribute mekeUpgradeable(Supplier<BlockRegistryObject<?, ?>> target) {
        return upgradeable(MEKE_ATTR_UPGRADEABLE, target);
    }

    /** EME 的 EMExtraAttributeUpgradeable（EME 等级安装器用）。 */
    public static Attribute emeUpgradeable(Supplier<BlockRegistryObject<?, ?>> target) {
        return upgradeable(EME_ATTR_UPGRADEABLE, target);
    }

    private static Attribute upgradeable(String className, Supplier<BlockRegistryObject<?, ?>> target) {
        try {
            return (Attribute) Class.forName(className).getConstructor(Supplier.class).newInstance(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
