package com.mppl.content.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Purifying stage: compressed shards + oxygen -> compressed clumps. */
public class TileEntityCasualityPurifyingFactory extends TileEntityCasualityNativeItemFactory {

    public TileEntityCasualityPurifyingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityPurifyingFactory(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected Mode mode() {
        return Mode.PURIFYING;
    }
}
