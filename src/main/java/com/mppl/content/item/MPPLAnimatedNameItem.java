package com.mppl.content.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Plain item whose displayed name uses the black/white breathing animation. */
public class MPPLAnimatedNameItem extends Item {

    public MPPLAnimatedNameItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        return base.copy().withStyle(style -> style.withColor(MPPLAnimatedName.breathingBlackWhite()));
    }
}
