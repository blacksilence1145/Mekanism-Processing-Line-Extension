package com.mppl.inventory;

import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.inventory.container.slot.HotBarSlot;
import mekanism.common.inventory.container.slot.MainInventorySlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.world.entity.player.Inventory;

/**
 * 化学浸出器容器。
 *
 * 唯一目的：工厂界面很宽，把玩家物品栏按界面宽度居中（原版槽位坐标是固定值，Slot.x 为 final 不能后移，
 * 因此在添加时就按居中偏移计算）。
 */
public class LeachingFactoryContainer extends MekanismTileContainer<TileEntityLeachingFactory> {

    public LeachingFactoryContainer(int id, Inventory inv, TileEntityLeachingFactory tile) {
        super(MPPLRegistration.CONTAINER, id, inv, tile);
    }

    @Override
    protected void addInventorySlots(Inventory inv) {
        int offset = Math.max(0, (guiWidth() - 176) / 2);
        int top = guiTop();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                MainInventorySlot slot = new MainInventorySlot(inv, col + row * 9 + 9,
                        8 + offset + col * 18, top + row * 18);
                addSlot(slot);
            }
        }
        int hotbarTop = top + 58;
        for (int col = 0; col < 9; col++) {
            HotBarSlot slot = new HotBarSlot(inv, col, 8 + offset + col * 18, hotbarTop);
            addSlot(slot);
        }
    }

    private int guiWidth() {
        return TileEntityLeachingFactory.guiWidthFor(tile == null ? 1 : tile.processes());
    }

    /** 工厂界面高 12px（底部有两条 bar），物品栏随之下移 */
    private int guiTop() {
        return tile == null ? 84 : tile.playerInventoryTop();
    }
}
