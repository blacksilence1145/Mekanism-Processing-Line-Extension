package com.mppl;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.mppl.content.OreKind;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Mod configuration: {@code config/mekanism_processing_line_extension-common.toml}.
 *
 * <p>All runtime values are read through {@link ModConfigSpec} value suppliers. Energy
 * attributes and machine tick logic read the values live, so most changes take effect
 * after reloading the config or re-entering the world.</p>
 *
 * <p>The two ore lines are kept in separate config sections so that the UI and the
 * on-disk TOML expose the two distinct groups:</p>
 * <ul>
 *   <li>{@code generalOreLine}: the ore/plasma/pellet/.../dirty-dust line;</li>
 *   <li>{@code extraOreLine}: the reprocessing/grinding extra line.</li>
 * </ul>
 */
public final class MPPLConfig {

    public static final String CONFIG_FILE_NAME = "mekanism_processing_line_extension-common.toml";
    private static final String GENERAL_ORE_LINE = "generalOreLine";
    private static final String EXTRA_ORE_LINE = "extraOreLine";

    public static final ModConfigSpec SPEC;

    /** Base ticks per operation (speed upgrades reduce this). */
    public static final ModConfigSpec.LongValue BASE_TICKS;
    /** Global compressed-item batch size (§3-2). */
    public static final ModConfigSpec.LongValue COMPRESSION_AMOUNT;
    /** Leaching factory energy usage per tick (all tiers). */
    public static final ModConfigSpec.LongValue FACTORY_USAGE;
    /** Single leaching chamber energy usage. */
    public static final ModConfigSpec.LongValue SINGLE_CHAMBER_USAGE;
    /** Single grinder energy usage (matches Mekanism's Combiner, 50 J/t). */
    public static final ModConfigSpec.LongValue GRINDER_USAGE;
    /** Single grinder energy storage (matches Mekanism's Combiner, 40000 J). */
    public static final ModConfigSpec.LongValue GRINDER_STORAGE;
    /** Machine storage base in J: single chamber = this; leaching factories = processes × this. */
    public static final ModConfigSpec.LongValue MACHINE_STORAGE;
    /** Single leaching chamber tank capacity (mB); leaching factories scale by processes. */
    public static final ModConfigSpec.LongValue SINGLE_CHAMBER_TANK_CAPACITY;
    /** Miniature tokamak tank capacity (mB). */
    public static final ModConfigSpec.LongValue TOKAMAK_TANK_CAPACITY;
    /** Miniature stellarator tank capacity (mB). */
    public static final ModConfigSpec.LongValue STELLARATOR_TANK_CAPACITY;
    /** Miniature tokamak / stellarator energy usage. */
    public static final ModConfigSpec.LongValue REACTOR_USAGE;
    public static final ModConfigSpec.LongValue REACTOR_STORAGE;
    /** Infinite ore reprocessing factory baseline (MekanismElements single machine). */
    public static final ModConfigSpec.LongValue REPROCESSING_USAGE;
    public static final ModConfigSpec.LongValue REPROCESSING_STORAGE;
    /** Reprocessing factory tank capacity base (mB). */
    public static final ModConfigSpec.LongValue REPROCESSING_TANK_CAPACITY;
    /** Adsorption factory baseline (MekanismElements adsorption separator). */
    public static final ModConfigSpec.LongValue ADSORPTION_FACTORY_USAGE;
    public static final ModConfigSpec.LongValue ADSORPTION_FACTORY_STORAGE;
    public static final ModConfigSpec.LongValue ADSORPTION_FACTORY_TANK_CAPACITY;

    // ---- Chemical async processing arrays (expand chemical_infusing at runtime) ----
    /** Energy per active virtual infusing process per tick (J/t). */
    public static final ModConfigSpec.LongValue CHEMICAL_ASYNC_USAGE;
    public static final ModConfigSpec.LongValue CHEMICAL_ASYNC_STORAGE;
    /** Capacity of each input/output chemical tank (mB). */
    public static final ModConfigSpec.LongValue CHEMICAL_ASYNC_TANK_CAPACITY;
    /** Large chemical async factory: matches MekMM's Large Chemical Infuser (100 J/t). */
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_ASYNC_USAGE;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_ASYNC_STORAGE;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_ASYNC_OUTPUT_TANK_CAPACITY;
    /** Base operations constant for the large async factory. */
    public static final ModConfigSpec.DoubleValue LARGE_CHEMICAL_ASYNC_SPEED_MULTIPLIER;
    /** Large chemical washer: usage/storage and 10M/10M/10M tanks, based on MekMM's Large Chemical Infuser. */
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_WASHER_USAGE;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_WASHER_STORAGE;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_WASHER_FLUID_TANK_CAPACITY;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_WASHER_CHEMICAL_INPUT_TANK_CAPACITY;
    public static final ModConfigSpec.LongValue LARGE_CHEMICAL_WASHER_OUTPUT_TANK_CAPACITY;
    /** Integrated machine output buffer rows n (9×n plus the final output slot). */
    public static final ModConfigSpec.IntValue INTEGRATED_ORE_OUTPUT_ROWS;
    /** Base capacity (mB) of every integrated-machine tank; internal = base × P_min², external reagent = that × N_min. */
    public static final ModConfigSpec.LongValue INTEGRATED_ORE_TANK_BASE_CAPACITY;
    public static final ModConfigSpec.LongValue INTEGRATED_ORE_USAGE;
    public static final ModConfigSpec.LongValue INTEGRATED_ORE_STORAGE;
    /** Base ticks per equivalent infusing operation. */
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_TICKS_PER_OPERATION;
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_MAX_DEPTH;
    public static final ModConfigSpec.LongValue CHEMICAL_ASYNC_MAX_OPS_PER_BATCH;
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_MAX_INPUT_CHEMICALS;
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_VARIANT_LIMIT;
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_MAX_NODES_PER_PLAN;
    /** Worker capacity of each chemical async array (same-node fixed-worker line). */
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_WORKER_CAPACITY;
    /** Per-machine operation budget shared by all workers per tick. */
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_MAX_OPERATIONS_PER_TICK;
    /** Server-wide operation budget shared by all chemical async arrays per tick. */
    public static final ModConfigSpec.IntValue CHEMICAL_ASYNC_SERVER_MAX_OPERATIONS_PER_TICK;

