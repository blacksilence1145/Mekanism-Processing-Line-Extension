package com.mppl.datagen;

import com.mppl.MPPLMod;
import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeStateActive;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 方块状态与方块模型生成。
 *
 * 我们的机器直接复用 Mekanism 化学清洗机与 MekMM 清洗工厂的模型，
 * 所以这里生成的 blockstate 只做两件事：指向外部模型、按 facing 旋转。
 */
public class MPPLBlockStateProvider extends BlockStateProvider {

    private final ExistingFileHelper helper;

    public MPPLBlockStateProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, MPPLRegistration.MODID, helper);
        this.helper = helper;
    }

    @Override
    protected void registerStatesAndModels() {
        for (ExtractingTier tier : ExtractingTier.values()) {
            if (!tier.isAvailable() || !MPPLRegistration.MACHINES.containsKey(tier)) {
                continue;
            }
            Block block = MPPLRegistration.MACHINES.get(tier).get();
            machine(block, tier.blockModel(false), tier.blockModel(true));
        }
        // 新工厂系列：几何参考 mekmm（氧化/复制/加压反应工厂），模型与贴图均为本模组自建；
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING, FactorySeries.ADSORPTION}) {
            java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> blocks =
                    MPPLRegistration.FACTORY_MACHINES.get(series);
            if (blocks == null) {
                continue;
            }
            String folder = switch (series) {
                case STELLARATOR -> "stellarator";
                case TOKAMAK -> "tokamak";
                case REPROCESSING -> "reprocessing";
                case GRINDING -> "grinding";
                default -> "leaching";
            };
            for (var entry : blocks.entrySet()) {
                ExtractingTier tier = entry.getKey();
                ResourceLocation inactive;
                ResourceLocation active;
                if (series == FactorySeries.ADSORPTION) {
                    // 吸附工厂与其它工厂共用机身：正面警戒条 + 顶部等级 LED 灯条。
                    // 不使用单一占位贴图，保持“通用工厂外观”。
                    inactive = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                            "block/factory/" + tier.id());
                    active = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                            "block/factory/active/" + tier.id());
                } else {
                    inactive = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                            "block/factory/" + folder + "/" + tier.id());
                    active = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                            "block/factory/" + folder + "/active/" + tier.id());
                }
                machine(entry.getValue().get(), inactive, active);
            }
        }
        // 两台单体机：同几何、不同正面贴图（托卡马克=环形窗，仿星器=螺旋窗）
        ResourceLocation tokamak = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/chamber_b_tokamak");
        ResourceLocation stellarator = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/chamber_b_stellarator");
        machine(MPPLRegistration.PLASMA_IONIZER.get(), tokamak, tokamak);
        machine(MPPLRegistration.STELLARATOR.get(), stellarator, stellarator);

        // 化学品异步处理工厂：复用 chamber 几何，正面换 3×3 化学端口贴图（active 与 inactive 同模型）。
        ResourceLocation asyncModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/chamber_c_async");
        machine(MPPLRegistration.CHEMICAL_ASYNC.get(), asyncModel, asyncModel);

        // 大型异步处理工厂：控制器位于底面中心；包围盒已是 3×3×3，但碰撞/选择形状与当前占位模型
        // 仍只覆盖 3×3×2；顶层正式模型需要分体/自定义渲染（标准 BlockElement 的 y 上限为 32）。
        ResourceLocation largeAsyncModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/large_async");
        machine(MPPLRegistration.LARGE_CHEMICAL_ASYNC.get(), largeAsyncModel, largeAsyncModel);

        // 大型化学清洗机：控制器+26 个 bounding 格由 BER 用同一占位方块模型画成 3×3×3。
        ResourceLocation largeWasherModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/large_washer");
        machine(MPPLRegistration.LARGE_CHEMICAL_WASHER.get(), largeWasherModel, largeWasherModel);

        // 集成矿物处理系统：占位方块模型（六面 machine_top_simple）；完整 5×2×3 由 BER 绘制。
        models().cubeAll("integrated_ore_placeholder", modLoc("block/machine_top_simple"));
        ResourceLocation integratedModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/integrated_ore_placeholder");
        machine(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get(), integratedModel, integratedModel);

        // 1.2.0 第二批机器：先进海水泵复用 MekanismElements 海泵模型；暗物质探测器占位完整方块；
        // 同位素热电机使用本项目简单占位方块（machine_top_simple）+ 下层四个 LED 端口。
        ResourceLocation soupPumpModel = ResourceLocation.fromNamespaceAndPath(
                "mekanismelements", "block/seawater_pump");
        machine(MPPLRegistration.ADVANCED_SEAWATER_PUMP.get(), soupPumpModel, soupPumpModel);
        models().cubeAll("dark_matter_detector", modLoc("block/machine_top_simple"));
        ResourceLocation darkMatterModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/dark_matter_detector");
        machine(MPPLRegistration.DARK_MATTER_DETECTOR.get(), darkMatterModel, darkMatterModel);
        ResourceLocation generatorModel = modLoc("block/radioisotope_thermoelectric_generator");
        machine(MPPLRegistration.RADIOISOTOPE_THERMOELECTRIC_GENERATOR.get(), generatorModel, generatorModel);
        models().cubeAll("black_hole_horizon_compressor", modLoc("block/machine_top_simple"));
        ResourceLocation blackHoleModel = modLoc("block/black_hole_horizon_compressor");
        machine(MPPLRegistration.BLACK_HOLE_HORIZON_COMPRESSOR.get(), blackHoleModel, blackHoleModel);
        models().cubeAll("white_hole_horizon_decompressor", modLoc("block/machine_top_simple"));
        ResourceLocation whiteHoleModel = modLoc("block/white_hole_horizon_decompressor");
        machine(MPPLRegistration.WHITE_HOLE_HORIZON_DECOMPRESSOR.get(), whiteHoleModel, whiteHoleModel);
        ResourceLocation casualityFactoryInactive = modLoc("block/casuality_enriching_factory");
        ResourceLocation casualityFactoryActive = modLoc("block/casuality_enriching_factory_active");
        machine(MPPLRegistration.CASUALITY_ENRICHING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_SMELTING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_GRINDING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_REPROCESSING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_CRACKING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_CRASHING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_PURIFYING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_INJECTING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_LEACHING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_DISSOLVING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_WASHING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        machine(MPPLRegistration.CASUALITY_CRYSTALLIZING_FACTORY.get(), casualityFactoryInactive, casualityFactoryActive);
        simpleBlock(MPPLRegistration.COMPRESSED_DENSE_DUST_BLOCK.get(),
                models().cubeAll("compressed_dense_dust", modLoc("block/compressed_dense_dust")));

        // 单体研磨机：几何与工厂共用压模工厂 body；单机用独立正面贴图与 machine_top_simple 顶面，研磨工厂顶面用 factory_top_simple。
        ResourceLocation grinderModel = ResourceLocation.fromNamespaceAndPath(
                MPPLRegistration.MODID, "block/grinder");
        machine(MPPLRegistration.GRINDER.get(), grinderModel, grinderModel);

        // 钴系列基础方块。
        simpleBlockWithItem(MPPLRegistration.COBALT_ORE.get(),
                models().cubeAll("cobalt_ore", modLoc("block/cobalt_ore")));
        simpleBlockWithItem(MPPLRegistration.DEEPSLATE_COBALT_ORE.get(),
                models().cubeAll("deepslate_cobalt_ore", modLoc("block/deepslate_cobalt_ore")));
        simpleBlockWithItem(MPPLRegistration.RAW_COBALT_BLOCK.get(),
                models().cubeAll("raw_cobalt_block", modLoc("block/raw_cobalt_block")));
        simpleBlockWithItem(MPPLRegistration.COBALT_BLOCK.get(),
                models().cubeAll("cobalt_block", modLoc("block/cobalt_block")));

        // 1.2.0：钨保底矿物（仅无外部钨源时注册）与砂叶花。
        if (MPPLRegistration.TUNGSTEN_ORE != null) {
            simpleBlockWithItem(MPPLRegistration.TUNGSTEN_ORE.get(),
                    models().cubeAll("tungsten_ore", modLoc("block/tungsten_ore")));
            simpleBlockWithItem(MPPLRegistration.DEEPSLATE_TUNGSTEN_ORE.get(),
                    models().cubeAll("deepslate_tungsten_ore",
                            modLoc("block/deepslate_tungsten_ore")));
            simpleBlockWithItem(MPPLRegistration.RAW_TUNGSTEN_BLOCK.get(),
                    models().cubeAll("raw_tungsten_block", modLoc("block/raw_tungsten_block")));
            simpleBlockWithItem(MPPLRegistration.TUNGSTEN_BLOCK.get(),
                    models().cubeAll("tungsten_block", modLoc("block/tungsten_block")));
        }
        simpleBlockWithItem(MPPLRegistration.TUNGSTEN_STEEL_BLOCK.get(),
                models().cubeAll("tungstensteel_block", modLoc("block/tungstensteel_block")));
        simpleBlockWithItem(MPPLRegistration.TUNGSTEN_STEEL_CASING.get(),
                models().cubeAll("tungstensteel_casing", modLoc("block/tungstensteel_casing")));
        simpleBlock(MPPLRegistration.SANDLEAF.get(),
                models().cross("sandleaf", modLoc("block/sandleaf")));
    }

    private void machine(Block block, ResourceLocation inactive, ResourceLocation active) {
        {
            ModelFile inactiveModel = new ModelFile.UncheckedModelFile(inactive);
            ModelFile activeModel = new ModelFile.UncheckedModelFile(active);
            AttributeStateActive activeAttribute = Attribute.get(block.defaultBlockState(), AttributeStateActive.class);

            getVariantBuilder(block).forAllStates(state -> {
                boolean isActive = activeAttribute != null && activeAttribute.isActive(state);
                Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                // 模型默认正面朝南（Mekanism 的约定）：north 不旋转，其余依次 90/180/270
                int rotation = switch (facing) {
                    case NORTH -> 0;
                    case EAST -> 90;
                    case SOUTH -> 180;
                    case WEST -> 270;
                    default -> 0;
                };
                return ConfiguredModel.builder()
                        .modelFile(isActive ? activeModel : inactiveModel)
                        .rotationY(rotation)
                        .build();
            });
        }
    }



    private static String name(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}
