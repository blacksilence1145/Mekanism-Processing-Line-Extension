package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.MePatternAutomation;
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

    public static void registerPatternAutomationBlocks(List<ResourceLocation> ids) {
        ids.forEach(MePatternAutomation::registerBlock);
    }

    private MeCompatHooks() {
    }
}
