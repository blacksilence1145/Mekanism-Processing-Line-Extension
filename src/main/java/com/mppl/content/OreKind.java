package com.mppl.content;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * 倍产线覆盖的矿物。
 *
 * 每种矿物注册四个中间产物：
 *   - <ore>_plasma        化学品
 *   - <ore>_pellet        物品（标签 c:pellets/<ore>）
 *   - <ore>_fragment      物品（私有标签 mekanism_processing_line_extension:fragments/<ore>）
 *   - dirty_<ore>_crystal 物品（标签 c:dirty_crystals/<ore>）
 *
 * 只保留有 c:ingots/<ore> 标签的金属。
 * - 原生 7 种：iron/gold/osmium/copper/tin/lead/uranium
 * - allthemodium 模组：allthemodium/vibranium/unobtainium
 * - mekanism_extras：naquadah
 * - alltheores：铝/黄铜/青铜/康铜/银金/末影/殷钢/铱/流明/镍/铂/信号素/银/钢/锌（与已有矿去重）
 */
public enum OreKind {

    IRON("iron", 0xD8AF93, "铁", "Iron", null),
    GOLD("gold", 0xFCEE4B, "金", "Gold", null),
    OSMIUM("osmium", 0x7FA9D0, "锇", "Osmium", null),
    COPPER("copper", 0xE77C56, "铜", "Copper", null),
    TIN("tin", 0xBFD4D9, "锡", "Tin", null),
    LEAD("lead", 0x6B7488, "铅", "Lead", null),
    URANIUM("uranium", 0x4CE64C, "铀", "Uranium", null),

    // allthemodium
    ALLTHEMODIUM("allthemodium", 0xF2C14E, "ATM", "Allthemodium", "allthemodium"),
    VIBRANIUM("vibranium", 0x4FE3C1, "振金", "Vibranium", "allthemodium"),
    UNOBTAINIUM("unobtainium", 0xB44BF2, "难得素", "Unobtainium", "allthemodium"),

    // mekanism_extras
    NAQUADAH("naquadah", 0x6FA8DC, "硅岩", "Naquadah", "mekanism_extras"),

    // alltheores（与上面重复的 lead/tin/osmium/uranium 不再登记）
    ALUMINUM("aluminum", 0xD9DEE3, "铝", "Aluminum", "alltheores"),
    IRIDIUM("iridium", 0xCBD7E0, "铱", "Iridium", "alltheores"),
    NICKEL("nickel", 0xC3CFB6, "镍", "Nickel", "alltheores"),
    PLATINUM("platinum", 0xB9D9E8, "铂", "Platinum", "alltheores"),
    SILVER("silver", 0xDCE3EA, "银", "Silver", "alltheores"),
    ZINC("zinc", 0xB8C4C9, "锌", "Zinc", "alltheores"),

    // Ad Astra：自己注册 Mek 原生中间产物（clump/shard/crystal/dirty_dust/dust + 污浊/纯净浆液）
    DESH("desh", 0xAF6144, "戴斯", "Desh", List.of("ad_astra"), List.of("ad_astra:desh_ingot"), true),
    CALORITE("calorite", 0x972C40, "耐热金属", "Calorite", List.of("ad_astra"), List.of("ad_astra:calorite_ingot"), true),
    OSTRUM("ostrum", 0x704C57, "紫金", "Ostrum", List.of("ad_astra"), List.of("ad_astra:ostrum_ingot"), true),

