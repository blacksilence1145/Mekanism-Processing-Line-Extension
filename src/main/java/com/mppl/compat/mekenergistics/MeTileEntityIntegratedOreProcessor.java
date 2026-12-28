package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Mek-Energistics SPI host for the integrated ore processing system.
 *
 * <p>只把真正的对外端口暴露为样板 I/O：矿石/氟石粉输入、污浊矿粉输出、背面六种化学品与两种液体。
 * 十个机器槽、六个只读物品中间槽以及三个内部浆液/等离子罐都留在机器内部，不进入 ME 样板。</p>
 */
public class MeTileEntityIntegratedOreProcessor extends TileEntityIntegratedOreProcessor
        implements IMePatternAutomationHost {

    public MeTileEntityIntegratedOreProcessor(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public MeTileEntityIntegratedOreProcessor(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    public boolean meSupportsPatternAutomation() {
        return true;
    }

    @Override
    public List<IInventorySlot> mePatternItemInputs() {
        List<IInventorySlot> result = new ArrayList<>(2);
        if (getOreInputSlot() != null) {
            result.add(getOreInputSlot());
        }
        if (getFluoriteSlot() != null) {
            result.add(getFluoriteSlot());
        }
        return result;
    }

    @Override
    public List<IInventorySlot> mePatternItemOutputs() {
        List<IInventorySlot> result = new ArrayList<>(getOutputSlotCount());
        var outputs = getOutputSlots();
        if (outputs != null) {
            for (var slot : outputs) {
                if (slot != null) {
                    result.add(slot);
                }
            }
        }
        return result;
    }

    @Override
    public List<IChemicalTank> mePatternChemicalInputs() {
        List<IChemicalTank> result = new ArrayList<>(EXTERNAL_CHEMICAL_COUNT);
        for (int i = 0; i < EXTERNAL_CHEMICAL_COUNT; i++) {
            IChemicalTank tank = getExternalChemicalTank(i);
            if (tank != null) {
                result.add(tank);
            }
        }
        return result;
    }

    @Override
    public List<IExtendedFluidTank> mePatternFluidInputs() {
        List<IExtendedFluidTank> result = new ArrayList<>(EXTERNAL_FLUID_COUNT);
        for (int i = 0; i < EXTERNAL_FLUID_COUNT; i++) {
            IExtendedFluidTank tank = getExternalFluidTank(i);
            if (tank != null) {
                result.add(tank);
            }
        }
        return result;
    }

    @Override
    public List<IInventorySlot> meManualOnlyItemSlots() {
        List<IInventorySlot> result = new ArrayList<>();
        var modules = getModuleSlots();
        if (modules != null) {
            for (var slot : modules) {
                if (slot != null) {
                    result.add(slot);
                }
            }
        }
        var intermediates = getIntermediateSlots();
        if (intermediates != null) {
            for (var slot : intermediates) {
                if (slot != null) {
                    result.add(slot);
                }
            }
        }
        // 订单槽是手动/独立订单端口管理，不暴露给 ME 样板自动化。
        var orders = getOrderSlots();
        if (orders != null) {
            for (var slot : orders) {
                if (slot != null) {
                    result.add(slot);
                }
            }
        }
        return result;
    }

    @Override
    public IEnergyContainer meEnergyContainer() {
        return getEnergyContainer();
    }

    @Override
    public boolean meIsBusy() {
        return isMachineBusy();
    }

    @Override
    public boolean meGroupParallelItemInputs() {
        return false;
    }
}
