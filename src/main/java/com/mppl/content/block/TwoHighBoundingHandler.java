package com.mppl.content.block;

import mekanism.common.block.attribute.AttributeHasBounding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A two-block-tall machine: the controller owns the block directly above it. */
public final class TwoHighBoundingHandler implements AttributeHasBounding.HandleBoundingBlock {

    @Override
    public <DATA> boolean handle(Level level, BlockPos pos, BlockState state, DATA data,
                                 AttributeHasBounding.TriBooleanFunction<Level, BlockPos, DATA> callback) {
        return callback.accept(level, pos.above(), data);
    }
}
