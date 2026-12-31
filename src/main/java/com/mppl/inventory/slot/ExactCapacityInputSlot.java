package com.mppl.inventory.slot;

import mekanism.api.IContentsListener;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.inventory.slot.InputInventorySlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;
import java.util.function.Predicate;

/** Input slot whose limit follows a live compression amount instead of 64 × multiplier. */
public class ExactCapacityInputSlot extends InputInventorySlot {

    private final IntSupplier capacity;

    private ExactCapacityInputSlot(IntSupplier capacity, Predicate<ItemStack> validator,
                                   IContentsListener listener, int x, int y) {
        super(ConstantPredicates.alwaysTrue(), validator, listener, x, y);
        this.obeyStackLimit = false;
        this.capacity = capacity;
    }

    public static ExactCapacityInputSlot at(IntSupplier capacity, Predicate<ItemStack> validator,
                                            IContentsListener listener, int x, int y) {
        return new ExactCapacityInputSlot(capacity, validator, listener, x, y);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return Math.max(1, capacity.getAsInt());
    }
}
