package com.mppl.content.tile;

import com.mppl.inventory.slot.ExactCapacityInputSlot;
import com.mppl.inventory.slot.ExactCapacityOutputSlot;
import com.mppl.util.MPPLSideConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Shared base for the two §3-2 compression machines.
 *
 * <p>The compressor consumes the configured compression amount of one intermediate
 * and emits one compressed item; the decompressor does the inverse. Both use a fixed
 * 20-tick placeholder process time, independent of the compression amount.</p>
 */
public abstract class TileEntityCompressionMachine extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 20;
    /** Placeholder: 1,000,000 FE/t (2,500,000 J/t). */
    public static final long ENERGY_USAGE = 2_500_000L;
    /** Placeholder: 1,000,000,000 FE (2,500,000,000 J). */
    public static final long ENERGY_STORAGE = 2_500_000_000L;

    public enum Mode {
        COMPRESS,
        DECOMPRESS
    }

    protected BasicInventorySlot inputSlot;
    protected BasicInventorySlot outputSlot;
    protected EnergyInventorySlot energySlot;
    protected MachineEnergyContainer<TileEntityCompressionMachine> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    protected TileEntityCompressionMachine(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(inputSlot), List.of(outputSlot), energySlot, true);
        MPPLSideConfig.applyDefaultItemSides(itemConfig);

        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM)
                .setCanEject(type -> type == TransmissionType.ITEM);
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), DataType.INPUT);
        configComponent.getConfig(TransmissionType.ITEM).setEjecting(true);
    }

    protected abstract Mode mode();

    protected abstract boolean acceptsInput(ItemStack stack);

    protected abstract boolean canProcess();

    protected abstract void processOnce();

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
        // Both compression directions cache up to the maximum slot count (int max);
        // the configured compression amount still decides how many items one process consumes.
        this.inputSlot = ExactCapacityInputSlot.at(() -> Integer.MAX_VALUE,
                this::acceptsInput, listener, 64, 17);
        this.outputSlot = ExactCapacityOutputSlot.at(() -> Integer.MAX_VALUE,
                listener, 116, 35);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 64, 53);
        builder.addSlot(inputSlot);
        builder.addSlot(outputSlot);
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

    protected boolean canAcceptOutput(ItemStack output) {
        if (output.isEmpty()) {
            return false;
        }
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

    protected void setOutput(ItemStack output) {
        if (outputSlot.isEmpty()) {
            outputSlot.setStack(output.copy());
            return;
        }
        ItemStack current = outputSlot.getStack();
        current.setCount(current.getCount() + output.getCount());
        outputSlot.setStack(current);
    }

    /** Internal large-count consumption; BasicInventorySlot.extractItem caps at max stack. */
    protected void consumeInput(int count) {
        ItemStack current = inputSlot.getStack();
        if (current.getCount() <= count) {
            inputSlot.setEmpty();
            return;
        }
        ItemStack remaining = current.copy();
        remaining.setCount(current.getCount() - count);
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

    public MachineEnergyContainer<TileEntityCompressionMachine> getEnergyContainer() {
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

    public int getTicks() {
        return ticksRequired;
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
