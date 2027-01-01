package com.mppl;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.item.IntegratedModuleItem;
import com.mppl.content.module.IntegratedModuleKind;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedModuleStage;
import com.mppl.content.module.IntegratedModuleTier;
import com.mppl.content.module.IntegratedModules;
import com.mppl.content.module.IntegratedSpeedProfile;
import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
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
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe;
import mekanism.api.recipes.basic.BasicEnrichingRecipe;
import mekanism.api.recipes.basic.BasicInjectingRecipe;
import mekanism.api.recipes.basic.BasicPurifyingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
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
    private static final int CLEANUP_AT_TICK = 1700;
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
    private static BlockPos asyncPos;
    private static BlockPos asyncSpeedPos;
    private static int asyncSpeedCopies = -1;
    private static long asyncSpeedExpectedOutput = -1L;
    private static long asyncSpeedObservedCopies = -1L;
    private static BlockPos guiTestPos8;

    // ---- 1.2.0 new-feature probes ----
    private static BlockPos grinderPos;
    private static BlockPos grindingFactoryPos;
    private static BlockPos extraTankProbePos;
    private static BlockPos largeAsyncPos;
    private static BlockPos largeSpeedPos;
    private static long largeSpeedCopies = -1L;
    private static long largeSpeedExpectedOutput = -1L;
    private static BlockPos integratedPos;
    private static int integratedExpected = -1;
    private static int integratedRoute = -1;
    private static int grinderExpected = -1;
    private static int grindingFactoryExpected = -1;
    private static int extraTankProbeTank = -1;
    private static long extraTankProbeExpected = -1L;
    private static BlockPos guiTestPos9;
    private static BlockPos guiTestPos10;
    private static BlockPos guiTestPos11;
    private static BlockPos guiTestPos12;
    private static boolean asyncSawIntermediate;
    private static int asyncMaxRunningWorkers;
    private static int testTicks;
    /** 服务器数据包重载后下一 tick 重建异步计划缓存（/reload 也包含 KubeJS 配方变化）。 */
    private static net.minecraft.server.MinecraftServer serverInstance;
    private static final java.util.concurrent.atomic.AtomicBoolean ASYNC_RELOAD_PENDING =
            new java.util.concurrent.atomic.AtomicBoolean();
    /** 服务端 /reload（或 KubeJS 数据包重载）递增；机器据此清目标并保留化学品。 */
    private static long asyncReloadGeneration;

    @SubscribeEvent
    public static void onAddReloadListener(net.neoforged.neoforge.event.AddReloadListenerEvent event) {
        ASYNC_RELOAD_PENDING.set(true);
    }

    private MPPLCommonEvents() {
    }

    /**
     * 容器同步在客户端会通过 IChemicalTank#setStack / setStackUnchecked 回写。
     * DisplayTanks 只是拒绝外部 insert/extract 的只读能力，不能把这两个同步回写也吞掉，
     * 否则 Jade（服务端数据）能看到内部罐，而 GUI（客户端真实内部罐）永远是空的。
     */
    private static void probeDisplayTankProxy() {
        try {
            Chemical oxygen = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                    ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen"));
            if (oxygen == null) {
                MPPLMod.LOGGER.warn("[selftest] display tank proxy SKIP oxygen missing");
                return;
            }
            var tank = mekanism.api.chemical.BasicChemicalTank.createAllValid(1000L, () -> {
            });
            var view = new com.mppl.content.tile.DisplayTanks.Chemical(tank);
            view.setStack(new ChemicalStack(oxygen, 650L));
            boolean set = tank.getStack().getAmount() == 650L;
            view.setStackUnchecked(new ChemicalStack(oxygen, 321L));
            boolean unchecked = tank.getStack().getAmount() == 321L;
            var remainder = view.insert(new ChemicalStack(oxygen, 100L), Action.EXECUTE, AutomationType.INTERNAL);
            boolean readOnly = view.extract(10L, Action.EXECUTE, AutomationType.INTERNAL).isEmpty()
                    && remainder.getAmount() == 100L;
            MPPLMod.LOGGER.info("[selftest] display tank proxy setStack={} setStackUnchecked={} externalReadOnly={}",
                    set, unchecked, readOnly);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] display tank proxy failed: {}", error.toString());
        }
    }

    /** 1.3.0 集成矿物处理系统：验证五条入口路线都能从当前配方管理器解析出完整计划。 */
    private static void logIntegratedOrePlanSelftest(net.minecraft.world.item.crafting.RecipeManager manager) {
        ItemStack copperOre = new ItemStack(net.minecraft.world.item.Items.COPPER_ORE);
        for (int start : new int[]{1, 4, 5, 8, 9}) {
            try {
                com.mppl.recipe.integrated.IntegratedOrePlan.Plan plan =
                        com.mppl.recipe.integrated.IntegratedOrePlan.build(manager, start, copperOre);
                if (plan == null) {
                    MPPLMod.LOGGER.warn("[selftest] integrated plan route {}-10 FAIL unresolved", start);
                    continue;
                }
                com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan last = plan.stage(10);
                String finalOutput = last == null || last.itemOutput().isEmpty() ? "none"
                        : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(last.itemOutput().getItem())
                        + " x" + last.itemOutput().getCount();
                StringBuilder detail = new StringBuilder();
                for (int stage = start; stage <= 10; stage++) {
                    var sp = plan.stage(stage);
                    if (sp == null) {
                        detail.append("s").append(stage).append("=MISSING ");
                        continue;
                    }
                    detail.append("s").append(stage).append('[');
                    if (!sp.itemInput().isEmpty()) {
                        detail.append("i:").append(net.minecraft.core.registries.BuiltInRegistries.ITEM
                                .getKey(sp.itemInput().getItem()).getPath()).append('x').append(sp.itemInputAmount());
                    }
                    if (!sp.chemicalInput().isEmpty()) {
                        detail.append(",c:").append(mekanism.api.MekanismAPI.CHEMICAL_REGISTRY
                                .getKey(sp.chemicalInput().getChemical()).getPath()).append('x')
                                .append(sp.chemicalInputAmount());
                    }
                    if (!sp.fluidInput().isEmpty()) {
                        detail.append(",f:").append(net.minecraft.core.registries.BuiltInRegistries.FLUID
                                .getKey(sp.fluidInput().getFluid()).getPath()).append('x').append(sp.fluidInputAmount());
                    }
                    detail.append(";o:");
                    if (!sp.itemOutput().isEmpty()) {
                        detail.append(net.minecraft.core.registries.BuiltInRegistries.ITEM
                                .getKey(sp.itemOutput().getItem()).getPath()).append('x').append(sp.itemOutput().getCount());
                    } else if (!sp.chemicalOutput().isEmpty()) {
                        detail.append("chem:").append(mekanism.api.MekanismAPI.CHEMICAL_REGISTRY
                                .getKey(sp.chemicalOutput().getChemical()).getPath()).append('x')
                                .append(sp.chemicalOutput().getAmount());
                    } else {
                        detail.append("none");
                    }
                    detail.append(";t:").append(sp.baseTicks()).append("] ");
                }
                MPPLMod.LOGGER.info("[selftest] integrated plan route {}-10 stages={} final={} detail=[{}]",
                        start, plan.stages().size(), finalOutput, detail.toString().trim());
                if (start == 1) {
                    var wash = plan.stage(6);
                    MPPLMod.LOGGER.info("[selftest] integrated stage6 wash baseTicks={} expected=1 PASS={}",
                            wash == null ? -1 : wash.baseTicks(), wash != null && wash.baseTicks() == 1);
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] integrated plan route {}-10 failed: {}", start, error.toString());
            }
        }
    }

    /** 1.3.0 集成机探针：放在出生点上方，避免依赖 bounding/地面；启动后给模块、矿石、化学品、水和能量。 */
    private static void placeIntegratedProbe() {
        integratedExpected = -1;
        integratedRoute = -1;
        integratedPos = testLevel.getSharedSpawnPos().offset(-20, 12, 6);
        var integratedState = MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get().defaultBlockState();
        testLevel.setBlockAndUpdate(integratedPos, integratedState);
        // 与玩家放置一致，生成 29 个 bounding block，供端口/能力探针使用。
        integratedState.getBlock().setPlacedBy(testLevel, integratedPos, integratedState, null, ItemStack.EMPTY);
        if (!(testLevel.getBlockEntity(integratedPos) instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
            MPPLMod.LOGGER.warn("[selftest] integrated machine block entity missing at {}", integratedPos);
            return;
        }

        try {
            verifyIntegratedModuleAcceptance(tile);
            verifyIntegratedModuleNameColors();
            verifyModuleRecipesAndNuggets();
            tile.getComponent().addUpgrades(mekanism.api.Upgrade.SPEED, 8);
            tile.recalculateUpgrades(mekanism.api.Upgrade.SPEED);
            mekanism.api.Upgrade stack = com.mppl.content.MekTierCompat.stackUpgrade();
            boolean fast = stack != null && tile.getComponent().supports(stack);
            if (fast) {
                tile.getComponent().addUpgrades(stack, 8);
                tile.recalculateUpgrades(stack);
            }
            boolean chemicalUpgrade = tile.getComponent().supports(mekanism.api.Upgrade.CHEMICAL);
            if (chemicalUpgrade) {
                tile.getComponent().addUpgrades(mekanism.api.Upgrade.CHEMICAL,
                        mekanism.api.Upgrade.CHEMICAL.getMax());
                tile.recalculateUpgrades(mekanism.api.Upgrade.CHEMICAL);
            }
            long integratedChemicalUsage1000 = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(
                    tile, 1000L);
            probeIntegratedWashingSpeed(tile);

            int route;
            int expected;
            if (fast) {
                route = 5;
                expected = 5;
                insertIntegratedModule(tile, 5, "chemical_dissolution_chamber_module");
                insertIntegratedModule(tile, 6, "chemical_washer_module");
                insertIntegratedModule(tile, 7, "chemical_crystallizer_module");
                insertIntegratedModule(tile, 8, "chemical_injection_chamber_module");
                insertIntegratedModule(tile, 9, "purification_chamber_module");
                insertIntegratedModule(tile, 10, "crusher_module");
                fillIntegratedChemical(tile, 3, "mekanism", "sulfuric_acid");
                fillIntegratedChemical(tile, 4, "mekanism", "hydrogen_chloride");
                fillIntegratedChemical(tile, 5, "mekanism", "oxygen");
                fillIntegratedWater(tile);
            } else {
                route = 9;
                expected = 3;
                insertIntegratedModule(tile, 9, "purification_chamber_module");
                insertIntegratedModule(tile, 10, "crusher_module");
                fillIntegratedChemical(tile, 4, "mekanism", "hydrogen_chloride");
                fillIntegratedChemical(tile, 5, "mekanism", "oxygen");
            }
            integratedRoute = route;
            integratedExpected = expected;

            var remainder = tile.getOreInputSlot().insertItem(new ItemStack(net.minecraft.world.item.Items.COPPER_ORE),
                    mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            tile.getEnergyContainer().setEnergy(tile.getEnergyContainer().getMaxEnergy());
            MPPLMod.LOGGER.info("[selftest] integrated machine seeded at {} route={} expected={} fastStack={} chemicalUpgrade={} chemicalUsage1000={} oreRemainder={}",
                    integratedPos, route, expected, fast, chemicalUpgrade, integratedChemicalUsage1000,
                    remainder.getCount());
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated machine seed failed: {}", error.toString());
        }
    }

    /**
     * 模块回归（2026-12-28 后）：4 反质子 + 9 原型 + 1 通用单机 + 17 等级通用（按来源模组门控）；
     * 通用模块适用于阶段 1、3–10，绝不适用于阶段 2。模块规格的 processes × 数量由本方法验证；
     * 一体机实际基础并行另按全局最低模块数量 N_min 计算。
     */
    private static void verifyIntegratedModuleAcceptance(
            com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
        try {
            var moduleSlots = tile.getModuleSlots();
            if (moduleSlots == null) {
                MPPLMod.LOGGER.warn("[selftest] integrated module check: module slots missing");
                return;
            }
            boolean pass = true;
            int total = 0;
            int accepted = 0;
            int parallelOk = 0;
            int maxStackOk = 0;
            int unplaceableOk = 0;
            int universalTiered = 0;
            int universalSingle = 0;
            int singleCount = 0;
            int antiprotonCount = 0;
            boolean profilesOk = true;
            boolean colorsOk = true;
            boolean appliesOk = true;

            boolean emLoaded = net.neoforged.fml.ModList.get().isLoaded("evolvedmekanism");
            boolean mekeLoaded = net.neoforged.fml.ModList.get().isLoaded("mekanism_extras");
            boolean emeLoaded = net.neoforged.fml.ModList.get().isLoaded("emextras");
            int expectedTiers = 0;
            for (IntegratedModuleTier tier : IntegratedModuleTier.values()) {
                if (tier.isAvailable()) {
                    expectedTiers++;
                }
            }
            int expectedTotal = 4 + 9 + 1 + expectedTiers;

            for (IntegratedModuleSpec spec : IntegratedModules.all()) {
                var itemEntry = MPPLRegistration.MODULE_ITEMS.get(spec.id());
                if (!spec.isAvailable()) {
                    if (itemEntry != null) {
                        pass = false;
                    }
                    continue;
                }
                total++;
                switch (spec.kind()) {
                    case UNIVERSAL -> {
                        if (spec.tier() == null) {
                            universalSingle++;
                        } else {
                            universalTiered++;
                        }
                    }
                    case SINGLE -> singleCount++;
                    case ANTIPROTON -> antiprotonCount++;
                }
                if (itemEntry == null) {
                    pass = false;
                    continue;
                }
                Item moduleItem = itemEntry.get();
                ItemStack stack = new ItemStack(moduleItem, 4);
                if (stack.getMaxStackSize() == IntegratedModuleSpec.MAX_STACK) {
                    maxStackOk++;
                }
                if (!(moduleItem instanceof net.minecraft.world.item.BlockItem)) {
                    unplaceableOk++;
                }
                long expected = Math.min(Integer.MAX_VALUE, (long) spec.processes() * 4L);
                boolean applies = true;
                boolean stageAccepted = true;
                boolean parallelMatches = true;
                if (spec.kind() == IntegratedModuleKind.UNIVERSAL) {
                    for (int stage = 1; stage <= 10; stage++) {
                        boolean shouldApply = stage != 2;
                        if (spec.appliesTo(stage) != shouldApply) {
                            applies = false;
                        }
                        if (shouldApply) {
                            if (!moduleSlots[stage - 1].insertItem(stack, Action.SIMULATE,
                                    AutomationType.MANUAL).isEmpty()) {
                                stageAccepted = false;
                            }
                            if (com.mppl.content.tile.TileEntityIntegratedOreProcessor
                                    .baseParallelForModule(stage, stack) != (int) expected) {
                                parallelMatches = false;
                            }
                        }
                    }
                    if (spec.appliesTo(2)) {
                        applies = false;
                    }
                } else {
                    int stage = spec.stageNumber();
                    for (int tested = 1; tested <= 10; tested++) {
                        boolean shouldApply = tested == stage;
                        if (spec.appliesTo(tested) != shouldApply) {
                            applies = false;
                        }
                    }
                    if (!spec.appliesTo(stage)
                            || !moduleSlots[stage - 1].insertItem(stack, Action.SIMULATE,
                                    AutomationType.MANUAL).isEmpty()) {
                        stageAccepted = false;
                    }
                    if (com.mppl.content.tile.TileEntityIntegratedOreProcessor
                            .baseParallelForModule(stage, stack) != (int) expected) {
                        parallelMatches = false;
                    }
                }
                if (applies && stageAccepted) {
                    accepted++;
                } else {
                    pass = false;
                }
                if (parallelMatches) {
                    parallelOk++;
                } else {
                    pass = false;
                }
                if (!applies) {
                    appliesOk = false;
                }

                boolean profileOk;
                if (spec.kind() == IntegratedModuleKind.UNIVERSAL) {
                    profileOk = spec.speedProfile() == IntegratedSpeedProfile.ADAPTIVE
                            && spec.speedProfile().resolveForStage(6) == IntegratedSpeedProfile.WASHING_2N
                            && spec.speedProfile().resolveForStage(1) == IntegratedSpeedProfile.GENERIC;
                } else if (spec.kind() == IntegratedModuleKind.SINGLE) {
                    IntegratedSpeedProfile expectedProfile = spec.stage() == IntegratedModuleStage.WASHING
                            ? IntegratedSpeedProfile.WASHING_2N : IntegratedSpeedProfile.GENERIC;
                    profileOk = spec.speedProfile() == expectedProfile;
                } else {
                    profileOk = spec.speedProfile() == IntegratedSpeedProfile.GENERIC;
                }
                if (!profileOk) {
                    profilesOk = false;
                }
                boolean shouldHaveColor = spec.tier() != null;
                if ((spec.nameColor() != null) != shouldHaveColor) {
                    colorsOk = false;
                }
            }

            boolean registered = MPPLRegistration.MODULE_ITEMS.size() == total;
            int stage2Levels = 0;
            boolean stage2Ok = true;
            int[] stage2Processes = {1, 4, 16, 64};
            for (int level = 1; level <= 4; level++) {
                IntegratedModuleSpec spec = IntegratedModules.byId(
                        "antiproton_synthesis_module_" + level);
                if (spec != null && spec.stageNumber() == 2
                        && spec.kind() == IntegratedModuleKind.ANTIPROTON
                        && spec.processes() == stage2Processes[level - 1]) {
                    stage2Levels++;
                } else {
                    stage2Ok = false;
                }
            }

            // 模块槽固定 64；同一个非空槽不能再混入另一等级的同类模块。
            Item basicUniversal = MPPLRegistration.MODULE_ITEMS.get("basic_universal_module").get();
            Item advancedUniversal = MPPLRegistration.MODULE_ITEMS.get("advanced_universal_module").get();
            var slot4 = moduleSlots[3];
            boolean slotLimit64 = slot4 != null
                    && slot4.getLimit(new ItemStack(basicUniversal)) == IntegratedModuleSpec.MAX_STACK;
            boolean accept64 = false;
            boolean noMix = false;
            ItemStack slot4Original = slot4 == null ? ItemStack.EMPTY : slot4.getStack().copy();
            try {
                if (slot4 != null) {
                    slot4.setStack(ItemStack.EMPTY);
                    accept64 = slot4.insertItem(new ItemStack(basicUniversal, 64),
                            Action.SIMULATE, AutomationType.MANUAL).isEmpty();
                    slot4.setStack(new ItemStack(basicUniversal, 1));
                    noMix = slot4.insertItem(new ItemStack(advancedUniversal, 4),
                            Action.SIMULATE, AutomationType.MANUAL).getCount() == 4;
                }
            } finally {
                if (slot4 != null) {
                    slot4.setStack(slot4Original);
                }
            }

            // 旧工厂/单机/反质子方块全部退出模块槽：它们都是普通 BlockItem，必须被拒绝。
            List<ItemStack> legacyBlocks = new ArrayList<>();
            List<Integer> legacyStages = new ArrayList<>();
            legacyBlocks.add(new ItemStack(MekanismBlocks.CHEMICAL_WASHER.get()));
            legacyStages.add(6);
            legacyBlocks.add(new ItemStack(MekanismBlocks.ANTIPROTONIC_NUCLEOSYNTHESIZER.get()));
            legacyStages.add(2);
            legacyBlocks.add(new ItemStack(MPPLRegistration.PLASMA_IONIZER.get()));
            legacyStages.add(1);
            legacyBlocks.add(new ItemStack(MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get()));
            legacyStages.add(4);
            var basicWashingFactory = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                    ResourceLocation.fromNamespaceAndPath("mekmm", "basic_washing_factory"));
            if (basicWashingFactory.isPresent()) {
                legacyBlocks.add(new ItemStack(basicWashingFactory.get()));
                legacyStages.add(6);
            }
            int legacyRejected = 0;
            for (int i = 0; i < legacyBlocks.size(); i++) {
                int stage = legacyStages.get(i);
                ItemStack legacy = legacyBlocks.get(i);
                if (!moduleSlots[stage - 1].insertItem(legacy, Action.SIMULATE,
                        AutomationType.MANUAL).isEmpty()) {
                    legacyRejected++;
                }
            }

            pass &= total == expectedTotal && accepted == expectedTotal
                    && parallelOk == expectedTotal
                    && maxStackOk == total && unplaceableOk == total
                    && profilesOk && colorsOk && appliesOk && registered
                    && universalTiered == expectedTiers && universalSingle == 1
                    && singleCount == 9 && antiprotonCount == 4
                    && stage2Ok && stage2Levels == 4
                    && slotLimit64 && accept64 && noMix
                    && legacyRejected == legacyBlocks.size();
            MPPLMod.LOGGER.info(
                    "[selftest] integrated module acceptance PASS={} modules={}/{} universalTiered={}/{} universalSingle={} prototypes={} antiproton={} accepted={}/{} parallel4x={}/{} em={} meke={} eme={} maxStack={} unplaceable={} profiles={} colors={} applies={} registered={} stage2={}/4 slotLimit={} accept64={} noMix={} legacyRejected={}/{}",
                    pass, total, expectedTotal, universalTiered, expectedTiers, universalSingle,
                    singleCount, antiprotonCount, accepted, expectedTotal, parallelOk,
                    expectedTotal, emLoaded, mekeLoaded, emeLoaded, maxStackOk, unplaceableOk,
                    profilesOk, colorsOk, appliesOk, registered, stage2Levels, slotLimit64, accept64,
                    noMix, legacyRejected, legacyBlocks.size());
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated module acceptance failed: {}", error.toString());
        }
    }

    /**
     * 动态名称颜色回归：把模块物品名与同等级工厂物品名逐项对比。
     * EME 四级与 MEKE 的 COSMIC / INFINITE 应和工厂方块使用同一套实时颜色。
     */
    private static void verifyIntegratedModuleNameColors() {
        try {
            ExtractingTier[] dynamicTiers = {ExtractingTier.COSMIC, ExtractingTier.INFINITE,
                    ExtractingTier.ABSOLUTE_OVERCLOCKED, ExtractingTier.SUPREME_QUANTUM,
                    ExtractingTier.COSMIC_DENSE, ExtractingTier.INFINITE_MULTIVERSAL};
            int checked = 0;
            int matched = 0;
            StringBuilder detail = new StringBuilder();
            for (ExtractingTier tier : dynamicTiers) {
                var factoryItem = MPPLRegistration.MACHINE_ITEMS.get(tier);
                var moduleItem = MPPLRegistration.MODULE_ITEMS.get(tier.id() + "_universal_module");
                if (factoryItem == null || moduleItem == null) {
                    detail.append(tier.id()).append("=skip ");
                    continue;
                }
                boolean ok = false;
                for (int attempt = 0; attempt < 3 && !ok; attempt++) {
                    var factoryColor = new ItemStack(factoryItem.get()).getHoverName().getStyle().getColor();
                    var moduleColor = new ItemStack(moduleItem.get()).getHoverName().getStyle().getColor();
                    ok = factoryColor != null && moduleColor != null
                            && factoryColor.getValue() == moduleColor.getValue();
                }
                checked++;
                if (ok) {
                    matched++;
                }
                detail.append(tier.id()).append('=').append(ok).append(' ');
            }
            MPPLMod.LOGGER.info(
                    "[selftest] integrated module name colors PASS={} checked={} matched={} detail=[{}]",
                    matched == checked, checked, matched, detail.toString().trim());
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated module name colors failed: {}", error.toString());
        }
    }

    /**
     * 模块配方与粒资源回归：按已加载的可选模组计算模块 a/b 应有数量，
     * 并检查粒物品/标签/六条无序转换配方存在。
     */
    private static void verifyModuleRecipesAndNuggets() {
        try {
            if (testLevel == null) {
                MPPLMod.LOGGER.warn("[selftest] module recipes check skipped: no test level");
                return;
            }
            var manager = testLevel.getRecipeManager();
            boolean em = net.neoforged.fml.ModList.get().isLoaded("evolvedmekanism");
            boolean meke = net.neoforged.fml.ModList.get().isLoaded("mekanism_extras");
            boolean eme = net.neoforged.fml.ModList.get().isLoaded("emextras") && meke && em;
            int tiers = 4 + (em ? 5 : 0) + (meke ? 4 : 0) + (eme ? 4 : 0);
            int expectedA = 13;
            int expectedConvert = 1;
            int expectedGeneral = tiers;
            int expectedInstaller = tiers;
            long countA = manager.getRecipeIds().filter(id ->
                    MPPLRegistration.MODID.equals(id.getNamespace())
                            && id.getPath().startsWith("module/a/")).count();
            long countConvert = manager.getRecipeIds().filter(id ->
                    MPPLRegistration.MODID.equals(id.getNamespace())
                            && id.getPath().equals("module/universal/convert")).count();
            long countGeneral = manager.getRecipeIds().filter(id ->
                    MPPLRegistration.MODID.equals(id.getNamespace())
                            && id.getPath().startsWith("module/universal/general/")).count();
            long countInstaller = manager.getRecipeIds().filter(id ->
                    MPPLRegistration.MODID.equals(id.getNamespace())
                            && id.getPath().startsWith("module/universal/installer/")).count();
            boolean baseRecipes = present(manager, "module/a/chemical_washer_module")
                    && present(manager, "module/a/antiproton_synthesis_module_4")
                    && present(manager, "module/universal/convert")
                    && present(manager, "module/universal/general/basic_universal_module")
                    && present(manager, "module/universal/installer/basic_universal_module");
            boolean emRecipes = !em
                    || (present(manager, "module/universal/general/overclocked_universal_module")
                    && present(manager, "module/universal/installer/overclocked_universal_module"));
            boolean mekeRecipes = !meke
                    || (present(manager, "module/universal/general/absolute_universal_module")
                    && present(manager, "module/universal/installer/absolute_universal_module"));
            boolean emeRecipes = !eme
                    || (present(manager, "module/universal/general/absolute_overclocked_universal_module")
                    && present(manager, "module/universal/installer/absolute_overclocked_universal_module"));

            boolean tungstenNugget = MPPLRegistration.TUNGSTEN_NUGGET != null;
            boolean cargoNugget = MPPLRegistration.COBALT_NUGGET != null
                    && MPPLRegistration.TUNGSTEN_STEEL_NUGGET != null;
            var parentTag = net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "nuggets"));
            var cobaltTag = net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "nuggets/cobalt"));
            var tungstenTag = net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "nuggets/tungsten"));
            var steelTag = net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "nuggets/tungstensteel"));
            boolean tags = cargoNugget
                    && new ItemStack(MPPLRegistration.COBALT_NUGGET.get()).is(parentTag)
                    && new ItemStack(MPPLRegistration.COBALT_NUGGET.get()).is(cobaltTag)
                    && new ItemStack(MPPLRegistration.TUNGSTEN_STEEL_NUGGET.get()).is(parentTag)
                    && new ItemStack(MPPLRegistration.TUNGSTEN_STEEL_NUGGET.get()).is(steelTag)
                    && (!tungstenNugget
                    || (new ItemStack(MPPLRegistration.TUNGSTEN_NUGGET.get()).is(parentTag)
                    && new ItemStack(MPPLRegistration.TUNGSTEN_NUGGET.get()).is(tungstenTag)));
            boolean nuggetRecipes = present(manager, "cobalt_ingot_from_nuggets")
                    && present(manager, "cobalt_nugget_from_ingot")
                    && present(manager, "tungstensteel_ingot_from_nuggets")
                    && present(manager, "tungstensteel_nugget_from_ingot")
                    && (!tungstenNugget
                    || (present(manager, "tungsten_ingot_from_nuggets")
                    && present(manager, "tungsten_nugget_from_ingot")));
            boolean pass = countA == expectedA && countConvert == expectedConvert
                    && countGeneral == expectedGeneral && countInstaller == expectedInstaller
                    && baseRecipes && emRecipes && mekeRecipes && emeRecipes
                    && tungstenNugget && cargoNugget && tags && nuggetRecipes;
            MPPLMod.LOGGER.info(
                    "[selftest] module recipes and nuggets PASS={} a={}/{} convert={}/{} general={}/{} installer={}/{} em={} meke={} eme={} baseRecipes={} nuggetItems={} tags={} nuggetRecipes={}",
                    pass, countA, expectedA, countConvert, expectedConvert, countGeneral,
                    expectedGeneral, countInstaller, expectedInstaller, em, meke, eme, baseRecipes,
                    tungstenNugget && cargoNugget, tags, nuggetRecipes);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] module recipes and nuggets failed: {}", error.toString());
        }
    }

    private static boolean present(
            net.minecraft.world.item.crafting.RecipeManager manager, String path) {
        return manager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, path)).isPresent();
    }

    /**
     * 阶段 6 洗涤速度回归：固定 requiredTicks=1，每 tick 操作数 = 模块 processes × 堆叠升级 × 2^速度升级，
     * 并继续受脏浆液/水/纯净浆液罐容量限制。用当前已安装的速度/堆叠/化学品升级实测。
     */
    private static void probeIntegratedWashingSpeed(
            com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
        try {
            var plan = com.mppl.recipe.integrated.IntegratedOrePlan.build(
                    testLevel.getRecipeManager(), 5, new ItemStack(net.minecraft.world.item.Items.COPPER_ORE));
            var stage6 = plan == null ? null : plan.stage(6);
            var slot = tile.getModuleSlots() == null ? null : tile.getModuleSlots()[5];
            var dirty = tile.getDirtySlurryTank();
            var clean = tile.getCleanSlurryTank();
            var water = tile.getExternalFluidTank(1);
            if (stage6 == null || slot == null || dirty == null || clean == null || water == null) {
                MPPLMod.LOGGER.warn("[selftest] integrated washing speed probe SKIP plan/module/tank missing");
                return;
            }
            ItemStack savedModule = slot.getStack().copy();
            ChemicalStack savedDirty = dirty.getStack().copy();
            ChemicalStack savedClean = clean.getStack().copy();
            FluidStack savedWater = water.getFluid().copy();

            int speedLevel = Math.max(0, tile.getComponent().getUpgrades(mekanism.api.Upgrade.SPEED));
            long speedFactor = speedLevel >= 31 ? Integer.MAX_VALUE : 1L << speedLevel;
            long stackFactor = 1L;
            mekanism.api.Upgrade stackUpgrade = com.mppl.content.MekTierCompat.stackUpgrade();
            if (stackUpgrade != null && tile.getComponent().supports(stackUpgrade)) {
                int level = Math.max(0, tile.getComponent().getUpgrades(stackUpgrade));
                stackFactor = level >= 30 ? 1_000_000_000L : 1L << level;
            }

            boolean pass = true;
            StringBuilder detail = new StringBuilder();
            try {
                dirty.setStackUnchecked(stage6.chemicalInput().copyWithAmount(dirty.getCapacity()));
                clean.setStackUnchecked(ChemicalStack.EMPTY);
                water.setStack(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,
                        water.getCapacity()));
                for (String id : new String[]{"chemical_washer_module",
                        "infinite_multiversal_universal_module"}) {
                    var entry = MPPLRegistration.MODULE_ITEMS.get(id);
                    if (entry == null) {
                        // Optional source-mod tier may be intentionally absent; the base
                        // single-module profile still covers the washing speed formula.
                        continue;
                    }
                    slot.setStack(new ItemStack(entry.get()));
                    IntegratedModuleSpec spec = entry.get().spec();
                    int expected = expectedWashingBatch(tile, stage6, stackFactor, speedFactor);
                    int batch = invokeIntegratedChooseBatch(tile, 6, stage6);
                    int ticks = invokeIntegratedRequiredTicks(tile, stage6);
                    boolean ok = batch == expected && ticks == 1;
                    pass &= ok;
                    detail.append(id).append("(p=").append(spec.processes())
                            .append(",batch=").append(batch).append(",expected=").append(expected)
                            .append(",ticks=").append(ticks).append(",ok=").append(ok).append(") ");
                }
            } finally {
                slot.setStack(savedModule);
                dirty.setStackUnchecked(savedDirty);
                clean.setStackUnchecked(savedClean);
                water.setStack(savedWater);
            }
            MPPLMod.LOGGER.info(
                    "[selftest] integrated washing speed PASS={} speedLevel={} speedFactor={} stackFactor={} detail=[{}]",
                    pass, speedLevel, speedFactor, stackFactor, detail.toString().trim());
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated washing speed probe failed: {}", error.toString());
        }
    }

    private static int expectedWashingBatch(
            com.mppl.content.tile.TileEntityIntegratedOreProcessor tile,
            com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan stage6,
            long stackFactor, long speedFactor) {
        // 阶段 6 属于非阶段 2：实际基础并行取全局 N_min，不再使用当前模块的 processes。
        // 逻辑线程数 L=P_min×N_min 只会放大外部水消耗和最终产物，内部污浊/纯净浆液按原量。
        long parallel = (long) Math.max(1, tile.getMinimumModuleCount())
                * Math.max(1L, stackFactor);
        if (speedFactor > 0L && parallel > Long.MAX_VALUE / speedFactor) {
            parallel = Long.MAX_VALUE;
        } else {
            parallel *= Math.max(1L, speedFactor);
        }
        long chemicalNeed = Math.max(1L, stage6.chemicalInputAmount());
        long dirtyLimit = tile.getDirtySlurryTank().getStack().getAmount() / chemicalNeed;
        long logicalThreads = Math.max(1L, tile.getLogicalThreadCount());
        long waterNeed = Math.max(1L, stage6.fluidInputAmount()) * logicalThreads;
        long waterLimit = tile.getExternalFluidTank(1).getFluidAmount() / waterNeed;
        long cleanLimit = Long.MAX_VALUE;
        if (!stage6.chemicalOutput().isEmpty()) {
            long remaining = tile.getCleanSlurryTank().getCapacity()
                    - tile.getCleanSlurryTank().getStack().getAmount();
            cleanLimit = remaining / Math.max(1L, stage6.chemicalOutput().getAmount());
        }
        long expected = Math.min(Math.min(parallel, dirtyLimit), Math.min(waterLimit, cleanLimit));
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, expected));
    }

    private static int invokeIntegratedChooseBatch(
            com.mppl.content.tile.TileEntityIntegratedOreProcessor tile, int stage,
            com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan stagePlan)
            throws ReflectiveOperationException {
        var method = com.mppl.content.tile.TileEntityIntegratedOreProcessor.class
                .getDeclaredMethod("chooseBatch", int.class,
                        com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan.class);
        method.setAccessible(true);
        return (Integer) method.invoke(tile, stage, stagePlan);
    }

    private static int invokeIntegratedRequiredTicks(
            com.mppl.content.tile.TileEntityIntegratedOreProcessor tile,
            com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan stagePlan)
            throws ReflectiveOperationException {
        var method = com.mppl.content.tile.TileEntityIntegratedOreProcessor.class
                .getDeclaredMethod("requiredTicks",
                        com.mppl.recipe.integrated.IntegratedOrePlan.StagePlan.class);
        method.setAccessible(true);
        return (Integer) method.invoke(tile, stagePlan);
    }

    private static void insertIntegratedModule(com.mppl.content.tile.TileEntityIntegratedOreProcessor tile,
                                               int stage, String moduleId) {
        var slot = tile.getModuleSlots()[stage - 1];
        var module = MPPLRegistration.MODULE_ITEMS.get(moduleId);
        if (slot == null || module == null) {
            MPPLMod.LOGGER.warn("[selftest] integrated module slot/entry {} missing", moduleId);
            return;
        }
        var remainder = slot.insertItem(new ItemStack(module.get()), mekanism.api.Action.EXECUTE,
                mekanism.api.AutomationType.MANUAL);
        if (!remainder.isEmpty()) {
            MPPLMod.LOGGER.warn("[selftest] integrated module stage {} rejected item {} (remainder {})",
                    stage, moduleId, remainder.getCount());
        }
    }

    private static void fillIntegratedChemical(com.mppl.content.tile.TileEntityIntegratedOreProcessor tile,
                                               int index, String namespace, String path) {
        var chemical = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(namespace, path));
        var tank = tile.getExternalChemicalTank(index);
        if (chemical == null || tank == null) {
            MPPLMod.LOGGER.warn("[selftest] integrated chemical fill skipped index={} id={}:{}", index, namespace, path);
            return;
        }
        tank.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(chemical, tank.getCapacity()));
    }

    private static void fillIntegratedWater(com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
        var tank = tile.getExternalFluidTank(1);
        if (tank == null) {
            return;
        }
        tank.insert(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,
                tank.getCapacity()), mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
    }

    private static void logIntegratedRuntimeSnapshot() {
        if (integratedPos == null || !(testLevel.getBlockEntity(integratedPos)
                instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
            return;
        }
        StringBuilder progress = new StringBuilder();
        for (int stage = 1; stage <= 10; stage++) {
            if (tile.getStageProgressPercent(stage) > 0) {
                progress.append(stage).append(':').append(tile.getStageProgressPercent(stage)).append(' ');
            }
        }
        MPPLMod.LOGGER.info("[selftest] integrated runtime target={} route={} status={} energy={} out={} dirty={} clean={} progress=[{}]",
                tile.getTargetEntry().isEmpty() ? "-" : tile.getTargetEntry().getHoverName().getString(),
                tile.getRouteStart(), tile.getStatus(), tile.getEnergyContainer().getEnergy(),
                tile.getOutputCount(),
                tile.getDirtySlurryTank().getStack().getAmount(),
                tile.getCleanSlurryTank().getStack().getAmount(),
                progress.toString().trim());
    }

    private static void logIntegratedMachineResult() {
        if (integratedPos == null) {
            return;
        }
        if (!(testLevel.getBlockEntity(integratedPos)
                instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
            MPPLMod.LOGGER.warn("[selftest] integrated result tile missing");
            return;
        }
        try {
            // 最终污浊粉沿用当前配方链的解析结果：环境装了 AllTheOres 时铜污浊粉会是
            // alltheores:dirty_copper_dust，而不是 mekanism:dirty_dust_copper。按公共标签判定。
            var copperDirtyDust = net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "dirty_dusts/copper"));
            long outputCount = 0L;
            boolean outputTagOk = true;
            String outputId = "none";
            var outputs = tile.getOutputSlots();
            if (outputs != null) {
                for (var slot : outputs) {
                    if (slot == null || slot.isEmpty()) {
                        continue;
                    }
                    var stack = slot.getStack();
                    outputCount += stack.getCount();
                    if (outputId.equals("none")) {
                        outputId = net.minecraft.core.registries.BuiltInRegistries.ITEM
                                .getKey(stack.getItem()).toString();
                    }
                    if (!stack.is(copperDirtyDust)) {
                        outputTagOk = false;
                    }
                }
            }
            boolean pass = integratedExpected > 0 && outputTagOk && outputCount >= integratedExpected;
            MPPLMod.LOGGER.info("[selftest] integrated result route={}-10 expected>={} output={} x{} slots={} target={} status={} energy={} PASS={}",
                    integratedRoute, integratedExpected, outputId, outputCount,
                    outputs == null ? 0 : outputs.length,
                    tile.getTargetEntry().isEmpty() ? "-" : tile.getTargetEntry().getHoverName().getString(),
                    tile.getStatus(), tile.getEnergyContainer().getEnergy(), pass);
            if (!pass) {
                MPPLMod.LOGGER.info("[selftest] integrated debug dirtyTank={} cleanTank={} plasmaTank={} speedUpgrade={} stackUpgrade={}",
                        tile.getDirtySlurryTank().getStack().getAmount(),
                        tile.getCleanSlurryTank().getStack().getAmount(),
                        tile.getPlasmaTank().getStack().getAmount(),
                        tile.getComponent().getUpgrades(mekanism.api.Upgrade.SPEED),
                        com.mppl.content.MekTierCompat.stackUpgrade() == null ? -1
                                : tile.getComponent().getUpgrades(com.mppl.content.MekTierCompat.stackUpgrade()));
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated result probe failed: {}", error.toString());
        }
    }

    /**
     * 复现“有内容物的一体机物品 Shift 详情崩溃”的回读路径：
     * 把集成机的真实物品/流体/化学品/能量容器复制进物品组件，再按 ItemBlockTooltip
     * 的路径创建容器并读取储存显示。Mek-Energistics 额外注入的样板槽由它的
     * BaseContainerCreator mixin 接管；这里一并验证。
     */
    private static void probeIntegratedItemContent() {
        if (integratedPos == null || !(testLevel.getBlockEntity(integratedPos)
                instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
            MPPLMod.LOGGER.warn("[selftest] integrated item content SKIP tile missing");
            return;
        }
        try {
            ItemStack stack = new ItemStack(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM_ITEM.get());
            var registries = testLevel.registryAccess();
            var itemType = mekanism.common.attachments.containers.ContainerType.ITEM;
            var fluidType = mekanism.common.attachments.containers.ContainerType.FLUID;
            var chemicalType = mekanism.common.attachments.containers.ContainerType.CHEMICAL;
            var energyType = mekanism.common.attachments.containers.ContainerType.ENERGY;
            itemType.copyToStack(registries, itemType.getContainers(tile), stack);
            fluidType.copyToStack(registries, fluidType.getContainers(tile), stack);
            chemicalType.copyToStack(registries, chemicalType.getContainers(tile), stack);
            energyType.copyToStack(registries, energyType.getContainers(tile), stack);
            int itemContainers = itemType.getAttachmentContainersIfPresent(stack).size();
            int fluidContainers = fluidType.getAttachmentContainersIfPresent(stack).size();
            int chemicalContainers = chemicalType.getAttachmentContainersIfPresent(stack).size();
            FluidStack storedFluid = mekanism.common.util.StorageUtils.getStoredFluidFromAttachment(stack);
            ChemicalStack storedChemical = mekanism.common.util.StorageUtils.getStoredChemicalFromAttachment(stack);
            long storedEnergy = mekanism.common.util.StorageUtils.getStoredEnergyFromAttachment(stack);
            boolean hasInventory = mekanism.common.util.text.BooleanStateDisplay.YesNo.hasInventory(stack)
                    .getTextComponent().getString().length() > 0;
            boolean pass = itemContainers >= 83 && fluidContainers == 2
                    && chemicalContainers == 9 && hasInventory;
            MPPLMod.LOGGER.info(
                    "[selftest] integrated item content itemContainers={} fluidContainers={} chemicalContainers={} "
                            + "storedFluid={} storedChemical={} storedEnergy={} hasInventory={} PASS={}",
                    itemContainers, fluidContainers, chemicalContainers,
                    storedFluid.getAmount(), storedChemical.getAmount(), storedEnergy, hasInventory, pass);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated item content FAIL: {}", error.toString(), error);
        }

        // 真实玩家物品（例如创造模式中键复制出的带内容物一体机）还会带有
        // Mek-Energistics 追加的 72 个样板槽。扫描玩家背包并用同一条回读路径验证，
        // 避免只在“自建 83 槽测试物品”上通过、真实物品仍然崩溃。
        try {
            for (var player : testLevel.getServer().getPlayerList().getPlayers()) {
                for (ItemStack held : player.getInventory().items) {
                    if (held == null || held.isEmpty()
                            || !held.is(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM_ITEM.get())) {
                        continue;
                    }
                    try {
                        var itemType = mekanism.common.attachments.containers.ContainerType.ITEM;
                        var fluidType = mekanism.common.attachments.containers.ContainerType.FLUID;
                        var chemicalType = mekanism.common.attachments.containers.ContainerType.CHEMICAL;
                        int itemCount = itemType.getAttachmentContainersIfPresent(held).size();
                        int fluidCount = fluidType.getAttachmentContainersIfPresent(held).size();
                        int chemicalCount = chemicalType.getAttachmentContainersIfPresent(held).size();
                        FluidStack fluid = mekanism.common.util.StorageUtils.getStoredFluidFromAttachment(held);
                        ChemicalStack chemical = mekanism.common.util.StorageUtils.getStoredChemicalFromAttachment(held);
                        boolean hasInventory = mekanism.common.util.text.BooleanStateDisplay.YesNo.hasInventory(held)
                                .getTextComponent().getString().length() > 0;
                        MPPLMod.LOGGER.info(
                                "[selftest] player integrated item owner={} itemContainers={} fluidContainers={} "
                                        + "chemicalContainers={} storedFluid={} storedChemical={} hasInventory={} PASS=true",
                                player.getName().getString(), itemCount, fluidCount, chemicalCount,
                                fluid.getAmount(), chemical.getAmount(), hasInventory);
                    } catch (Throwable error) {
                        MPPLMod.LOGGER.warn("[selftest] player integrated item FAIL owner={}: {}",
                                player.getName().getString(), error.toString(), error);
                    }
                }
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] player integrated item scan failed: {}", error.toString());
        }
    }

    /**
     * 阶段 2 回归：计划用 Mekanism 氟石粉作代表物品，但配方输入是 #c:dusts/fluorite；
     * 整合包里的 AllTheOres 等同标签氟石粉必须也能被 chooseBatch 计入。
     */
    private static void probeIntegratedStage2FluoriteTag(BlockPos controller) {
        try {
            if (!(testLevel.getBlockEntity(controller)
                    instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
                return;
            }
            var plan = com.mppl.recipe.integrated.IntegratedOrePlan.build(
                    testLevel.getRecipeManager(), 1, new ItemStack(net.minecraft.world.item.Items.IRON_ORE));
            var stage2 = plan == null ? null : plan.stage(2);
            if (stage2 == null) {
                MPPLMod.LOGGER.warn("[selftest] integrated stage2 tag probe SKIP plan missing");
                return;
            }
            var holders = testLevel.registryAccess().lookupOrThrow(
                    net.minecraft.core.registries.Registries.ITEM).get(net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM,
                    ResourceLocation.fromNamespaceAndPath("c", "dusts/fluorite"))).orElse(null);
            Item representative = stage2.itemInput().getItem();
            Item alternate = null;
            if (holders != null) {
                for (var holder : holders) {
                    if (holder.value() != representative) {
                        alternate = holder.value();
                        break;
                    }
                }
            }
            if (alternate == null) {
                MPPLMod.LOGGER.info("[selftest] integrated stage2 tag probe SKIP no alternate #c:dusts/fluorite item");
                return;
            }

            var fluoriteSlot = tile.getFluoriteSlot();
            var moduleSlot = tile.getModuleSlots()[1];
            var stageItemField = com.mppl.content.tile.TileEntityIntegratedOreProcessor.class
                    .getDeclaredField("stageItemSlots");
            stageItemField.setAccessible(true);
            var stageItemSlots = (mekanism.api.inventory.IInventorySlot[]) stageItemField.get(tile);
            var stage2OutputSlot = stageItemSlots[2];
            var plasmaTank = tile.getPlasmaTank();
            ItemStack fluoriteOriginal = fluoriteSlot.getStack().copy();
            ItemStack moduleOriginal = moduleSlot.getStack().copy();
            ItemStack outputOriginal = stage2OutputSlot.getStack().copy();
            ChemicalStack plasmaOriginal = plasmaTank.getStack().copy();
            int batch = -1;
            try {
                fluoriteSlot.setStack(new ItemStack(alternate, 64));
                moduleSlot.setStack(new ItemStack(
                        MPPLRegistration.MODULE_ITEMS.get("antiproton_synthesis_module_1").get()));
                stage2OutputSlot.setStack(ItemStack.EMPTY);
                plasmaTank.setStackUnchecked(stage2.chemicalInput().copyWithAmount(1000L));
                batch = invokeIntegratedChooseBatch(tile, 2, stage2);
            } finally {
                fluoriteSlot.setStack(fluoriteOriginal);
                moduleSlot.setStack(moduleOriginal);
                stage2OutputSlot.setStack(outputOriginal);
                plasmaTank.setStackUnchecked(plasmaOriginal);
            }
            String alternateId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(alternate).toString();
            MPPLMod.LOGGER.info(
                    "[selftest] integrated stage2 tag fluoriteRepresentative={} alternate={} batch={} PASS={}",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(representative),
                    alternateId, batch, batch > 0);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated stage2 tag probe failed: {}", error.toString());
        }
    }

    /**
     * 量筒滴管回归：外部催化剂 bar 的罐索引要命中自己的外部罐；内部缓存 gauge 使用
     * 6/7/8 号索引，服务端空方向视图只允许抽出、不允许注入；带方向能力仍保持只读。
     */
    private static void probeGaugeDropperAccess(BlockPos controller) {
        try {
            if (!(testLevel.getBlockEntity(controller)
                    instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile)) {
                return;
            }
            Chemical dirtyCopper = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                    ResourceLocation.fromNamespaceAndPath("mekanism", "dirty_copper"));
            if (dirtyCopper == null) {
                MPPLMod.LOGGER.warn("[selftest] gauge dropper probe SKIP dirty_copper missing");
                return;
            }

            // 外部罐：索引 3 是硫酸，和服务端 PacketDropperUse 的罐编号一致。
            var sulfuricTank = tile.getExternalChemicalTank(3);
            ChemicalStack sulfuricOriginal = sulfuricTank == null
                    ? ChemicalStack.EMPTY : sulfuricTank.getStack().copy();
            boolean externalExtractOk = false;
            if (sulfuricTank != null) {
                Chemical sulfuric = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                        ResourceLocation.fromNamespaceAndPath("mekanism", "sulfuric_acid"));
                if (sulfuric != null) {
                    sulfuricTank.setStackUnchecked(new ChemicalStack(sulfuric, 1000));
                    ChemicalStack pulled = tile.getChemicalTank(3, null).extract(250,
                            Action.EXECUTE, AutomationType.EXTERNAL);
                    externalExtractOk = pulled.getAmount() == 250
                            && sulfuricTank.getStack().getAmount() == 750;
                    sulfuricTank.setStackUnchecked(sulfuricOriginal);
                }
            }

            // 内部缓存：index 8 = dirty slurry；无方向列表换成可抽出、不可注入的滴管视图。
            var dirtyTank = tile.getDirtySlurryTank();
            ChemicalStack dirtyOriginal = dirtyTank.getStack().copy();
            dirtyTank.setStackUnchecked(new ChemicalStack(dirtyCopper, 1000));
            var dropperView = tile.getChemicalTank(
                    com.mppl.content.tile.TileEntityIntegratedOreProcessor.EXTERNAL_CHEMICAL_COUNT + 1, null);
            boolean drainOnly = dropperView instanceof com.mppl.content.tile.DisplayTanks.ChemicalDrainOnly;
            ChemicalStack pulled = dropperView.extract(250, Action.EXECUTE, AutomationType.EXTERNAL);
            boolean internalExtractOk = pulled.getAmount() == 250 && dirtyTank.getStack().getAmount() == 750;
            ChemicalStack rejected = dropperView.insert(new ChemicalStack(dirtyCopper, 100),
                    Action.EXECUTE, AutomationType.EXTERNAL);
            boolean insertBlocked = rejected.getAmount() == 100 && dirtyTank.getStack().getAmount() == 750;

            // 带方向访问仍需拿到原始只读视图（禁止抽出）。
            boolean sideReadOnly = false;
            boolean sideFound = false;
            for (Direction side : Direction.values()) {
                for (var view : tile.getChemicalTanks(side)) {
                    if (view instanceof com.mppl.content.tile.DisplayTanks.Chemical display
                            && !(view instanceof com.mppl.content.tile.DisplayTanks.ChemicalDrainOnly)
                            && display.getDelegate() == dirtyTank) {
                        sideFound = true;
                        sideReadOnly = view.extract(100, Action.EXECUTE, AutomationType.EXTERNAL).isEmpty()
                                && dirtyTank.getStack().getAmount() == 750;
                        break;
                    }
                }
                if (sideFound) {
                    break;
                }
            }
            dirtyTank.setStackUnchecked(dirtyOriginal);

            // 内部缓存不在带方向的外壳侧配置里（只走 7 个外部化学品罐），因此 sideFound=false
            // 本身就表示方向自动化看不到内部罐；若将来暴露，则必须仍是只读视图。
            boolean sideProtected = !sideFound || sideReadOnly;
            boolean pass = externalExtractOk && drainOnly && internalExtractOk && insertBlocked && sideProtected;
            MPPLMod.LOGGER.info(
                    "[selftest] gauge dropper access externalIndex3={} dropperView={} internalIndex7Extract={} "
                            + "insertBlocked={} sideExposed={} sideReadOnly={} PASS={}",
                    externalExtractOk, drainOnly, internalExtractOk, insertBlocked, sideFound, sideReadOnly, pass);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] gauge dropper access probe failed: {}", error.toString());
        }
    }

    /** 集成机结构与固定端口自检：29 个 bounding、正面 2 个物品口、背面 10 个介质口。 */
    private static void probeIntegratedPorts(BlockPos controller) {
        try {
            var facing = com.mppl.content.tile.IntegratedOreGeometry.facing(testLevel.getBlockState(controller));
            var front = com.mppl.content.tile.IntegratedOreGeometry.front(facing);
            var back = com.mppl.content.tile.IntegratedOreGeometry.back(facing);
            int bounding = 0;
            int mainMatches = 0;
            for (int[] cell : com.mppl.content.tile.IntegratedOreGeometry.BOUNDING_CELLS) {
                BlockPos pos = com.mppl.content.tile.IntegratedOreGeometry.worldPos(
                        controller, facing, cell[0], cell[1], cell[2]);
                if (testLevel.getBlockEntity(pos) instanceof mekanism.common.tile.TileEntityBoundingBlock block) {
                    bounding++;
                    if (controller.equals(block.getMainPos())) {
                        mainMatches++;
                    }
                }
            }
            int itemPorts = 0;
            int oreAccepted = 0;
            int fluoriteAccepted = 0;
            int outputPorts = 0;
            int outputSimulated = 0;
            int outputSlotCount = 0;
            int outputSlotLimit = 0;
            int chemicalPorts = 0;
            int chemicalTanks = 0;
            int fluidPorts = 0;
            int fluidTanks = 0;
            int energyPorts = 0;
            int energyAccepted = 0;
            boolean layoutOk = false;
            try {
                var top = com.mppl.content.tile.IntegratedOrePorts.PORTS.stream()
                        .filter(p -> p.face() == com.mppl.content.tile.IntegratedOrePorts.Face.BACK
                                && p.y() == 2)
                        .sorted(java.util.Comparator.comparingInt(
                                com.mppl.content.tile.IntegratedOrePorts.Port::x))
                        .map(com.mppl.content.tile.IntegratedOrePorts.Port::kind)
                        .toList();
                var bottom = com.mppl.content.tile.IntegratedOrePorts.PORTS.stream()
                        .filter(p -> p.face() == com.mppl.content.tile.IntegratedOrePorts.Face.BACK
                                && p.y() == 0)
                        .sorted(java.util.Comparator.comparingInt(
                                com.mppl.content.tile.IntegratedOrePorts.Port::x))
                        .map(com.mppl.content.tile.IntegratedOrePorts.Port::kind)
                        .toList();
                layoutOk = top.equals(java.util.List.of(
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.ENERGY_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.FLUORITE_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT))
                        && bottom.equals(java.util.List.of(
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.FLUID_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.FLUID_INPUT,
                        com.mppl.content.tile.IntegratedOrePorts.Kind.CHEMICAL_INPUT));
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] integrated port layout probe failed: {}",
                        error.toString());
            }
            for (var port : com.mppl.content.tile.IntegratedOrePorts.PORTS) {
                BlockPos pos = com.mppl.content.tile.IntegratedOreGeometry.worldPos(
                        controller, facing, port.x(), port.y(), port.z());
                Direction side = port.face() == com.mppl.content.tile.IntegratedOrePorts.Face.FRONT ? front : back;
                switch (port.kind()) {
                    case ORE_INPUT, FLUORITE_INPUT, ITEM_OUTPUT -> {
                        var handler = testLevel.getCapability(
                                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, pos, side);
                        if (handler != null) {
                            itemPorts++;
                            if (port.kind() == com.mppl.content.tile.IntegratedOrePorts.Kind.ORE_INPUT) {
                                var remainder = handler.insertItem(0, new ItemStack(net.minecraft.world.item.Items.COPPER_ORE), true);
                                if (remainder.isEmpty()) {
                                    oreAccepted++;
                                }
                            } else if (port.kind() == com.mppl.content.tile.IntegratedOrePorts.Kind.FLUORITE_INPUT) {
                                var remainder = handler.insertItem(0,
                                        new ItemStack(mekanism.common.registries.MekanismItems.FLUORITE_DUST.get()), true);
                                if (remainder.isEmpty()) {
                                    fluoriteAccepted++;
                                }
                            } else {
                                outputPorts++;
                                outputSlotCount = handler.getSlots();
                                outputSlotLimit = handler.getSlotLimit(0);
                                outputSimulated = handler.extractItem(0, 64, true).getCount();
                            }
                        }
                    }
                    case CHEMICAL_INPUT -> {
                        var handler = testLevel.getCapability(
                                mekanism.common.capabilities.Capabilities.CHEMICAL.block(), pos, side);
                        if (handler != null) {
                            chemicalPorts++;
                            chemicalTanks += handler.getChemicalTanks();
                        }
                    }
                    case FLUID_INPUT -> {
                        var handler = testLevel.getCapability(
                                net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, pos, side);
                        if (handler != null) {
                            fluidPorts++;
                            fluidTanks += handler.getTanks();
                        }
                    }
                    case ENERGY_INPUT -> {
                        var handler = testLevel.getCapability(
                                net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, pos, side);
                        if (handler != null) {
                            energyPorts++;
                            // 自检期间能量每 tick 被补满；临时腾出空间验证端口确实可注入（SIMULATE，不改变最终值）。
                            if (testLevel.getBlockEntity(controller)
                                    instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
                                long max = tile.getEnergyContainer().getMaxEnergy();
                                long old = tile.getEnergyContainer().getEnergy();
                                tile.getEnergyContainer().setEnergy(Math.max(0L, max - 10_000L));
                                if (handler.receiveEnergy(1000, true) > 0) {
                                    energyAccepted++;
                                }
                                tile.getEnergyContainer().setEnergy(old);
                            } else if (handler.receiveEnergy(1000, true) > 0) {
                                energyAccepted++;
                            }
                        }
                    }
                }
            }
            var directChemical = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(), controller, null);
            var directFluid = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, controller, null);
            var directEnergy = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, controller, null);
            var nonPortChemical = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(),
                    com.mppl.content.tile.IntegratedOreGeometry.worldPos(controller, facing, 0, 1, 1), back);
            var directChemicalSide = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(), controller, Direction.UP);
            var directFluidSide = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, controller, Direction.UP);
            var directEnergySide = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, controller, Direction.UP);
            ItemStack itemProbe = new ItemStack(net.minecraft.world.item.Items.COPPER_ORE);
            if (testLevel.getBlockEntity(controller)
                    instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
                ItemStack targetEntry = tile.getTargetEntry();
                if (!targetEntry.isEmpty()) {
                    itemProbe = targetEntry.copyWithCount(1);
                }
            }
            int directItemInsert = 0;
            int directItemExtract = 0;
            var directItems = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, controller, null);
            int directItemSlots = directItems == null ? -1 : directItems.getSlots();
            if (directItems != null) {
                for (int i = 0; i < directItems.getSlots(); i++) {
                    if (directItems.insertItem(i, itemProbe.copy(), true).getCount() < 1) {
                        directItemInsert++;
                    }
                    if (!directItems.extractItem(i, 1, true).isEmpty()) {
                        directItemExtract++;
                    }
                }
            }
            var directItemSide = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, controller, Direction.UP);
            int directItemSideSlots = directItemSide == null ? -1 : directItemSide.getSlots();
            int directItemSideAccepted = 0;
            if (directItemSide != null) {
                for (int i = 0; i < directItemSide.getSlots(); i++) {
                    if (directItemSide.insertItem(i, itemProbe.copy(), true).getCount() < 1) {
                        directItemSideAccepted++;
                    }
                }
            }
            int directChemicalTanks = directChemical == null ? 0 : directChemical.getChemicalTanks();
            int directFluidTanks = directFluid == null ? 0 : directFluid.getTanks();
            MPPLMod.LOGGER.info(
                    "[selftest] integrated ports controller={} bounding={}/29 mainMatches={} layout={} item={}/3 oreAccepted={} fluoriteAccepted={} output={}/1 outputSim={} outputSlots={} outputLimit={} chemical={}/6 chemTanksEach={} fluid={}/2 fluidTanksEach={} energy={}/1 energyAccepted={} directChemical={} directChemicalTanks={} directChemicalSide={} directFluid={} directFluidTanks={} directFluidSide={} directEnergy={} directEnergySide={} directItemSlots={} directItemInsert={} directItemExtract={} directItemSideSlots={} directItemSideAccepted={} jadeInfo={} nonPortChemical={}",
                    controller, bounding, mainMatches, layoutOk, itemPorts, oreAccepted, fluoriteAccepted,
                    outputPorts, outputSimulated, outputSlotCount, outputSlotLimit, chemicalPorts, chemicalPorts == 0 ? 0 : chemicalTanks / chemicalPorts,
                    fluidPorts, fluidPorts == 0 ? 0 : fluidTanks / fluidPorts, energyPorts, energyAccepted,
                    directChemical != null, directChemicalTanks, directChemicalSide != null,
                    directFluid != null, directFluidTanks, directFluidSide != null,
                    directEnergy != null, directEnergySide != null,
                    directItemSlots, directItemInsert, directItemExtract, directItemSideSlots,
                    directItemSideAccepted, lookingAtSummary(controller), nonPortChemical != null);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated port probe failed: {}", error.toString());
        }
    }

    public static long asyncReloadGeneration() {
        return asyncReloadGeneration;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        serverInstance = event.getServer();
        com.mppl.recipe.ProcessingRecipeCache.rebuild(event.getServer().getRecipeManager());
        ExtractingRecipeCache.rebuild(event.getServer().getRecipeManager());
        com.mppl.recipe.ReprocessingRecipeCache.rebuild(event.getServer().getRecipeManager());
        com.mppl.recipe.GrindingRecipeCache.rebuild(event.getServer().getRecipeManager());
        com.mppl.recipe.AdsorptionRecipeCache.rebuild(event.getServer().getRecipeManager());
        com.mppl.recipe.async.AsyncPlanCache.rebuild(event.getServer().getRecipeManager());
        // 初始资源重载（开服前）可能已经触发过 AddReloadListenerEvent；避免下一 tick 再重复重建一次。
        ASYNC_RELOAD_PENDING.set(false);
        asyncSawIntermediate = false;
        asyncMaxRunningWorkers = 0;

        if (SELFTEST) {
            StringBuilder tierTable = new StringBuilder();
            for (ExtractingTier tier : ExtractingTier.values()) {
                tierTable.append(tier.id())
                        .append("(tile=").append(tier.hasTileEntity())
                        .append(",p=").append(tier.processes())
                        .append(",cap=").append(tier.tankCapacity()).append(") ");
            }
            MPPLMod.LOGGER.info("[selftest] tiers: {}", tierTable);
            logAsyncGraphSelftest();
            log120RegistrationSelftest(event.getServer());
            logIntegratedOrePlanSelftest(event.getServer().getRecipeManager());
            probeDisplayTankProxy();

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

            // 工具提示自检：ItemBlockTooltip 的 appendHoverText 会引用客户端 LocalPlayer，
            // 专用服务器上不能调用；只在客户端 dist 跑这一项。
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                try {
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
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] tooltip probe failed: {}", error.toString());
                }
            }

            // 配方自检：确认 17 条工厂合成配方都已加载
            var manager = event.getServer().getRecipeManager();
            long customRecipeCount = manager.getRecipeIds()
                    .filter(id -> id.getNamespace().equals(MPPLRegistration.MODID)
                            && (id.getPath().matches("processing/(crystal_from_fragment|crystal_from_ore|crystal_raw|crystal_raw_block|fragment|pellet|plasma|plasma_raw|plasma_raw_block)/[^/]+") || id.getPath().matches("processing_oleum/[^/]+/from_dirty_crystal")))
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

            // R1 溶解配方齐套检查：每种已注册矿都应存在 processing_oleum/<ore>/from_dirty_crystal
            int r1 = 0;
            StringBuilder r1Missing = new StringBuilder();
            for (OreKind ore : OreKind.values()) {
                if (!MPPLRegistration.ORE_CRYSTAL.containsKey(ore.id())) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                        MPPLRegistration.MODID, "processing_oleum/" + ore.id() + "/from_dirty_crystal");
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
                    "plasma_raw", "plasma_raw_block", "crystal_raw", "crystal_raw_block"};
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

            // 1.3.3：化学品升级效率测试（临时机器，结束后移除）。
            try {
                BlockPos chemicalProbePos = testPos.offset(40, 0, 0);
                var chemicalProbeBlock = MPPLRegistration.MACHINES.containsKey(ExtractingTier.BASIC)
                        ? MPPLRegistration.MACHINES.get(ExtractingTier.BASIC)
                        : MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE);
                BlockPos speedProbePos = testPos.offset(41, 0, 0);
                testLevel.setBlockAndUpdate(chemicalProbePos, chemicalProbeBlock.get().defaultBlockState());
                if (testLevel.getBlockEntity(chemicalProbePos) instanceof TileEntityLeachingFactory probeTile) {
                    long baseUsage = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(probeTile, 1000L);
                    boolean supported = probeTile.getComponent().supports(mekanism.api.Upgrade.CHEMICAL);
                    probeTile.getComponent().addUpgrades(mekanism.api.Upgrade.CHEMICAL, mekanism.api.Upgrade.CHEMICAL.getMax());
                    long chemicalOnly = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(probeTile, 1000L);
                    probeTile.getComponent().addUpgrades(mekanism.api.Upgrade.SPEED, mekanism.api.Upgrade.SPEED.getMax());
                    long both = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(probeTile, 1000L);
                    // 用第二台临时机器测纯速度升级，避免升级输出槽已放入物品导致无法移除化学升级。
                    testLevel.setBlockAndUpdate(speedProbePos, chemicalProbeBlock.get().defaultBlockState());
                    long speedOnly = -1L;
                    if (testLevel.getBlockEntity(speedProbePos) instanceof TileEntityLeachingFactory speedTile) {
                        speedTile.getComponent().addUpgrades(mekanism.api.Upgrade.SPEED,
                                mekanism.api.Upgrade.SPEED.getMax());
                        speedOnly = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(speedTile, 1000L);
                    }
                    MPPLMod.LOGGER.info(
                            "[selftest] 130 chemicalUsage supported={} base={} chemOnly={} both={} speedOnly={} multiplier={}",
                            supported, baseUsage, chemicalOnly, both, speedOnly,
                            mekanism.common.config.MekanismConfig.general.maxUpgradeMultiplier.get());
                }
                testLevel.setBlockAndUpdate(chemicalProbePos,
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                testLevel.setBlockAndUpdate(speedProbePos,
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] 130 chemical usage probe failed: {}", error.toString());
            }

            // 1.3.0：集成矿物处理系统机械探针。优先用 5-10 路线覆盖溶解/清洗/结晶/压射/提纯/粉碎，
            // 若无并行升级物品则退回 9-10 路线，仍可验证机器能实际消耗资源并产出污浊矿粉。
            try {
                placeIntegratedProbe();
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] integrated machine probe place failed: {}", error.toString());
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
                    com.mppl.MPPLConfig.baseTicks(), com.mppl.MPPLConfig.FACTORY_USAGE.get(),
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
            var reprocessingRecipe = recipeManager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "infinity_ore_reprocessing/dirty_copper")).orElse(null);
            var copperHalogenDust = MPPLRegistration.ORE_HALOGEN_DUST.get("copper");
            boolean reprocessingOutputHalogen = reprocessingRecipe != null
                    && copperHalogenDust != null
                    && reprocessingRecipe.value() instanceof
                    fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe recipe
                    && recipe.getOutputDefinition().stream().anyMatch(stack -> stack.is(copperHalogenDust.get()));
            MPPLMod.LOGGER.info(
                    "[selftest] reprocessing output halogenDust={} newDustPresent={}",
                    reprocessingOutputHalogen, copperHalogenDust != null);
            MPPLMod.LOGGER.info("[selftest] mek override: oldIronClumpPresent={} newIronClumpPresent={} summary=[{}]",
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism",
                            "processing/iron/clump/from_ore")).isPresent(),
                    recipeManager.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                            "mekanism_processing_line_extension", "processing/iron/clump/from_ore")).isPresent(),
                    com.mppl.recipe.MekRecipeOverrides.lastSummary);
            MPPLMod.LOGGER.info("[selftest] multipliers tokamak={} ratio={} effective={} plasmaPerOre={} leaching={}",
                    com.mppl.MPPLConfig.PLASMA_IONIZING_MULTIPLIER.get(), com.mppl.MPPLConfig.CRACKING_RATIO.get(),
                    com.mppl.MPPLConfig.plasmaIonizingMultiplier(), com.mppl.MPPLConfig.plasmaPerOre(),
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

            // 化学品异步处理工厂（运行时展开注入配方树）：独立于 ME/MEKMM
            try {
                asyncPos = testPos.offset(36, 0, 0);
                testLevel.setBlockAndUpdate(asyncPos, MPPLRegistration.CHEMICAL_ASYNC.get().defaultBlockState());
                if (seedAsyncMachine(asyncPos, -1)) {
                    MPPLMod.LOGGER.info("[selftest] async seeded at {} target=aqua_regia (exact leaves)", asyncPos);
                } else {
                    MPPLMod.LOGGER.warn("[selftest] async seed failed at {}", asyncPos);
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] async placement failed: {}", error.toString());
            }

            // 满速度异步工厂：验证速度倍率被换算成批量份数，而不是被固定 4 进程/依赖层拖住。
            try {
                asyncSpeedPos = testPos.offset(44, 0, 0);
                testLevel.setBlockAndUpdate(asyncSpeedPos,
                        MPPLRegistration.CHEMICAL_ASYNC.get().defaultBlockState());
                if (seedAsyncSpeedProbe(asyncSpeedPos)) {
                    MPPLMod.LOGGER.info(
                            "[selftest] async speed seeded at {} target=aqua_regia copies={} expectedOut={}",
                            asyncSpeedPos, asyncSpeedCopies, asyncSpeedExpectedOutput);
                } else {
                    MPPLMod.LOGGER.warn("[selftest] async speed seed failed at {}", asyncSpeedPos);
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] async speed placement failed: {}", error.toString());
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

            seed120Machines();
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
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.purifyingMultiplier()) {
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
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.enrichingMultiplier()) {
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
                if (!out.isEmpty() && (long) out.getCount() == com.mppl.MPPLConfig.injectingMultiplier()) {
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
                long expected = 200L * com.mppl.MPPLConfig.dissolvingMultiplier();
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
        if (ASYNC_RELOAD_PENDING.compareAndSet(true, false) && serverInstance != null) {
            com.mppl.recipe.GrindingRecipeCache.rebuild(serverInstance.getRecipeManager());
            com.mppl.recipe.AdsorptionRecipeCache.rebuild(serverInstance.getRecipeManager());
            com.mppl.recipe.async.AsyncPlanCache.rebuild(serverInstance.getRecipeManager());
            asyncReloadGeneration++;
        }
        if (!SELFTEST || testLevel == null) {
            return;
        }
        testTicks++;
        if (asyncPos != null && (testTicks == 2 || testTicks == 4 || testTicks == 8
                || testTicks == 16 || testTicks == 32)) {
            logAsyncRuntimeSnapshot(testTicks);
        }
        if (asyncSpeedPos != null && (testTicks == 2 || testTicks == 4 || testTicks == 8
                || testTicks == 16 || testTicks == 32)) {
            logAsyncSpeedRuntimeSnapshot(testTicks);
        }
        // 新工厂的储能较短（再处理工厂 = 并行数 × 40000 J）：自检期间每 tick 补满能量，模拟外部持续供电
        if (testTicks < CHECK_AT_TICK) {
            for (BlockPos pos : new BlockPos[]{highEnergyPos, plasmaFactoryPos, reprocessingPos, stackProbePos,
                    grinderPos, grindingFactoryPos, largeAsyncPos}) {
                if (pos != null && testLevel.getBlockEntity(pos) instanceof TileEntityLeachingFactory refill) {
                    refill.getEnergyContainer().setEnergy(refill.getEnergyContainer().getMaxEnergy());
                }
            }
            if (asyncPos != null && testLevel.getBlockEntity(asyncPos) instanceof TileEntityChemicalAsyncProcessor asyncTile) {
                asyncTile.getEnergyContainer().setEnergy(asyncTile.getEnergyContainer().getMaxEnergy());
            }
            if (asyncSpeedPos != null
                    && testLevel.getBlockEntity(asyncSpeedPos) instanceof TileEntityChemicalAsyncProcessor speedTile) {
                speedTile.getEnergyContainer().setEnergy(speedTile.getEnergyContainer().getMaxEnergy());
            }
            if (largeSpeedPos != null
                    && testLevel.getBlockEntity(largeSpeedPos) instanceof TileEntityChemicalAsyncProcessor largeSpeedTile) {
                largeSpeedTile.getEnergyContainer().setEnergy(largeSpeedTile.getEnergyContainer().getMaxEnergy());
            }
            if (integratedPos != null && testLevel.getBlockEntity(integratedPos)
                    instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor integratedTile) {
                integratedTile.getEnergyContainer().setEnergy(integratedTile.getEnergyContainer().getMaxEnergy());
            }
        }
        if (integratedPos != null && (testTicks == 20 || testTicks == 60
                || testTicks == 120 || testTicks == 200)) {
            logIntegratedRuntimeSnapshot();
        }
        if (testTicks == GUI_PROBE_AT_TICK) {
            placeGuiProbe(event);
            return;
        }
        if (testTicks == CLEANUP_AT_TICK) {
            cleanup();
            return;
        }
        // 相机探针：窗口期内每 40 tick 交替传送（我们俯视 / Mek 参考俯视 / 异步工厂俯视），
        // 直到清理前 60 tick。客户端要等 25 tick 才截图，20 tick 间隔会截到下一个机位；
        // 40 tick 保证三次截图分别落在三个目标上。
        if (testTicks >= CAMERA_AT_TICK && testTicks < CLEANUP_AT_TICK - 60
                && (testTicks - CAMERA_AT_TICK) % 40 == 0) {
            placeCameraProbe(event);
            return;
        }
        if (testTicks != CHECK_AT_TICK) {
            return;
        }
        logAsyncMachineResult();
        logAsyncSpeedResult();
        logLargeSpeedResult();
        log120MachineResults();
        logIntegratedMachineResult();
        if (integratedPos != null) {
            probeIntegratedPorts(integratedPos);
            probeIntegratedItemContent();
            probeGaugeDropperAccess(integratedPos);
            probeIntegratedStage2FluoriteTag(integratedPos);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("mekenergistics")) {
            com.mppl.compat.mekenergistics.MeSelfTest.log(testLevel, testPos, ionizerPos, stellaratorPos,
                    highEnergyPos, plasmaFactoryPos, reprocessingPos, mekeFactoryPos,
                    guiTestPos9, guiTestPos10, guiTestPos8, guiTestPos11, guiTestPos12);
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
        // 异步工厂形状自检：液化工厂几何必须注册并集形状，四朝向形状都应非满方块；
        // 同时直接检查相邻地面朝机器的面没有被错误剔除。
        try {
            if (asyncPos != null) {
                var asyncBase = testLevel.getBlockState(asyncPos);
                for (var facing : net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING.getPossibleValues()) {
                    var state = asyncBase.setValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                    MPPLMod.LOGGER.info("[selftest] async shape facing={} solidRender={} bounds={}",
                            facing, state.isSolidRender(testLevel, asyncPos),
                            state.getOcclusionShape(testLevel, asyncPos).bounds());
                }
                var north = asyncBase.setValue(
                        net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                        net.minecraft.core.Direction.NORTH);
                var below = asyncPos.below();
                var belowBefore = testLevel.getBlockState(below);
                // 放一块临时实心石头作为邻块，直接验证其朝机器的面不会被错误剔除。
                testLevel.setBlockAndUpdate(below, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                boolean neighborFaceRenders = net.minecraft.world.level.block.Block.shouldRenderFace(
                        testLevel.getBlockState(below), testLevel, below,
                        net.minecraft.core.Direction.UP, asyncPos);
                testLevel.setBlockAndUpdate(below, belowBefore);
                MPPLMod.LOGGER.info("[selftest] async neighbor face render belowStone={} solidRender={}",
                        neighborFaceRenders, north.isSolidRender(testLevel, asyncPos));
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] async shape probe failed: {}", error.toString());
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

    /** 移除大型异步工厂的 26 个 bounding block 与控制器本身。 */
    private static void removeLargeAsyncStructure(BlockPos controller) {
        if (controller == null || testLevel == null) {
            return;
        }
        var state = testLevel.getBlockState(controller);
        net.minecraft.core.Direction facing = state.hasProperty(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties
                        .HORIZONTAL_FACING)
                : net.minecraft.core.Direction.NORTH;
        for (int[] cell : com.mppl.content.tile.LargeAsyncGeometry.BOUNDING_CELLS) {
            testLevel.removeBlock(com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                    controller, facing, cell[0], cell[1], cell[2]), false);
        }
        testLevel.removeBlock(controller, false);
    }

    /** 以玩家放置流程放置集成机（含 29 个 bounding block）。 */
    private static void placeIntegratedStructure(BlockPos pos) {
        var state = MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get().defaultBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties
                    .HORIZONTAL_FACING, Direction.NORTH);
        }
        testLevel.setBlockAndUpdate(pos, state);
        state.getBlock().setPlacedBy(testLevel, pos, state, null, ItemStack.EMPTY);
    }

    /** 移除集成矿物处理系统的 29 个 bounding block 与控制器本身。 */
    private static void removeIntegratedStructure(BlockPos controller) {
        if (controller == null || testLevel == null) {
            return;
        }
        var state = testLevel.getBlockState(controller);
        Direction facing = state.hasProperty(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties
                        .HORIZONTAL_FACING)
                : Direction.NORTH;
        for (int[] cell : com.mppl.content.tile.IntegratedOreGeometry.BOUNDING_CELLS) {
            testLevel.removeBlock(com.mppl.content.tile.IntegratedOreGeometry.worldPos(
                    controller, facing, cell[0], cell[1], cell[2]), false);
        }
        testLevel.removeBlock(controller, false);
    }

    /** 自检结束（含客户端 GUI 窗口）后清理测试方块 */    private static void cleanup() {
        for (BlockPos pos : new BlockPos[]{testPos, ionizerPos, stellaratorPos, highEnergyPos, plasmaFactoryPos, reprocessingPos, mekeFactoryPos, stackProbePos,
                redstonePos, sortingPos, guiTestPos, guiTestPos2, guiTestPos3, guiTestPos4, guiTestPos5,
                guiTestPos6, guiTestPos7, asyncPos, asyncSpeedPos, guiTestPos8, guiTestPos9, guiTestPos10,
                grinderPos, grindingFactoryPos, extraTankProbePos}) {
            if (pos != null) {
                testLevel.removeBlock(pos, false);
            }
        }
        removeIntegratedStructure(integratedPos);
        removeIntegratedStructure(guiTestPos12);
        removeLargeAsyncStructure(largeAsyncPos);
        removeLargeAsyncStructure(largeSpeedPos);
        removeLargeAsyncStructure(guiTestPos11);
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
        asyncPos = null;
        asyncSpeedPos = null;
        asyncSpeedCopies = -1;
        asyncSpeedExpectedOutput = -1L;
        asyncSpeedObservedCopies = -1L;
        guiTestPos8 = null;
        guiTestPos9 = null;
        guiTestPos10 = null;
        guiTestPos11 = null;
        guiTestPos12 = null;
        grinderPos = null;
        grindingFactoryPos = null;
        extraTankProbePos = null;
        largeAsyncPos = null;
        largeSpeedPos = null;
        largeSpeedCopies = -1L;
        largeSpeedExpectedOutput = -1L;
        integratedPos = null;
        integratedExpected = -1;
        integratedRoute = -1;
        grinderExpected = -1;
        grindingFactoryExpected = -1;
        extraTankProbeTank = -1;
        extraTankProbeExpected = -1L;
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
            // 最宽档（当前环境可用的最大并行等级）与其他单体机器，用于核对宽界面排版。
            // 不写死 CREATIVE：缺失 EM 时仍用 MEKE 的最高档，否则客户端 probe 3 会一直找不到高并行工厂。
            BlockPos pos4 = player.blockPosition().offset(3, 0, 0);
            ExtractingTier highestFactory = null;
            for (ExtractingTier tier : ExtractingTier.values()) {
                if (!tier.isFactory() || !MPPLRegistration.MACHINES.containsKey(tier)) {
                    continue;
                }
                if (highestFactory == null || tier.processes() > highestFactory.processes()) {
                    highestFactory = tier;
                }
            }
            if (highestFactory != null) {
                var reprocessingSeries = MPPLRegistration.FACTORY_MACHINES.get(
                        com.mppl.content.FactorySeries.REPROCESSING);
                var widestReprocessing = reprocessingSeries == null
                        ? null : reprocessingSeries.get(highestFactory);
                if (widestReprocessing != null) {
                    // 最宽界面用再处理工厂验证；浸出系列已由 probe0 的 3 列工厂覆盖。
                    testLevel.setBlockAndUpdate(pos4, widestReprocessing.get().defaultBlockState());
                    MPPLMod.LOGGER.info("[selftest] gui probe widest factory tier={} series=reprocessing processes={} at {}",
                            highestFactory.id(), highestFactory.processes(), pos4);
                } else {
                    testLevel.setBlockAndUpdate(pos4,
                            MPPLRegistration.MACHINES.get(highestFactory).get().defaultBlockState());
                    MPPLMod.LOGGER.info("[selftest] gui probe widest factory tier={} series=leaching processes={} at {}",
                            highestFactory.id(), highestFactory.processes(), pos4);
                }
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
            BlockPos pos8 = player.blockPosition().offset(2, 0, -2);
            testLevel.setBlockAndUpdate(pos8, MPPLRegistration.CHEMICAL_ASYNC.get().defaultBlockState());
            guiTestPos8 = pos8;
            boolean asyncSeeded = seedAsyncMachine(pos8, 10_000L);
            // 1.2.0：研磨机、研磨工厂、大型异步工厂 GUI 探针
            BlockPos pos9 = player.blockPosition().offset(0, 0, 4);
            testLevel.setBlockAndUpdate(pos9, MPPLRegistration.GRINDER.get().defaultBlockState());
            guiTestPos9 = pos9;
            BlockPos pos10 = player.blockPosition().offset(4, 0, 0);
            var grindingFactories = MPPLRegistration.FACTORY_MACHINES.get(
                    com.mppl.content.FactorySeries.GRINDING);
            if (grindingFactories != null && grindingFactories.containsKey(ExtractingTier.BASIC)) {
                testLevel.setBlockAndUpdate(pos10, grindingFactories.get(ExtractingTier.BASIC)
                        .get().defaultBlockState());
                guiTestPos10 = pos10;
            }
            BlockPos pos11 = player.blockPosition().offset(-4, 0, -4);
            placeLargeAsyncStructure(pos11);
            guiTestPos11 = pos11;
            // 1.3.0 集成矿物处理系统：放在玩家附近，供 probe 20 GUI 与端口贴图（最终模型占位）检查。
            BlockPos pos12 = player.blockPosition().offset(6, 0, 6);
            placeIntegratedStructure(pos12);
            guiTestPos12 = pos12;
            MPPLMod.LOGGER.info("[selftest] gui probe placed near {}: factory={} ionizer={} stellarator={} creative={} chamber={} highEnergy={} plasmaFactory={} async={} asyncSeeded={} grinder={} grindingFactory={} largeAsync={} integrated={}",
                    player.getName().getString(), pos, pos2, pos3, pos4, pos5, pos6, pos7, pos8, asyncSeeded,
                    pos9, guiTestPos10, pos11, pos12);
            return;
        }
        MPPLMod.LOGGER.info("[selftest] gui probe skipped: no player online yet");
    }

    /** 化学品异步处理工厂：计划内核自检（不依赖机器方块） */
    private static void logAsyncGraphSelftest() {
        try {
            MPPLMod.LOGGER.info("[selftest] async graph: recipes={} targets={} plans={} leafChemicals={} skipped={}",
                    com.mppl.recipe.async.AsyncPlanCache.recipeCount(),
                    com.mppl.recipe.async.AsyncPlanCache.targets().size(),
                    com.mppl.recipe.async.AsyncPlanCache.planCount(),
                    com.mppl.recipe.async.AsyncPlanCache.leafChemicalCount(),
                    com.mppl.recipe.async.AsyncPlanCache.skippedRecipeCount());
            Chemical aqua = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                    ResourceLocation.fromNamespaceAndPath("mekanismelements", "aqua_regia"));
            if (aqua == null || aqua.isEmptyType()) {
                MPPLMod.LOGGER.warn("[selftest] aqua plan skipped: mekanismelements:aqua_regia not registered");
                return;
            }
            var plans = com.mppl.recipe.async.AsyncPlanCache.plansFor(aqua);
            MPPLMod.LOGGER.info("[selftest] aqua plans={}", plans.size());
            boolean pass = false;
            for (com.mppl.recipe.async.AsyncPlan plan : plans) {
                StringBuilder leaves = new StringBuilder();
                for (var entry : plan.leaves().entrySet()) {
                    leaves.append(com.mppl.recipe.async.AsyncPlanCache.chemicalId(entry.getKey()))
                            .append('=').append(entry.getValue()).append(' ');
                }
                MPPLMod.LOGGER.info("[selftest] aqua plan id={} out={} ops={} depth={} levels={} leaves={}",
                        plan.planId().substring(0, Math.min(12, plan.planId().length())),
                        plan.batchOutput(), plan.totalOperations(), plan.depth(),
                        plan.operationsByLevel(), leaves.toString().trim());
                if (plan.batchOutput() == 8 && plan.totalOperations() == 51 && plan.depth() == 5) {
                    pass = true;
                }
            }
            if (pass) {
                MPPLMod.LOGGER.info("[selftest] aqua plan PASS out=8 ops=51 depth=5");
            } else if (!plans.isEmpty()) {
                MPPLMod.LOGGER.warn("[selftest] aqua plan FAIL unexpected numbers");
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] async graph probe failed: {}", error.toString(), error);
        }
    }

    /**
     * 1.2.0 注册/配方自检：钨回退与外部来源、砂叶标签、研磨/致密粉、可选神秘农业、
     * 大型异步工厂注册，以及关键配方 ID。只读，不放置方块。
     */
    private static void log120RegistrationSelftest(net.minecraft.server.MinecraftServer server) {
        try {
            var manager = server.getRecipeManager();
            OreKind tungsten = OreKind.TUNGSTEN;
            boolean fallback = MPPLRegistration.TUNGSTEN_FALLBACK_ACTIVE;
            boolean externalProviders = net.neoforged.fml.ModList.get().isLoaded("neoecoae")
                    || net.neoforged.fml.ModList.get().isLoaded("anvilcraft");
            boolean ownSeries = tungsten.usesOwnSeries();
            boolean customChain = MPPLRegistration.ORE_CRYSTAL.containsKey("tungsten");
            boolean fallbackOre = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "tungsten_ore"))
                    .isPresent();
            boolean enriched = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "enriched_tungsten"))
                    .isPresent();
            boolean tungstenBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "tungsten_block"))
                    .isPresent();
            boolean tungstenSteelBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "tungstensteel_block"))
                    .isPresent();
            boolean tungstenSteelCasingBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "tungstensteel_casing"))
                    .isPresent();
            boolean tungstenSteelCasingItem = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "tungstensteel_casing"))
                    .isPresent();
            boolean tungstenBlockTag = MPPLRegistration.TUNGSTEN_BLOCK_ITEM != null
                    && itemTagContains(server, "c:storage_blocks/tungsten",
                    MPPLRegistration.TUNGSTEN_BLOCK_ITEM.get());
            boolean tungstenSteelBlockTag = itemTagContains(server, "c:storage_blocks/tungstensteel",
                    MPPLRegistration.TUNGSTEN_STEEL_BLOCK_ITEM.get());
            MPPLMod.LOGGER.info(
                    "[selftest] 120 tungsten fallbackActive={} external={} ownSeries={} customChain={} fallbackOre={} enriched={} denseDust={}",
                    fallback, externalProviders, ownSeries, customChain, fallbackOre, enriched,
                    MPPLRegistration.ORE_DENSE_DUST.containsKey("tungsten"));
            MPPLMod.LOGGER.info(
                    "[selftest] 120 storageBlocks tungsten={} tungstenTag={} steelBlock={} steelTag={} casingBlock={} casingItem={}",
                    tungstenBlock, tungstenBlockTag, tungstenSteelBlock, tungstenSteelBlockTag,
                    tungstenSteelCasingBlock, tungstenSteelCasingItem);

            // 1.3.3 追加：钴系列注册、矿辞、钻石镐等级、worldgen 与配方改动。
            boolean cobaltOre = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "cobalt_ore")).isPresent();
            boolean cobaltIngotTag = itemTagContains(server, "c:ingots/cobalt",
                    MPPLRegistration.COBALT_INGOT.get());
            boolean cobaltOreTag = itemTagContains(server, "c:ores/cobalt",
                    MPPLRegistration.COBALT_ORE_ITEM.get());
            boolean cobaltRawTag = itemTagContains(server, "c:raw_materials/cobalt",
                    MPPLRegistration.RAW_COBALT.get());
            boolean cobaltDiamond = blockTagContains(server, "minecraft:needs_diamond_tool",
                    MPPLRegistration.COBALT_ORE.get());
            boolean cobaltFeature = false;
            var placedFeatures = server.registryAccess().registry(net.minecraft.core.registries.Registries.PLACED_FEATURE)
                    .orElse(null);
            if (placedFeatures != null) {
                cobaltFeature = placedFeatures.containsKey(ResourceLocation.fromNamespaceAndPath(
                        MPPLRegistration.MODID, "ore_cobalt_upper"));
            }
            boolean cobaltIngotCrushing = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing_native/cobalt/dust/from_ingot")).isPresent();
            boolean tungstenIngotCrushing = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "processing_native/tungsten/dust/from_ingot")).isPresent();
            boolean tungstensteelIngotCrushing = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "crushing/tungstensteel_ingot_to_dust")).isPresent();
            boolean oldTungstensteelDustRecipe = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "tungstensteel_dust")).isPresent();
            boolean oldTungstensteelCasingRecipe = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "tungstensteel_casing_a")).isPresent();
            boolean casingMachineRecipe = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "chemical_leaching_chamber")).isPresent();
            MPPLMod.LOGGER.info(
                    "[selftest] 133 cobalt ore={} oreTag={} rawTag={} ingotTag={} diamond={} worldgen={} crushers cobalt={} tungsten={} tungstensteel={} removedDust={} removedCasing={} casingMachine={}",
                    cobaltOre, cobaltOreTag, cobaltRawTag, cobaltIngotTag, cobaltDiamond, cobaltFeature,
                    cobaltIngotCrushing, tungstenIngotCrushing, tungstensteelIngotCrushing,
                    !oldTungstensteelDustRecipe, !oldTungstensteelCasingRecipe, casingMachineRecipe);

            // 1.3.3：致密粉已改为下落方块；保留物品标签并增加方块标签。
            var denseBlock = MPPLRegistration.ORE_DENSE_DUST_BLOCKS.get("iron");
            var denseItem = MPPLRegistration.ORE_DENSE_DUST.get("iron");
            boolean denseFalling = denseBlock != null
                    && denseBlock.get() instanceof net.minecraft.world.level.block.FallingBlock;
            boolean denseItemTag = denseItem != null
                    && itemTagContains(server, "c:dense_dusts", denseItem.get());
            boolean denseBlockTag = denseBlock != null
                    && blockTagContains(server, "c:dense_dusts", denseBlock.get());
            MPPLMod.LOGGER.info(
                    "[selftest] 130 denseDust block={} falling={} itemTag={} blockTag={} id={}",
                    denseBlock != null, denseFalling, denseItemTag, denseBlockTag,
                    denseBlock == null ? "-" : denseBlock.getId().toString());

            // 1.3.3：化学品升级仅对浸出/仿星器/托卡马克/我方再处理工厂开放。
            int leachingUpgradable = 0;
            int leachingTotal = 0;
            for (var entry : MPPLRegistration.MACHINES.entrySet()) {
                leachingTotal++;
                if (supportsChemicalUpgrade(entry.getValue().get())) {
                    leachingUpgradable++;
                }
            }
            int stellaratorUpgradable = countChemicalUpgrades(com.mppl.content.FactorySeries.STELLARATOR);
            int tokamakUpgradable = countChemicalUpgrades(com.mppl.content.FactorySeries.TOKAMAK);
            int reprocessingUpgradable = countChemicalUpgrades(com.mppl.content.FactorySeries.REPROCESSING);
            int grindingChemical = countChemicalUpgrades(com.mppl.content.FactorySeries.GRINDING);
            boolean reactorSingleChemical = supportsChemicalUpgrade(MPPLRegistration.PLASMA_IONIZER.get())
                    && supportsChemicalUpgrade(MPPLRegistration.STELLARATOR.get());
            boolean integratedChemical = supportsChemicalUpgrade(
                    MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get());
            MPPLMod.LOGGER.info(
                    "[selftest] 130 chemicalUpgrade leaching={}/{} stellarator={} tokamak={} reprocessing={} reactorSingles={} integrated={} grindingChemical={}",
                    leachingUpgradable, leachingTotal, stellaratorUpgradable, tokamakUpgradable,
                    reprocessingUpgradable, reactorSingleChemical, integratedChemical, grindingChemical);
            int grindingFactoryHeight = TileEntityLeachingFactory.guiHeightFor(3,
                    com.mppl.content.FactorySeries.GRINDING);
            int grindingFactoryPlayerTop = TileEntityLeachingFactory.playerInventoryTop(3,
                    com.mppl.content.FactorySeries.GRINDING);
            int grinderHeight = TileEntityLeachingFactory.guiHeightFor(1,
                    com.mppl.content.FactorySeries.GRINDING);
            int grinderPlayerTop = TileEntityLeachingFactory.playerInventoryTop(1,
                    com.mppl.content.FactorySeries.GRINDING);
            MPPLMod.LOGGER.info(
                    "[selftest] 120 grinding GUI factoryHeight={} factoryPlayerTop={} singleHeight={} singlePlayerTop={}",
                    grindingFactoryHeight, grindingFactoryPlayerTop, grinderHeight, grinderPlayerTop);

            boolean grinder = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "grinder"))
                    .isPresent();
            boolean grindingFactory = MPPLRegistration.FACTORY_MACHINES
                    .getOrDefault(com.mppl.content.FactorySeries.GRINDING, java.util.Map.of()).isEmpty() == false;
            boolean sandleafBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "sandleaf"))
                    .isPresent();
            boolean sandleafFlowerTag = itemTagContains(server, "minecraft:flowers",
                    MPPLRegistration.SANDLEAF_ITEM.get());
            boolean sandleafDustTag = itemTagContains(server, "c:dusts/sandleaf",
                    MPPLRegistration.SANDLEAF_DUST.get());
            boolean crushing = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "crushing/sandleaf")).isPresent();
            boolean ironGrinding = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "grinding/iron")).isPresent();
            boolean oldDenseDustSmelting = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "grinding/iron/ingot/from_dense_dust_smelting")).isPresent();
            boolean ironDenseEnriching = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "grinding/iron/dust/from_dense_dust")).isPresent();
            var ironHalogenDust = MPPLRegistration.ORE_HALOGEN_DUST.get("iron");
            boolean halogenDustRegistered = ironHalogenDust != null
                    && net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                            "halogen_remaining_iron_dust")).isPresent();
            boolean halogenDustTag = ironHalogenDust != null
                    && itemTagContains(server, "c:halogen_remaining_dusts/iron", ironHalogenDust.get());
            MPPLMod.LOGGER.info(
                    "[selftest] 120 sandleaf block={} flowerTag={} dustTag={} crushing={} grinder={} grindingFactory={} grindingRecipes={} denseDusts={}",
                    sandleafBlock, sandleafFlowerTag, sandleafDustTag, crushing, grinder, grindingFactory,
                    com.mppl.recipe.GrindingRecipeCache.all().size(), MPPLRegistration.ORE_DENSE_DUST.size());
            MPPLMod.LOGGER.info(
                    "[selftest] 120 grinding ironRecipe={} oldDenseSmelting={} ironDenseEnriching={} multiplier={} halogenDustRegistered={} halogenDustTag={}",
                    ironGrinding, oldDenseDustSmelting, ironDenseEnriching, MPPLConfig.grindingRatio(),
                    halogenDustRegistered, halogenDustTag);

            boolean ma = net.neoforged.fml.ModList.get().isLoaded("mysticalagriculture");
            boolean crop = false;
            if (ma) {
                try {
                    Class<?> cropRegistryClass = Class.forName(
                            "com.blakebr0.mysticalagriculture.registry.CropRegistry");
                    Object registry = cropRegistryClass.getMethod("getInstance").invoke(null);
                    Object found = cropRegistryClass.getMethod("getCropById", ResourceLocation.class)
                            .invoke(registry, ResourceLocation.fromNamespaceAndPath(
                                    MPPLRegistration.MODID, "sandleaf"));
                    crop = found != null;
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] 120 mystical crop probe failed: {}", error.toString());
                }
            }
            boolean essence = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(
                            "mysticalagriculture", "sandleaf_essence")).isPresent();
            boolean seeds = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(
                            "mysticalagriculture", "sandleaf_seeds")).isPresent();
            boolean tungstenCrop = false;
            if (ma) {
                try {
                    Class<?> cropRegistryClass = Class.forName(
                            "com.blakebr0.mysticalagriculture.registry.CropRegistry");
                    Object registry = cropRegistryClass.getMethod("getInstance").invoke(null);
                    tungstenCrop = cropRegistryClass.getMethod("getCropById", ResourceLocation.class)
                            .invoke(registry, ResourceLocation.fromNamespaceAndPath(
                                    MPPLRegistration.MODID, "tungsten")) != null;
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] 130 mystical tungsten crop probe failed: {}",
                            error.toString());
                }
            }
            boolean tungstenEssence = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(
                            "mysticalagriculture", "tungsten_essence")).isPresent();
            boolean tungstenSeeds = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getOptional(ResourceLocation.fromNamespaceAndPath(
                            "mysticalagriculture", "tungsten_seeds")).isPresent();
            boolean tungstenRecipe = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID,
                    "crafting/mystical_agriculture/tungsten_ingot_from_essence")).isPresent();
            boolean sandleafRecipe = manager.byKey(ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID,
                    "crafting/mystical_agriculture/sandleaf_from_essence")).isPresent();
            MPPLMod.LOGGER.info(
                    "[selftest] 120 mystical installed={} crop={} essence={} seeds={} tungstenCrop={} tungstenEssence={} tungstenSeeds={} tungstenRecipe={} sandleafRecipe={}",
                    ma, crop, essence, seeds, tungstenCrop, tungstenEssence, tungstenSeeds,
                    tungstenRecipe, sandleafRecipe);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 registration probe failed: {}", error.toString(), error);
        }
    }

    private static int countChemicalUpgrades(com.mppl.content.FactorySeries series) {
        var blocks = MPPLRegistration.FACTORY_MACHINES.get(series);
        if (blocks == null) {
            return 0;
        }
        int count = 0;
        for (var block : blocks.values()) {
            if (supportsChemicalUpgrade(block.get())) {
                count++;
            }
        }
        return count;
    }

    private static boolean supportsChemicalUpgrade(net.minecraft.world.level.block.Block block) {
        var attribute = mekanism.common.block.attribute.Attribute.get(block.defaultBlockState(),
                mekanism.common.block.attribute.AttributeUpgradeSupport.class);
        return attribute != null && attribute.supportedUpgrades().contains(mekanism.api.Upgrade.CHEMICAL);
    }

    private static boolean blockTagContains(net.minecraft.server.MinecraftServer server, String id,
                                            net.minecraft.world.level.block.Block block) {
        try {
            ResourceLocation rl = ResourceLocation.parse(id);
            var lookup = server.registryAccess()
                    .lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
            var holders = lookup.get(net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.BLOCK, rl)).orElse(null);
            return holders != null && holders.stream().anyMatch(holder -> holder.value() == block);
        } catch (Throwable error) {
            return false;
        }
    }

    private static boolean itemTagContains(net.minecraft.server.MinecraftServer server, String id,
                                           net.minecraft.world.item.Item item) {
        try {
            ResourceLocation rl = ResourceLocation.parse(id);
            var lookup = server.registryAccess()
                    .lookupOrThrow(net.minecraft.core.registries.Registries.ITEM);
            var holders = lookup.get(net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.ITEM, rl)).orElse(null);
            return holders != null && holders.stream().anyMatch(holder -> holder.value() == item);
        } catch (Throwable error) {
            return false;
        }
    }

    /** 灌入研磨机/研磨工厂，并记录额外化学品储罐槽探针的预期。 */
    private static void seed120Machines() {
        if (testLevel == null || testPos == null) {
            return;
        }
        if (MPPLConfig.grindingRatio() <= 0 || MPPLConfig.reprocessingRatio() <= 0) {
            MPPLMod.LOGGER.info("[selftest] 120 mechanical probes skipped: grindingMultiplier={} reprocessingMultiplier={}",
                    MPPLConfig.grindingRatio(), MPPLConfig.reprocessingRatio());
            return;
        }
        var ironHalogenDust = MPPLRegistration.ORE_HALOGEN_DUST.get("iron");
        if (ironHalogenDust == null) {
            MPPLMod.LOGGER.warn("[selftest] 120 halogen iron dust missing; grinding probes skipped");
            return;
        }
        ItemStack ironDust = new ItemStack(ironHalogenDust.get());
        ItemStack sandleafDust = new ItemStack(MPPLRegistration.SANDLEAF_DUST.get());
        var recipe = com.mppl.recipe.GrindingRecipeCache.find(ironDust, sandleafDust);
        if (recipe == null) {
            MPPLMod.LOGGER.warn("[selftest] 120 no iron+sandleaf grinding recipe loaded; grinding probes skipped");
            return;
        }
        long multiplier = Math.max(1L, MPPLConfig.grindingRatio());
        int perOperation = (int) Math.min(Integer.MAX_VALUE, recipe.baseOutput().getCount() * multiplier);

        try {
            grinderPos = testPos.offset(0, 0, 8);
            testLevel.setBlockAndUpdate(grinderPos, MPPLRegistration.GRINDER.get().defaultBlockState());
            if (testLevel.getBlockEntity(grinderPos) instanceof TileEntityLeachingFactory grinder) {
                for (int i = 0; i < grinder.getItemInputs().length; i++) {
                    grinder.getItemInputs()[i].setStack(i == 0 ? ironDust.copyWithCount(3) : ItemStack.EMPTY);
                }
                if (grinder.getGrindingExtraSlot() != null) {
                    grinder.getGrindingExtraSlot().setStack(sandleafDust.copyWithCount(3));
                }
                for (var outputSlot : grinder.getItemOutputs()) {
                    outputSlot.setStack(ItemStack.EMPTY);
                }
                grinder.getEnergyContainer().setEnergy(grinder.getEnergyContainer().getMaxEnergy());
                grinderExpected = perOperation;
                MPPLMod.LOGGER.info(
                        "[selftest] 120 grinder seeded at {} input={} extra={} ticksRequired={} expectedPerOp={}",
                        grinderPos, grinder.getItemInputs()[0].getStack(),
                        grinder.getGrindingExtraSlot() == null ? "null" : grinder.getGrindingExtraSlot().getStack(),
                        grinder.getTicksRequired(), grinderExpected);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 grinder seed failed: {}", error.toString());
        }

        try {
            var factories = MPPLRegistration.FACTORY_MACHINES.get(com.mppl.content.FactorySeries.GRINDING);
            if (factories == null || !factories.containsKey(ExtractingTier.BASIC)) {
                MPPLMod.LOGGER.info("[selftest] 120 grinding factory unavailable; skipped");
            } else {
                grindingFactoryPos = testPos.offset(4, 0, 8);
                testLevel.setBlockAndUpdate(grindingFactoryPos,
                        factories.get(ExtractingTier.BASIC).get().defaultBlockState());
                if (testLevel.getBlockEntity(grindingFactoryPos) instanceof TileEntityLeachingFactory factory) {
                    for (int i = 0; i < factory.getItemInputs().length; i++) {
                        factory.getItemInputs()[i].setStack(ironDust.copyWithCount(3));
                    }
                    if (factory.getGrindingExtraSlot() != null) {
                        factory.getGrindingExtraSlot().setStack(sandleafDust.copyWithCount(9));
                    }
                    for (var outputSlot : factory.getItemOutputs()) {
                        outputSlot.setStack(ItemStack.EMPTY);
                    }
                    factory.getEnergyContainer().setEnergy(factory.getEnergyContainer().getMaxEnergy());
                    grindingFactoryExpected = perOperation * factory.getItemInputs().length;
                    MPPLMod.LOGGER.info(
                            "[selftest] 120 grinding factory seeded at {} columns={} extra={} expectedPerOp={} expectedTotal={}",
                            grindingFactoryPos, factory.getItemInputs().length,
                            factory.getGrindingExtraSlot() == null ? "null" : factory.getGrindingExtraSlot().getStack(),
                            perOperation, grindingFactoryExpected);
                }
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 grinding factory seed failed: {}", error.toString());
        }

        try {
            extraTankProbePos = testPos.offset(8, 0, 8);
            testLevel.setBlockAndUpdate(extraTankProbePos, MPPLRegistration.CHEMICAL_ASYNC.get().defaultBlockState());
            if (testLevel.getBlockEntity(extraTankProbePos) instanceof TileEntityChemicalAsyncProcessor probe) {
                Chemical aqua = aquaChemical();
                if (aqua == null || aqua.isEmptyType() || !probe.setTarget(aqua)) {
                    MPPLMod.LOGGER.warn("[selftest] 120 extra tank probe target unavailable");
                } else {
                    for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                        if (probe.getInputTank(i) != null) {
                            probe.getInputTank(i).setEmpty();
                        }
                    }
                    if (probe.getChemicalTankSlot() != null) {
                        probe.getChemicalTankSlot().setStack(ItemStack.EMPTY);
                    }
                    var variant = probe.getSelectedVariant();
                    if (variant == null || variant.inputChemicals().isEmpty()) {
                        MPPLMod.LOGGER.warn("[selftest] 120 extra tank probe variant unavailable");
                    } else {
                        Chemical probeChemical = variant.inputChemicals().get(0);
                        int tankIndex = variant.inputChemicals().indexOf(probeChemical);
                        ItemStack tankItem = new ItemStack(
                                mekanism.common.registries.MekanismBlocks.BASIC_CHEMICAL_TANK.get().asItem());
                        var itemHandler = mekanism.common.capabilities.Capabilities.CHEMICAL.getCapability(tankItem);
                        if (itemHandler == null) {
                            MPPLMod.LOGGER.warn("[selftest] 120 basic chemical tank item has no chemical handler");
                        } else {
                            itemHandler.insertChemical(new ChemicalStack(probeChemical, 1000), Action.EXECUTE);
                            probe.getChemicalTankSlot().setStack(tankItem);
                            extraTankProbeTank = tankIndex;
                            extraTankProbeExpected = 1000L;
                            probe.getEnergyContainer().setEnergy(probe.getEnergyContainer().getMaxEnergy());
                            MPPLMod.LOGGER.info(
                                    "[selftest] 120 extra tank probe seeded at {} chemical={} tankIndex={} expected={}",
                                    extraTankProbePos,
                                    com.mppl.recipe.async.AsyncPlanCache.chemicalId(probeChemical),
                                    tankIndex, extraTankProbeExpected);
                        }
                    }
                }
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 extra tank probe failed: {}", error.toString(), error);
        }

        try {
            largeAsyncPos = testPos.offset(0, 0, -8);
            placeLargeAsyncStructure(largeAsyncPos);
            if (testLevel.getBlockEntity(largeAsyncPos)
                    instanceof com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor) {
                probeLargeAsync(largeAsyncPos);
                boolean largeSeeded = seedAsyncMachine(largeAsyncPos, 200);
                MPPLMod.LOGGER.info("[selftest] 120 large seeded={}", largeSeeded);
            } else {
                MPPLMod.LOGGER.warn("[selftest] 120 large async tile missing at {}", largeAsyncPos);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 large async placement/probe failed: {}", error.toString(), error);
        }

        try {
            largeSpeedPos = testPos.offset(40, 0, -8);
            placeLargeAsyncStructure(largeSpeedPos);
            if (seedLargeSpeedProbe(largeSpeedPos)) {
                MPPLMod.LOGGER.info(
                        "[selftest] large speed seeded at {} copies={} expectedOut={}",
                        largeSpeedPos, largeSpeedCopies, largeSpeedExpectedOutput);
            } else {
                MPPLMod.LOGGER.warn("[selftest] large speed seed failed at {}", largeSpeedPos);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] large speed placement failed: {}", error.toString());
        }

        try {
            if (MPPLRegistration.TUNGSTEN_FALLBACK_ACTIVE) {
                BlockPos orePos = testPos.offset(12, 0, 8);
                testLevel.setBlockAndUpdate(orePos, MPPLRegistration.TUNGSTEN_ORE.get().defaultBlockState());
                var drops = net.minecraft.world.level.block.Block.getDrops(
                        MPPLRegistration.TUNGSTEN_ORE.get().defaultBlockState(), testLevel, orePos, null);
                BlockPos rawPos = testPos.offset(13, 0, 8);
                testLevel.setBlockAndUpdate(rawPos, MPPLRegistration.RAW_TUNGSTEN_BLOCK.get().defaultBlockState());
                var rawDrops = net.minecraft.world.level.block.Block.getDrops(
                        MPPLRegistration.RAW_TUNGSTEN_BLOCK.get().defaultBlockState(), testLevel, rawPos, null);
                BlockPos tungstenBlockPos = testPos.offset(14, 0, 8);
                testLevel.setBlockAndUpdate(tungstenBlockPos,
                        MPPLRegistration.TUNGSTEN_BLOCK.get().defaultBlockState());
                var tungstenBlockDrops = net.minecraft.world.level.block.Block.getDrops(
                        MPPLRegistration.TUNGSTEN_BLOCK.get().defaultBlockState(), testLevel, tungstenBlockPos, null);
                MPPLMod.LOGGER.info(
                        "[selftest] 120 tungsten drops ore=[{}] rawBlock=[{}] block=[{}]",
                        drops.isEmpty() ? "empty" : drops.get(0), rawDrops.isEmpty() ? "empty" : rawDrops.get(0),
                        tungstenBlockDrops.isEmpty() ? "empty" : tungstenBlockDrops.get(0));
                testLevel.removeBlock(orePos, false);
                testLevel.removeBlock(rawPos, false);
                testLevel.removeBlock(tungstenBlockPos, false);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 tungsten drop probe failed: {}", error.toString());
        }
    }

    /** 以“玩家放置”的完整流程放置大型工厂：setBlockAndUpdate 不会触发 bounding block 生成。 */
    private static void placeLargeAsyncStructure(BlockPos pos) {
        var state = MPPLRegistration.LARGE_CHEMICAL_ASYNC.get().defaultBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties
                .HORIZONTAL_FACING)) {
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties
                    .HORIZONTAL_FACING, net.minecraft.core.Direction.NORTH);
        }
        testLevel.setBlockAndUpdate(pos, state);
        // 与 BlockMekanism#setPlacedBy 一致：触发 AttributeHasBounding 生成 26 个不可见块。
        state.getBlock().setPlacedBy(testLevel, pos, state, null, ItemStack.EMPTY);
    }

    /** 大型异步工厂：bounding block 数量/主位置、10/1/2 个端口面、端口通用罐数、控制器直连能力。 */
    private static void probeLargeAsync(BlockPos controller) {
        var facing = com.mppl.content.tile.LargeAsyncGeometry.facing(testLevel.getBlockState(controller));
        var front = com.mppl.content.tile.LargeAsyncGeometry.front(facing);
        var back = com.mppl.content.tile.LargeAsyncGeometry.back(facing);
        var left = com.mppl.content.tile.LargeAsyncGeometry.left(facing);
        var right = com.mppl.content.tile.LargeAsyncGeometry.right(facing);
        int bounding = 0;
        int mainMatches = 0;
        for (int[] cell : com.mppl.content.tile.LargeAsyncGeometry.BOUNDING_CELLS) {
            BlockPos pos = com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                    controller, facing, cell[0], cell[1], cell[2]);
            if (testLevel.getBlockEntity(pos) instanceof mekanism.common.tile.TileEntityBoundingBlock block) {
                bounding++;
                if (controller.equals(block.getMainPos())) {
                    mainMatches++;
                }
            }
        }
        int inputFaces = 0;
        int inputTanks = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                BlockPos pos = com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                        controller, facing, x, y, 1);
                var handler = testLevel.getCapability(
                        mekanism.common.capabilities.Capabilities.CHEMICAL.block(), pos, back);
                if (handler != null) {
                    inputFaces++;
                    inputTanks += handler.getChemicalTanks();
                }
            }
        }
        for (int z : new int[]{-1, 1}) {
            BlockPos lpos = com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                    controller, facing, -1, 0, z);
            var lhandler = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(), lpos, left);
            if (lhandler != null) {
                inputFaces++;
                inputTanks += lhandler.getChemicalTanks();
            }
            BlockPos rpos = com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                    controller, facing, 1, 0, z);
            var rhandler = testLevel.getCapability(
                    mekanism.common.capabilities.Capabilities.CHEMICAL.block(), rpos, right);
            if (rhandler != null) {
                inputFaces++;
                inputTanks += rhandler.getChemicalTanks();
            }
        }
        var outputHandler = testLevel.getCapability(
                mekanism.common.capabilities.Capabilities.CHEMICAL.block(),
                com.mppl.content.tile.LargeAsyncGeometry.worldPos(controller, facing, 0, 0, -1), front);
        int outputTanks = outputHandler == null ? 0 : outputHandler.getChemicalTanks();
        int energyFaces = 0;
        int energyAccepted = 0;
        for (int x : new int[]{-1, 1}) {
            BlockPos pos = com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                    controller, facing, x, 0, 0);
            var cap = testLevel.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,
                    pos, x < 0 ? left : right);
            if (cap != null) {
                energyFaces++;
                if (cap.receiveEnergy(1000, true) > 0) {
                    energyAccepted++;
                }
            }
        }
        var directChemical = testLevel.getCapability(
                mekanism.common.capabilities.Capabilities.CHEMICAL.block(), controller, null);
        var directEnergy = testLevel.getCapability(
                net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, controller, null);
        var nonPort = testLevel.getCapability(
                mekanism.common.capabilities.Capabilities.CHEMICAL.block(),
                com.mppl.content.tile.LargeAsyncGeometry.worldPos(controller, facing, -1, 1, 1), left);
        int directChemicalTanks = directChemical == null ? 0 : directChemical.getChemicalTanks();
        boolean creativeTankSlot = false;
        if (testLevel.getBlockEntity(controller) instanceof TileEntityChemicalAsyncProcessor tile) {
            creativeTankSlot = tile.getChemicalTankSlot() != null
                    && tile.getChemicalTankSlot().isItemValid(new ItemStack(
                    mekanism.common.registries.MekanismBlocks.CREATIVE_CHEMICAL_TANK.get().asItem()));
        }
        MPPLMod.LOGGER.info(
                "[selftest] 120 large controller={} bounding={}/26 mainMatches={} inputFaces={}/10 inputTanksEach={} outputFaces={}/1 outputTanks={} energyFaces={}/2 energyAccepted={} directChemical={} directChemicalTanks={} directEnergy={} nonPortChemical={} creativeTankSlot={} jadeInfo={} speedMultiplier={}",
                controller, bounding, mainMatches,
                inputFaces, inputFaces == 0 ? 0 : inputTanks / inputFaces,
                outputHandler == null ? 0 : 1, outputTanks, energyFaces, energyAccepted,
                directChemical != null, directChemicalTanks, directEnergy != null, nonPort != null,
                creativeTankSlot, lookingAtSummary(controller), MPPLConfig.largeChemicalAsyncSpeedMultiplier());
    }

    /** 用 Mekanism 自己的 LookingAt/Jade 数据源模拟一次机器信息读取，确认储罐/能量元素数量。 */
    private static String lookingAtSummary(BlockPos pos) {
        if (testLevel == null) {
            return "null";
        }
        try {
            var helper = new mekanism.common.integration.lookingat.SimpleLookingAtHelper() {
            };
            mekanism.common.integration.lookingat.LookingAtUtils.addInfoOrRedirect(
                    helper, testLevel, pos, testLevel.getBlockState(pos),
                    testLevel.getBlockEntity(pos), true, true);
            int energy = 0;
            int fluid = 0;
            int chemical = 0;
            for (var element : helper.elements) {
                if (element instanceof mekanism.common.integration.lookingat.EnergyElement) {
                    energy++;
                } else if (element instanceof mekanism.common.integration.lookingat.FluidElement) {
                    fluid++;
                } else if (element instanceof mekanism.common.integration.lookingat.ChemicalElement) {
                    chemical++;
                }
            }
            return "energy=" + energy + ",fluid=" + fluid + ",chemical=" + chemical
                    + ",elements=" + helper.elements.size();
        } catch (Throwable error) {
            return "ERR:" + error.getClass().getSimpleName();
        }
    }

    /** 化学品异步处理工厂自检：目标、灌料、运行与结果检查。 */
    private static Chemical aquaChemical() {
        return mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                ResourceLocation.fromNamespaceAndPath("mekanismelements", "aqua_regia"));
    }

    /**
     * 给机器选择王水目标并灌入第一个方案的叶子原料。
     *
     * @param leafAmountEach >0 时每种叶子至少灌这么多（GUI 探针用），否则只灌恰好一批所需量
     */
    private static boolean seedAsyncMachine(BlockPos pos, long leafAmountEach) {
        if (testLevel == null || !(testLevel.getBlockEntity(pos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            return false;
        }
        Chemical aqua = aquaChemical();
        if (aqua == null || aqua.isEmptyType()) {
            return false;
        }
        List<com.mppl.recipe.async.AsyncPlan> plans = com.mppl.recipe.async.AsyncPlanCache.plansFor(aqua);
        if (plans.isEmpty()) {
            return false;
        }
        if (!machine.setTarget(aqua)) {
            return false;
        }
        com.mppl.recipe.async.AsyncVariant variant = machine.getSelectedVariant();
        if (variant == null || variant.plans().isEmpty()) {
            return false;
        }
        com.mppl.recipe.async.AsyncPlan plan = variant.plans().get(0);
        for (var entry : plan.leaves().entrySet()) {
            int inputIndex = variant.inputChemicals().indexOf(entry.getKey());
            if (inputIndex < 0 || inputIndex >= TileEntityChemicalAsyncProcessor.INPUT_TANKS) {
                return false;
            }
            long amount = leafAmountEach > 0 ? Math.max(entry.getValue(), leafAmountEach) : entry.getValue();
            var tank = machine.getInputTank(inputIndex);
            if (tank != null) {
                tank.setStack(new ChemicalStack(entry.getKey(), amount));
            }
        }
        machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
        return true;
    }

    /**
     * 满速度探针：给小型异步工厂装当前环境允许的全部速度升级，按速度倍率灌入对应份数的叶子，
     * 例如标准 10× 时灌 10 批王水原料，预期一批产出 80 mB。
     */
    private static boolean seedAsyncSpeedProbe(BlockPos pos) {
        if (testLevel == null || !(testLevel.getBlockEntity(pos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            return false;
        }
        Chemical aqua = aquaChemical();
        if (aqua == null || aqua.isEmptyType()) {
            return false;
        }
        if (!machine.getComponent().supports(mekanism.api.Upgrade.SPEED)) {
            return false;
        }
        machine.getComponent().addUpgrades(mekanism.api.Upgrade.SPEED,
                mekanism.api.Upgrade.SPEED.getMax());
        machine.recalculateUpgrades(mekanism.api.Upgrade.SPEED);
        int copies = machine.getSpeedBatchCopies();
        if (!machine.setTarget(aqua)) {
            return false;
        }
        com.mppl.recipe.async.AsyncVariant variant = machine.getSelectedVariant();
        if (variant == null || variant.plans().isEmpty() || machine.getOutputTank() == null) {
            return false;
        }
        com.mppl.recipe.async.AsyncPlan plan = variant.plans().get(0);
        if (plan.batchOutput() <= 0L) {
            return false;
        }
        copies = (int) Math.min(copies,
                machine.getOutputTank().getCapacity() / plan.batchOutput());
        for (var entry : plan.leaves().entrySet()) {
            int inputIndex = variant.inputChemicals().indexOf(entry.getKey());
            if (inputIndex < 0 || inputIndex >= TileEntityChemicalAsyncProcessor.INPUT_TANKS) {
                return false;
            }
            var tank = machine.getInputTank(inputIndex);
            if (tank == null) {
                return false;
            }
            copies = (int) Math.min(copies, tank.getCapacity() / entry.getValue());
        }
        if (copies < 2) {
            MPPLMod.LOGGER.warn("[selftest] async speed batch copies too small: {}", copies);
            return false;
        }
        for (var entry : plan.leaves().entrySet()) {
            int inputIndex = variant.inputChemicals().indexOf(entry.getKey());
            var tank = machine.getInputTank(inputIndex);
            long amount;
            try {
                amount = Math.multiplyExact(entry.getValue(), (long) copies);
            } catch (ArithmeticException overflow) {
                return false;
            }
            if (amount > tank.getCapacity()) {
                return false;
            }
            tank.setStack(new ChemicalStack(entry.getKey(), amount));
        }
        long expected;
        try {
            expected = Math.multiplyExact(plan.batchOutput(), (long) copies);
        } catch (ArithmeticException overflow) {
            return false;
        }
        machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
        asyncSpeedCopies = copies;
        asyncSpeedExpectedOutput = expected;
        return true;
    }

    /**
     * 大型工厂满速度探针：装当前环境允许的全部速度升级。
     * 标准 8 次升级应得到 4×8×2^8 = 8192 倍速度；useless_mod 的 16 次升级应得到 4×16×2^16。
     * 叶子只灌入实际可容纳的最大批量，避免测试用无限资源掩盖预期的批量换算。
     */
    private static boolean seedLargeSpeedProbe(BlockPos pos) {
        if (testLevel == null || !(testLevel.getBlockEntity(pos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            return false;
        }
        Chemical aqua = aquaChemical();
        if (aqua == null || aqua.isEmptyType() || !machine.getComponent().supports(mekanism.api.Upgrade.SPEED)) {
            return false;
        }
        machine.getComponent().addUpgrades(mekanism.api.Upgrade.SPEED,
                mekanism.api.Upgrade.SPEED.getMax());
        machine.recalculateUpgrades(mekanism.api.Upgrade.SPEED);
        long copies = machine.getSpeedBatchCopies();
        if (!machine.setTarget(aqua)) {
            return false;
        }
        com.mppl.recipe.async.AsyncVariant variant = machine.getSelectedVariant();
        if (variant == null || variant.plans().isEmpty() || machine.getOutputTank() == null) {
            return false;
        }
        com.mppl.recipe.async.AsyncPlan plan = variant.plans().get(0);
        if (plan.batchOutput() <= 0L) {
            return false;
        }
        // 新的每 tick 操作预算下，119,047 份这类超大批量不可能在原 260 tick 自检窗口内完成。
        // 把灌入量限制到默认预算约 150 tick 能处理完的规模，仍然校验满速批量公式与物料守恒；
        // 真正的高速度限流与多台阵列 TPS 由人工验收。
        long opsPerCopy = 0L;
        for (com.mppl.recipe.async.AsyncStep step : plan.steps()) {
            opsPerCopy += Math.max(1L, step.operations());
        }
        long budgetCopies = Math.max(2L,
                (long) MPPLConfig.chemicalAsyncMaxOperationsPerTick() * 150L / Math.max(1L, opsPerCopy));
        copies = Math.min(copies, budgetCopies);
        copies = Math.min(copies, machine.getOutputTank().getCapacity() / plan.batchOutput());
        for (var entry : plan.leaves().entrySet()) {
            int inputIndex = variant.inputChemicals().indexOf(entry.getKey());
            if (inputIndex < 0 || inputIndex >= TileEntityChemicalAsyncProcessor.INPUT_TANKS) {
                return false;
            }
            var tank = machine.getInputTank(inputIndex);
            if (tank == null) {
                return false;
            }
            copies = Math.min(copies, tank.getCapacity() / entry.getValue());
        }
        if (copies < 2L) {
            MPPLMod.LOGGER.warn("[selftest] large speed batch copies too small: {}", copies);
            return false;
        }
        for (var entry : plan.leaves().entrySet()) {
            int inputIndex = variant.inputChemicals().indexOf(entry.getKey());
            var tank = machine.getInputTank(inputIndex);
            long amount;
            try {
                amount = Math.multiplyExact(entry.getValue(), copies);
            } catch (ArithmeticException overflow) {
                return false;
            }
            if (amount > tank.getCapacity()) {
                return false;
            }
            tank.setStack(new ChemicalStack(entry.getKey(), amount));
        }
        long expected;
        try {
            expected = Math.multiplyExact(plan.batchOutput(), copies);
        } catch (ArithmeticException overflow) {
            return false;
        }
        machine.getEnergyContainer().setEnergy(machine.getEnergyContainer().getMaxEnergy());
        largeSpeedCopies = copies;
        largeSpeedExpectedOutput = expected;
        return true;
    }

    private static void logAsyncSpeedRuntimeSnapshot(int tick) {
        if (testLevel == null || asyncSpeedPos == null
                || !(testLevel.getBlockEntity(asyncSpeedPos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            return;
        }
        long copies = machine.getBatchCopies();
        if (copies > asyncSpeedObservedCopies) {
            asyncSpeedObservedCopies = copies;
        }
        MPPLMod.LOGGER.info("[selftest] async speed runtime tick={} copies={} speedBatchTarget={}",
                tick, copies, machine.getSpeedBatchCopies());
    }

    private static void logAsyncRuntimeSnapshot(int tick) {
        if (testLevel == null || asyncPos == null
                || !(testLevel.getBlockEntity(asyncPos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            return;
        }
        int running = 0;
        StringBuilder workers = new StringBuilder();
        for (int i = 0; i < machine.getWorkerCount(); i++) {
            int state = machine.getWorkerState(i);
            if (state == TileEntityChemicalAsyncProcessor.WORKER_STATE_RUNNING) {
                running++;
            }
            workers.append(i + 1).append('=');
            if (state == TileEntityChemicalAsyncProcessor.WORKER_STATE_RUNNING) {
                Chemical output = machine.getWorkerOutput(i);
                workers.append(output == null ? "?" : com.mppl.recipe.async.AsyncPlanCache.chemicalId(output))
                        .append('(').append(machine.getWorkerProgressPercent(i)).append("%)");
            } else if (state == TileEntityChemicalAsyncProcessor.WORKER_STATE_WAITING) {
                workers.append("wait");
            } else {
                workers.append("idle");
            }
            workers.append(' ');
        }
        StringBuilder intermediates = new StringBuilder();
        int intermediateCount = 0;
        for (int i = 0; i < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS; i++) {
            var tank = machine.getIntermediateTank(i);
            if (tank != null && !tank.getStack().isEmpty()) {
                intermediateCount++;
                if (intermediates.length() > 0) {
                    intermediates.append(' ');
                }
                intermediates.append(com.mppl.recipe.async.AsyncPlanCache.chemicalId(tank.getStack().getChemical()))
                        .append('=').append(tank.getStack().getAmount());
            }
        }
        if (intermediateCount > 0) {
            asyncSawIntermediate = true;
        }
        asyncMaxRunningWorkers = Math.max(asyncMaxRunningWorkers, running);
        int inputsNonEmpty = 0;
        for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
            var tank = machine.getInputTank(i);
            if (tank != null && !tank.getStack().isEmpty()) {
                inputsNonEmpty++;
            }
        }
        MPPLMod.LOGGER.info(
                "[selftest] async runtime tick={} activePlan={} running={} workers=[{}] intermediateTanks={} intermediates=[{}] inputsNonEmpty={}",
                tick, machine.getActivePlan() != null, running, workers.toString().trim(),
                intermediateCount, intermediates.toString(), inputsNonEmpty);
    }

    private static void log120MachineResults() {
        if (testLevel == null) {
            return;
        }
        try {
            if (grinderPos != null
                    && testLevel.getBlockEntity(grinderPos) instanceof TileEntityLeachingFactory grinder) {
                int output = 0;
                StringBuilder stack = new StringBuilder();
                for (var slot : grinder.getItemOutputs()) {
                    output += slot.getStack().getCount();
                    if (!slot.getStack().isEmpty()) {
                        stack.append(slot.getStack()).append(' ');
                    }
                }
                boolean pass = grinderExpected >= 0 && output >= grinderExpected;
                MPPLMod.LOGGER.info(
                        "[selftest] 120 grinder result out={} expectedAtLeast={} output=[{}] input={} extra={} PASS={}",
                        output, grinderExpected, stack.toString().trim(),
                        grinder.getItemInputs()[0].getStack(),
                        grinder.getGrindingExtraSlot() == null ? "null" : grinder.getGrindingExtraSlot().getStack(),
                        pass);
            }
            if (grindingFactoryPos != null
                    && testLevel.getBlockEntity(grindingFactoryPos) instanceof TileEntityLeachingFactory factory) {
                int output = 0;
                StringBuilder stack = new StringBuilder();
                for (var slot : factory.getItemOutputs()) {
                    output += slot.getStack().getCount();
                    if (!slot.getStack().isEmpty()) {
                        stack.append(slot.getStack()).append(' ');
                    }
                }
                boolean pass = grindingFactoryExpected >= 0 && output >= grindingFactoryExpected;
                MPPLMod.LOGGER.info(
                        "[selftest] 120 grinding factory result out={} expectedAtLeast={} output=[{}] extra={} PASS={}",
                        output, grindingFactoryExpected, stack.toString().trim(),
                        factory.getGrindingExtraSlot() == null ? "null" : factory.getGrindingExtraSlot().getStack(),
                        pass);
            }
            if (extraTankProbePos != null && extraTankProbeTank >= 0
                    && testLevel.getBlockEntity(extraTankProbePos) instanceof TileEntityChemicalAsyncProcessor probe) {
                long amount = probe.getInputTank(extraTankProbeTank) == null
                        ? -1L : probe.getInputTank(extraTankProbeTank).getStack().getAmount();
                boolean pass = extraTankProbeExpected >= 0 && amount == extraTankProbeExpected;
                boolean creativeTankAccepted = probe.getChemicalTankSlot() != null
                        && probe.getChemicalTankSlot().isItemValid(new ItemStack(
                        mekanism.common.registries.MekanismBlocks.CREATIVE_CHEMICAL_TANK.get().asItem()));
                MPPLMod.LOGGER.info(
                        "[selftest] 120 extra tank result amount={} expected={} tankIndex={} slotItem={} creativeTankAccepted={} PASS={}",
                        amount, extraTankProbeExpected, extraTankProbeTank,
                        probe.getChemicalTankSlot() == null ? "null" : probe.getChemicalTankSlot().getStack(),
                        creativeTankAccepted, pass);
            }
            if (largeAsyncPos != null
                    && testLevel.getBlockEntity(largeAsyncPos)
                    instanceof com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor large) {
                var facing = com.mppl.content.tile.LargeAsyncGeometry.facing(
                        testLevel.getBlockState(largeAsyncPos));
                var front = com.mppl.content.tile.LargeAsyncGeometry.front(facing);
                var back = com.mppl.content.tile.LargeAsyncGeometry.back(facing);
                var output = large.getOutputTank() == null
                        ? ChemicalStack.EMPTY : large.getOutputTank().getStack();
                var outputPort = testLevel.getCapability(
                        mekanism.common.capabilities.Capabilities.CHEMICAL.block(),
                        com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                                largeAsyncPos, facing, 0, 0, -1), front);
                boolean outputViaPort = outputPort != null && !outputPort.getChemicalInTank(0).isEmpty();
                boolean inputPortPass = false;
                long inputPortAmount = -1L;
                var variant = large.getSelectedVariant();
                if (variant != null && !variant.inputChemicals().isEmpty()
                        && large.getInputTank(0) != null) {
                    Chemical chem = variant.inputChemicals().get(0);
                    large.getInputTank(0).setEmpty();
                    var inputPort = testLevel.getCapability(
                            mekanism.common.capabilities.Capabilities.CHEMICAL.block(),
                            com.mppl.content.tile.LargeAsyncGeometry.worldPos(
                                    largeAsyncPos, facing, 0, 0, 1), back);
                    if (inputPort != null) {
                        inputPort.insertChemical(new ChemicalStack(chem, 100), Action.EXECUTE);
                        inputPortAmount = large.getInputTank(0).getStack().getAmount();
                        inputPortPass = inputPortAmount == 100L;
                    }
                }
                MPPLMod.LOGGER.info(
                        "[selftest] 120 large result target={} output={} outputViaPort={} inputPortPass={} inputPortAmount={} PASS={}",
                        large.getTargetChemical() == null ? "none"
                                : com.mppl.recipe.async.AsyncPlanCache.chemicalId(large.getTargetChemical()),
                        output, outputViaPort, inputPortPass, inputPortAmount,
                        output.getAmount() > 0 && outputViaPort && inputPortPass);
            }
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] 120 machine result probe failed: {}", error.toString(), error);
        }
    }

    private static void logLargeSpeedResult() {
        if (largeSpeedPos == null) {
            return;
        }
        if (!(testLevel.getBlockEntity(largeSpeedPos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            MPPLMod.LOGGER.warn("[selftest] large speed tile missing");
            return;
        }
        Chemical aqua = aquaChemical();
        ChemicalStack output = machine.getOutputTank() == null
                ? ChemicalStack.EMPTY : machine.getOutputTank().getStack();
        long observed = machine.getLastBatchCopies();
        boolean pass = aqua != null && !output.isEmpty() && output.getChemical() == aqua
                && largeSpeedExpectedOutput > 0L && output.getAmount() == largeSpeedExpectedOutput
                && observed >= largeSpeedCopies;
        MPPLMod.LOGGER.info(
                "[selftest] large speed copies={} observedCopies={} expectedOut={} output={} speedBatchTarget={} PASS={}",
                largeSpeedCopies, observed, largeSpeedExpectedOutput, output,
                machine.getSpeedBatchCopies(), pass);
    }

    private static void logAsyncSpeedResult() {
        if (asyncSpeedPos == null) {
            return;
        }
        if (!(testLevel.getBlockEntity(asyncSpeedPos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            MPPLMod.LOGGER.warn("[selftest] async speed tile missing");
            return;
        }
        Chemical aqua = aquaChemical();
        ChemicalStack output = machine.getOutputTank() == null
                ? ChemicalStack.EMPTY : machine.getOutputTank().getStack();
        boolean pass = aqua != null && !output.isEmpty() && output.getChemical() == aqua
                && asyncSpeedExpectedOutput > 0L && output.getAmount() == asyncSpeedExpectedOutput;
        long lastJobCopies = machine.getLastBatchCopies();
        long observedCopies = Math.max(asyncSpeedObservedCopies, lastJobCopies);
        boolean observedPass = observedCopies >= asyncSpeedCopies;
        MPPLMod.LOGGER.info(
                "[selftest] async speed copies={} observedCopies={} expectedOut={} output={} speedBatchTarget={} PASS={}",
                asyncSpeedCopies, observedCopies, asyncSpeedExpectedOutput, output,
                machine.getSpeedBatchCopies(), pass && observedPass);
    }

    private static void logAsyncMachineResult() {
        if (asyncPos == null) {
            return;
        }
        if (!(testLevel.getBlockEntity(asyncPos) instanceof TileEntityChemicalAsyncProcessor machine)) {
            MPPLMod.LOGGER.warn("[selftest] async tile missing");
            return;
        }
        Chemical aqua = aquaChemical();
        ChemicalStack output = machine.getOutputTank() == null ? ChemicalStack.EMPTY : machine.getOutputTank().getStack();
        List<com.mppl.recipe.async.AsyncPlan> plans = aqua == null ? List.of()
                : com.mppl.recipe.async.AsyncPlanCache.plansFor(aqua);
        boolean outputOk = aqua != null && !output.isEmpty()
                && output.getChemical() == aqua && output.getAmount() == 8
                && !plans.isEmpty() && plans.get(0).batchOutput() == 8;
        boolean consumed = !plans.isEmpty();
        StringBuilder leftover = new StringBuilder();
        if (!plans.isEmpty()) {
            for (var entry : plans.get(0).leaves().entrySet()) {
                long remaining = 0;
                for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                    var tank = machine.getInputTank(i);
                    if (tank != null && tank.getStack().getChemical() == entry.getKey()) {
                        remaining = Math.addExact(remaining, tank.getStack().getAmount());
                    }
                }
                if (remaining != 0) {
                    consumed = false;
                    leftover.append(com.mppl.recipe.async.AsyncPlanCache.chemicalId(entry.getKey()))
                            .append('=').append(remaining).append(' ');
                }
            }
        }
        int inputCount = machine.getInputTanks() == null ? -1 : machine.getInputTanks().length;
        int outputCount = machine.getOutputTank() == null ? 0 : 1;
        MPPLMod.LOGGER.info("[selftest] async tanks inputs={} outputs={} capacity={}",
                inputCount, outputCount, machine.getOutputTank() == null ? -1 : machine.getOutputTank().getCapacity());
        if (machine.getInputTank(0) != null) {
            int assignedCount = machine.getAssignedInputCount();
            boolean leafAllowed = false;
            boolean wrongTankRejected = true;
            boolean idleRejected = true;
            if (assignedCount > 0) {
                Chemical first = machine.getAssignedInput(0);
                leafAllowed = machine.getInputTank(0).isValid(new ChemicalStack(first, 1));
                if (assignedCount > 1) {
                    Chemical second = machine.getAssignedInput(1);
                    wrongTankRejected = !machine.getInputTank(0).isValid(new ChemicalStack(second, 1));
                }
                if (assignedCount < TileEntityChemicalAsyncProcessor.INPUT_TANKS
                        && machine.getInputTank(assignedCount) != null) {
                    idleRejected = !machine.getInputTank(assignedCount).isValid(new ChemicalStack(first, 1));
                }
            }
            MPPLMod.LOGGER.info("[selftest] async assignment assigned={} idle={} leafAllowed={} wrongTankRejected={} idleRejected={} antimatterAllowed={}",
                    assignedCount, TileEntityChemicalAsyncProcessor.INPUT_TANKS - assignedCount,
                    leafAllowed, wrongTankRejected, idleRejected,
                    machine.getInputTank(0).isValid(new ChemicalStack(
                            mekanism.common.registries.MekanismChemicals.ANTIMATTER.get(), 1)));
            StringBuilder map = new StringBuilder();
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                Chemical assigned = machine.getAssignedInput(i);
                if (assigned != null) {
                    map.append(i).append('=').append(com.mppl.recipe.async.AsyncPlanCache.chemicalId(assigned)).append(' ');
                }
            }
            MPPLMod.LOGGER.info("[selftest] async assignment map [{}]", map.toString().trim());
        }
        MPPLMod.LOGGER.info("[selftest] async result target={} output={} expectedOut=8 leavesConsumed={} leftover=[{}] PASS={}",
                aqua == null ? "-" : com.mppl.recipe.async.AsyncPlanCache.chemicalId(aqua),
                output, consumed, leftover.toString().trim(), outputOk && consumed);
        int intermediateLeft = 0;
        for (int i = 0; i < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS; i++) {
            var tank = machine.getIntermediateTank(i);
            if (tank != null && !tank.getStack().isEmpty()) {
                intermediateLeft++;
            }
        }
        MPPLMod.LOGGER.info("[selftest] async runtime summary intermediateSeen={} maxRunningWorkers={} intermediateLeft={}",
                asyncSawIntermediate, asyncMaxRunningWorkers, intermediateLeft);
        logCapabilities(testLevel, asyncPos, "chemical_async", null);
        if (aqua != null && !aqua.isEmptyType()) {
            runAsyncAssignmentPruneSelftest(machine, aqua);
            runAsyncDumpSelftest(machine);
        }
    }

    /** 验证 Dump 清空输入罐与中间体罐、复位当前进程，但保留目标。 */
    private static void runAsyncDumpSelftest(TileEntityChemicalAsyncProcessor machine) {
        try {
            Chemical hydrogen = mekanism.common.registries.MekanismChemicals.HYDROGEN.get();
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                var tank = machine.getInputTank(i);
                if (tank != null && !tank.getStack().isEmpty()) {
                    tank.setStackUnchecked(new ChemicalStack(hydrogen, tank.getCapacity()));
                }
            }
            int filledIntermediates = 0;
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS; i++) {
                var tank = machine.getIntermediateTank(i);
                if (tank != null) {
                    tank.setStackUnchecked(new ChemicalStack(hydrogen, Math.min(1_000L, tank.getCapacity())));
                    filledIntermediates++;
                }
            }
            machine.dump();
            boolean inputsEmpty = true;
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                var tank = machine.getInputTank(i);
                if (tank != null && !tank.getStack().isEmpty()) {
                    inputsEmpty = false;
                }
            }
            boolean intermediatesEmpty = true;
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS; i++) {
                var tank = machine.getIntermediateTank(i);
                if (tank != null && !tank.getStack().isEmpty()) {
                    intermediatesEmpty = false;
                }
            }
            boolean targetKept = machine.getSelectedVariant() != null;
            MPPLMod.LOGGER.info(
                    "[selftest] async dump filledIntermediates={} inputsEmpty={} intermediatesEmpty={} targetKept={} PASS={}",
                    filledIntermediates, inputsEmpty, intermediatesEmpty, targetKept,
                    filledIntermediates == TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS
                            && inputsEmpty && intermediatesEmpty && targetKept);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] async dump probe failed: {}", error.toString());
        }
    }

    /**
     * 模拟“9 个罐都被氢灌满后再锁定目标”：setTarget 应立刻按目标分配罐位，保留氢所在的
     * 那一个罐，并清掉其他罐里不再适用的旧内容，避免挡住其他原料。
     */
    private static void runAsyncAssignmentPruneSelftest(TileEntityChemicalAsyncProcessor machine, Chemical target) {
        try {
            Chemical hydrogen = mekanism.common.registries.MekanismChemicals.HYDROGEN.get();
            machine.dump();
            boolean clearedTarget = machine.setTarget(null);
            int filled = 0;
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                var tank = machine.getInputTank(i);
                if (tank != null) {
                    tank.setStackUnchecked(new ChemicalStack(hydrogen, tank.getCapacity()));
                    filled++;
                }
            }
            boolean targetSet = machine.setTarget(target);
            int hydrogenTanks = 0;
            int hydrogenTankIndex = -1;
            int nonEmptyTanks = 0;
            for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
                var tank = machine.getInputTank(i);
                if (tank == null || tank.getStack().isEmpty()) {
                    continue;
                }
                nonEmptyTanks++;
                if (tank.getStack().getChemical() == hydrogen) {
                    hydrogenTanks++;
                    hydrogenTankIndex = i;
                }
            }
            boolean pass = filled == TileEntityChemicalAsyncProcessor.INPUT_TANKS
                    && clearedTarget && targetSet && hydrogenTanks == 1 && nonEmptyTanks == 1;
            MPPLMod.LOGGER.info("[selftest] async assignment prune allHydrogenTanks={} hydrogenTanksAfter={} hydrogenTankIndex={} nonEmptyAfter={} PASS={}",
                    filled, hydrogenTanks, hydrogenTankIndex, nonEmptyTanks, pass);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] async assignment prune failed: {}", error.toString());
        }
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
        int slot = cameraShot % 5;
        if (slot >= 3 && guiTestPos12 != null) {
            // 集成机：3=正面（北侧俯视，看到控制器/正口），4=背面（南侧俯视，看到 10 个背面端口）。
            BlockPos base = guiTestPos12;
            double targetX = base.getX() + 0.5;
            double targetY = base.getY() + 1.0;
            double targetZ = base.getZ() + 1.0;
            double cx = base.getX() + 5.0;
            double cy = base.getY() + 4.5;
            double cz = slot == 3 ? base.getZ() - 6.0 : base.getZ() + 7.0;
            double dx = targetX - cx;
            double dy = targetY - cy;
            double dz = targetZ - cz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            float pitch = (float) (-(net.minecraft.util.Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
            for (var player : event.getServer().getPlayerList().getPlayers()) {
                if (player.level() != testLevel) {
                    continue;
                }
                player.teleportTo(testLevel, cx, cy, cz, yaw, pitch);
                MPPLMod.LOGGER.info("[selftest] camera shot slot={} [{}] {} {}",
                        slot, slot == 3 ? "integrated_front" : "integrated_back",
                        String.format("%.2f,%.2f,%.2f", cx, cy, cz), "overhead");
                cameraShot++;
                return;
            }
            return;
        }
        BlockPos base = switch (slot) {
            case 1 -> mekRefPos;
            // 用玩家附近的异步工厂样机做世界截图：主自检机在远处平台外，容易落进地形/方块内部。
            case 2 -> guiTestPos8 != null ? guiTestPos8 : asyncPos;
            default -> guiTestPos6 != null ? guiTestPos6 : guiTestPos;
        };
        boolean overhead = true;
        // 异步工厂正面朝北，从北侧俯视才能同时看见正面的 9 个端口和侧面开孔；从南侧会被
        // 旁边其他测试机器挡住，也可能只看到背面。
        double zOffset = slot == 2 ? -2.2 : 1.6;
        double cx = base.getX() + 0.5 + (overhead ? 1.2 : 2.2);
        double cy = base.getY() + (overhead ? 2.6 : 1.1);
        double cz = base.getZ() + 0.5 + (overhead ? zOffset : 2.2);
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
                    slot, slot == 1 ? "mek" : (slot == 2 ? "async" : "ours"),
                    String.format("%.2f,%.2f,%.2f", cx, cy, cz), overhead ? "overhead" : "front");
            cameraShot++;
            return;
        }
    }}