    // 新测试实例适配：其余 35 种（按材料 id 排序；中文名沿用英文）
    ABYSSIUM("abyssium", 0x3CA5A2, "Abyssium", "Abyssium", List.of("adastraplanets"), List.of("adastraplanets:abyssium_ingot"), true),
    ALBEDON("albedon", 0xB0BECA, "Albedon", "Albedon", List.of("adastraplanets"), List.of("adastraplanets:albedon_ingot"), true),
    ANTIMONY("antimony", 0x848490, "锑", "Antimony", List.of("modern_industrialization"), List.of("modern_industrialization:antimony_ingot"), true),
    AURORIUM("aurorium", 0x5DAEAF, "Aurorium", "Aurorium", List.of("adastraplanets"), List.of("adastraplanets:aurorium_ingot"), true),
    AZURANE("azurane", 0x7DB5C2, "Azurane", "Azurane", List.of("adastraplanets"), List.of("adastraplanets:azurane_ingot"), true),
    AZURE_SILVER("azure_silver", 0x9C66BB, "蔚蓝银", "Azure Silver", List.of("silentgear"), List.of("silentgear:azure_silver_ingot"), true),
    CASSINIUM("cassinium", 0xC2AF8B, "Cassinium", "Cassinium", List.of("adastraplanets"), List.of("adastraplanets:cassinium_ingot"), true),
    CHASMAL("chasmal", 0xB18E8B, "Chasmal", "Chasmal", List.of("adastraplanets"), List.of("adastraplanets:chasmal_ingot"), true),
    CLOGGRUM("cloggrum", 0x766353, "扼塞", "Cloggrum", List.of("undergarden"), List.of("undergarden:cloggrum_ingot"), true),
    COBALT("cobalt", 0x304C82, "钴", "Cobalt", List.of(), List.of("mekanism_processing_line_extension:cobalt_ingot"), true),
    CORDIUM("cordium", 0xB8A283, "Cordium", "Cordium", List.of("adastraplanets"), List.of("adastraplanets:cordium_ingot"), true),
    CRIMSON_IRON("crimson_iron", 0xB04B62, "深红铁", "Crimson Iron", List.of("silentgear"), List.of("silentgear:crimson_iron_ingot"), true),
    DEEPSILVER("deepsilver", 0x787CA4, "深银", "Deepsilver", List.of("eternal_starlight"), List.of("eternal_starlight:deepsilver_ingot"), true),
    EONYX("eonyx", 0x787164, "Eonyx", "Eonyx", List.of("adastraplanets"), List.of("adastraplanets:eonyx_ingot"), true),
    FERROLITH("ferrolith", 0x9C9B9B, "Ferrolith", "Ferrolith", List.of("adastraplanets"), List.of("adastraplanets:ferrolith_ingot"), true),
    FROSTSTEEL("froststeel", 0x798CAF, "霜钢", "Froststeel", List.of("undergarden"), List.of("undergarden:froststeel_ingot"), true),
    HELIONITE("helionite", 0xB8853E, "Helionite", "Helionite", List.of("adastraplanets"), List.of("adastraplanets:helionite_ingot"), true),
    HELLFORGED("hellforged", 0x679B9E, "狱锻", "Hellforged", List.of("neovitae"), List.of("neovitae:ingot_hellforged"), true),
    IESNIUM("iesnium", 0x448AA8, "艾瑟金属", "Iesnium", List.of("occultism"), List.of("occultism:iesnium_ingot"), true),
    IGNEUM("igneum", 0x9A3D19, "Igneum", "Igneum", List.of("adastraplanets"), List.of("adastraplanets:igneum_ingot"), true),
    MORDRINE("mordrine", 0x9E6364, "Mordrine", "Mordrine", List.of("adastraplanets"), List.of("adastraplanets:mordrine_ingot"), true),
    MOSAICON("mosaicon", 0x7A8EA4, "Mosaicon", "Mosaicon", List.of("adastraplanets"), List.of("adastraplanets:mosaicon_ingot"), true),
    NITRALIS("nitralis", 0xBC95A3, "Nitralis", "Nitralis", List.of("adastraplanets"), List.of("adastraplanets:nitralis_ingot"), true),
    NIVALUM("nivalum", 0x84A3C3, "Nivalum", "Nivalum", List.of("adastraplanets"), List.of("adastraplanets:nivalum_ingot"), true),
    OBSCUREX("obscurex", 0x9A6B7E, "Obscurex", "Obscurex", List.of("adastraplanets"), List.of("adastraplanets:obscurex_ingot"), true),
    PALLORITE("pallorite", 0xC9BCA5, "Pallorite", "Pallorite", List.of("adastraplanets"), List.of("adastraplanets:pallorite_ingot"), true),
    REPLICA("replica", 0x263439, "复制物质", "Replica", List.of("replication"), List.of("replication:replica_ingot"), true),
    SHARDEX("shardex", 0x848AA4, "Shardex", "Shardex", List.of("adastraplanets"), List.of("adastraplanets:shardex_ingot"), true),
    STARMETAL("starmetal", 0x1B3F95, "星辉金属", "Starmetal", List.of("astralsorcery"), List.of("astralsorcery:starmetal_ingot"), true),
    STORMIUM("stormium", 0xBF6E49, "Stormium", "Stormium", List.of("adastraplanets"), List.of("adastraplanets:stormium_ingot"), true),
    TEMPESTINE("tempestine", 0x6A82B7, "Tempestine", "Tempestine", List.of("adastraplanets"), List.of("adastraplanets:tempestine_ingot"), true),
    THOLINAR("tholinar", 0xA9682E, "Tholinar", "Tholinar", List.of("adastraplanets"), List.of("adastraplanets:tholinar_ingot"), true),
    TITANIUM("titanium", 0x878EA3, "钛", "Titanium", List.of("anvilcraft"), List.of("anvilcraft:titanium_ingot"), true),
    /**
     * 钨：本模组始终注册自有钨系列物品、中间产物与处理配方；与其他模组钨物品的配方冲突
     * 交给 AlmostUnified 处理。我们的钨矿世界生成仍只在缺少 AnvilCraft / NeoECOAE 时启用。
     */
    TUNGSTEN("tungsten", 0x6A456A, "钨", "Tungsten", List.of(), List.of("mekanism_processing_line_extension:tungsten_ingot"), true),
    UMBRITE("umbrite", 0x664A47, "Umbrite", "Umbrite", List.of("adastraplanets"), List.of("adastraplanets:umbrite_ingot"), true),
    VESPERINE("vesperine", 0x81655A, "Vesperine", "Vesperine", List.of("adastraplanets"), List.of("adastraplanets:vesperine_ingot"), true);

