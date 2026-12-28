package com.mppl.client;

import com.mppl.MPPLMod;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventory Tweaks (invtweaks) compatibility.
 *
 * <p>由用户要求，本模组所有机器界面统一移除 Invtweaks 的整理/堆叠按钮，
 * 包括机器区域和玩家物品栏上的按钮。只影响本模组注册的机器界面，
 * 不触碰原版或其他模组的容器界面。</p>
 */
@EventBusSubscriber(modid = MPPLMod.MODID, value = Dist.CLIENT)
public final class InvtweaksCompat {

    private static final String BUTTON_PREFIX = "invtweaks.gui.InvTweaksButton";

    private InvtweaksCompat() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        boolean projectMachineScreen = screen instanceof GuiIntegratedOreProcessor
                || screen instanceof GuiLargeChemicalWasher
                || screen instanceof GuiLeachingFactory
                || screen instanceof GuiMiniatureStellarator
                || screen instanceof GuiPlasmaIonizer
                || screen instanceof GuiChemicalAsyncProcessor;
        if (!projectMachineScreen) {
            return;
        }

        List<GuiEventListener> toRemove = new ArrayList<>();
        for (GuiEventListener listener : event.getListenersList()) {
            if (!(listener instanceof AbstractWidget)) {
                continue;
            }
            if (listener.getClass().getName().startsWith(BUTTON_PREFIX)) {
                toRemove.add(listener);
            }
        }
        toRemove.forEach(event::removeListener);
    }
}
