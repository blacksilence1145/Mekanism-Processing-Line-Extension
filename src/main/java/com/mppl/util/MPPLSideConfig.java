package com.mppl.util;

import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;

/**
 * Shared default slot-side layout for our electric machine items.
 *
 * <p>Mekanism's standard electric-machine item component uses all sides as INPUT,
 * BACK as ENERGY and RIGHT as OUTPUT. We mirror that layout explicitly because
 * MPPL machine items are plain ItemBlockTooltip instances rather than items with a
 * pre-attached SIDE_CONFIG data component.</p>
 */
public final class MPPLSideConfig {

    private MPPLSideConfig() {
    }

    public static void applyDefaultItemSides(ConfigInfo info) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            DataType type = side == mekanism.api.RelativeSide.BACK ? DataType.ENERGY
                    : side == mekanism.api.RelativeSide.RIGHT ? DataType.OUTPUT : DataType.INPUT;
            info.setDataType(type, side);
        }
    }
}
