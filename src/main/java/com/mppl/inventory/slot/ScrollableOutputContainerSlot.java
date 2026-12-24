package com.mppl.inventory.slot;

import mekanism.common.inventory.container.IGUIWindow;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.IVirtualSlot;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

/**
 * 9×n 输出缓存区的虚拟容器槽。
 *
 * <p>所有 9n 个槽都真实存在于菜单里；客户端只把当前可见的 2 行作为活动槽，
 * 其余槽 {@link #isActive()} 为 false，避免每帧渲染/点击 9n 个槽。
 * 实际屏幕位置由 {@link Viewport} 按当前滚动行计算，因此不需要移动 final 的
 * {@link Slot#x}/{@link Slot#y}，也不需要破坏旧存档的物品槽顺序。</p>
 */
public class ScrollableOutputContainerSlot extends InventoryContainerSlot implements IVirtualSlot {

    /** 由集成机 GUI 实现的滚动视口。 */
    public interface Viewport {
        int outputBufferSlotX(int column);

        int outputBufferSlotY(int row);

        boolean isOutputBufferRowVisible(int row);
    }

    private final int bufferRow;
    private final int bufferColumn;
    private Viewport viewport;

    public ScrollableOutputContainerSlot(BasicInventorySlot slot, int x, int y,
                                         ContainerSlotType slotType, SlotOverlay overlay,
                                         int bufferRow, int bufferColumn) {
        super(slot, x, y, slotType, overlay, null, slot::setStackUnchecked);
        this.bufferRow = bufferRow;
        this.bufferColumn = bufferColumn;
    }

    public int getBufferRow() {
        return bufferRow;
    }

    public int getBufferColumn() {
        return bufferColumn;
    }

    public void bindViewport(Viewport viewport) {
        this.viewport = viewport;
    }

    @Override
    public boolean isActive() {
        // 9×n 输出缓存两个视图都保留，只按当前滚动视口决定活动行。
        return viewport == null || viewport.isOutputBufferRowVisible(bufferRow);
    }

    @Override
    public IGUIWindow getLinkedWindow() {
        return null;
    }

    @Override
    public int getActualX() {
        return viewport == null ? this.x : viewport.outputBufferSlotX(bufferColumn);
    }

    @Override
    public int getActualY() {
        return viewport == null ? this.y : viewport.outputBufferSlotY(bufferRow);
    }

    @Override
    public void updatePosition(IGUIWindow window, IntSupplier xSupplier, IntSupplier ySupplier) {
        // 滚动位置由集成机 GUI 的 viewport 统一驱动。
    }

    @Override
    public void updateRenderInfo(ItemStack stack, boolean shouldDrawOverlay, String tooltipOverride) {
        // 物品由集成机 GUI 自己绘制；这里不需要保存每帧的渲染信息。
    }

    @Override
    public ItemStack getStackToRender() {
        return getItem();
    }

    @Override
    public boolean shouldDrawOverlay() {
        return true;
    }

    @Override
    public String getTooltipOverride() {
        return null;
    }

    @Override
    public Slot getSlot() {
        return this;
    }
}
