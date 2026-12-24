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
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING}) {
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
                chinese ? "大型化学品异步处理工厂" : "Large Chemical Async Processing Factory");
        add("description." + MPPLRegistration.MODID + ".large_chemical_asynchronous_processing_factory", chinese
                ? "一台同时处理多种化学品混合配方，直接产出复杂化工产物的机器"
                : "A machine that processes mixed recipes of multiple chemicals at once, directly producing complex chemical products.");
        add("block." + MPPLRegistration.MODID + ".integrated_ore_processing_system",
                chinese ? "集成矿物处理系统" : "Integrated Ore Processing System");
        add("description." + MPPLRegistration.MODID + ".integrated_ore_processing_system", chinese
                ? "一台承包几乎整条矿物倍增产线的机器，需要自行放入搭建真实产线所用到的机器"
                : "A machine that handles almost the entire ore multiplication line; you must supply the machines needed to build the actual production line yourself.");
        add("block." + MPPLRegistration.MODID + ".grinder", chinese ? "研磨机" : "Grinder");
        add("description." + MPPLRegistration.MODID + ".grinder", chinese
                ? "一台将矿物粉与砂叶粉一起研磨，对矿物进一步富集的机器"
                : "A machine that grinds mineral dust together with sandleaf dust to further enrich the mineral.");
        add("jei." + MPPLRegistration.MODID + ".grinding", chinese ? "研磨" : "Grinding");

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
        add("item." + MPPLRegistration.MODID + ".enriched_cobalt",
                chinese ? "富集钴" : "Enriched Cobalt");
        add("chemical." + MPPLRegistration.MODID + ".enriched_cobalt",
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
        add("item." + MPPLRegistration.MODID + ".enriched_tungsten",
                chinese ? "富集钨" : "Enriched Tungsten");
        add("chemical." + MPPLRegistration.MODID + ".enriched_tungsten",
                chinese ? "钨" : "Tungsten");
        add("item." + MPPLRegistration.MODID + ".tungstensteel_dust",
                chinese ? "钨钢粉" : "Tungstensteel Dust");
        add("item." + MPPLRegistration.MODID + ".tungstensteel_ingot",
                chinese ? "钨钢锭" : "Tungstensteel Ingot");
        add("block." + MPPLRegistration.MODID + ".tungstensteel_block",
                chinese ? "钨钢块" : "Tungstensteel Block");
        add("block." + MPPLRegistration.MODID + ".tungstensteel_casing",
                chinese ? "钨钢机壳" : "Tungstensteel Casing");
        add("description." + MPPLRegistration.MODID + ".tungstensteel_casing", chinese
                ? "更加坚固耐用的机壳，能适应更极端的工作环境"
                : "A sturdier, more durable casing capable of withstanding harsher working environments.");
        add("item." + MPPLRegistration.MODID + ".sandleaf_dust",
                chinese ? "砂叶粉" : "Sandleaf Dust");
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
        // 化学品异步处理工厂
        add("block." + MPPLRegistration.MODID + ".chemical_asynchronous_processing_factory",
                chinese ? "化学品异步处理工厂" : "Chemical Asynchronous Processing Factory");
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
                chinese ? "进程" : "Processes");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.back",
                chinese ? "返回" : "Back");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.worker_idle",
                chinese ? "空闲" : "Idle");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.worker_waiting",
                chinese ? "等待" : "Waiting");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.process_summary",
                chinese ? "进程 %s/%s" : "Processes %s/%s");
        add("gui." + MPPLRegistration.MODID + ".chemical_async.process_batch",
                chinese ? "批量×%s" : "Batch x%s");
        add("gui." + MPPLRegistration.MODID + ".integrated.machines",
                chinese ? "机器" : "Machines");
        add("gui." + MPPLRegistration.MODID + ".integrated.back",
                chinese ? "返回" : "Back");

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
        addConfig("machines.grinderUsage", chinese ? "单体研磨机能耗 (J/t)" : "Grinder Usage (J/t)",
                chinese ? "单体研磨机每 tick 能耗，默认 50 J/t（对齐 Mekanism 融合机）"
                        : "Energy per tick for the single grinder; default 50 J/t (matches Mekanism's Combiner)");
        addConfig("machines.grinderStorage", chinese ? "单体研磨机储能 (J)" : "Grinder Storage (J)",
                chinese ? "单体研磨机储能，默认 40000 J（对齐 Mekanism 融合机）"
                        : "Energy storage of the single grinder; default 40000 J (matches Mekanism's Combiner)");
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
        addConfig("machines.chemicalAsyncUsage", chinese ? "化学品异步处理工厂能耗 (J/t)" : "Chemical Async Factory Usage (J/t)",
                chinese ? "每个活跃虚拟灌注进程每 tick 能耗（单位 J）" : "Energy per tick per active virtual infuser process in J");
        addConfig("machines.chemicalAsyncStorage", chinese ? "化学品异步处理工厂储能 (J)" : "Chemical Async Factory Storage (J)",
                chinese ? "储能（单位 J，4 FE = 10 J）" : "Energy storage in J (4 FE = 10 J)");
        addConfig("machines.chemicalAsyncTankCapacity", chinese ? "化学品异步处理工厂储罐容量 (mB)" : "Chemical Async Factory Tank Capacity (mB)",
                chinese ? "每个输入/中间体/输出化学品罐的容量（mB）" : "Capacity of each input/intermediate/output chemical tank (mB)");
        addConfig("machines.largeChemicalAsyncUsage", chinese ? "大型异步工厂能耗 (J/t)" : "Large Chemical Async Factory Usage (J/t)",
                chinese ? "大型化学品异步处理工厂每 tick 能耗，默认 100 J/t（对齐 MekMM 大型化学灌注器）"
                        : "Energy per tick for the large chemical async factory; default 100 J/t (matches MekMM's Large Chemical Infuser)");
        addConfig("machines.largeChemicalAsyncStorage", chinese ? "大型异步工厂储能 (J)" : "Large Chemical Async Factory Storage (J)",
                chinese ? "大型化学品异步处理工厂储能，默认 4096000 J（对齐 MekMM 大型化学灌注器）"
                        : "Energy storage of the large chemical async factory; default 4096000 J (matches MekMM's Large Chemical Infuser)");
        addConfig("machines.largeChemicalAsyncInputTankCapacity",
                chinese ? "大型异步工厂输入/中间体罐容量 (mB)" : "Large Chemical Async Factory Input Tank Capacity (mB)",
                chinese ? "大型化学品异步处理工厂输入/中间体罐容量，默认 5000000 mB（对齐 MekMM 大型化学灌注器输入罐）"
                        : "Input/intermediate tank capacity of the large chemical async factory; default 5000000 mB (matches MekMM's Large Chemical Infuser input tanks)");
        addConfig("machines.largeChemicalAsyncOutputTankCapacity",
                chinese ? "大型异步工厂输出罐容量 (mB)" : "Large Chemical Async Factory Output Tank Capacity (mB)",
                chinese ? "大型化学品异步处理工厂输出罐容量，默认 10000000 mB（对齐 MekMM 大型化学灌注器输出罐）"
                        : "Output tank capacity of the large chemical async factory; default 10000000 mB (matches MekMM's Large Chemical Infuser output tank)");
        addConfig("machines.largeChemicalAsyncSpeedMultiplier",
                chinese ? "大型异步工厂基础倍率" : "Large Chemical Async Factory Base Multiplier",
                chinese ? "大型异步工厂的基础操作常数，默认 4.0（对齐 MekMM 大型化学灌注器 baseOperations）。大型速度倍率 = 该值 × max(1,速度升级数) × 2^速度升级数；8 次升级时为 8192 倍，无升级时为 4 倍"
                        : "Base operations constant for the large async factory; default 4.0 (matches MekMM's Large Chemical Infuser baseOperations). Large speed factor = this value × max(1, speed upgrades) × 2^speed upgrades; 8192x at 8 upgrades, 4x at none");
        addConfig("machines.integratedOreProcessingUsage",
                chinese ? "集成矿物处理系统能耗 (J/t)" : "Integrated Ore Processing System Usage (J/t)",
                chinese ? "固定基础能耗，默认 15000 J/t；本机升级按 Mekanism 标准作用"
                        : "Fixed base energy usage; default 15000 J/t. The machine's own upgrades apply per Mekanism's standard rules");
        addConfig("machines.integratedOreProcessingStorage",
                chinese ? "集成矿物处理系统储能 (J)" : "Integrated Ore Processing System Storage (J)",
                chinese ? "固定基础储能，默认 10240000000 J；允许本机能量升级"
                        : "Fixed base energy storage; default 10240000000 J. The machine's own energy upgrades are allowed");
        addConfig("machines.chemicalAsyncTicksPerOperation", chinese ? "每次等效灌注操作 tick" : "Ticks per Equivalent Infusing Operation",
                chinese ? "每次等效化学灌注操作的基础 tick（速度升级会加速）" : "Base ticks per equivalent chemical infusing operation (speed upgrades shorten this)");
        addConfig("machines.chemicalAsyncMaxDepth", chinese ? "配方图展开深度上限" : "Max Recipe Graph Depth",
                chinese ? "运行时展开 chemical_infusing 配方树的深度上限" : "Maximum depth when expanding chemical_infusing recipe trees");
        addConfig("machines.chemicalAsyncMaxOpsPerBatch", chinese ? "单批操作/产量上限" : "Max Operations per Batch",
                chinese ? "最小整数批的总操作数上限，同时也是最小批输出（mB）上限" : "Maximum total operations per minimal integer batch, also the batch output (mB) cap");
        addConfig("machines.chemicalAsyncMaxInputChemicals", chinese ? "叶子原料种类上限" : "Max Leaf Chemicals",
                chinese ? "方案叶子原料种类上限；实际会取 min(配置, 10)" : "Maximum distinct leaf chemicals; capped at 10 by the machine");
        addConfig("machines.chemicalAsyncVariantLimit", chinese ? "每目标方案变体上限" : "Plan Variants per Target",
                chinese ? "每个目标最多保留多少种展开方案" : "Maximum number of expanded plans kept per target");
        addConfig("machines.chemicalAsyncMaxNodesPerPlan", chinese ? "单方案节点上限" : "Max Recipe Nodes per Plan",
                chinese ? "单个方案最多包含多少个灌注配方节点" : "Maximum number of infusing recipe nodes in one plan");
        addConfig("multipliers.grindingMultiplier", chinese ? "研磨倍矿系数 (x)" : "Grinding Multiplier (x)",
                chinese ? "1 含卤矿物粉 + 1 砂叶粉 → 多少致密粉（默认 2）；设为 0 时仅取消研磨配方（修改后需重启游戏）"
                        : "Dense dust per halogen-containing ore dust + sandleaf dust (default 2); 0 disables grinding recipes only (restart required)");
        addConfig("multipliers.reprocessingMultiplier", chinese ? "再处理系数 (x)" : "Reprocessing Multiplier (x)",
                chinese ? "无限矿石再处理：1 污浊粉 → 多少份含卤矿物粉（催化剂 1000 mB 气态海水，默认 10）；设为 0 时不注册再处理配方及含卤矿物粉物品（修改后需重启游戏）"
                        : "Infinity ore reprocessing: halogen-containing dust per dirty dust (1000 mB gaseous seawater catalyst, default 10); 0 disables reprocessing recipes and the halogen-containing dust items (restart required)");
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