    // ---- General ore line ----
    /** Base plasma multiplier on the plasma entry; final ore output = this × all R factors in the line. */
    public static final ModConfigSpec.LongValue PLASMA_IONIZING_MULTIPLIER;
    /** Fragments produced per pellet. */
    public static final ModConfigSpec.LongValue CRACKING_RATIO;
    /** Dirty crystals produced per ore (direct leaching). */
    public static final ModConfigSpec.LongValue LEACHING_MULTIPLIER;
    /** Dirty slurry units produced per ore in the Mekanism dissolution chamber. */
    public static final ModConfigSpec.LongValue DISSOLVING_MULTIPLIER;
    /** Shards produced per ore in the Mekanism injection chamber. */
    public static final ModConfigSpec.LongValue INJECTING_MULTIPLIER;
    /** Clumps produced per ore in the Mekanism purification chamber. */
    public static final ModConfigSpec.LongValue PURIFYING_MULTIPLIER;
    /** Dust produced per ore in the Mekanism enrichment chamber. */
    public static final ModConfigSpec.LongValue ENRICHING_MULTIPLIER;

    // ---- Extra ore line ----
    /** Halogen-containing dust produced per dirty dust. */
    public static final ModConfigSpec.LongValue REPROCESSING_RATIO;
    /** Dense dust produced per halogen-containing dust + sandleaf dust. */
    public static final ModConfigSpec.LongValue GRINDING_RATIO;
    /** Seawater adsorption multiplier: dirty slurry units per catalyst operation (200 mB each). */
    public static final ModConfigSpec.LongValue ADSORPTION_MULTIPLIER;
    /** Oleum entry multiplier: dirty slurry units per ore/raw ore/raw block. */
    public static final ModConfigSpec.LongValue OLEUM_DISSOLVING_MULTIPLIER;
    /** Oleum ratio: dirty slurry units per dirty crystal. */
    public static final ModConfigSpec.LongValue OLEUM_DISSOLVING_RATIO;

    /** Ore ids disabled from this mod's processing lines. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ORE_BLACKLIST;
    /** Mod ids whose ores are disabled when all of an ore's source mods are blacklisted. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MOD_ORE_BLACKLIST;
    /** Namespace priority when resolving tagged recipe outputs. */
    public static final ModConfigSpec.ConfigValue<List<? extends String>> RECIPE_OUTPUT_PRIORITY;

    /** All known ore ids. */
    private static final List<String> ALL_ORE_IDS = java.util.Arrays.stream(OreKind.values())
            .map(OreKind::id).toList();
    private static final List<String> DEFAULT_MOD_ORE_BLACKLIST = List.of("adastraplanets");
    private static volatile Set<String> enabledOres = Set.copyOf(ALL_ORE_IDS);
    private static volatile String oreConfigSource = "(default: oreBlacklist=[], modOreBlacklist=[adastraplanets])";
    /** Early fallback values, read before the common config is loaded. */
    private static volatile long grindingRatioEarly = 2L;
    private static volatile long reprocessingRatioEarly = 10L;

    /** Old key -> new key, used once to migrate configs created before the rename. */
    private static final String[][] LEGACY_MULTIPLIER_KEYS = {
            {"multipliers.tokamakMultiplier", "generalOreLine.plasmaIonizingMultiplier"},
            {"multipliers.stellaratorRatio", "generalOreLine.crackingRatio"},
            {"multipliers.leachingMultiplier", "generalOreLine.leachingMultiplier"},
            {"multipliers.dissolutionMultiplier", "generalOreLine.dissolvingMultiplier"},
            {"multipliers.injectionMultiplier", "generalOreLine.injectingMultiplier"},
            {"multipliers.purificationMultiplier", "generalOreLine.purifyingMultiplier"},
            {"multipliers.enrichmentMultiplier", "generalOreLine.enrichingMultiplier"},
            {"multipliers.reprocessingMultiplier", "extraOreLine.reprocessingRatio"},
            {"multipliers.grindingMultiplier", "extraOreLine.grindingRatio"}
    };