    private final String id;
    private final int tint;
    private final String zhName;
    private final String enName;
    private final String requiredMod;
    private final List<String> requiredMods;
    private final List<String> ingotProviders;
    /** 是否由本模组自行注册 Mek 原生中间产物（新矿种管线；旧 17 矿暂时为 false） */
    private final boolean ownNativeIntermediates;
    /** 是否把外部来源视为可选；外部来源全部缺失时由本模组提供保底矿脉、物品和中间产物 */
    private final boolean selfFallback;

    private static final String TUNGSTEN_FALLBACK_INGOT = "mekanism_processing_line_extension:tungsten_ingot";

    OreKind(String id, int tint, String zhName, String enName, String requiredMod) {
        this(id, tint, zhName, enName, requiredMod, false);
    }

    OreKind(String id, int tint, String zhName, String enName, String requiredMod, boolean ownNativeIntermediates) {
        this(id, tint, zhName, enName, requiredMod == null ? List.of() : List.of(requiredMod), List.of(), ownNativeIntermediates);
    }

    OreKind(String id, int tint, String zhName, String enName, List<String> requiredMods,
            List<String> ingotProviders, boolean ownNativeIntermediates) {
        this(id, tint, zhName, enName, requiredMods, ingotProviders, ownNativeIntermediates, false);
    }

    OreKind(String id, int tint, String zhName, String enName, List<String> requiredMods,
            List<String> ingotProviders, boolean ownNativeIntermediates, boolean selfFallback) {
        this.id = id;
        this.tint = tint;
        this.zhName = zhName;
        this.enName = enName;
        this.requiredMod = requiredMods.isEmpty() ? null : requiredMods.get(0);
        this.requiredMods = List.copyOf(requiredMods);
        this.ingotProviders = List.copyOf(ingotProviders);
        this.ownNativeIntermediates = ownNativeIntermediates;
        this.selfFallback = selfFallback;
    }

