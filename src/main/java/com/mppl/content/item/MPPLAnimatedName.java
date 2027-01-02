package com.mppl.content.item;

import net.minecraft.network.chat.TextColor;

import java.util.function.IntSupplier;

/**
 * Time-based monochrome name animation shared by the custom-name items.
 *
 * <p>This follows the EMExtras supplier approach: the color is queried from real time when
 * the name is rendered, without a client tick listener or synchronized animation state.
 * The breathing curve is the same 32-step cosine used by the new compressed-item textures.</p>
 */
public final class MPPLAnimatedName {

    private static final long BREATH_CYCLE_MS = 3_200L;

    /** RGB supplier that breathes between black and white. */
    public static final IntSupplier BREATHING_BLACK_WHITE = () -> {
        double phase = (System.currentTimeMillis() % BREATH_CYCLE_MS) / (double) BREATH_CYCLE_MS;
        double breath = 0.5D - 0.5D * Math.cos(2.0D * Math.PI * phase);
        int channel = (int) Math.round(255.0D * breath);
        return (channel << 16) | (channel << 8) | channel;
    };

    public static TextColor breathingBlackWhite() {
        return TextColor.fromRgb(BREATHING_BLACK_WHITE.getAsInt());
    }

    private MPPLAnimatedName() {
    }
}
