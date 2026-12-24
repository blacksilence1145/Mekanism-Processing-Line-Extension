package com.mppl.client;

import com.mppl.MPPLMod;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Inventory Tweaks (invtweaks) compatibility.
 *
 * <p>Invtweaks places its external Sort/QuickStack buttons next to the
 * rightmost/topmost non-player slot. In our narrow single machines that slot
 * is the item input slot, so the buttons land on top of the progress arrow.
 * Mekanism's chemical dissolution chamber places them outside the top-right
 * corner because its energy slot is at (152,14); we match that visual result
 * here for our own machine screens only, without touching the player-inventory
 * buttons.</p>
 *
 * <p>For the integrated ore processing system, the external Sort/QuickStack
 * buttons are removed entirely because they overlap the U-shaped chain arrows;
 * the player-inventory buttons are left untouched.</p>
 */
@EventBusSubscriber(modid = MPPLMod.MODID, value = Dist.CLIENT)
public final class InvtweaksCompat {

    private static final String BUTTON_PREFIX = "invtweaks.gui.InvTweaksButton";

    private InvtweaksCompat() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }

        int minPlayerY = Integer.MAX_VALUE;
        for (Slot slot : containerScreen.getMenu().slots) {
            if (slot.container instanceof Inventory) {
                minPlayerY = Math.min(minPlayerY, slot.y);
            }
        }
        if (minPlayerY == Integer.MAX_VALUE) {
            return;
        }
        int playerTop = containerScreen.getGuiTop() + minPlayerY;

        // 集成机的链区域不允许 Invtweaks 外部排序/堆叠按钮遮挡箭头，
        // 直接移除这两个外部按钮（玩家物品栏上的按钮保持）。
        if (screen instanceof GuiIntegratedOreProcessor) {
            java.util.List<GuiEventListener> toRemove = new java.util.ArrayList<>();
            for (GuiEventListener listener : event.getListenersList()) {
                if (!(listener instanceof AbstractWidget widget)) {
                    continue;
                }
                String name = listener.getClass().getName();
                if (name.startsWith(BUTTON_PREFIX) && widget.getY() < playerTop) {
                    toRemove.add(widget);
                }
            }
            toRemove.forEach(event::removeListener);
            return;
        }

        if (!(screen instanceof GuiLeachingFactory)
                && !(screen instanceof GuiMiniatureStellarator)
                && !(screen instanceof GuiPlasmaIonizer)
                && !(screen instanceof GuiChemicalAsyncProcessor)) {
            return;
        }

        AbstractWidget externalSort = null;
        AbstractWidget externalQuickStack = null;
        for (GuiEventListener listener : event.getListenersList()) {
            if (!(listener instanceof AbstractWidget widget)) {
                continue;
            }
            String name = listener.getClass().getName();
            if (!name.startsWith(BUTTON_PREFIX) || widget.getY() >= playerTop) {
                continue;
            }
            if (name.endsWith("InvTweaksButtonSort")) {
                if (externalSort == null) {
                    externalSort = widget;
                }
            } else if (name.endsWith("InvTweaksButtonQuickStack")) {
                if (externalQuickStack == null) {
                    externalQuickStack = widget;
                }
            }
        }
        if (externalSort == null && externalQuickStack == null) {
            return;
        }

        // Chemical dissolution chamber (Mekanism) ends up at x=169, y=14 on a 176px GUI.
        int x = containerScreen.getGuiLeft() + containerScreen.getXSize() - 7;
        int y = containerScreen.getGuiTop() + 14;
        if (externalSort != null) {
            externalSort.setX(x);
            externalSort.setY(y);
        }
        if (externalQuickStack != null) {
            externalQuickStack.setX(x);
            externalQuickStack.setY(y + (externalSort != null ? 18 : 0));
        }
    }
}
