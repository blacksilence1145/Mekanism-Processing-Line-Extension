package com.mppl.content.tile;

import com.mppl.content.OreKind;
import com.mppl.content.compression.CompressedData;
import com.mppl.content.compression.CompressionCatalog;
import com.mppl.content.compression.CompressionType;
import com.mppl.registration.MPPLRegistration;
import com.mppl.util.MPPLSideConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.recipes.ChemicalDissolutionRecipe;
import mekanism.api.recipes.MekanismRecipeTypes;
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
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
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

import java.util.List;

/** Casuality Dissolving Factory (B chemical scheme): compressed dirty crystal -> dirty slurry. */
public class TileEntityCasualityDissolvingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long TANK_CAPACITY = Long.MAX_VALUE;

    private BasicInventorySlot inputSlot;
    private ChemicalInventorySlot gasInputSlot;
    private ChemicalInventorySlot outputSlot;
    private EnergyInventorySlot energySlot;
    private IChemicalTank inputTank;
    private IChemicalTank outputTank;
    private MachineEnergyContainer<TileEntityCasualityDissolvingFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityCasualityDissolvingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityDissolvingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(inputSlot, gasInputSlot), List.of(outputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank != inputTank);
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
        this.gasInputSlot = ChemicalInventorySlot.fillOrConvert(inputTank, this::getLevel, listener, 8, 65);
        this.inputSlot = InputInventorySlot.at(this::acceptsInput, listener, 28, 36);
        this.outputSlot = ChemicalInventorySlot.drain(outputTank, listener, 152, 55);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 152, 14);
        builder.addSlot(gasInputSlot);
        builder.addSlot(inputSlot);
        builder.addSlot(outputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private boolean acceptsInput(ItemStack stack) {
        CompressionType type = CompressionCatalog.compressedType(stack);
        return (type == CompressionType.DIRTY_CRYSTAL || CompressionCatalog.isRawInput(type))
                && !CompressionCatalog.decompress(stack).isEmpty();
    }

    private record Plan(ChemicalStack output, long acidNeeded) {
    }

    private Plan plan() {
        ItemStack input = inputSlot.getStack();
        CompressionType inputType = CompressionCatalog.compressedType(input);
        if (input.isEmpty() || (inputType != CompressionType.DIRTY_CRYSTAL
                && !CompressionCatalog.isRawInput(inputType))) {
            return null;
        }
        CompressedData data = input.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (data == null || !data.valid()) {
            return null;
        }
        OreKind ore = OreKind.byId(data.ore());
        if (ore == null) {
            return null;
        }
        ItemStack base = CompressionCatalog.decompress(input);
        if (base.isEmpty()) {
            return null;
        }
        ChemicalStack acid = inputTank.getStack();
        if (acid.isEmpty()) {
            return null;
        }
        ChemicalDissolutionRecipe recipe = findRecipe(base, acid);
        if (recipe == null) {
            return null;
        }
        long neededItems = recipe.getItemInput().getNeededAmount(base);
        long neededAcid = recipe.getChemicalInput().getNeededAmount(acid);
        if (neededItems <= 0L || neededAcid <= 0L) {
            return null;
        }
        if (data.count() < neededItems || data.count() % neededItems != 0L) {
            return null;
        }
        long operations = data.count() / neededItems;
        long totalAcid = neededAcid * operations;
        if (totalAcid > inputTank.getStored()) {
            return null;
        }
        ChemicalStack recipeOutput = recipe.getOutput(base, acid);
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
        return new Plan(recipeOutput.copyWithAmount(outputAmount), totalAcid);
    }

    private ChemicalDissolutionRecipe findRecipe(ItemStack base, ChemicalStack acid) {
        if (level == null) {
            return null;
        }
        for (RecipeHolder<ChemicalDissolutionRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_DISSOLUTION.get())) {
            if (holder.value().test(base, acid)) {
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
        consumeOneInput();
        inputTank.extract(plan.acidNeeded(), Action.EXECUTE, AutomationType.INTERNAL);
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
        gasInputSlot.fillTankOrConvert();
        outputSlot.drainTank();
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

    private void consumeOneInput() {
        ItemStack current = inputSlot.getStack();
        if (current.getCount() <= 1) {
            inputSlot.setEmpty();
            return;
        }
        ItemStack remaining = current.copy();
        remaining.setCount(current.getCount() - 1);
        inputSlot.setStack(remaining);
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

    public MachineEnergyContainer<TileEntityCasualityDissolvingFactory> getEnergyContainer() {
        return energyContainer;
    }

    public IChemicalTank getInputTank() {
        return inputTank;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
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
