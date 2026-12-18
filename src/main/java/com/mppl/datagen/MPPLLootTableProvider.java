package com.mppl.datagen;

import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** 方块战利品表：开采后掉落自身 */
public class MPPLLootTableProvider extends LootTableProvider {

    public MPPLLootTableProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, Set.of(), List.of(
                new SubProviderEntry(CEBlockLoot::new, LootContextParamSets.BLOCK)),
                registries);
    }

    private static final class CEBlockLoot extends BlockLootSubProvider {

        private CEBlockLoot(HolderLookup.Provider registries) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        }

        @Override
        protected void generate() {
            for (ExtractingTier tier : ExtractingTier.values()) {
                var machine = MPPLRegistration.MACHINES.get(tier);
                if (machine != null) {
                    dropSelf(machine.get());
                }
            }
            for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
                java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> blocks =
                        MPPLRegistration.FACTORY_MACHINES.get(series);
                if (blocks != null) {
                    blocks.values().forEach(block -> dropSelf(block.get()));
                }
            }
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            List<Block> blocks = new ArrayList<>();
            for (ExtractingTier tier : ExtractingTier.values()) {
                var machine = MPPLRegistration.MACHINES.get(tier);
                if (machine != null) {
                    blocks.add(machine.get());
                }
            }
            for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING}) {
                java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> seriesBlocks =
                        MPPLRegistration.FACTORY_MACHINES.get(series);
                if (seriesBlocks != null) {
                    seriesBlocks.values().forEach(block -> blocks.add(block.get()));
                }
            }
            return blocks;
        }
    }
}
