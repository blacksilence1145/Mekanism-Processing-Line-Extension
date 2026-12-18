package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** 物品模型：直接继承对应方块模型 */
public class MPPLItemModelProvider extends ItemModelProvider {

    public MPPLItemModelProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, MPPLRegistration.MODID, helper);
    }

    @Override
    protected void registerModels() {
        for (ExtractingTier tier : ExtractingTier.values()) {
            if (!MPPLRegistration.MACHINE_ITEMS.containsKey(tier)) {
                continue;
            }
            String name = tier.blockName();
            getBuilder(name).parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(tier.blockModel(false)));
        }
        // 新工厂系列：父模型指向本系列自己的工厂模型
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
            java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block>> blocks =
                    MPPLRegistration.FACTORY_MACHINES.get(series);
            if (blocks == null) {
                continue;
            }
            String folder = series == FactorySeries.STELLARATOR ? "stellarator"
                    : series == FactorySeries.TOKAMAK ? "tokamak" : "reprocessing";
            for (ExtractingTier tier : blocks.keySet()) {
                String name = tier.blockName(series);
                getBuilder(name).parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/factory/" + folder + "/" + tier.id())));
            }
        }
        // 新机器：占位模型
        getBuilder("miniature_tokamak").parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/chamber_b_tokamak")));
        getBuilder("miniature_stellarator").parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/chamber_b_stellarator")));

        // 每种矿物的中间产物：各自独立贴图（球/残片/污浊水晶）
        for (OreKind ore : OreKind.values()) {
            generated(ore.pelletName(), "item/" + ore.pelletName());
            generated(ore.fragmentName(), "item/" + ore.fragmentName());
            generated(ore.crystalName(), "item/" + ore.crystalName());
            if (ore.ownNativeIntermediates()) {
                generated(ore.clumpName(), "item/" + ore.clumpName());
                generated(ore.shardName(), "item/" + ore.shardName());
                generated(ore.nativeCrystalName(), "item/" + ore.nativeCrystalName());
                generated(ore.dirtyDustName(), "item/" + ore.dirtyDustName());
                generated(ore.dustName(), "item/" + ore.dustName());
            }
        }
    }

    private void generated(String name, String texturePath) {
        getBuilder(name)
                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath("minecraft", "item/generated")))
                .texture("layer0", modLoc(texturePath));
    }


}
