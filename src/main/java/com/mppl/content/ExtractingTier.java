package com.mppl.content;
import mekanism.api.text.EnumColor;
import net.neoforged.fml.ModList;
import mekanism.common.tier.FactoryTier;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
/**
 * 化学浸出器等级。
 *
 * 等级来自四条线：
 *   - BASE：Mekanism 原版四级（3/5/7/9）
 *   - EM  ：EvolvedMekanism 五级（11/13/15/17/19）
 *   - MEKE：Mekanism Extras 四级（11/13/15/17，与 EM 的 overclocked/quantum/dense/multiversal 平行）
 *   - EME ：EvolvedMekanismExtras 四级（12/14/16/18，同样平行）
 *
 * 所有跨模组信息都在运行时用反射取，缺失对应模组时该等级自动退化为普通方块。
 */
public enum ExtractingTier {
    SINGLE("chemical_leaching_chamber", 1, Family.SINGLE),
    BASIC("basic", 3, Family.BASE),
    ADVANCED("advanced", 5, Family.BASE),
    ELITE("elite", 7, Family.BASE),
    ULTIMATE("ultimate", 9, Family.BASE),
    // 11 级（与 overclocked 平行）
    OVERCLOCKED("overclocked", 11, Family.EM),
    ABSOLUTE("absolute", 11, Family.MEKE),
    ABSOLUTE_OVERCLOCKED("absolute_overclocked", 12, Family.EME),
    // 13 级
    QUANTUM("quantum", 13, Family.EM),
    SUPREME("supreme", 13, Family.MEKE),
    SUPREME_QUANTUM("supreme_quantum", 14, Family.EME),
    // 15 级
    DENSE("dense", 15, Family.EM),
    COSMIC("cosmic", 15, Family.MEKE),
    COSMIC_DENSE("cosmic_dense", 16, Family.EME),
    // 17 级
    MULTIVERSAL("multiversal", 17, Family.EM),
    INFINITE("infinite", 17, Family.MEKE),
    INFINITE_MULTIVERSAL("infinite_multiversal", 18, Family.EME),
    CREATIVE("creative", 19, Family.EM);
    /** 等级所属模组线 */
    public enum Family {
        SINGLE, BASE, EM, MEKE, EME
    }
    private static final String EM_TIER_CLASS = "fr.iglee42.evolvedmekanism.tiers.EMFactoryTier";
    private static final String MEKE_TIER_CLASS = "com.jerry.mekextras.common.tier.ExtraFactoryTier";
    private static final String EME_TIER_CLASS = "io.github.masyumero.emextras.common.tier.EMExtraFactoryTier";
    private static final Map<String, Object> RESOLVED = new HashMap<>();
    private static boolean resolveAttempted;
    private final String id;
    private final int fallbackProcesses;
    private final Family family;
    ExtractingTier(String id, int fallbackProcesses, Family family) {
        this.id = id;
        this.fallbackProcesses = fallbackProcesses;
        this.family = family;
    }
    public String id() {
        return id;
    }
    public Family family() {
        return family;
    }
    public boolean isFactory() {
        return family != Family.SINGLE;
    }
    /** BASE / EM 才有 Mekanism 的 FactoryTier（用于 AttributeTier 与升级链） */
    public FactoryTier mekTier() {
        if (family == Family.BASE) {
            return FactoryTier.valueOf(name());
        }
        if (family == Family.EM) {
            return (FactoryTier) resolve(EM_TIER_CLASS, name());
        }
        return null;
    }
    /**
     * 液体/化学品储罐容量（mB）。
     * <ul>
     *   <li>Mek→EM 九级（basic..creative，并行数 3..19）：10000 × 并行数，
     *       即首项 30000、公差 20000 的等差数列（30000 / 50000 / … / 190000）；</li>
     *   <li>MEKE / EME 等级：10000 × 并行数²（如 absolute 11 → 1,210,000）；</li>
     *   <li>单体浸出室（SINGLE）：保持 10000。</li>
     * </ul>
     */
    public long tankCapacity() {
        return tankCapacity(com.mppl.MPPLConfig.SINGLE_CHAMBER_TANK_CAPACITY.get());
    }

    /** 通用储罐容量：Mek→EM 九级 = base × 并行数；MEKE/EME = base × 并行数²；单体 = base */
    public long tankCapacity(long baseIn) {
        long base = Math.max(1L, baseIn);
        long processes = Math.max(1, processes());
        return switch (family) {
            case SINGLE -> base;
            case MEKE, EME -> base * processes * processes;
            case BASE, EM -> base * processes;
        };
    }

    /** 解析到的原始模组等级对象（FactoryTier / ExtraFactoryTier / EMExtraFactoryTier）；用于反射构造属性。 */
    public Object rawTier() {
        return resolvedTier();
    }

