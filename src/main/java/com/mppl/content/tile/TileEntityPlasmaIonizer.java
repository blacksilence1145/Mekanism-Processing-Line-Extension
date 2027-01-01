package com.mppl.content.tile;

import com.mppl.api.v1.MPPLApi;
import com.mppl.api.v1.MPPLMachineHost;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.ProcessingRecipeCache;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.inventory.IInventorySlot;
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
import mekanism.api.RelativeSide;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * 等离子化器：化学品输入（反物质）+ 物品输入（矿石）-> 化学品输出（等离子体）。
 * 无工厂等级，单次处理。
 */
public class TileEntityPlasmaIonizer extends TileEntityConfigurableMachine implements mekanism.common.tile.interfaces.IHasDumpButton, MPPLMachineHost {

    public static final long MAX_CHEMICAL = 10_000;
    // 基础处理 tick 由配置项 machines.baseTicks 提供（MPPLConfig.BASE_TICKS）

    private IChemicalTank inputTank;
    private IChemicalTank outputTank;
    private MachineEnergyContainer<TileEntityPlasmaIonizer> energyContainer;
    private EnergyInventorySlot energySlot;
    private InputInventorySlot itemInputSlot;

    private int progress;
    private long clientEnergyUsed;
    private boolean workReadyNoPower;

    public TileEntityPlasmaIonizer(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityPlasmaIonizer(net.minecraft.world.level.block.Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        this.ejectorComponent = new TileComponentEjector(this);
        // 只允许弹出输出罐（等离子体）：INPUT_OUTPUT 面上输入罐（反物质）也在槽位列表里，
        // 不做这层过滤就会被一起弹出去（Mek 同位素离心机同款写法）
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank != inputTank);
        applyDefaultItemSides(configComponent.setupItemIOConfig(java.util.List.of(itemInputSlot), java.util.List.of(), energySlot, true));
        // setupIOConfig(type, input, output, side, outputTankCanInput, inputTankCanOutput)
        //   false/false：输入罐只能注入、输出罐只能抽出（管道不能往等离子罐里灌，也抽不走反物质）
        var chemicalInfo = configComponent.setupIOConfig(TransmissionType.CHEMICAL, inputTank, outputTank,
                RelativeSide.RIGHT, false, false);
        defaultSides(chemicalInfo, mekanism.common.tile.component.config.DataType.INPUT);
        if (chemicalInfo != null) {
            chemicalInfo.setDataType(mekanism.common.tile.component.config.DataType.OUTPUT, RelativeSide.LEFT);
        }
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), mekanism.common.tile.component.config.DataType.INPUT);
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        // create(capacity, canExtract, canInsert, validator, listener) —— 能抽出在前、能注入在后
        this.inputTank = BasicChemicalTank.create(com.mppl.MPPLConfig.TOKAMAK_TANK_CAPACITY.get(),
                chemical -> true,
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical),
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical),
                listener);
        // 输出罐：可被抽出、只允许机器自身注入（internalOnly），外部管道灌不进来
        this.outputTank = BasicChemicalTank.output(com.mppl.MPPLConfig.TOKAMAK_TANK_CAPACITY.get(), listener);
        builder.addTank(inputTank);
        builder.addTank(outputTank);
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
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 7, 14);
        this.itemInputSlot = InputInventorySlot.at(item -> ProcessingRecipeCache.isInputItem(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), item), listener, 55, 34);
        builder.addSlot(energySlot);
        builder.addSlot(itemInputSlot);
        return builder.build();
    }

    public void tickServer() {
        if (level != null && !level.isClientSide) {
            onUpdateServer();
        }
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

        ItemStack input = itemInputSlot.getStack();
        ChemicalStack chemical = inputTank.getStack();
        ProcessingRecipe recipe = ProcessingRecipeCache.find(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical, input);
        if (recipe == null || recipe.chemicalOutput().isEmpty() || recipe.chemicalInput().isEmpty()) {
            progress = 0;
            return false;
        }
        long neededChemical = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.chemicalInput().get().getNeededAmount(chemical));
        long neededItems = recipe.itemInput().getNeededAmount(input);
        ChemicalStack output = recipe.chemicalOutput().get();
        if (neededChemical <= 0 || neededItems <= 0
                || chemical.getAmount() < neededChemical
                || input.getCount() < neededItems
                || outputTank.getNeeded() < output.getAmount()) {
            progress = 0;
            return false;
        }

        long usage = energyContainer.getEnergyPerTick();
        if (energyContainer.getEnergy() < usage) {
            // A complete recipe/input/output is ready, but the buffer cannot pay for this tick.
            workReadyNoPower = true;
            progress = 0;
            return false;
        }
        if (energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL) < usage) {
            progress = 0;
            return false;
        }
        clientEnergyUsed = usage;

        if (++progress >= getTicksRequired()) {
            progress = 0;
            inputTank.extract(neededChemical, Action.EXECUTE, AutomationType.INTERNAL);
            itemInputSlot.shrinkStack((int) neededItems, Action.EXECUTE);
            outputTank.insert(output.copy(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    @Override
    public void dump() {
        inputTank.setEmpty();
        outputTank.setEmpty();
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(this::getProgress, value -> this.progress = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> workReadyNoPower = value));
    }

    public int getProgress() {
        return progress;
    }

    public int getTicksRequired() {
        return mekanism.common.util.MekanismUtils.getTicks(this, com.mppl.MPPLConfig.baseTicks());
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

    public MachineEnergyContainer<TileEntityPlasmaIonizer> getEnergyContainer() {
        return energyContainer;
    }

    public InputInventorySlot getItemInputSlot() {
        return itemInputSlot;
    }

    // ---- MPPL public host API (Mek-Energistics compat delegates here) ----

    @Override
    public com.mppl.api.v1.MachineDescriptor descriptor() {
        return MPPLApi.machine(getBlockState().getBlock())
                .orElseThrow(() -> new IllegalStateException("Unknown MPPL machine block: " + getBlockState().getBlock()));
    }

    @Override
    public boolean supportsPatternAutomation() {
        return true;
    }

    @Override
    public List<IInventorySlot> itemInputs() {
        return itemInputSlot == null ? List.of() : List.of(itemInputSlot);
    }

    @Override
    public List<IInventorySlot> itemOutputs() {
        return List.of();
    }

    @Override
    public List<IChemicalTank> chemicalInputs() {
        return inputTank == null ? List.of() : List.of(inputTank);
    }

    @Override
    public List<IChemicalTank> chemicalOutputs() {
        return outputTank == null ? List.of() : List.of(outputTank);
    }

    @Override
    public IEnergyContainer energyContainer() {
        return energyContainer;
    }

    /** 把配置的所有面默认设为输入（Mek 默认是“无”） */
    /** 物品配置默认：背面 = 能量（能量物品槽），右侧 = 输出，其余面 = 输入 */
    private static void applyDefaultItemSides(mekanism.common.tile.component.config.ConfigInfo info) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            var type = side == mekanism.api.RelativeSide.BACK
                    ? mekanism.common.tile.component.config.DataType.ENERGY
                    : side == mekanism.api.RelativeSide.RIGHT
                    ? mekanism.common.tile.component.config.DataType.OUTPUT
                    : mekanism.common.tile.component.config.DataType.INPUT;
            info.setDataType(type, side);
        }
    }

    private static void defaultSides(mekanism.common.tile.component.config.ConfigInfo info,
                                     mekanism.common.tile.component.config.DataType type) {
        if (info == null) {
            return;
        }
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            info.setDataType(type, side);
        }
    }
}