    public String id() {
        return id;
    }

    public int tint() {
        return tint;
    }

    public String zhName() {
        return zhName;
    }

    public String enName() {
        return enName;
    }

    /** 需要的模组 id；null 表示原生矿物 */
    public String requiredMod() {
        return requiredMod;
    }

    /** 任一源模组存在即可（例如钨由 AnvilCraft / NeoECOAE 任一提供锭） */
    public List<String> requiredMods() {
        return requiredMods;
    }

    /**
     * 该矿的实际来源模组集合，用于“所有来源模组都命中模组黑名单”门控。
     *
     * <p>外部来源取 requiredMods；自保底矿额外包含本模组；原生七矿没有 requiredMods，
     * 按 minecraft + mekanism 来源记录。钨按用户明确口径包含 NeoECOAE、Modern Industrialization
     * 与本模组，不再自动加入其他历史候选。</p>
     */
    public List<String> sourceMods() {
        if (this == TUNGSTEN) {
            return List.of("neoecoae", "modern_industrialization",
                    "mekanism_processing_line_extension");
        }
        LinkedHashSet<String> sources = new LinkedHashSet<>(requiredMods);
        if (selfFallback) {
            sources.add("mekanism_processing_line_extension");
        }
        if (sources.isEmpty()) {
            sources.add("minecraft");
            sources.add("mekanism");
        }
        return List.copyOf(sources);
    }

    /** 新矿原生链“粉→锭”可用的锭提供者（按优先级排序） */
    public List<String> ingotProviders() {
        if (selfFallback) {
            // 外部钨源存在时本模组不注册自己的钨链；保底模式下的锭才由本模组提供。
            return usesOwnSeries() ? List.of(TUNGSTEN_FALLBACK_INGOT) : List.of();
        }
        return ingotProviders;
    }

    /** 是否为“外部来源缺失时由本模组保底”的矿种。 */
    public boolean isSelfFallback() {
        return selfFallback;
    }

