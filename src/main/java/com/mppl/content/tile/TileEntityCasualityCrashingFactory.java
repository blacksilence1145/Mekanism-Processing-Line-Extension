package com.mppl.content.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Crushing stage: compressed clumps are re-compressed as dirty dust. */
public class TileEntityCasualityCrashingFactory extends TileEntityCasualityNativeItemFactory {

    public TileEntityCasualityCrashingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityCrashingFactory(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected Mode mode() {
        return Mode.CRUSHING;
    }
}
