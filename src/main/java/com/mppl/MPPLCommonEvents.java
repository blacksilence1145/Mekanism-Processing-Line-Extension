package com.mppl;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityMiniatureStellarator;
import com.mppl.content.tile.TileEntityPlasmaIonizer;
import com.mppl.recipe.ProcessingRecipeCache;
import mekanism.common.registries.MekanismChemicals;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.block.attribute.AttributeSideConfig;
import mekanism.common.block.attribute.Attribute;
import com.mppl.recipe.ExtractingRecipe;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.ExtractingRecipeCache;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe;
import mekanism.api.recipes.basic.BasicEnrichingRecipe;
import mekanism.api.recipes.basic.BasicInjectingRecipe;
import mekanism.api.recipes.basic.BasicPurifyingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * 服务端启动时重建配方索引。
 *
 * 另提供一个仅在 -Dmekanism_processing_line_extension.selftest=true 时启用的冒烟自检：
 * 自动在出生点旁放一台基础机器、灌入配方所需的水/化学品/物品与能量，
 * 若干 tick 后打印输入消耗与产出物品，再移除方块。
 */
@EventBusSubscriber(modid = MPPLMod.MODID)
public final class MPPLCommonEvents {

    private static final boolean SELFTEST = Boolean.getBoolean("mekanism_processing_line_extension.selftest");
    private static final int CHECK_AT_TICK = 260;
    /** 检查后保留方块一段时间，给客户端 GUI 自检留出窗口，之后再清理 */
    private static final int CLEANUP_AT_TICK = 1100;
    /** 客户端 probe 8 的世界截图：服务端把玩家传送到固定机位（客户端自己 setPos 会被纠正） */
    private static final int CAMERA_AT_TICK = 700;
    /** 在玩家身边放一台探针工厂，供客户端 GUI 自检（玩家未必在出生点） */
    private static final int GUI_PROBE_AT_TICK = 60;

    private static ServerLevel testLevel;
    private static BlockPos testPos;
    private static BlockPos ionizerPos;
    private static BlockPos stellaratorPos;
    private static BlockPos highEnergyPos;
    private static BlockPos plasmaFactoryPos;
    private static BlockPos reprocessingPos;
    private static BlockPos mekeFactoryPos;
    private static BlockPos stackProbePos;
    private static boolean stackProbeSupported;
    private static int stackProbeInstalled;
    private static int stackProbeExpectedOps;
    private static long stackProbeExpectedOutput;
    private static String stackProbeTooltip = "";
    private static BlockPos nativeWasherPos;
    private static BlockPos redstonePos;
    private static BlockPos sortingPos;
    private static BlockPos guiTestPos;
    private static BlockPos guiTestPos2;
    private static BlockPos guiTestPos3;
    private static BlockPos guiTestPos4;
    private static BlockPos guiTestPos5;
    private static BlockPos guiTestPos6;
    private static BlockPos guiTestPos7;
    private static int testTicks;

    private MPPLCommonEvents() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        com.mppl.recipe.ProcessingRecipeCache.rebuild(event.getServer().getRecipeManager());
        ExtractingRecipeCache.rebuild(event.getServer().getRecipeManager());
        com.mppl.recipe.ReprocessingRecipeCache.rebuild(event.getServer().getRecipeManager());

