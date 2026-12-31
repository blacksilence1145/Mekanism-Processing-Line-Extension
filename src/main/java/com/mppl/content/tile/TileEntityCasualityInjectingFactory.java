package com.mppl.content.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Injecting stage: compressed crystals + hydrogen chloride -> compressed shards. */
public class TileEntityCasualityInjectingFactory extends TileEntityCasualityNativeItemFactory {

    public TileEntityCasualityInjectingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityInjectingFactory(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected Mode mode() {
        return Mode.INJECTING;
    }
}
