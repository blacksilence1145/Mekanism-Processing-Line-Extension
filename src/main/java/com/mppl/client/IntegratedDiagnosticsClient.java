package com.mppl.client;

import com.mppl.network.IntegratedDiagnosticsPayload;
import net.minecraft.client.Minecraft;

/** 客户端接收吞吐诊断快照并交给当前打开的一体机界面。 */
public final class IntegratedDiagnosticsClient {

    private IntegratedDiagnosticsClient() {
    }

    public static void apply(IntegratedDiagnosticsPayload payload) {
        if (Minecraft.getInstance().screen instanceof GuiIntegratedOreProcessor gui) {
            gui.applyDiagnostics(payload.pos(), payload.lines());
        }
    }
}
