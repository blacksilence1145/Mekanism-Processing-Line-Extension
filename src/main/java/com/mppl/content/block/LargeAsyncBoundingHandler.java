package com.mppl.content.block;

import com.mppl.content.tile.LargeAsyncGeometry;
import mekanism.common.block.attribute.AttributeHasBounding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 大型异步处理工厂的 bounding block 布局：控制器为底面中心，其余 26 格自动生成。
 */
public final class LargeAsyncBoundingHandler implements AttributeHasBounding.HandleBoundingBlock {

    @Override
    public <DATA> boolean handle(Level level, BlockPos pos, BlockState state, DATA data,
                                 AttributeHasBounding.TriBooleanFunction<Level, BlockPos, DATA> callback) {
        Direction facing = LargeAsyncGeometry.facing(state);
        for (int[] cell : LargeAsyncGeometry.BOUNDING_CELLS) {
            BlockPos target = LargeAsyncGeometry.worldPos(pos, facing, cell[0], cell[1], cell[2]);
            if (!callback.accept(level, target, data)) {
                return false;
            }
        }
        return true;
    }
}
