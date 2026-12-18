package com.mppl.content.tile;

import mekanism.api.inventory.IInventorySlot;

import java.util.ArrayList;
import java.util.List;

/** Small helpers for exposing live Mekanism inventory slots/tanks through the public host API. */
public final class HostLists {
    public static <T> List<T> nonNull(T[] values) {
        if (values == null || values.length == 0) {
            return List.of();
        }
        List<T> out = new ArrayList<>(values.length);
        for (T value : values) {
            if (value != null) {
                out.add(value);
            }
        }
        return List.copyOf(out);
    }

    public static List<IInventorySlot> slots(IInventorySlot[] values) {
        return nonNull(values);
    }

    private HostLists() {
    }
}
