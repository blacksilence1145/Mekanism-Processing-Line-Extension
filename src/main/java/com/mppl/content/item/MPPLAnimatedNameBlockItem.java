package com.mppl.content.item;

import mekanism.common.block.prefab.BlockTile;
import mekanism.common.item.block.ItemBlockTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Machine block item whose displayed name uses the black/white breathing animation. */
public class MPPLAnimatedNameBlockItem extends ItemBlockTooltip<BlockTile.BlockTileModel<?, ?>> {

    public MPPLAnimatedNameBlockItem(BlockTile.BlockTileModel<?, ?> block) {
        super(block, true, new Properties());
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        return base.copy().withStyle(style -> style.withColor(MPPLAnimatedName.breathingBlackWhite()));
    }
}
