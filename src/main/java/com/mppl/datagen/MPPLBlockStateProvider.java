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
        // 新工厂系列：几何参考 mekmm（氧化/复制/加压反应工厂），模型与贴图均为本模组自建
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
            java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> blocks =
                    MPPLRegistration.FACTORY_MACHINES.get(series);
            if (blocks == null) {
                continue;
            }
            String folder = series == FactorySeries.STELLARATOR ? "stellarator"
                    : series == FactorySeries.TOKAMAK ? "tokamak" : "reprocessing";
            for (var entry : blocks.entrySet()) {
                ExtractingTier tier = entry.getKey();
                ResourceLocation inactive = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                        "block/factory/" + folder + "/" + tier.id());
                ResourceLocation active = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                        "block/factory/" + folder + "/active/" + tier.id());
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