    /** Old key -> new key, used once to migrate configs created before the section reclassification. */
    private static final String[][] LEGACY_RELOCATED_KEYS = {
            {"general.oreBlacklist", "common.oreBlacklist"},
            {"general.modOreBlacklist", "common.modOreBlacklist"},
            {"machines.baseTicks", "general.baseTicks"},
            {"machines.compressionAmount", "common.compressionAmount"},
            {"machines.factoryUsage", "machineUsage.factoryUsage"},
            {"machines.singleChamberUsage", "machineUsage.singleChamberUsage"},
            {"machines.grinderUsage", "machineUsage.grinderUsage"},
            {"machines.grinderStorage", "machineStorage.grinderStorage"},
            {"machines.machineStorage", "machineStorage.machineStorage"},
            {"machines.singleChamberTankCapacity", "machineStorage.singleChamberTankCapacity"},
            {"machines.tokamakTankCapacity", "machineStorage.tokamakTankCapacity"},
            {"machines.stellaratorTankCapacity", "machineStorage.stellaratorTankCapacity"},
            {"machines.reactorUsage", "machineUsage.reactorUsage"},
            {"machines.reactorStorage", "machineStorage.reactorStorage"},
            {"machines.reprocessingUsage", "machineUsage.reprocessingUsage"},
            {"machines.reprocessingStorage", "machineStorage.reprocessingStorage"},
            {"machines.reprocessingTankCapacity", "machineStorage.reprocessingTankCapacity"},
            {"machines.adsorptionFactoryUsage", "machineUsage.adsorptionFactoryUsage"},
            {"machines.adsorptionFactoryStorage", "machineStorage.adsorptionFactoryStorage"},
            {"machines.adsorptionFactoryTankCapacity", "machineStorage.adsorptionFactoryTankCapacity"},
            {"machines.chemicalAsyncUsage", "machineUsage.chemicalAsyncUsage"},
            {"machines.chemicalAsyncStorage", "machineStorage.chemicalAsyncStorage"},
            {"machines.chemicalAsyncTankCapacity", "machineStorage.chemicalAsyncTankCapacity"},
            {"machines.largeChemicalAsyncUsage", "machineUsage.largeChemicalAsyncUsage"},
            {"machines.largeChemicalAsyncStorage", "machineStorage.largeChemicalAsyncStorage"},
            {"machines.largeChemicalAsyncInputTankCapacity", "machineStorage.largeChemicalAsyncInputTankCapacity"},
            {"machines.largeChemicalAsyncOutputTankCapacity", "machineStorage.largeChemicalAsyncOutputTankCapacity"},
            {"machines.largeChemicalAsyncSpeedMultiplier", "asyncConfiguration.largeChemicalAsyncSpeedMultiplier"},
            {"machines.largeChemicalWasherUsage", "machineUsage.largeChemicalWasherUsage"},
            {"machines.largeChemicalWasherStorage", "machineStorage.largeChemicalWasherStorage"},
            {"machines.largeChemicalWasherFluidTankCapacity", "machineStorage.largeChemicalWasherFluidTankCapacity"},
            {"machines.largeChemicalWasherChemicalInputTankCapacity", "machineStorage.largeChemicalWasherChemicalInputTankCapacity"},
            {"machines.largeChemicalWasherOutputTankCapacity", "machineStorage.largeChemicalWasherOutputTankCapacity"},
            {"machines.integratedOreOutputRows", "general.integratedOreOutputRows"},
            {"machines.integratedOreTankBaseCapacity", "machineStorage.integratedOreTankBaseCapacity"},
            {"machines.integratedOreProcessingUsage", "machineUsage.integratedOreProcessingUsage"},
            {"machines.integratedOreProcessingStorage", "machineStorage.integratedOreProcessingStorage"},
            {"machines.chemicalAsyncTicksPerOperation", "general.chemicalAsyncTicksPerOperation"},
            {"machines.chemicalAsyncMaxDepth", "asyncConfiguration.chemicalAsyncMaxDepth"},
            {"machines.chemicalAsyncMaxOpsPerBatch", "asyncConfiguration.chemicalAsyncMaxOpsPerBatch"},
            {"machines.chemicalAsyncMaxInputChemicals", "asyncConfiguration.chemicalAsyncMaxInputChemicals"},
            {"machines.chemicalAsyncVariantLimit", "asyncConfiguration.chemicalAsyncVariantLimit"},
            {"machines.chemicalAsyncMaxNodesPerPlan", "asyncConfiguration.chemicalAsyncMaxNodesPerPlan"},
            {"machines.chemicalAsyncWorkerCapacity", "asyncConfiguration.chemicalAsyncWorkerCapacity"},
            {"machines.chemicalAsyncMaxOperationsPerTick", "asyncConfiguration.chemicalAsyncMaxOperationsPerTick"},
            {"machines.chemicalAsyncServerMaxOperationsPerTick", "asyncConfiguration.chemicalAsyncServerMaxOperationsPerTick"}
    };

    private static boolean normalizingConfig;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Common: compression size and ore blacklists.").push("common");
        COMPRESSION_AMOUNT = builder.comment("Intermediates compressed into one item and restored on decompression.")
                .translation(MPPLMod.MODID + ".configuration.common.compressionAmount")
                .defineInRange("compressionAmount", 10_000L, 1L, Integer.MAX_VALUE);
        ORE_BLACKLIST = builder.comment("Ore ids disabled from recipes; empty by default. Restart required.")
                .translation(MPPLMod.MODID + ".configuration.common.oreBlacklist")
                .defineList("oreBlacklist", List.of(), o -> o instanceof String);
        MOD_ORE_BLACKLIST = builder.comment("Ores are disabled when all their source mods are listed; default adastraplanets. Restart required.")
                .translation(MPPLMod.MODID + ".configuration.common.modOreBlacklist")
                .defineList("modOreBlacklist", DEFAULT_MOD_ORE_BLACKLIST, o -> o instanceof String);
        builder.pop();

