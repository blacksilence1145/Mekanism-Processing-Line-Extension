package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

/** 语言文件（zh_cn / en_us） */
public class MPPLLanguageProvider extends LanguageProvider {

    private final boolean chinese;

    public MPPLLanguageProvider(PackOutput output, String locale) {
        super(output, MPPLRegistration.MODID, locale);
        this.chinese = "zh_cn".equals(locale);
    }

    @Override
    protected void addTranslations() {
        add("itemGroup." + MPPLRegistration.MODID, chinese ? "通用机械：倍矿产线" : "Mekanism: Processing Line Extension");
        add("itemGroup." + MPPLRegistration.MODID + ".more_intermediates",
                chinese ? "更多中间产物" : "More Intermediates");
        add("jei." + MPPLRegistration.MODID + ".leaching", chinese ? "浸出" : "Leaching");
        add("jei." + MPPLRegistration.MODID + ".plasma_ionizing", chinese ? "等离子化" : "Plasma Ionizing");
        add("jei." + MPPLRegistration.MODID + ".cracking", chinese ? "高能反应" : "High-Energy Reaction");

        for (ExtractingTier tier : ExtractingTier.values()) {
            add("block." + MPPLRegistration.MODID + "." + tier.blockName(), name(tier));
        }
        for (ExtractingTier tier : ExtractingTier.values()) {
            add("description." + MPPLRegistration.MODID + "." + tier.blockName(), description(tier));
        }
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
            for (ExtractingTier tier : ExtractingTier.factoryTiersInDisplayOrder()) {
                if (!tier.isAvailable()) {
                    continue;
                }
                add("block." + MPPLRegistration.MODID + "." + tier.blockName(series), name(tier, series));
                add("description." + MPPLRegistration.MODID + "." + tier.blockName(series), description(tier, series));
            }
        }


        // 新化学品
        add("chemical." + MPPLRegistration.MODID + ".plasma", chinese ? "等离子体" : "Plasma");
        // 每种矿物的中间产物
        for (OreKind ore : OreKind.values()) {
            add("item." + MPPLRegistration.MODID + "." + ore.pelletName(),
                    chinese ? ore.zhName() + "球" : ore.enName() + " Pellet");
            add("item." + MPPLRegistration.MODID + "." + ore.fragmentName(),
                    chinese ? ore.zhName() + "残片" : ore.enName() + " Fragment");
            add("item." + MPPLRegistration.MODID + "." + ore.crystalName(),
                    chinese ? "污浊" + ore.zhName() + "晶体" : "Dirty " + ore.enName() + " Crystal");
            add("chemical." + MPPLRegistration.MODID + "." + ore.plasmaName(),
                    chinese ? ore.zhName() + "等离子体" : ore.enName() + " Plasma");
            if (ore.ownNativeIntermediates()) {
                add("item." + MPPLRegistration.MODID + "." + ore.clumpName(),
                        chinese ? ore.zhName() + "碎块" : ore.enName() + " Clump");
                add("item." + MPPLRegistration.MODID + "." + ore.shardName(),
                        chinese ? ore.zhName() + "碎片" : ore.enName() + " Shard");
                add("item." + MPPLRegistration.MODID + "." + ore.nativeCrystalName(),
                        chinese ? ore.zhName() + "晶体" : ore.enName() + " Crystal");
                add("item." + MPPLRegistration.MODID + "." + ore.dirtyDustName(),
                        chinese ? "污浊" + ore.zhName() + "粉" : "Dirty " + ore.enName() + " Dust");
                add("item." + MPPLRegistration.MODID + "." + ore.dustName(),
                        chinese ? ore.zhName() + "粉" : ore.enName() + " Dust");
                add("chemical." + MPPLRegistration.MODID + "." + ore.dirtySlurryName(),
                        chinese ? "污浊" + ore.zhName() + "浆液" : "Dirty " + ore.enName() + " Slurry");
                add("chemical." + MPPLRegistration.MODID + "." + ore.cleanSlurryName(),
                        chinese ? "纯净" + ore.zhName() + "浆液" : "Clean " + ore.enName() + " Slurry");
            }
        }

        // 玩偶：中英文统一按编号 658..670
        add("block." + MPPLRegistration.MODID + ".doll_658", chinese ? "658号囚犯" : "Prisoner 658");
        for (int i = 1; i <= 12; i++) {
            add("block." + MPPLRegistration.MODID + ".doll_" + (658 + i),
                    chinese ? (658 + i) + "号囚犯" : "Prisoner " + (658 + i));
        }

