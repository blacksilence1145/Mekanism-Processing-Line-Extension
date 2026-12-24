package com.mppl.inventory.slot;

import mekanism.api.IContentsListener;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;

/**
 * 容量可放大的输出槽：容量 = 64 × multiplier。
 *
 * <p>Mek 的 {@code OutputInventorySlot} 构造器是私有的（不能继承），
 * 所以这里直接继承 {@code BasicInventorySlot}，按它的写法配置
 * （可抽出 / 仅内部可注入 / validator 恒真）并设置槽位类型为 OUTPUT，
 * 再覆写 {@code getLimit} 放大容量（与 MEKE 的 ExtraFactoryOutputInventorySlot 同思路）。</p>
 */
public class CapacityOutputSlot extends BasicInventorySlot {

    private final int multiplier;

    private CapacityOutputSlot(int multiplier, IContentsListener listener, int x, int y) {
        super(ConstantPredicates.alwaysTrueBi(), ConstantPredicates.internalOnly(),
                ConstantPredicates.alwaysTrue(), listener, x, y);
        setSlotType(ContainerSlotType.OUTPUT);
        this.multiplier = multiplier;
    }

    public static CapacityOutputSlot at(int multiplier, IContentsListener listener, int x, int y) {
        return new CapacityOutputSlot(multiplier, listener, x, y);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return multiplier <= 1 ? super.getLimit(stack) : super.getLimit(stack) * multiplier;
    }
}