        builder.comment("General: recipe ticks, output priority and integrated output rows.").push("general");
        RECIPE_OUTPUT_PRIORITY = builder.comment("Namespace priority for tagged recipe outputs; earlier entries win.")
                .translation(MPPLMod.MODID + ".configuration.general.recipeOutputPriority")
                .defineList("recipeOutputPriority", List.of("minecraft", "kubejs", "alltheores", "neoecoae", "modern_industrialization"), s -> s instanceof String);
        BASE_TICKS = builder.comment("Base ticks per operation; speed upgrades reduce it.")
                .translation(MPPLMod.MODID + ".configuration.general.baseTicks")
                .defineInRange("baseTicks", 200L, 1L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_TICKS_PER_OPERATION = builder.comment("Base ticks per equivalent chemical infusing operation.")
                .translation(MPPLMod.MODID + ".configuration.general.chemicalAsyncTicksPerOperation")
                .defineInRange("chemicalAsyncTicksPerOperation", 1, 1, Integer.MAX_VALUE);
        INTEGRATED_ORE_OUTPUT_ROWS = builder.comment("Integrated machine output rows (9×n); re-enter the world after changing.")
                .translation(MPPLMod.MODID + ".configuration.general.integratedOreOutputRows")
                .defineInRange("integratedOreOutputRows", 6, 6, 1024);
        builder.pop();

        builder.comment("Machine energy storage (J) and tank capacities (mB).").push("machineStorage");
        GRINDER_STORAGE = builder.comment("Grinder energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.grinderStorage")
                .defineInRange("grinderStorage", 40_000L, 0L, Long.MAX_VALUE);
        MACHINE_STORAGE = builder.comment("Base storage for the leaching chamber and factories (J); factories scale by processes.")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.machineStorage")
                .defineInRange("machineStorage", 320_000L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_TANK_CAPACITY = builder.comment("Single leaching chamber tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.singleChamberTankCapacity")
                .defineInRange("singleChamberTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        TOKAMAK_TANK_CAPACITY = builder.comment("Miniature tokamak tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.tokamakTankCapacity")
                .defineInRange("tokamakTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        STELLARATOR_TANK_CAPACITY = builder.comment("Miniature stellarator tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.stellaratorTankCapacity")
                .defineInRange("stellaratorTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        REACTOR_STORAGE = builder.comment("Miniature tokamak / stellarator energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.reactorStorage")
                .defineInRange("reactorStorage", 1_280_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_STORAGE = builder.comment("Reprocessing factory base energy storage (J); factories scale by processes.")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.reprocessingStorage")
                .defineInRange("reprocessingStorage", 40_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_TANK_CAPACITY = builder.comment("Reprocessing factory base tank capacity (mB); factories scale by processes.")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.reprocessingTankCapacity")
                .defineInRange("reprocessingTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_STORAGE = builder.comment("Adsorption factory base energy storage (J); factories scale by processes.")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.adsorptionFactoryStorage")
                .defineInRange("adsorptionFactoryStorage", 40_000L, 0L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_TANK_CAPACITY = builder.comment("Adsorption factory base tank capacity (mB); factories scale by processes.")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.adsorptionFactoryTankCapacity")
                .defineInRange("adsorptionFactoryTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_STORAGE = builder.comment("Chemical async array energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.chemicalAsyncStorage")
                .defineInRange("chemicalAsyncStorage", 1_280_000L, 0L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_TANK_CAPACITY = builder.comment("Chemical async array tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.chemicalAsyncTankCapacity")
                .defineInRange("chemicalAsyncTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_STORAGE = builder.comment("Large chemical async array energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalAsyncStorage")
                .defineInRange("largeChemicalAsyncStorage", 4_096_000L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY = builder.comment("Large chemical async input tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalAsyncInputTankCapacity")
                .defineInRange("largeChemicalAsyncInputTankCapacity", 5_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_OUTPUT_TANK_CAPACITY = builder.comment("Large chemical async output tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalAsyncOutputTankCapacity")
                .defineInRange("largeChemicalAsyncOutputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_STORAGE = builder.comment("Large chemical washer energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalWasherStorage")
                .defineInRange("largeChemicalWasherStorage", 4_096_000L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_FLUID_TANK_CAPACITY = builder.comment("Large chemical washer fluid tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalWasherFluidTankCapacity")
                .defineInRange("largeChemicalWasherFluidTankCapacity", 10_000_000L, 1L, Integer.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_CHEMICAL_INPUT_TANK_CAPACITY = builder.comment("Large chemical washer chemical input tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalWasherChemicalInputTankCapacity")
                .defineInRange("largeChemicalWasherChemicalInputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_OUTPUT_TANK_CAPACITY = builder.comment("Large chemical washer output tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.largeChemicalWasherOutputTankCapacity")
                .defineInRange("largeChemicalWasherOutputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        INTEGRATED_ORE_TANK_BASE_CAPACITY = builder.comment("Integrated system base tank capacity (mB).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.integratedOreTankBaseCapacity")
                .defineInRange("integratedOreTankBaseCapacity", 10_000L, 1L, Long.MAX_VALUE);
        INTEGRATED_ORE_STORAGE = builder.comment("Integrated system energy storage (J).")
                .translation(MPPLMod.MODID + ".configuration.machineStorage.integratedOreProcessingStorage")
                .defineInRange("integratedOreProcessingStorage", 10_240_000_000L, 0L, Long.MAX_VALUE);
        builder.pop();

        builder.comment("Machine energy usage (J/t).").push("machineUsage");
        FACTORY_USAGE = builder.comment("Leaching factory energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.factoryUsage")
                .defineInRange("factoryUsage", 800L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_USAGE = builder.comment("Single leaching chamber energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.singleChamberUsage")
                .defineInRange("singleChamberUsage", 200L, 0L, Long.MAX_VALUE);
        GRINDER_USAGE = builder.comment("Grinder energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.grinderUsage")
                .defineInRange("grinderUsage", 50L, 0L, Long.MAX_VALUE);
        REACTOR_USAGE = builder.comment("Miniature tokamak / stellarator energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.reactorUsage")
                .defineInRange("reactorUsage", 800L, 0L, Long.MAX_VALUE);
        REPROCESSING_USAGE = builder.comment("Reprocessing factory energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.reprocessingUsage")
                .defineInRange("reprocessingUsage", 500L, 0L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_USAGE = builder.comment("Adsorption factory energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.adsorptionFactoryUsage")
                .defineInRange("adsorptionFactoryUsage", 500L, 0L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_USAGE = builder.comment("Chemical async array energy usage (J/t per active process).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.chemicalAsyncUsage")
                .defineInRange("chemicalAsyncUsage", 800L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_USAGE = builder.comment("Large chemical async array energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.largeChemicalAsyncUsage")
                .defineInRange("largeChemicalAsyncUsage", 100L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_USAGE = builder.comment("Large chemical washer energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.largeChemicalWasherUsage")
                .defineInRange("largeChemicalWasherUsage", 100L, 0L, Long.MAX_VALUE);
        INTEGRATED_ORE_USAGE = builder.comment("Integrated system base energy usage (J/t).")
                .translation(MPPLMod.MODID + ".configuration.machineUsage.integratedOreProcessingUsage")
                .defineInRange("integratedOreProcessingUsage", 15_000L, 0L, Long.MAX_VALUE);
        builder.pop();

        builder.comment("Chemical async array planning, workers and budgets.").push("asyncConfiguration");
        LARGE_CHEMICAL_ASYNC_SPEED_MULTIPLIER = builder.comment("Large async speed base: speed = this × max(1, speed upgrades) × 2^speed upgrades.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.largeChemicalAsyncSpeedMultiplier")
                .defineInRange("largeChemicalAsyncSpeedMultiplier", 4.0D, 0.1D, 64.0D);
        CHEMICAL_ASYNC_MAX_DEPTH = builder.comment("Maximum recipe depth; deeper plans are skipped.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncMaxDepth")
                .defineInRange("chemicalAsyncMaxDepth", 16, 1, 256);
        CHEMICAL_ASYNC_MAX_OPS_PER_BATCH = builder.comment("Maximum operations per batch; also caps batch output in mB.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncMaxOpsPerBatch")
                .defineInRange("chemicalAsyncMaxOpsPerBatch", 100_000L, 1L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_MAX_INPUT_CHEMICALS = builder.comment("Maximum leaf input chemicals; the array has 10 input tanks.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncMaxInputChemicals")
                .defineInRange("chemicalAsyncMaxInputChemicals", 10, 1, 64);
        CHEMICAL_ASYNC_VARIANT_LIMIT = builder.comment("Maximum plan variants per target.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncVariantLimit")
                .defineInRange("chemicalAsyncVariantLimit", 16, 1, 256);
        CHEMICAL_ASYNC_MAX_NODES_PER_PLAN = builder.comment("Maximum nodes in one plan.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncMaxNodesPerPlan")
                .defineInRange("chemicalAsyncMaxNodesPerPlan", 128, 1, 1024);
        CHEMICAL_ASYNC_WORKER_CAPACITY = builder.comment("Workers available per async array; reload/restart after changing.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncWorkerCapacity")
                .defineInRange("chemicalAsyncWorkerCapacity", 64, 1, 1024);
        CHEMICAL_ASYNC_MAX_OPERATIONS_PER_TICK = builder.comment("Operation budget per tick for one async array.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncMaxOperationsPerTick")
                .defineInRange("chemicalAsyncMaxOperationsPerTick", 1_048_576, 1, 1_048_576);
        CHEMICAL_ASYNC_SERVER_MAX_OPERATIONS_PER_TICK = builder.comment("Server-wide operation budget per tick for all async arrays.")
                .translation(MPPLMod.MODID + ".configuration.asyncConfiguration.chemicalAsyncServerMaxOperationsPerTick")
                .defineInRange("chemicalAsyncServerMaxOperationsPerTick", 16_777_216, 1, 16_777_216);
        builder.pop();

        builder.comment("General ore line; 0 disables only ore/raw/raw-block inputs. plasmaIonizingMultiplier and crackingRatio are linked at 0. Restart after changes.").push(GENERAL_ORE_LINE);
        PLASMA_IONIZING_MULTIPLIER = builder.comment("Plasma entry multiplier; final output = this × all R factors.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.plasmaIonizingMultiplier")
                .defineInRange("plasmaIonizingMultiplier", 325L, 0L, Long.MAX_VALUE);
        CRACKING_RATIO = builder.comment("Fragments per pellet; either this or plasmaIonizingMultiplier at 0 zeroes both.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.crackingRatio")
                .defineInRange("crackingRatio", 10L, 0L, Long.MAX_VALUE);
        LEACHING_MULTIPLIER = builder.comment("Dirty crystals per ore.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.leachingMultiplier")
                .defineInRange("leachingMultiplier", 25L, 0L, Long.MAX_VALUE);
        DISSOLVING_MULTIPLIER = builder.comment("Dirty slurry units per ore (200 mB each).")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.dissolvingMultiplier")
                .defineInRange("dissolvingMultiplier", 5L, 0L, Long.MAX_VALUE);
        INJECTING_MULTIPLIER = builder.comment("Shards per ore.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.injectingMultiplier")
                .defineInRange("injectingMultiplier", 4L, 0L, Long.MAX_VALUE);
        PURIFYING_MULTIPLIER = builder.comment("Clumps per ore.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.purifyingMultiplier")
                .defineInRange("purifyingMultiplier", 3L, 0L, Long.MAX_VALUE);
        ENRICHING_MULTIPLIER = builder.comment("Dust per ore.")
                .translation(MPPLMod.MODID + ".configuration.generalOreLine.enrichingMultiplier")
                .defineInRange("enrichingMultiplier", 2L, 0L, Long.MAX_VALUE);
        builder.pop();

        builder.comment("Extra ore line; either ratio at 0 disables the whole line including dense dust -> dust. Restart after changes.").push(EXTRA_ORE_LINE);
        REPROCESSING_RATIO = builder.comment("Halogen-containing dust per dirty dust (1000 mB gaseous seawater catalyst).")
                .translation(MPPLMod.MODID + ".configuration.extraOreLine.reprocessingRatio")
                .defineInRange("reprocessingRatio", 10L, 0L, Long.MAX_VALUE);
        GRINDING_RATIO = builder.comment("Dense dust per halogen-containing dust + sandleaf dust.")
                .translation(MPPLMod.MODID + ".configuration.extraOreLine.grindingRatio")
                .defineInRange("grindingRatio", 2L, 0L, Long.MAX_VALUE);
        ADSORPTION_MULTIPLIER = builder.comment("Dirty slurry units per seawater adsorption (200 mB each).")
                .translation(MPPLMod.MODID + ".configuration.extraOreLine.adsorptionMultiplier")
                .defineInRange("adsorptionMultiplier", 4L, 0L, Long.MAX_VALUE);
        OLEUM_DISSOLVING_MULTIPLIER = builder.comment("Dirty slurry units per ore/raw ore/raw block dissolved with oleum (200 mB each).")
                .translation(MPPLMod.MODID + ".configuration.extraOreLine.oleumDissolvingMultiplier")
                .defineInRange("oleumDissolvingMultiplier", 10L, 0L, Long.MAX_VALUE);
        OLEUM_DISSOLVING_RATIO = builder.comment("Dirty slurry units per dirty crystal dissolved with oleum (200 mB each).")
                .translation(MPPLMod.MODID + ".configuration.extraOreLine.oleumDissolvingRatio")
                .defineInRange("oleumDissolvingRatio", 2L, 0L, Long.MAX_VALUE);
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

    /** Read a config value, falling back while the config is not loaded yet. */
    private static long get(ModConfigSpec.LongValue value, long fallback) {
        try {
            return value.get();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static long getRaw(ModConfigSpec.LongValue value, long fallback) {
        try {
            Long raw = value.getRaw();
            return raw == null ? fallback : Math.max(0L, raw);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    /** baseTicks used by tick scheduling; saturates at the int limit. */
    public static int baseTicks() {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, get(BASE_TICKS, 200L)));
    }

    public static int compressionAmount() {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, get(COMPRESSION_AMOUNT, 10_000L)));
    }

    /**
     * Migrate legacy {@code [multipliers]}, {@code [machines]} and old general blacklist keys
     * into the current section layout. Runs before the common config is registered.
     * Runs before the common config is registered so old values are not lost.
     */
    private static void migrateLegacyConfigKeys() {
        Path file = FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
        if (!Files.isRegularFile(file)) {
            return;
        }
        boolean changed = false;
        int moved = 0;
        CommentedConfig config;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            config = new TomlParser().parse(reader);
            for (String[] mapping : LEGACY_MULTIPLIER_KEYS) {
                Object oldValue = config.get(mapping[0]);
                if (oldValue == null) {
                    continue;
                }
                if (config.get(mapping[1]) == null) {
                    config.set(mapping[1], oldValue);
                    moved++;
                }
                config.remove(mapping[0]);
                changed = true;
            }
            Object remaining = config.get("multipliers");
            if (remaining instanceof CommentedConfig section && section.isEmpty()) {
                config.remove("multipliers");
                config.removeComment("multipliers");
                changed = true;
            }
            for (String[] mapping : LEGACY_RELOCATED_KEYS) {
                Object oldValue = config.get(mapping[0]);
                if (oldValue == null) {
                    continue;
                }
                if (config.get(mapping[1]) == null) {
                    config.set(mapping[1], oldValue);
                    moved++;
                }
                config.remove(mapping[0]);
                changed = true;
            }
            Object oldMachines = config.get("machines");
            if (oldMachines instanceof CommentedConfig section && section.isEmpty()) {
                config.remove("machines");
                config.removeComment("machines");
                changed = true;
            }
        } catch (Throwable throwable) {
            MPPLMod.LOGGER.warn("[mppl] Failed to migrate legacy multiplier config: {}", throwable.toString());
            return;
        }
        if (!changed) {
            return;
        }
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            new TomlWriter().write(config, writer);
        } catch (Throwable throwable) {
            MPPLMod.LOGGER.warn("[mppl] Failed to write migrated multiplier config: {}", throwable.toString());
        }
        if (moved > 0) {
            MPPLMod.LOGGER.info("[mppl] Migrated {} legacy config key(s) into the new sections", moved);
        }
    }

    /** Load the ore/mod blacklists and early ratio fallbacks before the common config is loaded. */
    public static void loadOreDictionaryEarly() {
        migrateLegacyConfigKeys();
        List<String> oreBlacklist = List.of();
        List<String> modBlacklist = DEFAULT_MOD_ORE_BLACKLIST;
        Path file = FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                CommentedConfig config = new TomlParser().parse(reader);
                Object oreRaw = config.get("common.oreBlacklist");
                if (oreRaw == null) {
                    oreRaw = config.get("general.oreBlacklist");
                }
                Object modRaw = config.get("common.modOreBlacklist");
                if (modRaw == null) {
                    modRaw = config.get("general.modOreBlacklist");
                }
                if (oreRaw instanceof List<?> list) {
                    Set<String> known = new HashSet<>(ALL_ORE_IDS);
                    List<String> parsed = new java.util.ArrayList<>();
                    for (Object value : list) {
                        if (!(value instanceof String id)) {
                            continue;
                        }
                        if (!known.contains(id)) {
                            MPPLMod.LOGGER.warn("[mppl] oreBlacklist ignored unknown ore id: {}", id);
                            continue;
                        }
                        parsed.add(id);
                    }
                    oreBlacklist = List.copyOf(parsed);
                }
                if (modRaw instanceof List<?> list) {
                    List<String> parsed = new java.util.ArrayList<>();
                    for (Object value : list) {
                        if (value instanceof String mod && !mod.isBlank()) {
                            parsed.add(mod);
                        }
                    }
                    modBlacklist = List.copyOf(parsed);
                }
                Object grindingRaw = config.get(EXTRA_ORE_LINE + ".grindingRatio");
                if (grindingRaw instanceof Number number) {
                    grindingRatioEarly = Math.max(0L, number.longValue());
                }
                Object reprocessingRaw = config.get(EXTRA_ORE_LINE + ".reprocessingRatio");
                if (reprocessingRaw instanceof Number number) {
                    reprocessingRatioEarly = Math.max(0L, number.longValue());
                }
                oreConfigSource = file.toString();
            } catch (Throwable throwable) {
                MPPLMod.LOGGER.warn("[mppl] Failed to read ore blacklists; using defaults: {}", throwable.toString());
            }
        }
        enabledOres = computeEnabledOres(oreBlacklist, modBlacklist);
        MPPLMod.LOGGER.info("[mppl] Ore blacklists loaded: {} ore(s) enabled (source: {})",
                enabledOres.size(), oreConfigSource);
    }

    /** Disable explicitly blacklisted ores, and ores whose every source mod is blacklisted. */
    private static Set<String> computeEnabledOres(List<String> oreBlacklist, List<String> modBlacklist) {
        Set<String> disabledOres = new HashSet<>(oreBlacklist);
        Set<String> disabledMods = new HashSet<>(modBlacklist);
        Set<String> enabled = new LinkedHashSet<>();
        for (OreKind ore : OreKind.values()) {
            if (disabledOres.contains(ore.id())) {
                continue;
            }
            List<String> sources = ore.sourceMods();
            boolean allSourcesBlacklisted = !sources.isEmpty();
            for (String source : sources) {
                if (!disabledMods.contains(source)) {
                    allSourcesBlacklisted = false;
                    break;
                }
            }
            if (!allSourcesBlacklisted) {
                enabled.add(ore.id());
            }
        }
        return Set.copyOf(enabled);
    }

    /** Whether the given ore is enabled for this mod's registration/recipe conditions. */
    public static boolean isOreEnabled(String id) {
        return id != null && enabledOres.contains(id);
    }

    public static List<String> oreDictionary() {
        return List.copyOf(enabledOres);
    }

    /**
     * Effective cracking ratio: fragments per pellet. If the raw cracking ratio or
     * the raw plasma multiplier is 0, both sides are treated as disabled.
     */
    public static long crackingRatio() {
        long configured = get(CRACKING_RATIO, 10L);
        if (configured <= 0L) {
            return 0L;
        }
        long plasma = get(PLASMA_IONIZING_MULTIPLIER, 325L);
        return plasma <= 0L ? 0L : configured;
    }

    /** Raw plasma ionizing multiplier (the configured value, without interlock/rounding). */
    public static long configuredPlasmaIonizingMultiplier() {
        return Math.max(0L, get(PLASMA_IONIZING_MULTIPLIER, 325L));
    }

    /** Effective plasma base multiplier after the zero-value interlock; no integer-multiple rounding. */
    public static long plasmaIonizingMultiplier() {
        if (crackingRatio() <= 0L) {
            return 0L;
        }
        return configuredPlasmaIonizingMultiplier();
    }

    /** 1 ore -> how many mB of plasma (= base M; final output is M × R_c × other R factors). */
    public static long plasmaPerOre() {
        return plasmaIonizingMultiplier();
    }

    /** Machine storage base converted to Mekanism FE (4 FE = 10 J). */
    public static long machineStorageFe() {
        return MACHINE_STORAGE.get() * 4L / 10L;
    }

    /** Integrated output buffer rows; defaults to the minimum while the config is unloaded. */
    public static int integratedOreOutputRows() {
        try {
            return Math.max(6, Math.min(1024, INTEGRATED_ORE_OUTPUT_ROWS.get()));
        } catch (Throwable ignored) {
            return 6;
        }
    }

    /** Base capacity (mB) of each integrated-machine tank; defaults to the documented 10000. */
    public static long integratedOreTankBaseCapacity() {
        try {
            return Math.max(1L, INTEGRATED_ORE_TANK_BASE_CAPACITY.get());
        } catch (Throwable ignored) {
            return 10_000L;
        }
    }

    /** Value used by recipe conditions/scaling for a named scale. */
    public static long scaleMultiplier(String scale) {
        if (scale == null) {
            return 1L;
        }
        return switch (scale) {
            case "plasma_ionizing", "plasmaIonizing", "tokamak" -> plasmaPerOre();
            case "cracking", "stellarator" -> crackingRatio();
            case "leaching" -> leachingMultiplier();
            case "dissolving", "dissolution" -> dissolvingMultiplier();
            case "injecting", "injection" -> injectingMultiplier();
            case "purifying", "purification" -> purifyingMultiplier();
            case "enriching", "enrichment" -> enrichingMultiplier();
            case "reprocessing" -> reprocessingRatio();
            case "grinding" -> grindingRatio();
            case "adsorption" -> adsorptionMultiplier();
            case "oleum_dissolving", "oleumDissolving" -> oleumDissolvingMultiplier();
            case "oleum_ratio", "oleumRatio" -> oleumDissolvingRatio();
            case "none", "" -> 1L;
            default -> 1L;
        };
    }

    public static boolean isScaleEnabled(String scale) {
        return scaleMultiplier(scale) > 0L;
    }

    /** Effective grinding ratio; if either extra-line ratio is 0, the whole line is disabled. */
    public static long grindingRatio() {
        long reprocessing = get(REPROCESSING_RATIO, reprocessingRatioEarly);
        long grinding = get(GRINDING_RATIO, grindingRatioEarly);
        return reprocessing <= 0L || grinding <= 0L ? 0L : Math.max(0L, grinding);
    }

    /** Early fallback for grinding ratio (before the common config loads). */
    public static long grindingRatioEarly() {
        return Math.max(0L, grindingRatioEarly);
    }

    /** Effective reprocessing ratio; if either extra-line ratio is 0, the whole line is disabled. */
    public static long reprocessingRatio() {
        long reprocessing = get(REPROCESSING_RATIO, reprocessingRatioEarly);
        long grinding = get(GRINDING_RATIO, grindingRatioEarly);
        return reprocessing <= 0L || grinding <= 0L ? 0L : Math.max(0L, reprocessing);
    }

    /** Early fallback for reprocessing ratio (before the common config loads). */
    public static long reprocessingRatioEarly() {
        return Math.max(0L, reprocessingRatioEarly);
    }

    /** Leaching multiplier (1 ore -> N dirty crystals); 0 disables ore-start recipes. */
    public static long leachingMultiplier() {
        return Math.max(0L, get(LEACHING_MULTIPLIER, 25L));
    }

    public static long enrichingMultiplier() {
        return Math.max(0L, get(ENRICHING_MULTIPLIER, 2L));
    }

    public static long purifyingMultiplier() {
        return Math.max(0L, get(PURIFYING_MULTIPLIER, 3L));
    }

    public static long injectingMultiplier() {
        return Math.max(0L, get(INJECTING_MULTIPLIER, 4L));
    }

    public static long dissolvingMultiplier() {
        return Math.max(0L, get(DISSOLVING_MULTIPLIER, 5L));
    }

    /** Seawater adsorption multiplier (M_s); independent from the other ratios. */
    public static long adsorptionMultiplier() {
        return Math.max(0L, get(ADSORPTION_MULTIPLIER, 4L));
    }

    /** Oleum entry multiplier (M_o); independent from the other ratios. */
    public static long oleumDissolvingMultiplier() {
        return Math.max(0L, get(OLEUM_DISSOLVING_MULTIPLIER, 10L));
    }

    /** Oleum dirty-crystal ratio (R_o); independent from the other ratios. */
    public static long oleumDissolvingRatio() {
        return Math.max(0L, get(OLEUM_DISSOLVING_RATIO, 2L));
    }

    /**
     * Normalize the zero-value multiplier interlocks (plasma/cracking and reprocessing/grinding),
     * writing corrected zero values into the loaded config. Returns true if anything changed.
     * Non-zero values are never rounded or migrated.
     */
    public static boolean normalizeLoadedConfig() {
        if (!SPEC.isLoaded()) {
            return false;
        }
        boolean changed = false;

        long plasmaRaw = getRaw(PLASMA_IONIZING_MULTIPLIER, 325L);
        long crackingRaw = getRaw(CRACKING_RATIO, 10L);
        long plasma = plasmaRaw;
        long cracking = crackingRaw;
        if (plasmaRaw <= 0L || crackingRaw <= 0L) {
            plasma = 0L;
            cracking = 0L;
        }
        changed |= setIfChanged(PLASMA_IONIZING_MULTIPLIER, plasmaRaw, plasma);
        changed |= setIfChanged(CRACKING_RATIO, crackingRaw, cracking);

        long reprocessingRaw = getRaw(REPROCESSING_RATIO, 10L);
        long grindingRaw = getRaw(GRINDING_RATIO, 2L);
        long reprocessing = reprocessingRaw;
        long grinding = grindingRaw;
        if (reprocessingRaw <= 0L || grindingRaw <= 0L) {
            reprocessing = 0L;
            grinding = 0L;
        }
        changed |= setIfChanged(REPROCESSING_RATIO, reprocessingRaw, reprocessing);
        changed |= setIfChanged(GRINDING_RATIO, grindingRaw, grinding);

        if (changed) {
            SPEC.afterReload();
            MPPLMod.LOGGER.info("[mppl] Normalized ore multipliers: plasmaIonizing={} crackingRatio={} reprocessingRatio={} grindingRatio={}",
                    plasma, cracking, reprocessing, grinding);
        }
        return changed;
    }

    private static boolean setIfChanged(ModConfigSpec.LongValue value, long current, long wanted) {
        if (current == wanted) {
            return false;
        }
        value.set(wanted);
        value.clearCache();
        return true;
    }

    /** Normalize and persist after the config has been loaded or reloaded. */
    public static void onConfigLoading(ModConfigEvent.Loading event) {
        normalizeAndSave(event.getConfig());
    }

    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        normalizeAndSave(event.getConfig());
    }

    private static void normalizeAndSave(ModConfig config) {
        if (!MPPLMod.MODID.equals(config.getModId()) || config.getType() != ModConfig.Type.COMMON) {
            return;
        }
        if (normalizingConfig) {
            return;
        }
        normalizingConfig = true;
        try {
            if (normalizeLoadedConfig()) {
                SPEC.save();
            }
        } finally {
            normalizingConfig = false;
        }
    }

    /** Large async array speed multiplier; speed upgrades multiply this further. */
    public static double largeChemicalAsyncSpeedMultiplier() {
        try {
            return Math.max(0.1D, LARGE_CHEMICAL_ASYNC_SPEED_MULTIPLIER.get());
        } catch (Throwable ignored) {
            return 4.0D;
        }
    }

    /** Worker capacity of a chemical async array. */
    public static int chemicalAsyncWorkerCapacity() {
        try {
            return Math.min(1024, Math.max(1, CHEMICAL_ASYNC_WORKER_CAPACITY.get()));
        } catch (Throwable ignored) {
            return 64;
        }
    }

    /** Per-machine async operation budget per tick. */
    public static int chemicalAsyncMaxOperationsPerTick() {
        try {
            return Math.max(1, CHEMICAL_ASYNC_MAX_OPERATIONS_PER_TICK.get());
        } catch (Throwable ignored) {
            return 1_024;
        }
    }

    /** Server-wide async operation budget per tick. */
    public static int chemicalAsyncServerMaxOperationsPerTick() {
        try {
            return Math.max(1, CHEMICAL_ASYNC_SERVER_MAX_OPERATIONS_PER_TICK.get());
        } catch (Throwable ignored) {
            return 4_096;
        }
    }

    private MPPLConfig() {
    }
}
