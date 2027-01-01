package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Dark matter detector. Converts 10,000 mB high-purity liquid xenon into 1 mB dark matter
 * (x3 in the End) at y &lt;= -50. The 30 s baseline operation is sped up up to 10x by
 * eight speed upgrades (linear interpolation for intermediate counts).
 */
public class TileEntityDarkMatterDetector extends TileEntityConfigurableMachine {

    public static final long TANK_CAPACITY = 10_000L;
    public static final long INPUT_AMOUNT = 10_000L;
    public static final long OUTPUT_AMOUNT = 1L;
    public static final int BASE_TICKS_REQUIRED = 600;
    public static final int MIN_Y = -50;

    private BasicFluidTank inputTank;
    private IChemicalTank outputTank;
    private MachineEnergyContainer<TileEntityDarkMatterDetector> energyContainer;
    private EnergyInventorySlot energySlot;
    private FluidInventorySlot fluidSlot;
    private OutputInventorySlot fluidOutputSlot;

    private int progress;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityDarkMatterDetector(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityDarkMatterDetector(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = configComponent.setupItemIOConfig(
                List.of(fluidSlot), List.of(fluidOutputSlot), energySlot, true);
        applyDefaultItemSides(itemConfig);
        this.ejectorComponent = new TileComponentEjector(this);
        this.ejectorComponent.setOutputData(configComponent,
                        mekanism.common.lib.transmitter.TransmissionType.ITEM,
                        mekanism.common.lib.transmitter.TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank == outputTank);
        defaultSides(configComponent.setupInputConfig(
                mekanism.common.lib.transmitter.TransmissionType.FLUID, inputTank), DataType.INPUT);
        var chemicalOutput = configComponent.setupOutputConfig(
                mekanism.common.lib.transmitter.TransmissionType.CHEMICAL, outputTank);
        defaultSides(chemicalOutput, DataType.NONE);
        chemicalOutput.setDataType(DataType.OUTPUT, RelativeSide.TOP);
        defaultSides(configComponent.setupInputConfig(
                mekanism.common.lib.transmitter.TransmissionType.ENERGY, energyContainer), DataType.INPUT);
    }

    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        this.inputTank = BasicFluidTank.input((int) TANK_CAPACITY,
                fluid -> fluid.getFluid() == MPPLRegistration.HIGH_PURITY_LIQUID_XENON.get(), listener);
        builder.addTank(inputTank);
        return builder.build();
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        this.outputTank = BasicChemicalTank.output(TANK_CAPACITY, listener);
        builder.addTank(outputTank);
        return builder.build();
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        this.energyContainer = MachineEnergyContainer.input(this, listener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 143, 35);
        // Bucket slots live on the GUI side next to the upgrade/security/redstone tabs (same
        // convention as the large chemical washer's side slots).
        this.fluidSlot = FluidInventorySlot.fill(inputTank, listener, 180, 71);
        this.fluidOutputSlot = OutputInventorySlot.at(listener, 180, 102);
        builder.addSlot(energySlot);
        builder.addSlot(fluidSlot);
        builder.addSlot(fluidOutputSlot);
        return builder.build();
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        hasWorkForWarning = false;
        energySlot.fillContainerOrConvert();
        fluidSlot.fillTank(fluidOutputSlot);

        boolean lowEnough = isLowEnough();
        long outputAmount = getOutputAmount();
        if (!lowEnough || inputTank.getFluidAmount() < INPUT_AMOUNT
                || outputTank.getNeeded() < outputAmount) {
            progress = 0;
            setActive(false);
            return false;
        }
        if (!canFunction()) {
            progress = 0;
            setActive(false);
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        if (usage > 0L && energyContainer.getEnergy() < usage) {
            hasWorkForWarning = true;
            setActive(false);
            return false;
        }
        if (usage > 0L && energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL) < usage) {
            hasWorkForWarning = true;
            setActive(false);
            return false;
        }
        clientEnergyUsed = usage;
        setActive(true);
        if (++progress >= getTicksRequired()) {
            progress = 0;
            inputTank.shrinkStack((int) INPUT_AMOUNT, Action.EXECUTE);
            outputTank.insert(new ChemicalStack(MPPLRegistration.DARK_MATTER.get(), outputAmount),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    /** End dimension triples the output of each completed operation. */
    private long getOutputAmount() {
        return level != null && level.dimension() == Level.END ? OUTPUT_AMOUNT * 3L : OUTPUT_AMOUNT;
    }

    public boolean isLowEnough() {
        return worldPosition.getY() <= MIN_Y;
    }

    public boolean isEndBonus() {
        return level != null && level.dimension() == Level.END;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", progress);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        progress = Math.max(0, tag.getInt("progress"));
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(this::getProgress, value -> progress = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> hasWorkForWarning = value));
    }

    public int getProgress() {
        return progress;
    }

    public int getTicksRequired() {
        int speed = upgradeComponent == null ? 0 : upgradeComponent.getUpgrades(Upgrade.SPEED);
        double factor = 1.0 + 9.0 * Math.max(0, speed) / 8.0;
        return Math.max(1, (int) Math.round(BASE_TICKS_REQUIRED / factor));
    }

    public BasicFluidTank getInputTank() {
        return inputTank;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
    }

    public MachineEnergyContainer<TileEntityDarkMatterDetector> getEnergyContainer() {
        return energyContainer;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public boolean isEnergyShortForWarning() {
        return hasWorkForWarning;
    }

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
    }

    private static void applyDefaultItemSides(mekanism.common.tile.component.config.ConfigInfo info) {
        if (info == null) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            var type = side == RelativeSide.BACK
                    ? DataType.ENERGY
                    : side == RelativeSide.RIGHT ? DataType.OUTPUT : DataType.INPUT;
            info.setDataType(type, side);
        }
    }

    private static void defaultSides(mekanism.common.tile.component.config.ConfigInfo info, DataType type) {
        if (info == null) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            info.setDataType(type, side);
        }
    }
}
