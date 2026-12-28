package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.OreKind;
import com.mppl.content.FactorySeries;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedModules;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** 物品模型：直接继承对应方块模型 */
public class MPPLItemModelProvider extends ItemModelProvider {

    public MPPLItemModelProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, MPPLRegistration.MODID, helper);
    }

    @Override
    protected void registerModels() {
        for (IntegratedModuleSpec spec : IntegratedModules.all()) {
            generated(spec.id(), "item/module/" + spec.id());
        }
        generated("void_gauge_dropper", "item/void_gauge_dropper");
        generated("guide", "item/guide");
        for (ExtractingTier tier : ExtractingTier.values()) {
            if (!MPPLRegistration.MACHINE_ITEMS.containsKey(tier)) {
                continue;
            }
            String name = tier.blockName();
            getBuilder(name).parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(tier.blockModel(false)));
        }
        // 新工厂系列：父模型指向本系列自己的工厂模型
        for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING}) {
            java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block>> blocks =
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
        getBuilder("chemical_asynchronous_processing_factory").parent(
                new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/chamber_c_async")));
        var largeAsyncItem = getBuilder("large_chemical_asynchronous_processing_factory")
                .parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/large_async")));
        // Mirror MEKMM's large gas generator item rendering so the 3x3x3 structure
        // fits inside the inventory/hand instead of being drawn at full size.
        // The current placeholder model is still 3x3x2; the final model needs a split/custom renderer.
        var largeAsyncTransforms = largeAsyncItem.transforms();
        largeAsyncTransforms.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
                .rotation(75, 45, 0).translation(0, 4, 0).scale(0.15F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                .rotation(75, 135, 0).translation(0, 4, 0).scale(0.15F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                .rotation(0, 135, 0).translation(0, 0.5F, 0.75F).scale(0.2F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND)
                .rotation(0, 45, 0).translation(0, 0.5F, 0.75F).scale(0.15F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.GROUND)
                .translation(0, 4, 0).scale(0.2F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.GUI)
                .rotation(30, -135, 0).translation(0, -2.7F, 0).scale(0.2F).end();
        largeAsyncTransforms.transform(ItemDisplayContext.FIXED)
                .scale(0.25F).end();
        largeAsyncTransforms.end();
        getBuilder("large_chemical_washer").parent(
                new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/large_washer")));
        getBuilder("grinder").parent(
                new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/grinder")));
        getBuilder("integrated_ore_processing_system").parent(
                new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                        ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "block/integrated_ore_placeholder")));

        // 1.2.0：钨/富集钨/钨钢/砂叶物品模型
        generated("raw_tungsten", "item/raw_tungsten");
        generated("tungsten_ingot", "item/tungsten_ingot");
        generated("tungsten_nugget", "item/tungsten_nugget");
        generated("enriched_tungsten", "item/enriched_tungsten");
        // 钴系列基础物品；原生中间产物在下方 OreKind 循环中生成。
        generated("raw_cobalt", "item/raw_cobalt");
        generated("cobalt_ingot", "item/cobalt_ingot");
        generated("cobalt_nugget", "item/cobalt_nugget");
        generated("enriched_cobalt", "item/enriched_cobalt");
        generated("tungstensteel_dust", "item/tungstensteel_dust");
        generated("tungstensteel_ingot", "item/tungstensteel_ingot");
        generated("tungstensteel_nugget", "item/tungstensteel_nugget");
        generated("sandleaf", "item/sandleaf");
        generated("sandleaf_dust", "item/sandleaf_dust");

        // 每种矿物的中间产物：各自独立贴图（球/残片/污浊水晶）
        for (OreKind ore : OreKind.values()) {
            generated(ore.pelletName(), "item/" + ore.pelletName());
            generated(ore.fragmentName(), "item/" + ore.fragmentName());
            generated(ore.crystalName(), "item/" + ore.crystalName());
            generated(ore.halogenDustName(), "item/" + ore.halogenDustName());
            if (ore.definesNativeIntermediates()) {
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
