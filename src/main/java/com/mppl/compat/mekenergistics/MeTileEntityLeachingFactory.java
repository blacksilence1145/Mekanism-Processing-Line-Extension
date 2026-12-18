package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.mppl.content.tile.TileEntityLeachingFactory;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Mek-Energistics SPI host for the four factory series and the single leaching chamber. */
public class MeTileEntityLeachingFactory extends TileEntityLeachingFactory implements IMePatternAutomationHost {
    public MeTileEntityLeachingFactory(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public boolean meSupportsPatternAutomation() {
        return supportsPatternAutomation();
    }

    @Override
    public List<IInventorySlot> mePatternItemInputs() {
        return itemInputs();
    }

    @Override
    public List<IInventorySlot> mePatternItemOutputs() {
        return itemOutputs();
    }

    @Override
    public List<IExtendedFluidTank> mePatternFluidInputs() {
        return fluidInputs();
    }

    @Override
    public List<IExtendedFluidTank> mePatternFluidOutputs() {
        return fluidOutputs();
    }

    @Override
    public List<IChemicalTank> mePatternChemicalInputs() {
        return chemicalInputs();
    }

    @Override
    public List<IChemicalTank> mePatternChemicalOutputs() {
        return chemicalOutputs();
    }

    @Override
    public List<IInventorySlot> mePersistentItemInputs() {
        return persistentItemInputs();
    }

    @Override
    public List<IExtendedFluidTank> mePersistentFluidInputs() {
        return persistentFluidInputs();
    }

    @Override
    public List<IChemicalTank> mePersistentChemicalInputs() {
        return persistentChemicalInputs();
    }

    @Override
    public List<IInventorySlot> meManualOnlyItemSlots() {
        return manualOnlyItemSlots();
    }

    @Override
    public IEnergyContainer meEnergyContainer() {
        return energyContainer();
    }

    @Override
    public boolean meIsBusy() {
        return isMachineBusy();
    }

    @Override
    public boolean meGroupParallelItemInputs() {
        return groupParallelItemInputs();
    }
}
