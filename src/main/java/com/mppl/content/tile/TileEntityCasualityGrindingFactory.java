package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import com.mppl.content.OreKind;
import com.mppl.content.compression.CompressedData;
import com.mppl.content.compression.CompressionCatalog;
import com.mppl.content.compression.CompressionType;
import com.mppl.inventory.slot.ExactCapacityInputSlot;
import com.mppl.inventory.slot.ExactCapacityOutputSlot;
import com.mppl.registration.MPPLRegistration;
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
import mekanism.common.inventory.slot.InputInventorySlot;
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
 * Casuality Grinding Factory: compressed halogen-containing dust + sandleaf dust ->
 * R separate compressed dense-dust items (R = grindingRatio, count unchanged).
 * Mirrors this mod's single grinder and is single-threaded.
 */
public class TileEntityCasualityGrindingFactory extends TileEntityConfigurableMachine {

    public static final int BASE_TICKS_REQUIRED = 200;
    public static final long ENERGY_USAGE = 2_500_000L;
    public static final long ENERGY_STORAGE = 2_500_000_000L;

    private BasicInventorySlot mainInputSlot;
    private BasicInventorySlot extraInputSlot;
    private BasicInventorySlot outputSlot;
    private EnergyInventorySlot energySlot;
    private MachineEnergyContainer<TileEntityCasualityGrindingFactory> energyContainer;

    private int operatingTicks;
    private int ticksRequired = BASE_TICKS_REQUIRED;
    private long clientEnergyUsed;
    private boolean hasWorkForWarning;

    public TileEntityCasualityGrindingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityCasualityGrindingFactory(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        var itemConfig = getConfig().setupItemIOConfig(List.of(mainInputSlot), List.of(outputSlot), energySlot, true);
        applyDefaultItemSides(itemConfig);
        this.ejectorComponent = new TileComponentEjector(this, () -> Long.MAX_VALUE, () -> Integer.MAX_VALUE);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM)
                .setCanEject(type -> type == TransmissionType.ITEM);
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), DataType.INPUT);
        if (itemConfig != null) {
            itemConfig.addSlotInfo(DataType.EXTRA,
                    new mekanism.common.tile.component.config.slot.InventorySlotInfo(true, true, extraInputSlot));
        }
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
        this.mainInputSlot = InputInventorySlot.at(this::acceptsMainInput, listener, 64, 17);
        this.outputSlot = ExactCapacityOutputSlot.at(() -> Integer.MAX_VALUE, listener, 116, 35);
        this.extraInputSlot = ExactCapacityInputSlot.at(() -> Integer.MAX_VALUE,
                this::acceptsExtraInput, listener, 64, 53);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 39, 35);
        builder.addSlot(mainInputSlot);
        builder.addSlot(outputSlot);
        builder.addSlot(extraInputSlot);
        builder.addSlot(energySlot);
        return builder.build();
    }

    private boolean acceptsMainInput(ItemStack stack) {
        return CompressionCatalog.compressedType(stack) == CompressionType.HALOGEN_REMAINING_DUST
                && CompressionCatalog.decompress(stack).isEmpty() == false;
    }

    private boolean acceptsExtraInput(ItemStack stack) {
        return stack.is(MPPLRegistration.SANDLEAF_DUST.get())
                || stack.is(MPPLRegistration.ETERNAL_SANDLEAF_DUST.get());
    }

    private ItemStack outputFor(ItemStack input) {
        if (CompressionCatalog.compressedType(input) != CompressionType.HALOGEN_REMAINING_DUST) {
            return ItemStack.EMPTY;
        }
        CompressedData data = input.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (data == null || !data.valid()) {
            return ItemStack.EMPTY;
        }
        OreKind ore = OreKind.byId(data.ore());
        if (ore == null) {
            return ItemStack.EMPTY;
        }
        if (CompressionCatalog.decompress(input).isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (MPPLConfig.grindingRatio() <= 0L) {
            return ItemStack.EMPTY;
        }
        ItemStack output = CompressionCatalog.compressedStack(CompressionType.DENSE_DUST, ore, data.count());
        if (output.isEmpty()) {
            return ItemStack.EMPTY;
        }
        output.setCount((int) Math.min(Integer.MAX_VALUE, MPPLConfig.grindingRatio()));
        return output;
    }

    private int neededExtra(ItemStack input) {
        CompressedData data = input.get(MPPLRegistration.COMPRESSED_DATA.get());
        return data == null ? 0 : data.count();
    }

    private boolean canProcess() {
        ItemStack input = mainInputSlot.getStack();
        ItemStack output = outputFor(input);
        if (output.isEmpty()) {
            return false;
        }
        int needed = neededExtra(input);
        if (needed <= 0) {
            return false;
        }
        if (!extraInputSlot.getStack().is(MPPLRegistration.ETERNAL_SANDLEAF_DUST.get())
                && extraInputSlot.getCount() < needed) {
            return false;
        }
        return canAcceptOutput(output);
    }

    private void processOnce() {
        ItemStack input = mainInputSlot.getStack();
        ItemStack output = outputFor(input);
        int needed = neededExtra(input);
        boolean eternalCatalyst = extraInputSlot.getStack().is(MPPLRegistration.ETERNAL_SANDLEAF_DUST.get());
        if (output.isEmpty() || needed <= 0
                || (!eternalCatalyst && extraInputSlot.getCount() < needed)
                || !canAcceptOutput(output)) {
            return;
        }
        consumeMainInput();
        if (!eternalCatalyst) {
            consumeExtra(needed);
        }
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

    private void consumeMainInput() {
        ItemStack current = mainInputSlot.getStack();
        if (current.getCount() <= 1) {
            mainInputSlot.setEmpty();
            return;
        }
        ItemStack remaining = current.copy();
        remaining.setCount(current.getCount() - 1);
        mainInputSlot.setStack(remaining);
    }

    private void consumeExtra(int count) {
        ItemStack current = extraInputSlot.getStack();
        if (current.getCount() <= count) {
            extraInputSlot.setEmpty();
            return;
        }
        ItemStack remaining = current.copy();
        remaining.setCount(current.getCount() - count);
        extraInputSlot.setStack(remaining);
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

    public MachineEnergyContainer<TileEntityCasualityGrindingFactory> getEnergyContainer() {
        return energyContainer;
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

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
    }

    private static void defaultSides(mekanism.common.tile.component.config.ConfigInfo info, DataType type) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            info.setDataType(type, side);
        }
    }

    private static void applyDefaultItemSides(mekanism.common.tile.component.config.ConfigInfo info) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            DataType type = side == mekanism.api.RelativeSide.BACK ? DataType.ENERGY
                    : side == mekanism.api.RelativeSide.RIGHT ? DataType.OUTPUT : DataType.INPUT;
            info.setDataType(type, side);
        }
    }
}