        // 微缩托卡马克
        add("block." + MPPLRegistration.MODID + ".miniature_tokamak", chinese ? "微缩托卡马克" : "Miniature Tokamak");
        add("description." + MPPLRegistration.MODID + ".miniature_tokamak", chinese
                ? "把反物质与矿石转化为等离子体的机器。"
                : "A machine that converts antimatter and ore into plasma.");
        // 微缩仿星器
        add("block." + MPPLRegistration.MODID + ".miniature_stellarator", chinese ? "微缩仿星器" : "Miniature Stellarator");
        add("description." + MPPLRegistration.MODID + ".miniature_stellarator", chinese
                ? "用氘氚燃料把球裂解为残片的机器。"
                : "A machine that cracks pellets into fragments using fusion fuel.");

        // 游戏内「模组配置」界面（NeoForge ConfigurationScreen）
        add(MPPLRegistration.MODID + ".configuration.title", chinese ? "通用机械：倍矿产线 配置" : "Mekanism: Processing Line Extension Config");
        add(MPPLRegistration.MODID + ".configuration.general", chinese ? "通用设置" : "General");
        add(MPPLRegistration.MODID + ".configuration.general.tooltip", chinese ? "矿物辞典与标签输出优先级" : "Ore dictionary and tagged output priority");
        add(MPPLRegistration.MODID + ".configuration.machines", chinese ? "机器数值" : "Machine Values");
        add(MPPLRegistration.MODID + ".configuration.machines.tooltip", chinese ? "机器能耗、储能与基础处理 tick" : "Machine energy, storage and base tick");
        add(MPPLRegistration.MODID + ".configuration.multipliers", chinese ? "倍矿系数" : "Ore Multipliers");
        add(MPPLRegistration.MODID + ".configuration.multipliers.tooltip", chinese
                ? "各倍矿产线的倍矿系数（改 Mek 配方系数后需要 /reload 才会重算）"
                : "Ore multipliers for each processing line (/reload needed for Mek recipe overrides)");
        addConfig("general.oreDictionary",
                chinese ? "矿物辞典" : "Ore Dictionary",
                chinese ? "只有列表中的矿石 id 会注册整套倍矿配方与全部中间产物；列表外的矿不注册本模组的配方和中间产物（修改后需重启游戏）"
                        : "Only ore ids in this list register the full ore-processing recipes and all intermediates; ores outside the list get no MPPL recipes or intermediates (restart required)");
        addConfig("general.recipeOutputPriority",
                chinese ? "配方输出优先级" : "Recipe Output Priority",
                chinese ? "标签输出配方的物品选择优先级（列表靠前优先；未列出的命名空间排后；本模组作为最后兜底）"
                        : "Priority list of namespaces when resolving tagged recipe outputs (first is highest; unlisted namespaces come after; this mod is last)");
        addConfig("machines.baseTicks", chinese ? "基础处理 tick" : "Base Ticks",
                chinese ? "每次处理所需的基础 tick（速度升级在此基础上加速）" : "Base ticks per operation (speed upgrades speed this up)");
        addConfig("machines.factoryUsage", chinese ? "浸出工厂能耗 (J/t)" : "Leaching Factory Usage (J/t)",
                chinese ? "浸出工厂每 tick 能耗（所有等级相同，单位 J）" : "Energy per tick for leaching factories (same for all tiers, J)");
        addConfig("machines.singleChamberUsage", chinese ? "单体浸出室能耗 (J/t)" : "Leaching Chamber Usage (J/t)",
                chinese ? "单体浸出室每 tick 能耗（单位 J）" : "Energy per tick for the leaching chamber (J)");
        addConfig("machines.machineStorage", chinese ? "机器储能基准 (J)" : "Machine Storage (J)",
                chinese ? "单位 J（4 FE = 10 J）：单体浸出室储能 = 该值；浸出工厂 = 并行数 × 该值（默认 320000 J = 128000 FE）"
                        : "Unit is J (4 FE = 10 J): leaching chamber storage = this; factory = processes × this (default 320000 J = 128000 FE)");
        addConfig("machines.singleChamberTankCapacity",
                chinese ? "单体浸出室储罐容量 (mB)" : "Leaching Chamber Tank Capacity (mB)",
                chinese ? "单体浸出室液体/化学品储罐容量；浸出工厂 = 该值 × 并行数（MEKE/EME 为并行数²）"
                        : "Fluid/chemical tank capacity of the leaching chamber; factories = this × processes (squared for MEKE/EME)");
        addConfig("machines.tokamakTankCapacity",
                chinese ? "托卡马克储罐容量 (mB)" : "Tokamak Tank Capacity (mB)",
                chinese ? "微缩托卡马克每个储罐的容量（mB），默认 10000"
                        : "Capacity of each tokamak tank (mB); default 10000");
        addConfig("machines.stellaratorTankCapacity",
                chinese ? "仿星器储罐容量 (mB)" : "Stellarator Tank Capacity (mB)",
                chinese ? "微缩仿星器储罐的容量（mB），默认 10000"
                        : "Capacity of the stellarator tank (mB); default 10000");
        addConfig("machines.reactorUsage", chinese ? "反应堆能耗 (J/t)" : "Reactor Usage (J/t)",
                chinese ? "微缩托卡马克 / 微缩仿星器每 tick 能耗（单位 J；两台工厂同能耗）" : "Energy per tick for tokamak / stellarator (J; same for factories)");
        addConfig("machines.reactorStorage", chinese ? "反应堆储能 (J)" : "Reactor Storage (J)",
                chinese ? "微缩托卡马克 / 微缩仿星器储能；工厂 = 并行数 × 该值" : "Energy storage of tokamak / stellarator; factories = processes × this");
        addConfig("machines.reprocessingUsage", chinese ? "再处理工厂能耗 (J/t)" : "Reprocessing Factory Usage (J/t)",
                chinese ? "再处理工厂每 tick 能耗（所有等级相同，单位 J；基准 = mekanismelements 单机）" : "Energy per tick for infinity ore reprocessing factories (J; based on the MekanismElements single machine)");
        addConfig("machines.reprocessingStorage", chinese ? "再处理工厂储能基准 (J)" : "Reprocessing Factory Storage Base (J)",
                chinese ? "再处理工厂储能基准（J）：工厂 = 并行数 × 该值" : "Storage base (J) for infinity ore reprocessing factories; factories = processes × this");
        addConfig("machines.reprocessingTankCapacity", chinese ? "再处理工厂储罐容量基准 (mB)" : "Reprocessing Factory Tank Capacity Base (mB)",
                chinese ? "再处理工厂储罐容量基准（mB）：工厂 = 该值 × 并行数（MEKE/EME 为并行数²）" : "Tank capacity base (mB) for infinity ore reprocessing factories; factories = this × processes (squared for MEKE/EME)");
        addConfig("multipliers.reprocessingMultiplier", chinese ? "再处理系数 (x)" : "Reprocessing Multiplier (x)",
                chinese ? "无限矿石再处理：1 污浊粉 → 多少份粉（催化剂 1000 mB 气态海水，默认 10）；设为 0 时不注册再处理配方"
                        : "Infinity ore reprocessing: dusts per dirty dust (1000 mB gaseous seawater catalyst, default 10); 0 disables reprocessing recipes");
        addConfig("multipliers.tokamakMultiplier", chinese ? "托卡马克倍矿系数 (x)" : "Tokamak Multiplier (x)",
                chinese ? "1 原矿最终得到多少锭；必须是高能反应系数的整数倍；设为 0 时不注册原矿/粗矿/粗矿块配方，高能反应系数也自动视为 0"
                        : "Ingots per ore; must be a multiple of the stellarator ratio; 0 disables ore/raw/raw-block recipes and also forces the high-energy ratio to 0");
        addConfig("multipliers.stellaratorRatio", chinese ? "高能反应系数 (残片/球)" : "High-Energy Ratio (fragments/pellet)",
                chinese ? "1 球 → 多少残片；设为 0 时不注册高能反应（cracking）配方" : "Fragments per pellet; 0 disables high-energy cracking recipes");
        addConfig("multipliers.leachingMultiplier", chinese ? "浸出倍矿系数 (x)" : "Leaching Multiplier (x)",
                chinese ? "1 原矿 → 多少污浊晶体；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（残片→晶体等中间产物配方仍保留）"
                        : "Dirty crystals per ore; 0 disables this machine's ore/raw/raw-block recipes (intermediate recipes such as fragment→crystal remain)");
        addConfig("multipliers.enrichmentMultiplier", chinese ? "富集仓倍矿系数 (x)" : "Enrichment Multiplier (x)",
                chinese ? "Mek 富集仓：1 原矿 → 多少粉（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）"
                        : "Mek enrichment chamber: dust per ore (overrides Mek recipes); 0 disables this machine's ore/raw/raw-block recipes (intermediate recipes remain)");
        addConfig("multipliers.purificationMultiplier", chinese ? "提纯仓倍矿系数 (x)" : "Purification Multiplier (x)",
                chinese ? "Mek 提纯仓：1 原矿 → 多少碎块（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）"
                        : "Mek purification chamber: clumps per ore (overrides Mek recipes); 0 disables this machine's ore/raw/raw-block recipes (intermediate recipes remain)");
        addConfig("multipliers.injectionMultiplier", chinese ? "化学压射室倍矿系数 (x)" : "Injection Multiplier (x)",
                chinese ? "Mek 化学压射室：1 原矿 → 多少碎片（覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）"
                        : "Mek injection chamber: shards per ore (overrides Mek recipes); 0 disables this machine's ore/raw/raw-block recipes (intermediate recipes remain)");
        addConfig("multipliers.dissolutionMultiplier", chinese ? "化学溶解室倍矿系数 (x)" : "Dissolution Multiplier (x)",
                chinese ? "Mek 化学溶解室：1 原矿 → 多少份污浊浆液（每份 200mB，覆写原版配方）；设为 0 时不注册该机器的原矿/粗矿/粗矿块配方（中间产物配方仍保留）"
                        : "Mek dissolution chamber: slurry units per ore (200 mB each, overrides Mek recipes); 0 disables this machine's ore/raw/raw-block recipes (intermediate recipes remain)");
    }

    private void addConfig(String path, String name, String tooltip) {
        add(MPPLRegistration.MODID + ".configuration." + path, name);
        add(MPPLRegistration.MODID + ".configuration." + path + ".tooltip", tooltip);
    }

    private String description(ExtractingTier tier) {
        return description(tier, FactorySeries.LEACHING);
    }

    private String description(ExtractingTier tier, FactorySeries series) {
        if (!tier.isFactory()) {
            return chinese
                    ? "把液体、化学品与物品按配方转化为物品的浸出机器。"
                    : "A leaching machine that converts a fluid, a chemical and an item into items.";
        }
        return chinese
                ? "可并行处理 " + tier.processes() + " 个配方的" + series.zhName() + "。"
                : "A " + series.enName() + " that can run " + tier.processes() + " recipes in parallel.";
    }

    private String name(ExtractingTier tier) {
        return name(tier, FactorySeries.LEACHING);
    }

    private String name(ExtractingTier tier, FactorySeries series) {
        if (!tier.isFactory()) {
            return chinese ? "化学浸出室" : "Chemical Leaching Chamber";
        }
        String prefix = switch (tier) {
            case BASIC -> chinese ? "基础" : "Basic";
            case ADVANCED -> chinese ? "高级" : "Advanced";
            case ELITE -> chinese ? "精英" : "Elite";
            case ULTIMATE -> chinese ? "终极" : "Ultimate";
            case OVERCLOCKED -> chinese ? "超频" : "Overclocked";
            case QUANTUM -> chinese ? "量子" : "Quantum";
            case DENSE -> chinese ? "致密" : "Dense";
            case MULTIVERSAL -> chinese ? "超阈限" : "Multiversal";
            case CREATIVE -> chinese ? "创造" : "Creative";
            case ABSOLUTE -> chinese ? "绝对" : "Absolute";
            case SUPREME -> chinese ? "至尊" : "Supreme";
            case COSMIC -> chinese ? "寰宇支配" : "Cosmic";
            case INFINITE -> chinese ? "悖论无限" : "Infinite";
            case ABSOLUTE_OVERCLOCKED -> chinese ? "绝对超频" : "Absolute Overclocked";
            case SUPREME_QUANTUM -> chinese ? "至尊量子" : "Supreme Quantum";
            case COSMIC_DENSE -> chinese ? "宇宙致密" : "Cosmic Dense";
            case INFINITE_MULTIVERSAL -> chinese ? "无限多元" : "Infinite Multiversal";
            default -> chinese ? "未知" : "Unknown";
        };
        return chinese ? prefix + series.zhName() : prefix + " " + series.enName();
    }
}
