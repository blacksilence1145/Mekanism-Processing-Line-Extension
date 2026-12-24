package com.mppl.content.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 集成矿物处理系统的 5×2×3 结构坐标辅助。
 *
 * <p>控制器位于正面底层中心 (0,0,0)；局部 x 为面向机器时的右手方向，局部 z 向机器背面延伸，
 * y 向上。结构范围为 x ∈ [-2,2]、z ∈ [0,1]、y ∈ [0,2]。控制器自身占 (0,0,0)，
 * 其余 29 格由 {@code AttributeHasBounding} 自动生成不可见 bounding block。</p>
 */
public final class IntegratedOreGeometry {

    public static final int HALF_WIDTH = 2;
    public static final int DEPTH = 2;
    public static final int HEIGHT = 3;

    /** 需要生成 bounding block 的 29 个局部偏移（不含控制器 0,0,0）。 */
    public static final List<int[]> BOUNDING_CELLS = boundingCells();

    private IntegratedOreGeometry() {
    }

    private static List<int[]> boundingCells() {
        List<int[]> cells = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = 0; z < DEPTH; z++) {
                for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                    if (x == 0 && y == 0 && z == 0) {
                        continue;
                    }
                    cells.add(new int[]{x, y, z});
                }
            }
        }
        return List.copyOf(cells);
    }

    public static Direction facing(BlockState state) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
    }

    /** 局部 +x（右）方向对应的世界方向：北→东、南→西、东→南、西→北。 */
    public static Direction right(Direction facing) {
        return switch (facing) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case EAST -> Direction.SOUTH;
            case WEST -> Direction.NORTH;
            default -> Direction.EAST;
        };
    }

    /** 局部 +z（背面）方向对应的世界方向。 */
    public static Direction back(Direction facing) {
        return facing.getOpposite();
    }

    public static Direction left(Direction facing) {
        return right(facing).getOpposite();
    }

    public static Direction front(Direction facing) {
        return facing;
    }

    public static int worldX(Direction facing, int localX, int localZ) {
        Direction right = right(facing);
        Direction back = back(facing);
        return localX * right.getStepX() + localZ * back.getStepX();
    }

    public static int worldZ(Direction facing, int localX, int localZ) {
        Direction right = right(facing);
        Direction back = back(facing);
        return localX * right.getStepZ() + localZ * back.getStepZ();
    }

    /** 从控制器到指定 bounding 块的世界偏移反算出局部 x/z。 */
    public static int[] toLocal(Direction facing, int worldDx, int worldDz) {
        Direction right = right(facing);
        Direction back = back(facing);
        int localX = worldDx * right.getStepX() + worldDz * right.getStepZ();
        int localZ = worldDx * back.getStepX() + worldDz * back.getStepZ();
        return new int[]{localX, localZ};
    }

    public static BlockPos worldPos(BlockPos controllerPos, Direction facing, int localX, int localY, int localZ) {
        return controllerPos.offset(worldX(facing, localX, localZ), localY,
                worldZ(facing, localX, localZ));
    }
}
