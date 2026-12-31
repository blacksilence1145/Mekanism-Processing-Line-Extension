package com.mppl.content.tile;

import fixdol.mekanismelements.common.content.SeawaterPumpLocations;
import fixdol.mekanismelements.common.registries.MSFluids;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.fluid.BasicFluidTank;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Advanced seawater pump: the sole fluid tank stores 50,000,000 mB of seawater.
 * Production is 4x the MekanismElements pump (800 mB / 19 ticks), with the
 * same water-source and world-location checks. Energy is charged on completion
 * just like the reference pump.
 */
public class TileEntityAdvancedSeawaterPump extends TileEntityConfigurableMachine {

    public static final long TANK_CAPACITY = 50_000_000L;
    /** Base output per operation; each installed speed upgrade doubles it. */
    public static final int OUTPUT_AMOUNT = 2_000;
    public static final int BASE_TICKS_REQUIRED = 19;

    private BasicFluidTank fluidTank;
    private MachineEnergyContainer<TileEntityAdvancedSeawaterPump> energyContainer;
    private EnergyInventorySlot energySlot;
    private FluidInventorySlot fluidSlot;
    private OutputInventorySlot fluidOutputSlot;

    private int operatingTicks;
    /** Fixed 19 at construction; speed upgrades rewrite it in recalculateUpgrades. */
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityAdvancedSeawaterPump(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityAdvancedSeawaterPump(Block block, BlockPos pos, BlockState state) {
        super(net.minecraft.core.Holder.direct(block), pos, state);
        getConfig().setupItemIOConfig(List.of(fluidSlot), List.of(fluidOutputSlot), energySlot, true);
        this.ejectorComponent = new TileComponentEjector(this);
        this.ejectorComponent.setOutputData(configComponent, mekanism.common.lib.transmitter.TransmissionType.FLUID)
                .setCanEject(type -> type == mekanism.common.lib.transmitter.TransmissionType.FLUID);
        defaultSides(configComponent.setupOutputConfig(
                        mekanism.common.lib.transmitter.TransmissionType.FLUID, fluidTank), DataType.OUTPUT);
        defaultSides(configComponent.setupInputConfig(
                mekanism.common.lib.transmitter.TransmissionType.ENERGY, energyContainer), DataType.INPUT);
        applyDefaultItemSides(configComponent.getConfig(mekanism.common.lib.transmitter.TransmissionType.ITEM));
    }

    @Override
    protected void presetVariables() {
        super.presetVariables();
    }

    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        this.fluidTank = BasicFluidTank.output((int) Math.min(Integer.MAX_VALUE, TANK_CAPACITY), listener);
        builder.addTank(fluidTank);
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
        this.fluidSlot = FluidInventorySlot.drain(fluidTank, listener, 28, 20);
        this.fluidOutputSlot = OutputInventorySlot.at(listener, 28, 51);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 143, 35);
        builder.addSlot(fluidSlot);
        builder.addSlot(fluidOutputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        energySlot.fillContainerOrConvert();
        fluidSlot.drainTank(fluidOutputSlot);
        hasWorkForWarning = false;

        if (!SeawaterPumpLocations.canPump(level, worldPosition)) {
            operatingTicks = 0;
            setActive(false);
            return false;
        }
        BlockPos below = worldPosition.below();
        FluidState fluidState = level.getBlockState(below).getFluidState();
        boolean waterSource = fluidState.isSource() && fluidState.getType() == Fluids.WATER;
        if (!waterSource) {
            operatingTicks = 0;
            setActive(false);
            return false;
        }

        int outputAmount = operationOutput();
        boolean canProduce = fluidTank.getNeeded() >= outputAmount;
        if (!canProduce) {
            operatingTicks = 0;
            setActive(false);
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        boolean powered = usage <= 0L
                || energyContainer.extract(usage, Action.SIMULATE, AutomationType.INTERNAL) >= usage;
        if (!powered) {
            // Work is ready (location + water + tank space) but the machine is out of energy.
            hasWorkForWarning = canFunction();
            setActive(false);
            return false;
        }
        if (!canFunction()) {
            operatingTicks = 0;
            setActive(false);
            return false;
        }
        setActive(true);
        clientEnergyUsed = usage;
        if (++operatingTicks >= Math.max(1, ticksRequired)) {
            operatingTicks = 0;
            if (usage > 0L) {
                energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL);
            }
            fluidTank.insert(new FluidStack(MSFluids.SEAWATER.get(), outputAmount), Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    /** Per-operation output: 2,000 mB × 2^(installed speed upgrades), max 512,000 mB. */
    public int getOutputAmount() {
        int speed = upgradeComponent == null ? 0 : upgradeComponent.getUpgrades(Upgrade.SPEED);
        return OUTPUT_AMOUNT * (1 << Math.min(8, Math.max(0, speed)));
    }

    private int operationOutput() {
        return getOutputAmount();
    }

    @Override
    public void recalculateUpgrades(Upgrade upgrade) {
        super.recalculateUpgrades(upgrade);
        if (upgrade == Upgrade.SPEED) {
            ticksRequired = MekanismUtils.getTicks(this, BASE_TICKS_REQUIRED);
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("operatingTicks", operatingTicks);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        operatingTicks = Math.max(0, tag.getInt("operatingTicks"));
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(() -> operatingTicks, value -> operatingTicks = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> hasWorkForWarning = value));
    }

    public int getRedstoneLevel() {
        return MekanismUtils.redstoneLevelFromContents(fluidTank.getFluidAmount(), fluidTank.getCapacity());
    }

    public BasicFluidTank getFluidTank() {
        return fluidTank;
    }

    public MachineEnergyContainer<TileEntityAdvancedSeawaterPump> getEnergyContainer() {
        return energyContainer;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public int getProgress() {
        return operatingTicks;
    }

    public int getTicksRequired() {
        return Math.max(1, ticksRequired);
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
