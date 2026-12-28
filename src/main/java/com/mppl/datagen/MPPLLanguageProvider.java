package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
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
        add("itemGroup." + MPPLRegistration.MODID, chinese ? "通用机械：倍矿产线" : "Mekanism: Processing Line Extension");
        add("fml.menu.mods.info.description." + MPPLRegistration.MODID, chinese
                ? "通用机械：倍矿产线接管并拓展 Mekanism 的倍矿产线（灵感来自 1.20.1 Forge 模组 Astral Mekanism & Energistics 及其 1.21.1 NeoForge 移植 Mekanism: Incomparable），整合包作者可以自由配置矿物产出倍率。模组还提供用于制造复杂化工产品的化学品异步处理阵列（含大型阵列），以及可用处理模块搭建紧凑产线的集成矿物处理系统。"
                : "Mekanism: Processing Line Extension takes over and expands Mekanism's ore processing line (inspired by the 1.20.1 Forge mod Astral Mekanism & Energistics and its 1.21.1 NeoForge port, Mekanism: Incomparable), letting modpack authors freely configure ore output multipliers. It also provides chemical asynchronous processing arrays (including large arrays) for complex chemical products and an integrated ore processing system with matching processing modules for compact ore processing lines.");
        add("itemGroup." + MPPLRegistration.MODID + ".more_intermediates",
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
                chinese ? "大型化学品异步处理阵列" : "Large Chemical Asynchronous Processing Array");
        add("description." + MPPLRegistration.MODID + ".large_chemical_asynchronous_processing_factory", chinese
                ? "一台同时处理多种化学品混合配方，直接产出复杂化工产物的机器"
                : "A machine that processes mixed recipes of multiple chemicals at once, directly producing complex chemical products.");
        add("block." + MPPLRegistration.MODID + ".large_chemical_washer",
                chinese ? "大型化学清洗机" : "Large Chemical Washer");
        add("description." + MPPLRegistration.MODID + ".large_chemical_washer", chinese
                ? "3×3×3 大型化学清洗机，用 5M 水与 5M 污浊浆液产出 10M 纯净浆液，带液体/化学品容器与能量物品槽"
                : "A 3×3×3 large chemical washer that turns water and dirty slurry into clean slurry; it has fluid and chemical container slots and an energy item slot.");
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
        add("item." + MPPLRegistration.MODID + ".tungsten_nugget", chinese ? "钨粒" : "Tungsten Nugget");
        add("item." + MPPLRegistration.MODID + ".enriched_tungsten",
                chinese ? "富集钨" : "Enriched Tungsten");
        add("chemical." + MPPLRegistration.MODID + ".enriched_tungsten",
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
        add(MPPLRegistration.MODID + ".configuration.general", chinese ? "通用设置" : "General");
        add(MPPLRegistration.MODID + ".configuration.general.tooltip", chinese ? "矿物辞典与标签输出优先级" : "Ore dictionary and tagged output priority");
        add(MPPLRegistration.MODID + ".configuration.machines", chinese ? "机器数值" : "Machine Values");
        add(MPPLRegistration.MODID + ".configuration.machines.tooltip", chinese ? "机器能耗、储能与基础处理 tick" : "Machine energy, storage and base tick");
        add(MPPLRegistration.MODID + ".configuration.generalOreLine", chinese ? "一般倍矿线" : "General Ore Line");
        add(MPPLRegistration.MODID + ".configuration.generalOreLine.tooltip", chinese
                ? "一般倍矿线的系数；Multiplier 设 0 只关闭原矿/粗矿/粗矿块输入配方，中间产物及其处理配方保留。修改倍矿系数后需重启游戏以重建配方与 JEI/创造栏显示"
                : "General ore-line coefficients; a Multiplier of 0 only disables ore/raw-ore/raw-block input recipes, intermediates and their processing recipes remain. A game restart is required to rebuild recipes and JEI/creative visibility after changing multipliers");
        add(MPPLRegistration.MODID + ".configuration.extraOreLine", chinese ? "额外倍矿线" : "Extra Ore Line");
        add(MPPLRegistration.MODID + ".configuration.extraOreLine.tooltip", chinese
                ? "污浊粉→含卤粉→致密粉→粉的额外倍矿线；两个 Ratio 互为 0 联动；任一为 0 时整条线（含致密粉→粉 1:1 富集）关闭，中间产物仍注册但隐藏。修改后需重启游戏"
                : "Dirty dust -> halogen dust -> dense dust -> dust extra line; the two ratios are linked at 0; if either is 0 the whole line (including dense dust -> dust 1:1 enrichment) is disabled, intermediates remain registered but hidden. A game restart is required after changing them");
        addConfig("generalOreLine.plasmaIonizingMultiplier",
                chinese ? "等离子化倍矿系数 (x)" : "Plasma Ionizing Multiplier (x)",
                chinese ? "一般线最终倍率（1 原矿最终得到多少锭）。必须是 crackingRatio 的整数倍，非整数倍会自动向下取整并回写；设 0 时不注册原矿/粗矿/粗矿块→等离子配方，等离子→矿球不受影响。与 crackingRatio 任一为 0 时两者都按 0 并回写"
                        : "Final multiplier on the general line (ingots per ore). Must be a multiple of crackingRatio; non-multiples are rounded down and written back. 0 disables ore/raw-ore/raw-block -> plasma recipes; the plasma-to-pellet step is unaffected. If either this or crackingRatio is 0, both are treated as 0 and written back");
        addConfig("generalOreLine.crackingRatio",
                chinese ? "高能反应系数 (残片/矿球)" : "Cracking Ratio (fragments/pellet)",
                chinese ? "1 矿球→多少残片。设 0 时不注册矿球→残片配方，残片在 JEI/创造栏隐藏；矿球与等离子→矿球不受影响。与 plasmaIonizingMultiplier 任一为 0 时两者都按 0 并回写"
                        : "Fragments per pellet. 0 disables pellet -> fragment recipes and hides fragments from JEI and the creative tabs; pellets and plasma -> pellet are unaffected. If either this or plasmaIonizingMultiplier is 0, both are treated as 0 and written back");
        addConfig("generalOreLine.leachingMultiplier",
                chinese ? "浸出倍矿系数 (x)" : "Leaching Multiplier (x)",
                chinese ? "1 原矿→多少污浊晶体；设 0 时只关闭该机器的原矿/粗矿/粗矿块配方，残片→晶体等中间产物配方仍保留"
                        : "Dirty crystals per ore; 0 disables only this machine's ore/raw-ore/raw-block recipes; intermediate recipes such as fragment -> crystal remain");
        addConfig("generalOreLine.dissolvingMultiplier",
                chinese ? "化学溶解倍矿系数 (x)" : "Dissolving Multiplier (x)",
                chinese ? "Mek 化学溶解室：1 原矿→多少份污浊浆液（每份 200 mB，覆写原版配方）；设 0 时只关闭该机器的原矿/粗矿/粗矿块配方，中间产物配方仍保留"
                        : "Mekanism dissolution chamber: dirty slurry units per ore (200 mB each, overrides Mekanism recipes); 0 disables only this machine's ore/raw-ore/raw-block recipes; intermediate recipes remain");
        addConfig("generalOreLine.injectingMultiplier",
                chinese ? "化学压射倍矿系数 (x)" : "Injecting Multiplier (x)",
                chinese ? "Mek 化学压射室：1 原矿→多少碎片（覆写原版配方）；设 0 时只关闭该机器的原矿/粗矿/粗矿块配方，中间产物配方仍保留"
                        : "Mekanism injection chamber: shards per ore (overrides Mekanism recipes); 0 disables only this machine's ore/raw-ore/raw-block recipes; intermediate recipes remain");
        addConfig("generalOreLine.purifyingMultiplier",
                chinese ? "提纯倍矿系数 (x)" : "Purifying Multiplier (x)",
                chinese ? "Mek 提纯仓：1 原矿→多少碎块（覆写原版配方）；设 0 时只关闭该机器的原矿/粗矿/粗矿块配方，中间产物配方仍保留"
                        : "Mekanism purification chamber: clumps per ore (overrides Mekanism recipes); 0 disables only this machine's ore/raw-ore/raw-block recipes; intermediate recipes remain");
        addConfig("generalOreLine.enrichingMultiplier",
                chinese ? "富集倍矿系数 (x)" : "Enriching Multiplier (x)",
                chinese ? "Mek 富集仓：1 原矿→多少粉（覆写原版配方）；设 0 时只关闭该机器的原矿/粗矿/粗矿块配方，污浊粉→粉 1:1 富集等中间产物配方仍保留"
                        : "Mekanism enrichment chamber: dust per ore (overrides Mekanism recipes); 0 disables only this machine's ore/raw-ore/raw-block recipes; intermediate recipes such as dirty dust -> dust remain");
        addConfig("extraOreLine.reprocessingRatio",
                chinese ? "再处理系数 (含卤粉/污浊粉)" : "Reprocessing Ratio (halogen dust/dirty dust)",
                chinese ? "1 污浊粉→多少含卤矿物粉（催化剂 1000 mB 气态海水）。设 0 时与 grindingRatio 联动，两者都按 0 并回写；整条额外线（含致密粉→粉 1:1 富集）关闭；含卤粉仍注册但 JEI/创造栏隐藏；污浊粉直接 1:1 富集保留"
                        : "Halogen-containing dust per dirty dust (1000 mB gaseous seawater catalyst). 0 links with grindingRatio: both become 0 and are written back; the whole extra line (including dense dust -> dust 1:1 enrichment) is disabled; halogen dust remains registered but hidden from JEI and creative tabs; direct dirty dust -> dust 1:1 enrichment remains");
        addConfig("extraOreLine.grindingRatio",
                chinese ? "研磨系数 (致密粉/含卤粉)" : "Grinding Ratio (dense dust/halogen dust)",
                chinese ? "1 含卤矿物粉 + 1 砂叶粉→多少致密粉。设 0 时与 reprocessingRatio 联动，两者都按 0 并回写；整条额外线（含致密粉→粉 1:1 富集）关闭；含卤粉、致密粉方块/物品仍注册但 JEI/创造栏隐藏；污浊粉直接 1:1 富集保留"
                        : "Dense dust per halogen-containing dust + sandleaf dust. 0 links with reprocessingRatio: both become 0 and are written back; the whole extra line (including dense dust -> dust 1:1 enrichment) is disabled; halogen dust and dense dust block/item remain registered but hidden from JEI and creative tabs; direct dirty dust -> dust 1:1 enrichment remains");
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
