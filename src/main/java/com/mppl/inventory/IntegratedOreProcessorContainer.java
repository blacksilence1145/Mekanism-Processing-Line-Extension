package com.mppl.inventory;

import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.inventory.container.slot.HotBarSlot;
import mekanism.common.inventory.container.slot.MainInventorySlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.world.entity.player.Inventory;

/** 集成矿物处理系统容器：玩家物品栏按宽界面居中。 */
public class IntegratedOreProcessorContainer extends MekanismTileContainer<TileEntityIntegratedOreProcessor> {

    public IntegratedOreProcessorContainer(int id, Inventory inv, TileEntityIntegratedOreProcessor tile) {
        super(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM_CONTAINER, id, inv, tile);
    }

    @Override
    protected void addInventorySlots(Inventory inv) {
        int left = (TileEntityIntegratedOreProcessor.GUI_WIDTH - 162) / 2;
        int top = TileEntityIntegratedOreProcessor.PLAYER_INVENTORY_TOP;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new MainInventorySlot(inv, col + row * 9 + 9, left + col * 18, top + row * 18));
            }
        }
        int hotbarTop = top + 58;
        for (int col = 0; col < 9; col++) {
            addSlot(new HotBarSlot(inv, col, left + col * 18, hotbarTop));
        }
    }
}
