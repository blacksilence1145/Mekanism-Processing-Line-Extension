package com.mppl.content.tile;

import net.minecraft.core.Direction;

import java.util.List;

/** 集成矿物处理系统固定端口的位置与介质类型。 */
public final class IntegratedOrePorts {

    public enum Kind {
        ORE_INPUT,
        FLUORITE_INPUT,
        ITEM_OUTPUT,
        ORDER_INPUT,
        CHEMICAL_INPUT,
        FLUID_INPUT,
        ENERGY_INPUT
    }

    public enum Face {
        FRONT,
        BACK
    }

    public record Port(int x, int y, int z, Face face, Kind kind) {
    }

    /**
     * 所有端口。位置表按“看向对应面时从左到右”定义：
     * <ul>
     *   <li>正面底层：外壳、矿石输入、控制器、污浊粉输出、外壳；</li>
     *   <li>背面顶层：化学品、电力、化学品、物品（氟石粉）、化学品；</li>
     *   <li>背面中间层：外壳、外壳、订单输入、外壳、外壳；</li>
     *   <li>背面底层：化学品、流体、化学品、流体、化学品。</li>
     * </ul>
     *
     * <p>默认朝北时局部 +x=东：从正面（北侧向南看）看，+x 在观察者左侧，因此矿石口在
     * local x=+1、输出口在 x=-1。从背面（南侧向北看）看，+x 在观察者右侧，因此背面
     * 从左到右是 local x=-2..+2；氟石粉与能量仍在中间，不受左右互换影响。</p>
     */
    public static final List<Port> PORTS = List.of(
            new Port(1, 0, 0, Face.FRONT, Kind.ORE_INPUT),
            new Port(-1, 0, 0, Face.FRONT, Kind.ITEM_OUTPUT),
            // 背面顶层，从左到右：化学品、电力、化学品、氟石粉物品、化学品。
            new Port(-2, 2, 1, Face.BACK, Kind.CHEMICAL_INPUT),
            new Port(-1, 2, 1, Face.BACK, Kind.ENERGY_INPUT),
            new Port(0, 2, 1, Face.BACK, Kind.CHEMICAL_INPUT),
            new Port(1, 2, 1, Face.BACK, Kind.FLUORITE_INPUT),
            new Port(2, 2, 1, Face.BACK, Kind.CHEMICAL_INPUT),
            // 背面中间层：订单队列独立输入口（居中），正面只保留矿石输入与输出两个物品口。
            new Port(0, 1, 1, Face.BACK, Kind.ORDER_INPUT),
            // 背面底层，从左到右：化学品、流体、化学品、流体、化学品。
            new Port(-2, 0, 1, Face.BACK, Kind.CHEMICAL_INPUT),
            new Port(-1, 0, 1, Face.BACK, Kind.FLUID_INPUT),
            new Port(0, 0, 1, Face.BACK, Kind.CHEMICAL_INPUT),
            new Port(1, 0, 1, Face.BACK, Kind.FLUID_INPUT),
            new Port(2, 0, 1, Face.BACK, Kind.CHEMICAL_INPUT)
    );

    private IntegratedOrePorts() {
    }

    /** 根据 bounding 块相对控制器的局部坐标和查询面返回端口类型；非端口返回 null。 */
    public static Kind kindAt(int localX, int localY, int localZ, Direction side, Direction facing) {
        Face face = side == facing ? Face.FRONT : side == facing.getOpposite() ? Face.BACK : null;
        if (face == null) {
            return null;
        }
        for (Port port : PORTS) {
            if (port.x() == localX && port.y() == localY && port.z() == localZ && port.face() == face) {
                return port.kind();
            }
        }
        return null;
    }
}
