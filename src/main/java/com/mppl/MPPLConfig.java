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

    private static boolean normalizingConfig;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("General settings").push("general");
        RECIPE_OUTPUT_PRIORITY = builder
                .comment("Priority list of item namespaces when resolving tagged recipe outputs: earlier entries win; unlisted namespaces come later; this mod is always the final fallback.")
                .defineList("recipeOutputPriority", List.of("minecraft", "kubejs", "alltheores", "neoecoae", "modern_industrialization"), s -> s instanceof String);
        ORE_BLACKLIST = builder
                .comment("Ore blacklist: ore ids in this list do not register this mod's processing recipes and intermediate products. An ore is also disabled when every source mod in its source-mod set is listed in modOreBlacklist. Use this mod's internal ids (for example iron, copper, desh). Restart required. Default empty.")
                .defineList("oreBlacklist", List.of(), o -> o instanceof String);
        MOD_ORE_BLACKLIST = builder
                .comment("Mod ore blacklist: mod ids whose ores are disabled when all source mods of an ore are listed here. Default includes adastraplanets (its 23 ores are disabled by default); the 3 ad_astra ores are unaffected. Restart required.")
                .defineList("modOreBlacklist", DEFAULT_MOD_ORE_BLACKLIST, o -> o instanceof String);
        builder.pop();

        builder.comment("Machine values (energy is in J; Mekanism displays FE = J × 4/10, so 320000 J = 128000 FE).").push("machines");
        BASE_TICKS = builder.comment("Base ticks per operation (speed upgrades shorten this; configured values are capped for tick scheduling at the int limit).")
                .defineInRange("baseTicks", 200L, 1L, Long.MAX_VALUE);
        COMPRESSION_AMOUNT = builder.comment("Global compressed-item batch size: this many matching intermediate items become one compressed item, and one compressed item decompresses into this many items. Max int.")
                .defineInRange("compressionAmount", 10_000L, 1L, Integer.MAX_VALUE);
        FACTORY_USAGE = builder.comment("Leaching factory energy usage per tick (same for all tiers).")
                .defineInRange("factoryUsage", 800L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_USAGE = builder.comment("Single leaching chamber energy usage per tick.")
                .defineInRange("singleChamberUsage", 200L, 0L, Long.MAX_VALUE);
        GRINDER_USAGE = builder.comment("Single grinder energy usage per tick (matches Mekanism's Combiner, default 50 J/t).")
                .defineInRange("grinderUsage", 50L, 0L, Long.MAX_VALUE);
        GRINDER_STORAGE = builder.comment("Single grinder energy storage (matches Mekanism's Combiner, default 40000 J).")
                .defineInRange("grinderStorage", 40_000L, 0L, Long.MAX_VALUE);
        MACHINE_STORAGE = builder.comment("Machine storage base in J (4 FE = 10 J; Mekanism displays FE = J × 4/10): single chamber = this value, leaching factories = processes × this value. Default 320000 J = 128000 FE.")
                .defineInRange("machineStorage", 320_000L, 0L, Long.MAX_VALUE);
        SINGLE_CHAMBER_TANK_CAPACITY = builder.comment("Single leaching chamber fluid/chemical tank capacity (mB); leaching factories scale by processes (squared for MEKE/EME tiers).")
                .defineInRange("singleChamberTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        TOKAMAK_TANK_CAPACITY = builder.comment("Miniature tokamak tank capacity (mB, one input and one output; default 10000).")
                .defineInRange("tokamakTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        STELLARATOR_TANK_CAPACITY = builder.comment("Miniature stellarator tank capacity (mB; default 10000).")
                .defineInRange("stellaratorTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        REACTOR_USAGE = builder.comment("Miniature tokamak / stellarator energy usage per tick.")
                .defineInRange("reactorUsage", 800L, 0L, Long.MAX_VALUE);
        REACTOR_STORAGE = builder.comment("Miniature tokamak / stellarator energy storage.")
                .defineInRange("reactorStorage", 1_280_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_USAGE = builder.comment("Infinite ore reprocessing factory energy usage per tick (same for all tiers; baseline is the MekanismElements single machine).")
                .defineInRange("reprocessingUsage", 500L, 0L, Long.MAX_VALUE);
        REPROCESSING_STORAGE = builder.comment("Infinite ore reprocessing factory storage base (J): factories = processes × this value.")
                .defineInRange("reprocessingStorage", 40_000L, 0L, Long.MAX_VALUE);
        REPROCESSING_TANK_CAPACITY = builder.comment("Infinite ore reprocessing factory tank capacity base (mB): factories = this value × processes (squared for MEKE/EME tiers).")
                .defineInRange("reprocessingTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_USAGE = builder.comment("Adsorption factory energy usage per active operation per tick (J; the MekanismElements single separator baseline is 500 J/t).")
                .defineInRange("adsorptionFactoryUsage", 500L, 0L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_STORAGE = builder.comment("Adsorption factory energy storage base (J): factories = processes × this value.")
                .defineInRange("adsorptionFactoryStorage", 40_000L, 0L, Long.MAX_VALUE);
        ADSORPTION_FACTORY_TANK_CAPACITY = builder.comment("Adsorption factory fluid/chemical tank capacity base (mB): factories = this value × processes (squared for MEKE/EME tiers).")
                .defineInRange("adsorptionFactoryTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_USAGE = builder.comment("Chemical async processing array energy usage per active virtual infusing process per tick (J; speed upgrades increase power draw).")
                .defineInRange("chemicalAsyncUsage", 800L, 0L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_STORAGE = builder.comment("Chemical async processing array energy storage (J; 4 FE = 10 J).")
                .defineInRange("chemicalAsyncStorage", 1_280_000L, 0L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_TANK_CAPACITY = builder.comment("Capacity of each input/intermediate/output chemical tank in the chemical async processing array (mB; default 10000).")
                .defineInRange("chemicalAsyncTankCapacity", 10_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_USAGE = builder.comment("Large chemical async processing array energy usage per tick (matches MekMM's Large Chemical Infuser; default 100 J/t).")
                .defineInRange("largeChemicalAsyncUsage", 100L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_STORAGE = builder.comment("Large chemical async processing array energy storage (matches MekMM's Large Chemical Infuser; default 4096000 J).")
                .defineInRange("largeChemicalAsyncStorage", 4_096_000L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY = builder.comment("Large chemical async processing array input/intermediate tank capacity (matches MekMM's Large Chemical Infuser; default 5000000 mB).")
                .defineInRange("largeChemicalAsyncInputTankCapacity", 5_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_OUTPUT_TANK_CAPACITY = builder.comment("Large chemical async processing array output tank capacity (matches MekMM's Large Chemical Infuser; default 10000000 mB).")
                .defineInRange("largeChemicalAsyncOutputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_ASYNC_SPEED_MULTIPLIER = builder.comment("Base operations constant for the large chemical async array (matches MekMM's Large Chemical Infuser baseOperations; default 4.0). Large speed factor = this value × max(1, speed upgrades) × 2^speed upgrades; default 8 upgrades gives 8192×, no upgrades gives 4×. This also determines the base batch-merge factor.")
                .defineInRange("largeChemicalAsyncSpeedMultiplier", 4.0D, 0.1D, 64.0D);
        LARGE_CHEMICAL_WASHER_USAGE = builder.comment("Large chemical washer energy usage per tick (matches MekMM's Large Chemical Infuser; default 100 J/t).")
                .defineInRange("largeChemicalWasherUsage", 100L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_STORAGE = builder.comment("Large chemical washer energy storage (matches MekMM's Large Chemical Infuser; default 4096000 J).")
                .defineInRange("largeChemicalWasherStorage", 4_096_000L, 0L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_FLUID_TANK_CAPACITY = builder.comment("Large chemical washer fluid input tank capacity (default 10000000 mB; existing configs are not auto-migrated).")
                .defineInRange("largeChemicalWasherFluidTankCapacity", 10_000_000L, 1L, Integer.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_CHEMICAL_INPUT_TANK_CAPACITY = builder.comment("Large chemical washer chemical input (dirty slurry) tank capacity (default 10000000 mB; existing configs are not auto-migrated).")
                .defineInRange("largeChemicalWasherChemicalInputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        LARGE_CHEMICAL_WASHER_OUTPUT_TANK_CAPACITY = builder.comment("Large chemical washer chemical output (clean slurry) tank capacity (default 10000000 mB).")
                .defineInRange("largeChemicalWasherOutputTankCapacity", 10_000_000L, 1L, Long.MAX_VALUE);
        INTEGRATED_ORE_OUTPUT_ROWS = builder.comment("Number of rows n in the integrated machine's 9×n output buffer (min 6, default 6, max 1024; the GUI shows two rows and scrolls). Re-enter the world/server after changing this; reducing n discards items in removed slots.")
                .defineInRange("integratedOreOutputRows", 6, 6, 1024);
        INTEGRATED_ORE_TANK_BASE_CAPACITY = builder.comment("Base capacity (mB) of every integrated-machine tank (external reagent and internal intermediate); internal = base × P_min², external reagent = base × P_min² × N_min. Default 10000.")
                .defineInRange("integratedOreTankBaseCapacity", 10_000L, 1L, Long.MAX_VALUE);
        INTEGRATED_ORE_USAGE = builder.comment("Integrated ore processing system fixed base energy usage (J/t; the machine's own upgrades apply per Mekanism's standard rules).")
                .defineInRange("integratedOreProcessingUsage", 15_000L, 0L, Long.MAX_VALUE);
        INTEGRATED_ORE_STORAGE = builder.comment("Integrated ore processing system fixed base energy storage (J; the machine's own energy upgrades are allowed).")
                .defineInRange("integratedOreProcessingStorage", 10_240_000_000L, 0L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_TICKS_PER_OPERATION = builder.comment("Base ticks per equivalent chemical infusing operation (default 1, matching Mekanism's Chemical Infuser; speed upgrades shorten this).")
                .defineInRange("chemicalAsyncTicksPerOperation", 1, 1, Integer.MAX_VALUE);
        CHEMICAL_ASYNC_MAX_DEPTH = builder.comment("Maximum recipe-tree expansion depth at runtime (deeper plans are skipped).")
                .defineInRange("chemicalAsyncMaxDepth", 16, 1, 256);
        CHEMICAL_ASYNC_MAX_OPS_PER_BATCH = builder.comment("Maximum total operations in one minimal integer batch; also the batch output (mB) cap used to prevent lcm explosion.")
                .defineInRange("chemicalAsyncMaxOpsPerBatch", 100_000L, 1L, Long.MAX_VALUE);
        CHEMICAL_ASYNC_MAX_INPUT_CHEMICALS = builder.comment("Maximum number of leaf input chemicals; the machine has 10 input tanks and takes min(config, 10).")
                .defineInRange("chemicalAsyncMaxInputChemicals", 10, 1, 64);
        CHEMICAL_ASYNC_VARIANT_LIMIT = builder.comment("Maximum number of plan variants kept per target.")
                .defineInRange("chemicalAsyncVariantLimit", 16, 1, 256);
        CHEMICAL_ASYNC_MAX_NODES_PER_PLAN = builder.comment("Maximum number of recipe nodes in one plan.")
                .defineInRange("chemicalAsyncMaxNodesPerPlan", 128, 1, 1024);
        CHEMICAL_ASYNC_WORKER_CAPACITY = builder.comment("Worker capacity of each chemical async processing array (default 64). The machine enables only the workers required by the current minimal-balance plan; the default can cover aqua regia's 51 operations with headroom. Restart the game/tile reload after changing this value.")
                .defineInRange("chemicalAsyncWorkerCapacity", 64, 1, 1024);
        CHEMICAL_ASYNC_MAX_OPERATIONS_PER_TICK = builder.comment("Per-machine operation budget per tick shared by all workers of a chemical async processing array (default 1024). Completed operations above this budget are throttled; speed upgrades beyond the budget do not increase throughput.")
                .defineInRange("chemicalAsyncMaxOperationsPerTick", 1_024, 1, 1_048_576);
        CHEMICAL_ASYNC_SERVER_MAX_OPERATIONS_PER_TICK = builder.comment("Server-wide operation budget per tick shared by all chemical async processing arrays (default 4096). The budget is divided fairly between active arrays; arrays that cannot run are throttled instead of freezing the server. Tune after profiling.")
                .defineInRange("chemicalAsyncServerMaxOperationsPerTick", 4_096, 1, 16_777_216);
        builder.pop();

        builder.comment("General ore line (ore -> plasma -> pellet -> dirty crystal -> dirty slurry -> clean slurry -> crystal -> shard -> clump -> dirty dust). A Multiplier key set to 0 disables only recipes that consume ore/raw ore/raw ore blocks; intermediate products and their processing recipes remain. Plasma Ionizing Multiplier and Cracking Ratio are linked: if either is 0, both are treated as 0. Corrected values are written back to this file. Restart the game to rebuild recipes and JEI/creative visibility after changing multipliers.")
                .push(GENERAL_ORE_LINE);
        PLASMA_IONIZING_MULTIPLIER = builder.comment("Plasma ionizing multiplier: base multiplier on the plasma line (default 325). Final ore output = this × every R value appearing on the line (the plasma line always includes crackingRatio). It no longer needs to be a multiple of crackingRatio and is not rounded. Set to 0 to disable the ore/raw-ore/raw-block recipes leading to plasma; plasma chemicals remain registered but are hidden from JEI. Setting this or crackingRatio to 0 forces both to 0 and writes the result back. Existing config values are not migrated automatically.")
                .defineInRange("plasmaIonizingMultiplier", 325L, 0L, Long.MAX_VALUE);
        CRACKING_RATIO = builder.comment("Cracking ratio: fragments per pellet. Set to 0 to also disable cracking, plasma -> pellet and fragment -> dirty crystal recipes, and hide fragments, pellets and per-ore plasma chemicals from JEI and the creative tabs; dirty crystals remain visible. Setting this or plasmaIonizingMultiplier to 0 forces both to 0 and writes the result back.")
                .defineInRange("crackingRatio", 10L, 0L, Long.MAX_VALUE);
        LEACHING_MULTIPLIER = builder.comment("Leaching multiplier: dirty crystals per ore (including the direct ore/raw-ore/raw-block route). Set to 0 to disable only the ore/raw-ore/raw-block recipes; intermediate recipes such as fragment -> crystal remain.")
                .defineInRange("leachingMultiplier", 25L, 0L, Long.MAX_VALUE);
        DISSOLVING_MULTIPLIER = builder.comment("Mekanism dissolution chamber multiplier: dirty slurry per ore (overrides Mekanism recipes; each unit is 200 mB). Set to 0 to disable only the ore/raw-ore/raw-block recipes; intermediate recipes remain.")
                .defineInRange("dissolvingMultiplier", 5L, 0L, Long.MAX_VALUE);
        INJECTING_MULTIPLIER = builder.comment("Mekanism injection chamber multiplier: shards per ore (overrides Mekanism recipes). Set to 0 to disable only the ore/raw-ore/raw-block recipes; intermediate recipes remain.")
                .defineInRange("injectingMultiplier", 4L, 0L, Long.MAX_VALUE);
        PURIFYING_MULTIPLIER = builder.comment("Mekanism purification chamber multiplier: clumps per ore (overrides Mekanism recipes). Set to 0 to disable only the ore/raw-ore/raw-block recipes; intermediate recipes remain.")
                .defineInRange("purifyingMultiplier", 3L, 0L, Long.MAX_VALUE);
        ENRICHING_MULTIPLIER = builder.comment("Mekanism enrichment chamber multiplier: dust per ore (overrides Mekanism recipes). Set to 0 to disable only the ore/raw-ore/raw-block recipes; intermediate recipes remain, including dirty dust -> dust.")
                .defineInRange("enrichingMultiplier", 2L, 0L, Long.MAX_VALUE);
        builder.pop();

        builder.comment("Extra ore line (dirty dust -> halogen-containing dust -> dense dust -> dust). This line is optional: dirty dust can also be enriched directly 1:1 into dust. Reprocessing Ratio and Grinding Ratio are linked: if either is 0, both are treated as 0 and the whole extra line, including dense dust -> dust 1:1 enrichment, is disabled. Intermediates are still registered but hidden from JEI and the creative tabs. Corrected values are written back. A game restart is required after changing these ratios.")
                .push(EXTRA_ORE_LINE);
        REPROCESSING_RATIO = builder.comment("Reprocessing ratio: halogen-containing dust per dirty dust (catalyst: 1000 mB gaseous seawater). Set to 0 to disable the whole extra line (linked with grindingRatio); intermediates remain registered but hidden.")
                .defineInRange("reprocessingRatio", 10L, 0L, Long.MAX_VALUE);
        GRINDING_RATIO = builder.comment("Grinding ratio: dense dust per halogen-containing dust + sandleaf dust. Set to 0 to disable the whole extra line, including dense dust -> dust 1:1 enrichment (linked with reprocessingRatio); dense dust block/item remain registered but hidden.")
                .defineInRange("grindingRatio", 2L, 0L, Long.MAX_VALUE);
        ADSORPTION_MULTIPLIER = builder.comment("Seawater adsorption multiplier (M_s): dirty slurry units per seawater adsorption operation (200 mB each). Default 4. 0 disables only the seawater -> dirty slurry recipes; adsorbents remain registered and visible. Independent from all other ratios.")
                .defineInRange("adsorptionMultiplier", 4L, 0L, Long.MAX_VALUE);
        OLEUM_DISSOLVING_MULTIPLIER = builder.comment("Oleum entry multiplier (M_o): dirty slurry units per ore/raw ore/raw block dissolved with oleum (200 mB each). Default 10. 0 disables only the oleum ore/raw/raw-block recipes; oleum remains registered and visible.")
                .defineInRange("oleumDissolvingMultiplier", 10L, 0L, Long.MAX_VALUE);
        OLEUM_DISSOLVING_RATIO = builder.comment("Oleum ratio (R_o): dirty slurry units per dirty crystal dissolved with oleum (200 mB each). Default 2. 0 disables only the oleum dirty-crystal recipe; oleum remains registered and visible.")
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
     * Migrate the old single {@code [multipliers]} section into the two new sections.
     * Runs before the common config is registered so old values are not lost.
     */
    private static void migrateLegacyMultiplierKeys() {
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
            MPPLMod.LOGGER.info("[mppl] Migrated {} legacy multiplier key(s) into generalOreLine/extraOreLine", moved);
        }
    }

    /** Load the ore/mod blacklists and early ratio fallbacks before the common config is loaded. */
    public static void loadOreDictionaryEarly() {
        migrateLegacyMultiplierKeys();
        List<String> oreBlacklist = List.of();
        List<String> modBlacklist = DEFAULT_MOD_ORE_BLACKLIST;
        Path file = FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                CommentedConfig config = new TomlParser().parse(reader);
                Object oreRaw = config.get("general.oreBlacklist");
                Object modRaw = config.get("general.modOreBlacklist");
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
