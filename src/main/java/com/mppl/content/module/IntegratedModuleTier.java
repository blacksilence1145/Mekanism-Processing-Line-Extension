package com.mppl.content.module;

import net.minecraft.network.chat.TextColor;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * 处理模块自己的 17 个工厂等级数据。
 *
 * <p>并行数、显示名称和颜色都在这里显式保存，不依赖 {@code ExtractingTier} 或任何工厂等级枚举。
 * 模块注册按来源模组门控：基础等级始终注册，EM / MEKE / EME 等级仅在对应来源模组存在时注册
 * （与对应工厂方块一致）。名称颜色按同等级工厂物品的行为处理：</p>
 * <ul>
 *   <li>EMExtras 的四个等级读取 {@code EMExtraTier.getRgbSupplier()} 实时 RGB；</li>
 *   <li>Mekanism Extras 的 COSMIC / INFINITE 读取 {@code AdvancedTier.getPackedColor()} 的实时颜色；</li>
 *   <li>其它等级使用本地静态色，缺少来源模组时也退回静态色。</li>
 * </ul>
 */
public enum IntegratedModuleTier {
    // Mekanism 四级
    BASIC("basic", 3, Family.BASE, "基础", "Basic", 0x5FFFB8),
    ADVANCED("advanced", 5, Family.BASE, "高级", "Advanced", 0xFF806A),
    ELITE("elite", 7, Family.BASE, "精英", "Elite", 0x4BF8FF),
    ULTIMATE("ultimate", 9, Family.BASE, "终极", "Ultimate", 0xF787FF),
    // Evolved Mekanism 五级
    OVERCLOCKED("overclocked", 11, Family.EM, "超频", "Overclocked", 0x00DD00),
    QUANTUM("quantum", 13, Family.EM, "量子", "Quantum", 0xFC9EFA),
    DENSE("dense", 15, Family.EM, "致密", "Dense", 0xFDF55F),
    MULTIVERSAL("multiversal", 17, Family.EM, "超阈限", "Multiversal", 0x5A575A),
    CREATIVE("creative", 19, Family.EM, "创造", "Creative", 0x585858),
    // Mekanism Extras 四级
    ABSOLUTE("absolute", 11, Family.MEKE, "绝对", "Absolute", 0xEDEE46),
    SUPREME("supreme", 13, Family.MEKE, "至尊", "Supreme", 0xA60002),
    COSMIC("cosmic", 15, Family.MEKE, "寰宇支配", "Cosmic", 0xE7D4FF),
    INFINITE("infinite", 17, Family.MEKE, "悖论无限", "Infinite", 0x00D93A),
    // Evolved Mekanism Extras 四级
    ABSOLUTE_OVERCLOCKED("absolute_overclocked", 12, Family.EME, "绝对超频", "Absolute Overclocked", 0xFFFF00),
    SUPREME_QUANTUM("supreme_quantum", 14, Family.EME, "至尊量子", "Supreme Quantum", 0xFF0000),
    COSMIC_DENSE("cosmic_dense", 16, Family.EME, "宇宙致密", "Cosmic Dense", 0xFFFFFF),
    INFINITE_MULTIVERSAL("infinite_multiversal", 18, Family.EME, "无限多元", "Infinite Multiversal", 0xFF00FF);

    public enum Family {
        BASE,
        EM,
        MEKE,
        EME
    }

    private static final String MEKE_FACTORY_TIER_CLASS =
            "com.jerry.mekextras.common.tier.ExtraFactoryTier";
    private static final String EME_FACTORY_TIER_CLASS =
            "io.github.masyumero.emextras.common.tier.EMExtraFactoryTier";
    private static final Map<IntegratedModuleTier, Optional<Supplier<TextColor>>> DYNAMIC_COLOR_SUPPLIERS =
            new ConcurrentHashMap<>();

    private final String id;
    private final int processes;
    private final Family family;
    private final String zhName;
    private final String enName;
    private final TextColor fallbackColor;

    IntegratedModuleTier(String id, int processes, Family family, String zhName, String enName, int rgb) {
        this.id = id;
        this.processes = processes;
        this.family = family;
        this.zhName = zhName;
        this.enName = enName;
        this.fallbackColor = TextColor.fromRgb(rgb & 0xFFFFFF);
    }

    public String id() {
        return id;
    }

