package com.mppl.content.item;

import com.mppl.content.compression.CompressedData;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.text.EnumColor;
import mekanism.client.key.MekKeyHandler;
import mekanism.client.key.MekanismKeyHandler;
import mekanism.common.MekanismLang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Shared compressed-item Shift tooltip (native Mekanism key/lang path). */
public final class CompressedTooltip {

    private CompressedTooltip() {
    }

    public static void append(ItemStack stack, List<Component> tooltip, TooltipFlag flag) {
        CompressedData data = stack.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (data == null || !data.valid()) {
            tooltip.add(Component.translatable("tooltip." + MPPLRegistration.MODID + ".compressed_item.invalid")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (MekKeyHandler.isKeyPressed(MekanismKeyHandler.detailsKey)) {
            tooltip.add(MekanismLang.ITEM_AMOUNT.translate(data.count()));
            tooltip.add(Component.translatable("tooltip." + MPPLRegistration.MODID + ".compressed_ore", data.ore())
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(MekanismLang.HOLD_FOR_DETAILS.translateColored(EnumColor.GRAY, EnumColor.INDIGO,
                    MekanismKeyHandler.detailsKey.getTranslatedKeyMessage()));
        }
    }
}