    /** 并行数：优先取对应模组等级里的真实值 */
    public int processes() {
        Object tier = resolvedTier();
        if (tier instanceof FactoryTier factoryTier) {
            return factoryTier.processes;
        }
        if (tier != null) {
            try {
                Field field = tier.getClass().getField("processes");
                return field.getInt(tier);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return fallbackProcesses;
    }
    /**
     * 物品槽容量系数（基础 64 × 系数）。
     * MEKE / EME 四级 = 8/16/32/64 → 512/1024/2048/4096（对齐这两家的工厂）；
     * Mek 四级 / EvolvedMekanism 五级 / 单体 = 1（即 64）。
     */
    public int slotCapacityMultiplier() {
        if (family == Family.MEKE) {
            return switch (this) {
                case ABSOLUTE -> 8;
                case SUPREME -> 16;
                case COSMIC -> 32;
                case INFINITE -> 64;
                default -> 1;
            };
        }
        if (family == Family.EME) {
            return switch (this) {
                case ABSOLUTE_OVERCLOCKED -> 8;
                case SUPREME_QUANTUM -> 16;
                case COSMIC_DENSE -> 32;
                case INFINITE_MULTIVERSAL -> 64;
                default -> 1;
            };
        }
        return 1;
    }

    /** 等级所属模组；原生等级返回 null */
    public String requiredMod() {
        return switch (family) {
            case EM -> "evolvedmekanism";
            case MEKE -> "mekanism_extras";
            case EME -> "emextras";
            default -> null;
        };
    }
    /** 对应模组是否已加载（原生等级永远可用） */
    public boolean isAvailable() {
        String mod = requiredMod();
        return mod == null || ModList.get().isLoaded(mod);
    }
    public boolean hasTileEntity() {
        if (family == Family.SINGLE || family == Family.BASE) {
            return true;
        }
        return isAvailable() && resolvedTier() != null;
    }
    /** 名字颜色（SINGLE 无等级色） */
    public TextColor textColor() {
        Object tier = resolvedTier();
        if (tier instanceof FactoryTier factoryTier) {
            return factoryTier.getBaseTier().getColor();
        }
        if (tier != null) {
            try {
                // MEKE: ExtraFactoryTier#getAdvanceTier -> AdvancedTier (SupportsColorMap)
                // EME : EMExtraFactoryTier#getEMExtraTier -> EMExtraTier (SupportsColorMap)
                Method getter = tier.getClass().getMethod(
                        family == Family.MEKE ? "getAdvanceTier" : "getEMExtraTier");
                Object colorHolder = getter.invoke(tier);
                Method packed = colorHolder.getClass().getMethod("getPackedColor");
                int rgb = (int) packed.invoke(colorHolder);
                return TextColor.fromRgb(rgb & 0xFFFFFF);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }
    /** 占位图标用的 EnumColor（部分地方仍需要） */
    public EnumColor enumColor() {
        TextColor color = textColor();
        return color == null ? EnumColor.WHITE : EnumColor.WHITE;
    }
    public String blockName() {
        return blockName(FactorySeries.LEACHING);
    }

    /** 工厂方块 id（如 basic_cracking_factory）；单体机仍为原 id */
    public String blockName(FactorySeries series) {
        return isFactory() ? id + "_" + series.idSuffix() : id;
    }
    public String translationKey() {
        return translationKey(FactorySeries.LEACHING);
    }

    public String translationKey(FactorySeries series) {
        return "block.mekanism_processing_line_extension." + blockName(series);
    }
    /** 数据生成用的方块模型路径 */
    /**
     * 方块模型。单体机用 Blockbench 方案 A（{@code tools/make_bbmodels.mjs} 产出）；
     * 工厂用自有 composite 模型（{@code tools/make_factory_models.mjs}）：
     * 机身共用 {@code block/factory/body}，等级颜色由 {@code block/factory/led/<id>} 的 UV 行决定。
     */
    public ResourceLocation blockModel(boolean active) {
        if (family == Family.SINGLE) {
            return ResourceLocation.fromNamespaceAndPath("mekanism_processing_line_extension",
                    "block/chamber_a_front_window");
        }
        return ResourceLocation.fromNamespaceAndPath("mekanism_processing_line_extension",
                active ? "block/factory/active/" + id : "block/factory/" + id);
    }
    /**
     * 创造模式物品栏 / 展示用的工厂排序：Mek 四级 → EM 五级 → MEKE 四级 → EME 四级。
     * （族内保持枚举声明顺序；不含 SINGLE）
     */
    public static java.util.List<ExtractingTier> factoryTiersInDisplayOrder() {
        java.util.List<ExtractingTier> ordered = new java.util.ArrayList<>();
        for (Family family : new Family[]{Family.BASE, Family.EM, Family.MEKE, Family.EME}) {
            for (ExtractingTier tier : values()) {
                if (tier.isFactory() && tier.family() == family) {
                    ordered.add(tier);
                }
            }
        }
        return ordered;
    }

    public static ExtractingTier fromMekTier(FactoryTier tier) {
        if (tier != null) {
            for (ExtractingTier value : values()) {
                if (value.mekTier() == tier) {
                    return value;
                }
            }
        }
        return BASIC;
    }
    /** 同一条等级线上能升级到的下一级 */
    public ExtractingTier nextInFamily() {
        boolean seen = false;
        for (ExtractingTier value : values()) {
            if (value == this) {
                seen = true;
                continue;
            }
            if (seen && value.family == family && value.hasTileEntity()) {
                return value;
            }
        }
        return null;
    }
    private Object resolvedTier() {
        if (family == Family.BASE) {
            return FactoryTier.valueOf(name());
        }
        resolveAll();
        return RESOLVED.get(name());
    }
    private static Object resolve(String className, String field) {
        resolveAll();
        if (RESOLVED.containsKey(field)) {
            return RESOLVED.get(field);
        }
        try {
            Class<?> clazz = Class.forName(className);
            Field f = clazz.getField(field);
            Object value = f.get(null);
            RESOLVED.put(field, value);
            return value;
        } catch (ReflectiveOperationException | SecurityException ignored) {
            RESOLVED.put(field, null);
            return null;
        }
    }
    private static void resolveAll() {
        if (resolveAttempted) {
            return;
        }
        resolveAttempted = true;
        for (ExtractingTier tier : values()) {
            if (tier.family == Family.EM || tier.family == Family.MEKE || tier.family == Family.EME) {
                String className = switch (tier.family) {
                    case EM -> EM_TIER_CLASS;
                    case MEKE -> MEKE_TIER_CLASS;
                    default -> EME_TIER_CLASS;
                };
                resolve(className, tier.name());
            }
        }
    }
}
