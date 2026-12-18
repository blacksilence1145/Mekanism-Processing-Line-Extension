package com.mppl.client;

import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.IProgressInfoHandler;
import mekanism.client.gui.element.progress.ProgressType;

/** GUI 公共小工具：统一进度箭头与 bar 悬浮文本 */
public final class MPPLGuiHelper {

    private MPPLGuiHelper() {
    }

    /**
     * 统一进度箭头：用 Mek 原生 {@link GuiProgress}，工作时按进度填充（不是单纯亮起）。
     * 「鼠标悬停显示『显示配方』、点击查看配方」由 {@code CEJeiPlugin#registerGuiHandlers}
     * 注册的 JEI 点击区提供。
     */
    public static GuiProgress progress(IGuiWrapper gui, IProgressInfoHandler handler,
                                       ProgressType type, int x, int y) {
        return new GuiProgress(handler, type, gui, x, y);
    }

    /** 把「当前进度 / 需要 tick」包成 Mek 的进度回调 */
    public static IProgressInfoHandler progressHandler(java.util.function.IntSupplier current,
                                                       java.util.function.IntSupplier required) {
        return new IProgressInfoHandler() {
            @Override
            public double getProgress() {
                int need = required.getAsInt();
                return need <= 0 ? 0 : Math.min(1.0, current.getAsInt() / (double) need);
            }

            /**
             * 恒为 true：Mek 的箭头贴图只在 isActive 时才画（见 GuiProgress#drawBackground），
             * 原生工厂是靠背景图里烧死的箭头，我们不这么做就必须让箭头常显，
             * 进度填充由 getProgress() 决定。
             */
            @Override
            public boolean isActive() {
                return true;
            }
        };
    }
}
