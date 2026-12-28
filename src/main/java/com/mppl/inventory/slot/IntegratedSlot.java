package com.mppl.inventory.slot;

import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiPredicate;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

/** 集成机专用槽位：可配置大容量、外部自动化限制和容器槽类型。 */
public class IntegratedSlot extends BasicInventorySlot {

    private final int limit;
    private final IntSupplier dynamicLimit;
    private final BiPredicate<ItemStack, AutomationType> extractAllowed;
    private final int guiX;
    private final int guiY;
    private int outputBufferRow = -1;
    private int outputBufferColumn = -1;
    private PanelContainerSlot.Panel panel = PanelContainerSlot.Panel.ALWAYS;

    private IntegratedSlot(int limit, IntSupplier dynamicLimit,
                           BiPredicate<ItemStack, AutomationType> canExtract,
                           BiPredicate<ItemStack, AutomationType> canInsert,
                           Predicate<ItemStack> validator,
                           IContentsListener listener, int x, int y,
                           ContainerSlotType slotType) {
        super(canExtract, canInsert, validator, listener, x, y);
        this.limit = limit;
        this.dynamicLimit = dynamicLimit;
        this.extractAllowed = canExtract;
        this.guiX = x;
        this.guiY = y;
        setSlotType(slotType);
    }

    /** 标记为 9×n 蓝色输出缓存区中的一格；客户端会把它包装成可滚动虚拟槽。 */
    public IntegratedSlot markScrolledOutput(int row, int column) {
        this.outputBufferRow = row;
        this.outputBufferColumn = column;
        return this;
    }

    /** 标记为只在产物缓存视图显示的阶段产物槽；机器视图由同阶段机器槽替代。 */
    public IntegratedSlot markProductPanel() {
        this.panel = PanelContainerSlot.Panel.PRODUCT;
        return this;
    }

    /** 标记为只属于“机器”切换面板的槽位。 */
    public IntegratedSlot markMachinePanel() {
        this.panel = PanelContainerSlot.Panel.MACHINES;
        return this;
    }

    /** 标记为只属于“订单”切换面板的槽位。 */
    public IntegratedSlot markOrderPanel() {
        this.panel = PanelContainerSlot.Panel.ORDER;
        return this;
    }

    @Override
    public InventoryContainerSlot createContainerSlot() {
        if (outputBufferRow >= 0) {
            return new ScrollableOutputContainerSlot(this, guiX, guiY,
                    ContainerSlotType.OUTPUT, null, outputBufferRow, outputBufferColumn);
        }
        return new PanelContainerSlot(this, guiX, guiY, getSlotType(), getSlotOverlay(), panel);
    }

    public static IntegratedSlot of(int limit,
                                    BiPredicate<ItemStack, AutomationType> canExtract,
                                    BiPredicate<ItemStack, AutomationType> canInsert,
                                    Predicate<ItemStack> validator,
                                    IContentsListener listener, int x, int y,
                                    ContainerSlotType slotType) {
        return new IntegratedSlot(limit, null, canExtract, canInsert, validator, listener, x, y, slotType);
    }

    /** 容量随模块/升级配置动态变化的槽；getLimit 每次读取最新值。 */
    public static IntegratedSlot of(IntSupplier dynamicLimit,
                                    BiPredicate<ItemStack, AutomationType> canExtract,
                                    BiPredicate<ItemStack, AutomationType> canInsert,
                                    Predicate<ItemStack> validator,
                                    IContentsListener listener, int x, int y,
                                    ContainerSlotType slotType) {
        return new IntegratedSlot(0, dynamicLimit, canExtract, canInsert, validator, listener, x, y, slotType);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return dynamicLimit == null ? limit : Math.max(0, dynamicLimit.getAsInt());
    }

    /**
     * 集成机内部扣料专用：一次扣除完整计划量，不受 BasicInventorySlot.extractItem 的
     * 单次物品最大堆叠数（通常 64）限制。外部自动化仍走普通的 extractItem 路径。
     */
    public ItemStack extractInternal(long amount, Action action, AutomationType automation) {
        if (amount <= 0L || automation == null) {
            return ItemStack.EMPTY;
        }
        ItemStack current = getStack();
        if (current.isEmpty() || !extractAllowed.test(current, automation)) {
            return ItemStack.EMPTY;
        }
        int toExtract = (int) Math.min(amount, current.getCount());
        if (toExtract <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack extracted = current.copyWithCount(toExtract);
        if (action.execute()) {
            ItemStack remainder = current.copyWithCount(current.getCount() - toExtract);
            setStackUnchecked(remainder.isEmpty() ? ItemStack.EMPTY : remainder);
        }
        return extracted;
    }
}
