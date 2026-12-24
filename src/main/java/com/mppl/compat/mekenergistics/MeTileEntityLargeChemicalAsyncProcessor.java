package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Mek-Energistics SPI host for the 3x3x3 large chemical async processing factory. */
public class MeTileEntityLargeChemicalAsyncProcessor extends TileEntityLargeChemicalAsyncProcessor implements IMePatternAutomationHost {
    public MeTileEntityLargeChemicalAsyncProcessor(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public MeTileEntityLargeChemicalAsyncProcessor(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    public boolean meSupportsPatternAutomation() {
        return true;
    }

    @Override
    public List<IInventorySlot> mePatternItemInputs() {
        return List.of();
    }

    @Override
    public List<IInventorySlot> mePatternItemOutputs() {
        return List.of();
    }

    @Override
    public List<IChemicalTank> mePatternChemicalInputs() {
        IChemicalTank[] tanks = getInputTanks();
        if (tanks == null || tanks.length == 0) {
            return List.of();
        }
        List<IChemicalTank> result = new ArrayList<>(tanks.length);
        for (IChemicalTank tank : tanks) {
            if (tank != null) {
                result.add(tank);
            }
        }
        return result;
    }

    @Override
    public List<IChemicalTank> mePatternChemicalOutputs() {
        IChemicalTank output = getOutputTank();
        return output == null ? List.of() : List.of(output);
    }

    @Override
    public List<IInventorySlot> meManualOnlyItemSlots() {
        IInventorySlot slot = getChemicalTankSlot();
        return slot == null ? List.of() : List.of(slot);
    }

    @Override
    public IEnergyContainer meEnergyContainer() {
        return getEnergyContainer();
    }

    @Override
    public boolean meIsBusy() {
        return getActivePlan() != null;
    }

    @Override
    public boolean meGroupParallelItemInputs() {
        return false;
    }
}
