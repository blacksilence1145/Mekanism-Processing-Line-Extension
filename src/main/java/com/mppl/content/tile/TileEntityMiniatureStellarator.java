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
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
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
 * 微缩仿星器：化学品输入（氘氚燃料）+ 物品输入（球）+ 额外物品输入（预留：化学品容器/燃料）
 * -> 物品输出（残片 ×13）。无工厂等级。
 */
public class TileEntityMiniatureStellarator extends TileEntityConfigurableMachine
        implements mekanism.common.tile.interfaces.IHasDumpButton, MPPLMachineHost {

    public static final long MAX_CHEMICAL = 10_000;
    // 基础处理 tick 由配置项 machines.baseTicks 提供（MPPLConfig.BASE_TICKS）

    private IChemicalTank inputTank;
    private MachineEnergyContainer<TileEntityMiniatureStellarator> energyContainer;
    private EnergyInventorySlot energySlot;
    private InputInventorySlot itemInputSlot;
    private ChemicalInventorySlot extraSlot;
    private OutputInventorySlot itemOutputSlot;

    private int progress;
    private long clientEnergyUsed;
    private boolean workReadyNoPower;

    public TileEntityMiniatureStellarator(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityMiniatureStellarator(net.minecraft.world.level.block.Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        this.ejectorComponent = new TileComponentEjector(this);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.CHEMICAL);
        // 注意参数顺序：setupItemIOExtraConfig(input, output, EXTRA, ENERGY)
        // 第 3 个参数绑 DataType.EXTRA（黄色），第 4 个绑 DataType.ENERGY（红色）
        applyDefaultItemSides(configComponent.setupItemIOExtraConfig(itemInputSlot, itemOutputSlot, extraSlot, energySlot));
        defaultSides(configComponent.setupInputConfig(TransmissionType.CHEMICAL, inputTank), mekanism.common.tile.component.config.DataType.INPUT);
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), mekanism.common.tile.component.config.DataType.INPUT);
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        this.inputTank = BasicChemicalTank.create(com.mppl.MPPLConfig.STELLARATOR_TANK_CAPACITY.get(),
                // create(capacity, canExtract, canInsert, validator, listener)
                chemical -> true,
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.CRACKING_TYPE.get(), chemical),
                chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.CRACKING_TYPE.get(), chemical),
                listener);
        builder.addTank(inputTank);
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
        // 布局（参考 Mek 加压反应室 / 同位素离心机）：
        // 能量槽左上角(8,18) → 化学品 gauge(26,14) → 物品输入(52,30) → 箭头 → 输出(112,30)，额外槽在输入下方(52,54)
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 7, 14);
        this.itemInputSlot = InputInventorySlot.at(item -> ProcessingRecipeCache.isInputItem(MPPLRegistration.CRACKING_TYPE.get(), item), listener, 55, 34);
        // 额外槽放在化学品 gauge 左侧：x 与输电口（7,14）对齐，底部与 gauge（14+58）对齐
        this.extraSlot = ChemicalInventorySlot.fill(inputTank, listener, 7, 55);
        this.itemOutputSlot = OutputInventorySlot.at(listener, 113, 34);
        builder.addSlot(energySlot);
        builder.addSlot(itemInputSlot);
        builder.addSlot(extraSlot);
        builder.addSlot(itemOutputSlot);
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
        // 红石充能由 Mekanism 原生 EnergyInventorySlot#fillContainerOrConvert 处理
        // （data/mekanism/recipe/energy_conversion: 红石粉 10000 FE、红石块 90000 FE）
        extraSlot.fillTankOrConvert();

        ItemStack input = itemInputSlot.getStack();
        ChemicalStack chemical = inputTank.getStack();
        ProcessingRecipe recipe = ProcessingRecipeCache.find(MPPLRegistration.CRACKING_TYPE.get(), chemical, input);
        if (recipe == null || recipe.itemOutput().isEmpty() || recipe.chemicalInput().isEmpty()) {
            progress = 0;
            return false;
        }
        long neededChemical = com.mppl.util.MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.chemicalInput().get().getNeededAmount(chemical));
        long neededItems = recipe.itemInput().getNeededAmount(input);
        ItemStack output = recipe.itemOutput().get();
        if (neededChemical <= 0 || neededItems <= 0
                || chemical.getAmount() < neededChemical
                || input.getCount() < neededItems) {
            progress = 0;
            return false;
        }
        ItemStack remainder = itemOutputSlot.insertItem(output.copy(), Action.SIMULATE, AutomationType.INTERNAL);
        if (!remainder.isEmpty()) {
            progress = 0;
            return false;
        }

        long usage = energyContainer.getEnergyPerTick();
        if (energyContainer.getEnergy() < usage) {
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
            itemOutputSlot.insertItem(output.copy(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    @Override
    public void dump() {
        inputTank.setEmpty();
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

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public boolean isEnergyShortForWarning() {
        return workReadyNoPower;
    }

    public MachineEnergyContainer<TileEntityMiniatureStellarator> getEnergyContainer() {
        return energyContainer;
    }

    public InputInventorySlot getItemInputSlot() {
        return itemInputSlot;
    }

    public OutputInventorySlot getItemOutputSlot() {
        return itemOutputSlot;
    }

    public ChemicalInventorySlot getExtraSlot() {
        return extraSlot;
    }

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
    }

    /** 自检用：确认额外槽确实注册进 ITEM 配置的 EXTRA 分类（GUI 里显示为黄色「额外」） */
    public String describeExtraSlotConfig() {
        var info = configComponent.getConfig(TransmissionType.ITEM);
        if (info == null) {
            return "item_config=null";
        }
        var dataType = mekanism.common.tile.component.config.DataType.EXTRA;
        var slotInfo = info.getSlotInfo(dataType);
        boolean registered = slotInfo instanceof mekanism.common.tile.component.config.slot.InventorySlotInfo inv
                && inv.hasSlot(extraSlot);
        return "supportsExtra=" + info.supports(dataType)
                + " extraSlotRegistered=" + registered
                + " color=" + dataType.getColor().name()
                + "/" + String.format("#%06X", dataType.getColor().getPackedColor());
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
        return itemOutputSlot == null ? List.of() : List.of(itemOutputSlot);
    }

    @Override
    public List<IChemicalTank> chemicalInputs() {
        return inputTank == null ? List.of() : List.of(inputTank);
    }

    @Override
    public List<IInventorySlot> manualOnlyItemSlots() {
        return extraSlot == null ? List.of() : List.of(extraSlot);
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
