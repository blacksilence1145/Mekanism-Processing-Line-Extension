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
            for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING}) {
                java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> blocks =
                        MPPLRegistration.FACTORY_MACHINES.get(series);
                if (blocks != null) {
                    blocks.values().forEach(block -> dropSelf(block.get()));
                }
            }
            dropSelf(MPPLRegistration.CHEMICAL_ASYNC.get());
            dropSelf(MPPLRegistration.LARGE_CHEMICAL_ASYNC.get());
            dropSelf(MPPLRegistration.LARGE_CHEMICAL_WASHER.get());
            dropSelf(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get());
            dropSelf(MPPLRegistration.GRINDER.get());
            dropSelf(MPPLRegistration.TUNGSTEN_STEEL_BLOCK.get());
            dropSelf(MPPLRegistration.TUNGSTEN_STEEL_CASING.get());
            add(MPPLRegistration.COBALT_ORE.get(),
                    createOreDrop(MPPLRegistration.COBALT_ORE.get(), MPPLRegistration.RAW_COBALT.get()));
            add(MPPLRegistration.DEEPSLATE_COBALT_ORE.get(),
                    createOreDrop(MPPLRegistration.DEEPSLATE_COBALT_ORE.get(), MPPLRegistration.RAW_COBALT.get()));
            dropSelf(MPPLRegistration.RAW_COBALT_BLOCK.get());
            dropSelf(MPPLRegistration.COBALT_BLOCK.get());
            // 回退钨矿石/粗钨块使用 TungstenOreBlock / RawTungstenBlock 的直接掉落，
            // 不生成静态战利品表，避免外部钨来源存在时引用未注册的回退物品。
            dropSelf(MPPLRegistration.SANDLEAF.get());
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
            for (FactorySeries series : new FactorySeries[]{FactorySeries.STELLARATOR, FactorySeries.TOKAMAK, FactorySeries.REPROCESSING, FactorySeries.GRINDING}) {
                java.util.Map<ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<Block>> seriesBlocks =
                        MPPLRegistration.FACTORY_MACHINES.get(series);
                if (seriesBlocks != null) {
                    seriesBlocks.values().forEach(block -> blocks.add(block.get()));
                }
            }
            blocks.add(MPPLRegistration.CHEMICAL_ASYNC.get());
            blocks.add(MPPLRegistration.LARGE_CHEMICAL_ASYNC.get());
            blocks.add(MPPLRegistration.LARGE_CHEMICAL_WASHER.get());
            blocks.add(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM.get());
            blocks.add(MPPLRegistration.GRINDER.get());
            blocks.add(MPPLRegistration.TUNGSTEN_STEEL_BLOCK.get());
            blocks.add(MPPLRegistration.TUNGSTEN_STEEL_CASING.get());
            blocks.add(MPPLRegistration.COBALT_ORE.get());
            blocks.add(MPPLRegistration.DEEPSLATE_COBALT_ORE.get());
            blocks.add(MPPLRegistration.RAW_COBALT_BLOCK.get());
            blocks.add(MPPLRegistration.COBALT_BLOCK.get());
            blocks.add(MPPLRegistration.SANDLEAF.get());
            return blocks;
        }
    }
}
