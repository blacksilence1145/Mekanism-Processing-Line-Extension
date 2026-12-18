package com.mppl.inventory.slot;

import mekanism.api.IContentsListener;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.inventory.slot.InputInventorySlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * 容量可放大的输入槽：容量 = 64 × multiplier。
 *
 * <p>对齐 MEKE / EME 工厂的写法：它们给 {@code InputInventorySlot} 覆写
 * {@code getLimit}，把 64 乘以 8/16/32/64 得到 512/1024/2048/4096。</p>
 */
public class CapacityInputSlot extends InputInventorySlot {

    private final int multiplier;

    private CapacityInputSlot(int multiplier, Predicate<ItemStack> validator, IContentsListener listener, int x, int y) {
        super(ConstantPredicates.alwaysTrue(), validator, listener, x, y);
        this.multiplier = multiplier;
    }

    public static CapacityInputSlot at(int multiplier, Predicate<ItemStack> validator, IContentsListener listener, int x, int y) {
        return new CapacityInputSlot(multiplier, validator, listener, x, y);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return multiplier <= 1 ? super.getLimit(stack) : super.getLimit(stack) * multiplier;
    }
}
