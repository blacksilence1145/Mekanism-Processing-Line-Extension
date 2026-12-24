package com.mppl.content.block;

import com.mppl.content.tile.IntegratedOreGeometry;
import mekanism.common.block.attribute.AttributeHasBounding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** 集成矿物处理系统的 bounding block 布局：控制器正前底层中心，其余 29 格自动生成。 */
public final class IntegratedOreBoundingHandler implements AttributeHasBounding.HandleBoundingBlock {

    @Override
    public <DATA> boolean handle(Level level, BlockPos pos, BlockState state, DATA data,
                                 AttributeHasBounding.TriBooleanFunction<Level, BlockPos, DATA> callback) {
        Direction facing = IntegratedOreGeometry.facing(state);
        for (int[] cell : IntegratedOreGeometry.BOUNDING_CELLS) {
            BlockPos target = IntegratedOreGeometry.worldPos(pos, facing, cell[0], cell[1], cell[2]);
            if (!callback.accept(level, target, data)) {
                return false;
            }
        }
        return true;
    }
}