        if (SELFTEST) {
            StringBuilder tierTable = new StringBuilder();
            for (ExtractingTier tier : ExtractingTier.values()) {
                tierTable.append(tier.id())
                        .append("(tile=").append(tier.hasTileEntity())
                        .append(",p=").append(tier.processes())
                        .append(",cap=").append(tier.tankCapacity()).append(") ");
            }
            MPPLMod.LOGGER.info("[selftest] tiers: {}", tierTable);

            for (ExtractingTier tier : ExtractingTier.values()) {
                if (!MPPLRegistration.MACHINES.containsKey(tier)) {
                    continue;
                }
                ItemStack stack = new ItemStack(MPPLRegistration.MACHINES.get(tier).get());
                var name = stack.getHoverName();
                var color = name.getStyle().getColor();
                MPPLMod.LOGGER.info("[selftest] name {} -> '{}' color={}",
                        tier.id(), name.getString(), color == null ? "default" : String.format("#%06X", color.getValue()));
            }

            // 工具提示自检：确认 ItemBlockTooltip 的 Shift 详情行存在
            ItemStack basicStack = new ItemStack((MPPLRegistration.MACHINES.containsKey(ExtractingTier.BASIC)
                    ? MPPLRegistration.MACHINES.get(ExtractingTier.BASIC)
                    : MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE)).get());
            var tooltip = basicStack.getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.of(event.getServer().overworld()),
                    null, net.minecraft.world.item.TooltipFlag.NORMAL);
            MPPLMod.LOGGER.info("[selftest] tooltip lines={} first='{}' second='{}'",
                    tooltip.size(),
                    tooltip.isEmpty() ? "" : tooltip.get(0).getString(),
                    tooltip.size() < 2 ? "" : tooltip.get(1).getString());

            // 配方自检：确认 17 条工厂合成配方都已加载
            var manager = event.getServer().getRecipeManager();
            long customRecipeCount = manager.getRecipeIds()
                    .filter(id -> id.getNamespace().equals(MPPLRegistration.MODID)
                            && id.getPath().matches("processing/(crystal_from_fragment|crystal_from_ore|crystal_raw|crystal_raw_block|fragment|pellet|plasma|plasma_raw|plasma_raw_block|slurry)/[^/]+"))
                    .count();
            MPPLMod.LOGGER.info("[selftest] ore pipeline custom recipes loaded={} (registered ores={}, expected={})",
                    customRecipeCount, MPPLRegistration.ORE_CRYSTAL.size(), MPPLRegistration.ORE_CRYSTAL.size() * 10L);
            checkNativeOrePipeline(manager, event.getServer());

            // Public API / recipe catalog smoke (also exercised without Mek-Energistics)
            try {
                var publicMachines = com.mppl.api.v1.MPPLApi.machines();
                var publicRecipes = com.mppl.api.v1.MPPLApi.recipes(manager, event.getServer().registryAccess());
                StringBuilder targetCounts = new StringBuilder();
                publicRecipes.stream()
                        .collect(java.util.stream.Collectors.groupingBy(
                                com.mppl.api.v1.MPPLRecipeEntry::targetId,
                                java.util.LinkedHashMap::new,
                                java.util.stream.Collectors.counting()))
                        .forEach((target, count) -> targetCounts.append(target).append('=').append(count).append(' '));
                MPPLMod.LOGGER.info("[selftest] public api machines={} recipes={} snapshot={} targets=[{}]",
                        publicMachines.size(), publicRecipes.size(),
                        com.mppl.api.v1.MPPLApi.recipeSnapshotId(), targetCounts.toString().trim());
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] public api probe failed: {}", error.toString());
            }
            StringBuilder missing = new StringBuilder();
            int recipeCount = 0;
            for (ExtractingTier tier : ExtractingTier.values()) {
                if (!tier.isFactory() || !tier.isAvailable()) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "factory/" + tier.id());
                if (manager.byKey(id).isPresent()) {
                    recipeCount++;
                } else {
                    missing.append(tier.id()).append(' ');
                }
            }
            MPPLMod.LOGGER.info("[selftest] factory recipes loaded={} missing={}",
                    recipeCount, missing.isEmpty() ? "none" : missing.toString());

            // R1 溶解配方齐套检查：每种已注册矿都应存在 processing/slurry/<ore>
            int r1 = 0;
            StringBuilder r1Missing = new StringBuilder();
            for (OreKind ore : OreKind.values()) {
                if (!MPPLRegistration.ORE_CRYSTAL.containsKey(ore.id())) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                        MPPLRegistration.MODID, "processing/slurry/" + ore.id());
                if (manager.byKey(id).isPresent()) {
                    r1++;
                } else {
                    r1Missing.append(ore.id()).append(' ');
                }
            }
            MPPLMod.LOGGER.info("[selftest] R1 dissolution recipes loaded={} missing={}",
                    r1, r1Missing.isEmpty() ? "none" : r1Missing.toString());

            // 各系列配方齐套检查
            String[] series = {"plasma", "pellet", "fragment", "crystal_from_fragment", "crystal_from_ore",
                    "slurry", "plasma_raw", "plasma_raw_block", "crystal_raw", "crystal_raw_block"};
            for (String s : series) {
                int loaded = 0;
                StringBuilder seriesMissing = new StringBuilder();
                for (OreKind ore : OreKind.values()) {
                    if (!MPPLRegistration.ORE_CRYSTAL.containsKey(ore.id())) {
                        continue;
                    }
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                            MPPLRegistration.MODID, "processing/" + s + "/" + ore.id());
                    if (manager.byKey(id).isPresent()) {
                        loaded++;
                    } else {
                        seriesMissing.append(ore.id()).append(' ');
                    }
                }
                MPPLMod.LOGGER.info("[selftest] series {} loaded={} missing={}", s, loaded,
                        seriesMissing.isEmpty() ? "none" : seriesMissing.toString());
            }
            // 粗矿系列数值自检：粗矿 3 个 -> 2 倍原矿产量；粗矿块 1 个 -> 6 倍产量
            checkRawRatios(event.getServer().getRecipeManager());

            // 找出不属于本模组 processing/ 目录的 leaching 配方（JEI 计数比我们多 1 条）
            try {
                var leachingType = MPPLRegistration.LEACHING_TYPE.get();
                for (var holder : event.getServer().getRecipeManager().getAllRecipesFor(leachingType)) {
                    var id = holder.id();
                    if (!id.getPath().startsWith("processing/")) {
                        MPPLMod.LOGGER.info("[selftest] foreign leaching recipe: {}", id);
                    }
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] foreign recipe probe failed: {}", error.toString());
            }

            // 粗矿/粗矿块标签自检：配方用 tag 作输入，tag 若为空配方就是死配方（曾漏掉 ATM 三种 + 硅岩）
            int tagOk = 0;
            StringBuilder tagMissing = new StringBuilder();
            for (OreKind ore : OreKind.values()) {
                if (!MPPLRegistration.ORE_CRYSTAL.containsKey(ore.id())) {
                    continue;
                }
                int raw = itemTagSize(event.getServer(), "c:raw_materials/" + ore.id());
                int block = itemTagSize(event.getServer(), "c:storage_blocks/raw_" + ore.id());
                if (raw > 0 && block > 0) {
                    tagOk++;
                } else {
                    tagMissing.append(ore.id())
                            .append("(raw=").append(raw).append(",block=").append(block).append(") ");
                }
            }
            MPPLMod.LOGGER.info("[selftest] raw ore tags ok={} missing={}",
                    tagOk, tagMissing.length() == 0 ? "none" : tagMissing.toString());

            testLevel = event.getServer().overworld();
            // A/B 对照：原生化学清洗机的侧面能力
            BlockPos nativePos = testLevel.getSharedSpawnPos().offset(6, 0, 4);
            testLevel.setBlockAndUpdate(nativePos, mekanism.common.registries.MekanismBlocks.CHEMICAL_WASHER.get().defaultBlockState());
            logCapabilities(testLevel, nativePos, "native_washer", null);
            testLevel.removeBlock(nativePos, false);

            testPos = testLevel.getSharedSpawnPos().offset(3, 0, 0);
            testTicks = 0;
            testLevel.setBlockAndUpdate(testPos, (MPPLRegistration.MACHINES.containsKey(ExtractingTier.BASIC)
                    ? MPPLRegistration.MACHINES.get(ExtractingTier.BASIC)
                    : MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE)).get().defaultBlockState());
            MPPLMod.LOGGER.info("[selftest] placed basic machine at {}", testPos);

            // 形状自检：并集形状生效时 isSolidRender 应为 false；且四个朝向的 bounds 应随朝向旋转
        // （背面端口凸出 0.02，所以对应一侧会多出 0.00125）
        try {
            var base = testLevel.getBlockState(testPos);
            for (var facing : net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING.getPossibleValues()) {
                var state = base.setValue(
                        net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                boolean solid = state.isSolidRender(testLevel, testPos);
                MPPLMod.LOGGER.info("[selftest] shape facing={} solidRender={} bounds={}",
                        facing, solid, state.getOcclusionShape(testLevel, testPos).bounds());
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] shape probe failed: {}", error.toString());
        }
        // —— 数值侦察（只读）：默认关闭，需要时加 -Dmppl.recon=true ——
        if (Boolean.getBoolean("mppl.recon")) try {
            var blockRegistry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            for (var block : blockRegistry) {
                var id = blockRegistry.getKey(block);
                String path = id.getPath();
                String ns = id.getNamespace();
                boolean knownNs = ns.equals("mekanism") || ns.equals("mekmm")
                        || ns.equals("mekanism_extras") || ns.equals("emextras")
                        || ns.equals("mekanism_processing_line_extension");
                if (!knownNs) {
                    continue;
                }
                boolean isFactory = path.contains("factory");
                boolean isBaseline = path.equals("chemical_washer") || path.equals("chemical_dissolution_chamber")
                        || path.equals("chemical_crystallizer") || path.equals("chemical_oxidizer")
                        || path.equals("chemical_infuser");
                boolean isOurs = ns.equals("mekanism_processing_line_extension");
                if (!isFactory && !isBaseline && !isOurs) {
                    continue;
                }
                var state = block.defaultBlockState();
                var energy = mekanism.common.block.attribute.Attribute.get(state,
                        mekanism.common.block.attribute.AttributeEnergy.class);
                String processes = "?";
                try {
                    var tierAttr = mekanism.common.block.attribute.Attribute.get(state,
                            mekanism.common.block.attribute.AttributeTier.class);
                    if (tierAttr != null && tierAttr.tier() instanceof mekanism.common.tier.FactoryTier factoryTier) {
                        processes = String.valueOf(factoryTier.processes);
                    }
                } catch (Throwable ignored) {
                }
                MPPLMod.LOGGER.info("[recon] {} usage={} storage={} processes={}",
                        id, energy == null ? "-" : energy.getUsage(),
                        energy == null ? "-" : energy.getStorage(), processes);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[recon] factory scan failed: {}", error.toString());
        }
        // 单体机数值自检：读方块属性里实际生效的 usage/storage（确认 config/属性装配正确）
        try {
            for (var entry : new java.util.Map.Entry[]{
                    new java.util.AbstractMap.SimpleEntry<>("chamber", MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get()),
                    new java.util.AbstractMap.SimpleEntry<>("tokamak", MPPLRegistration.PLASMA_IONIZER.get()),
                    new java.util.AbstractMap.SimpleEntry<>("stellarator", MPPLRegistration.STELLARATOR.get())}) {
                var blk = (net.minecraft.world.level.block.Block) entry.getValue();
                var attr = mekanism.common.block.attribute.Attribute.get(blk.defaultBlockState(),
                        mekanism.common.block.attribute.AttributeEnergy.class);
                MPPLMod.LOGGER.info("[selftest] single {} usage={} storage={}",
                        entry.getKey(), attr == null ? "-" : attr.getUsage(),
                        attr == null ? "-" : attr.getStorage());
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] single energy probe failed: {}", error.toString());
        }
        // —— 待处理项自检：父标签 / 槽位容量 / 物品配置默认 / 配置值 ——
        try {
            var itemTag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "pellets"));
            int taggedPellets = 0;
            for (var ro : com.mppl.registration.MPPLRegistration.ORE_PELLET.values()) {
                if (new ItemStack(ro.get()).is(itemTag)) {
                    taggedPellets++;
                }
            }
            var recipeManager = testLevel.getRecipeManager();
            int shaped = 0;
            for (var holder : recipeManager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
                if (holder.id().getNamespace().equals("mekanism_processing_line_extension")) {
                    shaped++;
                }
            }
            int leaching = recipeManager.getAllRecipesFor(MPPLRegistration.LEACHING_TYPE.get()).size();
            int cracking = recipeManager.getAllRecipesFor(MPPLRegistration.CRACKING_TYPE.get()).size();
            int plasmaIonizing = recipeManager.getAllRecipesFor(MPPLRegistration.PLASMA_IONIZING_TYPE.get()).size();
            boolean kubejsCustom = recipeManager.getRecipeIds().anyMatch(id -> id.getPath().contains("mppl_kubejs_compat_test"));
            MPPLMod.LOGGER.info("[selftest] recipes: shaped={} leaching={} cracking={} plasma_ionizing={} kubejsCustomFound={}",
                    shaped, leaching, cracking, plasmaIonizing, kubejsCustom);
            // B 阶段配方链验算（copper）：1 原矿 -> 325mb 等离子体 -> 325 球 -> 3250 残片 -> 3250 污浊晶体 -> ... -> 3250 锭
            try {
                var rl = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism_processing_line_extension",
                        "processing/");
                java.util.function.Function<String, net.minecraft.world.item.crafting.RecipeHolder<?>> get = path ->
                        recipeManager.byKey(rl.withPath("processing/" + path)).orElse(null);
                var plasma = get.apply("plasma/copper");
                var plasmaRaw = get.apply("plasma_raw/copper");
                var plasmaBlock = get.apply("plasma_raw_block/copper");
                var fragment = get.apply("fragment/copper");
                var cOre = get.apply("crystal_from_ore/copper");
                var cRaw = get.apply("crystal_raw/copper");
                var cBlock = get.apply("crystal_raw_block/copper");
                var cFrag = get.apply("crystal_from_fragment/copper");
                int plasmaAmt = -1, plasmaRawAmt = -1, plasmaBlockAmt = -1, fragCount = -1;
                int cOreCount = -1, cRawCount = -1, cBlockCount = -1, cFragCount = -1;
                if (plasma != null && plasma.value() instanceof com.mppl.recipe.ProcessingRecipe pr && pr.chemicalOutput().isPresent()) {
                    plasmaAmt = (int) pr.chemicalOutput().get().getAmount();
                }
                if (plasmaRaw != null && plasmaRaw.value() instanceof com.mppl.recipe.ProcessingRecipe pr && pr.chemicalOutput().isPresent()) {
                    plasmaRawAmt = (int) pr.chemicalOutput().get().getAmount();
                }
                if (plasmaBlock != null && plasmaBlock.value() instanceof com.mppl.recipe.ProcessingRecipe pr && pr.chemicalOutput().isPresent()) {
                    plasmaBlockAmt = (int) pr.chemicalOutput().get().getAmount();
                }
                if (fragment != null && fragment.value() instanceof com.mppl.recipe.ProcessingRecipe pr && pr.itemOutput().isPresent()) {
                    fragCount = pr.itemOutput().get().getCount();
                }
                if (cOre != null && cOre.value() instanceof com.mppl.recipe.ExtractingRecipe er) {
                    cOreCount = er.output().getCount();
                }
                if (cRaw != null && cRaw.value() instanceof com.mppl.recipe.ExtractingRecipe er) {
                    cRawCount = er.output().getCount();
                }
                if (cBlock != null && cBlock.value() instanceof com.mppl.recipe.ExtractingRecipe er) {
                    cBlockCount = er.output().getCount();
                }
                if (cFrag != null && cFrag.value() instanceof com.mppl.recipe.ExtractingRecipe er) {
                    cFragCount = er.output().getCount();
                }
                MPPLMod.LOGGER.info("[selftest] chain copper: plasma={} (raw {} / block {}) fragPerPellet={} crystals ore={} raw={} block={} frag={} | tokamak=x{} leaching=x{}",
                        plasmaAmt, plasmaRawAmt, plasmaBlockAmt, fragCount, cOreCount, cRawCount, cBlockCount, cFragCount,
                        plasmaAmt * fragCount, cOreCount);
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] chain probe failed: {}", error.toString());
            }

            // 堆叠数 >64 的编解码验证
            try {
                var json = new com.google.gson.JsonObject();
                json.addProperty("id", "mekanism_processing_line_extension:dirty_iron_crystal");
                json.addProperty("count", 150);
                var codecRes1 = ItemStack.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json);
                MPPLMod.LOGGER.info("[selftest] codeprobe vanilla={} err={}",
                        codecRes1.result().map(ItemStack::getCount).orElse(-1),
                        codecRes1.error().map(Object::toString).orElse("none"));
                var codecRes2 = com.mppl.recipe.ItemStackCodecs.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json);
                MPPLMod.LOGGER.info("[selftest] codeprobe big={} err={}",
                        codecRes2.result().map(ItemStack::getCount).orElse(-1),
                        codecRes2.error().map(Object::toString).orElse("none"));
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] codec probe failed: {}", error.toString());
            }

            MPPLMod.LOGGER.info("[selftest] parent tag c:pellets covers {}/{} pellets",
                    taggedPellets, com.mppl.registration.MPPLRegistration.ORE_PELLET.size());
            MPPLMod.LOGGER.info("[selftest] slot multipliers absolute={} supreme={} cosmic={} infinite={} absOver={} supQua={} cosDense={} infMulti={}",
                    ExtractingTier.ABSOLUTE.slotCapacityMultiplier(),
                    ExtractingTier.SUPREME.slotCapacityMultiplier(),
                    ExtractingTier.COSMIC.slotCapacityMultiplier(),
                    ExtractingTier.INFINITE.slotCapacityMultiplier(),
                    ExtractingTier.ABSOLUTE_OVERCLOCKED.slotCapacityMultiplier(),
                    ExtractingTier.SUPREME_QUANTUM.slotCapacityMultiplier(),
                    ExtractingTier.COSMIC_DENSE.slotCapacityMultiplier(),
                    ExtractingTier.INFINITE_MULTIVERSAL.slotCapacityMultiplier());
            MPPLMod.LOGGER.info("[selftest] config baseTicks={} factoryUsage={} machineStorage={}J ({}FE) chamberUsage={} reactor={}/{}",
                    com.mppl.MPPLConfig.BASE_TICKS.get(), com.mppl.MPPLConfig.FACTORY_USAGE.get(),
                    com.mppl.MPPLConfig.MACHINE_STORAGE.get(), com.mppl.MPPLConfig.machineStorageFe(),
                    com.mppl.MPPLConfig.SINGLE_CHAMBER_USAGE.get(),
                    com.mppl.MPPLConfig.REACTOR_USAGE.get(), com.mppl.MPPLConfig.REACTOR_STORAGE.get());
            MPPLMod.LOGGER.info("[selftest] duplicate check: alltheoresIronRawClumpPresent={}",
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("alltheores",
                            "processing/iron/clump/from_raw")).isPresent());
            MPPLMod.LOGGER.info("[selftest] reprocessing override: oldPresent={} newPresent={} summary=[{}]",
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanismelements",
                            "infinity_ore_reprocessing/dirty_copper")).isPresent(),
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism_processing_line_extension",
                            "infinity_ore_reprocessing/dirty_copper")).isPresent(),
                    com.mppl.recipe.MekRecipeOverrides.lastReprocessingSummary);
            MPPLMod.LOGGER.info("[selftest] reprocessing recipes: ours={} (expected {})",
                    recipeManager.getRecipes().stream()
                            .filter(h -> h.id().getNamespace().equals("mekanism_processing_line_extension")
                                    && h.id().getPath().startsWith("infinity_ore_reprocessing/"))
                            .count(),
                    com.mppl.recipe.MekRecipeOverrides.expectedReprocessingRecipeCount());
            MPPLMod.LOGGER.info("[selftest] mek override: oldIronClumpPresent={} newIronClumpPresent={} summary=[{}]",
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism",
                            "processing/iron/clump/from_ore")).isPresent(),
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                            "mekanism_processing_line_extension", "processing/iron/clump/from_ore")).isPresent(),
                    com.mppl.recipe.MekRecipeOverrides.lastSummary);
            MPPLMod.LOGGER.info("[selftest] multipliers tokamak={} ratio={} effective={} plasmaPerOre={} leaching={}",
                    com.mppl.MPPLConfig.TOKAMAK_MULTIPLIER.get(), com.mppl.MPPLConfig.STELLARATOR_RATIO.get(),
                    com.mppl.MPPLConfig.effectiveTokamakMultiplier(), com.mppl.MPPLConfig.plasmaPerOre(),
                    com.mppl.MPPLConfig.leachingMultiplier());
            if (testLevel.getBlockEntity(testPos) instanceof TileEntityLeachingFactory tile0) {
                MPPLMod.LOGGER.info("[selftest] basic factory slot limit in={} out={} itemBack={} itemRight={} itemFront={}",
                        tile0.getItemInputs().length > 0
                                ? tile0.getItemInputs()[0].getLimit(new ItemStack(net.minecraft.world.item.Items.IRON_ORE)) : -1,
                        tile0.getItemOutputs().length > 0
                                ? tile0.getItemOutputs()[0].getLimit(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)) : -1,
                        tile0.configComponent.getDataType(mekanism.common.lib.transmitter.TransmissionType.ITEM, mekanism.api.RelativeSide.BACK),
                        tile0.configComponent.getDataType(mekanism.common.lib.transmitter.TransmissionType.ITEM, mekanism.api.RelativeSide.RIGHT),
                        tile0.configComponent.getDataType(mekanism.common.lib.transmitter.TransmissionType.ITEM, mekanism.api.RelativeSide.FRONT));
                MPPLMod.LOGGER.info("[selftest] basic factory tanks fluid={} chemical={} expected={}",
                        tile0.fluidTank.getCapacity(), tile0.inputTank.getCapacity(),
                        tile0.extractingTier().tankCapacity());
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] new-probe failed: {}", error.toString());
        }

        if (testLevel.getBlockEntity(testPos) instanceof TileEntityLeachingFactory tile) {
                logCapabilities(testLevel, testPos, "leaching_factory", null);
                seedInputs(tile);
            }

            // 等离子化器自检
            ionizerPos = testPos.offset(4, 0, 0);
            testLevel.setBlockAndUpdate(ionizerPos, MPPLRegistration.PLASMA_IONIZER.get().defaultBlockState());
            if (testLevel.getBlockEntity(ionizerPos) instanceof TileEntityPlasmaIonizer ionizer) {
                logCapabilities(testLevel, ionizerPos, "plasma_ionizer",
                        new ChemicalStack(mekanism.common.registries.MekanismChemicals.ANTIMATTER.get(), 100));
                var recipes = ProcessingRecipeCache.all(MPPLRegistration.PLASMA_IONIZING_TYPE.get()).stream()
                        .filter(r -> r.chemicalOutput().isPresent()
                                && r.itemInput().getRepresentations().stream()
                                        .anyMatch(s -> !s.isEmpty() && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                        .findFirst().orElse(null);
                if (recipes != null) {
                    ChemicalStack antimatter = recipes.chemicalInput().orElseThrow()
                            .getRepresentations().get(0).copyWithAmount(100);
                    ItemStack ore = firstUsable(recipes.itemInput().getRepresentations()).copyWithCount(4);
                    ionizer.getInputTank().setStack(antimatter);
                    ionizer.getItemInputSlot().setStack(ore);
                    ionizer.getEnergyContainer().setEnergy(5_000_000L);
                    MPPLMod.LOGGER.info("[selftest] ionizer seeded chemical={} item={}", antimatter, ore);
                    MPPLMod.LOGGER.info("[selftest] ionizer chemical filter antimatterAllowed={}",
                            ionizer.getInputTank().isValid(antimatter));
                } else {
                    MPPLMod.LOGGER.warn("[selftest] ionizer 找不到带化学品输出的配方");
                }
            } else {
                MPPLMod.LOGGER.warn("[selftest] ionizer 方块实体创建失败");
            }

            // 微缩仿星器自检
            stellaratorPos = testPos.offset(8, 0, 0);
            testLevel.setBlockAndUpdate(stellaratorPos, MPPLRegistration.STELLARATOR.get().defaultBlockState());
            if (testLevel.getBlockEntity(stellaratorPos) instanceof TileEntityMiniatureStellarator stellarator) {
                logCapabilities(testLevel, stellaratorPos, "stellarator", null);
                var recipes = ProcessingRecipeCache.all(MPPLRegistration.CRACKING_TYPE.get()).stream()
                        .filter(r -> r.itemOutput().isPresent()
                                && r.itemInput().getRepresentations().stream()
                                        .anyMatch(s -> !s.isEmpty() && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                        .findFirst().orElse(null);
                if (recipes != null) {
                    ChemicalStack fuel = recipes.chemicalInput().orElseThrow()
                            .getRepresentations().get(0).copyWithAmount(10_000);
                    ItemStack pellet = firstUsable(recipes.itemInput().getRepresentations()).copyWithCount(16);
                    stellarator.getInputTank().setStack(fuel);
                    stellarator.getItemInputSlot().setStack(pellet);
                    stellarator.getEnergyContainer().setEnergy(5_000_000L);
                    MPPLMod.LOGGER.info("[selftest] stellarator seeded chemical={} item={}", fuel, pellet);
                    MPPLMod.LOGGER.info("[selftest] stellarator chemical filter fuelAllowed={} antimatterAllowed={}",
                            stellarator.getInputTank().isValid(fuel),
                            stellarator.getInputTank().isValid(new ChemicalStack(
                                    mekanism.common.registries.MekanismChemicals.ANTIMATTER.get(), 1)));
                } else {
                    MPPLMod.LOGGER.warn("[selftest] stellarator 找不到带物品输出的配方");
                }
            } else {
                MPPLMod.LOGGER.warn("[selftest] stellarator 方块实体创建失败");
            }

            // 高能反应工厂（基础）
            try {
                if (MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.STELLARATOR) == null) {
                    throw new IllegalStateException("mekmm missing; factory probes skipped");
                }
                highEnergyPos = testPos.offset(16, 0, 0);
                testLevel.setBlockAndUpdate(highEnergyPos,
                        MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.STELLARATOR)
                                .get(ExtractingTier.BASIC).get().defaultBlockState());
                if (testLevel.getBlockEntity(highEnergyPos) instanceof TileEntityLeachingFactory heTile) {
                    var heRecipe = ProcessingRecipeCache.all(MPPLRegistration.CRACKING_TYPE.get()).stream()
                            .filter(r -> r.itemOutput().isPresent() && r.chemicalInput().isPresent()
                                    && r.itemInput().getRepresentations().stream()
                                            .anyMatch(s -> !s.isEmpty() && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                            .findFirst().orElse(null);
                    if (heRecipe != null) {
                        ChemicalStack fuel = heRecipe.chemicalInput().orElseThrow()
                                .getRepresentations().get(0).copyWithAmount(10_000);
                        heTile.inputTank.setStack(fuel);
                        for (var slot : heTile.getItemInputs()) {
                            slot.setStack(firstUsable(heRecipe.itemInput().getRepresentations()).copyWithCount(16));
                        }
                        heTile.getEnergyContainer().setEnergy(5_000_000L);
                        MPPLMod.LOGGER.info("[selftest] high-energy factory seeded chemical={} columns={}", fuel, heTile.getItemInputs().length);
                    }
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] high-energy factory seed failed: {}", error.toString());
            }

            // 等离子化工厂（基础）
            try {
                if (MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.TOKAMAK) == null) {
                    throw new IllegalStateException("mekmm missing; factory probes skipped");
                }
                plasmaFactoryPos = testPos.offset(20, 0, 0);
                testLevel.setBlockAndUpdate(plasmaFactoryPos,
                        MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.TOKAMAK)
                                .get(ExtractingTier.BASIC).get().defaultBlockState());
                if (testLevel.getBlockEntity(plasmaFactoryPos) instanceof TileEntityLeachingFactory pfTile) {
                    var pfRecipe = ProcessingRecipeCache.all(MPPLRegistration.PLASMA_IONIZING_TYPE.get()).stream()
                            .filter(r -> r.chemicalOutput().isPresent() && r.chemicalInput().isPresent()
                                    && r.itemInput().getRepresentations().stream()
                                            .anyMatch(s -> !s.isEmpty() && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                            .findFirst().orElse(null);
                    if (pfRecipe != null) {
                        ChemicalStack antimatter = pfRecipe.chemicalInput().orElseThrow()
                                .getRepresentations().get(0).copyWithAmount(100);
                        pfTile.inputTank.setStack(antimatter);
                        for (var slot : pfTile.getItemInputs()) {
                            slot.setStack(firstUsable(pfRecipe.itemInput().getRepresentations()).copyWithCount(4));
                        }
                        pfTile.getEnergyContainer().setEnergy(5_000_000L);
                        MPPLMod.LOGGER.info("[selftest] plasma factory seeded chemical={} columns={} outputTank={}", antimatter,
                                pfTile.getItemInputs().length, pfTile.getOutputTanks().length > 0);
                    }
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] plasma factory seed failed: {}", error.toString());
            }

            // 无限矿石再处理工厂（基础）
            try {
                if (MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.REPROCESSING) == null) {
                    throw new IllegalStateException("mekmm missing; factory probes skipped");
                }
                reprocessingPos = testPos.offset(24, 0, 0);
                testLevel.setBlockAndUpdate(reprocessingPos,
                        MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.REPROCESSING)
                                .get(ExtractingTier.BASIC).get().defaultBlockState());
                if (testLevel.getBlockEntity(reprocessingPos) instanceof TileEntityLeachingFactory rpTile) {
                    var rpRecipe = com.mppl.recipe.ReprocessingRecipeCache.all().stream().findFirst().orElse(null);
                    if (rpRecipe != null) {
                        ChemicalStack water = rpRecipe.getChemicalInput().getRepresentations().get(0).copyWithAmount(20_000);
                        rpTile.inputTank.setStack(water);
                        for (var slot : rpTile.getItemInputs()) {
                            slot.setStack(firstUsable(rpRecipe.getItemInput().getRepresentations()).copyWithCount(16));
                        }
                        rpTile.getEnergyContainer().setEnergy(5_000_000L);
                        MPPLMod.LOGGER.info("[selftest] reprocessing factory seeded chemical={} item={} columns={} cache={}",
                                water, rpTile.getItemInputs()[0].getStack(), rpTile.getItemInputs().length,
                                com.mppl.recipe.ReprocessingRecipeCache.all().size());
                    }
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] reprocessing factory seed failed: {}", error.toString());
            }

            // MEKE 最高级高能反应工厂（并行/创造升级支持检查）
            try {
                if (ExtractingTier.ABSOLUTE.hasTileEntity()
                        && MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.STELLARATOR) != null) {
                    mekeFactoryPos = testPos.offset(28, 0, 0);
                    testLevel.setBlockAndUpdate(mekeFactoryPos,
                            MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.STELLARATOR)
                                    .get(ExtractingTier.ABSOLUTE).get().defaultBlockState());
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] meke factory place failed: {}", error.toString());
            }

            // MEKE INFINITE 等离子化工厂：直接验证 TOKAMAK 的 STACK 支持、提示行与批量处理
            try {
                var tokamakFactories = MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.TOKAMAK);
                if (ExtractingTier.INFINITE.hasTileEntity() && tokamakFactories != null
                        && tokamakFactories.containsKey(ExtractingTier.INFINITE)) {
                    stackProbePos = testPos.offset(32, 0, 0);
                    testLevel.setBlockAndUpdate(stackProbePos,
                            tokamakFactories.get(ExtractingTier.INFINITE).get().defaultBlockState());
                    if (testLevel.getBlockEntity(stackProbePos) instanceof TileEntityLeachingFactory probe) {
                        mekanism.api.Upgrade stackUpgrade = com.mppl.content.MekTierCompat.stackUpgrade();
                        if (stackUpgrade != null) {
                            stackProbeSupported = probe.getComponent().supports(stackUpgrade);
                            probe.getComponent().addUpgrades(stackUpgrade, 8);
                            probe.recalculateUpgrades(stackUpgrade);
                            stackProbeInstalled = probe.getComponent().getUpgrades(stackUpgrade);
                            stackProbeTooltip = probe.getInfo(stackUpgrade).stream()
                                    .map(net.minecraft.network.chat.Component::getString)
                                    .collect(java.util.stream.Collectors.joining(" | "));
                            var recipe = ProcessingRecipeCache.all(MPPLRegistration.PLASMA_IONIZING_TYPE.get()).stream()
                                    .filter(r -> r.chemicalOutput().isPresent() && r.chemicalInput().isPresent()
                                            && r.itemInput().getRepresentations().stream()
                                                    .anyMatch(st -> !st.isEmpty()
                                                            && st.getItem() != net.minecraft.world.item.Items.BARRIER)
                                            && r.chemicalInput().get().getRepresentations().stream()
                                                    .anyMatch(st -> !st.isEmpty()))
                                    .findFirst().orElse(null);
                            if (recipe != null) {
                                ItemStack inputRep = firstUsable(recipe.itemInput().getRepresentations());
                                long itemPerOp = recipe.itemInput().getNeededAmount(inputRep);
                                ChemicalStack chemRep = recipe.chemicalInput().get().getRepresentations().stream()
                                        .filter(st -> !st.isEmpty()).findFirst().orElse(ChemicalStack.EMPTY);
                                long chemPerOp = recipe.chemicalInput().get().getNeededAmount(chemRep);
                                ChemicalStack outRep = recipe.chemicalOutput().get();
                                long outPerOp = outRep.getAmount();
                                int ops = 256;
                                if (itemPerOp > 0) {
                                    ops = (int) Math.min(ops, probe.getItemInputs()[0].getLimit(inputRep) / itemPerOp);
                                }
                                if (chemPerOp > 0) {
                                    ops = (int) Math.min(ops, probe.inputTank.getCapacity() / chemPerOp);
                                }
                                if (outPerOp > 0) {
                                    ops = (int) Math.min(ops, probe.getOutputTanks()[0].getCapacity() / outPerOp);
                                }
                                long usage = probe.getEnergyContainer().getEnergyPerTick();
                                if (usage > 0) {
                                    ops = (int) Math.min(ops, probe.getEnergyContainer().getMaxEnergy() / usage);
                                }
                                for (var slot : probe.getItemInputs()) {
                                    slot.setStack(ItemStack.EMPTY);
                                }
                                for (var tank : probe.getOutputTanks()) {
                                    tank.setEmpty();
                                }
                                probe.inputTank.setEmpty();
                                if (probe.fluidTank != null) {
                                    probe.fluidTank.setEmpty();
                                }
                                if (ops > 0) {
                                    probe.getItemInputs()[0].setStack(inputRep.copyWithCount((int) (itemPerOp * ops)));
                                    probe.inputTank.setStack(chemRep.copyWithAmount(chemPerOp * ops));
                                    probe.getEnergyContainer().setEnergy(probe.getEnergyContainer().getMaxEnergy());
                                    stackProbeExpectedOps = ops;
                                    stackProbeExpectedOutput = outPerOp * ops;
                                }
                            }
                            MPPLMod.LOGGER.info(
                                    "[selftest] stack probe support={} installed={} ops={} expectedOutput={} tooltip=[{}]",
                                    stackProbeSupported, stackProbeInstalled,
                                    stackProbeExpectedOps, stackProbeExpectedOutput, stackProbeTooltip);
                        }
                    }
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] stack probe seed failed: {}", error.toString());
            }

            // #4 额外槽分类自检：确认 EXTRA 已注册（GUI 里显示为黄色「额外」）
            if (testLevel.getBlockEntity(stellaratorPos) instanceof TileEntityMiniatureStellarator extraProbe) {
                MPPLMod.LOGGER.info("[selftest] extra slot {}", extraProbe.describeExtraSlotConfig());
            }

            // #5 红石充能自检：走 Mekanism 原生 energy_conversion（1 红石粉 = 10000 FE）
            redstonePos = testPos.offset(12, 0, 0);
            testLevel.setBlockAndUpdate(redstonePos,
                    MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get().defaultBlockState());
            if (testLevel.getBlockEntity(redstonePos) instanceof TileEntityLeachingFactory redstoneTile) {
                redstoneTile.getEnergyContainer().setEnergy(0L);
                // 清掉世界存档里可能残留的旧物品，保证种子确定
                var energySlot = redstoneTile.getEnergySlot();
                energySlot.shrinkStack(energySlot.getCount(), Action.EXECUTE);
                energySlot.insertItem(new ItemStack(net.minecraft.world.item.Items.REDSTONE),
                        Action.EXECUTE, AutomationType.MANUAL);
                MPPLMod.LOGGER.info("[selftest] redstone seeded energy={} stack={}",
                        redstoneTile.getEnergyContainer().getEnergy(), energySlot.getStack());
            } else {
                MPPLMod.LOGGER.warn("[selftest] redstone 方块实体创建失败");
            }

            // #6 自动平分自检：45 个矿先全塞第 1 列，开平分后应变成 15/15/15
            sortingPos = testPos.offset(-4, 0, 0);
            testLevel.setBlockAndUpdate(sortingPos,
                    (MPPLRegistration.MACHINES.containsKey(ExtractingTier.BASIC)
                            ? MPPLRegistration.MACHINES.get(ExtractingTier.BASIC)
                            : MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE)).get().defaultBlockState());
            if (testLevel.getBlockEntity(sortingPos) instanceof TileEntityLeachingFactory sortingTile) {
                var sortRecipe = ExtractingRecipeCache.all().stream()
                        .filter(r -> r.itemInput().getRepresentations().stream()
                                .anyMatch(s -> !s.isEmpty()
                                        && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                        .findFirst().orElse(null);
                if (sortRecipe != null) {
                    ItemStack ore = firstUsable(sortRecipe.itemInput().getRepresentations()).copyWithCount(45);
                    // 清空历史残留并强制打开平分，保证种子确定
                    for (var slot : sortingTile.getItemInputs()) {
                        slot.shrinkStack(slot.getCount(), Action.EXECUTE);
                    }
                    sortingTile.setSorting(true);
                    sortingTile.getItemInputs()[0].setStack(ore);
                    MPPLMod.LOGGER.info("[selftest] sorting seeded slot0={} sorting={}",
                            sortingTile.getItemInputs()[0].getStack(), sortingTile.isSorting());
                } else {
                    MPPLMod.LOGGER.warn("[selftest] sorting 找不到可用配方");
                }
            } else {
                MPPLMod.LOGGER.warn("[selftest] sorting 方块实体创建失败");
            }
        }
    }

    /** 按第一条配方给机器灌料，验证三输入 → 物品输出 的完整链路 */
    private static void seedInputs(TileEntityLeachingFactory tile) {
        List<ExtractingRecipe> recipes = ExtractingRecipeCache.all();
        if (recipes.isEmpty()) {
            MPPLMod.LOGGER.warn("[selftest] no recipe loaded");
            return;
        }
        // 跳过空标签（其 representation 是 barrier 占位），否则 setStack 会因校验失败崩溃
        ExtractingRecipe recipe = recipes.stream()
                .filter(r -> r.itemInput().getRepresentations().stream()
                        .anyMatch(s -> !s.isEmpty() && s.getItem() != net.minecraft.world.item.Items.BARRIER))
                .findFirst().orElse(null);
        if (recipe == null) {
            MPPLMod.LOGGER.warn("[selftest] no usable extracting recipe");
            return;
        }

        FluidStack fluid = recipe.fluidInput().getRepresentations().get(0).copyWithAmount(10_000);
        ChemicalStack chemical = recipe.chemicalInput().getRepresentations().get(0).copyWithAmount(10_000);
        ItemStack item = firstUsable(recipe.itemInput().getRepresentations()).copyWithCount(16);

        tile.fluidTank.setStack(fluid);
        tile.inputTank.setStack(chemical);
        for (var input : tile.getItemInputs()) {
            input.setStack(item.copy());
        }
        tile.getEnergyContainer().setEnergy(5_000_000L);

        MPPLMod.LOGGER.info("[selftest] seeded columns={} fluid={} chemical={} item={}",
                tile.getItemInputs().length, fluid, chemical, item);
    }

    /** 通过 NeoForge 能力验证外部（管道/线缆）能否输入能量与化学品 */
    private static void logCapabilities(ServerLevel level, BlockPos pos, String label, ChemicalStack probe) {
        var energy = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,
                pos, net.minecraft.core.Direction.UP);
        var chemical = level.getCapability(
                mekanism.common.capabilities.Capabilities.CHEMICAL.block(), pos, net.minecraft.core.Direction.UP);
        var fluid = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                pos, net.minecraft.core.Direction.UP);
        var energyNull = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, null);
        var itemUp = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos,
                net.minecraft.core.Direction.UP);
        int accepted = energy == null ? -1 : energy.receiveEnergy(1000, true);
        var state = level.getBlockState(pos);
        var sideAttr = Attribute.get(state, AttributeSideConfig.class);
        var types = sideAttr == null ? "null" : sideAttr.supportedTypes().toString();
        long chemAccepted = -1;
        if (chemical != null && probe != null && !probe.isEmpty()) {
            chemAccepted = probe.getAmount() - chemical.insertChemical(probe, Action.SIMULATE).getAmount();
        }
        MPPLMod.LOGGER.info("[selftest] caps {} energy(UP)={} energy(null)={} energyMax={} item(UP)={} accepted={} chemical(UP)={} chemAccepted={} fluid(UP)={} sideTypes={}",
                label, energy != null, energyNull != null, energy == null ? -1 : energy.getMaxEnergyStored(), itemUp != null, accepted, chemical != null, chemAccepted, fluid != null, types);
    }

    /** 断言粗矿/粗矿块系列的配比（Mek 原生五倍线规则） */
    /** 新管线（ownNativeIntermediates）自检：21 条原生配方、代表配方输出倍率、相关标签非空。 */
    private static void checkNativeOrePipeline(net.minecraft.world.item.crafting.RecipeManager manager,
                                               net.minecraft.server.MinecraftServer server) {
        int ores = 0;
        long recipes = 0;
        int checksOk = 0;
        int checksTotal = 0;
        StringBuilder missing = new StringBuilder();
        StringBuilder bad = new StringBuilder();
        StringBuilder tagMissing = new StringBuilder();
        for (OreKind ore : OreKind.values()) {
            if (!ore.ownNativeIntermediates() || !MPPLRegistration.ORE_CLUMP.containsKey(ore.id())) {
                continue;
            }
            ores++;
            String prefix = "processing_native/" + ore.id() + "/";
            long count = manager.getRecipeIds()
                    .filter(id -> id.getNamespace().equals(MPPLRegistration.MODID)
                            && id.getPath().startsWith(prefix))
                    .count();
            recipes += count;
            if (count != 21L) {
                missing.append(ore.id()).append('(').append(count).append(") ");
            }
            for (String tagPrefix : new String[]{"c:clumps/", "c:shards/", "c:crystals/", "c:dirty_dusts/",
                    "c:dusts/", "c:ingots/", "c:ores/", "c:raw_materials/", "c:storage_blocks/raw_"}) {
                int size = itemTagSize(server, tagPrefix + ore.id());
                if (size <= 0) {
                    tagMissing.append(tagPrefix).append(ore.id()).append('=').append(size).append(' ');
                }
            }
            checksTotal += 4;
            var purifying = manager.byKey(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                    "processing_native/" + ore.id() + "/clump/from_ore")).orElse(null);
            if (purifying != null && purifying.value() instanceof BasicPurifyingRecipe recipe) {
                ItemStack out = recipe.getOutput(ItemStack.EMPTY, ChemicalStack.EMPTY);
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.purificationMultiplier()) {
                    checksOk++;
                } else {
                    bad.append("purify/").append(ore.id()).append('=').append(out.isEmpty() ? "empty"
                            : out.getCount() + "x" + out.getItem()).append(' ');
                }
            } else {
                bad.append("purify/").append(ore.id()).append("=missing ");
            }
            var enriching = manager.byKey(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                    "processing_native/" + ore.id() + "/dust/from_ore")).orElse(null);
            if (enriching != null && enriching.value() instanceof BasicEnrichingRecipe recipe) {
                ItemStack out = recipe.getOutput(ItemStack.EMPTY);
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.enrichmentMultiplier()) {
                    checksOk++;
                } else {
                    bad.append("enrich/").append(ore.id()).append('=').append(out.isEmpty() ? "empty"
                            : out.getCount() + "x" + out.getItem()).append(' ');
                }
            } else {
                bad.append("enrich/").append(ore.id()).append("=missing ");
            }
            var injecting = manager.byKey(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                    "processing_native/" + ore.id() + "/shard/from_ore")).orElse(null);
            if (injecting != null && injecting.value() instanceof BasicInjectingRecipe recipe) {
                ItemStack out = recipe.getOutput(ItemStack.EMPTY, ChemicalStack.EMPTY);
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.injectionMultiplier()) {
                    checksOk++;
                } else {
                    bad.append("inject/").append(ore.id()).append('=').append(out.isEmpty() ? "empty"
                            : out.getCount() + "x" + out.getItem()).append(' ');
                }
            } else {
                bad.append("inject/").append(ore.id()).append("=missing ");
            }
            var dissolving = manager.byKey(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                    "processing_native/" + ore.id() + "/slurry/dirty/from_ore")).orElse(null);
            if (dissolving != null && dissolving.value() instanceof BasicChemicalDissolutionRecipe recipe) {
                ChemicalStack out = recipe.getOutput(ItemStack.EMPTY, ChemicalStack.EMPTY);
                long expected = 200L * com.mppl.MPPLConfig.dissolutionMultiplier();
                if (!out.isEmpty() && out.getAmount() == expected) {
                    checksOk++;
                } else {
                    bad.append("dissolve/").append(ore.id()).append('=').append(out.isEmpty() ? "empty"
                            : out.getAmount() + "mB ").append(' ');
                }
            } else {
                bad.append("dissolve/").append(ore.id()).append("=missing ");
            }
        }
        MPPLMod.LOGGER.info("[selftest] native pipeline ores={} recipes={} outputChecks={}/{} missing={} outputBad={} tagMissing={}",
                ores, recipes, checksOk, checksTotal,
                missing.length() == 0 ? "none" : missing.toString().trim(),
                bad.length() == 0 ? "none" : bad.toString().trim(),
                tagMissing.length() == 0 ? "none" : tagMissing.toString().trim());
    }

    private static void checkRawRatios(net.minecraft.world.item.crafting.RecipeManager manager) {
        int ok = 0;
        int bad = 0;
        StringBuilder detail = new StringBuilder();
        for (OreKind ore : OreKind.values()) {
            if (!MPPLRegistration.ORE_CRYSTAL.containsKey(ore.id())) {
                continue;
            }
            // 晶体线：crystal_raw 3 -> 10 ，crystal_raw_block 1 -> 30
            var crystalRaw = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing/crystal_raw/" + ore.id())).orElse(null);
            if (crystalRaw != null && crystalRaw.value() instanceof ExtractingRecipe recipe) {
                long need = recipe.itemInput().getNeededAmount(firstRepresentation(recipe.itemInput()));
                int out = recipe.output().getCount();
                if (need == 3 && out == 2L * com.mppl.MPPLConfig.leachingMultiplier()) {
                    ok++;
                } else {
                    bad++;
                    detail.append("crystal_raw/").append(ore.id()).append('(').append(need).append("->").append(out).append(") ");
                }
            }
            var crystalBlock = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing/crystal_raw_block/" + ore.id())).orElse(null);
            if (crystalBlock != null && crystalBlock.value() instanceof ExtractingRecipe recipe) {
                long need = recipe.itemInput().getNeededAmount(firstRepresentation(recipe.itemInput()));
                int out = recipe.output().getCount();
                if (need == 1 && out == 6L * com.mppl.MPPLConfig.leachingMultiplier()) {
                    ok++;
                } else {
                    bad++;
                    detail.append("crystal_raw_block/").append(ore.id()).append('(').append(need).append("->").append(out).append(") ");
                }
            }
            // 等离子线：plasma_raw 3 -> 10mB ，plasma_raw_block 1 -> 30mB
            var plasmaRaw = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing/plasma_raw/" + ore.id())).orElse(null);
            if (plasmaRaw != null && plasmaRaw.value() instanceof ProcessingRecipe recipe) {
                long need = recipe.itemInput().getNeededAmount(firstRepresentation(recipe.itemInput()));
                long out = recipe.chemicalOutput().map(stack -> stack.getAmount()).orElse(0L);
                if (need == 3 && out == 2L * com.mppl.MPPLConfig.plasmaPerOre()) {
                    ok++;
                } else {
                    bad++;
                    detail.append("plasma_raw/").append(ore.id()).append('(').append(need).append("->").append(out).append(") ");
                }
            }
            var plasmaBlock = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing/plasma_raw_block/" + ore.id())).orElse(null);
            if (plasmaBlock != null && plasmaBlock.value() instanceof ProcessingRecipe recipe) {
                long need = recipe.itemInput().getNeededAmount(firstRepresentation(recipe.itemInput()));
                long out = recipe.chemicalOutput().map(stack -> stack.getAmount()).orElse(0L);
                if (need == 1 && out == 6L * com.mppl.MPPLConfig.plasmaPerOre()) {
                    ok++;
                } else {
                    bad++;
                    detail.append("plasma_raw_block/").append(ore.id()).append('(').append(need).append("->").append(out).append(") ");
                }
            }
        }
        if (bad == 0) {
            MPPLMod.LOGGER.info("[selftest] raw ratios PASS checked={} (raw 3->2x, block 1->6x)", ok);
        } else {
            MPPLMod.LOGGER.warn("[selftest] raw ratios FAIL bad={} {}", bad, detail.toString().trim());
        }
    }

    /** 取 ingredient 的一个代表栈（tag 为空时是 barrier，调用方会因此得到 0 而不匹配） */
    private static ItemStack firstRepresentation(mekanism.api.recipes.ingredients.ItemStackIngredient ingredient) {
        var reps = ingredient.getRepresentations();
        return reps.isEmpty() ? ItemStack.EMPTY : reps.get(0);
    }

    /** 运行时解析物品标签，返回条目数（0 说明这个 tag 是空的） */
    private static int itemTagSize(net.minecraft.server.MinecraftServer server, String id) {
        try {
            ResourceLocation rl = ResourceLocation.parse(id);
            var lookup = server.registryAccess()
                    .lookupOrThrow(net.minecraft.core.registries.Registries.ITEM);
            var holders = lookup.get(net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM, rl)).orElse(null);
            return holders == null ? 0 : holders.size();
        } catch (Throwable error) {
            return -1;
        }
    }

    /** 取第一个非空、非 barrier 代表的 ItemStack */
    private static ItemStack firstUsable(List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && stack.getItem() != net.minecraft.world.item.Items.BARRIER) {
                return stack.copy();
            }
        }
        return new ItemStack(net.minecraft.world.item.Items.IRON_ORE);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SELFTEST || testLevel == null) {
            return;
        }
        testTicks++;
        // 新工厂的储能较短（再处理工厂 = 并行数 × 40000 J）：自检期间每 tick 补满能量，模拟外部持续供电
        if (testTicks < CHECK_AT_TICK) {
            for (BlockPos pos : new BlockPos[]{highEnergyPos, plasmaFactoryPos, reprocessingPos, stackProbePos}) {
                if (pos != null && testLevel.getBlockEntity(pos) instanceof TileEntityLeachingFactory refill) {
                    refill.getEnergyContainer().setEnergy(refill.getEnergyContainer().getMaxEnergy());
                }
            }
        }
        if (testTicks == GUI_PROBE_AT_TICK) {
            placeGuiProbe(event);
            return;
        }
        if (testTicks == CLEANUP_AT_TICK) {
            cleanup();
            return;
        }
        // 相机探针：窗口期内每 20 tick 交替传送（我们俯视 / Mek 参考俯视），直到清理前 60 tick。
        // 客户端（probe 8 世界截图）拍到 2 个机位后自行进入下一个探针；这样客户端探针变多也不会错过传送。
        if (testTicks >= CAMERA_AT_TICK && testTicks < CLEANUP_AT_TICK - 60
                && (testTicks - CAMERA_AT_TICK) % 20 == 0) {
            placeCameraProbe(event);
            return;
        }
        if (testTicks != CHECK_AT_TICK) {
            return;
        }
        if (net.neoforged.fml.ModList.get().isLoaded("mekenergistics")) {
            com.mppl.compat.mekenergistics.MeSelfTest.log(testLevel, testPos, ionizerPos, stellaratorPos,
                    highEnergyPos, plasmaFactoryPos, reprocessingPos, mekeFactoryPos);
        }
        // 形状自检：并集形状生效时 isSolidRender 应为 false；且四个朝向的 bounds 应随朝向旋转
        // （背面端口凸出 0.02，所以对应一侧会多出 0.00125）
        try {
            var base = testLevel.getBlockState(testPos);
            for (var facing : net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING.getPossibleValues()) {
                var state = base.setValue(
                        net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                boolean solid = state.isSolidRender(testLevel, testPos);
                MPPLMod.LOGGER.info("[selftest] shape facing={} solidRender={} bounds={}",
                        facing, solid, state.getOcclusionShape(testLevel, testPos).bounds());
            }
        } catch (Throwable error) {
        }
        // 单体机数值自检：读方块属性里实际生效的 usage/storage（确认 config/属性装配正确）
        try {
            for (var entry : new java.util.Map.Entry[]{
                    new java.util.AbstractMap.SimpleEntry<>("chamber", MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get()),
                    new java.util.AbstractMap.SimpleEntry<>("tokamak", MPPLRegistration.PLASMA_IONIZER.get()),
                    new java.util.AbstractMap.SimpleEntry<>("stellarator", MPPLRegistration.STELLARATOR.get())}) {
                var blk = (net.minecraft.world.level.block.Block) entry.getValue();
                var attr = mekanism.common.block.attribute.Attribute.get(blk.defaultBlockState(),
                        mekanism.common.block.attribute.AttributeEnergy.class);
                MPPLMod.LOGGER.info("[selftest] single {} usage={} storage={}",
                        entry.getKey(), attr == null ? "-" : attr.getUsage(),
                        attr == null ? "-" : attr.getStorage());
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] single energy probe failed: {}", error.toString());
        }
        if (testLevel.getBlockEntity(testPos) instanceof TileEntityLeachingFactory tile) {
            int total = 0;
            int columns = tile.getItemOutputs().length;
            StringBuilder detail = new StringBuilder();
            for (var out : tile.getItemOutputs()) {
                ItemStack stack = out.getStack();
                if (!stack.isEmpty()) {
                    total += stack.getCount();
                    detail.append(stack.getCount()).append("x").append(stack.getItem()).append(' ');
                }
            }
            MPPLMod.LOGGER.info(
                    "[selftest] result tier={} processes={} columns={} usage={}/t storage={} fluid={} chemical={}",
                    tile.extractingTier(), tile.processes(), columns,
                    tile.getEnergyContainer().getEnergyPerTick(),
                    tile.getEnergyContainer().getMaxEnergy(),
                    tile.fluidTank.getFluid(),
                    tile.inputTank.getStack());
            // 战利品自检：验证 loot_table 存在且破坏方块能掉落自身
            try {
                var state = testLevel.getBlockState(testPos);
                var drops = net.minecraft.world.level.block.Block.getDrops(
                        state, testLevel, testPos, testLevel.getBlockEntity(testPos));
                MPPLMod.LOGGER.info("[selftest] loot drops={} -> {}",
                        drops.size(), drops.stream().map(s -> s.getItem().toString()).toList());
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] loot check failed: {}", error.toString());
            }

            // 容器自检：玩家槽位数量与居中偏移是否与 GUI 计算一致
            try {
                var fakePlayer = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(testLevel);
                var dummyInv = new net.minecraft.world.entity.player.Inventory(fakePlayer);
                var container = new com.mppl.inventory.LeachingFactoryContainer(0, dummyInv, tile);
                var main = container.getMainInventorySlots();
                var hotbar = container.getHotBarSlots();
                int expectOffset = Math.max(0,
                        (com.mppl.content.tile.TileEntityLeachingFactory.guiWidthFor(tile.processes()) - 176) / 2);
                MPPLMod.LOGGER.info(
                        "[selftest] container main={} hotbar={} total={} expectOffset={} firstMainX={}",
                        main.size(), hotbar.size(), container.slots.size(), expectOffset,
                        main.isEmpty() ? -1 : main.get(0).x);
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] container check failed: {}", error.toString());
            }

            if (total > 0) {
                MPPLMod.LOGGER.info("[selftest] PASS total produced {} ({})", total, detail.toString().trim());
            } else {
                MPPLMod.LOGGER.warn("[selftest] FAIL no output produced");
            }
            // bar 悬浮文本自检：应该是「名称: 数量 mB」，而不是只有 id 或空
            MPPLMod.LOGGER.info("[selftest] bar tooltip fluid='{}' chemical='{}'",
                    com.mppl.util.MPPLText.describe(com.mppl.util.MPPLText.fluidTooltip(tile.fluidTank.getFluid())),
                    com.mppl.util.MPPLText.describe(com.mppl.util.MPPLText.chemicalTooltip(tile.inputTank.getStack())));
        } else {
            MPPLMod.LOGGER.warn("[selftest] tile missing");
        }
        if (ionizerPos != null && testLevel.getBlockEntity(ionizerPos) instanceof TileEntityPlasmaIonizer ionizer) {
            MPPLMod.LOGGER.info("[selftest] ionizer result input={} output={} progress={}",
                    ionizer.getInputTank().getStack(), ionizer.getOutputTank().getStack(), ionizer.getProgress());
            MPPLMod.LOGGER.info("[selftest] ionizer tanks input={} output={} expected={}",
                    ionizer.getInputTank().getCapacity(), ionizer.getOutputTank().getCapacity(),
                    com.mppl.MPPLConfig.TOKAMAK_TANK_CAPACITY.get());
            MPPLMod.LOGGER.info("[selftest] ionizer item slot limit={}",
                    ionizer.getItemInputSlot().getLimit(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)));
            if (!ionizer.getOutputTank().isEmpty()) {
                MPPLMod.LOGGER.info("[selftest] ionizer PASS produced {}", ionizer.getOutputTank().getStack());
            } else {
                MPPLMod.LOGGER.warn("[selftest] ionizer FAIL no plasma produced");
            }
            checkIonizerChemicalSides(ionizerPos);
        }
        // 能力检查（放置后 80 tick，BE 已完整建立）
        logCapabilities(testLevel, testPos, "leaching_factory", null);
        if (ionizerPos != null) {
            logCapabilities(testLevel, ionizerPos, "plasma_ionizer",
                    new ChemicalStack(mekanism.common.registries.MekanismChemicals.ANTIMATTER.get(), 100));
        }
        if (stellaratorPos != null) {
            logCapabilities(testLevel, stellaratorPos, "stellarator", null);
        }

        if (stellaratorPos != null && testLevel.getBlockEntity(stellaratorPos) instanceof TileEntityMiniatureStellarator stellarator) {
            ItemStack produced = stellarator.getItemOutputSlot().getStack();
            MPPLMod.LOGGER.info("[selftest] stellarator result input={} output={} progress={}",
                    stellarator.getInputTank().getStack(), produced, stellarator.getProgress());
            MPPLMod.LOGGER.info("[selftest] stellarator tank input={} expected={}",
                    stellarator.getInputTank().getCapacity(), com.mppl.MPPLConfig.STELLARATOR_TANK_CAPACITY.get());
            MPPLMod.LOGGER.info("[selftest] stellarator item slot limits in={} out={}",
                    stellarator.getItemInputSlot().getLimit(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)),
                    stellarator.getItemOutputSlot().getLimit(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)));
            if (!produced.isEmpty()) {
                MPPLMod.LOGGER.info("[selftest] stellarator PASS produced {}", produced);
            } else {
                MPPLMod.LOGGER.warn("[selftest] stellarator FAIL no fragments");
            }
        }
        // 新工厂产物检查
        try {
            if (highEnergyPos != null && testLevel.getBlockEntity(highEnergyPos) instanceof TileEntityLeachingFactory heTile) {
                int total = 0;
                if (heTile.getItemOutputs() != null) {
                    for (var out : heTile.getItemOutputs()) {
                        total += out.getStack().getCount();
                    }
                }
                MPPLMod.LOGGER.info("[selftest] high-energy factory result column1Out={} total={} chemical={} usage={}/t storage={} extraSlot={}",
                        heTile.getItemOutputs() != null && heTile.getItemOutputs().length > 0
                                ? heTile.getItemOutputs()[0].getStack() : "-",
                        total, heTile.inputTank.getStack(), heTile.getEnergyContainer().getEnergyPerTick(),
                        heTile.getEnergyContainer().getMaxEnergy(), heTile.getExtraSlot() != null);
            }
            if (plasmaFactoryPos != null && testLevel.getBlockEntity(plasmaFactoryPos) instanceof TileEntityLeachingFactory pfTile) {
                MPPLMod.LOGGER.info("[selftest] plasma factory result output={} usage={}/t storage={}",
                        pfTile.getOutputTanks().length == 0 ? "-" : pfTile.getOutputTanks()[0].getStack(),
                        pfTile.getEnergyContainer().getEnergyPerTick(), pfTile.getEnergyContainer().getMaxEnergy());
            }
            if (reprocessingPos != null && testLevel.getBlockEntity(reprocessingPos) instanceof TileEntityLeachingFactory rpTile) {
                int total = 0;
                if (rpTile.getItemOutputs() != null) {
                    for (var out : rpTile.getItemOutputs()) {
                        total += out.getStack().getCount();
                    }
                }
                MPPLMod.LOGGER.info("[selftest] reprocessing factory result column1Out={} total={} chemical={} usage={}/t storage={}",
                        rpTile.getItemOutputs() != null && rpTile.getItemOutputs().length > 0
                                ? rpTile.getItemOutputs()[0].getStack() : "-",
                        total, rpTile.inputTank.getStack(), rpTile.getEnergyContainer().getEnergyPerTick(),
                        rpTile.getEnergyContainer().getMaxEnergy());
                MPPLMod.LOGGER.info("[selftest] reprocessing factory debug in0={} progress={} energy={} cache={}",
                        rpTile.getItemInputs()[0].getStack(), rpTile.getProgress(0),
                        rpTile.getEnergyContainer().getEnergy(),
                        com.mppl.recipe.ReprocessingRecipeCache.all().size());
            }
            if (mekeFactoryPos != null && testLevel.getBlockEntity(mekeFactoryPos) instanceof TileEntityLeachingFactory mekeTile) {
                Object sup = mekanism.common.block.attribute.Attribute.get(mekeTile.getBlockHolder().value().defaultBlockState(),
                        mekanism.common.block.attribute.AttributeUpgradeSupport.class);
                boolean stack = false;
                boolean creative = false;
                if (sup != null) {
                    for (var m : sup.getClass().getMethods()) {
                        if (m.getParameterCount() == 0
                                && java.util.Collection.class.isAssignableFrom(m.getReturnType())) {
                            try {
                                if (m.invoke(sup) instanceof java.util.Collection<?> col) {
                                    for (Object o : col) {
                                        String n = String.valueOf(o);
                                        if (n.contains("STACK")) {
                                            stack = true;
                                        }
                                        if (n.contains("CREATIVE")) {
                                            creative = true;
                                        }
                                    }
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
                MPPLMod.LOGGER.info("[selftest] MEKE factory upgrades supported stack={} creative={} tier={}",
                        stack, creative, mekeTile.extractingTier());
            }
            if (stackProbePos != null && testLevel.getBlockEntity(stackProbePos) instanceof TileEntityLeachingFactory stackTile) {
                ChemicalStack output = stackTile.getOutputTanks().length > 0
                        ? stackTile.getOutputTanks()[0].getStack() : ChemicalStack.EMPTY;
                boolean pass = stackProbeSupported && stackProbeInstalled == 8 && stackProbeExpectedOps == 256
                        && output.getAmount() == stackProbeExpectedOutput
                        && stackProbeTooltip.contains("256");
                MPPLMod.LOGGER.info(
                        "[selftest] stack batch {} supported={} installed={} ops={} output={} expected={} tooltip=[{}]",
                        pass ? "PASS" : "FAIL", stackProbeSupported, stackProbeInstalled,
                        stackProbeExpectedOps, output, stackProbeExpectedOutput, stackProbeTooltip);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] new factory check failed: {}", error.toString());
        }

        // #5 红石充能结果
        if (redstonePos != null) {
            if (testLevel.getBlockEntity(redstonePos) instanceof TileEntityLeachingFactory redstoneTile) {
                long energy = redstoneTile.getEnergyContainer().getEnergy();
                ItemStack left = redstoneTile.getEnergySlot().getStack();
                MPPLMod.LOGGER.info("[selftest] redstone result energy={} slot={}", energy, left);
                if (energy == 10_000L && left.isEmpty()) {
                    MPPLMod.LOGGER.info("[selftest] redstone PASS native energy_conversion 10000 FE per dust");
                } else {
                    MPPLMod.LOGGER.warn("[selftest] redstone FAIL energy={} slot={}", energy, left);
                }
            }
        }

        // #6 自动平分结果
        if (sortingPos != null) {
            if (testLevel.getBlockEntity(sortingPos) instanceof TileEntityLeachingFactory sortingTile) {
                StringBuilder distribution = new StringBuilder();
                int sum = 0;
                int firstCount = -1;
                boolean even = true;
                for (var slot : sortingTile.getItemInputs()) {
                    int count = slot.getStack().getCount();
                    distribution.append(count).append('|');
                    sum += count;
                    if (firstCount < 0) {
                        firstCount = count;
                    } else if (count != firstCount) {
                        even = false;
                    }
                }
                MPPLMod.LOGGER.info("[selftest] sorting result distribution={} total={} even={} sorting={}",
                        distribution, sum, even, sortingTile.isSorting());
                if (even && sum == 45 && firstCount > 0) {
                    MPPLMod.LOGGER.info("[selftest] sorting PASS 45 items split evenly over {} columns ({})",
                            sortingTile.getItemInputs().length, firstCount);
                } else {
                    MPPLMod.LOGGER.warn("[selftest] sorting FAIL distribution={} total={}", distribution, sum);
                }
            }
        }

        MPPLMod.LOGGER.info("[selftest] done");
    }

    /**
     * 化学品侧配置自检：默认 LEFT=OUTPUT、其余 5 面 INPUT。
     * 期望「只有 1 个面能抽出等离子体」「只有 5 个面能注入反物质」——
     * 这同时验证了：输出罐可被抽出（旧 bug：抽不出）、输出面不会把反物质也弹出去。
     */
    private static void checkIonizerChemicalSides(BlockPos pos) {
        if (!(testLevel.getBlockEntity(pos) instanceof TileEntityPlasmaIonizer ionizer)) {
            return;
        }
        ChemicalStack plasma = ionizer.getOutputTank().getStack().copyWithAmount(1);
        ChemicalStack antimatter = new ChemicalStack(
                mekanism.common.registries.MekanismChemicals.ANTIMATTER.get(), 1);
        int extractSides = 0;
        int insertSides = 0;
        StringBuilder detail = new StringBuilder();
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            var handler = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(), pos, dir);
            if (handler == null) {
                continue;
            }
            long out = plasma.isEmpty() ? 0L
                    : handler.extractChemical(plasma, Action.SIMULATE).getAmount();
            boolean in = handler.insertChemical(antimatter, Action.SIMULATE).isEmpty();
            if (out > 0) {
                extractSides++;
            }
            if (in) {
                insertSides++;
            }
            detail.append(dir).append("(out=").append(out).append(" in=").append(in ? 1 : 0).append(") ");
        }
        MPPLMod.LOGGER.info("[selftest] ionizer chemical sides extract={} insert={} [{}]",
                extractSides, insertSides, detail.toString().trim());
        if (extractSides == 1 && insertSides == 5) {
            MPPLMod.LOGGER.info("[selftest] ionizer chemical sides PASS only the output face extracts plasma");
        } else {
            MPPLMod.LOGGER.warn("[selftest] ionizer chemical sides FAIL extract={} insert={}",
                    extractSides, insertSides);
        }
    }

    /** 自检结束（含客户端 GUI 窗口）后清理测试方块 */    private static void cleanup() {
        for (BlockPos pos : new BlockPos[]{testPos, ionizerPos, stellaratorPos, highEnergyPos, plasmaFactoryPos, reprocessingPos, mekeFactoryPos, stackProbePos,
                redstonePos, sortingPos, guiTestPos, guiTestPos2, guiTestPos3, guiTestPos4, guiTestPos5,
                guiTestPos6, guiTestPos7}) {
            if (pos != null) {
                testLevel.removeBlock(pos, false);
            }
        }
        testPos = null;
        ionizerPos = null;
        stellaratorPos = null;
        highEnergyPos = null;
        plasmaFactoryPos = null;
        reprocessingPos = null;
        mekeFactoryPos = null;
        stackProbePos = null;
        stackProbeSupported = false;
        stackProbeInstalled = 0;
        stackProbeExpectedOps = 0;
        stackProbeExpectedOutput = 0L;
        stackProbeTooltip = "";
        redstonePos = null;
        sortingPos = null;
        guiTestPos = null;
        guiTestPos2 = null;
        guiTestPos3 = null;
        guiTestPos4 = null;
        guiTestPos5 = null;
        guiTestPos6 = null;
        guiTestPos7 = null;
        MPPLMod.LOGGER.info("[selftest] cleanup");
        // 落盘，避免测试方块残留在测试世界里
        try {
            testLevel.getServer().saveEverything(true, false, true);
            MPPLMod.LOGGER.info("[selftest] world saved");
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] save failed: {}", error.toString());
        }
    }

    /** 在第一个在线玩家旁边放一台基础工厂 + 一台等离子化器，供客户端自动打开 GUI 验证 */
    private static void placeGuiProbe(ServerTickEvent.Post event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.level() != testLevel) {
                continue;
            }
            BlockPos pos = player.blockPosition().offset(2, 0, 0);
            testLevel.setBlockAndUpdate(pos, (MPPLRegistration.MACHINES.containsKey(ExtractingTier.BASIC)
                    ? MPPLRegistration.MACHINES.get(ExtractingTier.BASIC)
                    : MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE)).get().defaultBlockState());
            guiTestPos = pos;
            BlockPos pos2 = player.blockPosition().offset(-2, 0, 0);
            testLevel.setBlockAndUpdate(pos2, MPPLRegistration.PLASMA_IONIZER.get().defaultBlockState());
            guiTestPos2 = pos2;
            BlockPos pos3 = player.blockPosition().offset(0, 0, 2);
            testLevel.setBlockAndUpdate(pos3, MPPLRegistration.STELLARATOR.get().defaultBlockState());
            guiTestPos3 = pos3;
            // 最宽档（19 列）与其他单体机器，用于核对宽界面排版
            BlockPos pos4 = player.blockPosition().offset(3, 0, 0);
            if (MPPLRegistration.MACHINES.containsKey(ExtractingTier.CREATIVE)) {
                testLevel.setBlockAndUpdate(pos4,
                        MPPLRegistration.MACHINES.get(ExtractingTier.CREATIVE).get().defaultBlockState());
                guiTestPos4 = pos4;
            }
            BlockPos pos5 = player.blockPosition().offset(-3, 0, 0);
            testLevel.setBlockAndUpdate(pos5,
                    MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get().defaultBlockState());
            guiTestPos5 = pos5;
            BlockPos pos6 = player.blockPosition().offset(0, 0, -2);
            BlockPos pos7 = player.blockPosition().offset(-2, 0, 2);
            if (MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.STELLARATOR) != null) {
                testLevel.setBlockAndUpdate(pos6, MPPLRegistration.FACTORY_MACHINES
                        .get(com.mppl.content.FactorySeries.STELLARATOR).get(ExtractingTier.BASIC).get().defaultBlockState());
                guiTestPos6 = pos6;
            }
            if (MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.TOKAMAK) != null) {
                testLevel.setBlockAndUpdate(pos7, MPPLRegistration.FACTORY_MACHINES
                        .get(com.mppl.content.FactorySeries.TOKAMAK).get(ExtractingTier.BASIC).get().defaultBlockState());
                guiTestPos7 = pos7;
            }
            MPPLMod.LOGGER.info("[selftest] gui probe placed near {}: factory={} ionizer={} stellarator={} creative={} chamber={} highEnergy={} plasmaFactory={}",
                    player.getName().getString(), pos, pos2, pos3, pos4, pos5, pos6, pos7);
            return;
        }
        MPPLMod.LOGGER.info("[selftest] gui probe skipped: no player online yet");
    }

    /** 机位序号（每 40 tick 换一个机位，客户端每到位截一张 mppl-world-N） */
    private static int cameraShot;
    private static BlockPos mekRefPos;

    /** 把在线玩家依次传送到几个固定机位，客户端 probe 8 每到位截一张图 */
    private static void placeCameraProbe(ServerTickEvent.Post event) {
        if (guiTestPos == null) {
            MPPLMod.LOGGER.warn("[selftest] camera probe skipped: guiTestPos 未记录");
            return;
        }
        // 对照：Mek 原版基础熔炼工厂
        if (mekRefPos == null) {
            BlockPos mekPos = guiTestPos.offset(0, 0, 3);
            var mekBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "basic_smelting_factory"));
            if (mekBlock != null && mekBlock != net.minecraft.world.level.block.Blocks.AIR) {
                testLevel.setBlockAndUpdate(mekPos, mekBlock.defaultBlockState());
                mekRefPos = mekPos.immutable();
                MPPLMod.LOGGER.info("[selftest] camera probe placed Mek reference factory at {}", mekPos);
            }
        }
        if (mekRefPos == null) {
            return;
        }
        int slot = cameraShot % 2;
        BlockPos base = (slot == 1) ? mekRefPos : (guiTestPos6 != null ? guiTestPos6 : guiTestPos);
        boolean overhead = true;
        double cx = base.getX() + 0.5 + (overhead ? 1.2 : 2.2);
        double cy = base.getY() + (overhead ? 2.6 : 1.1);
        double cz = base.getZ() + 0.5 + (overhead ? 1.6 : 2.2);
        double dx = (base.getX() + 0.5) - cx;
        double dy = (base.getY() + (overhead ? 0.85 : 0.5)) - cy;
        double dz = (base.getZ() + 0.5) - cz;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float) (-(net.minecraft.util.Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            if (player.level() != testLevel) {
                continue;
            }
            player.teleportTo(testLevel, cx, cy, cz, yaw, pitch);
            MPPLMod.LOGGER.info("[selftest] camera shot slot={} [{}] {} {}",
                    slot, base.equals(guiTestPos) ? "ours" : "mek", String.format("%.2f,%.2f,%.2f", cx, cy, cz),
                    overhead ? "overhead" : "front");
            cameraShot++;
            return;
        }
    }}
