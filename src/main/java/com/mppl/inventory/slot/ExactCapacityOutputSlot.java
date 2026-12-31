package com.mppl.inventory.slot;

import mekanism.api.IContentsListener;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

/** Output slot whose limit follows a live compression amount. */
public class ExactCapacityOutputSlot extends BasicInventorySlot {

    private final IntSupplier capacity;

    private ExactCapacityOutputSlot(IntSupplier capacity, IContentsListener listener, int x, int y) {
        super(ConstantPredicates.alwaysTrueBi(), ConstantPredicates.internalOnly(),
                ConstantPredicates.alwaysTrue(), listener, x, y);
        this.obeyStackLimit = false;
        setSlotType(ContainerSlotType.OUTPUT);
        this.capacity = capacity;
    }

    public static ExactCapacityOutputSlot at(IntSupplier capacity, IContentsListener listener, int x, int y) {
        return new ExactCapacityOutputSlot(capacity, listener, x, y);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return Math.max(1, capacity.getAsInt());
    }
}
