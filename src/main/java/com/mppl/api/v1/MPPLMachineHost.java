package com.mppl.api.v1;

import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;

import java.util.List;

/**
 * Public, AE-agnostic machine I/O surface. The tile classes implement this directly;
 * optional compatibility layers (for example Mek-Energistics) delegate to it.
 */
public interface MPPLMachineHost {
    MachineDescriptor descriptor();

    boolean supportsPatternAutomation();

    List<IInventorySlot> itemInputs();

    List<IInventorySlot> itemOutputs();

    default List<IExtendedFluidTank> fluidInputs() {
        return List.of();
    }

    default List<IExtendedFluidTank> fluidOutputs() {
        return List.of();
    }

    default List<IChemicalTank> chemicalInputs() {
        return List.of();
    }

    default List<IChemicalTank> chemicalOutputs() {
        return List.of();
    }

    default List<IInventorySlot> persistentItemInputs() {
        return List.of();
    }

    default List<IExtendedFluidTank> persistentFluidInputs() {
        return List.of();
    }

    default List<IChemicalTank> persistentChemicalInputs() {
        return List.of();
    }

    default List<IInventorySlot> manualOnlyItemSlots() {
        return List.of();
    }

    IEnergyContainer energyContainer();

    /**
     * Machine busy state for API consumers. Deliberately not named {@code isBusy}: Mek-Energistics'
     * upgrade mixin adds AE2's {@code ICraftingProvider} + {@code MeAeMachine} defaults named
     * {@code isBusy} to tiles implementing the SPI, and a third default with the same name causes
     * an IncompatibleClassChangeError when AE2 ticks the grid.
     */
    default boolean isMachineBusy() {
        return false;
    }

    default boolean groupParallelItemInputs() {
        return false;
    }

    default int apiVersion() {
        return MPPLApi.API_VERSION;
    }
}
