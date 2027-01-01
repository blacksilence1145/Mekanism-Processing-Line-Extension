package com.mppl.content.tile;

import com.mppl.content.compression.CompressedData;
import com.mppl.content.compression.CompressionCatalog;
import com.mppl.content.compression.CompressionType;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.ProcessingRecipeCache;
import com.mppl.registration.MPPLRegistration;
import com.mppl.util.MPPLSideConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Causality plasma ionizer: compressed raw inputs + antimatter -> plasma. */
public class TileEntityCasualityPlasmaIonizingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long TANK_CAPACITY = Long.MAX_VALUE;

    private IChemicalTank inputTank;
    private IChemicalTank outputTank;
    private EnergyInventorySlot energySlot;
    private InputInventorySlot itemInputSlot;
    private MachineEnergyContainer<TileEntityCasualityPlasmaIonizingFactory> energyContainer;

    private int progress;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean workReadyNoPower;

    public TileEntityCasualityPlasmaIonizingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityPlasmaIonizingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank != inputTank);
        var itemConfig = getConfig().setupItemIOConfig(List.of(itemInputSlot), List.of(), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);
        configComponent.setupIOConfig(TransmissionType.CHEMICAL, inputTank, outputTank,
                mekanism.api.RelativeSide.RIGHT);
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), DataType.INPUT);
        configComponent.getConfig(TransmissionType.ITEM).setEjecting(true);
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        this.energyContainer = MachineEnergyContainer.input(this, listener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        this.inputTank = BasicChemicalTank.create(TANK_CAPACITY,
                chemical -> true,
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical),
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical),
                listener);
        this.outputTank = BasicChemicalTank.output(TANK_CAPACITY, listener);
        builder.addTank(inputTank);
        builder.addTank(outputTank);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 7, 14);
        this.itemInputSlot = InputInventorySlot.at(this::acceptsInput, listener, 55, 34);
        builder.addSlot(energySlot);
        builder.addSlot(itemInputSlot);
        return builder.build();
    }

    private boolean acceptsInput(ItemStack stack) {
        CompressionType type = CompressionCatalog.compressedType(stack);
        return CompressionCatalog.isRawInput(type) && !CompressionCatalog.decompress(stack).isEmpty();
    }

    private record Plan(ChemicalStack output, long chemicalNeeded) {
    }

    private Plan plan() {
        if (level == null) {
            return null;
        }
        ItemStack input = itemInputSlot.getStack();
        if (!acceptsInput(input)) {
            return null;
        }
        CompressedData data = input.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (data == null || !data.valid()) {
            return null;
        }
        ItemStack base = CompressionCatalog.decompress(input);
        ChemicalStack chemical = inputTank.getStack();
        if (base.isEmpty() || chemical.isEmpty()) {
            return null;
        }
        ProcessingRecipe recipe = ProcessingRecipeCache.find(
                MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical, base);
        if (recipe == null || recipe.fluidInput().isPresent() || recipe.chemicalInput().isEmpty()
                || recipe.chemicalOutput().isEmpty()) {
            return null;
        }
        long neededItems = recipe.itemInput().getNeededAmount(base);
        long neededChemicalPer = recipe.chemicalInput().get().getNeededAmount(chemical);
        if (neededItems <= 0L || neededChemicalPer <= 0L
                || data.count() < neededItems || data.count() % neededItems != 0L) {
            return null;
        }
        long operations = data.count() / neededItems;
        long neededChemical = neededChemicalPer * operations;
        ChemicalStack output = recipe.chemicalOutput().get();
        if (output.isEmpty() || output.getAmount() <= 0L) {
            return null;
        }
        long outputAmount = output.getAmount() * operations;
        if (outputAmount <= 0L
                || outputAmount > outputTank.getCapacity()
                || neededChemical > inputTank.getStored()) {
            return null;
        }
        ChemicalStack current = outputTank.getStack();
        if (!current.isEmpty() && current.getChemical() != output.getChemical()) {
            return null;
        }
        if ((long) current.getAmount() + outputAmount > outputTank.getCapacity()) {
            return null;
        }
        return new Plan(output.copyWithAmount(outputAmount), neededChemical);
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        workReadyNoPower = false;
        energySlot.fillContainerOrConvert();

        Plan plan = plan();
        if (!canFunction() || plan == null) {
            progress = 0;
            setActive(false);
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        if (usage > 0L && energyContainer.getEnergy() < usage) {
            workReadyNoPower = true;
            progress = 0;
            setActive(false);
            return false;
        }
        if (usage > 0L && energyContainer.extract(usage, Action.SIMULATE, AutomationType.INTERNAL) < usage) {
            progress = 0;
            setActive(false);
            return false;
        }
        setActive(true);
        if (usage > 0L) {
            energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL);
        }
        clientEnergyUsed = usage;
        if (++progress >= Math.max(1, ticksRequired)) {
            progress = 0;
            Plan current = plan();
            if (current != null) {
                inputTank.extract(current.chemicalNeeded(), Action.EXECUTE, AutomationType.INTERNAL);
                itemInputSlot.shrinkStack(1, Action.EXECUTE);
                outputTank.insert(current.output(), Action.EXECUTE, AutomationType.INTERNAL);
            }
        }
        return true;
    }

    @Override
    public void recalculateUpgrades(Upgrade upgrade) {
        super.recalculateUpgrades(upgrade);
        if (upgrade == Upgrade.SPEED) {
            ticksRequired = MekanismUtils.getTicks(this, BASE_TICKS_REQUIRED);
        }
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(this::getProgress, value -> progress = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> workReadyNoPower = value));
    }

    public int getProgress() {
        return progress;
    }

    public int getTicksRequired() {
        return ticksRequired;
    }

    public IChemicalTank getInputTank() {
        return inputTank;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public boolean isEnergyShortForWarning() {
        return workReadyNoPower;
    }

    public MachineEnergyContainer<TileEntityCasualityPlasmaIonizingFactory> getEnergyContainer() {
        return energyContainer;
    }
    private static void defaultSides(mekanism.common.tile.component.config.ConfigInfo info, DataType type) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            info.setDataType(type, side);
        }
    }

}
