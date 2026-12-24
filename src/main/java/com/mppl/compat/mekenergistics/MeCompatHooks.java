package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.MePatternAutomation;
import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityMiniatureStellarator;
import com.mppl.content.tile.TileEntityPlasmaIonizer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.List;

/** Loaded only while Mek-Energistics is present. */
public final class MeCompatHooks {
    public static BlockEntityType.BlockEntitySupplier<TileEntityLeachingFactory> factoryTileSupplier() {
        return MeTileEntityLeachingFactory::new;
    }

    public static BlockEntityType.BlockEntitySupplier<TileEntityPlasmaIonizer> plasmaTileSupplier() {
        return MeTileEntityPlasmaIonizer::new;
    }

    public static BlockEntityType.BlockEntitySupplier<TileEntityMiniatureStellarator> stellaratorTileSupplier() {
        return MeTileEntityMiniatureStellarator::new;
    }

    public static BlockEntityType.BlockEntitySupplier<TileEntityChemicalAsyncProcessor> chemicalAsyncTileSupplier() {
        return MeTileEntityChemicalAsyncProcessor::new;
    }

    public static BlockEntityType.BlockEntitySupplier<TileEntityLargeChemicalAsyncProcessor> largeChemicalAsyncTileSupplier() {
        return MeTileEntityLargeChemicalAsyncProcessor::new;
    }

    public static BlockEntityType.BlockEntitySupplier<TileEntityIntegratedOreProcessor> integratedOreTileSupplier() {
        return MeTileEntityIntegratedOreProcessor::new;
    }

    public static void registerPatternAutomationBlocks(List<ResourceLocation> ids) {
        ids.forEach(MePatternAutomation::registerBlock);
    }

    private MeCompatHooks() {
    }
}
