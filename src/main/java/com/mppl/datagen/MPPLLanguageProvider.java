package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.compression.CompressionType;
import com.mppl.content.FactorySeries;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedModuleStage;
import com.mppl.content.module.IntegratedModules;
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
        String causalDescription = chinese
                ? "一台经过神秘技术改造的机器，可以处理超越因果的压缩原料"
                : "A machine modified with mysterious technology that can process compressed materials beyond causality.";
        add("itemGroup." + MPPLRegistration.MODID, chinese ? "通用机械：倍矿产线" : "Mekanism: Processing Line Extension");
        add("fml.menu.mods.info.description." + MPPLRegistration.MODID, chinese
                ? "接管并拓展Mekanism的五倍矿产线，并增加了许多新内容"
                : "Takes over and expands Mekanism's 5x ore processing line and adds many new features.");
        add("itemGroup." + MPPLRegistration.MODID + ".more_intermediates",
                chinese ? "更多中间产物（原版）" : "More Intermediates (Vanilla)");
        add("itemGroup." + MPPLRegistration.MODID + ".ore_intermediates",
                chinese ? "更多中间产物" : "More Intermediates");
        add("itemGroup." + MPPLRegistration.MODID + ".modules",
                chinese ? "处理模块" : "Processing Modules");

        // 一体机处理模块：全部模块共享阶段/基础线程/速度档案提示；模块名由独立规格提供。
        add("module." + MPPLRegistration.MODID + ".tooltip.stage",
                chinese ? "适用阶段: %s" : "Stage: %s");
        add("module." + MPPLRegistration.MODID + ".tooltip.parallel",
                chinese ? "基础线程: %s" : "Base threads: %s");
        add("module." + MPPLRegistration.MODID + ".tooltip.speed",
                chinese ? "速度档案: %s" : "Speed profile: %s");
        add("module." + MPPLRegistration.MODID + ".speed.generic",
                chinese ? "通用" : "Generic");
        add("module." + MPPLRegistration.MODID + ".speed.washing",
                chinese ? "2^速度升级" : "2^Speed Upgrades");
        add("module." + MPPLRegistration.MODID + ".speed.adaptive",
                chinese ? "自适应" : "Adaptive");
        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            add(stage.translationKey(), chinese ? stage.zhName() : stage.enName());
        }
        add("module." + MPPLRegistration.MODID + ".stage.all_except_2",
                chinese ? "全部阶段（第二阶段除外）" : "All stages except 2");
        for (IntegratedModuleSpec spec : IntegratedModules.all()) {
            add("item." + MPPLRegistration.MODID + "." + spec.id(),
                    chinese ? spec.zhName() : spec.enName());
        }
        add("item." + MPPLRegistration.MODID + ".void_gauge_dropper",
                chinese ? "虚空量规滴管" : "Void Gauge Dropper");
        add("item." + MPPLRegistration.MODID + ".void_gauge_dropper.tooltip",
                chinese ? "点击罐体可销毁整罐内容（化学品或流体）"
                        : "Click a tank to void its entire contents (chemical or fluid).");
        add("item." + MPPLRegistration.MODID + ".guide",
                chinese ? "指南" : "Guide");
        add("item." + MPPLRegistration.MODID + ".guide.tooltip",
                chinese ? "打开本模组的游戏内指南" : "Opens this mod's in-game guide.");
        add("gui." + MPPLRegistration.MODID + ".guide.missing",
                chinese ? "需要安装 GuideME 才能打开指南" : "GuideME is required to open the guide.");

        add("jei." + MPPLRegistration.MODID + ".leaching", chinese ? "浸出" : "Leaching");
        add("jei." + MPPLRegistration.MODID + ".plasma_ionizing", chinese ? "等离子化" : "Plasma Ionizing");
        add("jei." + MPPLRegistration.MODID + ".cracking", chinese ? "高能反应" : "High-Energy Reaction");
        add("jei." + MPPLRegistration.MODID + ".chemical_async", chinese ? "化学品异步处理" : "Chemical Async Processing");
        add("jei." + MPPLRegistration.MODID + ".chemical_async.plan_info",
                chinese ? "基础每批 %s mB · %s 次操作 · %s 层" : "%s mB / base batch · %s operations · %s levels");
        add("jei." + MPPLRegistration.MODID + ".chemical_async.leaf_count",
                chinese ? "原料 %s 种 · 配方节点 %s 个" : "%s leaf chemicals · %s recipe nodes");

        for (ExtractingTier tier : ExtractingTier.values()) {
            add("block." + MPPLRegistration.MODID + "." + tier.blockName(), name(tier));
        }
        for (ExtractingTier tier : ExtractingTier.values()) {
            add("description." + MPPLRegistration.MODID + "." + tier.blockName(), description(tier));
        }
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING, FactorySeries.ADSORPTION}) {
            for (ExtractingTier tier : ExtractingTier.factoryTiersInDisplayOrder()) {
                if (!tier.isAvailable()) {
                    continue;
                }
                add("block." + MPPLRegistration.MODID + "." + tier.blockName(series), name(tier, series));
                add("description." + MPPLRegistration.MODID + "." + tier.blockName(series), description(tier, series));
            }
        }


        // 新化学品
        add("chemical." + MPPLRegistration.MODID + ".oleum", chinese ? "发烟硫酸" : "Oleum");
        add("chemical." + MPPLRegistration.MODID + ".high_purity_xenon", chinese ? "高纯氙" : "High-Purity Xenon");
        add("chemical." + MPPLRegistration.MODID + ".weakly_interacting_massive_particle", chinese ? "暗物质" : "Dark Matter");
        add("chemical." + MPPLRegistration.MODID + ".strontium_90", chinese ? "锶-90" : "Strontium-90");
        add("chemical." + MPPLRegistration.MODID + ".americium_241", chinese ? "镅-241" : "Americium-241");
        add("chemical." + MPPLRegistration.MODID + ".sculk_matter", chinese ? "幽匿物质" : "Sculk Matter");
        add("fluid_type." + MPPLRegistration.MODID + ".high_purity_liquid_xenon",
                chinese ? "高纯液态氙" : "High-Purity Liquid Xenon");
        add("block." + MPPLRegistration.MODID + ".high_purity_liquid_xenon",
                chinese ? "高纯液态氙" : "High-Purity Liquid Xenon");
        add("item." + MPPLRegistration.MODID + ".high_purity_liquid_xenon_bucket",
                chinese ? "高纯液态氙桶" : "High-Purity Liquid Xenon Bucket");
        // 1.2.0 第二批/第三批物品
        add("item." + MPPLRegistration.MODID + ".cryogenic_adsorbent",
                chinese ? "低温吸附剂" : "Cryogenic Adsorbent");
        add("item." + MPPLRegistration.MODID + ".gravity_alloy",
                chinese ? "引力合金" : "Gravity Alloy");
        add("item." + MPPLRegistration.MODID + ".event_horizon_control_circuit",
                chinese ? "事件视界控制电路" : "Event Horizon Control Circuit");
        add("item." + MPPLRegistration.MODID + ".enriched_sculk_cluster",
                chinese ? "富集幽匿团块" : "Enriched Sculk Cluster");
        add("item." + MPPLRegistration.MODID + ".refined_sculk_ingot",
                chinese ? "强化幽匿锭" : "Refined Sculk Ingot");
        for (CompressionType type : CompressionType.values()) {
            String zh = switch (type) {
                case ORE -> "压缩原矿";
                case RAW_ORE -> "压缩粗矿";
                case RAW_ORE_BLOCK -> "压缩粗矿块";
                case PELLET -> "压缩矿球";
                case FRAGMENT -> "压缩残片";
                case DIRTY_CRYSTAL -> "压缩污浊晶体";
                case CRYSTAL -> "压缩晶体";
                case SHARD -> "压缩碎片";
                case CLUMP -> "压缩碎块";
                case DIRTY_DUST -> "压缩污浊粉";
                case DUST -> "压缩粉";
                case HALOGEN_REMAINING_DUST -> "压缩含卤粉";
                case DENSE_DUST -> "压缩致密粉";
                case INGOT -> "压缩锭";
            };
            String en = switch (type) {
                case ORE -> "Compressed Ore";
                case RAW_ORE -> "Compressed Raw Ore";
                case RAW_ORE_BLOCK -> "Compressed Raw Block";
                case PELLET -> "Compressed Pellet";
                case FRAGMENT -> "Compressed Fragment";
                case DIRTY_CRYSTAL -> "Compressed Dirty Crystal";
                case CRYSTAL -> "Compressed Crystal";
                case SHARD -> "Compressed Shard";
                case CLUMP -> "Compressed Clump";
                case DIRTY_DUST -> "Compressed Dirty Dust";
                case DUST -> "Compressed Dust";
                case HALOGEN_REMAINING_DUST -> "Compressed Halogen-Containing Dust";
                case DENSE_DUST -> "Compressed Dense Dust";
                case INGOT -> "Compressed Ingot";
            };
            add("item." + MPPLRegistration.MODID + "." + type.itemId(), chinese ? zh : en);
        }
        add("block." + MPPLRegistration.MODID + ".compressed_dense_dust",
                chinese ? "压缩致密粉" : "Compressed Dense Dust");
        add("block." + MPPLRegistration.MODID + ".compressed_ore",
                chinese ? "压缩原矿" : "Compressed Ore");
        add("tooltip." + MPPLRegistration.MODID + ".compressed_ore",
                chinese ? "矿辞: %s" : "Ore: %s");
        add("tooltip." + MPPLRegistration.MODID + ".compressed_item.invalid",
                chinese ? "无效的压缩数据" : "Invalid compressed data");
        // 每种矿物的中间产物
        for (OreKind ore : OreKind.values()) {
            add("item." + MPPLRegistration.MODID + ".adsorbent_" + ore.id(),
                    chinese ? ore.zhName() + "吸附剂" : ore.enName() + " Adsorbent");
            add("item." + MPPLRegistration.MODID + "." + ore.pelletName(),
                    chinese ? ore.zhName() + "球" : ore.enName() + " Pellet");
            add("item." + MPPLRegistration.MODID + "." + ore.fragmentName(),
                    chinese ? ore.zhName() + "残片" : ore.enName() + " Fragment");
            add("item." + MPPLRegistration.MODID + "." + ore.crystalName(),
                    chinese ? "污浊" + ore.zhName() + "晶体" : "Dirty " + ore.enName() + " Crystal");
            add("chemical." + MPPLRegistration.MODID + "." + ore.plasmaName(),
                    chinese ? ore.zhName() + "等离子体" : ore.enName() + " Plasma");
            add("block." + MPPLRegistration.MODID + "." + ore.denseDustName(),
                    chinese ? "致密" + ore.zhName() + "粉" : "Dense " + ore.enName() + " Dust");
            add("item." + MPPLRegistration.MODID + "." + ore.halogenDustName(),
                    chinese ? "含卤" + ore.zhName() + "粉" : "Halogen-Containing " + ore.enName() + " Dust");
            if (ore.definesNativeIntermediates()) {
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

        add("block." + MPPLRegistration.MODID + ".large_chemical_asynchronous_processing_factory",
                chinese ? "大型化学品异步处理阵列" : "Large Chemical Asynchronous Processing Array");
        add("description." + MPPLRegistration.MODID + ".large_chemical_asynchronous_processing_factory", chinese
                ? "一台同时处理多种化学品混合配方，直接产出复杂化工产物的机器"
                : "A machine that processes mixed recipes of multiple chemicals at once, directly producing complex chemical products.");
        add("block." + MPPLRegistration.MODID + ".large_chemical_washer",
                chinese ? "大型化学清洗机" : "Large Chemical Washer");
        add("description." + MPPLRegistration.MODID + ".large_chemical_washer", chinese
                ? "一台能够处理未经处理的浆液，为结晶作准备的终极机器。"
                : "An ultimate machine that cleans unprocessed slurry and prepares it for crystallization.");
        add("block." + MPPLRegistration.MODID + ".advanced_seawater_pump",
                chinese ? "先进海水泵" : "Advanced Seawater Pump");
        add("description." + MPPLRegistration.MODID + ".advanced_seawater_pump", chinese
                ? "这台泵可用于在海洋生物群系中抽取海水，且更加高效。"
                : "This pump can extract seawater in ocean biomes and is more efficient.");
        add("block." + MPPLRegistration.MODID + ".dark_matter_detector",
                chinese ? "暗物质探测器" : "Dark Matter Detector");
        add("description." + MPPLRegistration.MODID + ".dark_matter_detector", chinese
                ? "一台在地底捕获暗物质的机器，在末地貌似能捕获到更多。"
                : "A machine that captures dark matter underground; it seems to capture more in the End.");
        add("block." + MPPLRegistration.MODID + ".radioisotope_thermoelectric_generator",
                chinese ? "同位素热电机" : "Radioisotope Thermoelectric Generator");
        add("description." + MPPLRegistration.MODID + ".radioisotope_thermoelectric_generator", chinese
                ? "一台将放射性同位素的热效应产生的热能转化为电能的发电机。"
                : "A generator that converts heat generated by radioisotopes into electricity.");
        add("block." + MPPLRegistration.MODID + ".black_hole_horizon_compressor",
                chinese ? "黑洞视界压缩机" : "Black Hole Horizon Compressor");
        add("description." + MPPLRegistration.MODID + ".black_hole_horizon_compressor", chinese
                ? "一台神秘的机器，能对物品进行压缩。"
                : "A mysterious machine that compresses items.");
        add("block." + MPPLRegistration.MODID + ".white_hole_horizon_decompressor",
                chinese ? "白洞视界解压机" : "White Hole Horizon Decompressor");
        add("description." + MPPLRegistration.MODID + ".white_hole_horizon_decompressor", chinese
                ? "一台神秘的机器，能对物品进行解压。"
                : "A mysterious machine that decompresses items.");
        add("block." + MPPLRegistration.MODID + ".casuality_plasma_ionizing_factory",
                chinese ? "因果律等离子化工厂" : "Casuality Plasma Ionizing Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_plasma_ionizing_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_enriching_factory",
                chinese ? "因果律富集工厂" : "Casuality Enriching Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_enriching_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_smelting_factory",
                chinese ? "因果律熔炼工厂" : "Casuality Smelting Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_smelting_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_grinding_factory",
                chinese ? "因果律研磨工厂" : "Casuality Grinding Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_grinding_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_reprocessing_factory",
                chinese ? "因果律再处理工厂" : "Casuality Reprocessing Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_reprocessing_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_cracking_factory",
                chinese ? "因果律高能反应工厂" : "Casuality Cracking Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_cracking_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_crashing_factory",
                chinese ? "因果律粉碎工厂" : "Casuality Crashing Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_crashing_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_purifying_factory",
                chinese ? "因果律提纯工厂" : "Casuality Purifying Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_purifying_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_injecting_factory",
                chinese ? "因果律压射工厂" : "Casuality Injecting Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_injecting_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_leaching_factory",
                chinese ? "因果律浸出工厂" : "Casuality Leaching Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_leaching_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_dissolving_factory",
                chinese ? "因果律溶解工厂" : "Casuality Dissolving Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_dissolving_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_washing_factory",
                chinese ? "因果律清洗工厂" : "Casuality Washing Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_washing_factory", causalDescription);
        add("block." + MPPLRegistration.MODID + ".casuality_crystallizing_factory",
                chinese ? "因果律结晶工厂" : "Casuality Crystallizing Factory");
        add("description." + MPPLRegistration.MODID + ".casuality_crystallizing_factory", causalDescription);
        add("gui.mppl.detector.energy_usage", chinese ? "能耗: %s" : "Energy: %s");
        add("gui.mppl.detector.low_y", chinese ? "位于 y≤-50: %s" : "At y≤-50: %s");
        add("gui.mppl.detector.end_bonus", chinese ? "末地产量: ×3" : "The End output: ×3");
        add("gui.mppl.yes", chinese ? "是" : "Yes");
        add("gui.mppl.no", chinese ? "否" : "No");
        add("gui.mppl.generator.production", chinese ? "产能: %s" : "Output: %s");
        add("gui.mppl.generator.output", chinese ? "产出: %s" : "Output: %s");
        add("gui.mppl.generator.max_output", chinese ? "最大输出: %s" : "Max Output: %s");
        add("gui.mppl.generator.energy_stored", chinese ? "储能: %s" : "Stored: %s");
        add("gui.mppl.generator.fuel_rate", chinese ? "消耗速度: %s" : "Burn Rate: %s mB/t");
        add("block." + MPPLRegistration.MODID + ".integrated_ore_processing_system",
                chinese ? "集成矿物处理系统" : "Integrated Ore Processing System");
        add("description." + MPPLRegistration.MODID + ".integrated_ore_processing_system", chinese
                ? "一台承包几乎整条矿物倍增产线的机器，需要在各阶段模块槽放入对应的处理模块"
                : "A machine that handles almost the entire ore multiplication line; install the matching processing module in each stage's module slot.");
        add("block." + MPPLRegistration.MODID + ".grinder", chinese ? "研磨机" : "Grinder");
        add("description." + MPPLRegistration.MODID + ".grinder", chinese
                ? "一台将矿物粉与砂叶粉一起研磨，对矿物进一步富集的机器"
                : "A machine that grinds mineral dust together with sandleaf dust to further enrich the mineral.");
        add("jei." + MPPLRegistration.MODID + ".grinding", chinese ? "研磨" : "Grinding");
        add("jei." + MPPLRegistration.MODID + ".dark_matter_detector",
                chinese ? "暗物质探测" : "Dark Matter Detection");
        add("jei." + MPPLRegistration.MODID + ".dark_matter_detector.ticks",
                chinese ? "基础: %s tick" : "Base: %s ticks");
        add("jei." + MPPLRegistration.MODID + ".dark_matter_detector.speed",
                chinese ? "速度: 可缩至1/10" : "Speed: to 1/10");
        add("jei." + MPPLRegistration.MODID + ".dark_matter_detector.depth",
                chinese ? "深度: y≤-50" : "Depth: y≤-50");
        add("jei." + MPPLRegistration.MODID + ".dark_matter_detector.end",
                chinese ? "末地: 产出 ×3" : "The End: ×3");

        // 1.2.0 钨 / 富集钨 / 钨钢 / 砂叶
        add("block." + MPPLRegistration.MODID + ".cobalt_ore", chinese ? "钴矿" : "Cobalt Ore");
        add("block." + MPPLRegistration.MODID + ".deepslate_cobalt_ore",
                chinese ? "深层钴矿" : "Deepslate Cobalt Ore");
        add("block." + MPPLRegistration.MODID + ".raw_cobalt_block",
                chinese ? "粗钴块" : "Raw Cobalt Block");
        add("block." + MPPLRegistration.MODID + ".cobalt_block",
                chinese ? "钴块" : "Cobalt Block");
        add("item." + MPPLRegistration.MODID + ".raw_cobalt", chinese ? "粗钴" : "Raw Cobalt");
        add("item." + MPPLRegistration.MODID + ".cobalt_ingot", chinese ? "钴锭" : "Cobalt Ingot");
        add("item." + MPPLRegistration.MODID + ".cobalt_nugget", chinese ? "钴粒" : "Cobalt Nugget");
        add("item." + MPPLRegistration.MODID + ".enriched_cobalt",
                chinese ? "富集钴" : "Enriched Cobalt");
        add("chemical." + MPPLRegistration.MODID + ".cobalt",
                chinese ? "钴" : "Cobalt");
        add("block." + MPPLRegistration.MODID + ".tungsten_ore", chinese ? "钨矿" : "Tungsten Ore");
        add("block." + MPPLRegistration.MODID + ".deepslate_tungsten_ore",
                chinese ? "深层钨矿" : "Deepslate Tungsten Ore");
        add("block." + MPPLRegistration.MODID + ".raw_tungsten_block",
                chinese ? "粗钨块" : "Raw Tungsten Block");
        add("block." + MPPLRegistration.MODID + ".tungsten_block",
                chinese ? "钨块" : "Tungsten Block");
        add("block." + MPPLRegistration.MODID + ".sandleaf", chinese ? "砂叶" : "Sandleaf");
        add("item." + MPPLRegistration.MODID + ".raw_tungsten", chinese ? "粗钨" : "Raw Tungsten");
        add("item." + MPPLRegistration.MODID + ".tungsten_ingot", chinese ? "钨锭" : "Tungsten Ingot");
        add("item." + MPPLRegistration.MODID + ".tungsten_nugget", chinese ? "钨粒" : "Tungsten Nugget");
        add("item." + MPPLRegistration.MODID + ".enriched_tungsten",
                chinese ? "富集钨" : "Enriched Tungsten");
        add("chemical." + MPPLRegistration.MODID + ".tungsten",
                chinese ? "钨" : "Tungsten");
        add("item." + MPPLRegistration.MODID + ".tungstensteel_dust",
                chinese ? "钨钢粉" : "Tungstensteel Dust");
        add("item." + MPPLRegistration.MODID + ".tungstensteel_ingot",
                chinese ? "钨钢锭" : "Tungstensteel Ingot");
        add("item." + MPPLRegistration.MODID + ".tungstensteel_nugget",
                chinese ? "钨钢粒" : "Tungstensteel Nugget");
        add("block." + MPPLRegistration.MODID + ".tungstensteel_block",
                chinese ? "钨钢块" : "Tungstensteel Block");
        add("block." + MPPLRegistration.MODID + ".tungstensteel_casing",
                chinese ? "钨钢机壳" : "Tungstensteel Casing");
        add("description." + MPPLRegistration.MODID + ".tungstensteel_casing", chinese
                ? "更加坚固耐用的机壳，能适应更极端的工作环境"
                : "A sturdier, more durable casing capable of withstanding harsher working environments.");
        add("item." + MPPLRegistration.MODID + ".sandleaf_dust",
                chinese ? "砂叶粉" : "Sandleaf Dust");
        add("item." + MPPLRegistration.MODID + ".eternal_sandleaf_dust",
                chinese ? "永恒砂叶粉" : "Eternal Sandleaf Dust");
        // 可选神秘农业作物（由 MA 注册在 mysticalagriculture 命名空间；未安装 MA 时这些键无害存在）
        add("crop." + MPPLRegistration.MODID + ".sandleaf", chinese ? "砂叶" : "Sandleaf");
        add("block.mysticalagriculture.sandleaf_crop", chinese ? "砂叶作物" : "Sandleaf Crop");
        add("item.mysticalagriculture.sandleaf_essence", chinese ? "砂叶精华" : "Sandleaf Essence");
        add("item.mysticalagriculture.sandleaf_seeds", chinese ? "砂叶种子" : "Sandleaf Seeds");
        add("crop." + MPPLRegistration.MODID + ".tungsten", chinese ? "钨" : "Tungsten");
        add("block.mysticalagriculture.tungsten_crop", chinese ? "钨作物" : "Tungsten Crop");
        add("item.mysticalagriculture.tungsten_essence", chinese ? "钨精华" : "Tungsten Essence");
        add("item.mysticalagriculture.tungsten_seeds", chinese ? "钨种子" : "Tungsten Seeds");

        // 玩偶：中英文统一按编号 658..670
        add("block." + MPPLRegistration.MODID + ".doll_658", chinese ? "658号囚犯" : "Prisoner 658");
        for (int i = 1; i <= 12; i++) {
            add("block." + MPPLRegistration.MODID + ".doll_" + (658 + i),
                    chinese ? (658 + i) + "号囚犯" : "Prisoner " + (658 + i));
        }

        // 微缩托卡马克
        add("block." + MPPLRegistration.MODID + ".miniature_tokamak", chinese ? "微缩托卡马克" : "Miniature Tokamak");
        add("description." + MPPLRegistration.MODID + ".miniature_tokamak", chinese
                ? "一台利用反物质所蕴含的巨大能量将矿物等离子化的机器"
                : "A machine that uses the immense energy contained in antimatter to ionize minerals into plasma.");
        // 微缩仿星器
        add("block." + MPPLRegistration.MODID + ".miniature_stellarator", chinese ? "微缩仿星器" : "Miniature Stellarator");
        add("description." + MPPLRegistration.MODID + ".miniature_stellarator", chinese
                ? "一台能进行小型聚变反应的机器"
                : "A machine capable of carrying out small-scale fusion reactions.");
        // 化学品异步处理阵列
        add("block." + MPPLRegistration.MODID + ".chemical_asynchronous_processing_factory",
                chinese ? "化学品异步处理阵列" : "Chemical Asynchronous Processing Array");
        add("description." + MPPLRegistration.MODID + ".chemical_asynchronous_processing_factory", chinese
                ? "一台同时处理多种化学品混合配方，直接产出复杂化工产物的机器"
                : "A machine that processes mixed recipes of multiple chemicals at once, directly producing complex chemical products.");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.select_title",
                chinese ? "选择目标化学品" : "Select Target Chemical");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.search",
                chinese ? "搜索化学品" : "Search chemicals");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.clear",
                chinese ? "清除目标" : "Clear Target");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.close",
                chinese ? "关闭" : "Close");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.no_targets",
                chinese ? "没有可生产的目标" : "No producible targets");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.plan_info",
                chinese ? "基础每批 %s mB · %s 次操作" : "%s mB / base batch · %s ops");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.select_short",
                chinese ? "目标" : "Target");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.no_target",
                chinese ? "目标: 无" : "Target: none");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.target",
                chinese ? "目标: %s" : "Target: %s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.tank_input",
                chinese ? "输入: %s" : "Input: %s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.tank_idle",
                chinese ? "空闲（不接受化学品）" : "Idle (accepts no chemicals)");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.leaf_group",
                chinese ? "任意 %s" : "Any %s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.full_expansion",
                chinese ? "完整展开" : "Full expansion");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.stop_variant",
                chinese ? "停 %s" : "Stop %s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.select_variant_title",
                chinese ? "选择处理方案" : "Select Processing Variant");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.search_variant",
                chinese ? "搜索目标/停点" : "Search targets/stops");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.processes",
                chinese ? "线程" : "Threads");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.back",
                chinese ? "返回" : "Back");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.worker_idle",
                chinese ? "空闲" : "Idle");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.worker_waiting",
                chinese ? "等待" : "Waiting");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.process_summary",
                chinese ? "线程 %s/%s" : "Threads %s/%s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.process_batch",
                chinese ? "批量×%s" : "Batch x%s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.worker_active",
                chinese ? "已启用 worker: %s" : "Active workers: %s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.throttled",
                chinese ? "限流" : "Throttled");
        add("gui." + MPPLRegistration.MODID + ".integrated.machines",
                chinese ? "模块" : "Modules");
        add("gui." + MPPLRegistration.MODID + ".integrated.back",
                chinese ? "返回" : "Back");
        add("gui." + MPPLRegistration.MODID + ".integrated.threads",
                chinese ? "当前线程:" : "Threads:");
        add("gui." + MPPLRegistration.MODID + ".integrated.products",
                chinese ? "产物" : "Products");
        add("gui." + MPPLRegistration.MODID + ".integrated.orders",
                chinese ? "订单" : "Orders");
        add("gui." + MPPLRegistration.MODID + ".integrated.stats",
                chinese ? "吞吐" : "Stats");
        add("gui." + MPPLRegistration.MODID + ".integrated.none",
                chinese ? "无" : "None");
        add("gui." + MPPLRegistration.MODID + ".integrated.order.title",
                chinese ? "订单队列（FIFO）" : "Order Queue (FIFO)");
        add("gui." + MPPLRegistration.MODID + ".integrated.order.current",
                chinese ? "当前订单: %s" : "Current order: %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.order.next",
                chinese ? "下一订单: %s" : "Next order: %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.order.hint_slot",
                chinese ? "一叠 = 一张订单；按 1→9 顺序执行" : "One stack = one order; processed 1→9");
        add("gui." + MPPLRegistration.MODID + ".integrated.order.hint",
                chinese ? "当前订单不可取出；后面的未开始订单可手动取出。"
                        : "The current order cannot be removed; later not-started orders can be taken out.");
        add("gui." + MPPLRegistration.MODID + ".integrated.order_entry", "%s ×%s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.loading",
                chinese ? "正在收集诊断数据…" : "Collecting diagnostics...");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.header",
                chinese ? "路线 %s→10 | 目标: %s | M=%s R=%s | 单矿预计: %s"
                        : "Route %s→10 | Target: %s | M=%s R=%s | Expected per ore: %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.topology",
                chinese ? "P_min=%s N_min=%s L=%s | 阶段2并行=%s"
                        : "P_min=%s N_min=%s L=%s | Stage 2 parallel=%s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.energy",
                chinese ? "能量: %s/%s J | 当前 %s J/t | 每操作等效 %s J"
                        : "Energy: %s/%s J | Current %s J/t | Per-operation equivalent %s J");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.bottleneck",
                chinese ? "当前瓶颈: %s" : "Current bottleneck: %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.stage",
                chinese ? "阶段%s 并行 %s→%s | 批次 %s | tick %s | 理论 %s/s | %s"
                        : "Stage %s parallel %s→%s | Batch %s | Ticks %s | Theoretical %s/s | %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.cache_capacity",
                chinese ? "容量: 内部物品槽 %s / 入口 %s / 输出槽 %s / 内部罐 %s / 外部罐 %s"
                        : "Capacity: internal item slot %s / entry %s / output slots %s / internal tanks %s / external tanks %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.cache_current",
                chinese ? "存量: 入口 %s / 订单 %s / 内部 等离子 %s 污浊 %s 纯净 %s / 输出 %s"
                        : "Stored: entry %s / orders %s / internal plasma %s dirty %s clean %s / output %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.tank", "%s: %s/%s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.orders",
                chinese ? "订单: 当前 %s | 下一 %s" : "Orders: current %s | next %s");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.clearing",
                chinese ? "%s（清理中）" : "%s (clearing)");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.parallel",
                chinese ? "并行/批量上限" : "Parallel/batch cap");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.item_input",
                chinese ? "输入物品不足" : "Input item shortage");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.chemical_input",
                chinese ? "化学品不足" : "Chemical shortage");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.fluid_input",
                chinese ? "流体不足" : "Fluid shortage");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.item_output",
                chinese ? "输出物品已满" : "Item output full");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.chemical_output",
                chinese ? "输出化学品已满" : "Chemical output full");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.energy",
                chinese ? "能量不足" : "Not enough energy");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.running",
                chinese ? "运行中" : "Running");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.ready",
                chinese ? "可运行" : "Ready");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.idle",
                chinese ? "等待中" : "Idle");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.no_route",
                chinese ? "模块不完整/路线无效" : "Incomplete modules / invalid route");
        add("gui." + MPPLRegistration.MODID + ".integrated.diag.reason.no_recipe",
                chinese ? "没有配方" : "No recipe");

        // 游戏内「模组配置」界面（NeoForge ConfigurationScreen）
        add(MPPLRegistration.MODID + ".configuration.title", chinese ? "通用机械：倍矿产线 配置" : "Mekanism: Processing Line Extension Config");
        addConfigSection("common", "通用", "Common", "压缩与矿物黑名单", "Compression and ore blacklists");
        addConfig("common.compressionAmount", "压缩数量", "Compression Batch",
                "压缩 N 个中间产物为 1 个，解压时还原 N 个", "Compress N intermediates into one item; decompression restores N");
        addConfig("common.oreBlacklist", "矿物黑名单", "Ore Blacklist",
                "不注册配方的矿物 id，默认空；改后需重启", "Ore ids excluded from recipes; empty by default; restart after changing");
        addConfig("common.modOreBlacklist", "模组矿物黑名单", "Mod Ore Blacklist",
                "某矿物的所有来源模组都在此表中时禁用该矿物，默认 adastraplanets；改后需重启", "Disable an ore when all its source mods are listed; defaults to adastraplanets; restart after changing");
        addConfigSection("general", "常规", "General", "配方 tick、输出优先级与集成机输出行", "Recipe ticks, output priority and integrated output rows");
        addConfig("general.recipeOutputPriority", "标签输出优先级", "Recipe Output Priority",
                "标签配方输出命名空间，靠前者优先", "Namespace priority for tagged recipe outputs; earlier entries win");
        addConfig("general.baseTicks", "基础处理时间 (tick)", "Base Operation Ticks",
                "单次操作的基础 tick，速度升级可缩短", "Base ticks per operation; speed upgrades reduce it");
        addConfig("general.chemicalAsyncTicksPerOperation", "异步阵列基础 tick", "Async Base Ticks",
                "等价于一次化学品灌注的基础 tick", "Base ticks per equivalent chemical infusing operation");
        addConfig("general.integratedOreOutputRows", "集成机输出行数", "Integrated Output Rows",
                "集成机输出缓冲 9×n 行，修改后需重进世界", "Integrated output buffer rows (9×n); re-enter the world after changing");
        addConfigSection("machineStorage", "机器存储", "Machine Storage", "机器储能与储罐容量", "Machine energy storage and tank capacities");
        addConfig("machineStorage.grinderStorage", "研磨机储能 (J)", "Grinder Storage (J)",
                "研磨机的能量缓存", "Grinder energy buffer");
        addConfig("machineStorage.machineStorage", "机器储能基数 (J)", "Machine Storage Base (J)",
                "浸出室与浸出工厂的基础储能；工厂按并行数放大", "Base storage for the leaching chamber and factories; factories scale by processes");
        addConfig("machineStorage.singleChamberTankCapacity", "浸出室储罐容量 (mB)", "Leaching Chamber Tank (mB)",
                "单体浸出室的流体/化学品储罐容量", "Fluid/chemical tank capacity of the leaching chamber");
        addConfig("machineStorage.tokamakTankCapacity", "托卡马克储罐容量 (mB)", "Tokamak Tank (mB)",
                "微缩托卡马克的储罐容量", "Tank capacity of the miniature tokamak");
        addConfig("machineStorage.stellaratorTankCapacity", "仿星器储罐容量 (mB)", "Stellarator Tank (mB)",
                "微缩仿星器的储罐容量", "Tank capacity of the miniature stellarator");
        addConfig("machineStorage.reactorStorage", "托卡马克/仿星器储能 (J)", "Tokamak/Stellarator Storage (J)",
                "两台反应堆的能量缓存", "Energy buffer of both reactors");
        addConfig("machineStorage.reprocessingStorage", "再处理工厂储能基数 (J)", "Reprocessing Storage Base (J)",
                "再处理工厂的基础储能，工厂按并行数放大", "Base reprocessing-factory storage; factories scale by processes");
        addConfig("machineStorage.reprocessingTankCapacity", "再处理工厂储罐基数 (mB)", "Reprocessing Tank Base (mB)",
                "再处理工厂的基础储罐容量，工厂按并行数放大", "Base reprocessing-factory tank capacity; factories scale by processes");
        addConfig("machineStorage.adsorptionFactoryStorage", "吸附工厂储能基数 (J)", "Adsorption Storage Base (J)",
                "吸附工厂的基础储能，工厂按并行数放大", "Base adsorption-factory storage; factories scale by processes");
        addConfig("machineStorage.adsorptionFactoryTankCapacity", "吸附工厂储罐基数 (mB)", "Adsorption Tank Base (mB)",
                "吸附工厂的基础储罐容量，工厂按并行数放大", "Base adsorption-factory tank capacity; factories scale by processes");
        addConfig("machineStorage.chemicalAsyncStorage", "异步阵列储能 (J)", "Async Array Storage (J)",
                "化学品异步处理阵列的能量缓存", "Energy buffer of the chemical async array");
        addConfig("machineStorage.chemicalAsyncTankCapacity", "异步阵列单罐容量 (mB)", "Async Tank Capacity (mB)",
                "异步阵列每个输入/输出化学品罐的容量", "Capacity of each input/output chemical tank in the async array");
        addConfig("machineStorage.largeChemicalAsyncStorage", "大型异步阵列储能 (J)", "Large Async Storage (J)",
                "大型化学品异步处理阵列的能量缓存", "Energy buffer of the large chemical async array");
        addConfig("machineStorage.largeChemicalAsyncInputTankCapacity", "大型异步阵列输入罐容量 (mB)", "Large Async Input Tank (mB)",
                "大型异步阵列输入/中间罐的容量", "Input/intermediate tank capacity of the large async array");
        addConfig("machineStorage.largeChemicalAsyncOutputTankCapacity", "大型异步阵列输出罐容量 (mB)", "Large Async Output Tank (mB)",
                "大型异步阵列输出罐的容量", "Output tank capacity of the large async array");
        addConfig("machineStorage.largeChemicalWasherStorage", "大型清洗机储能 (J)", "Large Washer Storage (J)",
                "大型化学清洗机的能量缓存", "Energy buffer of the large chemical washer");
        addConfig("machineStorage.largeChemicalWasherFluidTankCapacity", "大型清洗机流体罐容量 (mB)", "Large Washer Fluid Tank (mB)",
                "大型清洗机流体输入罐的容量", "Fluid input tank capacity of the large washer");
        addConfig("machineStorage.largeChemicalWasherChemicalInputTankCapacity", "大型清洗机化学输入罐容量 (mB)", "Large Washer Chemical Input Tank (mB)",
                "大型清洗机污浊浆液输入罐的容量", "Dirty-slurry input tank capacity of the large washer");
        addConfig("machineStorage.largeChemicalWasherOutputTankCapacity", "大型清洗机输出罐容量 (mB)", "Large Washer Output Tank (mB)",
                "大型清洗机纯净浆液输出罐的容量", "Clean-slurry output tank capacity of the large washer");
        addConfig("machineStorage.integratedOreTankBaseCapacity", "集成机储罐基础容量 (mB)", "Integrated Tank Base (mB)",
                "集成机的储罐基础容量，按并行数自动放大", "Base tank capacity of the integrated system, scaled by parallelism");
        addConfig("machineStorage.integratedOreProcessingStorage", "集成机储能 (J)", "Integrated System Storage (J)",
                "集成矿物处理系统的能量缓存", "Energy buffer of the integrated ore processing system");
        addConfigSection("machineUsage", "机器能耗", "Machine Usage", "机器每 tick 能耗", "Machine energy usage per tick");
        addConfig("machineUsage.factoryUsage", "浸出工厂能耗 (J/t)", "Leaching Factory Usage (J/t)",
                "浸出工厂每 tick 能耗", "Energy usage of leaching factories per tick");
        addConfig("machineUsage.singleChamberUsage", "浸出室能耗 (J/t)", "Leaching Chamber Usage (J/t)",
                "单体浸出室每 tick 能耗", "Energy usage of the single leaching chamber per tick");
        addConfig("machineUsage.grinderUsage", "研磨机能耗 (J/t)", "Grinder Usage (J/t)",
                "单体研磨机每 tick 能耗", "Energy usage of the grinder per tick");
        addConfig("machineUsage.reactorUsage", "托卡马克/仿星器能耗 (J/t)", "Tokamak/Stellarator Usage (J/t)",
                "两台反应堆每 tick 能耗", "Energy usage of both reactors per tick");
        addConfig("machineUsage.reprocessingUsage", "再处理工厂能耗 (J/t)", "Reprocessing Usage (J/t)",
                "再处理工厂每 tick 能耗", "Energy usage of reprocessing factories per tick");
        addConfig("machineUsage.adsorptionFactoryUsage", "吸附工厂能耗 (J/t)", "Adsorption Usage (J/t)",
                "吸附工厂每 tick 能耗", "Energy usage of adsorption factories per tick");
        addConfig("machineUsage.chemicalAsyncUsage", "异步阵列能耗 (J/t)", "Async Array Usage (J/t)",
                "异步阵列每个活跃处理每 tick 能耗", "Energy usage of the async array per active process per tick");
        addConfig("machineUsage.largeChemicalAsyncUsage", "大型异步阵列能耗 (J/t)", "Large Async Usage (J/t)",
                "大型异步阵列每 tick 能耗", "Energy usage of the large async array per tick");
        addConfig("machineUsage.largeChemicalWasherUsage", "大型清洗机能耗 (J/t)", "Large Washer Usage (J/t)",
                "大型清洗机每 tick 能耗", "Energy usage of the large washer per tick");
        addConfig("machineUsage.integratedOreProcessingUsage", "集成机基础能耗 (J/t)", "Integrated System Usage (J/t)",
                "集成矿物处理系统的基础每 tick 能耗", "Base energy usage of the integrated system per tick");
        addConfigSection("asyncConfiguration", "异步阵列配置", "Async Configuration", "异步阵列的计划、并行与预算", "Async array planning, workers and budgets");
        addConfig("asyncConfiguration.largeChemicalAsyncSpeedMultiplier", "大型异步阵列速度基数", "Large Async Speed Base",
                "速度倍率 = 本值 × max(1, 速度升级数) × 2^速度升级数", "Speed = this × max(1, speed upgrades) × 2^speed upgrades");
        addConfig("asyncConfiguration.chemicalAsyncMaxDepth", "异步阵列最大配方深度", "Async Max Recipe Depth",
                "超过该深度的配方计划会被跳过", "Plans deeper than this are skipped");
        addConfig("asyncConfiguration.chemicalAsyncMaxOpsPerBatch", "异步阵列单批最大操作数", "Async Max Ops per Batch",
                "也限制单批输出 mB", "Also caps batch output in mB");
        addConfig("asyncConfiguration.chemicalAsyncMaxInputChemicals", "异步阵列最大输入种数", "Async Max Input Chemicals",
                "受机器 10 个输入罐限制", "Capped by the array's 10 input tanks");
        addConfig("asyncConfiguration.chemicalAsyncVariantLimit", "异步阵列目标变体上限", "Async Variant Limit",
                "每个目标保留的配方变体数", "Plan variants kept per target");
        addConfig("asyncConfiguration.chemicalAsyncMaxNodesPerPlan", "异步阵列单计划最大节点数", "Async Max Nodes per Plan",
                "单个配方计划的最大节点数", "Maximum nodes in one plan");
        addConfig("asyncConfiguration.chemicalAsyncWorkerCapacity", "异步阵列 worker 容量", "Async Worker Capacity",
                "每台异步阵列可用的 worker 数；改后重载/重启", "Workers available per async array; reload/restart after changing");
        addConfig("asyncConfiguration.chemicalAsyncMaxOperationsPerTick", "异步阵列每 tick 操作预算", "Async Ops per Tick",
                "单台异步阵列所有 worker 共享的预算", "Operation budget shared by all workers of one async array");
        addConfig("asyncConfiguration.chemicalAsyncServerMaxOperationsPerTick", "异步阵列服务器总预算", "Async Server Ops per Tick",
                "服务器内所有异步阵列共享的预算", "Operation budget shared by all async arrays on the server");
        addConfigSection("oreMultiplier", "入口倍率", "Entry Multipliers",
                "矿物入口基础值", "Ore entry base values");
        addConfig("oreMultiplier.plasmaIonizingMultiplier", "等离子化基础值", "Plasma Ionizing Base",
                "每矿产出的等离子", "Plasma per ore");
        addConfig("oreMultiplier.leachingMultiplier", "浸出基础值", "Leaching Base",
                "每矿产出的污浊晶体", "Dirty crystals per ore");
        addConfig("oreMultiplier.dissolvingMultiplier", "溶解基础值", "Dissolving Base",
                "每矿以硫酸溶解产出的污浊浆液份数", "Dirty slurry units per ore with sulfuric acid");
        addConfig("oreMultiplier.adsorptionMultiplier", "吸附分离基础值", "Adsorption Base",
                "每次吸附产出的污浊浆液份数", "Dirty slurry units per adsorption");
        addConfig("oreMultiplier.injectingMultiplier", "压射基础值", "Injecting Base",
                "每矿压射产出的碎片", "Shards per ore");
        addConfig("oreMultiplier.purifyingMultiplier", "提纯基础值", "Purifying Base",
                "每矿提纯产出的碎块", "Clumps per ore");
        addConfig("oreMultiplier.enrichingMultiplier", "富集基础值", "Enriching Base",
                "每矿富集产出的粉", "Dust per ore");
        addConfigSection("intermediateRatio", "中间倍率", "Intermediate Ratios",
                "后续转换的倍增系数", "Downstream conversion ratios");
        addConfig("intermediateRatio.pelletRatio", "成球系数", "Pellet Ratio",
                "每个等离子产出的球", "Pellets per plasma");
        addConfig("intermediateRatio.crackingRatio", "高能反应系数", "Cracking Ratio",
                "每个球产出的残片", "Fragments per pellet");
        addConfig("intermediateRatio.leachingRatio", "浸出系数", "Leaching Ratio",
                "每个残片产出的污浊晶体", "Dirty crystals per fragment");
        addConfig("intermediateRatio.dissolvingRatio", "溶解系数", "Dissolving Ratio",
                "每个污浊晶体溶解产出的污浊浆液份数", "Dirty slurry units per dirty crystal");
        addConfig("intermediateRatio.crystallizingRatio", "结晶系数", "Crystallizing Ratio",
                "每份纯净浆液产出的晶体", "Crystals per clean slurry unit");
        addConfig("intermediateRatio.injectingRatio", "压射系数", "Injecting Ratio",
                "每个晶体产出的碎片", "Shards per crystal");
        addConfig("intermediateRatio.purifyingRatio", "提纯系数", "Purifying Ratio",
                "每个碎片产出的碎块", "Clumps per shard");
        addConfig("intermediateRatio.crushingRatio", "粉碎系数", "Crushing Ratio",
                "每个碎块产出的污浊粉", "Dirty dust per clump");
        addConfig("intermediateRatio.reprocessingRatio", "再处理系数", "Reprocessing Ratio",
                "每个污浊粉产出的含卤粉", "Halogen dust per dirty dust");
        addConfig("intermediateRatio.grindingRatio", "研磨系数", "Grinding Ratio",
                "每个含卤粉加砂叶粉产出的致密粉", "Dense dust per halogen dust and sandleaf");
        addConfig("intermediateRatio.dirtyDustEnrichingRatio", "污浊粉富集系数", "Dirty Dust Enriching Ratio",
                "每个污浊粉产出的粉", "Dust per dirty dust");
        addConfig("intermediateRatio.denseDustEnrichingRatio", "致密粉富集系数", "Dense Dust Enriching Ratio",
                "每个致密粉产出的粉", "Dust per dense dust");
    }

    private void addConfigSection(String path, String zhName, String enName, String zhTooltip, String enTooltip) {
        add(MPPLRegistration.MODID + ".configuration." + path, chinese ? zhName : enName);
        add(MPPLRegistration.MODID + ".configuration." + path + ".tooltip", chinese ? zhTooltip : enTooltip);
    }

    private void addConfig(String path, String zhName, String enName, String zhTooltip, String enTooltip) {
        add(MPPLRegistration.MODID + ".configuration." + path, chinese ? zhName : enName);
        add(MPPLRegistration.MODID + ".configuration." + path + ".tooltip", chinese ? zhTooltip : enTooltip);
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
                    ? "一台在极端物理化学条件下高效浸出矿物的机器"
                    : "A machine that efficiently leaches minerals under extreme physical and chemical conditions.";
        }
        return chinese
                ? "一台经过工业化升级的机器，能够一次同时处理多个原料"
                : "An industrially upgraded machine capable of processing multiple inputs at once.";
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
