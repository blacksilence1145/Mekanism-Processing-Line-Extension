package com.mppl.inventory.slot;

import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** 集成机专用槽位：可配置大容量、外部自动化限制和容器槽类型。 */
public class IntegratedSlot extends BasicInventorySlot {

    private final int limit;
    private final int guiX;
    private final int guiY;
    private int outputBufferRow = -1;
    private int outputBufferColumn = -1;
    private PanelContainerSlot.Panel panel = PanelContainerSlot.Panel.ALWAYS;

    private IntegratedSlot(int limit,
                           BiPredicate<ItemStack, AutomationType> canExtract,
                           BiPredicate<ItemStack, AutomationType> canInsert,
                           Predicate<ItemStack> validator,
                           IContentsListener listener, int x, int y,
                           ContainerSlotType slotType) {
        super(canExtract, canInsert, validator, listener, x, y);
        this.limit = limit;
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
        return new IntegratedSlot(limit, canExtract, canInsert, validator, listener, x, y, slotType);
    }

    @Override
    public int getLimit(ItemStack stack) {
        return limit;
    }
}