    /** 外部提供者（requiredMods）是否至少有一个已加载。 */
    public boolean hasExternalProvider() {
        if (requiredMods.isEmpty()) {
            return false;
        }
        for (String mod : requiredMods) {
            if (net.neoforged.fml.ModList.get().isLoaded(mod)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否由本模组注册这个矿的自有中间产物/处理链。
     *
     * <p>普通矿：只要来源模组存在就启用；自保底矿（钨）：只有外部提供者全缺失时才启用，
     * 这样有其他钨来源时不会重复注册中间产物，矿辞/标签直接使用外部物品。</p>
     */
    public boolean usesOwnSeries() {
        if (selfFallback) {
            return !hasExternalProvider();
        }
        return isAvailable();
    }

    public boolean isAvailable() {
        if (selfFallback) {
            return true;
        }
        if (requiredMods.isEmpty()) {
            return true;
        }
        for (String mod : requiredMods) {
            if (net.neoforged.fml.ModList.get().isLoaded(mod)) {
                return true;
            }
        }
        return false;
    }

    public String plasmaName() {
        return id + "_plasma";
    }

    public String pelletName() {
        return id + "_pellet";
    }

    public String fragmentName() {
        return id + "_fragment";
    }

    public String crystalName() {
        return "dirty_" + id + "_crystal";
    }

    /** 是否由本模组注册 Mek 原生中间产物 */
    public boolean ownNativeIntermediates() {
        return selfFallback ? usesOwnSeries() : ownNativeIntermediates;
    }

    /** 数据生成时是否需要生成该矿的原生中间产物配方/模型（自保底矿始终生成，由条件控制加载）。 */
    public boolean definesNativeIntermediates() {
        return selfFallback || ownNativeIntermediates;
    }

    /** 外部来源加载后本模组是否应跳过该矿的完整自有处理链（目前只有自保底钨）。 */
    public boolean shouldSkipOwnChainForExternalSource() {
        return selfFallback && hasExternalProvider();
    }

    public String clumpName() {
        return "clump_" + id;
    }

    public String shardName() {
        return "shard_" + id;
    }

    /** Mek 原生（干净）晶体，区别于本模组的 dirty_<ore>_crystal */
    public String nativeCrystalName() {
        return "crystal_" + id;
    }

    public String dirtyDustName() {
        return "dirty_dust_" + id;
    }

    public String dustName() {
        return "dust_" + id;
    }

    /** 研磨系列产出的致密粉（新物品；与来源模组的粉/本模组普通粉区分）。 */
    public String denseDustName() {
        return "dense_" + id + "_dust";
    }

    /** 再处理产物/研磨原料：含卤<矿物>粉。 */
    public String halogenDustName() {
        return "halogen_remaining_" + id + "_dust";
    }

    /**
     * 致密粉烧炼时的主锭物品。既有新矿使用 ingotProviders，旧矿补一套默认映射（基础 7 矿、
     * allthemodium、alltheores 与 mekanism_extras）。自保底钨由配方生成器单独加保底变体。
     */
    public String primaryIngotItem() {
        if (!ingotProviders.isEmpty()) {
            return ingotProviders.get(0);
        }
        return switch (id) {
            case "iron" -> "minecraft:iron_ingot";
            case "gold" -> "minecraft:gold_ingot";
            case "copper" -> "minecraft:copper_ingot";
            case "osmium" -> "mekanism:ingot_osmium";
            case "tin" -> "mekanism:ingot_tin";
            case "lead" -> "mekanism:ingot_lead";
            case "uranium" -> "mekanism:ingot_uranium";
            case "allthemodium" -> "allthemodium:allthemodium_ingot";
            case "vibranium" -> "allthemodium:vibranium_ingot";
            case "unobtainium" -> "allthemodium:unobtainium_ingot";
            case "naquadah" -> "mekanism_extras:ingot_naquadah";
            default -> "alltheores:" + id + "_ingot";
        };
    }

    public String dirtySlurryName() {
        return "dirty_" + id;
    }

    public String cleanSlurryName() {
        return "clean_" + id;
    }

    /** 本模组自建污浊/纯净浆液的完整化学品 id；旧矿仍指向来源模组 */
    public String dirtySlurryId() {
        if (ownNativeIntermediates) {
            return "mekanism_processing_line_extension:" + dirtySlurryName();
        }
        return slurryId();
    }

    public String cleanSlurryId() {
        if (ownNativeIntermediates) {
            return "mekanism_processing_line_extension:" + cleanSlurryName();
        }
        String dirty = slurryId();
        return dirty.replace(":dirty_", ":clean_");
    }

    /** 原矿/矿锭标签：扩展矿没有 c:ores，用 c:ingots */
    public String ingotTag() {
        return "c:ingots/" + id;
    }

    public String oreTag() {
        return "c:ores/" + id;
    }

    /**
     * R1 溶解后产出的污浊浆液化学品 id。
     * 原生 7 矿在 mekanism；alltheores 在 alltheores（银在 mekmm）；ATM 在 allthemodium；硅岩在 mekanism_extras。
     */
    public String slurryId() {
        String namespace;
        if (requiredMod == null) {
            namespace = "mekanism";
        } else {
            namespace = switch (requiredMod) {
                case "alltheores" -> "silver".equals(id) ? "mekmm" : "alltheores";
                case "allthemodium" -> "allthemodium";
                case "mekanism_extras" -> "mekanism_extras";
                default -> "mekanism";
            };
        }
        return namespace + ":dirty_" + id;
    }

    /** 配方里作为“原矿”使用的标签：ATM/硅岩只有矿锭，alltheores 的矿有原矿 */
    public String sourceTag() {
        if ("allthemodium".equals(requiredMod) || "mekanism_extras".equals(requiredMod)) {
            return ingotTag();
        }
        return oreTag();
    }

    public static OreKind byId(String id) {
        for (OreKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return null;
    }
}
