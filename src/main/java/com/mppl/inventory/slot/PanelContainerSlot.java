package com.mppl.inventory.slot;

import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.slot.BasicInventorySlot;

import java.util.function.BooleanSupplier;

/**
 * 集成机可切换面板的真实容器槽。
 *
 * <p>槽位格子始终留在菜单里、不改变槽位索引，只由客户端 GUI 绑定当前显示面板；
 * 服务端没有 GUI 绑定，因此 {@link #isActive()} 默认为 true，不影响同步和自动化。</p>
 */
public class PanelContainerSlot extends InventoryContainerSlot {

    public enum Panel {
        /** 两个视图都显示（矿石、氟石粉、输出缓存、能量槽等）。 */
        ALWAYS,
        /** 只在产物缓存视图显示；机器视图中由同阶段的机器槽替代。 */
        PRODUCT,
        /** 只在机器视图显示；产物缓存视图中隐藏。 */
        MACHINES,
        /** 只在矿物订单视图显示。 */
        ORDER
    }

    private final Panel panel;
    private BooleanSupplier activeSupplier;

    public PanelContainerSlot(BasicInventorySlot slot, int x, int y,
                              ContainerSlotType slotType, SlotOverlay overlay, Panel panel) {
        super(slot, x, y, slotType, overlay, null, slot::setStackUnchecked);
        this.panel = panel;
    }

    public Panel getPanel() {
        return panel;
    }

    public void bindActiveSupplier(BooleanSupplier activeSupplier) {
        this.activeSupplier = activeSupplier;
    }

    @Override
    public boolean isActive() {
        return activeSupplier == null || activeSupplier.getAsBoolean();
    }
}
