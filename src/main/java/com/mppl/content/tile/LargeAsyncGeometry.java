package com.mppl.content.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 大型化学品异步处理工厂的 3×3×3 结构坐标辅助。
 *
 * <p>控制器位于底面中心 (0,0,0)；局部 x 方向为面向机器时的右手方向，z 方向为机器背面方向，
 * y=0 为底层、y=2 为顶层。结构范围为 x/z ∈ [-1,1]、y ∈ {0,1,2}。控制器自身也是结构的一部分，
 * 其余 26 格由 {@code AttributeHasBounding} 自动生成不可见 bounding block。</p>
 *
 * <p>注意：标准方块模型的元素坐标上限是 y=32，而底面控制器对应的 3 层模型需要到 y=48。
 * 正式 3×3×3 模型必须使用分体/自定义渲染，或另行决定是否把控制器移到中层。</p>
 */
public final class LargeAsyncGeometry {

    public static final int HALF_WIDTH = 1;
    public static final int DEPTH_BACK = 1;
    public static final int HEIGHT = 3;

    /** 需要生成 bounding block 的 26 个局部偏移（不含控制器 0,0,0）。 */
    public static final List<int[]> BOUNDING_CELLS = boundingCells();

    private LargeAsyncGeometry() {
    }

    private static List<int[]> boundingCells() {
        List<int[]> cells = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = -DEPTH_BACK; z <= DEPTH_BACK; z++) {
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

    /** 从控制器到指定 bounding 块的世界偏移反算出局部坐标。 */
    public static int[] toLocal(Direction facing, int worldDx, int worldDz) {
        Direction right = right(facing);
        Direction back = back(facing);
        int localX = worldDx * right.getStepX() + worldDz * right.getStepZ();
        int localZ = worldDx * back.getStepX() + worldDz * back.getStepZ();
        return new int[]{localX, localZ};
    }

    /** 给定控制器位置和局部偏移，返回世界坐标。 */
    public static BlockPos worldPos(BlockPos controllerPos, Direction facing, int localX, int localY, int localZ) {
        return controllerPos.offset(worldX(facing, localX, localZ), localY,
                worldZ(facing, localX, localZ));
    }
}
