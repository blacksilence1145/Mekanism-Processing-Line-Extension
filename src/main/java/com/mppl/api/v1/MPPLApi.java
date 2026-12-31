package com.mppl.api.v1;

import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stable public entry point for Mekanism: Processing Line Extension.
 *
 * <p>No AE2 or Mek-Energistics types appear in this API. All methods are safe to call
 * when Mek-Energistics is absent.</p>
 */
public final class MPPLApi {
    public static final String MODID = "mekanism_processing_line_extension";
    public static final int API_VERSION = 1;
    /** Suggested AE pattern NBT key for the recipe snapshot token. */
    public static final String PATTERN_SNAPSHOT_KEY = "MPPLRecipeSnapshot";

    public static int apiVersion() {
        return API_VERSION;
    }

    /** Stable recipe-affecting configuration snapshot. Old patterns must be rejected when this changes. */
    public static String recipeSnapshotId() {
        return MPPLRecipeCatalog.snapshotId();
    }

    public static boolean isRecipeSnapshotCurrent(String snapshotId) {
        return MPPLRecipeCatalog.isSnapshotCurrent(snapshotId);
    }

    /** Writes the current recipe snapshot token into the supplied pattern tag. */
    public static void writePatternSnapshot(CompoundTag tag) {
        if (tag != null) {
            tag.putString(PATTERN_SNAPSHOT_KEY, recipeSnapshotId());
        }
    }

    /** Returns false for a legacy/missing token or after any recipe-affecting config change. */
    public static boolean isPatternSnapshotCurrent(CompoundTag tag) {
        return tag != null && isRecipeSnapshotCurrent(tag.getString(PATTERN_SNAPSHOT_KEY));
    }

    public static String targetId(MachineSeries series) {
        return series.targetId();
    }

    /** All registered MPPL machine blocks. */
    public static List<MachineDescriptor> machines() {
        Map<ResourceLocation, MachineDescriptor> out = new LinkedHashMap<>();
        for (Map.Entry<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> entry
                : MPPLRegistration.MACHINES.entrySet()) {
            ExtractingTier tier = entry.getKey();
            if (!tier.hasTileEntity()) {
                continue;
            }
            Block block = entry.getValue().get();
            getMachine(block).ifPresent(descriptor -> out.putIfAbsent(descriptor.blockId(), descriptor));
        }
        for (Map.Entry<FactorySeries, Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>>> seriesEntry
                : MPPLRegistration.FACTORY_MACHINES.entrySet()) {
            if (seriesEntry.getValue() == null) {
                continue;
            }
            for (Map.Entry<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> entry
                    : seriesEntry.getValue().entrySet()) {
                ExtractingTier tier = entry.getKey();
                if (!tier.hasTileEntity()) {
                    continue;
                }
                Block block = entry.getValue().get();
                getMachine(block).ifPresent(descriptor -> out.putIfAbsent(descriptor.blockId(), descriptor));
            }
        }
        if (MPPLRegistration.PLASMA_IONIZER != null) {
            getMachine(MPPLRegistration.PLASMA_IONIZER.get()).ifPresent(descriptor ->
                    out.putIfAbsent(descriptor.blockId(), descriptor));
        }
        if (MPPLRegistration.STELLARATOR != null) {
            getMachine(MPPLRegistration.STELLARATOR.get()).ifPresent(descriptor ->
                    out.putIfAbsent(descriptor.blockId(), descriptor));
        }
        return List.copyOf(out.values());
    }

    public static Optional<MachineDescriptor> machine(BlockEntity blockEntity) {
        return blockEntity == null ? Optional.empty() : getMachine(blockEntity.getBlockState().getBlock());
    }

    public static Optional<MachineDescriptor> machine(Block block) {
        return getMachine(block);
    }

    private static Optional<MachineDescriptor> getMachine(Block block) {
        if (block == null) {
            return Optional.empty();
        }
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
        if (blockId == null) {
            return Optional.empty();
        }
        if (MPPLRegistration.PLASMA_IONIZER != null && block == MPPLRegistration.PLASMA_IONIZER.get()) {
            return Optional.of(new MachineDescriptor(blockId, MachineSeries.TOKAMAK, "single", true, 1));
        }
        if (MPPLRegistration.STELLARATOR != null && block == MPPLRegistration.STELLARATOR.get()) {
            return Optional.of(new MachineDescriptor(blockId, MachineSeries.STELLARATOR, "single", true, 1));
        }
        ExtractingTier tier = MPPLRegistration.BLOCK_TO_TIER.get(block);
        if (tier == null || !tier.hasTileEntity()) {
            return Optional.empty();
        }
        FactorySeries factorySeries = MPPLRegistration.BLOCK_TO_SERIES.get(block);
        MachineSeries series = factorySeries == null ? MachineSeries.LEACHING : toPublicSeries(factorySeries);
        boolean single = !tier.isFactory();
        return Optional.of(new MachineDescriptor(blockId, series, single ? "single" : tier.id(),
                single, tier.processes()));
    }

    private static MachineSeries toPublicSeries(FactorySeries series) {
        return switch (series) {
            case LEACHING -> MachineSeries.LEACHING;
            case STELLARATOR -> MachineSeries.STELLARATOR;
            case TOKAMAK -> MachineSeries.TOKAMAK;
            case REPROCESSING -> MachineSeries.REPROCESSING;
            case GRINDING -> MachineSeries.GRINDING;
            case ADSORPTION -> MachineSeries.ADSORPTION;
        };
    }

    public static Optional<MPPLMachineHost> host(BlockEntity blockEntity) {
        return blockEntity instanceof MPPLMachineHost host ? Optional.of(host) : Optional.empty();
    }

    public static List<MPPLRecipeEntry> recipes() {
        return MPPLRecipeCatalog.entries();
    }

    public static List<MPPLRecipeEntry> recipes(RecipeManager manager, HolderLookup.Provider registries) {
        return MPPLRecipeCatalog.entries(manager, registries);
    }

    private MPPLApi() {
    }
}
