package com.mppl.registration;

import com.mppl.MPPLConfig;
import net.minecraft.world.level.block.entity.BlockEntityType;

import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.content.OreKind;
import com.mppl.content.compression.CompressedData;
import com.mppl.content.compression.CompressionCatalog;
import com.mppl.content.compression.CompressionType;
import com.mppl.content.item.CompressedBlockItem;
import com.mppl.content.item.CompressedItem;
import com.mppl.content.item.IntegratedModuleItem;
import com.mppl.content.item.MPPLAnimatedNameBlockItem;
import com.mppl.content.item.MPPLAnimatedNameItem;
import com.mppl.content.item.GuideItem;
import com.mppl.content.item.VoidGaugeDropperItem;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedModules;
import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
import com.mppl.content.tile.TileEntityDarkMatterDetector;
import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityAdvancedSeawaterPump;
import com.mppl.content.tile.TileEntityBlackHoleHorizonCompressor;
import com.mppl.content.tile.TileEntityCasualityCrackingFactory;
import com.mppl.content.tile.TileEntityCasualityCrashingFactory;
import com.mppl.content.tile.TileEntityCasualityCrystallizingFactory;
import com.mppl.content.tile.TileEntityCasualityDissolvingFactory;
import com.mppl.content.tile.TileEntityCasualityEnrichingFactory;
import com.mppl.content.tile.TileEntityCasualityInjectingFactory;
import com.mppl.content.tile.TileEntityCasualityLeachingFactory;
import com.mppl.content.tile.TileEntityCasualityPlasmaIonizingFactory;
import com.mppl.content.tile.TileEntityCasualityPurifyingFactory;
import com.mppl.content.tile.TileEntityCasualityWashingFactory;
import com.mppl.content.tile.TileEntityCasualityGrindingFactory;
import com.mppl.content.tile.TileEntityCasualityReprocessingFactory;
import com.mppl.content.tile.TileEntityCasualitySmeltingFactory;
import com.mppl.content.tile.TileEntityWhiteHoleHorizonDecompressor;
import com.mppl.content.tile.TileEntityLargeChemicalWasher;
import com.mppl.content.tile.TileEntityMiniatureStellarator;
import com.mppl.content.tile.TileEntityRadioisotopeThermoelectricGenerator;
import com.mppl.content.tile.TileEntityPlasmaIonizer;
import com.mppl.recipe.ExtractingRecipe;
import com.mppl.recipe.ExtractingRecipeSerializer;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.ProcessingRecipeSerializer;
import mekanism.api.Upgrade;
import mekanism.api.chemical.Chemical;
import mekanism.api.text.ILangEntry;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeEnergy;
import mekanism.common.block.attribute.AttributeStateFacing;
import mekanism.common.block.attribute.AttributeTier;
import mekanism.common.block.attribute.AttributeUpgradeable;
import mekanism.common.block.attribute.Attributes;
import mekanism.common.block.prefab.BlockTile;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.attachments.containers.chemical.ChemicalTanksBuilder;
import mekanism.common.attachments.containers.fluid.FluidTanksBuilder;
import mekanism.common.attachments.containers.item.ItemSlotsBuilder;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.ChemicalDeferredRegister;
import mekanism.common.registration.impl.ContainerTypeDeferredRegister;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import mekanism.common.registration.impl.DeferredChemical;
import mekanism.common.registration.impl.ItemDeferredRegister;
import mekanism.common.registration.impl.ItemRegistryObject;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.attachments.containers.chemical.ChemicalTanksBuilder;
import mekanism.common.attachments.containers.fluid.FluidTanksBuilder;
import mekanism.common.config.MekanismConfig;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.util.ColorRGBA;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** 所有注册项集中在这里 */
public final class MPPLRegistration {

    public static final String MODID = "mekanism_processing_line_extension";

    private static final boolean MEK_ENERGISTICS_LOADED = net.neoforged.fml.ModList.get().isLoaded("mekenergistics");

