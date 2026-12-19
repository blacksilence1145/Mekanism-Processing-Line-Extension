package com.mppl;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.mppl.content.OreKind;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 模组配置：{@code config/mekanism_processing_line_extension-common.toml}。
 *
 * <p>所有数值都以 {@code LongSupplier}/{@code IntSupplier}（{@code get()} 调用）的形式在运行期读取：
 * {@code AttributeEnergy} 存的就是 supplier，机器 tick 逻辑也是每 tick 现算，所以改完配置
 * 重新加载配置（或重进世界）即可生效。</p>
 */
public final class MPPLConfig {

    public static final ModConfigSpec SPEC;

    /** 每次处理所需的基础 tick（速度升级在此基础上加速，与 Mek 一致） */
    public static final ModConfigSpec.IntValue BASE_TICKS;
    /** 浸出工厂：每 tick 能耗（所有等级恒定） */
    public static final ModConfigSpec.LongValue FACTORY_USAGE;
    /** 单体浸出室 */
    public static final ModConfigSpec.LongValue SINGLE_CHAMBER_USAGE;
    /** 机器储能基准（单位 J）：单体浸出室 = 该值；浸出工厂 = 并行数 × 该值。默认 320000 J */
    public static final ModConfigSpec.LongValue MACHINE_STORAGE;
    /** 单体浸出室储罐容量（mB）；浸出工厂 = 该值 × 并行数（MEKE/EME 为平方） */
    public static final ModConfigSpec.LongValue SINGLE_CHAMBER_TANK_CAPACITY;
    /** 微缩托卡马克 / 微缩仿星器储罐容量（mB） */
    public static final ModConfigSpec.LongValue TOKAMAK_TANK_CAPACITY;
    public static final ModConfigSpec.LongValue STELLARATOR_TANK_CAPACITY;
    /** 微缩托卡马克 / 微缩仿星器 */
    public static final ModConfigSpec.LongValue REACTOR_USAGE;
    public static final ModConfigSpec.LongValue REACTOR_STORAGE;
    /** 无限矿石再处理工厂（以 mekanismelements 单机为基准：500 J/t、40000 J 储能） */
    public static final ModConfigSpec.LongValue REPROCESSING_USAGE;
    public static final ModConfigSpec.LongValue REPROCESSING_STORAGE;
    /** 再处理工厂储罐基础容量（mB） */
    public static final ModConfigSpec.LongValue REPROCESSING_TANK_CAPACITY;

    /** 倍矿系数：托卡马克（1 原矿 → 多少锭），必须是高能反应系数的整数倍 */
    public static final ModConfigSpec.LongValue TOKAMAK_MULTIPLIER;
    /** 高能反应系数：1 球 → 多少残片 */
    public static final ModConfigSpec.LongValue STELLARATOR_RATIO;
    /** 无限矿石再处理系数：1 污浊粉 → 多少份粉 */
    public static final ModConfigSpec.LongValue REPROCESSING_MULTIPLIER;
    /** 倍矿系数：浸出（1 原矿 → 多少污浊晶体） */
    public static final ModConfigSpec.LongValue LEACHING_MULTIPLIER;
    /** 矿物辞典：只有列表中的矿石 id 才注册整套倍矿配方与中间产物；默认全部 55 种。 */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ORE_DICTIONARY;

    /** 标签输出配方选择具体物品时的命名空间优先级（同 MMP general.recipeOutputPriority） */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> RECIPE_OUTPUT_PRIORITY;

    /** Mek 四台倍矿机器（覆写原生配方时使用）；熔炼炉固定 1x 不可调 */
    public static final ModConfigSpec.LongValue ENRICHMENT_MULTIPLIER;
    public static final ModConfigSpec.LongValue PURIFICATION_MULTIPLIER;
    public static final ModConfigSpec.LongValue INJECTION_MULTIPLIER;
    public static final ModConfigSpec.LongValue DISSOLUTION_MULTIPLIER;

