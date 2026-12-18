package com.mppl.util;

import mekanism.api.chemical.ChemicalStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * bar / 提示用的纯文本构造（不依赖客户端类，服务端自检也能调用）。
 *
 * <p>这些字符串必须通过 Mek 的 {@code GuiBar.IBarInfoHandler#getTooltip()} 返回，
 * 这样才会走 Mek 原生 tooltip 渲染（带数量）。</p>
 */
public final class MPPLText {

    private MPPLText() {
    }

    /** 「王水: 1234 mB」 */
    public static Component chemicalTooltip(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return Component.literal(stack.getTextComponent().getString() + ": " + stack.getAmount() + " mB");
    }

    /** 「熔岩: 1234 mB」 */
    public static Component fluidTooltip(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return Component.literal(stack.getHoverName().getString() + ": " + stack.getAmount() + " mB");
    }

    /** 自检/日志用：不会因为 null 抛异常 */
    public static String describe(Component component) {
        return component == null ? "null" : component.getString();
    }
}