    private static BlockEntityType.BlockEntitySupplier<TileEntityLeachingFactory> factoryTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.factoryTileSupplier();
        }
        return TileEntityLeachingFactory::new;
    }

    private static BlockEntityType.BlockEntitySupplier<TileEntityChemicalAsyncProcessor> chemicalAsyncTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.chemicalAsyncTileSupplier();
        }
        return TileEntityChemicalAsyncProcessor::new;
    }

    private static BlockEntityType.BlockEntitySupplier<com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor>
    largeChemicalAsyncTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.largeChemicalAsyncTileSupplier();
        }
        return com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor::new;
    }

    private static BlockEntityType.BlockEntitySupplier<TileEntityIntegratedOreProcessor> integratedOreTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.integratedOreTileSupplier();
        }
        return TileEntityIntegratedOreProcessor::new;
    }

    private static BlockEntityType.BlockEntitySupplier<TileEntityPlasmaIonizer> plasmaTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.plasmaTileSupplier();
        }
        return TileEntityPlasmaIonizer::new;
    }

    private static BlockEntityType.BlockEntitySupplier<TileEntityMiniatureStellarator> stellaratorTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.stellaratorTileSupplier();
        }
        return TileEntityMiniatureStellarator::new;
    }

    /** Block ids passed to Mek-Energistics' SPI registration during mod construction. */
    public static java.util.List<ResourceLocation> mePatternAutomationBlockIds() {
        java.util.List<ResourceLocation> ids = new ArrayList<>();
        for (ExtractingTier tier : ExtractingTier.values()) {
            if (!tier.isAvailable() || !tier.hasTileEntity()) {
                continue;
            }
            ids.add(ResourceLocation.fromNamespaceAndPath(MODID, tier.blockName()));
            if (tier.isFactory()) {
                for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR,
                        FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING,
                        FactorySeries.ADSORPTION}) {
                    ids.add(ResourceLocation.fromNamespaceAndPath(MODID, tier.blockName(series)));
                }
            }
        }
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "miniature_tokamak"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "miniature_stellarator"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "grinder"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "chemical_asynchronous_processing_factory"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "large_chemical_asynchronous_processing_factory"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "integrated_ore_processing_system"));
        return ids;
    }

    private static final BlockBehaviour.Properties PROPS = BlockBehaviour.Properties.of()
            .strength(3.5F)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL);

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    /** 用 Mekanism 的注册器：ItemRegistryObject 会自动挂能力与物品附件（原生 Shift 详情依赖它） */
    public static final ItemDeferredRegister ITEMS = new ItemDeferredRegister(MODID);
    public static final ChemicalDeferredRegister CHEMICALS = new ChemicalDeferredRegister(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompressedData>> COMPRESSED_DATA =
            DATA_COMPONENTS.registerComponentType("compressed_data",
                    builder -> builder.persistent(CompressedData.CODEC)
                            .networkSynchronized(CompressedData.STREAM_CODEC));

    public static final TileEntityTypeDeferredRegister TILES = new TileEntityTypeDeferredRegister(MODID);
    public static final ContainerTypeDeferredRegister CONTAINERS = new ContainerTypeDeferredRegister(MODID);

    // ---- 化学品 ----
    public static DeferredChemical<Chemical> OLEUM;
    public static DeferredChemical<Chemical> HIGH_PURITY_XENON;
    public static DeferredChemical<Chemical> DARK_MATTER;
    public static DeferredChemical<Chemical> STRONTIUM_90;
    public static DeferredChemical<Chemical> AMERICIUM_241;
    public static DeferredChemical<Chemical> SCULK_MATTER;
    public static final Map<String, ItemRegistryObject<Item>> ORE_ADSORBENT = new LinkedHashMap<>();
    public static ItemRegistryObject<Item> CRYOGENIC_ADSORBENT;
    public static ItemRegistryObject<Item> GRAVITY_ALLOY;
    public static ItemRegistryObject<Item> EVENT_HORIZON_CONTROL_CIRCUIT;
    public static ItemRegistryObject<Item> ENRICHED_SCULK_CLUSTER;
    public static ItemRegistryObject<Item> REFINED_SCULK_INGOT;
    /** Generic compressed-item set: one item per intermediate category, ore stored in the component. */
    public static final Map<String, ItemRegistryObject<? extends Item>> COMPRESSED_ITEMS = new LinkedHashMap<>();
    public static DeferredBlock<Block> COMPRESSED_DENSE_DUST_BLOCK;
    public static DeferredBlock<Block> COMPRESSED_ORE_BLOCK;
    public static final mekanism.common.registration.impl.FluidDeferredRegister FLUIDS =
            new mekanism.common.registration.impl.FluidDeferredRegister(MODID);
    public static mekanism.common.registration.impl.FluidRegistryObject<
            mekanism.common.registration.impl.FluidDeferredRegister.MekanismFluidType,
            net.neoforged.neoforge.fluids.BaseFlowingFluid.Source,
            net.neoforged.neoforge.fluids.BaseFlowingFluid.Flowing,
            net.minecraft.world.level.block.LiquidBlock,
            net.minecraft.world.item.BucketItem> HIGH_PURITY_LIQUID_XENON;

    // ---- 每种矿物的中间产物：<ore>_plasma / <ore>_pellet / <ore>_fragment / dirty_<ore>_crystal ----
    // ---- 每种矿物的中间产物：<ore>_plasma / <ore>_pellet / <ore>_fragment / dirty_<ore>_crystal ----
    public static final Map<String, DeferredChemical<Chemical>> ORE_PLASMA = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_PELLET = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_FRAGMENT = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_CRYSTAL = new LinkedHashMap<>();
    // 新矿种管线：本模组注册的 Mek 原生中间产物 + 污浊/纯净浆液
    public static final Map<String, ItemRegistryObject<Item>> ORE_CLUMP = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_SHARD = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_NATIVE_CRYSTAL = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_DIRTY_DUST = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<Item>> ORE_DUST = new LinkedHashMap<>();
    /** 1.2.0 研磨系列：每种矿的致密粉（c:dense_dusts/<ore>）。 */
    public static final Map<String, ItemRegistryObject<Item>> ORE_DENSE_DUST = new LinkedHashMap<>();
    /** 再处理产物/研磨原料：含卤<矿物>粉（c:halogen_remaining_dusts/<ore>）；再处理系数为 0 时不注册。 */
    public static final Map<String, ItemRegistryObject<Item>> ORE_HALOGEN_DUST = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<Block>> ORE_DENSE_DUST_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredChemical<Chemical>> ORE_DIRTY_SLURRY = new LinkedHashMap<>();
    public static final Map<String, DeferredChemical<Chemical>> ORE_CLEAN_SLURRY = new LinkedHashMap<>();

    // ---- 浸出工厂（18 级） ----
    public static final Map<ExtractingTier, DeferredBlock<Block>> MACHINES = new EnumMap<>(ExtractingTier.class);
    public static final Map<ExtractingTier, ItemRegistryObject<BlockItem>> MACHINE_ITEMS = new EnumMap<>(ExtractingTier.class);
    public static final Map<ExtractingTier, TileEntityTypeRegistryObject<TileEntityLeachingFactory>> TILE_TYPES =
            new EnumMap<>(ExtractingTier.class);
    /** 方块 -> 等级（tile 用来判断自己是哪一级，单体机器没有 AttributeTier） */
    public static final Map<Block, ExtractingTier> BLOCK_TO_TIER = new HashMap<>();
    private static final Map<ExtractingTier, Machine<TileEntityLeachingFactory>> BLOCK_TYPES =
            new EnumMap<>(ExtractingTier.class);

    // ---- 新工厂系列（高能反应 / 等离子化 / 无限矿石再处理） ----
    public static final Map<FactorySeries, Map<ExtractingTier, DeferredBlock<Block>>> FACTORY_MACHINES =
            new EnumMap<>(FactorySeries.class);
    public static final Map<FactorySeries, Map<ExtractingTier, ItemRegistryObject<BlockItem>>> FACTORY_ITEMS =
            new EnumMap<>(FactorySeries.class);
    public static final Map<FactorySeries, Map<ExtractingTier, TileEntityTypeRegistryObject<TileEntityLeachingFactory>>> FACTORY_TILE_TYPES =
            new EnumMap<>(FactorySeries.class);
    public static final Map<Block, FactorySeries> BLOCK_TO_SERIES = new HashMap<>();
    private static final Map<FactorySeries, Map<ExtractingTier, Machine<TileEntityLeachingFactory>>> FACTORY_BLOCK_TYPES =
            new EnumMap<>(FactorySeries.class);

    public static final ContainerTypeRegistryObject<com.mppl.inventory.LeachingFactoryContainer> CONTAINER =
            CONTAINERS.register("chemical_leaching_chamber", TileEntityLeachingFactory.class,
                    (id, inv, tile) -> new com.mppl.inventory.LeachingFactoryContainer(id, inv, tile));

    // ---- 玩偶（doll_658 测试玩偶 + doll_659..doll_670 十二个囚犯玩偶） ----
    public static final Map<String, DeferredBlock<Block>> DOLLS = new LinkedHashMap<>();
    public static final Map<String, ItemRegistryObject<BlockItem>> DOLL_ITEMS = new LinkedHashMap<>();

    // ---- 微缩托卡马克 ----
    public static DeferredBlock<Block> PLASMA_IONIZER;
    public static ItemRegistryObject<BlockItem> PLASMA_IONIZER_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityPlasmaIonizer> PLASMA_IONIZER_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityPlasmaIonizer>> PLASMA_IONIZER_CONTAINER;
    private static Machine<TileEntityPlasmaIonizer> plasmaIonizerType;

    // ---- 微缩仿星器 ----
    public static DeferredBlock<Block> STELLARATOR;
    public static ItemRegistryObject<BlockItem> STELLARATOR_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityMiniatureStellarator> STELLARATOR_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityMiniatureStellarator>> STELLARATOR_CONTAINER;
    private static Machine<TileEntityMiniatureStellarator> stellaratorType;

    // ---- 化学品异步处理工厂（单体机，运行时展开 chemical_infusing 配方树） ----
    public static DeferredBlock<Block> CHEMICAL_ASYNC;
    public static ItemRegistryObject<BlockItem> CHEMICAL_ASYNC_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityChemicalAsyncProcessor> CHEMICAL_ASYNC_TILE;
    public static ContainerTypeRegistryObject<com.mppl.inventory.ChemicalAsyncProcessorContainer> CHEMICAL_ASYNC_CONTAINER;
    private static Machine<TileEntityChemicalAsyncProcessor> chemicalAsyncType;

    // ---- 大型化学品异步处理工厂（3×3×3，控制器 + 自动 bounding block） ----
    public static DeferredBlock<Block> LARGE_CHEMICAL_ASYNC;
    public static ItemRegistryObject<BlockItem> LARGE_CHEMICAL_ASYNC_ITEM;
    public static TileEntityTypeRegistryObject<com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor> LARGE_CHEMICAL_ASYNC_TILE;
    private static Machine<com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor> largeChemicalAsyncType;

    // ---- 大型化学清洗机（3×3×3，10M 水 + 10M 污浊浆液 → 10M 纯净浆液，带容器物品槽） ----
    public static DeferredBlock<Block> LARGE_CHEMICAL_WASHER;
    public static ItemRegistryObject<BlockItem> LARGE_CHEMICAL_WASHER_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityLargeChemicalWasher> LARGE_CHEMICAL_WASHER_TILE;
    public static ContainerTypeRegistryObject<com.mppl.inventory.LargeChemicalWasherContainer> LARGE_CHEMICAL_WASHER_CONTAINER;
    private static Machine<TileEntityLargeChemicalWasher> largeChemicalWasherType;

    // ---- 1.2.0 second batch machines ----
    public static DeferredBlock<Block> ADVANCED_SEAWATER_PUMP;
    public static ItemRegistryObject<BlockItem> ADVANCED_SEAWATER_PUMP_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityAdvancedSeawaterPump> ADVANCED_SEAWATER_PUMP_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityAdvancedSeawaterPump>>
            ADVANCED_SEAWATER_PUMP_CONTAINER;
    private static Machine<TileEntityAdvancedSeawaterPump> advancedSeawaterPumpType;

    public static DeferredBlock<Block> DARK_MATTER_DETECTOR;
    public static ItemRegistryObject<BlockItem> DARK_MATTER_DETECTOR_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityDarkMatterDetector> DARK_MATTER_DETECTOR_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityDarkMatterDetector>>
            DARK_MATTER_DETECTOR_CONTAINER;
    private static Machine<TileEntityDarkMatterDetector> darkMatterDetectorType;

    public static DeferredBlock<Block> RADIOISOTOPE_THERMOELECTRIC_GENERATOR;
    public static ItemRegistryObject<BlockItem> RADIOISOTOPE_THERMOELECTRIC_GENERATOR_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityRadioisotopeThermoelectricGenerator>
            RADIOISOTOPE_THERMOELECTRIC_GENERATOR_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityRadioisotopeThermoelectricGenerator>>
            RADIOISOTOPE_THERMOELECTRIC_GENERATOR_CONTAINER;
    private static Machine<TileEntityRadioisotopeThermoelectricGenerator> radioisotopeGeneratorType;

    // ---- 1.2.0 third batch: §3-2 compression machines ----
    public static DeferredBlock<Block> BLACK_HOLE_HORIZON_COMPRESSOR;
    public static ItemRegistryObject<BlockItem> BLACK_HOLE_HORIZON_COMPRESSOR_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityBlackHoleHorizonCompressor> BLACK_HOLE_HORIZON_COMPRESSOR_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityBlackHoleHorizonCompressor>>
            BLACK_HOLE_HORIZON_COMPRESSOR_CONTAINER;
    private static Machine<TileEntityBlackHoleHorizonCompressor> blackHoleHorizonCompressorType;

    public static DeferredBlock<Block> WHITE_HOLE_HORIZON_DECOMPRESSOR;
    public static ItemRegistryObject<BlockItem> WHITE_HOLE_HORIZON_DECOMPRESSOR_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityWhiteHoleHorizonDecompressor> WHITE_HOLE_HORIZON_DECOMPRESSOR_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityWhiteHoleHorizonDecompressor>>
            WHITE_HOLE_HORIZON_DECOMPRESSOR_CONTAINER;
    private static Machine<TileEntityWhiteHoleHorizonDecompressor> whiteHoleHorizonDecompressorType;

    // ---- 1.2.2 §3-3: causality plasma ionizing factory ----
    public static DeferredBlock<Block> CASUALITY_PLASMA_IONIZING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_PLASMA_IONIZING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityPlasmaIonizingFactory>
            CASUALITY_PLASMA_IONIZING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityPlasmaIonizingFactory>>
            CASUALITY_PLASMA_IONIZING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityPlasmaIonizingFactory> casualityPlasmaIonizingFactoryType;

    // ---- 1.2.0 third batch §3-3: first casuality factory prototype (Enriching) ----
    public static DeferredBlock<Block> CASUALITY_ENRICHING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_ENRICHING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityEnrichingFactory> CASUALITY_ENRICHING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityEnrichingFactory>>
            CASUALITY_ENRICHING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityEnrichingFactory> casualityEnrichingFactoryType;

    public static DeferredBlock<Block> CASUALITY_SMELTING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_SMELTING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualitySmeltingFactory> CASUALITY_SMELTING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualitySmeltingFactory>>
            CASUALITY_SMELTING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualitySmeltingFactory> casualitySmeltingFactoryType;

    public static DeferredBlock<Block> CASUALITY_GRINDING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_GRINDING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityGrindingFactory> CASUALITY_GRINDING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityGrindingFactory>>
            CASUALITY_GRINDING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityGrindingFactory> casualityGrindingFactoryType;

    public static DeferredBlock<Block> CASUALITY_REPROCESSING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_REPROCESSING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityReprocessingFactory> CASUALITY_REPROCESSING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityReprocessingFactory>>
            CASUALITY_REPROCESSING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityReprocessingFactory> casualityReprocessingFactoryType;

    public static DeferredBlock<Block> CASUALITY_CRACKING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_CRACKING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityCrackingFactory> CASUALITY_CRACKING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityCrackingFactory>>
            CASUALITY_CRACKING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityCrackingFactory> casualityCrackingFactoryType;

    public static DeferredBlock<Block> CASUALITY_CRASHING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_CRASHING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityCrashingFactory> CASUALITY_CRASHING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityCrashingFactory>>
            CASUALITY_CRASHING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityCrashingFactory> casualityCrashingFactoryType;

    public static DeferredBlock<Block> CASUALITY_PURIFYING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_PURIFYING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityPurifyingFactory> CASUALITY_PURIFYING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityPurifyingFactory>>
            CASUALITY_PURIFYING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityPurifyingFactory> casualityPurifyingFactoryType;

    public static DeferredBlock<Block> CASUALITY_INJECTING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_INJECTING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityInjectingFactory> CASUALITY_INJECTING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityInjectingFactory>>
            CASUALITY_INJECTING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityInjectingFactory> casualityInjectingFactoryType;

    public static DeferredBlock<Block> CASUALITY_LEACHING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_LEACHING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityLeachingFactory> CASUALITY_LEACHING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityLeachingFactory>>
            CASUALITY_LEACHING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityLeachingFactory> casualityLeachingFactoryType;

    public static DeferredBlock<Block> CASUALITY_DISSOLVING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_DISSOLVING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityDissolvingFactory> CASUALITY_DISSOLVING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityDissolvingFactory>>
            CASUALITY_DISSOLVING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityDissolvingFactory> casualityDissolvingFactoryType;

    public static DeferredBlock<Block> CASUALITY_WASHING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_WASHING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityWashingFactory> CASUALITY_WASHING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityWashingFactory>>
            CASUALITY_WASHING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityWashingFactory> casualityWashingFactoryType;

    public static DeferredBlock<Block> CASUALITY_CRYSTALLIZING_FACTORY;
    public static ItemRegistryObject<BlockItem> CASUALITY_CRYSTALLIZING_FACTORY_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityCasualityCrystallizingFactory> CASUALITY_CRYSTALLIZING_FACTORY_TILE;
    public static ContainerTypeRegistryObject<MekanismTileContainer<TileEntityCasualityCrystallizingFactory>>
            CASUALITY_CRYSTALLIZING_FACTORY_CONTAINER;
    private static Machine<TileEntityCasualityCrystallizingFactory> casualityCrystallizingFactoryType;

    // ---- 集成矿物处理系统（1.3.0：5×2×3，10 个真实机器槽 + 5 条原矿入口路线） ----
    public static DeferredBlock<Block> INTEGRATED_ORE_PROCESSING_SYSTEM;
    public static ItemRegistryObject<BlockItem> INTEGRATED_ORE_PROCESSING_SYSTEM_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityIntegratedOreProcessor> INTEGRATED_ORE_PROCESSING_SYSTEM_TILE;
    public static ContainerTypeRegistryObject<com.mppl.inventory.IntegratedOreProcessorContainer>
            INTEGRATED_ORE_PROCESSING_SYSTEM_CONTAINER;
    private static Machine<TileEntityIntegratedOreProcessor> integratedOreProcessorType;
    /** 独立处理模块物品：工厂模块、单机模块和反质子合成模块；不依赖 ExtractingTier 或工厂方块是否注册。 */
    public static final Map<String, ItemRegistryObject<IntegratedModuleItem>> MODULE_ITEMS = new LinkedHashMap<>();

    // ---- 1.2.0：钨保底 / 富集钨 / 钨钢 / 砂叶 ----
    /**
     * 是否启用本模组自己的钨系列物品、中间产物与处理配方。无论其它模组是否添加钨物品都启用；
     * 与其它模组钨物品的配方冲突交由 AlmostUnified 处理。钨矿世界生成仍由 biome_modifier
     * 中的外部来源条件单独控制。
     */
    public static boolean TUNGSTEN_FALLBACK_ACTIVE;
    public static DeferredBlock<Block> TUNGSTEN_ORE;
    public static DeferredBlock<Block> DEEPSLATE_TUNGSTEN_ORE;
    public static DeferredBlock<Block> RAW_TUNGSTEN_BLOCK;
    public static DeferredBlock<Block> TUNGSTEN_BLOCK;
    public static ItemRegistryObject<BlockItem> TUNGSTEN_ORE_ITEM;
    public static ItemRegistryObject<BlockItem> DEEPSLATE_TUNGSTEN_ORE_ITEM;
    public static ItemRegistryObject<BlockItem> RAW_TUNGSTEN_BLOCK_ITEM;
    public static ItemRegistryObject<BlockItem> TUNGSTEN_BLOCK_ITEM;
    public static ItemRegistryObject<Item> RAW_TUNGSTEN;
    public static ItemRegistryObject<Item> TUNGSTEN_INGOT;
    public static ItemRegistryObject<Item> TUNGSTEN_NUGGET;
    /** 始终注册：富集钨物品/化学品、钨钢系列、砂叶与砂叶粉。 */
    public static ItemRegistryObject<Item> ENRICHED_TUNGSTEN;
    public static DeferredChemical<Chemical> TUNGSTEN_CHEMICAL;
    public static ItemRegistryObject<Item> TUNGSTEN_STEEL_DUST;
    public static ItemRegistryObject<Item> TUNGSTEN_STEEL_INGOT;
    public static ItemRegistryObject<Item> TUNGSTEN_STEEL_NUGGET;
    public static DeferredBlock<Block> TUNGSTEN_STEEL_BLOCK;
    public static ItemRegistryObject<BlockItem> TUNGSTEN_STEEL_BLOCK_ITEM;
    public static DeferredBlock<com.mppl.content.block.MPPLDescriptionBlock> TUNGSTEN_STEEL_CASING;
    public static ItemRegistryObject<BlockItem> TUNGSTEN_STEEL_CASING_ITEM;
    public static ItemRegistryObject<VoidGaugeDropperItem> VOID_GAUGE_DROPPER;
    public static ItemRegistryObject<GuideItem> GUIDE_ITEM;
    // ---- 钴系列（与钨系列的基础物品一一对应） ----
    public static DeferredBlock<Block> COBALT_ORE;
    public static DeferredBlock<Block> DEEPSLATE_COBALT_ORE;
    public static DeferredBlock<Block> RAW_COBALT_BLOCK;
    public static DeferredBlock<Block> COBALT_BLOCK;
    public static ItemRegistryObject<BlockItem> COBALT_ORE_ITEM;
    public static ItemRegistryObject<BlockItem> DEEPSLATE_COBALT_ORE_ITEM;
    public static ItemRegistryObject<BlockItem> RAW_COBALT_BLOCK_ITEM;
    public static ItemRegistryObject<BlockItem> COBALT_BLOCK_ITEM;
    public static ItemRegistryObject<Item> RAW_COBALT;
    public static ItemRegistryObject<Item> COBALT_INGOT;
    public static ItemRegistryObject<Item> COBALT_NUGGET;
    public static ItemRegistryObject<Item> ENRICHED_COBALT;
    public static DeferredChemical<Chemical> COBALT_CHEMICAL;
    public static DeferredBlock<Block> SANDLEAF;
    public static ItemRegistryObject<BlockItem> SANDLEAF_ITEM;
    public static ItemRegistryObject<Item> SANDLEAF_DUST;
    public static ItemRegistryObject<Item> ETERNAL_SANDLEAF_DUST;
    /** 单体研磨机（模板几何取自 mekmm 压模工厂，GUI 参考 Mek 融合机）。 */
    public static DeferredBlock<Block> GRINDER;
    public static ItemRegistryObject<BlockItem> GRINDER_ITEM;
    public static TileEntityTypeRegistryObject<TileEntityLeachingFactory> GRINDER_TILE;
    private static Machine<TileEntityLeachingFactory> grinderType;

    /** 浸出系列配方类型。 */
    public static final DeferredHolder<RecipeType<?>, RecipeType<ExtractingRecipe>> LEACHING_TYPE =
            RECIPE_TYPES.register("leaching",
                    () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(MODID, "leaching")));

    public static final DeferredHolder<RecipeSerializer<?>, ExtractingRecipeSerializer> LEACHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("leaching", ExtractingRecipeSerializer::new);

    /** 仿星器 / 高能反应系列配方类型。 */
    public static final DeferredHolder<RecipeType<?>, RecipeType<ProcessingRecipe>> CRACKING_TYPE =
            RECIPE_TYPES.register("cracking",
                    () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(MODID, "cracking")));

    public static final DeferredHolder<RecipeSerializer<?>, ProcessingRecipeSerializer> CRACKING_SERIALIZER =
            RECIPE_SERIALIZERS.register("cracking",
                    () -> new ProcessingRecipeSerializer(MPPLRegistration.CRACKING_TYPE::get));

    /** 研磨系列配方类型：1 矿粉 + 1 砂叶粉 → 致密粉。 */
    public static final DeferredHolder<RecipeType<?>, RecipeType<com.mppl.recipe.GrindingRecipe>> GRINDING_TYPE =
            RECIPE_TYPES.register("grinding",
                    () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(MODID, "grinding")));

    public static final DeferredHolder<RecipeSerializer<?>, com.mppl.recipe.GrindingRecipeSerializer> GRINDING_SERIALIZER =
            RECIPE_SERIALIZERS.register("grinding", com.mppl.recipe.GrindingRecipeSerializer::new);

    /** 托卡马克 / 等离子化系列配方类型。 */
    public static final DeferredHolder<RecipeType<?>, RecipeType<ProcessingRecipe>> PLASMA_IONIZING_TYPE =
            RECIPE_TYPES.register("plasma_ionizing",
                    () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(MODID, "plasma_ionizing")));

    public static final DeferredHolder<RecipeSerializer<?>, ProcessingRecipeSerializer> PLASMA_IONIZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("plasma_ionizing",
                    () -> new ProcessingRecipeSerializer(MPPLRegistration.PLASMA_IONIZING_TYPE::get));

    // 新矿种管线：Mek 原生配方的标签输出/倍率缩放版本
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicEnrichingRecipe>> TAG_ENRICHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_enriching", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.itemToTaggedOutput(com.mppl.recipe.tagged.TaggedEnrichingRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicCrushingRecipe>> TAG_CRUSHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_crushing", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.itemToTaggedOutput(com.mppl.recipe.tagged.TaggedCrushingRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicPurifyingRecipe>> TAG_PURIFYING_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_purifying", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.itemChemicalToTaggedOutput(com.mppl.recipe.tagged.TaggedPurifyingRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicInjectingRecipe>> TAG_INJECTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_injecting", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.itemChemicalToTaggedOutput(com.mppl.recipe.tagged.TaggedInjectingRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicChemicalCrystallizerRecipe>> TAG_CRYSTALLIZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_crystallizing", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.crystallizing(com.mppl.recipe.tagged.TaggedCrystallizingRecipe::new));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<? extends mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe>> TAG_DISSOLUTION_SERIALIZER =
            RECIPE_SERIALIZERS.register("tag_dissolution", () -> com.mppl.recipe.tagged.TaggedRecipeSerializers.dissolution(com.mppl.recipe.tagged.ScaledDissolutionRecipe::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID))
                    .icon(() -> new ItemStack((MACHINES.containsKey(ExtractingTier.BASIC) ? MACHINES.get(ExtractingTier.BASIC) : MACHINES.get(ExtractingTier.SINGLE)).get()))
                    .displayItems((params, output) -> {
                        // 创造栏最前：钨系列、钴系列、钨钢系列、砂叶系列（位于化学浸出室之前）。
                        if (TUNGSTEN_FALLBACK_ACTIVE) {
                            output.accept(TUNGSTEN_ORE_ITEM.get());
                            output.accept(DEEPSLATE_TUNGSTEN_ORE_ITEM.get());
                            output.accept(RAW_TUNGSTEN_BLOCK_ITEM.get());
                            output.accept(RAW_TUNGSTEN.get());
                            output.accept(TUNGSTEN_INGOT.get());
                            output.accept(TUNGSTEN_NUGGET.get());
                            output.accept(TUNGSTEN_BLOCK_ITEM.get());
                        }
                        output.accept(ENRICHED_TUNGSTEN.get());
                        // 钴系列：位于钨系列与钨钢系列之间，物品与钨系列的基础物品一一对应。
                        output.accept(COBALT_ORE_ITEM.get());
                        output.accept(DEEPSLATE_COBALT_ORE_ITEM.get());
                        output.accept(RAW_COBALT_BLOCK_ITEM.get());
                        output.accept(RAW_COBALT.get());
                        output.accept(COBALT_INGOT.get());
                        output.accept(COBALT_NUGGET.get());
                        output.accept(COBALT_BLOCK_ITEM.get());
                        output.accept(ENRICHED_COBALT.get());
                        output.accept(TUNGSTEN_STEEL_DUST.get());
                        output.accept(TUNGSTEN_STEEL_INGOT.get());
                        output.accept(TUNGSTEN_STEEL_NUGGET.get());
                        output.accept(TUNGSTEN_STEEL_BLOCK_ITEM.get());
                        output.accept(TUNGSTEN_STEEL_CASING_ITEM.get());
                        output.accept(VOID_GAUGE_DROPPER.get());
                        output.accept(SANDLEAF_ITEM.get());
                        output.accept(SANDLEAF_DUST.get());
                        output.accept(ETERNAL_SANDLEAF_DUST.get());
                        output.accept(CRYOGENIC_ADSORBENT.get());
                        output.accept(HIGH_PURITY_LIQUID_XENON.getBucket().get());
                        output.accept(GRAVITY_ALLOY.get());
                        output.accept(EVENT_HORIZON_CONTROL_CIRCUIT.get());
                        output.accept(ENRICHED_SCULK_CLUSTER.get());
                        output.accept(REFINED_SCULK_INGOT.get());
                        for (CompressionType type : CompressionType.values()) {
                            ItemStack compressed = CompressionCatalog.displayStack(type);
                            if (!compressed.isEmpty()) {
                                output.accept(compressed);
                            }
                        }

                        // 排序：先单体浸出室，再工厂按 Mek 4 / EM 5 / MEKE 4 / EME 4
                        output.accept(MACHINE_ITEMS.get(ExtractingTier.SINGLE).get());
                        output.accept(PLASMA_IONIZER_ITEM.get());
                        output.accept(STELLARATOR_ITEM.get());
                        output.accept(GRINDER_ITEM.get());
                        output.accept(CHEMICAL_ASYNC_ITEM.get());
                        output.accept(LARGE_CHEMICAL_ASYNC_ITEM.get());
                        output.accept(LARGE_CHEMICAL_WASHER_ITEM.get());
                        output.accept(ADVANCED_SEAWATER_PUMP_ITEM.get());
                        output.accept(DARK_MATTER_DETECTOR_ITEM.get());
                        output.accept(RADIOISOTOPE_THERMOELECTRIC_GENERATOR_ITEM.get());
                        output.accept(BLACK_HOLE_HORIZON_COMPRESSOR_ITEM.get());
                        output.accept(WHITE_HOLE_HORIZON_DECOMPRESSOR_ITEM.get());
                        output.accept(CASUALITY_PLASMA_IONIZING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_CRACKING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_LEACHING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_DISSOLVING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_WASHING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_CRYSTALLIZING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_INJECTING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_PURIFYING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_CRASHING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_REPROCESSING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_GRINDING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_ENRICHING_FACTORY_ITEM.get());
                        output.accept(CASUALITY_SMELTING_FACTORY_ITEM.get());
                        output.accept(INTEGRATED_ORE_PROCESSING_SYSTEM_ITEM.get());
                        ExtractingTier.factoryTiersInDisplayOrder().forEach(tier -> {
                            ItemRegistryObject<BlockItem> item = MACHINE_ITEMS.get(tier);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        });
                        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING, FactorySeries.ADSORPTION}) {
                            Map<ExtractingTier, ItemRegistryObject<BlockItem>> seriesItems = FACTORY_ITEMS.get(series);
                            if (seriesItems == null) {
                                continue;
                            }
                            ExtractingTier.factoryTiersInDisplayOrder().forEach(tier -> {
                                ItemRegistryObject<BlockItem> item = seriesItems.get(tier);
                                if (item != null) {
                                    output.accept(item.get());
                                }
                            });
                        }

                        // 玩偶（仅创造栏，无配方）
                        DOLL_ITEMS.values().forEach(item -> output.accept(item.get()));

                        // 主创造栏末尾：GuideME 可用时才显示指南物品（物品本身始终注册以保持注册表一致）。
                        if (com.mppl.compat.guideme.GuideCompat.isAvailable() && GUIDE_ITEM != null) {
                            output.accept(GUIDE_ITEM.get());
                        }
                    })
                    .build());

    /** 新“更多中间产物”页签：球/残片/污浊晶体/含卤粉/致密粉；批次 2 的吸附网应在最前。 */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ORE_INTERMEDIATES_TAB =
            TABS.register("ore_intermediates", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID + ".ore_intermediates"))
                    .icon(() -> new ItemStack(oreIntermediatesIcon()))
                    .displayItems((params, output) -> {
                        // 每种矿：本模组吸附剂 -> 矿球 -> 残片 -> 污浊晶体 -> 含卤粉 -> 致密粉。
                        boolean showPellets = MPPLConfig.pelletRatio() > 0L && MPPLConfig.crackingRatio() > 0L;
                        boolean showFragments = showPellets;
                        boolean showExtraLine = MPPLConfig.grindingRatio() > 0L;
                        ORE_PLASMA.keySet().forEach(ore -> {
                            ItemRegistryObject<Item> adsorbent = ORE_ADSORBENT.get(ore);
                            if (adsorbent != null) {
                                output.accept(adsorbent.get());
                            }
                            if (showPellets) {
                                output.accept(ORE_PELLET.get(ore).get());
                            }
                            if (showFragments) {
                                output.accept(ORE_FRAGMENT.get(ore).get());
                            }
                            output.accept(ORE_CRYSTAL.get(ore).get());
                            if (showExtraLine) {
                                ItemRegistryObject<Item> halogenDust = ORE_HALOGEN_DUST.get(ore);
                                if (halogenDust != null) {
                                    output.accept(halogenDust.get());
                                }
                                ItemRegistryObject<Item> denseDust = ORE_DENSE_DUST.get(ore);
                                if (denseDust != null) {
                                    output.accept(denseDust.get());
                                }
                            }
                        });
                        // 没有污浊水晶条目的矿（例如外部提供钨时的致密粉）放在末尾兜底；
                        // 同一矿的含卤粉仍排在其致密粉之前。额外线关闭时整组隐藏。
                        ORE_DENSE_DUST.forEach((ore, item) -> {
                            if (showExtraLine && !ORE_PLASMA.containsKey(ore)) {
                                ItemRegistryObject<Item> halogenDust = ORE_HALOGEN_DUST.get(ore);
                                if (halogenDust != null) {
                                    output.accept(halogenDust.get());
                                }
                                output.accept(item.get());
                            }
                        });
                    })
                    .build());

    /** 原“更多中间产物”页签改名后的原版中间产物页签（clump/shard/crystal/dirty_dust/dust）。 */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MORE_INTERMEDIATES_TAB =
            TABS.register("more_intermediates", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID + ".more_intermediates"))
                    .icon(() -> new ItemStack(moreIntermediatesIcon()))
                    .displayItems((params, output) -> {
                        for (OreKind ore : OreKind.values()) {
                            if (!ore.ownNativeIntermediates()) {
                                continue;
                            }
                            String oreId = ore.id();
                            if (ORE_CLUMP.containsKey(oreId)) {
                                output.accept(ORE_CLUMP.get(oreId).get());
                                output.accept(ORE_SHARD.get(oreId).get());
                                output.accept(ORE_NATIVE_CRYSTAL.get(oreId).get());
                                output.accept(ORE_DIRTY_DUST.get(oreId).get());
                                output.accept(ORE_DUST.get(oreId).get());
                            }
                        }
                    })
                    .build());

    /** 独立创造栏：全部处理模块（工厂 / 单机 / 反质子合成），无配方，仅创造模式获取。 */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MODULES_TAB =
            TABS.register("modules", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MODID + ".modules"))
                    .icon(() -> new ItemStack(moduleTabIcon()))
                    .displayItems((params, output) -> {
                        for (IntegratedModuleSpec spec : IntegratedModules.all()) {
                            ItemRegistryObject<IntegratedModuleItem> item = MODULE_ITEMS.get(spec.id());
                            if (item != null) {
                                output.accept(item.get());
                            }
                        }
                    })
                    .build());

    private static Item oreIntermediatesIcon() {
        if (!ORE_PELLET.isEmpty()) {
            return ORE_PELLET.values().iterator().next().get();
        }
        if (!ORE_CRYSTAL.isEmpty()) {
            return ORE_CRYSTAL.values().iterator().next().get();
        }
        return moreIntermediatesIcon();
    }

    private static Item moreIntermediatesIcon() {
        for (ItemRegistryObject<Item> item : ORE_CLUMP.values()) {
            return item.get();
        }
        if (!ORE_PELLET.isEmpty()) {
            return ORE_PELLET.values().iterator().next().get();
        }
        return MACHINE_ITEMS.get(ExtractingTier.SINGLE).get();
    }

    private static Item moduleTabIcon() {
        ItemRegistryObject<IntegratedModuleItem> icon = MODULE_ITEMS.get(IntegratedModules.ICON_ID);
        if (icon != null) {
            return icon.get();
        }
        return MACHINE_ITEMS.get(ExtractingTier.SINGLE).get();
    }

    /** 与化学清洗机完全一致的能量参数（运行时从 Mekanism 方块属性读取） */
    // 机器数值改由 MPPLConfig 提供（config/mekanism_processing_line_extension-common.toml）

    static {
        for (ExtractingTier tier : ExtractingTier.values()) {
            if (!tier.isAvailable()) {
                // 依赖的等级模组（EM/MEKE/EME）缺失时不注册该等级
                continue;
            }
            DeferredBlock<Block> block = BLOCKS.register(tier.blockName(), () -> {
                Block created = tier.hasTileEntity()
                        ? new BlockTile.BlockTileModel<>(blockType(tier), PROPS)
                        : new Block(PROPS);
                BLOCK_TO_TIER.put(created, tier);
                return created;
            });
            MACHINES.put(tier, block);
            ItemRegistryObject<BlockItem> registeredItem = ITEMS.register(tier.blockName(),
                    (Supplier<BlockItem>) () -> createItem(block.get(), tier));
            if (tier.hasTileEntity()) {
                registeredItem = addLeachingMachineContainers(registeredItem, tier);
            }
            MACHINE_ITEMS.put(tier, registeredItem);
            TILE_TYPES.put(tier, TILES.mekBuilder(block, factoryTileSupplier())
                    .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                    .build());
        }

        // 每种矿物的中间产物；钨在有外部来源时不注册自有中间产物，避免重复。
        for (OreKind ore : OreKind.values()) {
            if (!ore.usesOwnSeries() || !MPPLConfig.isOreEnabled(ore.id())) {
                continue;
            }
            ORE_PLASMA.put(ore.id(), CHEMICALS.register(ore.plasmaName(), 0xFF000000 | ore.tint()));
            ORE_ADSORBENT.put(ore.id(), ITEMS.register("adsorbent_" + ore.id(), () -> new Item(new Item.Properties())));
            ORE_PELLET.put(ore.id(), ITEMS.register(ore.pelletName(), () -> new Item(new Item.Properties())));
            ORE_FRAGMENT.put(ore.id(), ITEMS.register(ore.fragmentName(), () -> new Item(new Item.Properties())));
            ORE_CRYSTAL.put(ore.id(), ITEMS.register(ore.crystalName(), () -> new Item(new Item.Properties())));
            if (ore.ownNativeIntermediates()) {
                ORE_CLUMP.put(ore.id(), ITEMS.register(ore.clumpName(), () -> new Item(new Item.Properties())));
                ORE_SHARD.put(ore.id(), ITEMS.register(ore.shardName(), () -> new Item(new Item.Properties())));
                ORE_NATIVE_CRYSTAL.put(ore.id(), ITEMS.register(ore.nativeCrystalName(), () -> new Item(new Item.Properties())));
                ORE_DIRTY_DUST.put(ore.id(), ITEMS.register(ore.dirtyDustName(), () -> new Item(new Item.Properties())));
                ORE_DUST.put(ore.id(), ITEMS.register(ore.dustName(), () -> new Item(new Item.Properties())));
                ORE_DIRTY_SLURRY.put(ore.id(), CHEMICALS.register(ore.dirtySlurryName(), 0xFF000000 | ore.tint()));
                ORE_CLEAN_SLURRY.put(ore.id(), CHEMICALS.register(ore.cleanSlurryName(), 0xFF000000 | ore.tint()));
            }
        }

        // 研磨系列致密粉：始终注册为下落方块；grindingMultiplier=0 时只取消研磨配方。
        for (OreKind ore : OreKind.values()) {
            if (!ore.isAvailable() || !MPPLConfig.isOreEnabled(ore.id())) {
                continue;
            }
            DeferredBlock<Block> block = BLOCKS.register(ore.denseDustName(),
                    () -> new ColoredFallingBlock(new ColorRGBA(ore.tint()),
                            BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
            ORE_DENSE_DUST_BLOCKS.put(ore.id(), block);
            ORE_DENSE_DUST.put(ore.id(), ITEMS.register(ore.denseDustName(),
                    () -> new BlockItem(block.get(), new Item.Properties())));
        }

        // 再处理/研磨中间体：含卤矿物粉始终注册；Ratio 为 0 时仅在 JEI/创造栏隐藏。
        for (OreKind ore : OreKind.values()) {
            if (!ore.isAvailable() || !MPPLConfig.isOreEnabled(ore.id())) {
                continue;
            }
            ORE_HALOGEN_DUST.put(ore.id(), ITEMS.register(ore.halogenDustName(),
                    () -> new Item(new Item.Properties())));
        }

        // 玩偶：doll_658（测试玩偶）+ doll_659..doll_670（1..12 号囚犯）
        // 静态装饰方块，可含水；几何照抄 mekmm author_doll，皮肤由用户提供
        for (int i = 0; i <= 12; i++) {
            String dollId = "doll_" + (658 + i);
            DeferredBlock<Block> doll = BLOCKS.register(dollId, () -> new com.mppl.content.block.DollBlock(
                    BlockBehaviour.Properties.of()
                            .strength(1.0F)
                            .sound(SoundType.WOOL)
                            .noOcclusion()));
            DOLLS.put(dollId, doll);
            DOLL_ITEMS.put(dollId, ITEMS.register(dollId,
                    (Supplier<BlockItem>) () -> new BlockItem(doll.get(), new Item.Properties())));
        }

        // 微缩托卡马克
        PLASMA_IONIZER = BLOCKS.register("miniature_tokamak",
                () -> new BlockTile.BlockTileModel<>(plasmaIonizerBlockType(), PROPS));
        PLASMA_IONIZER_ITEM = addMachineContainers(ITEMS.register("miniature_tokamak",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(PLASMA_IONIZER.get())),
                2, 0, () -> 0, 2, () -> MPPLConfig.TOKAMAK_TANK_CAPACITY.get());
        PLASMA_IONIZER_TILE = TILES.mekBuilder(PLASMA_IONIZER, plasmaTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        PLASMA_IONIZER_CONTAINER = CONTAINERS.register("miniature_tokamak", TileEntityPlasmaIonizer.class);

        // 微缩仿星器
        STELLARATOR = BLOCKS.register("miniature_stellarator",
                () -> new BlockTile.BlockTileModel<>(stellaratorBlockType(), PROPS));
        STELLARATOR_ITEM = addMachineContainers(ITEMS.register("miniature_stellarator",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(STELLARATOR.get())),
                4, 0, () -> 0, 1, () -> MPPLConfig.STELLARATOR_TANK_CAPACITY.get());
        STELLARATOR_TILE = TILES.mekBuilder(STELLARATOR, stellaratorTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        STELLARATOR_CONTAINER = CONTAINERS.register("miniature_stellarator", TileEntityMiniatureStellarator.class);

        // 化学品异步处理工厂：单体机，9 输入罐 + 1 输出罐；独立于 MekMM 注册
        CHEMICAL_ASYNC = BLOCKS.register("chemical_asynchronous_processing_factory",
                () -> new BlockTile.BlockTileModel<>(chemicalAsyncBlockType(), PROPS));
        CHEMICAL_ASYNC_ITEM = addMachineContainers(ITEMS.register("chemical_asynchronous_processing_factory",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(CHEMICAL_ASYNC.get())),
                2, 0, () -> 0, 16, () -> MPPLConfig.CHEMICAL_ASYNC_TANK_CAPACITY.get());
        CHEMICAL_ASYNC_TILE = TILES.mekBuilder(CHEMICAL_ASYNC, chemicalAsyncTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CHEMICAL_ASYNC_CONTAINER = CONTAINERS.register("chemical_asynchronous_processing_factory",
                TileEntityChemicalAsyncProcessor.class,
                (id, inv, tile) -> new com.mppl.inventory.ChemicalAsyncProcessorContainer(id, inv, tile));

        // 大型化学品异步处理工厂：3×3×3，控制器在底面中心，bounding 块由 AttributeHasBounding 自动生成。
        LARGE_CHEMICAL_ASYNC = BLOCKS.register("large_chemical_asynchronous_processing_factory",
                () -> new BlockTile.BlockTileModel<>(largeChemicalAsyncBlockType(), PROPS));
        List<LongSupplier> largeChemicalTanks = new ArrayList<>();
        LongSupplier largeInputCapacity = () -> MPPLConfig.LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY.get();
        largeChemicalTanks.addAll(Collections.nCopies(10, largeInputCapacity));
        largeChemicalTanks.addAll(Collections.nCopies(5, largeInputCapacity));
        largeChemicalTanks.add(() -> MPPLConfig.LARGE_CHEMICAL_ASYNC_OUTPUT_TANK_CAPACITY.get());
        LARGE_CHEMICAL_ASYNC_ITEM = addMachineContainers(
                ITEMS.register("large_chemical_asynchronous_processing_factory",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(LARGE_CHEMICAL_ASYNC.get())),
                () -> 2, 0, () -> 0, largeChemicalTanks);
        LARGE_CHEMICAL_ASYNC_TILE = TILES.mekBuilder(LARGE_CHEMICAL_ASYNC,
                        largeChemicalAsyncTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();

        // 大型化学清洗机：3×3×3，带液体/化学品容器与能量物品槽，固定输入/输出/能量端口。
        LARGE_CHEMICAL_WASHER = BLOCKS.register("large_chemical_washer",
                () -> new BlockTile.BlockTileModel<>(largeChemicalWasherBlockType(), PROPS));
        LARGE_CHEMICAL_WASHER_ITEM = addMachineContainers(
                ITEMS.register("large_chemical_washer",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(LARGE_CHEMICAL_WASHER.get())),
                () -> 4, 1,
                () -> (int) Math.min(Integer.MAX_VALUE,
                        MPPLConfig.LARGE_CHEMICAL_WASHER_FLUID_TANK_CAPACITY.get()),
                List.of(() -> MPPLConfig.LARGE_CHEMICAL_WASHER_CHEMICAL_INPUT_TANK_CAPACITY.get(),
                        () -> MPPLConfig.LARGE_CHEMICAL_WASHER_OUTPUT_TANK_CAPACITY.get()));
        LARGE_CHEMICAL_WASHER_TILE = TILES.mekBuilder(LARGE_CHEMICAL_WASHER,
                        TileEntityLargeChemicalWasher::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        LARGE_CHEMICAL_WASHER_CONTAINER = CONTAINERS.register("large_chemical_washer",
                TileEntityLargeChemicalWasher.class,
                (id, inv, tile) -> new com.mppl.inventory.LargeChemicalWasherContainer(id, inv, tile));

        // 先进海水泵：单输出罐 50M mB，储能 4,096,000 J。
        ADVANCED_SEAWATER_PUMP = BLOCKS.register("advanced_seawater_pump",
                () -> new BlockTile.BlockTileModel<>(advancedSeawaterPumpBlockType(), PROPS));
        ADVANCED_SEAWATER_PUMP_ITEM = addMachineContainers(
                ITEMS.register("advanced_seawater_pump",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(ADVANCED_SEAWATER_PUMP.get())),
                3, 1, () -> 50_000_000, 0, () -> 0L);
        ADVANCED_SEAWATER_PUMP_TILE = TILES.mekBuilder(ADVANCED_SEAWATER_PUMP,
                        TileEntityAdvancedSeawaterPump::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        ADVANCED_SEAWATER_PUMP_CONTAINER = CONTAINERS.register("advanced_seawater_pump",
                TileEntityAdvancedSeawaterPump.class);

        // 暗物质探测器：高纯液态氙 10,000 mB -> 1 mB 暗物质（末地 x3），30 s 基准。
        DARK_MATTER_DETECTOR = BLOCKS.register("dark_matter_detector",
                () -> new BlockTile.BlockTileModel<>(darkMatterDetectorBlockType(), PROPS));
        DARK_MATTER_DETECTOR_ITEM = addMachineContainers(
                ITEMS.register("dark_matter_detector",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(DARK_MATTER_DETECTOR.get())),
                3, 1, () -> 10_000, 1, () -> 10_000L);
        DARK_MATTER_DETECTOR_TILE = TILES.mekBuilder(DARK_MATTER_DETECTOR,
                        TileEntityDarkMatterDetector::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        DARK_MATTER_DETECTOR_CONTAINER = CONTAINERS.register("dark_matter_detector",
                TileEntityDarkMatterDetector.class);

        // 两格高同位素热电机：燃料 50 mB/t -> 用尽核废料 50 mB/t 进入 GUI 废料罐。
        RADIOISOTOPE_THERMOELECTRIC_GENERATOR = BLOCKS.register("radioisotope_thermoelectric_generator",
                () -> new BlockTile.BlockTileModel<>(radioisotopeGeneratorBlockType(), PROPS));
        RADIOISOTOPE_THERMOELECTRIC_GENERATOR_ITEM = addMachineContainers(
                ITEMS.register("radioisotope_thermoelectric_generator",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(
                                RADIOISOTOPE_THERMOELECTRIC_GENERATOR.get())),
                2, 0, () -> 0, 2, () -> 10_000L);
        RADIOISOTOPE_THERMOELECTRIC_GENERATOR_TILE = TILES.mekBuilder(
                        RADIOISOTOPE_THERMOELECTRIC_GENERATOR,
                        TileEntityRadioisotopeThermoelectricGenerator::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        RADIOISOTOPE_THERMOELECTRIC_GENERATOR_CONTAINER = CONTAINERS.register(
                "radioisotope_thermoelectric_generator",
                TileEntityRadioisotopeThermoelectricGenerator.class);

        // 第三批 §3-2：压缩/解压两台单体机（机器合成配方留到收尾批次）。
        BLACK_HOLE_HORIZON_COMPRESSOR = BLOCKS.register("black_hole_horizon_compressor",
                () -> new BlockTile.BlockTileModel<>(blackHoleHorizonCompressorBlockType(), PROPS));
        BLACK_HOLE_HORIZON_COMPRESSOR_ITEM = addMachineContainers(
                ITEMS.register("black_hole_horizon_compressor",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(BLACK_HOLE_HORIZON_COMPRESSOR.get())),
                3, 0, () -> 0, 0, () -> 0L);
        BLACK_HOLE_HORIZON_COMPRESSOR_TILE = TILES.mekBuilder(BLACK_HOLE_HORIZON_COMPRESSOR,
                        TileEntityBlackHoleHorizonCompressor::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        BLACK_HOLE_HORIZON_COMPRESSOR_CONTAINER = CONTAINERS.register("black_hole_horizon_compressor",
                TileEntityBlackHoleHorizonCompressor.class);

        WHITE_HOLE_HORIZON_DECOMPRESSOR = BLOCKS.register("white_hole_horizon_decompressor",
                () -> new BlockTile.BlockTileModel<>(whiteHoleHorizonDecompressorBlockType(), PROPS));
        WHITE_HOLE_HORIZON_DECOMPRESSOR_ITEM = addMachineContainers(
                ITEMS.register("white_hole_horizon_decompressor",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(WHITE_HOLE_HORIZON_DECOMPRESSOR.get())),
                3, 0, () -> 0, 0, () -> 0L);
        WHITE_HOLE_HORIZON_DECOMPRESSOR_TILE = TILES.mekBuilder(WHITE_HOLE_HORIZON_DECOMPRESSOR,
                        TileEntityWhiteHoleHorizonDecompressor::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        WHITE_HOLE_HORIZON_DECOMPRESSOR_CONTAINER = CONTAINERS.register("white_hole_horizon_decompressor",
                TileEntityWhiteHoleHorizonDecompressor.class);

        CASUALITY_PLASMA_IONIZING_FACTORY = BLOCKS.register("casuality_plasma_ionizing_factory",
                () -> new BlockTile.BlockTileModel<>(casualityPlasmaIonizingFactoryBlockType(), PROPS));
        CASUALITY_PLASMA_IONIZING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_plasma_ionizing_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_PLASMA_IONIZING_FACTORY.get())),
                2, 0, () -> 0, 2, () -> TileEntityCasualityPlasmaIonizingFactory.TANK_CAPACITY);
        CASUALITY_PLASMA_IONIZING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_PLASMA_IONIZING_FACTORY,
                        TileEntityCasualityPlasmaIonizingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_PLASMA_IONIZING_FACTORY_CONTAINER = CONTAINERS.register("casuality_plasma_ionizing_factory",
                TileEntityCasualityPlasmaIonizingFactory.class);

        // 第三批 §3-3 首个因果律工厂（富集阶段）：只接受压缩中间产物，单线程。
        CASUALITY_ENRICHING_FACTORY = BLOCKS.register("casuality_enriching_factory",
                () -> new BlockTile.BlockTileModel<>(casualityEnrichingFactoryBlockType(), PROPS));
        CASUALITY_ENRICHING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_enriching_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_ENRICHING_FACTORY.get())),
                3, 0, () -> 0, 0, () -> 0L);
        CASUALITY_ENRICHING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_ENRICHING_FACTORY,
                        TileEntityCasualityEnrichingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_ENRICHING_FACTORY_CONTAINER = CONTAINERS.register("casuality_enriching_factory",
                TileEntityCasualityEnrichingFactory.class);

        CASUALITY_SMELTING_FACTORY = BLOCKS.register("casuality_smelting_factory",
                () -> new BlockTile.BlockTileModel<>(casualitySmeltingFactoryBlockType(), PROPS));
        CASUALITY_SMELTING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_smelting_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_SMELTING_FACTORY.get())),
                3, 0, () -> 0, 0, () -> 0L);
        CASUALITY_SMELTING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_SMELTING_FACTORY,
                        TileEntityCasualitySmeltingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_SMELTING_FACTORY_CONTAINER = CONTAINERS.register("casuality_smelting_factory",
                TileEntityCasualitySmeltingFactory.class);

        CASUALITY_GRINDING_FACTORY = BLOCKS.register("casuality_grinding_factory",
                () -> new BlockTile.BlockTileModel<>(casualityGrindingFactoryBlockType(), PROPS));
        CASUALITY_GRINDING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_grinding_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_GRINDING_FACTORY.get())),
                4, 0, () -> 0, 0, () -> 0L);
        CASUALITY_GRINDING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_GRINDING_FACTORY,
                        TileEntityCasualityGrindingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_GRINDING_FACTORY_CONTAINER = CONTAINERS.register("casuality_grinding_factory",
                TileEntityCasualityGrindingFactory.class);

        CASUALITY_REPROCESSING_FACTORY = BLOCKS.register("casuality_reprocessing_factory",
                () -> new BlockTile.BlockTileModel<>(casualityReprocessingFactoryBlockType(), PROPS));
        CASUALITY_REPROCESSING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_reprocessing_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_REPROCESSING_FACTORY.get())),
                4, 0, () -> 0, 1, () -> TileEntityCasualityReprocessingFactory.TANK_CAPACITY);
        CASUALITY_REPROCESSING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_REPROCESSING_FACTORY,
                        TileEntityCasualityReprocessingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_REPROCESSING_FACTORY_CONTAINER = CONTAINERS.register("casuality_reprocessing_factory",
                TileEntityCasualityReprocessingFactory.class);

        CASUALITY_CRACKING_FACTORY = BLOCKS.register("casuality_cracking_factory",
                () -> new BlockTile.BlockTileModel<>(casualityCrackingFactoryBlockType(), PROPS));
        CASUALITY_CRACKING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_cracking_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_CRACKING_FACTORY.get())),
                4, 0, () -> 0, 1, () -> TileEntityCasualityCrackingFactory.TANK_CAPACITY);
        CASUALITY_CRACKING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_CRACKING_FACTORY,
                        TileEntityCasualityCrackingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_CRACKING_FACTORY_CONTAINER = CONTAINERS.register("casuality_cracking_factory",
                TileEntityCasualityCrackingFactory.class);

        CASUALITY_CRASHING_FACTORY = BLOCKS.register("casuality_crashing_factory",
                () -> new BlockTile.BlockTileModel<>(casualityCrashingFactoryBlockType(), PROPS));
        CASUALITY_CRASHING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_crashing_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_CRASHING_FACTORY.get())),
                3, 0, () -> 0, 0, () -> 0L);
        CASUALITY_CRASHING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_CRASHING_FACTORY,
                        TileEntityCasualityCrashingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_CRASHING_FACTORY_CONTAINER = CONTAINERS.register("casuality_crashing_factory",
                TileEntityCasualityCrashingFactory.class);

        CASUALITY_PURIFYING_FACTORY = BLOCKS.register("casuality_purifying_factory",
                () -> new BlockTile.BlockTileModel<>(casualityPurifyingFactoryBlockType(), PROPS));
        CASUALITY_PURIFYING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_purifying_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_PURIFYING_FACTORY.get())),
                4, 0, () -> 0, 1, () -> TileEntityCasualityPurifyingFactory.TANK_CAPACITY);
        CASUALITY_PURIFYING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_PURIFYING_FACTORY,
                        TileEntityCasualityPurifyingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_PURIFYING_FACTORY_CONTAINER = CONTAINERS.register("casuality_purifying_factory",
                TileEntityCasualityPurifyingFactory.class);

        CASUALITY_INJECTING_FACTORY = BLOCKS.register("casuality_injecting_factory",
                () -> new BlockTile.BlockTileModel<>(casualityInjectingFactoryBlockType(), PROPS));
        CASUALITY_INJECTING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_injecting_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_INJECTING_FACTORY.get())),
                4, 0, () -> 0, 1, () -> TileEntityCasualityInjectingFactory.TANK_CAPACITY);
        CASUALITY_INJECTING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_INJECTING_FACTORY,
                        TileEntityCasualityInjectingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_INJECTING_FACTORY_CONTAINER = CONTAINERS.register("casuality_injecting_factory",
                TileEntityCasualityInjectingFactory.class);

        CASUALITY_LEACHING_FACTORY = BLOCKS.register("casuality_leaching_factory",
                () -> new BlockTile.BlockTileModel<>(casualityLeachingFactoryBlockType(), PROPS));
        CASUALITY_LEACHING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_leaching_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_LEACHING_FACTORY.get())),
                5, 1, () -> TileEntityCasualityLeachingFactory.FLUID_CAPACITY,
                1, () -> TileEntityCasualityLeachingFactory.TANK_CAPACITY);
        CASUALITY_LEACHING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_LEACHING_FACTORY,
                        TileEntityCasualityLeachingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_LEACHING_FACTORY_CONTAINER = CONTAINERS.register("casuality_leaching_factory",
                TileEntityCasualityLeachingFactory.class);

        CASUALITY_DISSOLVING_FACTORY = BLOCKS.register("casuality_dissolving_factory",
                () -> new BlockTile.BlockTileModel<>(casualityDissolvingFactoryBlockType(), PROPS));
        CASUALITY_DISSOLVING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_dissolving_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_DISSOLVING_FACTORY.get())),
                4, 0, () -> 0, 2, () -> TileEntityCasualityDissolvingFactory.TANK_CAPACITY);
        CASUALITY_DISSOLVING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_DISSOLVING_FACTORY,
                        TileEntityCasualityDissolvingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_DISSOLVING_FACTORY_CONTAINER = CONTAINERS.register("casuality_dissolving_factory",
                TileEntityCasualityDissolvingFactory.class);

        CASUALITY_WASHING_FACTORY = BLOCKS.register("casuality_washing_factory",
                () -> new BlockTile.BlockTileModel<>(casualityWashingFactoryBlockType(), PROPS));
        CASUALITY_WASHING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_washing_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_WASHING_FACTORY.get())),
                4, 1, () -> TileEntityCasualityWashingFactory.FLUID_CAPACITY,
                2, () -> TileEntityCasualityWashingFactory.TANK_CAPACITY);
        CASUALITY_WASHING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_WASHING_FACTORY,
                        TileEntityCasualityWashingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_WASHING_FACTORY_CONTAINER = CONTAINERS.register("casuality_washing_factory",
                TileEntityCasualityWashingFactory.class);

        CASUALITY_CRYSTALLIZING_FACTORY = BLOCKS.register("casuality_crystallizing_factory",
                () -> new BlockTile.BlockTileModel<>(casualityCrystallizingFactoryBlockType(), PROPS));
        CASUALITY_CRYSTALLIZING_FACTORY_ITEM = addMachineContainers(
                ITEMS.register("casuality_crystallizing_factory",
                        (Supplier<BlockItem>) () -> createBreathingMachineItem(CASUALITY_CRYSTALLIZING_FACTORY.get())),
                3, 0, () -> 0, 1, () -> TileEntityCasualityCrystallizingFactory.TANK_CAPACITY);
        CASUALITY_CRYSTALLIZING_FACTORY_TILE = TILES.mekBuilder(CASUALITY_CRYSTALLIZING_FACTORY,
                        TileEntityCasualityCrystallizingFactory::new)
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        CASUALITY_CRYSTALLIZING_FACTORY_CONTAINER = CONTAINERS.register("casuality_crystallizing_factory",
                TileEntityCasualityCrystallizingFactory.class);

        // 集成矿物处理系统：5×2×3，控制器在正面底层中心，其余 29 格自动 bounding。
        INTEGRATED_ORE_PROCESSING_SYSTEM = BLOCKS.register("integrated_ore_processing_system",
                () -> new BlockTile.BlockTileModel<>(integratedOreBlockType(), PROPS));
        INTEGRATED_ORE_PROCESSING_SYSTEM_ITEM = addMachineContainers(
                ITEMS.register("integrated_ore_processing_system",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(INTEGRATED_ORE_PROCESSING_SYSTEM.get())),
                MPPLRegistration::integratedNativeItemSlots,
                2, () -> 3_240_000,
                Collections.nCopies(10, () -> 3_240_000L));
        INTEGRATED_ORE_PROCESSING_SYSTEM_TILE = TILES.mekBuilder(INTEGRATED_ORE_PROCESSING_SYSTEM,
                        integratedOreTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        INTEGRATED_ORE_PROCESSING_SYSTEM_CONTAINER = CONTAINERS.register("integrated_ore_processing_system",
                TileEntityIntegratedOreProcessor.class,
                (id, inv, tile) -> new com.mppl.inventory.IntegratedOreProcessorContainer(id, inv, tile));

        // 处理模块：基础等级 / 单机 / 反质子始终注册；EM、MEKE、EME 工厂模块按
        // 来源模组存在性门控（与对应工厂方块一致）。
        for (IntegratedModuleSpec spec : IntegratedModules.all()) {
            if (!spec.isAvailable()) {
                continue;
            }
            MODULE_ITEMS.put(spec.id(), ITEMS.register(spec.id(),
                    () -> new IntegratedModuleItem(spec)));
        }

        // ---- 1.2.0 钨系列：自有物品与中间产物始终按配置注册；配方冲突交给 AlmostUnified，worldgen 仍只在缺少外部钨源时启用 ----
        TUNGSTEN_FALLBACK_ACTIVE = OreKind.TUNGSTEN.usesOwnSeries()
                && MPPLConfig.isOreEnabled(OreKind.TUNGSTEN.id());
        BlockBehaviour.Properties cobaltOreProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(3.0F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE);
        BlockBehaviour.Properties deepslateCobaltOreProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.DEEPSLATE)
                .strength(4.5F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE);
        BlockBehaviour.Properties rawCobaltBlockProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        BlockBehaviour.Properties cobaltBlockProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        BlockBehaviour.Properties tungstenOreProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(3.0F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE);
        BlockBehaviour.Properties deepslateTungstenOreProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.DEEPSLATE)
                .strength(4.5F, 3.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.DEEPSLATE);
        BlockBehaviour.Properties rawTungstenBlockProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        BlockBehaviour.Properties tungstenBlockProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        BlockBehaviour.Properties tungstenSteelBlockProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(6.0F, 8.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        BlockBehaviour.Properties tungstenSteelCasingProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(5.0F, 6.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL);
        COBALT_ORE = BLOCKS.register("cobalt_ore",
                () -> new Block(cobaltOreProperties));
        COBALT_ORE_ITEM = ITEMS.register("cobalt_ore",
                (Supplier<BlockItem>) () -> new BlockItem(COBALT_ORE.get(), new Item.Properties()));
        DEEPSLATE_COBALT_ORE = BLOCKS.register("deepslate_cobalt_ore",
                () -> new Block(deepslateCobaltOreProperties));
        DEEPSLATE_COBALT_ORE_ITEM = ITEMS.register("deepslate_cobalt_ore",
                (Supplier<BlockItem>) () -> new BlockItem(DEEPSLATE_COBALT_ORE.get(), new Item.Properties()));
        RAW_COBALT_BLOCK = BLOCKS.register("raw_cobalt_block",
                () -> new Block(rawCobaltBlockProperties));
        RAW_COBALT_BLOCK_ITEM = ITEMS.register("raw_cobalt_block",
                (Supplier<BlockItem>) () -> new BlockItem(RAW_COBALT_BLOCK.get(), new Item.Properties()));
        COBALT_BLOCK = BLOCKS.register("cobalt_block",
                () -> new Block(cobaltBlockProperties));
        COBALT_BLOCK_ITEM = ITEMS.register("cobalt_block",
                (Supplier<BlockItem>) () -> new BlockItem(COBALT_BLOCK.get(), new Item.Properties()));
        RAW_COBALT = ITEMS.register("raw_cobalt", () -> new Item(new Item.Properties()));
        COBALT_INGOT = ITEMS.register("cobalt_ingot", () -> new Item(new Item.Properties()));
        COBALT_NUGGET = ITEMS.register("cobalt_nugget", () -> new Item(new Item.Properties()));
        ENRICHED_COBALT = ITEMS.register("enriched_cobalt", () -> new Item(new Item.Properties()));
        COBALT_CHEMICAL = CHEMICALS.register("cobalt", 0xFF4F73B0);
        if (TUNGSTEN_FALLBACK_ACTIVE) {
            TUNGSTEN_ORE = BLOCKS.register("tungsten_ore",
                    () -> new com.mppl.content.block.TungstenOreBlock(tungstenOreProperties));
            TUNGSTEN_ORE_ITEM = ITEMS.register("tungsten_ore",
                    (Supplier<BlockItem>) () -> new BlockItem(TUNGSTEN_ORE.get(), new Item.Properties()));
            DEEPSLATE_TUNGSTEN_ORE = BLOCKS.register("deepslate_tungsten_ore",
                    () -> new com.mppl.content.block.TungstenOreBlock(deepslateTungstenOreProperties));
            DEEPSLATE_TUNGSTEN_ORE_ITEM = ITEMS.register("deepslate_tungsten_ore",
                    (Supplier<BlockItem>) () -> new BlockItem(DEEPSLATE_TUNGSTEN_ORE.get(), new Item.Properties()));
            RAW_TUNGSTEN_BLOCK = BLOCKS.register("raw_tungsten_block",
                    () -> new com.mppl.content.block.RawTungstenBlock(rawTungstenBlockProperties));
            RAW_TUNGSTEN_BLOCK_ITEM = ITEMS.register("raw_tungsten_block",
                    (Supplier<BlockItem>) () -> new BlockItem(RAW_TUNGSTEN_BLOCK.get(), new Item.Properties()));
            TUNGSTEN_BLOCK = BLOCKS.register("tungsten_block",
                    () -> new com.mppl.content.block.TungstenBlock(tungstenBlockProperties));
            TUNGSTEN_BLOCK_ITEM = ITEMS.register("tungsten_block",
                    (Supplier<BlockItem>) () -> new BlockItem(TUNGSTEN_BLOCK.get(), new Item.Properties()));
            RAW_TUNGSTEN = ITEMS.register("raw_tungsten", () -> new Item(new Item.Properties()));
            TUNGSTEN_INGOT = ITEMS.register("tungsten_ingot", () -> new Item(new Item.Properties()));
            TUNGSTEN_NUGGET = ITEMS.register("tungsten_nugget", () -> new Item(new Item.Properties()));
        }

        // ---- 1.2.0 始终注册：富集钨、钨钢系列、砂叶 ----
        ENRICHED_TUNGSTEN = ITEMS.register("enriched_tungsten", () -> new Item(new Item.Properties()));
        TUNGSTEN_CHEMICAL = CHEMICALS.register("tungsten", 0xFFC39FC9);
        // ---- 1.2.0 second/third batch chemistry, items and third-batch materials ----
        OLEUM = CHEMICALS.register("oleum", 0xFFE0B85A);
        HIGH_PURITY_XENON = CHEMICALS.register("high_purity_xenon", 0xFF9FE7FF);
        DARK_MATTER = CHEMICALS.register("weakly_interacting_massive_particle", 0xFF6A3D9A);
        STRONTIUM_90 = CHEMICALS.register("strontium_90", 0xFF8FE3C8);
        AMERICIUM_241 = CHEMICALS.register("americium_241", 0xFFC08BE8);
        SCULK_MATTER = CHEMICALS.register("sculk_matter", 0xFF2F8F78);
        CRYOGENIC_ADSORBENT = ITEMS.register("cryogenic_adsorbent", () -> new Item(new Item.Properties()));
        GRAVITY_ALLOY = ITEMS.register("gravity_alloy", () -> new MPPLAnimatedNameItem(new Item.Properties()));
        EVENT_HORIZON_CONTROL_CIRCUIT = ITEMS.register("event_horizon_control_circuit",
                () -> new MPPLAnimatedNameItem(new Item.Properties()));
        ENRICHED_SCULK_CLUSTER = ITEMS.register("enriched_sculk_cluster", () -> new Item(new Item.Properties()));
        REFINED_SCULK_INGOT = ITEMS.register("refined_sculk_ingot", () -> new Item(new Item.Properties()));
        COMPRESSED_DENSE_DUST_BLOCK = BLOCKS.register("compressed_dense_dust",
                () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
        COMPRESSED_ORE_BLOCK = BLOCKS.register("compressed_ore",
                () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
        for (CompressionType type : CompressionType.values()) {
            if (type == CompressionType.DENSE_DUST) {
                COMPRESSED_ITEMS.put(type.itemId(), ITEMS.register(type.itemId(),
                        () -> new CompressedBlockItem(COMPRESSED_DENSE_DUST_BLOCK.get(),
                                new Item.Properties())));
            } else if (type == CompressionType.ORE) {
                COMPRESSED_ITEMS.put(type.itemId(), ITEMS.register(type.itemId(),
                        () -> new CompressedBlockItem(COMPRESSED_ORE_BLOCK.get(),
                                new Item.Properties())));
            } else {
                COMPRESSED_ITEMS.put(type.itemId(),
                        ITEMS.register(type.itemId(), () -> new CompressedItem(new Item.Properties())));
            }
        }
        HIGH_PURITY_LIQUID_XENON = FLUIDS.register("high_purity_liquid_xenon",
                props -> props, render -> render
                        .texture(ResourceLocation.fromNamespaceAndPath("mekanism", "liquid/liquid"),
                                ResourceLocation.fromNamespaceAndPath("mekanism", "liquid/liquid_flow"))
                        .tint(0xFF6BD8FF));
        TUNGSTEN_STEEL_DUST = ITEMS.register("tungstensteel_dust", () -> new Item(new Item.Properties()));
        TUNGSTEN_STEEL_INGOT = ITEMS.register("tungstensteel_ingot", () -> new Item(new Item.Properties()));
        TUNGSTEN_STEEL_NUGGET = ITEMS.register("tungstensteel_nugget", () -> new Item(new Item.Properties()));
        TUNGSTEN_STEEL_BLOCK = BLOCKS.register("tungstensteel_block",
                () -> new Block(tungstenSteelBlockProperties));
        TUNGSTEN_STEEL_BLOCK_ITEM = ITEMS.register("tungstensteel_block",
                (Supplier<BlockItem>) () -> new BlockItem(TUNGSTEN_STEEL_BLOCK.get(), new Item.Properties()));
        TUNGSTEN_STEEL_CASING = BLOCKS.register("tungstensteel_casing",
                () -> new com.mppl.content.block.MPPLDescriptionBlock(tungstenSteelCasingProperties,
                        () -> "description." + MODID + ".tungstensteel_casing"));
        TUNGSTEN_STEEL_CASING_ITEM = ITEMS.register("tungstensteel_casing",
                (Supplier<BlockItem>) () -> new mekanism.common.item.block.ItemBlockTooltip<>(
                        TUNGSTEN_STEEL_CASING.get(), false, new Item.Properties()));
        VOID_GAUGE_DROPPER = ITEMS.registerItem("void_gauge_dropper", VoidGaugeDropperItem::new)
                .addAttachedContainerCapabilities(ContainerType.CHEMICAL,
                        () -> ChemicalTanksBuilder.builder()
                                .addTank(VoidGaugeDropperItem.VOID_TANK_CREATOR).build(),
                        MekanismConfig.gear)
                .addAttachedContainerCapabilities(ContainerType.FLUID,
                        () -> FluidTanksBuilder.builder()
                                .addTank(VoidGaugeDropperItem.VOID_TANK_CREATOR).build(),
                        MekanismConfig.gear);
        GUIDE_ITEM = ITEMS.registerItem("guide", GuideItem::new);

        BlockBehaviour.Properties sandleafProperties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .noCollission()
                .instabreak()
                .sound(SoundType.GRASS)
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY);
        SANDLEAF = BLOCKS.register("sandleaf",
                () -> new FlowerBlock(MobEffects.SATURATION, 0.05F, sandleafProperties));
        SANDLEAF_ITEM = ITEMS.register("sandleaf",
                (Supplier<BlockItem>) () -> new BlockItem(SANDLEAF.get(), new Item.Properties()));
        SANDLEAF_DUST = ITEMS.register("sandleaf_dust", () -> new Item(new Item.Properties()));
        ETERNAL_SANDLEAF_DUST = ITEMS.register("eternal_sandleaf_dust",
                () -> new Item(new Item.Properties().component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));

        // 新工厂系列：每个工厂等级一套（basic..creative / absolute.. / absolute_overclocked..）
        // 等级工厂按 EM/MEKE/EME 各自存在情况决定是否可用。
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING, FactorySeries.ADSORPTION}) {
            Map<ExtractingTier, DeferredBlock<Block>> blocks = new EnumMap<>(ExtractingTier.class);
            Map<ExtractingTier, ItemRegistryObject<BlockItem>> items = new EnumMap<>(ExtractingTier.class);
            Map<ExtractingTier, TileEntityTypeRegistryObject<TileEntityLeachingFactory>> tiles = new EnumMap<>(ExtractingTier.class);
            FACTORY_MACHINES.put(series, blocks);
            FACTORY_ITEMS.put(series, items);
            FACTORY_TILE_TYPES.put(series, tiles);
            for (ExtractingTier tier : ExtractingTier.values()) {
                if (!tier.isFactory() || !tier.isAvailable() || !tier.hasTileEntity()) {
                    continue;
                }
                String name = tier.blockName(series);
                DeferredBlock<Block> block = BLOCKS.register(name, () -> {
                    Block created = new BlockTile.BlockTileModel<>(factoryBlockType(series, tier), PROPS);
                    BLOCK_TO_TIER.put(created, tier);
                    BLOCK_TO_SERIES.put(created, series);
                    return created;
                });
                blocks.put(tier, block);
                ItemRegistryObject<BlockItem> registeredItem = ITEMS.register(name,
                        (Supplier<BlockItem>) () -> createItem(block.get(), tier));
                registeredItem = addFactorySeriesContainers(registeredItem, series, tier);
                items.put(tier, registeredItem);
                tiles.put(tier, TILES.mekBuilder(block, factoryTileSupplier())
                        .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                        .build());
            }
        }

        // 单体研磨机：独立方块 id；几何与工厂共用压模工厂形状，GUI/JEI 参考 Mek 融合机。
        GRINDER = BLOCKS.register("grinder", () -> {
            Block created = new BlockTile.BlockTileModel<>(grinderBlockType(), PROPS);
            BLOCK_TO_TIER.put(created, ExtractingTier.SINGLE);
            BLOCK_TO_SERIES.put(created, FactorySeries.GRINDING);
            return created;
        });
        GRINDER_ITEM = addMachineContainers(ITEMS.register("grinder",
                        (Supplier<BlockItem>) () -> createPlainMachineItem(GRINDER.get())),
                4, 0, () -> 0, 0, () -> 0L);
        GRINDER_TILE = TILES.mekBuilder(GRINDER, factoryTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
    }

    /** 机器方块用 MPPLBlockItem（等级着色 + Shift 详情）；无实体的占位方块用普通 BlockItem */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockItem createItem(Block block, ExtractingTier tier) {
        if (block instanceof BlockTile.BlockTileModel model) {
            return new com.mppl.content.item.MPPLBlockItem(model, tier);
        }
        return new BlockItem(block, new Item.Properties());
    }

    /** 无等级机器：也要走 ItemBlockTooltip 才能有原生 Shift 详情 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockItem createPlainMachineItem(Block block) {
        if (block instanceof BlockTile.BlockTileModel model) {
            return new mekanism.common.item.block.ItemBlockTooltip(model, true, new Item.Properties());
        }
        return new BlockItem(block, new Item.Properties());
    }

    /** 无等级机器，物品名使用黑白呼吸色。 */
    private static BlockItem createBreathingMachineItem(Block block) {
        if (block instanceof BlockTile.BlockTileModel model) {
            return new MPPLAnimatedNameBlockItem(model);
        }
        return new BlockItem(block, new Item.Properties());
    }

    /**
     * 机器的物品形态也会通过 Mekanism 的隐式组件保存内容物（物品/流体/化学品/能量）。
     * Shift 详情会按容器创建器回读这些组件；未注册对应容器创建器时，有内容物的机器物品
     * 会在 ItemBlockTooltip 中抛出 "No known containers for item"。
     *
     * <p>这里只注册机器自身原生槽位/储罐数量。Mek-Energistics 会在 BaseContainerCreator
     * 之上追加自己的 72 个样板槽，因此不能用包含样板槽的总数；否则会把样板槽误当普通槽。</p>
     */
    private static ItemRegistryObject<BlockItem> addMachineContainers(
            ItemRegistryObject<BlockItem> item, IntSupplier itemSlots,
            int fluidTanks, IntSupplier fluidCapacity,
            List<LongSupplier> chemicalCapacities) {
        if (itemSlots != null) {
            item.addAttachmentOnlyContainers(ContainerType.ITEM,
                    () -> ItemSlotsBuilder.builder().addBasic(itemSlots.getAsInt()).build());
        }
        if (fluidTanks > 0) {
            item.addAttachmentOnlyContainers(ContainerType.FLUID, () -> {
                FluidTanksBuilder builder = FluidTanksBuilder.builder();
                for (int i = 0; i < fluidTanks; i++) {
                    builder.addBasic(fluidCapacity);
                }
                return builder.build();
            });
        }
        if (chemicalCapacities != null && !chemicalCapacities.isEmpty()) {
            item.addAttachmentOnlyContainers(ContainerType.CHEMICAL, () -> {
                ChemicalTanksBuilder builder = ChemicalTanksBuilder.builder();
                for (LongSupplier capacity : chemicalCapacities) {
                    builder.addBasic(capacity);
                }
                return builder.build();
            });
        }
        return item;
    }

    private static ItemRegistryObject<BlockItem> addMachineContainers(
            ItemRegistryObject<BlockItem> item, int itemSlots,
            int fluidTanks, IntSupplier fluidCapacity,
            int chemicalTanks, LongSupplier chemicalCapacity) {
        return addMachineContainers(item, () -> itemSlots, fluidTanks, fluidCapacity,
                chemicalTanks <= 0 ? Collections.emptyList()
                        : Collections.nCopies(chemicalTanks, chemicalCapacity));
    }

    private static ItemRegistryObject<BlockItem> addLeachingMachineContainers(
            ItemRegistryObject<BlockItem> item, ExtractingTier tier) {
        int processes = Math.max(1, tier.processes());
        int itemSlots = tier.isFactory() ? 3 + 2 * processes : 5;
        IntSupplier fluidCapacity = () -> (int) tier.tankCapacity();
        LongSupplier chemicalCapacity = () -> tier.tankCapacity(FactorySeries.LEACHING.tankCapacityBase());
        return addMachineContainers(item, itemSlots, 1, fluidCapacity, 1, chemicalCapacity);
    }

    private static ItemRegistryObject<BlockItem> addFactorySeriesContainers(
            ItemRegistryObject<BlockItem> item, FactorySeries series, ExtractingTier tier) {
        int processes = Math.max(1, tier.processes());
        int itemSlots;
        int chemicalTanks;
        int fluidTanks;
        switch (series) {
            case LEACHING -> {
                itemSlots = 3 + 2 * processes;
                chemicalTanks = 1;
                fluidTanks = 1;
            }
            case STELLARATOR -> {
                itemSlots = 2 + 2 * processes;
                chemicalTanks = 1;
                fluidTanks = 0;
            }
            case TOKAMAK -> {
                itemSlots = 1 + processes;
                chemicalTanks = 1 + processes;
                fluidTanks = 0;
            }
            case REPROCESSING -> {
                itemSlots = 1 + 2 * processes;
                chemicalTanks = 1;
                fluidTanks = 0;
            }
            case GRINDING -> {
                itemSlots = 2 + 2 * processes;
                chemicalTanks = 0;
                fluidTanks = 0;
            }
            case ADSORPTION -> {
                // N catalyst slots + energy; each thread owns one fluid input and one chemical
                // output tank. Capacity is the base config value × processes (squared for
                // MEKE/EME tiers), supplied per tank by addMachineContainers below.
                itemSlots = 1 + processes;
                chemicalTanks = processes;
                fluidTanks = processes;
            }
            default -> throw new IllegalStateException("Unexpected factory series: " + series);
        }
        LongSupplier chemicalCapacity = () -> tier.tankCapacity(series.tankCapacityBase());
        IntSupplier fluidCapacity = series == FactorySeries.ADSORPTION
                ? () -> (int) Math.min(Integer.MAX_VALUE, tier.tankCapacity(FactorySeries.ADSORPTION.tankCapacityBase()))
                : () -> (int) tier.tankCapacity();
        return addMachineContainers(item, itemSlots, fluidTanks, fluidCapacity, chemicalTanks, chemicalCapacity);
    }

    private static int integratedNativeItemSlots() {
        // 能量 1 + 10 机器槽 + 矿石 1 + 氟石粉 1 + 6 中间物品缓存 + 订单 9
        // + 末端 1 + 9×n 输出缓存
        return 29 + 9 * MPPLConfig.integratedOreOutputRows();
    }

    private static Machine<TileEntityLeachingFactory> blockType(ExtractingTier tier) {
        return BLOCK_TYPES.computeIfAbsent(tier, t -> buildBlockType(t, upgradeTarget(t)));
    }

    private static Supplier<BlockRegistryObject<?, ?>> upgradeTarget(ExtractingTier tier) {
        return upgradeTarget(FactorySeries.LEACHING, tier);
    }

    private static Supplier<BlockRegistryObject<?, ?>> upgradeTarget(FactorySeries series, ExtractingTier tier) {
        // Mek/EM 等级安装器链：single → basic → advanced → elite → ultimate → overclocked → ... → creative
        ExtractingTier next = switch (tier) {
            case SINGLE -> ExtractingTier.BASIC;
            case BASIC, ADVANCED, ELITE -> tier.nextInFamily();
            case ULTIMATE -> ExtractingTier.OVERCLOCKED;
            case OVERCLOCKED, QUANTUM, DENSE, MULTIVERSAL -> tier.nextInFamily();
            default -> null;
        };
        return next == null ? null : targetSupplier(series, next);
    }

    private static Supplier<BlockRegistryObject<?, ?>> targetSupplier(ExtractingTier next) {
        return targetSupplier(FactorySeries.LEACHING, next);
    }

    private static Supplier<BlockRegistryObject<?, ?>> targetSupplier(FactorySeries series, ExtractingTier next) {
        if (series == FactorySeries.LEACHING) {
            return () -> new BlockRegistryObject<>(MACHINES.get(next), MACHINE_ITEMS.get(next));
        }
        return () -> new BlockRegistryObject<>(FACTORY_MACHINES.get(series).get(next), FACTORY_ITEMS.get(series).get(next));
    }

    /**
     * 机器方块的遮挡/碰撞形状 = 模型 9 个元素的**精确并集**，并且**按朝向分别旋转**。
     *
     * <p>关键：形状不是完整 16³ 立方体，所以 {@code BlockState#isSolidRender} 为 false，
     * 相邻方块朝向机器的面不会被剔除 —— 透过模型里的缝看到的是邻块贴图，而不是虚空。</p>
     *
     * <p>索引来自 {@code BlockBase#getShape}：{@code index = facing.ordinal() - 2}，
     * 即 0=NORTH、1=SOUTH、2=WEST、3=EAST；旋转角必须与 blockstate 的
     * {@code ConfiguredModel.rotationY()} 一致（NORTH=0°、EAST=90°、SOUTH=180°、WEST=270°），
     * 否则碰撞箱会停在「朝北」的姿态。</p>
     */
    /** 模型空间（0..16）里各部件的包围盒：x1,y1,z1,x2,y2,z2 */
    private static final double[][] MACHINE_BOXES = {
            {0, 0, 0, 16, 16, 4},         // front_panel
            {0, 0, 5, 16, 4, 16},         // base
            {1, 0, 4, 15, 15, 15},        // body
            {4, 4, 14.02, 12, 12, 16.02}, // port（背面凸出 0.02）
            {11, 4, 5, 16, 16, 10},       // stack1
            {0, 4, 5, 5, 16, 10},         // stack2
            {11, 4, 11, 16, 16, 16},      // stack3
            {0, 4, 11, 5, 16, 16},        // stack4
    };

    private static final net.minecraft.world.phys.shapes.VoxelShape[] MACHINE_SHAPES = machineShapes(MACHINE_BOXES);

    /** 两格高同位素热电机：主方块碰撞箱覆盖 0..32，与模型和 bounding 结构一致。 */
    private static final double[][] GENERATOR_BOXES = {
            {0, 0, 0, 16, 32, 16},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] GENERATOR_SHAPES = machineShapes(GENERATOR_BOXES);

    /**
     * 化学品异步处理工厂：几何取自 mekmm 的液化工厂（Liquifying Factory）模型，坐标 0..16。
     * 该几何侧面/底面有真实开孔；必须通过 withCustomShape 提供并集形状，否则会把相邻方块的面
     * 当作被完整方块遮挡而剔除。背面端口凸出到 16.01，保留与模型一致的碰撞箱。
     */
    private static final double[][] ASYNC_BOXES = {
            {4, 4, 15.01, 12, 12, 16.01}, // port_back
            {0, 0, 0, 16, 16, 4},         // front panel
            {0, 0, 5, 16, 4, 12},         // base
            {0, 0, 12, 16, 16, 16},       // back
            {0, 12, 4, 16, 16, 11},       // top
            {0, 5, 5, 2, 11, 11},         // core left
            {14, 5, 5, 16, 11, 11},       // core right
            {1, 5, 11, 2, 11, 12},        // connector
            {2, 4, 11, 14, 15, 12},       // connector
            {2, 4, 4, 14, 12, 11},        // connector
            {2, 0, 4, 14, 4, 5},          // connector
            {14, 5, 11, 15, 11, 12},      // connector
            {0, 5, 11, 1, 6, 12},         // tube
            {0, 10, 11, 1, 11, 12},       // tube
            {15, 5, 11, 16, 6, 12},       // tube
            {15, 10, 11, 16, 11, 12},     // tube
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] ASYNC_SHAPES = machineShapes(ASYNC_BOXES);

    private static final double[][] STELLARATOR_BOXES = {
            {4, 4, 15.01, 12, 12, 16.01},
            {0, 0, 4, 16, 4, 16},
            {0, 0, 0, 16, 16, 4},
            {0, 5, 4, 7, 16, 16},
            {9, 5, 4, 16, 16, 9},
            {9, 5, 10, 16, 16, 16},
            {1, 4, 4, 15, 14, 15},
            {7, 14, 12, 9, 15, 14},
            {11, 14, 9, 12, 15, 10},
            {13, 14, 9, 14, 15, 10},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] STELLARATOR_SHAPES = machineShapes(STELLARATOR_BOXES);

    private static final double[][] TOKAMAK_BOXES = {
            {1, 4, 14, 2, 10, 15},
            {3, 4, 14, 4, 10, 15},
            {12, 4, 14, 13, 10, 15},
            {14, 4, 14, 15, 10, 15},
            {4, 4, 15.01, 12, 12, 16.01},
            {0, 0, 0, 16, 16, 4},
            {0, 0, 4, 16, 4, 16},
            {0, 10, 10, 16, 16, 16},
            {1, 4, 4, 15, 5, 14},
            {1, 9, 9, 15, 15, 14},
            {0, 5, 4, 16, 9, 14},
            {0, 9, 4, 16, 16, 9},
            {0, 5, 14, 16, 6, 16},
            {0, 8, 14, 16, 9, 16},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] TOKAMAK_SHAPES = machineShapes(TOKAMAK_BOXES);

    private static final double[][] REPROCESSING_BOXES = {
            {4, 4, 15, 12, 12, 16},
            {0, 0, 0, 16, 16, 4},
            {0, 0, 4, 16, 4, 16},
            {0, 4, 7, 2, 16, 9},
            {0, 4, 10, 2, 16, 12},
            {14, 4, 7, 16, 16, 9},
            {14, 4, 10, 16, 16, 12},
            {2, 15, 7, 14, 16, 13},
            {2, 4, 4, 14, 15, 15},
            {0, 12, 4, 16, 16, 6},
            {0, 13, 13, 16, 16, 16},
            {0, 5, 13, 3, 13, 16},
            {13, 5, 13, 16, 13, 16},
            {0, 6, 9, 2, 7, 10},
            {0, 8, 9, 2, 9, 10},
            {0, 10, 9, 2, 11, 10},
            {0, 12, 9, 2, 13, 10},
            {0, 14, 9, 2, 15, 10},
            {14, 6, 9, 16, 7, 10},
            {14, 8, 9, 16, 9, 10},
            {14, 10, 9, 16, 11, 10},
            {14, 12, 9, 16, 13, 10},
            {14, 14, 9, 16, 15, 10},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] REPROCESSING_SHAPES = machineShapes(REPROCESSING_BOXES);

    /**
     * 研磨机/研磨工厂：几何照抄 mekmm 压模工厂（stamping_factory）的 15 个元素盒子。
     * 注意 back_led 是零厚度薄片（z=16..16），与模型 4..12 的 LED 元素一致。
     */
    private static final double[][] GRINDING_BOXES = {
            {4, 4, 16, 12, 12, 16},     // back_led
            {4, 4, 15, 12, 12, 16},     // port_back
            {0, 0, 0, 16, 16, 4},       // front
            {0, 12, 4, 16, 16, 16},     // top
            {0, 3, 5, 3, 12, 8},        // pillar_a left
            {0, 0, 13, 3, 12, 16},      // pillar_b left
            {0, 0, 5, 1, 3, 8},         // pillar_c left
            {13, 3, 5, 16, 12, 8},      // pillar_a right
            {13, 0, 13, 16, 12, 16},    // pillar_b right
            {15, 0, 5, 16, 3, 8},       // pillar_c right
            {1, 0, 4, 15, 3, 13},       // base lower
            {1, 9, 4, 15, 12, 15},      // base upper
            {3, 0, 13, 13, 3, 16},      // base2
            {2, 3, 4, 14, 9, 14},       // body
            {4, 3, 14, 12, 9, 15},      // connector
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] GRINDING_SHAPES = machineShapes(GRINDING_BOXES);

    /**
     * 大型化学品异步处理工厂：以底面中心控制器为原点。
     * bounding 为 3×3×3，但碰撞/选择形状仍按当前占位模型只覆盖 3×3×2；
     * 顶层是给正式 3×3×3 模型预留的结构层，正式渲染补齐后再决定是否扩展选择形状。
     */
    private static final double[][] LARGE_ASYNC_BOXES = {
            {-16, 0, -16, 32, 32, 32},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] LARGE_ASYNC_SHAPES = machineShapes(LARGE_ASYNC_BOXES);

    /** 大型化学清洗机：3×3×3，控制器位于底面中心。 */
    private static final double[][] LARGE_CHEMICAL_WASHER_BOXES = {
            {-16, 0, -16, 32, 48, 32},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] LARGE_CHEMICAL_WASHER_SHAPES =
            machineShapes(LARGE_CHEMICAL_WASHER_BOXES);

    /** 集成矿物处理系统：控制器在正面底层中心，结构向背面和两侧展开为 5×2×3。 */
    private static final double[][] INTEGRATED_ORE_BOXES = {
            {-32, 0, 0, 48, 48, 32},
    };
    private static final net.minecraft.world.phys.shapes.VoxelShape[] INTEGRATED_ORE_SHAPES =
            machineShapes(INTEGRATED_ORE_BOXES);

    private static net.minecraft.world.phys.shapes.VoxelShape[] machineShapes(double[][] boxes) {
        net.minecraft.world.phys.shapes.VoxelShape[] shapes = new net.minecraft.world.phys.shapes.VoxelShape[4];
        shapes[0] = unionRotated(boxes, 0); // NORTH 0°
        shapes[1] = unionRotated(boxes, 2); // SOUTH 180°
        shapes[2] = unionRotated(boxes, 3); // WEST 270°
        shapes[3] = unionRotated(boxes, 1); // EAST 90°
        return shapes;
    }

    /** 把 (x,z) 绕方块中心旋转 q 个 90°（与 ConfiguredModel.rotationY 的约定一致） */
    private static double[] rotateXZ(double x, double z, int q) {
        return switch (q) {
            case 1 -> new double[]{16.0 - z, x};         // 90°
            case 2 -> new double[]{16.0 - x, 16.0 - z};  // 180°
            case 3 -> new double[]{z, 16.0 - x};         // 270°
            default -> new double[]{x, z};
        };
    }

    private static net.minecraft.world.phys.shapes.VoxelShape unionRotated(double[][] boxes, int quarters) {
        net.minecraft.world.phys.shapes.VoxelShape union = net.minecraft.world.phys.shapes.Shapes.empty();
        for (double[] box : boxes) {
            double[] a = rotateXZ(box[0], box[2], quarters);
            double[] b = rotateXZ(box[3], box[5], quarters);
            double minX = Math.min(a[0], b[0]);
            double maxX = Math.max(a[0], b[0]);
            double minZ = Math.min(a[1], b[1]);
            double maxZ = Math.max(a[1], b[1]);
            union = net.minecraft.world.phys.shapes.Shapes.or(union,
                    net.minecraft.world.level.block.Block.box(minX, box[1], minZ, maxX, box[4], maxZ));
        }
        return union;
    }

    private static Machine<TileEntityLeachingFactory> buildBlockType(
            ExtractingTier tier, Supplier<BlockRegistryObject<?, ?>> upgradeTarget) {
        Supplier<TileEntityTypeRegistryObject<TileEntityLeachingFactory>> tileSupplier = () -> TILE_TYPES.get(tier);
        ILangEntry description = () -> "description." + MODID + "." + tier.blockName();

        var builder = Machine.MachineBuilder.createMachine(tileSupplier, description);
        builder.withGui(() -> CONTAINER, () -> tier.translationKey());
        boolean single = tier == ExtractingTier.SINGLE;
        // 数值梯度：工厂 usage 恒定、storage = 并行数 × 10000；单体浸出室 800 / 240000
        builder.withEnergyConfig(
                () -> single ? MPPLConfig.SINGLE_CHAMBER_USAGE.get() : MPPLConfig.FACTORY_USAGE.get(),
                () -> single ? MPPLConfig.MACHINE_STORAGE.get()
                        : (long) tier.processes() * MPPLConfig.MACHINE_STORAGE.get());
        builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
        builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
        if (tier.mekTier() != null) {
            builder.with(new AttributeTier<>(tier.mekTier()));
        }
        boolean extraFamily = tier.family() == ExtractingTier.Family.MEKE || tier.family() == ExtractingTier.Family.EME;
        if (upgradeTarget != null) {
            builder.with(new AttributeUpgradeable(upgradeTarget));
        }
        if (upgradeTarget != null || extraFamily || tier == ExtractingTier.SINGLE
                || tier == ExtractingTier.CREATIVE) {
            java.util.Set<Upgrade> supported = new java.util.LinkedHashSet<>(java.util.List.of(
                    Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING));
            if (extraFamily) {
                Upgrade stack = com.mppl.content.MekTierCompat.stackUpgrade();
                Upgrade creative = com.mppl.content.MekTierCompat.creativeUpgrade();
                if (stack != null) {
                    supported.add(stack);
                }
                if (creative != null) {
                    supported.add(creative);
                }
            }
            builder.with(new mekanism.common.block.attribute.AttributeUpgradeSupport(supported));
        }
        if (extraFamily) {
            var tierAttr = com.mppl.content.MekTierCompat.tierAttribute(tier);
            if (tierAttr != null) {
                builder.with(tierAttr);
            }
        }
        // MEKE 等级安装器链：Mek 终极 → MEKE absolute，MEKE 内 absolute → supreme → cosmic → infinite
        if (tier == ExtractingTier.ULTIMATE || tier.family() == ExtractingTier.Family.MEKE) {
            ExtractingTier next = tier == ExtractingTier.ULTIMATE ? ExtractingTier.ABSOLUTE : tier.nextInFamily();
            if (next != null) {
                var attr = com.mppl.content.MekTierCompat.mekeUpgradeable(targetSupplier(next));
                if (attr != null) {
                    builder.with(attr);
                }
            }
        }
        // EME 等级安装器链：Mek 终极 → EME absolute_overclocked，EME 内 ao → sq → cd → im
        // （MEKE infinite 不再提供 → EME 的路径）
        if (tier == ExtractingTier.ULTIMATE || tier.family() == ExtractingTier.Family.EME) {
            ExtractingTier next = tier == ExtractingTier.ULTIMATE
                    ? ExtractingTier.ABSOLUTE_OVERCLOCKED : tier.nextInFamily();
            if (next != null) {
                var attr = com.mppl.content.MekTierCompat.emeUpgradeable(targetSupplier(next));
                if (attr != null) {
                    builder.with(attr);
                }
            }
        }
        return builder.build();
    }

    private static Machine<TileEntityLeachingFactory> factoryBlockType(FactorySeries series, ExtractingTier tier) {
        return FACTORY_BLOCK_TYPES.computeIfAbsent(series, s -> new EnumMap<>(ExtractingTier.class))
                .computeIfAbsent(tier, t -> buildFactoryBlockType(series, t, upgradeTarget(series, t)));
    }

    private static Machine<TileEntityLeachingFactory> buildFactoryBlockType(
            FactorySeries series, ExtractingTier tier, Supplier<BlockRegistryObject<?, ?>> upgradeTarget) {
        Supplier<TileEntityTypeRegistryObject<TileEntityLeachingFactory>> tileSupplier =
                () -> FACTORY_TILE_TYPES.get(series).get(tier);
        ILangEntry description = () -> "description." + MODID + "." + tier.blockName(series);

        var builder = Machine.MachineBuilder.createMachine(tileSupplier, description);
        builder.withGui(() -> CONTAINER, () -> tier.translationKey(series));
        if (series == FactorySeries.REPROCESSING) {
            builder.withEnergyConfig(
                    () -> MPPLConfig.REPROCESSING_USAGE.get(),
                    () -> (long) tier.processes() * MPPLConfig.REPROCESSING_STORAGE.get());
        } else if (series == FactorySeries.ADSORPTION) {
            builder.withEnergyConfig(
                    () -> MPPLConfig.ADSORPTION_FACTORY_USAGE.get(),
                    () -> (long) tier.processes() * MPPLConfig.ADSORPTION_FACTORY_STORAGE.get());
        } else if (series == FactorySeries.GRINDING) {
            builder.withEnergyConfig(
                    () -> MPPLConfig.FACTORY_USAGE.get(),
                    () -> (long) tier.processes() * MPPLConfig.MACHINE_STORAGE.get());
        } else {
            builder.withEnergyConfig(
                    () -> MPPLConfig.REACTOR_USAGE.get(),
                    () -> (long) tier.processes() * MPPLConfig.REACTOR_STORAGE.get());
        }
        if (series == FactorySeries.GRINDING) {
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
        } else if (series == FactorySeries.ADSORPTION) {
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
        } else {
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
        }
        builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
        if (tier.mekTier() != null) {
            builder.with(new AttributeTier<>(tier.mekTier()));
        }
        boolean extraFamily = tier.family() == ExtractingTier.Family.MEKE || tier.family() == ExtractingTier.Family.EME;
        if (upgradeTarget != null) {
            builder.with(new AttributeUpgradeable(upgradeTarget));
        }
        if (upgradeTarget != null || extraFamily || tier == ExtractingTier.CREATIVE) {
            java.util.Set<Upgrade> supported = new java.util.LinkedHashSet<>(java.util.List.of(
                    Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING));
            if (series != FactorySeries.GRINDING && series != FactorySeries.ADSORPTION) {
                supported.add(Upgrade.CHEMICAL);
            }
            if (extraFamily) {
                // 四套工厂（含等离子化工厂）的 MEKE/EME 等级均支持堆叠升级与创造升级。
                Upgrade stack = com.mppl.content.MekTierCompat.stackUpgrade();
                if (stack != null) {
                    supported.add(stack);
                }
                Upgrade creative = com.mppl.content.MekTierCompat.creativeUpgrade();
                if (creative != null) {
                    supported.add(creative);
                }
            }
            builder.with(new mekanism.common.block.attribute.AttributeUpgradeSupport(supported));
        }
        if (extraFamily) {
            var tierAttr = com.mppl.content.MekTierCompat.tierAttribute(tier);
            if (tierAttr != null) {
                builder.with(tierAttr);
            }
        }
        if (tier == ExtractingTier.ULTIMATE || tier.family() == ExtractingTier.Family.MEKE) {
            ExtractingTier next = tier == ExtractingTier.ULTIMATE ? ExtractingTier.ABSOLUTE : tier.nextInFamily();
            if (next != null) {
                var attr = com.mppl.content.MekTierCompat.mekeUpgradeable(targetSupplier(series, next));
                if (attr != null) {
                    builder.with(attr);
                }
            }
        }
        if (tier == ExtractingTier.ULTIMATE || tier.family() == ExtractingTier.Family.EME) {
            ExtractingTier next = tier == ExtractingTier.ULTIMATE
                    ? ExtractingTier.ABSOLUTE_OVERCLOCKED : tier.nextInFamily();
            if (next != null) {
                var attr = com.mppl.content.MekTierCompat.emeUpgradeable(targetSupplier(series, next));
                if (attr != null) {
                    builder.with(attr);
                }
            }
        }
        return builder.build();
    }

    /** 单体研磨机：只有物品输入/额外输入/输出与能量；GUI 布局在 GuiLeachingFactory 中按 Combiner 排版。 */
    private static Machine<TileEntityLeachingFactory> grinderBlockType() {
        if (grinderType == null) {
            ILangEntry description = () -> "description." + MODID + ".grinder";
            var builder = Machine.MachineBuilder.createMachine(() -> GRINDER_TILE, description);
            builder.withGui(() -> CONTAINER, () -> "block." + MODID + ".grinder");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(
                    () -> MPPLConfig.GRINDER_USAGE.get(),
                    () -> MPPLConfig.GRINDER_STORAGE.get());
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            builder.with(new AttributeUpgradeable(targetSupplier(FactorySeries.GRINDING, ExtractingTier.BASIC)));
            grinderType = builder.build();
        }
        return grinderType;
    }

    /** 大型化学品异步处理工厂：固定端口、自动 bounding；数值暂沿用单体异步工厂（K=4）。 */
    private static Machine<com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor> largeChemicalAsyncBlockType() {
        if (largeChemicalAsyncType == null) {
            ILangEntry description = () -> "description." + MODID
                    + ".large_chemical_asynchronous_processing_factory";
            var builder = Machine.MachineBuilder.createMachine(() -> LARGE_CHEMICAL_ASYNC_TILE, description);
            builder.withGui(() -> CHEMICAL_ASYNC_CONTAINER,
                    () -> "block." + MODID + ".large_chemical_asynchronous_processing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.LARGE_CHEMICAL_ASYNC_USAGE.get(),
                    () -> MPPLConfig.LARGE_CHEMICAL_ASYNC_STORAGE.get());
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withBounding(new com.mppl.content.block.LargeAsyncBoundingHandler());
            builder.withCustomShape(LARGE_ASYNC_SHAPES);
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            largeChemicalAsyncType = builder.build();
        }
        return largeChemicalAsyncType;
    }

    /** 大型化学清洗机：3×3×3，四固定端口，带液体/化学品容器与能量物品槽。 */
    private static Machine<TileEntityLargeChemicalWasher> largeChemicalWasherBlockType() {
        if (largeChemicalWasherType == null) {
            ILangEntry description = () -> "description." + MODID + ".large_chemical_washer";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> LARGE_CHEMICAL_WASHER_TILE, description);
            builder.withGui(() -> LARGE_CHEMICAL_WASHER_CONTAINER,
                    () -> "block." + MODID + ".large_chemical_washer");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.LARGE_CHEMICAL_WASHER_USAGE.get(),
                    () -> MPPLConfig.LARGE_CHEMICAL_WASHER_STORAGE.get());
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withBounding(new com.mppl.content.block.LargeAsyncBoundingHandler());
            builder.withCustomShape(LARGE_CHEMICAL_WASHER_SHAPES);
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            largeChemicalWasherType = builder.build();
        }
        return largeChemicalWasherType;
    }

    /** 集成矿物处理系统：5×2×3，自身升级对全部阶段统一生效。 */
    private static Machine<TileEntityIntegratedOreProcessor> integratedOreBlockType() {
        if (integratedOreProcessorType == null) {
            ILangEntry description = () -> "description." + MODID + ".integrated_ore_processing_system";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> INTEGRATED_ORE_PROCESSING_SYSTEM_TILE, description);
            builder.withGui(() -> INTEGRATED_ORE_PROCESSING_SYSTEM_CONTAINER,
                    () -> "block." + MODID + ".integrated_ore_processing_system");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.INTEGRATED_ORE_USAGE.get(),
                    () -> MPPLConfig.INTEGRATED_ORE_STORAGE.get());
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withBounding(new com.mppl.content.block.IntegratedOreBoundingHandler());
            builder.withCustomShape(INTEGRATED_ORE_SHAPES);
            java.util.Set<Upgrade> supported = new java.util.LinkedHashSet<>(
                    java.util.List.of(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING));
            Upgrade stack = com.mppl.content.MekTierCompat.stackUpgrade();
            if (stack != null) {
                supported.add(stack);
            }
            Upgrade creative = com.mppl.content.MekTierCompat.creativeUpgrade();
            if (creative != null) {
                supported.add(creative);
            }
            builder.with(new mekanism.common.block.attribute.AttributeUpgradeSupport(supported));
            integratedOreProcessorType = builder.build();
        }
        return integratedOreProcessorType;
    }

    private static Machine<TileEntityChemicalAsyncProcessor> chemicalAsyncBlockType() {
        if (chemicalAsyncType == null) {
            ILangEntry description = () -> "description." + MODID + ".chemical_asynchronous_processing_factory";
            var builder = Machine.MachineBuilder.createMachine(() -> CHEMICAL_ASYNC_TILE, description);
            builder.withGui(() -> CHEMICAL_ASYNC_CONTAINER, () -> "block." + MODID + ".chemical_asynchronous_processing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.CHEMICAL_ASYNC_USAGE.get(),
                    () -> MPPLConfig.CHEMICAL_ASYNC_STORAGE.get());
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            chemicalAsyncType = builder.build();
        }
        return chemicalAsyncType;
    }

    private static Machine<TileEntityPlasmaIonizer> plasmaIonizerBlockType() {
        if (plasmaIonizerType == null) {
            ILangEntry description = () -> "description." + MODID + ".miniature_tokamak";
            var builder = Machine.MachineBuilder.createMachine(() -> PLASMA_IONIZER_TILE, description);
            builder.withGui(() -> PLASMA_IONIZER_CONTAINER, () -> "block." + MODID + ".miniature_tokamak");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.REACTOR_USAGE.get(), () -> MPPLConfig.REACTOR_STORAGE.get());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            builder.with(new AttributeUpgradeable(targetSupplier(FactorySeries.TOKAMAK, ExtractingTier.BASIC)));
            plasmaIonizerType = builder.build();
        }
        return plasmaIonizerType;
    }

    private static Machine<TileEntityMiniatureStellarator> stellaratorBlockType() {
        if (stellaratorType == null) {
            ILangEntry description = () -> "description." + MODID + ".miniature_stellarator";
            var builder = Machine.MachineBuilder.createMachine(() -> STELLARATOR_TILE, description);
            builder.withGui(() -> STELLARATOR_CONTAINER, () -> "block." + MODID + ".miniature_stellarator");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.REACTOR_USAGE.get(), () -> MPPLConfig.REACTOR_STORAGE.get());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            builder.with(new AttributeUpgradeable(targetSupplier(FactorySeries.STELLARATOR, ExtractingTier.BASIC)));
            stellaratorType = builder.build();
        }
        return stellaratorType;
    }


    private static Machine<TileEntityBlackHoleHorizonCompressor> blackHoleHorizonCompressorBlockType() {
        if (blackHoleHorizonCompressorType == null) {
            ILangEntry description = () -> "description." + MODID + ".black_hole_horizon_compressor";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> BLACK_HOLE_HORIZON_COMPRESSOR_TILE, description);
            builder.withGui(() -> BLACK_HOLE_HORIZON_COMPRESSOR_CONTAINER,
                    () -> "block." + MODID + ".black_hole_horizon_compressor");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityBlackHoleHorizonCompressor.ENERGY_USAGE,
                    () -> TileEntityBlackHoleHorizonCompressor.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            blackHoleHorizonCompressorType = builder.build();
        }
        return blackHoleHorizonCompressorType;
    }

    private static Machine<TileEntityWhiteHoleHorizonDecompressor> whiteHoleHorizonDecompressorBlockType() {
        if (whiteHoleHorizonDecompressorType == null) {
            ILangEntry description = () -> "description." + MODID + ".white_hole_horizon_decompressor";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> WHITE_HOLE_HORIZON_DECOMPRESSOR_TILE, description);
            builder.withGui(() -> WHITE_HOLE_HORIZON_DECOMPRESSOR_CONTAINER,
                    () -> "block." + MODID + ".white_hole_horizon_decompressor");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityWhiteHoleHorizonDecompressor.ENERGY_USAGE,
                    () -> TileEntityWhiteHoleHorizonDecompressor.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            whiteHoleHorizonDecompressorType = builder.build();
        }
        return whiteHoleHorizonDecompressorType;
    }

    private static Machine<TileEntityCasualityEnrichingFactory> casualityEnrichingFactoryBlockType() {
        if (casualityEnrichingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_enriching_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_ENRICHING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_ENRICHING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_enriching_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityEnrichingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityEnrichingFactory.ENERGY_STORAGE);
            builder.withCustomShape(mekanism.common.content.blocktype.BlockShapes.getShape(mekanism.common.tier.FactoryTier.BASIC, mekanism.common.content.blocktype.FactoryType.ENRICHING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            casualityEnrichingFactoryType = builder.build();
        }
        return casualityEnrichingFactoryType;
    }

    private static Machine<TileEntityCasualitySmeltingFactory> casualitySmeltingFactoryBlockType() {
        if (casualitySmeltingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_smelting_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_SMELTING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_SMELTING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_smelting_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualitySmeltingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualitySmeltingFactory.ENERGY_STORAGE);
            builder.withCustomShape(mekanism.common.content.blocktype.BlockShapes.getShape(mekanism.common.tier.FactoryTier.BASIC, mekanism.common.content.blocktype.FactoryType.SMELTING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            casualitySmeltingFactoryType = builder.build();
        }
        return casualitySmeltingFactoryType;
    }

    private static Machine<TileEntityCasualityGrindingFactory> casualityGrindingFactoryBlockType() {
        if (casualityGrindingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_grinding_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_GRINDING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_GRINDING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_grinding_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityGrindingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityGrindingFactory.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            casualityGrindingFactoryType = builder.build();
        }
        return casualityGrindingFactoryType;
    }

    private static Machine<TileEntityCasualityReprocessingFactory> casualityReprocessingFactoryBlockType() {
        if (casualityReprocessingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_reprocessing_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_REPROCESSING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_REPROCESSING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_reprocessing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityReprocessingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityReprocessingFactory.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityReprocessingFactoryType = builder.build();
        }
        return casualityReprocessingFactoryType;
    }

    private static Machine<TileEntityCasualityPlasmaIonizingFactory> casualityPlasmaIonizingFactoryBlockType() {
        if (casualityPlasmaIonizingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_plasma_ionizing_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_PLASMA_IONIZING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_PLASMA_IONIZING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_plasma_ionizing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityPlasmaIonizingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityPlasmaIonizingFactory.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityPlasmaIonizingFactoryType = builder.build();
        }
        return casualityPlasmaIonizingFactoryType;
    }

    private static Machine<TileEntityCasualityCrackingFactory> casualityCrackingFactoryBlockType() {
        if (casualityCrackingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_cracking_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_CRACKING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_CRACKING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_cracking_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityCrackingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityCrackingFactory.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityCrackingFactoryType = builder.build();
        }
        return casualityCrackingFactoryType;
    }

    private static Machine<TileEntityCasualityCrashingFactory> casualityCrashingFactoryBlockType() {
        if (casualityCrashingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_crashing_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_CRASHING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_CRASHING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_crashing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityCrashingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityCrashingFactory.ENERGY_STORAGE);
            builder.withCustomShape(mekanism.common.content.blocktype.BlockShapes.getShape(mekanism.common.tier.FactoryTier.BASIC, mekanism.common.content.blocktype.FactoryType.CRUSHING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            casualityCrashingFactoryType = builder.build();
        }
        return casualityCrashingFactoryType;
    }

    private static Machine<TileEntityCasualityPurifyingFactory> casualityPurifyingFactoryBlockType() {
        if (casualityPurifyingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_purifying_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_PURIFYING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_PURIFYING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_purifying_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityPurifyingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityPurifyingFactory.ENERGY_STORAGE);
            builder.withCustomShape(mekanism.common.content.blocktype.BlockShapes.getShape(mekanism.common.tier.FactoryTier.BASIC, mekanism.common.content.blocktype.FactoryType.PURIFYING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityPurifyingFactoryType = builder.build();
        }
        return casualityPurifyingFactoryType;
    }

    private static Machine<TileEntityCasualityInjectingFactory> casualityInjectingFactoryBlockType() {
        if (casualityInjectingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_injecting_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_INJECTING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_INJECTING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_injecting_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityInjectingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityInjectingFactory.ENERGY_STORAGE);
            builder.withCustomShape(mekanism.common.content.blocktype.BlockShapes.getShape(mekanism.common.tier.FactoryTier.BASIC, mekanism.common.content.blocktype.FactoryType.INJECTING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityInjectingFactoryType = builder.build();
        }
        return casualityInjectingFactoryType;
    }

    private static Machine<TileEntityCasualityLeachingFactory> casualityLeachingFactoryBlockType() {
        if (casualityLeachingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_leaching_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_LEACHING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_LEACHING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_leaching_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityLeachingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityLeachingFactory.ENERGY_STORAGE);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityLeachingFactoryType = builder.build();
        }
        return casualityLeachingFactoryType;
    }

    private static Machine<TileEntityCasualityDissolvingFactory> casualityDissolvingFactoryBlockType() {
        if (casualityDissolvingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_dissolving_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_DISSOLVING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_DISSOLVING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_dissolving_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityDissolvingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityDissolvingFactory.ENERGY_STORAGE);
            builder.withCustomShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryBlockShapes.getShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType.DISSOLVING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityDissolvingFactoryType = builder.build();
        }
        return casualityDissolvingFactoryType;
    }

    private static Machine<TileEntityCasualityWashingFactory> casualityWashingFactoryBlockType() {
        if (casualityWashingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_washing_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_WASHING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_WASHING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_washing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityWashingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityWashingFactory.ENERGY_STORAGE);
            builder.withCustomShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryBlockShapes.getShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType.WASHING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityWashingFactoryType = builder.build();
        }
        return casualityWashingFactoryType;
    }

    private static Machine<TileEntityCasualityCrystallizingFactory> casualityCrystallizingFactoryBlockType() {
        if (casualityCrystallizingFactoryType == null) {
            ILangEntry description = () -> "description." + MODID + ".casuality_crystallizing_factory";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> CASUALITY_CRYSTALLIZING_FACTORY_TILE, description);
            builder.withGui(() -> CASUALITY_CRYSTALLIZING_FACTORY_CONTAINER,
                    () -> "block." + MODID + ".casuality_crystallizing_factory");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> TileEntityCasualityCrystallizingFactory.ENERGY_USAGE,
                    () -> TileEntityCasualityCrystallizingFactory.ENERGY_STORAGE);
            builder.withCustomShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryBlockShapes.getShape(com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType.CRYSTALLIZING));
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.CHEMICAL, Upgrade.MUFFLING);
            casualityCrystallizingFactoryType = builder.build();
        }
        return casualityCrystallizingFactoryType;
    }

    private static Machine<TileEntityAdvancedSeawaterPump> advancedSeawaterPumpBlockType() {
        if (advancedSeawaterPumpType == null) {
            ILangEntry description = () -> "description." + MODID + ".advanced_seawater_pump";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> ADVANCED_SEAWATER_PUMP_TILE, description);
            builder.withGui(() -> ADVANCED_SEAWATER_PUMP_CONTAINER,
                    () -> "block." + MODID + ".advanced_seawater_pump");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> 50L, () -> 4_096_000L);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            advancedSeawaterPumpType = builder.build();
        }
        return advancedSeawaterPumpType;
    }

    private static Machine<TileEntityDarkMatterDetector> darkMatterDetectorBlockType() {
        if (darkMatterDetectorType == null) {
            ILangEntry description = () -> "description." + MODID + ".dark_matter_detector";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> DARK_MATTER_DETECTOR_TILE, description);
            builder.withGui(() -> DARK_MATTER_DETECTOR_CONTAINER,
                    () -> "block." + MODID + ".dark_matter_detector");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID,
                    TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            // High placeholder values: 20 MFE/t usage, 200 MFE storage.
            builder.withEnergyConfig(() -> 50_000_000L, () -> 500_000_000L);
            builder.withCustomShape(com.jerry.mekmm.common.content.blocktype.MoreMachineBlockShapes.AMBIENT_GAS_COLLECTOR);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            darkMatterDetectorType = builder.build();
        }
        return darkMatterDetectorType;
    }

    private static Machine<TileEntityRadioisotopeThermoelectricGenerator> radioisotopeGeneratorBlockType() {
        if (radioisotopeGeneratorType == null) {
            ILangEntry description = () -> "description." + MODID + ".radioisotope_thermoelectric_generator";
            var builder = Machine.MachineBuilder.createMachine(
                    () -> RADIOISOTOPE_THERMOELECTRIC_GENERATOR_TILE, description);
            builder.withGui(() -> RADIOISOTOPE_THERMOELECTRIC_GENERATOR_CONTAINER,
                    () -> "block." + MODID + ".radioisotope_thermoelectric_generator");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            // 1 GFE = 2,500,000,000 J internal; max rated output 200 MFE/t = 500,000,000 J/t.
            builder.withEnergyConfig(() -> 0L, () -> 2_500_000_000L);
            builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
            builder.withBounding(new com.mppl.content.block.TwoHighBoundingHandler());
            builder.withCustomShape(GENERATOR_SHAPES);
            // The generator uses a BasicEnergyContainer output (not MachineEnergyContainer), so
            // do not advertise an energy upgrade it cannot apply; muffling is safe.
            builder.withSupportedUpgrades(Upgrade.MUFFLING);
            radioisotopeGeneratorType = builder.build();
        }
        return radioisotopeGeneratorType;
    }

    private MPPLRegistration() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        CHEMICALS.register(modBus);
        TILES.register(modBus);
        CONTAINERS.register(modBus);
        TABS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        DATA_COMPONENTS.register(modBus);
        com.mppl.recipe.condition.MPPLRecipeConditions.register(modBus);
    }
}