    /** 配置尚未加载时用于注册阶段的矿物白名单；由 MPPLMod 在注册前直接从 TOML 读取。 */
    private static final List<String> ALL_ORE_IDS = java.util.Arrays.stream(OreKind.values())
            .map(OreKind::id).toList();
    private static volatile Set<String> enabledOres = Set.copyOf(ALL_ORE_IDS);
    private static volatile String oreWhitelistSource = "(默认全部)";

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("通用设置").push("general");
        RECIPE_OUTPUT_PRIORITY = builder
                .comment("标签输出配方的物品优先级：列表靠前优先；未列出的命名空间排在后面；本模组始终作为最后兜底")
                .defineList("recipeOutputPriority", List.of("minecraft", "kubejs", "alltheores", "neoecoae", "modern_industrialization"), s -> s instanceof String);
        ORE_DICTIONARY = builder
                .comment("矿物辞典：只有列表内的矿石 id 会注册本模组整套倍矿配方及其中间产物；移除某项后不再注册该矿的一切配方和中间产物。矿名使用本模组内部 id（如 iron、copper、desh）。修改后需要重启游戏。默认列出全部 55 种。")
                .defineList("oreDictionary", ALL_ORE_IDS, o -> o instanceof String);
        builder.pop();
        builder.comment("机器数值（储能配置单位为 J，Mekanism 对外 FE = J × 4/10；例如 320000 J = 128000 FE）").push("machines");
        BASE_TICKS = builder.comment("每次处理所需的基础 tick 数（速度升级会在此基础上加速）")
                .defineInRange("baseTicks", 200, 1, 72000);
        FACTORY_USAGE = builder.comment("浸出工厂每 tick 能耗（所有等级相同）")
                .defineInRange("factoryUsage", 800L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_USAGE = builder.comment("单体浸出室每 tick 能耗")
                .defineInRange("singleChamberUsage", 200L, 0L, Long.MAX_VALUE);
        MACHINE_STORAGE = builder.comment("机器储能基准，单位 J（4 FE = 10 J，Mekanism 对外 FE = J × 4/10）：单体浸出室 = 该值，浸出工厂 = 并行数 × 该值。默认 320000 J = 128000 FE")
                .defineInRange("machineStorage", 320_000L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_TANK_CAPACITY = builder.comment("单体浸出室液体/化学品储罐容量（mB）；浸出工厂 = 该值 × 并行数（MEKE/EME 等级为 并行数²）")
                .defineInRange("singleChamberTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        TOKAMAK_TANK_CAPACITY = builder.comment("微缩托卡马克储罐容量（mB，输入/输出各一个；默认 10,000）")
                .defineInRange("tokamakTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        STELLARATOR_TANK_CAPACITY = builder.comment("微缩仿星器储罐容量（mB；默认 10,000）")
                .defineInRange("stellaratorTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        REACTOR_USAGE = builder.comment("微缩托卡马克 / 微缩仿星器每 tick 能耗")
                .defineInRange("reactorUsage", 800L, 0L, Long.MAX_VALUE);
        REACTOR_STORAGE = builder.comment("微缩托卡马克 / 微缩仿星器储能")
                .defineInRange("reactorStorage", 1_280_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_USAGE = builder.comment("无限矿石再处理工厂每 tick 能耗（所有等级相同；基准 = mekanismelements 单机）")
                .defineInRange("reprocessingUsage", 500L, 0L, Long.MAX_VALUE);
        REPROCESSING_STORAGE = builder.comment("无限矿石再处理工厂储能基准（J）：工厂 = 并行数 × 该值")
                .defineInRange("reprocessingStorage", 40_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_TANK_CAPACITY = builder.comment("无限矿石再处理工厂储罐容量基准（mB）：工厂 = 该值 × 并行数（MEKE/EME 为 并行数²）")
                .defineInRange("reprocessingTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        builder.pop();
        builder.comment("倍矿系数（改完需要重新加载配置/重进世界才会重新计算配方数值；任一系数为 0 时不注册对应机器输入原矿/粗矿/粗矿块的配方，中间产物配方保留；再处理与高能反应机器的配方整体由该系数控制，为 0 时整机配方不注册）").push("multipliers");
        // 顺序：再处理系数最上面，其次高能反应系数；其余按默认倍矿系数从大到小：
        // tokamak 3250 > leaching 25 > dissolution 5 > injection 4 > purification 3 > enrichment 2
        REPROCESSING_MULTIPLIER = builder.comment("无限矿石再处理系数：1 污浊粉 → 多少份粉（覆写 mekanismelements 污浊粉配方：催化剂改为 1000 mB 气态海水）；设为 0 时不注册再处理配方")
                .defineInRange("reprocessingMultiplier", 10L, 0L, 1_000_000L);
        STELLARATOR_RATIO = builder.comment("仿星器高能反应系数：1 球 → 多少残片；设为 0 时不注册高能反应（cracking）配方；托卡马克系数为 0 时也自动按 0 处理")
                .defineInRange("stellaratorRatio", 10L, 0L, 1_000_000_000L);
        TOKAMAK_MULTIPLIER = builder.comment("托卡马克倍矿系数：1 原矿最终能得到多少锭。必须是高能反应系数的整数倍（否则向下取整）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方，并把高能反应系数自动按 0 处理")
                .defineInRange("tokamakMultiplier", 3250L, 0L, 1_000_000_000L);
        LEACHING_MULTIPLIER = builder.comment("浸出倍矿系数：1 原矿 → 多少污浊晶体；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（残片→晶体等中间产物配方仍保留）")
                .defineInRange("leachingMultiplier", 25L, 0L, 1_000_000_000L);
        DISSOLUTION_MULTIPLIER = builder.comment("Mek 化学溶解室倍矿系数：1 原矿 → 多少份污浊浆液（每份 200 mB，覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）")
                .defineInRange("dissolutionMultiplier", 5L, 0L, 1_000_000_000L);
        INJECTION_MULTIPLIER = builder.comment("Mek 化学压射室倍矿系数：1 原矿 → 多少碎片（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）")
                .defineInRange("injectionMultiplier", 4L, 0L, 1_000_000_000L);
        PURIFICATION_MULTIPLIER = builder.comment("Mek 提纯仓倍矿系数：1 原矿 → 多少碎块（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）")
                .defineInRange("purificationMultiplier", 3L, 0L, 1_000_000_000L);
        ENRICHMENT_MULTIPLIER = builder.comment("Mek 富集仓倍矿系数：1 原矿 → 多少粉（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）")
                .defineInRange("enrichmentMultiplier", 2L, 0L, 1_000_000_000L);
        builder.pop();
        SPEC = builder.build();
    }

    public static List<String> recipeOutputPriority() {
        try {
            return RECIPE_OUTPUT_PRIORITY.get().stream().map(String::valueOf).toList();
        } catch (Throwable ignored) {
            return List.of("minecraft", "kubejs", "alltheores", "neoecoae", "modern_industrialization");
        }
    }

    /** 读取配置值，配置尚未加载时回退到默认值 */
    private static long get(ModConfigSpec.LongValue value, long fallback) {
        try {
            return value.get();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /** 配置尚未加载时也能使用的矿物白名单（供物品/化学品注册阶段）。 */
    public static void loadOreDictionaryEarly() {
        Set<String> loaded = null;
        Path file = FMLPaths.CONFIGDIR.get().resolve("mekanism_processing_line_extension-common.toml");
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                CommentedConfig config = new TomlParser().parse(reader);
                Object raw = config.get("general.oreDictionary");
                if (raw instanceof List<?> list) {
                    Set<String> known = new HashSet<>(ALL_ORE_IDS);
                    Set<String> parsed = new LinkedHashSet<>();
                    for (Object value : list) {
                        if (!(value instanceof String id)) {
                            continue;
                        }
                        if (!known.contains(id)) {
                            MPPLMod.LOGGER.warn("[mppl] oreDictionary 忽略未知矿物 id: {}", id);
                            continue;
                        }
                        parsed.add(id);
                    }
                    loaded = parsed;
                    oreWhitelistSource = file.toString();
                }
            } catch (Throwable throwable) {
                MPPLMod.LOGGER.warn("[mppl] 读取 oreDictionary 失败，沿用默认全部矿物: {}", throwable.toString());
            }
        }
        enabledOres = Set.copyOf(loaded != null ? loaded : ALL_ORE_IDS);
        MPPLMod.LOGGER.info("[mppl] 矿物辞典已加载：{} 种（来源：{}）", enabledOres.size(), oreWhitelistSource);
    }

    /** 启动注册阶段与配方条件使用的矿物白名单。 */
    public static boolean isOreEnabled(String id) {
        return id != null && enabledOres.contains(id);
    }

    public static List<String> oreDictionary() {
        return List.copyOf(enabledOres);
    }

    /**
     * 高能反应系数（1 球 → 多少残片）。
     * 托卡马克倍矿系数为 0 时，高能反应系数也自动视为 0；任一为 0 时下游链条视为关闭。
     */
    public static long stellaratorRatio() {
        long configured = get(STELLARATOR_RATIO, 10L);
        if (configured <= 0) {
            return 0L;
        }
        long tokamak = get(TOKAMAK_MULTIPLIER, 3250L);
        return tokamak <= 0 ? 0L : configured;
    }

    /** 配置值（未经托卡马克 0 联动处理）。 */
    public static long configuredTokamakMultiplier() {
        return Math.max(0L, get(TOKAMAK_MULTIPLIER, 3250L));
    }

    /** 机器储能基准换算成 FE（Mekanism 内部单位）：4 FE = 10 J，即 J × 4 / 10。 */
    public static long machineStorageFe() {
        return MACHINE_STORAGE.get() * 4L / 10L;
    }

    /**
     * 生效的托卡马克倍矿系数：必须是高能反应系数的整数倍。
     * 配置了非整数倍时向下取整（正向取值仍保留至少一个高能反应系数的旧行为）。
     */
    public static long effectiveTokamakMultiplier() {
        long ratio = stellaratorRatio();
        long configured = configuredTokamakMultiplier();
        if (ratio <= 0 || configured <= 0) {
            return 0L;
        }
        configured = Math.max(ratio, configured);
        return configured - (configured % ratio);
    }

    /** 1 原矿 → 多少 mB 等离子体（= 生效倍矿系数 / 高能反应系数） */
    public static long plasmaPerOre() {
        long ratio = stellaratorRatio();
        long effective = effectiveTokamakMultiplier();
        return ratio <= 0 || effective <= 0 ? 0L : effective / ratio;
    }

    /** 某个倍矿系数对应的实际值；供配方条件/缩放使用。 */
    public static long scaleMultiplier(String scale) {
        if (scale == null) {
            return 1L;
        }
        return switch (scale) {
            case "tokamak" -> plasmaPerOre();
            case "stellarator" -> stellaratorRatio();
            case "leaching" -> leachingMultiplier();
            case "enrichment" -> enrichmentMultiplier();
            case "purification" -> purificationMultiplier();
            case "injection" -> injectionMultiplier();
            case "dissolution" -> dissolutionMultiplier();
            case "reprocessing" -> reprocessingMultiplier();
            case "none", "" -> 1L;
            default -> 1L;
        };
    }

    public static boolean isScaleEnabled(String scale) {
        return scaleMultiplier(scale) > 0L;
    }

    /** 浸出倍矿系数（1 原矿 → 多少污浊晶体）；0 表示不注册该机器的原矿/粗矿/粗矿块配方。 */
    public static long leachingMultiplier() {
        return Math.max(0L, get(LEACHING_MULTIPLIER, 25L));
    }

    public static long enrichmentMultiplier() {
        return Math.max(0L, get(ENRICHMENT_MULTIPLIER, 2L));
    }

    public static long purificationMultiplier() {
        return Math.max(0L, get(PURIFICATION_MULTIPLIER, 3L));
    }

    public static long injectionMultiplier() {
        return Math.max(0L, get(INJECTION_MULTIPLIER, 4L));
    }

    public static long dissolutionMultiplier() {
        return Math.max(0L, get(DISSOLUTION_MULTIPLIER, 5L));
    }

    public static long reprocessingMultiplier() {
        return Math.max(0L, get(REPROCESSING_MULTIPLIER, 10L));
    }

    private MPPLConfig() {
    }
}
