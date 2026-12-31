package com.mppl.content.tile;

import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.IBoundingBlock;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Radioisotope thermoelectric generator (two blocks tall). Burns any radioactive chemical
 * (except spent nuclear waste) at 50 mB/t and emits the numerical radioactivity value
 * (mSv/h) as MFE/t, i.e. radioactivity x 2,500,000,000 J/t. Spent nuclear waste is produced
 * at 50 mB/t into the GUI waste tank. This machine intentionally does not subclass
 * MekanismGenerators' generator (MekanismGenerators is not a declared dependency).
 */
public class TileEntityRadioisotopeThermoelectricGenerator extends TileEntityConfigurableMachine
        implements IBoundingBlock {

    /** 1 GFE = 1,000,000,000 FE = 2,500,000,000 J (Mekanism stores energy internally in J). */
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long MAX_OUTPUT = 500_000_000L;
    public static final long FUEL_CAPACITY = 10_000L;
    public static final long WASTE_CAPACITY = 10_000L;
    public static final long FUEL_PER_TICK = 50L;
    public static final long WASTE_PER_TICK = 50L;
    /** Converts mSv/h (Sv/h x 1000) to MFE/t then to J/t (1 MFE = 1,000,000 FE, 1 FE = 2.5 J). */
    private static final double J_PER_MFE = 2_500_000.0;

    private IChemicalTank fuelTank;
    private IChemicalTank wasteTank;
    private BasicEnergyContainer energyContainer;
    private ChemicalInventorySlot fuelSlot;
    private EnergyInventorySlot energySlot;
    private long clientEnergyUsed;

    public TileEntityRadioisotopeThermoelectricGenerator(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityRadioisotopeThermoelectricGenerator(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var chemicalInfo = configComponent.setupIOConfig(
                mekanism.common.lib.transmitter.TransmissionType.CHEMICAL,
                fuelTank, wasteTank, RelativeSide.RIGHT, false, false);
        // Fixed ports: left = chemical input, right = spent-waste output, all other faces NONE.
        defaultSides(chemicalInfo, DataType.NONE);
        if (chemicalInfo != null) {
            chemicalInfo.setDataType(DataType.INPUT, RelativeSide.LEFT);
            chemicalInfo.setDataType(DataType.OUTPUT, RelativeSide.RIGHT);
        }
        // Both the fuel-container slot and the charging slot are real component slots, so the
        // item side config can expose them like the gas generator reference.
        var itemConfig = configComponent.setupItemIOConfig(List.of(fuelSlot), List.of(), energySlot, false);
        applyDefaultItemSides(itemConfig);
        this.ejectorComponent = new TileComponentEjector(this,
                () -> 0L, () -> 0, () -> MAX_OUTPUT);
        this.ejectorComponent.setOutputData(configComponent,
                        mekanism.common.lib.transmitter.TransmissionType.ENERGY)
                .setCanEject(type -> type == mekanism.common.lib.transmitter.TransmissionType.ENERGY);
        // Fixed energy outputs: front and back only; top/bottom/left/right expose none.
        var energyInfo = configComponent.setupOutputConfig(
                mekanism.common.lib.transmitter.TransmissionType.ENERGY, energyContainer);
        defaultSides(energyInfo, DataType.NONE);
        if (energyInfo != null) {
            energyInfo.setDataType(DataType.OUTPUT, RelativeSide.FRONT);
            energyInfo.setDataType(DataType.OUTPUT, RelativeSide.BACK);
            // ConfigInfo.ejecting defaults to false; without this the energy handler can
            // only be pulled from, never auto-ejected.
            energyInfo.setEjecting(true);
        }
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        // Radioactive chemicals carry a Radiation chemical attribute. BasicChemicalTank's
        // default validator rejects attributes that need validation (i.e. radiation while
        // radiation is enabled), which is why ordinary machines refuse them. The reference
        // radioactive machines (isotopic centrifuge / pressurized reaction chamber) pass
        // ALWAYS_ALLOW explicitly; this generator must do the same.
        this.fuelTank = BasicChemicalTank.create(FUEL_CAPACITY,
                chemical -> true, this::isFuel, this::isFuel,
                ChemicalAttributeValidator.ALWAYS_ALLOW, listener);
        this.wasteTank = BasicChemicalTank.output(WASTE_CAPACITY, listener);
        builder.addTank(fuelTank);
        builder.addTank(wasteTank);
        return builder.build();
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        this.energyContainer = BasicEnergyContainer.output(ENERGY_STORAGE, listener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        // Gas-generator layout: fuel container on the left, charging slot on the right.
        this.fuelSlot = ChemicalInventorySlot.fill(fuelTank, listener, 17, 35);
        this.fuelSlot.setSlotOverlay(SlotOverlay.MINUS);
        this.energySlot = EnergyInventorySlot.drain(energyContainer, listener, 143, 35);
        builder.addSlot(fuelSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private boolean isFuel(Chemical chemical) {
        return chemical != null
                && chemical != MekanismChemicals.SPENT_NUCLEAR_WASTE.get()
                && chemical.getRadioactivity() > 0.0;
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        fuelSlot.fillTankOrConvert();
        energySlot.drainContainer();

        if (!canFunction()) {
            setActive(false);
            return false;
        }
        ChemicalStack fuel = fuelTank.getStack();
        if (fuel.isEmpty() || fuel.getAmount() < FUEL_PER_TICK || wasteTank.getNeeded() < WASTE_PER_TICK) {
            setActive(false);
            return false;
        }
        long production = getProductionRate(fuel.getChemical());
        long room = energyContainer.getMaxEnergy() - energyContainer.getEnergy();
        // Only stop when the buffer is completely full. If there is some room but less than
        // one tick's production, still burn and accept as much as fits (the excess is lost).
        if (production <= 0L || room <= 0L) {
            setActive(false);
            return false;
        }
        fuelTank.extract(FUEL_PER_TICK, Action.EXECUTE, AutomationType.INTERNAL);
        wasteTank.insert(new ChemicalStack(MekanismChemicals.SPENT_NUCLEAR_WASTE.get(), WASTE_PER_TICK),
                Action.EXECUTE, AutomationType.INTERNAL);
        long remainder = energyContainer.insert(production, Action.EXECUTE, AutomationType.INTERNAL);
        clientEnergyUsed = production - remainder;
        setActive(true);
        return true;
    }

    /** Current fuel's output in J/t (shown as MFE/t in the GUI); 0 when no fuel. */
    public long getProductionRate() {
        ChemicalStack fuel = fuelTank == null ? ChemicalStack.EMPTY : fuelTank.getStack();
        return fuel.isEmpty() ? 0L : getProductionRate(fuel.getChemical());
    }

    private static long getProductionRate(Chemical chemical) {
        if (chemical == null || chemical.getRadioactivity() <= 0.0) {
            return 0L;
        }
        // mSv/h = Sv/h x 1000. Use exactly the numerical radioactivity in MFE/t, capped at
        // the generator's rated maximum output of 200 MFE/t (500,000,000 J/t).
        double mfe = chemical.getRadioactivity() * 1000.0;
        return Math.min(MAX_OUTPUT, Math.round(mfe * J_PER_MFE));
    }

    public long getMaxOutput() {
        return MAX_OUTPUT;
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
    }

    public IChemicalTank getFuelTank() {
        return fuelTank;
    }

    public IChemicalTank getWasteTank() {
        return wasteTank;
    }

    public BasicEnergyContainer getEnergyContainer() {
        return energyContainer;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public ChemicalInventorySlot getFuelSlot() {
        return fuelSlot;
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

