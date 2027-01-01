package com.mppl.content.tile;

import com.mppl.MPPLConfig;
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
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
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
 * Casuality Crystallizing Factory (B scheme, chemical-only input).
 * Consumes one compression-sized batch of clean slurry and emits one count-preserving
 * compressed crystal item.
 */
public class TileEntityCasualityCrystallizingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;
    public static final long TANK_CAPACITY = Long.MAX_VALUE;

    private ChemicalInventorySlot inputSlot;
    private OutputInventorySlot outputSlot;
    private EnergyInventorySlot energySlot;
    private IChemicalTank chemicalTank;
    private MachineEnergyContainer<TileEntityCasualityCrystallizingFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityCasualityCrystallizingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityCrystallizingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(inputSlot), List.of(outputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM)
                .setCanEject(type -> type == TransmissionType.ITEM);
        defaultSides(configComponent.setupInputConfig(TransmissionType.CHEMICAL, chemicalTank), DataType.INPUT);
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
        this.chemicalTank = BasicChemicalTank.create(TANK_CAPACITY, chemical -> true,
                chemical -> true, chemical -> true, listener);
        builder.addTank(chemicalTank);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.inputSlot = ChemicalInventorySlot.fill(chemicalTank, listener, 8, 65);
        this.outputSlot = OutputInventorySlot.at(listener, 129, 57);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 152, 5);
        builder.addSlot(inputSlot);
        builder.addSlot(outputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private record Plan(ItemStack output, long chemicalNeeded) {
    }

    private Plan plan() {
        ChemicalStack chemical = chemicalTank.getStack();
        if (chemical.isEmpty()) {
            return null;
        }
        ChemicalCrystallizerRecipe recipe = findRecipe(chemical);
        if (recipe == null) {
            return null;
        }
        long perItem = recipe.getInput().getNeededAmount(chemical);
        if (perItem <= 0L) {
            return null;
        }
        long count = MPPLConfig.compressionAmount();
        if (count <= 0L || count > Integer.MAX_VALUE) {
            return null;
        }
        long needed = perItem * count;
        if (needed <= 0L || needed > chemicalTank.getStored()) {
            return null;
        }
        ItemStack recipeOutput = recipe.getOutput(chemical);
        if (recipeOutput.isEmpty() || recipeOutput.getCount() <= 0) {
            return null;
        }
        CompressionCatalog.Target target = CompressionCatalog.target(recipeOutput);
        if (target == null || target.type() != CompressionType.CRYSTAL) {
            return null;
        }
        long outputCount = count * (long) recipeOutput.getCount();
        if (outputCount <= 0L || outputCount > Integer.MAX_VALUE) {
            return null;
        }
        ItemStack compressed = CompressionCatalog.compressedStack(
                CompressionType.CRYSTAL, target.ore(), (int) outputCount);
        if (compressed.isEmpty()) {
            return null;
        }
        return new Plan(compressed, needed);
    }

    private ChemicalCrystallizerRecipe findRecipe(ChemicalStack chemical) {
        if (level == null) {
            return null;
        }
        for (RecipeHolder<ChemicalCrystallizerRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_CRYSTALLIZING.get())) {
            if (holder.value().test(chemical)) {
                return holder.value();
            }
        }
        return null;
    }

    /** For the crystallizer info overlay. */
    public ChemicalCrystallizerRecipe getCurrentRecipe() {
        return findRecipe(chemicalTank.getStack());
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
        chemicalTank.extract(plan.chemicalNeeded(), Action.EXECUTE, AutomationType.INTERNAL);
        ItemStack current = outputSlot.getStack();
        if (current.isEmpty()) {
            outputSlot.setStack(plan.output().copy());
        } else {
            current.setCount(current.getCount() + plan.output().getCount());
            outputSlot.setStack(current);
        }
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        energySlot.fillContainerOrConvert();
        inputSlot.fillTank();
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

    public MachineEnergyContainer<TileEntityCasualityCrystallizingFactory> getEnergyContainer() {
        return energyContainer;
    }

    public IChemicalTank getChemicalTank() {
        return chemicalTank;
    }

    public int getEnergySlotX() {
        return energySlot == null ? 152 : energySlot.getGuiX();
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
