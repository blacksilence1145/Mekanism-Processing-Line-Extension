package com.mppl.api.v1;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * A registered MPPL machine block.
 *
 * @param blockId   registered block id
 * @param series    machine series
 * @param tierId    tier id ("single" for the three single machines, otherwise the tier name)
 * @param single    true for the three single-block machines
 * @param processes parallel lanes (1 for single machines)
 */
public record MachineDescriptor(ResourceLocation blockId, MachineSeries series, String tierId,
                               boolean single, int processes) {
    public MachineDescriptor {
        Objects.requireNonNull(blockId, "blockId");
        Objects.requireNonNull(series, "series");
        Objects.requireNonNull(tierId, "tierId");
        if (processes < 1) {
            throw new IllegalArgumentException("processes must be >= 1");
        }
    }
}
