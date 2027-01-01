package com.mppl.content.tile;

import com.mppl.MPPLConfig;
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
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.MekanismRecipeTypes;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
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
 * First §3-3 casuality factory prototype: Enriching stage.
 *
 * <p>Accepts compressed raw ore inputs for the M entry, and compressed dirty/dense dust
 * for the two R ratios.</p>
 */
public class TileEntityCasualityEnrichingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    /** Placeholder: 1,000,000 FE/t (2,500,000 J/t). */
    public static final long ENERGY_USAGE = 2_500_000L;
    /** Placeholder: 1,000,000,000 FE (2,500,000,000 J). */
    public static final long ENERGY_STORAGE = 2_500_000_000L;

    private BasicInventorySlot inputSlot;
    private BasicInventorySlot outputSlot;
    private EnergyInventorySlot energySlot;
    private MachineEnergyContainer<TileEntityCasualityEnrichingFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityCasualityEnrichingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityEnrichingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(inputSlot), List.of(outputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM)
                .setCanEject(type -> type == TransmissionType.ITEM);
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
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.inputSlot = InputInventorySlot.at(this::acceptsInput, listener, 64, 17);
        this.outputSlot = OutputInventorySlot.at(listener, 116, 35);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 64, 53);
        builder.addSlot(inputSlot);
        builder.addSlot(outputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private boolean acceptsInput(ItemStack stack) {
        return !outputFor(stack).isEmpty();
    }

    private ItemStack outputFor(ItemStack input) {
        CompressionType type = CompressionCatalog.compressedType(input);
        if (type == null) {
            return ItemStack.EMPTY;
        }
        CompressedData data = input.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (data == null || !data.valid()) {
            return ItemStack.EMPTY;
        }
        OreKind ore = OreKind.byId(data.ore());
        if (ore == null || CompressionCatalog.decompress(input).isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (type == CompressionType.DIRTY_DUST || type == CompressionType.DENSE_DUST) {
            long ratio = type == CompressionType.DIRTY_DUST
                    ? MPPLConfig.dirtyDustEnrichingRatio() : MPPLConfig.denseDustEnrichingRatio();
            if (ratio <= 0L) {
                return ItemStack.EMPTY;
            }
            long count = (long) data.count() * ratio;
            if (count <= 0L || count > Integer.MAX_VALUE) {
                return ItemStack.EMPTY;
            }
            return CompressionCatalog.compressedStack(CompressionType.DUST, ore, (int) count);
        }
        if (!CompressionCatalog.isRawInput(type) || level == null) {
            return ItemStack.EMPTY;
        }
        ItemStack base = CompressionCatalog.decompress(input);
        ItemStackToItemStackRecipe recipe = findEnriching(base);
        if (recipe == null) {
            return ItemStack.EMPTY;
        }
        long neededItems = recipe.getInput().getNeededAmount(base);
        if (neededItems <= 0L || data.count() < neededItems || data.count() % neededItems != 0L) {
            return ItemStack.EMPTY;
        }
        long operations = data.count() / neededItems;
        ItemStack recipeOutput = recipe.getOutput(base);
        if (recipeOutput.isEmpty() || recipeOutput.getCount() <= 0) {
            return ItemStack.EMPTY;
        }
        long count = operations * (long) recipeOutput.getCount();
        if (count <= 0L || count > Integer.MAX_VALUE) {
            return ItemStack.EMPTY;
        }
        CompressionCatalog.Target target = CompressionCatalog.target(recipeOutput);
        if (target == null || target.type() != CompressionType.DUST || target.ore() != ore) {
            return ItemStack.EMPTY;
        }
        return CompressionCatalog.compressedStack(CompressionType.DUST, ore, (int) count);
    }

    private ItemStackToItemStackRecipe findEnriching(ItemStack base) {
        for (RecipeHolder<ItemStackToItemStackRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(MekanismRecipeTypes.TYPE_ENRICHING.get())) {
            if (holder.value().test(base)) {
                return holder.value();
            }
        }
        return null;
    }

    private boolean canProcess() {
        ItemStack output = outputFor(inputSlot.getStack());
        return !output.isEmpty() && canAcceptOutput(output);
    }

    private void processOnce() {
        ItemStack output = outputFor(inputSlot.getStack());
        if (output.isEmpty() || !canAcceptOutput(output)) {
            return;
        }
        consumeOneInput();
        setOutput(output);
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null) {
            return false;
        }
        clientEnergyUsed = 0L;
        energySlot.fillContainerOrConvert();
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

    public MachineEnergyContainer<TileEntityCasualityEnrichingFactory> getEnergyContainer() {
        return energyContainer;
    }

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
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
