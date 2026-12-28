package com.mppl.mixin;

import com.mppl.client.GuiIntegratedOreProcessor;
import mekanism.client.gui.VirtualSlotContainerScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 集成机的能量槽是原版 InventoryContainerSlot，VirtualSlotContainerScreen 的
 * renderSlot 是 final 方法，无法在 GUI 子类覆盖。这里在链视图切换时跳过该槽的
 * 物品绘制，配合 GUI 中隐藏槽框/拦截点击，避免覆盖订单和诊断文本。
 */
@Mixin(VirtualSlotContainerScreen.class)
public abstract class VirtualSlotContainerScreenMixin {

    @Inject(method = "renderSlot(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;)V",
            at = @At("HEAD"), cancellable = true)
    private void mppl$hideIntegratedEnergySlot(GuiGraphics graphics, Slot slot, CallbackInfo ci) {
        if (((Object) this) instanceof GuiIntegratedOreProcessor gui && gui.shouldHideSlot(slot)) {
            ci.cancel();
        }
    }
}