    public int processes() {
        return processes;
    }

    public Family family() {
        return family;
    }

    public String zhName() {
        return zhName;
    }

    public String enName() {
        return enName;
    }

    /** Source mod for this tier, matching the gating used by the factory blocks. */
    public String requiredMod() {
        return switch (family) {
            case EM -> "evolvedmekanism";
            case MEKE -> "mekanism_extras";
            case EME -> "emextras";
            default -> null;
        };
    }

    /** Base tiers are always available; optional tiers are gated by their source mod. */
    public boolean isAvailable() {
        String mod = requiredMod();
        return mod == null || ModList.get().isLoaded(mod);
    }

    /** 工厂模块名称颜色；动态等级按需读取来源模组的实时颜色。 */
    public TextColor nameColor() {
        if (hasDynamicColor()) {
            Optional<Supplier<TextColor>> supplier = DYNAMIC_COLOR_SUPPLIERS.computeIfAbsent(this,
                    tier -> Optional.ofNullable(tier.resolveDynamicColorSupplier()));
            if (supplier.isPresent()) {
                try {
                    return supplier.get().get();
                } catch (RuntimeException ignored) {
                    // 外部 supplier 出错时退回静态色，避免物品名渲染崩溃。
                }
            }
        }
        return fallbackColor;
    }

    private boolean hasDynamicColor() {
        if (family == Family.EME) {
            return true;
        }
        // Mekanism Extras 只有 COSMIC / INFINITE 的 AdvancedTier#getPackedColor 是实时色；
        // ABSOLUTE / SUPREME 上游仍是静态色。
        return family == Family.MEKE && (this == COSMIC || this == INFINITE);
    }

    private Supplier<TextColor> resolveDynamicColorSupplier() {
        if (family == Family.EME) {
            return resolveEmeColorSupplier();
        }
        if (family == Family.MEKE) {
            return resolveMekeColorSupplier();
        }
        return null;
    }

    /**
     * EMExtraFactoryTier.&lt;TIER&gt; → getEMExtraTier() → getRgbSupplier().
     * 只按字符串反射，保证模块在未安装 EMExtras 时仍能加载和显示。
     */
    private Supplier<TextColor> resolveEmeColorSupplier() {
        try {
            Class<?> factoryTierClass = Class.forName(EME_FACTORY_TIER_CLASS, false,
                    IntegratedModuleTier.class.getClassLoader());
            Object factoryTier = factoryTierClass.getField(name()).get(null);
            if (factoryTier == null) {
                return null;
            }
            Object extraTier = factoryTier.getClass().getMethod("getEMExtraTier").invoke(factoryTier);
            if (extraTier == null) {
                return null;
            }
            Method supplierGetter = extraTier.getClass().getMethod("getRgbSupplier");
            Object supplier = supplierGetter.invoke(extraTier);
            if (!(supplier instanceof IntSupplier intSupplier)) {
                return null;
            }
            return () -> {
                try {
                    return TextColor.fromRgb(intSupplier.getAsInt() & 0xFFFFFF);
                } catch (RuntimeException ignored) {
                    return fallbackColor;
                }
            };
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }

    /**
     * ExtraFactoryTier.&lt;TIER&gt; → getAdvanceTier() → AdvancedTier#getPackedColor().
     * COSMIC / INFINITE 的 getPackedColor 会委托给 TierColor 的实时颜色；与工厂物品的
     * {@code ExtractingTier#textColor()} 路径保持一致。
     */
    private Supplier<TextColor> resolveMekeColorSupplier() {
        try {
            Class<?> factoryTierClass = Class.forName(MEKE_FACTORY_TIER_CLASS, false,
                    IntegratedModuleTier.class.getClassLoader());
            Object factoryTier = factoryTierClass.getField(name()).get(null);
            if (factoryTier == null) {
                return null;
            }
            Object advancedTier = factoryTier.getClass().getMethod("getAdvanceTier").invoke(factoryTier);
            if (advancedTier == null) {
                return null;
            }
            Method packedColorGetter = advancedTier.getClass().getMethod("getPackedColor");
            return () -> {
                try {
                    int packed = (int) packedColorGetter.invoke(advancedTier);
                    return TextColor.fromRgb(packed & 0xFFFFFF);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    return fallbackColor;
                }
            };
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }
}
