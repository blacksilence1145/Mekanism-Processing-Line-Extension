package com.mppl.inventory;

import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.inventory.container.slot.HotBarSlot;
import mekanism.common.inventory.container.slot.MainInventorySlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.world.entity.player.Inventory;

/** 化学品异步处理工厂容器：把玩家物品栏放在 3×3 输入 gauge 区域下方。 */
public class ChemicalAsyncProcessorContainer extends MekanismTileContainer<TileEntityChemicalAsyncProcessor> {

    public ChemicalAsyncProcessorContainer(int id, Inventory inv, TileEntityChemicalAsyncProcessor tile) {
        super(MPPLRegistration.CHEMICAL_ASYNC_CONTAINER, id, inv, tile);
    }

    @Override
    protected void addInventorySlots(Inventory inv) {
        int top = TileEntityChemicalAsyncProcessor.PLAYER_INVENTORY_TOP;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new MainInventorySlot(inv, col + row * 9 + 9, 8 + col * 18, top + row * 18));
            }
        }
        int hotbarTop = top + 58;
        for (int col = 0; col < 9; col++) {
            addSlot(new HotBarSlot(inv, col, 8 + col * 18, hotbarTop));
        }
    }
}
