package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import com.mppl.registration.MPPLRegistration;
import com.mppl.util.MPPLSideConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.MekanismRecipeTypes;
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
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Casuality Washing Factory (B scheme, chemical-only stage).
 *
 * <p>The batch is fixed at {@code 200 × compressionAmount} mB of dirty slurry,
 * matching the amount produced by one compressed dirty crystal, so the output is the
 * same real chemical amount in clean slurry form. This keeps the chemical stage from
 * degrading into per-mB operations while preserving material conservation.</p>
 */
public class TileEntityCasualityWashingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long TANK_CAPACITY = Long.MAX_VALUE;
    public static final int FLUID_CAPACITY = Integer.MAX_VALUE;

    private FluidInventorySlot fluidSlot;
    private OutputInventorySlot fluidOutputSlot;
    private ChemicalInventorySlot slurryOutputSlot;
    private EnergyInventorySlot energySlot;
    private IChemicalTank inputTank;
    private IChemicalTank outputTank;
    private IExtendedFluidTank fluidTank;
    private MachineEnergyContainer<TileEntityCasualityWashingFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityCasualityWashingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityWashingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(fluidSlot), List.of(slurryOutputSlot, fluidOutputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank != inputTank);
        configComponent.setupIOConfig(TransmissionType.CHEMICAL, inputTank, outputTank,
                mekanism.api.RelativeSide.RIGHT);
        defaultSides(configComponent.setupInputConfig(TransmissionType.FLUID, fluidTank), DataType.INPUT);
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
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        this.fluidTank = BasicFluidTank.input(FLUID_CAPACITY, fluid -> true, listener);
        builder.addTank(fluidTank);
        return builder.build();
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        this.inputTank = BasicChemicalTank.create(TANK_CAPACITY, chemical -> true,
                chemical -> true, chemical -> true, listener);
        this.outputTank = BasicChemicalTank.output(TANK_CAPACITY, listener);
        builder.addTank(inputTank);
        builder.addTank(outputTank);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.fluidSlot = FluidInventorySlot.fill(fluidTank, listener, 180, 71);
        this.fluidOutputSlot = OutputInventorySlot.at(listener, 180, 102);
        this.slurryOutputSlot = ChemicalInventorySlot.drain(outputTank, listener, 152, 56);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 152, 14);
        builder.addSlot(fluidSlot);
        builder.addSlot(fluidOutputSlot);
        builder.addSlot(slurryOutputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private record Plan(ChemicalStack output, long chemicalNeeded, int fluidNeeded) {
    }

    private Plan plan() {
        ChemicalStack dirty = inputTank.getStack();
        FluidStack water = fluidTank.getFluid();
        if (dirty.isEmpty() || water.isEmpty()) {
            return null;
        }
        FluidChemicalToChemicalRecipe recipe = findRecipe(water, dirty);
        if (recipe == null) {
            return null;
        }
        long chemicalPerOperation = recipe.getChemicalInput().getNeededAmount(dirty);
        long fluidPerOperation = recipe.getFluidInput().getNeededAmount(water);
        if (chemicalPerOperation <= 0L || fluidPerOperation <= 0L) {
            return null;
        }
        long targetDirty = 200L * (long) MPPLConfig.compressionAmount();
        if (targetDirty < chemicalPerOperation || targetDirty % chemicalPerOperation != 0L) {
            return null;
        }
        long operations = targetDirty / chemicalPerOperation;
        long totalFluid = fluidPerOperation * operations;
        if (totalFluid <= 0L || totalFluid > Integer.MAX_VALUE
                || totalFluid > fluidTank.getFluidAmount() || targetDirty > inputTank.getStored()) {
            return null;
        }
        ChemicalStack recipeOutput = recipe.getOutput(water, dirty);
        if (recipeOutput.isEmpty() || recipeOutput.getAmount() <= 0L) {
            return null;
        }
        long outputAmount = recipeOutput.getAmount() * operations;
        if (outputAmount <= 0L) {
            return null;
        }
        ChemicalStack current = outputTank.getStack();
        if (!current.isEmpty() && current.getChemical() != recipeOutput.getChemical()) {
            return null;
        }
        if ((long) current.getAmount() + outputAmount > outputTank.getCapacity()) {
            return null;
        }
        return new Plan(recipeOutput.copyWithAmount(outputAmount), targetDirty, (int) totalFluid);
    }

    private FluidChemicalToChemicalRecipe findRecipe(FluidStack fluid, ChemicalStack chemical) {
        if (level == null) {
            return null;
        }
        for (RecipeHolder<FluidChemicalToChemicalRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_WASHING.get())) {
            if (holder.value().test(fluid, chemical)) {
                return holder.value();
            }
        }
        return null;
    }

    private boolean canProcess() {
        return plan() != null;
    }

    private void processOnce() {
        Plan plan = plan();
        if (plan == null) {
            return;
        }
        inputTank.extract(plan.chemicalNeeded(), Action.EXECUTE, AutomationType.INTERNAL);
        fluidTank.shrinkStack(plan.fluidNeeded(), Action.EXECUTE);
        outputTank.insert(plan.output(), Action.EXECUTE, AutomationType.INTERNAL);
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        energySlot.fillContainerOrConvert();
        fluidSlot.fillTank(fluidOutputSlot);
        slurryOutputSlot.drainTank();
        hasWorkForWarning = false;

        if (!canFunction() || !canProcess()) {
            operatingTicks = 0;
            setActive(false);
            return false;
        }

        long usage = energyContainer.getEnergyPerTick();
        if (usage > 0L && energyContainer.extract(usage, Action.SIMULATE, AutomationType.INTERNAL) < usage) {
            hasWorkForWarning = true;
            setActive(false);
            return false;
        }

        setActive(true);
        clientEnergyUsed = usage;
        if (usage > 0L) {
            energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL);
        }
        if (++operatingTicks >= Math.max(1, ticksRequired)) {
            operatingTicks = 0;
            if (canProcess()) {
                processOnce();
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
        container.track(SyncableInt.create(this::getProgress, value -> operatingTicks = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> hasWorkForWarning = value));
    }

    public MachineEnergyContainer<TileEntityCasualityWashingFactory> getEnergyContainer() {
        return energyContainer;
    }

    public IChemicalTank getInputTank() {
        return inputTank;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
    }

    public IExtendedFluidTank getFluidTank() {
        return fluidTank;
    }

    public int getProgress() {
        return operatingTicks;
    }

    public int getTicksRequired() {
        return Math.max(1, ticksRequired);
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public boolean isEnergyShortForWarning() {
        return hasWorkForWarning;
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
