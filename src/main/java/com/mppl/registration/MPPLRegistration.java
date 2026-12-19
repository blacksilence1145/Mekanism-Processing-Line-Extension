package com.mppl.registration;

import com.mppl.MPPLConfig;
import net.minecraft.world.level.block.entity.BlockEntityType;

import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.content.OreKind;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityMiniatureStellarator;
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
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.registries.MekanismBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** 所有注册项集中在这里 */
public final class MPPLRegistration {

    public static final String MODID = "mekanism_processing_line_extension";

    /** 工厂系列仅在 Mekanism: More Machine 存在时注册（mekmm 为可选依赖） */
    private static final boolean MEKMM_LOADED = net.neoforged.fml.ModList.get().isLoaded("mekmm");
    private static final boolean MEK_ENERGISTICS_LOADED = net.neoforged.fml.ModList.get().isLoaded("mekenergistics");

    private static BlockEntityType.BlockEntitySupplier<TileEntityLeachingFactory> factoryTileSupplier() {
        if (MEK_ENERGISTICS_LOADED) {
            return com.mppl.compat.mekenergistics.MeCompatHooks.factoryTileSupplier();
        }
        return TileEntityLeachingFactory::new;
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
            if (tier.isFactory() && !MEKMM_LOADED) {
                continue;
            }
            ids.add(ResourceLocation.fromNamespaceAndPath(MODID, tier.blockName()));
            if (tier.isFactory()) {
                for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR,
                        FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
                    ids.add(ResourceLocation.fromNamespaceAndPath(MODID, tier.blockName(series)));
                }
            }
        }
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "miniature_tokamak"));
        ids.add(ResourceLocation.fromNamespaceAndPath(MODID, "miniature_stellarator"));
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

    public static final TileEntityTypeDeferredRegister TILES = new TileEntityTypeDeferredRegister(MODID);
    public static final ContainerTypeDeferredRegister CONTAINERS = new ContainerTypeDeferredRegister(MODID);

    // ---- 化学品 ----
    /** 等离子体：微缩托卡马克的产物、反质子核合成器的输入 */
    public static final DeferredChemical<Chemical> PLASMA = CHEMICALS.register("plasma", 0xFF9FD8FF);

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
                        // 排序：先单体浸出室，再工厂按 Mek 4 / EM 5 / MEKE 4 / EME 4
                        output.accept(MACHINE_ITEMS.get(ExtractingTier.SINGLE).get());
                        output.accept(PLASMA_IONIZER_ITEM.get());
                        output.accept(STELLARATOR_ITEM.get());
                        ExtractingTier.factoryTiersInDisplayOrder().forEach(tier -> {
                            ItemRegistryObject<BlockItem> item = MACHINE_ITEMS.get(tier);
                            if (item != null) {
                                output.accept(item.get());
                            }
                        });
                        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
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

                        ORE_PLASMA.keySet().forEach(ore -> {
                            output.accept(ORE_PELLET.get(ore).get());
                            output.accept(ORE_FRAGMENT.get(ore).get());
                            output.accept(ORE_CRYSTAL.get(ore).get());
                        });
                    })
                    .build());

    /** 新的创造栏：本模组新矿种注册的 Mek 原生倍矿中间产物（clump/shard/crystal/dirty_dust/dust） */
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

    private static Item moreIntermediatesIcon() {
        for (ItemRegistryObject<Item> item : ORE_CLUMP.values()) {
            return item.get();
        }
        if (!ORE_PELLET.isEmpty()) {
            return ORE_PELLET.values().iterator().next().get();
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
            if (tier.isFactory() && !MEKMM_LOADED) {
                // 工厂依赖 mekmm；mekmm 缺失时仅注册单体机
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
            MACHINE_ITEMS.put(tier, ITEMS.register(tier.blockName(),
                    (Supplier<BlockItem>) () -> createItem(block.get(), tier)));
            TILE_TYPES.put(tier, TILES.mekBuilder(block, factoryTileSupplier())
                    .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                    .build());
        }

        // 每种矿物的中间产物
        for (OreKind ore : OreKind.values()) {
            if (!ore.isAvailable() || !MPPLConfig.isOreEnabled(ore.id())) {
                continue;
            }
            ORE_PLASMA.put(ore.id(), CHEMICALS.register(ore.plasmaName(), 0xFF000000 | ore.tint()));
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
        PLASMA_IONIZER_ITEM = ITEMS.register("miniature_tokamak",
                (Supplier<BlockItem>) () -> createPlainMachineItem(PLASMA_IONIZER.get()));
        PLASMA_IONIZER_TILE = TILES.mekBuilder(PLASMA_IONIZER, plasmaTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        PLASMA_IONIZER_CONTAINER = CONTAINERS.register("miniature_tokamak", TileEntityPlasmaIonizer.class);

        // 微缩仿星器
        STELLARATOR = BLOCKS.register("miniature_stellarator",
                () -> new BlockTile.BlockTileModel<>(stellaratorBlockType(), PROPS));
        STELLARATOR_ITEM = ITEMS.register("miniature_stellarator",
                (Supplier<BlockItem>) () -> createPlainMachineItem(STELLARATOR.get()));
        STELLARATOR_TILE = TILES.mekBuilder(STELLARATOR, stellaratorTileSupplier())
                .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                .build();
        STELLARATOR_CONTAINER = CONTAINERS.register("miniature_stellarator", TileEntityMiniatureStellarator.class);

        // 新工厂系列：每个工厂等级一套（basic..creative / absolute.. / absolute_overclocked..）
        // 仅在 mekmm 存在时注册（等级工厂再按 EM/MEKE/EME 各自存在情况决定）
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
            if (!MEKMM_LOADED) {
                continue;
            }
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
                items.put(tier, ITEMS.register(name, (Supplier<BlockItem>) () -> createItem(block.get(), tier)));
                tiles.put(tier, TILES.mekBuilder(block, factoryTileSupplier())
                        .serverTicker((level, pos, state, tile) -> mekanism.common.tile.base.TileEntityMekanism.tickServer(level, pos, state, tile))
                        .build());
            }
        }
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

    private static Machine<TileEntityLeachingFactory> blockType(ExtractingTier tier) {
        return BLOCK_TYPES.computeIfAbsent(tier, t -> buildBlockType(t, upgradeTarget(t)));
    }

    private static Supplier<BlockRegistryObject<?, ?>> upgradeTarget(ExtractingTier tier) {
        return upgradeTarget(FactorySeries.LEACHING, tier);
    }

    private static Supplier<BlockRegistryObject<?, ?>> upgradeTarget(FactorySeries series, ExtractingTier tier) {
        if (tier == ExtractingTier.SINGLE && !MEKMM_LOADED) {
            return null; // 没有工厂可升
        }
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
        builder.withCustomShape(MACHINE_SHAPES);
        if (tier.mekTier() != null) {
            builder.with(new AttributeTier<>(tier.mekTier()));
        }
        boolean extraFamily = tier.family() == ExtractingTier.Family.MEKE || tier.family() == ExtractingTier.Family.EME;
        if (upgradeTarget != null) {
            builder.with(new AttributeUpgradeable(upgradeTarget));
        }
        if (upgradeTarget != null || extraFamily || tier == ExtractingTier.SINGLE) {
            java.util.Set<Upgrade> supported = new java.util.LinkedHashSet<>(java.util.List.of(
                    Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING));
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
        } else {
            builder.withEnergyConfig(
                    () -> MPPLConfig.REACTOR_USAGE.get(),
                    () -> (long) tier.processes() * MPPLConfig.REACTOR_STORAGE.get());
        }
        builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
        builder.with(Attributes.SECURITY, Attributes.ACTIVE, new AttributeStateFacing());
        var seriesShape = switch (series) {
            case STELLARATOR -> STELLARATOR_SHAPES;
            case TOKAMAK -> TOKAMAK_SHAPES;
            case REPROCESSING -> REPROCESSING_SHAPES;
            default -> MACHINE_SHAPES;
        };
        builder.withCustomShape(seriesShape);
        if (tier.mekTier() != null) {
            builder.with(new AttributeTier<>(tier.mekTier()));
        }
        boolean extraFamily = tier.family() == ExtractingTier.Family.MEKE || tier.family() == ExtractingTier.Family.EME;
        if (upgradeTarget != null) {
            builder.with(new AttributeUpgradeable(upgradeTarget));
        }
        if (upgradeTarget != null || extraFamily) {
            java.util.Set<Upgrade> supported = new java.util.LinkedHashSet<>(java.util.List.of(
                    Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING));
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

    private static Machine<TileEntityPlasmaIonizer> plasmaIonizerBlockType() {
        if (plasmaIonizerType == null) {
            ILangEntry description = () -> "description." + MODID + ".miniature_tokamak";
            var builder = Machine.MachineBuilder.createMachine(() -> PLASMA_IONIZER_TILE, description);
            builder.withGui(() -> PLASMA_IONIZER_CONTAINER, () -> "block." + MODID + ".miniature_tokamak");
            builder.withSideConfig(TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.ENERGY);
            builder.withEnergyConfig(() -> MPPLConfig.REACTOR_USAGE.get(), () -> MPPLConfig.REACTOR_STORAGE.get());
            builder.withCustomShape(TOKAMAK_SHAPES);
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            if (MEKMM_LOADED) {
                builder.with(new AttributeUpgradeable(targetSupplier(FactorySeries.TOKAMAK, ExtractingTier.BASIC)));
            }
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
            builder.withCustomShape(STELLARATOR_SHAPES);
            builder.withSupportedUpgrades(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING);
            if (MEKMM_LOADED) {
                builder.with(new AttributeUpgradeable(targetSupplier(FactorySeries.STELLARATOR, ExtractingTier.BASIC)));
            }
            stellaratorType = builder.build();
        }
        return stellaratorType;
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
        com.mppl.recipe.condition.MPPLRecipeConditions.register(modBus);
    }
}
