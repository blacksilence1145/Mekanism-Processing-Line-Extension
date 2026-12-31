package com.mppl.content.tile;

import com.mppl.content.OreKind;
import com.mppl.content.compression.CompressedData;
import com.mppl.content.compression.CompressionCatalog;
import com.mppl.registration.MPPLRegistration;
import com.mppl.util.MPPLSideConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.recipes.ItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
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

/**
 * Shared base for native Mekanism item-recipe casuality stages:
 * crushing, purifying and injecting. These consume a compressed input, unpack its
 * recorded count, and re-compress the native recipe output with the same count.
 */
public abstract class TileEntityCasualityNativeItemFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long TANK_CAPACITY = Long.MAX_VALUE;

    public enum Mode {
        CRUSHING,
        PURIFYING,
        INJECTING
    }

    protected BasicInventorySlot inputSlot;
    protected BasicInventorySlot outputSlot;
    protected ChemicalInventorySlot chemicalSlot;
    protected EnergyInventorySlot energySlot;
    protected IChemicalTank chemicalTank;
    protected MachineEnergyContainer<TileEntityCasualityNativeItemFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    protected TileEntityCasualityNativeItemFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(inputSlot), List.of(outputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM)
                .setCanEject(type -> type == TransmissionType.ITEM);
        if (mode() != Mode.CRUSHING) {
            defaultSides(configComponent.setupInputConfig(TransmissionType.CHEMICAL, chemicalTank), DataType.INPUT);
        }
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), DataType.INPUT);
        configComponent.getConfig(TransmissionType.ITEM).setEjecting(true);
    }

    protected abstract Mode mode();

    public boolean isCrushing() {
        return mode() == Mode.CRUSHING;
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
        if (mode() != Mode.CRUSHING) {
            this.chemicalTank = BasicChemicalTank.create(TANK_CAPACITY, chemical -> true,
                    chemical -> true, chemical -> true, listener);
            builder.addTank(chemicalTank);
        }
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.inputSlot = InputInventorySlot.at(this::acceptsInput, listener, 64, 17);
        this.outputSlot = OutputInventorySlot.at(listener, 116, 35);
        if (mode() == Mode.CRUSHING) {
            this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 64, 53);
        } else {
            this.chemicalSlot = ChemicalInventorySlot.fillOrConvert(chemicalTank, this::getLevel, listener, 64, 53);
            this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 39, 35);
        }
        builder.addSlot(inputSlot);
        if (chemicalSlot != null) {
            builder.addSlot(chemicalSlot);
        }
        builder.addSlot(outputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private boolean acceptsInput(ItemStack stack) {
        return !stack.isEmpty() && !CompressionCatalog.decompress(stack).isEmpty();
    }

    private record Plan(ItemStack output, long chemicalNeeded) {
    }

    private Plan plan() {
        ItemStack input = inputSlot.getStack();
        if (input.isEmpty()) {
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
        if (base.isEmpty() || level == null) {
            return null;
        }

        long itemPerOperation;
        long chemicalPerOperation = 0L;
        ItemStack recipeOutput;
        long operations;
        if (mode() == Mode.CRUSHING) {
            ItemStackToItemStackRecipe recipe = findCrushing(base);
            if (recipe == null) {
                return null;
            }
            itemPerOperation = recipe.getInput().getNeededAmount(base);
            recipeOutput = recipe.getOutput(base);
        } else {
            if (chemicalTank == null) {
                return null;
            }
            ChemicalStack chemical = chemicalTank.getStack();
            if (chemical.isEmpty()) {
                return null;
            }
            ItemStackChemicalToItemStackRecipe recipe = mode() == Mode.PURIFYING
                    ? findPurifying(base, chemical) : findInjecting(base, chemical);
            if (recipe == null) {
                return null;
            }
            itemPerOperation = recipe.getItemInput().getNeededAmount(base);
            chemicalPerOperation = recipe.getChemicalInput().getNeededAmount(chemical);
            recipeOutput = recipe.getOutput(base, chemical);
            if (chemicalPerOperation <= 0L) {
                return null;
            }
        }
        if (itemPerOperation <= 0L || recipeOutput.isEmpty() || recipeOutput.getCount() <= 0) {
            return null;
        }
        if (data.count() < itemPerOperation || data.count() % itemPerOperation != 0L) {
            return null;
        }
        operations = data.count() / itemPerOperation;
        long needed = chemicalPerOperation * operations;
        if (needed > 0L && (chemicalTank == null || needed > chemicalTank.getStored())) {
            return null;
        }
        long outputCount = operations * (long) recipeOutput.getCount();
        if (outputCount <= 0L || outputCount > Integer.MAX_VALUE) {
            return null;
        }
        CompressionCatalog.Target target = CompressionCatalog.target(recipeOutput);
        if (target == null || target.ore() != ore) {
            return null;
        }
        ItemStack compressedOutput = CompressionCatalog.compressedStack(
                target.type(), target.ore(), (int) outputCount);
        if (compressedOutput.isEmpty()) {
            return null;
        }
        return new Plan(compressedOutput, needed);
    }

    private ItemStackToItemStackRecipe findCrushing(ItemStack base) {
        for (RecipeHolder<ItemStackToItemStackRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_CRUSHING.get())) {
            if (holder.value().test(base)) {
                return holder.value();
            }
        }
        return null;
    }

    private ItemStackChemicalToItemStackRecipe findPurifying(ItemStack base, ChemicalStack chemical) {
        for (RecipeHolder<ItemStackChemicalToItemStackRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_PURIFYING.get())) {
            if (holder.value().test(base, chemical)) {
                return holder.value();
            }
        }
        return null;
    }

    private ItemStackChemicalToItemStackRecipe findInjecting(ItemStack base, ChemicalStack chemical) {
        for (RecipeHolder<ItemStackChemicalToItemStackRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_INJECTING.get())) {
            if (holder.value().test(base, chemical)) {
                return holder.value();
            }
        }
        return null;
    }

    private boolean canProcess() {
        Plan plan = plan();
        return plan != null && canAcceptOutput(plan.output());
    }

    private void processOnce() {
        Plan plan = plan();
        if (plan == null || !canAcceptOutput(plan.output())) {
            return;
        }
        consumeOneInput();
        if (plan.chemicalNeeded() > 0L && chemicalTank != null) {
            chemicalTank.extract(plan.chemicalNeeded(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        setOutput(plan.output());
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        energySlot.fillContainerOrConvert();
        if (chemicalSlot != null) {
            chemicalSlot.fillTankOrConvert();
        }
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

    private boolean canAcceptOutput(ItemStack output) {
        ItemStack current = outputSlot.getStack();
        int limit = outputSlot.getLimit(output);
        if (output.getCount() > limit) {
            return false;
        }
        if (current.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(current, output)) {
            return false;
        }
        return (long) current.getCount() + output.getCount() <= limit;
    }

    private void setOutput(ItemStack output) {
        if (outputSlot.isEmpty()) {
            outputSlot.setStack(output.copy());
            return;
        }
        ItemStack current = outputSlot.getStack();
        current.setCount(current.getCount() + output.getCount());
        outputSlot.setStack(current);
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

    public MachineEnergyContainer<TileEntityCasualityNativeItemFactory> getEnergyContainer() {
        return energyContainer;
    }

    public IChemicalTank getChemicalTank() {
        return chemicalTank;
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
