package com.mppl.inventory;

import com.mppl.content.tile.TileEntityLargeChemicalWasher;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.inventory.container.slot.HotBarSlot;
import mekanism.common.inventory.container.slot.MainInventorySlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.world.entity.player.Inventory;

/** 大型化学清洗机容器：机器物品槽由 tile 提供，这里只处理玩家物品栏。 */
public class LargeChemicalWasherContainer extends MekanismTileContainer<TileEntityLargeChemicalWasher> {

    public LargeChemicalWasherContainer(int id, Inventory inv, TileEntityLargeChemicalWasher tile) {
        super(MPPLRegistration.LARGE_CHEMICAL_WASHER_CONTAINER, id, inv, tile);
    }

    @Override
    protected void addInventorySlots(Inventory inv) {
        int top = 84;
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
