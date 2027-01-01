package com.mppl.content.tile;

import com.mppl.api.v1.MPPLApi;
import com.mppl.api.v1.MPPLMachineHost;
import com.mppl.content.ExtractingTier;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.ProcessingRecipeCache;
import com.mppl.recipe.ReprocessingRecipeCache;
import com.mppl.content.MekTierCompat;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.upgrade.MachineUpgradeData;
import net.minecraft.core.HolderLookup;
import com.mppl.recipe.ExtractingRecipe;
import com.mppl.recipe.ExtractingRecipeCache;
import com.mppl.recipe.GrindingRecipe;
import com.mppl.recipe.GrindingRecipeCache;
import mekanism.api.Action;
import mekanism.api.Upgrade;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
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
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import com.mppl.inventory.slot.CapacityInputSlot;
import com.mppl.inventory.slot.CapacityOutputSlot;
import com.mppl.util.MPPLUpgradeHelper;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 化学浸出器方块实体。
 *
 * 输入：1 液体 + 1 化学品 + N 个物品输入槽；输出：N 个物品输出槽（N = 等级并行数）。
 * 每个物品列是独立的并行处理单元，共享液体/化学品储罐与能量。
 * 单体机器 N=1；工厂等级 N = FactoryTier.processes。
 */
public class TileEntityLeachingFactory extends TileEntityConfigurableMachine implements mekanism.common.tile.interfaces.IHasDumpButton, MPPLMachineHost {

    public static final int MAX_FLUID = 10_000;
    public static final long MAX_CHEMICAL = 10_000;
    // 基础处理 tick 由配置项 machines.baseTicks 提供（MPPLConfig.BASE_TICKS）
    /** 列间距（对齐 mekmm/EME 加压反应工厂的 19） */
    public static final int FACTORY_SLOT_SPACING = 19;
    /** 工厂列区左边界（能量槽占 8..24，列从 26 开始） */
    public static final int FACTORY_FIRST_X = 32;
    /** 右侧紧凑留白：电量条/DUMP 紧贴最右列，不再留一整条旧宽边 */
    public static final int FACTORY_RIGHT_PAD = 14;
    /** 3/5 列的旧列区居中边界：只用于决定起始 x，保持原有列位置不漂移 */
    public static final int FACTORY_COLUMN_CENTER_PAD = 30;
    public static final int FACTORY_INPUT_Y = 19;
    public static final int FACTORY_OUTPUT_Y = 65;
    /** Adsorption catalyst slots sit above the fluid input gauges. */
    public static final int FACTORY_ADSORPTION_CATALYST_Y = 13;
    public static final int FACTORY_ADSORPTION_FLUID_GAUGE_Y = 33;
    public static final int FACTORY_ADSORPTION_ARROW_Y = 64;
    public static final int FACTORY_ADSORPTION_OUTPUT_GAUGE_Y = 87;
    /** 能量槽：统一放左上角（mekmm/EME 工厂同款） */
    public static final int FACTORY_ENERGY_X = 8;
    public static final int FACTORY_ENERGY_Y = 19;
    /** 单体机器：能量槽左上角 → 液体 gauge → 化学品 gauge → 输入槽 → 箭头 → 输出槽 */
    /** 高能反应工厂的额外物品槽（燃料容器）：与左上角能量槽同一列，与物品输出槽同一行 */
    public static final int FACTORY_EXTRA_X = 8;
    public static final int FACTORY_EXTRA_Y = 65;
    public static final int SINGLE_ENERGY_X = 7;
    public static final int SINGLE_ENERGY_Y = 14;
    public static final int SINGLE_INPUT_X = 77;
    public static final int SINGLE_OUTPUT_X = 135;
    public static final int SINGLE_SLOT_Y = 34;
    /** 自动平分状态的存档键（与 Mekanism 工厂的 SORTING 语义一致） */
    private static final String NBT_SORTING = "Sorting";

    public BasicFluidTank fluidTank;
    /** Per-thread fluid inputs; only the adsorption series populates more than one. */
    public BasicFluidTank[] fluidTanks;
    public IChemicalTank inputTank;
    public IChemicalTank[] outputTanks;

    private MachineEnergyContainer<TileEntityLeachingFactory> energyContainer;
    private EnergyInventorySlot energySlot;
    private ChemicalInventorySlot extraSlot;
    /** 研磨系列的共享砂叶粉槽（单体/工厂各一个；工厂的 N 列共享此槽，与 Mek 融合工厂的 extra 槽一致）。 */
    private InputInventorySlot grindingExtraSlot;
    private FluidInventorySlot fluidSlot;
    private OutputInventorySlot fluidOutputSlot;

    private InputInventorySlot[] itemInputs;
    private mekanism.api.inventory.IInventorySlot[] itemOutputs;
    private int[] progresses;
    /** 上一 tick 实际扣除的能量，供能量页签显示。 */
    private long clientEnergyUsed;
    /** Set when at least one column had a ready recipe/input but no energy for one operation. */
    private boolean workReadyNoPower;

    /** 自动平分：开启后把输入物品在 N 列之间均匀分布（同 Mekanism 工厂的 sorting） */
    private boolean sorting;
    /** 输入槽内容发生变化后置位，下一 tick 重新平分 */
    private boolean sortingNeeded;

    private ExtractingTier extractingTier;
    /** 注意：不能带字段初始化器——super() 里 presetVariables() 赋值后会被初始化器覆盖回 LEACHING */
    private FactorySeries series;

    public TileEntityLeachingFactory(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityLeachingFactory(net.minecraft.world.level.block.Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);


        this.ejectorComponent = new TileComponentEjector(this);
        if (series == FactorySeries.TOKAMAK) {
            this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.CHEMICAL)
                    .setCanChemicalTankEject((dataType, tank) -> tank != inputTank);
        } else if (series == FactorySeries.ADSORPTION) {
            this.ejectorComponent.setOutputData(configComponent, TransmissionType.CHEMICAL)
                    .setCanChemicalTankEject((dataType, tank) -> tank != inputTank)
                    .setCanEject(type -> type == TransmissionType.CHEMICAL);
        } else {
            this.ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM);
        }
        List<mekanism.api.inventory.IInventorySlot> inputs = itemInputs == null ? List.of()
                : new ArrayList<>(Arrays.<mekanism.api.inventory.IInventorySlot>asList(itemInputs));
        List<mekanism.api.inventory.IInventorySlot> outputs = itemOutputs == null ? List.of()
                : new ArrayList<>(Arrays.<mekanism.api.inventory.IInventorySlot>asList(itemOutputs));
        if (series == FactorySeries.LEACHING) {
            if (fluidSlot != null) {
                inputs.add(fluidSlot);
            }
            if (fluidOutputSlot != null) {
                outputs.add(fluidOutputSlot);
            }
        }
        // Adsorption holds catalysts per column; keep those item slots strictly input-only so
        // automation cannot pull a catalyst out of its column.
        var itemConfig = configComponent.setupItemIOConfig(inputs, outputs, energySlot,
                series != FactorySeries.ADSORPTION);
        applyDefaultItemSides(itemConfig);
        if (series == FactorySeries.STELLARATOR && extraSlot != null && itemConfig != null) {
            itemConfig.addSlotInfo(mekanism.common.tile.component.config.DataType.EXTRA,
                    new mekanism.common.tile.component.config.slot.InventorySlotInfo(true, true, extraSlot));
        }
        if (series == FactorySeries.GRINDING && grindingExtraSlot != null && itemConfig != null) {
            itemConfig.addSlotInfo(mekanism.common.tile.component.config.DataType.EXTRA,
                    new mekanism.common.tile.component.config.slot.InventorySlotInfo(true, true, grindingExtraSlot));
        }
        switch (series) {
            case LEACHING -> {
                defaultSides(configComponent.setupInputConfig(TransmissionType.FLUID, fluidTank), mekanism.common.tile.component.config.DataType.INPUT);
                defaultSides(configComponent.setupInputConfig(TransmissionType.CHEMICAL, inputTank), mekanism.common.tile.component.config.DataType.INPUT);
            }
            case STELLARATOR, REPROCESSING ->
                    defaultSides(configComponent.setupInputConfig(TransmissionType.CHEMICAL, inputTank), mekanism.common.tile.component.config.DataType.INPUT);
            case GRINDING -> {
                // 只有物品输入/额外砂叶粉槽/输出和能量，没有化学品/液体配置。
            }
            case TOKAMAK -> {
                IChemicalTank firstOutput = outputTanks != null && outputTanks.length > 0 ? outputTanks[0] : null;
                var chemicalInfo = configComponent.setupIOConfig(TransmissionType.CHEMICAL, inputTank, firstOutput,
                        mekanism.api.RelativeSide.RIGHT, false, false);
                defaultSides(chemicalInfo, mekanism.common.tile.component.config.DataType.INPUT);
                if (chemicalInfo != null) {
                    chemicalInfo.setDataType(mekanism.common.tile.component.config.DataType.OUTPUT, mekanism.api.RelativeSide.LEFT);
                    if (outputTanks != null && outputTanks.length > 0) {
                        chemicalInfo.addSlotInfo(mekanism.common.tile.component.config.DataType.OUTPUT,
                                mekanism.common.tile.component.TileComponentConfig.createInfo(TransmissionType.CHEMICAL,
                                        false, true, (Object[]) outputTanks));
                        java.util.List<Object> io = new java.util.ArrayList<>();
                        io.add(inputTank);
                        for (var tank : outputTanks) {
                            io.add(tank);
                        }
                        chemicalInfo.addSlotInfo(mekanism.common.tile.component.config.DataType.INPUT_OUTPUT,
                                mekanism.common.tile.component.TileComponentConfig.createInfo(TransmissionType.CHEMICAL,
                                        true, true, io));
                    }
                }
            }
            case ADSORPTION -> {
                var fluidInfo = configComponent.setupInputConfig(TransmissionType.FLUID,
                        fluidTanks != null && fluidTanks.length > 0 ? fluidTanks[0] : null);
                defaultSides(fluidInfo, mekanism.common.tile.component.config.DataType.INPUT);
                if (fluidInfo != null && fluidTanks != null) {
                    fluidInfo.addSlotInfo(mekanism.common.tile.component.config.DataType.INPUT,
                            mekanism.common.tile.component.TileComponentConfig.createInfo(TransmissionType.FLUID,
                                    true, false, (Object[]) fluidTanks));
                }
                var chemicalInfo = configComponent.setupOutputConfig(TransmissionType.CHEMICAL, getOutputTank());
                defaultSides(chemicalInfo, mekanism.common.tile.component.config.DataType.OUTPUT);
                if (chemicalInfo != null && outputTanks != null) {
                    chemicalInfo.addSlotInfo(mekanism.common.tile.component.config.DataType.OUTPUT,
                            mekanism.common.tile.component.TileComponentConfig.createInfo(TransmissionType.CHEMICAL,
                                    false, true, (Object[]) outputTanks));
                }
            }
        }
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), mekanism.common.tile.component.config.DataType.INPUT);
    }

    /** 在 super 构造期间就会被调用，早于 getInitialInventory，用于确定并行列数 */
    @Override
    protected void presetVariables() {
        super.presetVariables();
        this.series = com.mppl.registration.MPPLRegistration.BLOCK_TO_SERIES.getOrDefault(
                getBlockHolder().value(), FactorySeries.LEACHING);
        this.extractingTier = com.mppl.registration.MPPLRegistration.BLOCK_TO_TIER.getOrDefault(
                getBlockHolder().value(),
                ExtractingTier.fromMekTier(mekanism.common.block.attribute.Attribute.getTier(getBlockHolder(),
                        mekanism.common.tier.FactoryTier.class)));
    }

    public ExtractingTier extractingTier() {
        return extractingTier == null ? ExtractingTier.SINGLE : extractingTier;
    }

    public FactorySeries factorySeries() {
        return series == null ? FactorySeries.LEACHING : series;
    }

    public IChemicalTank getInputTank() {
        return inputTank;
    }

    /** 吸附分离工厂：每线程一个液体输入储罐；其它系列为空数组 */
    public BasicFluidTank[] getFluidTanks() {
        return fluidTanks == null ? new BasicFluidTank[0] : fluidTanks;
    }

    public BasicFluidTank getFluidTank(int thread) {
        return fluidTanks != null && thread >= 0 && thread < fluidTanks.length ? fluidTanks[thread] : null;
    }

    /** 等离子化工厂/吸附分离工厂：每列一个输出储罐；其它系列为空数组 */
    public IChemicalTank[] getOutputTanks() {
        return outputTanks == null ? new IChemicalTank[0] : outputTanks;
    }

    public IChemicalTank getOutputTank() {
        return outputTanks == null || outputTanks.length == 0 ? null : outputTanks[0];
    }

    public boolean hasItemOutputs() {
        return itemOutputs != null;
    }

    public ChemicalInventorySlot getExtraSlot() {
        return extraSlot;
    }

    public int processes() {
        return extractingTier().processes();
    }

    /**
     * 列间距：默认 19（mekmm/EME 工厂同款）。
     * basic(3 列) 与 advanced(5 列) 的界面偏宽、列区留白多，按「撑满可用宽度」加宽间距：
     * 可用宽度 = 界面宽 - 左边距(FACTORY_FIRST_X) - 右边距(FACTORY_RIGHT_PAD)。
     */
    public static int factorySpacing(int processes) {
        int columns = Math.max(1, processes);
        if (columns == 3) {
            return 38;
        }
        if (columns == 5) {
            return 22;
        }
        return FACTORY_SLOT_SPACING;
    }

    /** 列区块的起始 x：在 [左边界, 右边距] 之间水平居中 */
    public static int factoryStartX(int processes) {
        int columns = Math.max(1, processes);
        int width = guiWidthFor(columns);
        int content = columns * FACTORY_SLOT_SPACING;
        // 列区沿用旧的居中边界，避免收紧右侧后 3/5 列整体右移；大列数本来就在 32 起排。
        int available = width - FACTORY_FIRST_X - FACTORY_COLUMN_CENTER_PAD;
        return FACTORY_FIRST_X + Math.max(0, (available - content) / 2);
    }

    /** 最右一列物品槽的 x（各列等距，槽宽 18） */
    public static int factoryLastSlotX(int processes) {
        int columns = Math.max(1, processes);
        return factoryStartX(columns) + (columns - 1) * factorySpacing(columns);
    }

    /** 竖直电量条 x：最右物品槽右边 4px，靠近但不粘连 */
    public static int factoryEnergyX(int processes) {
        return factoryLastSlotX(processes) + 18 + 4;
    }

    /** 底部横条宽度：右端停在最右列左侧 3px，为 DUMP 按钮让位 */
    public static int factoryBottomBarWidth(int processes) {
        return factoryLastSlotX(processes) - 9;
    }

    /** 按并行列数计算 GUI 宽度（容器与界面共用，保证物品栏居中偏移一致） */
    public static int guiWidthFor(int processes) {
        int columns = Math.max(1, processes);
        if (columns == 1) {
            return 176;
        }
        return Math.max(176, FACTORY_FIRST_X + columns * factorySpacing(columns) + FACTORY_RIGHT_PAD);
    }

    /**
     * GUI 高度：工厂比单体高 12px，因为底部要放两条满宽 bar（y=76/84），
     * 玩家物品栏必须整体下移，否则第一行槽位会被 bar 压住。
     */
    public static int guiHeightFor(int processes) {
        return guiHeightFor(processes, FactorySeries.LEACHING);
    }

    /** 等离子化工厂/吸附分离工厂的 gauge 行更高，界面需要相应加高 */
    public static int guiHeightFor(int processes, FactorySeries series) {
        int columns = Math.max(1, processes);
        if (columns <= 1) {
            return 166;
        }
        if (series == FactorySeries.GRINDING) {
            // 输出行在 y=65，需在输出槽与玩家物品栏之间留出空隙。
            return 184;
        }
        if (series == FactorySeries.ADSORPTION) {
            // Catalyst y=13 (18), fluid gauge y=33 (28), arrow y=64 (20), output gauge y=87
            // (28). No DUMP button; player inventory starts at 128.
            return 210;
        }
        return series == FactorySeries.TOKAMAK ? 200 : 188;
    }

    /** 玩家主物品栏第一行的 y（容器与界面共用） */
    public static int playerInventoryTop(int processes) {
        return playerInventoryTop(processes, FactorySeries.LEACHING);
    }

    public static int playerInventoryTop(int processes, FactorySeries series) {
        int columns = Math.max(1, processes);
        if (columns <= 1) {
            return 84;
        }
        if (series == FactorySeries.GRINDING) {
            return 102;
        }
        if (series == FactorySeries.ADSORPTION) {
            return 128;
        }
        return series == FactorySeries.TOKAMAK ? 118 : 106;
    }

    /** 当前方块实例对应的 GUI 高度/物品栏起点（按系列区分） */
    public int guiHeight() {
        return guiHeightFor(processes(), factorySeries());
    }

    public int playerInventoryTop() {
        return playerInventoryTop(processes(), factorySeries());
    }

    public boolean isFactory() {
        return processes() > 1;
    }

    public int getProgress(int index) {
        return index >= 0 && index < progresses.length ? progresses[index] : 0;
    }

    /** 研磨机/研磨工厂的共享砂叶粉槽；非研磨系列为 null。 */
    public InputInventorySlot getGrindingExtraSlot() {
        return grindingExtraSlot;
    }

    /** 实际每处理一次所需 tick：基础 200，受速度升级影响（与 Mek 的 getTicks 一致） */
    public int getTicksRequired() {
        if (creativeMode()) {
            return 0;
        }
        return mekanism.common.util.MekanismUtils.getTicks(this, baseTicksForSeries());
    }

    /** Adsorption matches the MekanismElements separator's 20-tick operation; other series use baseTicks. */
    private int baseTicksForSeries() {
        return factorySeries() == FactorySeries.ADSORPTION ? 20 : com.mppl.MPPLConfig.baseTicks();
    }

    /** MEKE 并行升级（ExtraUpgrade.STACK）：每级并行操作数 ×2，与 MEKE 工厂一致。 */
    private int operationsPerTick() {
        int stack = 0;
        mekanism.api.Upgrade stackUpgrade = MekTierCompat.stackUpgrade();
        if (stackUpgrade != null && upgradeComponent != null) {
            stack = Math.max(0, upgradeComponent.getUpgrades(stackUpgrade));
        }
        int maxOperations = stack >= 30 ? 1_000_000_000 : (1 << stack);
        return Math.max(1, mekanism.common.util.MekanismUtils.getOperationsPerTick(this,
                baseTicksForSeries(), maxOperations));
    }

    /**
     * 原版 Mekanism 工厂的升级提示默认不回显 MEKE 的 STACK / CREATIVE；
     * 这里复用 MEKE 的 ExtraUpgradeUtils 逻辑，8 级堆叠等显示与 MEKE 工厂一致。
     */
    @Override
    public List<Component> getInfo(Upgrade upgrade) {
        List<Component> info = upgrade == Upgrade.SPEED
                ? UpgradeUtils.getExpScaledInfo(this, upgrade)
                : UpgradeUtils.getMultScaledInfo(this, upgrade);
        return MekTierCompat.extraUpgradeInfo(info, this, upgrade);
    }

    /** MEKE 创造升级（ExtraUpgrade.CREATIVE）：瞬间完成且不耗能。 */
    private boolean creativeMode() {
        mekanism.api.Upgrade creative = MekTierCompat.creativeUpgrade();
        return creative != null && upgradeComponent != null && upgradeComponent.isUpgradeInstalled(creative);
    }

    /** 等级安装器搬运数据：能量/槽位/进度/升级/组件。 */
    @Override
    public MachineUpgradeData getUpgradeData(HolderLookup.Provider provider) {
        java.util.List<mekanism.api.inventory.IInventorySlot> inputs = new java.util.ArrayList<>();
        for (InputInventorySlot slot : itemInputs) {
            inputs.add(slot);
        }
        if (extraSlot != null) {
            inputs.add(extraSlot);
        }
        if (grindingExtraSlot != null) {
            inputs.add(grindingExtraSlot);
        }
        java.util.List<mekanism.api.inventory.IInventorySlot> outputs = itemOutputs == null
                ? new java.util.ArrayList<>() : new java.util.ArrayList<>(java.util.Arrays.asList(itemOutputs));
        return new MachineUpgradeData(provider, redstone, getControlType(), getEnergyContainer(), progresses,
                energySlot, inputs, outputs, isSorting(), getComponents());
    }

    @Override
    public void parseUpgradeData(HolderLookup.Provider provider, IUpgradeData data) {
        if (data instanceof MachineUpgradeData upgrade) {
            redstone = upgrade.redstone;
            setControlType(upgrade.controlType);
            energyContainer.setEnergy(upgrade.energyContainer.getEnergy());
            sorting = upgrade.sorting;
            energySlot.deserializeNBT(provider, upgrade.energySlot.serializeNBT(provider));
            System.arraycopy(upgrade.progress, 0, progresses, 0,
                    Math.min(progresses.length, upgrade.progress.length));
            for (int i = 0; i < itemInputs.length && i < upgrade.inputSlots.size(); i++) {
                itemInputs[i].deserializeNBT(provider, upgrade.inputSlots.get(i).serializeNBT(provider));
            }
            if (itemOutputs != null) {
                for (int i = 0; i < itemOutputs.length && i < upgrade.outputSlots.size(); i++) {
                    itemOutputs[i].setStack(upgrade.outputSlots.get(i).getStack());
                }
            }
            int extraIndex = itemInputs.length;
            if (extraSlot != null && upgrade.inputSlots.size() > extraIndex) {
                extraSlot.deserializeNBT(provider, upgrade.inputSlots.get(extraIndex).serializeNBT(provider));
                extraIndex++;
            }
            if (grindingExtraSlot != null && upgrade.inputSlots.size() > extraIndex) {
                grindingExtraSlot.deserializeNBT(provider,
                        upgrade.inputSlots.get(extraIndex).serializeNBT(provider));
            }
            for (mekanism.common.tile.component.ITileComponent component : getComponents()) {
                component.read(upgrade.components, provider);
            }
        } else {
            super.parseUpgradeData(provider, data);
        }
    }

    public InputInventorySlot[] getItemInputs() {
        return itemInputs == null ? new InputInventorySlot[0] : itemInputs;
    }

    public mekanism.api.inventory.IInventorySlot[] getItemOutputs() {
        return itemOutputs == null ? new mekanism.api.inventory.IInventorySlot[0] : itemOutputs;
    }

    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        if (series == FactorySeries.LEACHING) {
            this.fluidTank = BasicFluidTank.input((int) extractingTier().tankCapacity(), fluid -> ExtractingRecipeCache.isInputFluid(fluid), listener);
            builder.addTank(fluidTank);
        } else if (series == FactorySeries.ADSORPTION) {
            long capacity = Math.min(Integer.MAX_VALUE,
                    extractingTier().tankCapacity(com.mppl.MPPLConfig.ADSORPTION_FACTORY_TANK_CAPACITY.get()));
            int tankCapacity = (int) Math.max(1L, capacity);
            int threads = Math.max(1, extractingTier().processes());
            this.fluidTanks = new BasicFluidTank[threads];
            // Fluid changes (external inserts and per-thread consumption) wake the fluid balancer.
            IContentsListener fluidListener = () -> {
                listener.onContentsChanged();
                sortingNeeded = true;
            };
            for (int i = 0; i < threads; i++) {
                fluidTanks[i] = BasicFluidTank.input(tankCapacity,
                        com.mppl.recipe.AdsorptionRecipeCache::isInputFluid, fluidListener);
                builder.addTank(fluidTanks[i]);
            }
            this.fluidTank = fluidTanks[0];
        }
        return builder.build();
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        long capacity = extractingTier().tankCapacity(factorySeries().tankCapacityBase());
        switch (factorySeries()) {
            case LEACHING -> {
                this.inputTank = BasicChemicalTank.create(capacity,
                        // create(capacity, canExtract, canInsert, validator, listener)
                        chemical -> true,
                        ExtractingRecipeCache::isInputChemical,
                        ExtractingRecipeCache::isInputChemical,
                        listener);
                builder.addTank(inputTank);
            }
            case STELLARATOR -> {
                this.inputTank = BasicChemicalTank.create(capacity, chemical -> true,
                        chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.CRACKING_TYPE.get(), chemical),
                        chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.CRACKING_TYPE.get(), chemical), listener);
                builder.addTank(inputTank);
            }
            case TOKAMAK -> {
                this.inputTank = BasicChemicalTank.create(capacity, chemical -> true,
                        chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical),
                        chemical -> ProcessingRecipeCache.isInputChemical(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical), listener);
                // 每列一条化学品输出 gauge，储罐容量与输入相同（10000 × 并行数，MEKE/EME 为平方）
                this.outputTanks = new IChemicalTank[Math.max(1, extractingTier().processes())];
                builder.addTank(inputTank);
                for (int i = 0; i < outputTanks.length; i++) {
                    outputTanks[i] = BasicChemicalTank.output(capacity, listener);
                    builder.addTank(outputTanks[i]);
                }
            }
            case REPROCESSING -> {
                this.inputTank = BasicChemicalTank.create(capacity, chemical -> true,
                        ReprocessingRecipeCache::isInputChemical,
                        ReprocessingRecipeCache::isInputChemical, listener);
                builder.addTank(inputTank);
            }
            case GRINDING -> {
                // 研磨系列只使用物品和能量，不注册任何化学品罐。
            }
            case ADSORPTION -> {
                long adsorptionCapacity = extractingTier().tankCapacity(com.mppl.MPPLConfig.ADSORPTION_FACTORY_TANK_CAPACITY.get());
                int threads = Math.max(1, extractingTier().processes());
                this.outputTanks = new IChemicalTank[threads];
                for (int i = 0; i < threads; i++) {
                    outputTanks[i] = BasicChemicalTank.output(adsorptionCapacity, listener);
                    builder.addTank(outputTanks[i]);
                }
            }
        }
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

        int count = Math.max(1, extractingTier().processes());
        boolean factory = count > 1;
        this.itemInputs = new InputInventorySlot[count];
        boolean hasOutputs = factorySeries() != FactorySeries.TOKAMAK && factorySeries() != FactorySeries.ADSORPTION;
        this.itemOutputs = hasOutputs ? new mekanism.api.inventory.IInventorySlot[count] : null;
        this.progresses = new int[count];
        if (factorySeries() == FactorySeries.LEACHING) {
            // 18 台浸出机器：液体容器槽放在右侧页签区域，紧贴但不超过 GUI 宽度。
            // 输入/输出槽的 y 相对玩家物品栏顶部，与 Mekanism 化学清洗机一致。
            int fluidX = guiWidthFor(count) + 4;
            int playerTop = playerInventoryTop(count, factorySeries());
            this.fluidSlot = FluidInventorySlot.fill(fluidTank, listener, fluidX, playerTop - 13);
            this.fluidOutputSlot = OutputInventorySlot.at(listener, fluidX, playerTop + 18);
            this.fluidSlot.setSlotType(ContainerSlotType.INPUT);
        }

        // 输入槽内容变化 → 下一 tick 重新平分（自动平分关闭时该标记无害）。
        // 吸附工厂只平分液体输入罐，吸附剂槽保持各线程各自的配置，不参与平分。
        IContentsListener inputListener = () -> {
            listener.onContentsChanged();
            if (factorySeries() != FactorySeries.ADSORPTION) {
                sortingNeeded = true;
            }
        };

        if (factory) {
            // Adsorption catalysts are not consumed. Each catalyst slot is 64 × 4 = 256 items,
            // enough for one thread to reach the full 256x STACK parallelism per tick.
            int capacityMultiplier = factorySeries() == FactorySeries.ADSORPTION
                    ? 4 : extractingTier().slotCapacityMultiplier();
            // 工厂：能量槽左上角，列从 FACTORY_FIRST_X 开始按 19 间距排开
            this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener,
                    FACTORY_ENERGY_X, FACTORY_ENERGY_Y);
            java.util.function.Predicate<ItemStack> validator = switch (factorySeries()) {
                case STELLARATOR -> item -> ProcessingRecipeCache.isInputItem(MPPLRegistration.CRACKING_TYPE.get(), item);
                case TOKAMAK -> item -> ProcessingRecipeCache.isInputItem(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), item);
                case REPROCESSING -> ReprocessingRecipeCache::isInputItem;
                case GRINDING -> GrindingRecipeCache::isMainInput;
                case ADSORPTION -> com.mppl.recipe.AdsorptionRecipeCache::isInputItem;
                default -> ExtractingRecipeCache::isInputItem;
            };
            int catalystY = factorySeries() == FactorySeries.ADSORPTION
                    ? FACTORY_ADSORPTION_CATALYST_Y : FACTORY_INPUT_Y;
            for (int i = 0; i < count; i++) {
                int x = factoryStartX(count) + i * factorySpacing(count);
                this.itemInputs[i] = CapacityInputSlot.at(capacityMultiplier, validator, inputListener, x, catalystY);
                if (hasOutputs) {
                    this.itemOutputs[i] = CapacityOutputSlot.at(capacityMultiplier, listener, x, FACTORY_OUTPUT_Y);
                }
            }
            if (factorySeries() == FactorySeries.STELLARATOR) {
                this.extraSlot = ChemicalInventorySlot.fill(inputTank, listener, FACTORY_EXTRA_X, FACTORY_EXTRA_Y);
            }
            if (factorySeries() == FactorySeries.GRINDING) {
                this.grindingExtraSlot = CapacityInputSlot.at(capacityMultiplier,
                        GrindingRecipeCache::isExtraInput, inputListener, FACTORY_EXTRA_X, FACTORY_EXTRA_Y);
            }
        } else {
            if (factorySeries() == FactorySeries.GRINDING) {
                // 单体研磨机排版照 Mek 融合机：能量槽 (39,35)、主输入 (64,17)、
                // 额外砂叶粉输入 (64,53)、输出 (116,35)。
                this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener,
                        39, 35);
                this.itemInputs[0] = InputInventorySlot.at(GrindingRecipeCache::isMainInput,
                        inputListener, 64, 17);
                this.itemOutputs[0] = OutputInventorySlot.at(listener, 116, 35);
                this.grindingExtraSlot = InputInventorySlot.at(GrindingRecipeCache::isExtraInput,
                        listener, 64, 53);
            } else {
                // 单体机器：能量槽左上角 → 输入槽 → 箭头 → 输出槽
                this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener,
                        SINGLE_ENERGY_X, SINGLE_ENERGY_Y);
                this.itemInputs[0] = InputInventorySlot.at(item -> ExtractingRecipeCache.isInputItem(item),
                        inputListener, SINGLE_INPUT_X, SINGLE_SLOT_Y);
                this.itemOutputs[0] = OutputInventorySlot.at(listener, SINGLE_OUTPUT_X, SINGLE_SLOT_Y);
            }
        }

        builder.addSlot(energySlot);
        if (fluidSlot != null) {
            builder.addSlot(fluidSlot);
        }
        if (fluidOutputSlot != null) {
            builder.addSlot(fluidOutputSlot);
        }
        for (int i = 0; i < count; i++) {
            builder.addSlot(itemInputs[i]);
            if (itemOutputs != null) {
                builder.addSlot(itemOutputs[i]);
            }
        }
        if (extraSlot != null) {
            builder.addSlot(extraSlot);
        }
        if (grindingExtraSlot != null) {
            builder.addSlot(grindingExtraSlot);
        }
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

        // 红石充能由 Mekanism 原生 EnergyInventorySlot#fillContainerOrConvert 处理
        // （data/mekanism/recipe/energy_conversion: 红石粉 10000 FE、红石块 90000 FE）
        energySlot.fillContainerOrConvert();
        if (extraSlot != null) {
            extraSlot.fillTankOrConvert();
        }
        if (fluidSlot != null && fluidOutputSlot != null) {
            fluidSlot.fillTank(fluidOutputSlot);
        }

        boolean anyWorked = false;
        workReadyNoPower = false;
        if (sorting && sortingNeeded) {
            boolean fluidSort = factorySeries() == FactorySeries.ADSORPTION;
            boolean canSort = fluidSort
                    ? fluidTanks != null && fluidTanks.length > 1
                    : itemInputs.length > 1;
            if (canSort) {
                sortingNeeded = false;
                if (fluidSort) {
                    sortFluidTanks();
                } else {
                    sortInventory();
                }
            }
        }
        for (int i = 0; i < itemInputs.length; i++) {
            if (processSlot(i)) {
                anyWorked = true;
            }
        }
        return anyWorked;
    }

    /** 自动平分开关（GUI 侧栏页签 / 计算机接口共用） */
    public boolean isSorting() {
        return sorting;
    }

    public void toggleSorting() {
        setSorting(!sorting);
    }

    /** 直接设定自动平分状态（GUI 页签、自检、未来的计算机接口共用） */
    public void setSorting(boolean enabled) {
        sorting = enabled;
        sortingNeeded = enabled;
        setChanged();
    }

    /** 测试与调试用：强制在下一 tick 重新平分 */
    public void markSortingNeeded() {
        sortingNeeded = true;
    }

    /**
     * 把各输入列里的物品按种类归并后均匀回填：
     * 单种物品时就是「总数 / 列数」平分（余数从第一列开始各 +1），
     * 多种物品时先按列区间分组再组内平分。全程不丢物品。
     */
    /**
     * 吸附工厂的「自动平分」：把同一种液体的总量平均分到各输入罐。
     * 只做精确重排，不改变总量；混有多种液体时保持原样，避免破坏每列“催化剂—液体”的对应关系。
     */
    private void sortFluidTanks() {
        int columns = fluidTanks == null ? 0 : fluidTanks.length;
        if (columns <= 1) {
            return;
        }
        List<FluidStack> prototypes = new ArrayList<>();
        List<Long> totals = new ArrayList<>();
        for (BasicFluidTank tank : fluidTanks) {
            if (tank == null) {
                return;
            }
            FluidStack stack = tank.getFluid();
            if (stack.isEmpty()) {
                continue;
            }
            int group = -1;
            for (int i = 0; i < prototypes.size(); i++) {
                if (FluidStack.isSameFluidSameComponents(prototypes.get(i), stack)) {
                    group = i;
                    break;
                }
            }
            if (group < 0) {
                prototypes.add(stack.copyWithAmount(1));
                totals.add((long) stack.getAmount());
            } else {
                totals.set(group, totals.get(group) + stack.getAmount());
            }
        }
        int typeCount = prototypes.size();
        if (typeCount != 1) {
            return;
        }
        FluidStack[] targets = new FluidStack[columns];
        Arrays.fill(targets, FluidStack.EMPTY);
        for (int t = 0; t < typeCount; t++) {
            FluidStack prototype = prototypes.get(t);
            long remaining = totals.get(t);
            int start = t * columns / typeCount;
            int end = (t + 1) * columns / typeCount;
            int groupSize = end - start;
            if (groupSize <= 0) {
                return;
            }
            long groupCapacity = 0L;
            for (int i = start; i < end; i++) {
                groupCapacity += fluidTanks[i].getCapacity();
            }
            if (remaining > groupCapacity) {
                return;
            }
            long base = remaining / groupSize;
            int extra = (int) (remaining % groupSize);
            for (int i = 0; i < groupSize; i++) {
                long amount = base + (i < extra ? 1L : 0L);
                if (amount > fluidTanks[start + i].getCapacity()) {
                    return;
                }
                targets[start + i] = amount <= 0L ? FluidStack.EMPTY
                        : prototype.copyWithAmount((int) amount);
            }
        }
        for (int i = 0; i < columns; i++) {
            if (!FluidStack.matches(fluidTanks[i].getFluid(), targets[i])) {
                fluidTanks[i].setStack(targets[i]);
            }
        }
    }

    private void sortInventory() {
        int columns = itemInputs.length;
        // Group by item + components so stacks with different NBT never overwrite each other.
        List<ItemStack> prototypes = new ArrayList<>();
        List<Integer> totals = new ArrayList<>();
        for (InputInventorySlot slot : itemInputs) {
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                continue;
            }
            int group = -1;
            for (int i = 0; i < prototypes.size(); i++) {
                if (ItemStack.isSameItemSameComponents(prototypes.get(i), stack)) {
                    group = i;
                    break;
                }
            }
            if (group < 0) {
                prototypes.add(stack.copyWithCount(1));
                totals.add(stack.getCount());
            } else {
                totals.set(group, totals.get(group) + stack.getCount());
            }
        }
        int typeCount = prototypes.size();
        if (typeCount == 0) {
            return;
        }
        // Each type needs its own column range; if there are more types than columns, leave as-is.
        if (typeCount > columns) {
            return;
        }

        ItemStack[] targets = new ItemStack[columns];
        Arrays.fill(targets, ItemStack.EMPTY);
        for (int t = 0; t < typeCount; t++) {
            ItemStack prototype = prototypes.get(t);
            int remaining = totals.get(t);
            int start = t * columns / typeCount;
            int end = (t + 1) * columns / typeCount;
            if (end <= start) {
                return;
            }
            int groupSize = end - start;
            int totalCapacity = 0;
            for (int i = start; i < end; i++) {
                totalCapacity += capacity(itemInputs[i], prototype);
            }
            // If this group cannot fit, skip sorting entirely: keeping the current layout is
            // always better than dropping items.
            if (remaining > totalCapacity) {
                return;
            }
            // Recipes such as 3 raw ore -> 2x output need their input stack kept together.
            // Never split a bulk ingredient below its per-operation amount.
            int batchSize = sortBatchSize(prototype);
            int fullBatches = remaining / batchSize;
            int remainder = remaining % batchSize;
            int baseBatches = fullBatches / groupSize;
            int extraBatches = fullBatches % groupSize;
            int[] counts = new int[groupSize];
            for (int i = 0; i < groupSize; i++) {
                counts[i] = (baseBatches + (i < extraBatches ? 1 : 0)) * batchSize;
            }
            if (remainder > 0) {
                // Keep the leftovers with a slot that has room; they wait for the next input.
                boolean placed = false;
                for (int i = groupSize - 1; i >= 0; i--) {
                    if (counts[i] + remainder <= capacity(itemInputs[start + i], prototype)) {
                        counts[i] += remainder;
                        placed = true;
                        break;
                    }
                }
                if (!placed) {
                    return;
                }
            }
            for (int i = 0; i < groupSize; i++) {
                int want = counts[i];
                if (want <= 0) {
                    continue;
                }
                if (want > capacity(itemInputs[start + i], prototype)) {
                    return;
                }
                ItemStack target = prototype.copyWithCount(want);
                // Guard against silent truncation above the vanilla stack limit.
                if (target.getCount() != want) {
                    return;
                }
                targets[start + i] = target;
            }
        }

        for (int i = 0; i < columns; i++) {
            if (!ItemStack.matches(itemInputs[i].getStack(), targets[i])) {
                itemInputs[i].setStack(targets[i]);
            }
        }
    }

    private static int capacity(InputInventorySlot slot, ItemStack stack) {
        // Capacity slots can exceed the vanilla stack limit (e.g. 4096). Use the slot's own
        // limit; clamping back to stack.getMaxStackSize() forced thousands of items into a
        // single slot past its capacity during auto-sort, which silently discarded the excess.
        return Math.max(1, slot.getLimit(stack));
    }

    /**
     * Auto-sort must keep enough items together for recipes that consume more than one input
     * (e.g. 3 raw ore per operation). Use the largest needed amount among matching recipes.
     */
    private int sortBatchSize(ItemStack stack) {
        long max = 1L;
        switch (factorySeries()) {
            case LEACHING -> {
                for (ExtractingRecipe recipe : ExtractingRecipeCache.all()) {
                    if (recipe.itemInput().testType(stack)) {
                        max = Math.max(max, recipe.itemInput().getNeededAmount(stack));
                    }
                }
            }
            case STELLARATOR -> {
                for (ProcessingRecipe recipe : ProcessingRecipeCache.all(MPPLRegistration.CRACKING_TYPE.get())) {
                    if (recipe.itemInput().testType(stack)) {
                        max = Math.max(max, recipe.itemInput().getNeededAmount(stack));
                    }
                }
            }
            case TOKAMAK -> {
                for (ProcessingRecipe recipe : ProcessingRecipeCache.all(MPPLRegistration.PLASMA_IONIZING_TYPE.get())) {
                    if (recipe.itemInput().testType(stack)) {
                        max = Math.max(max, recipe.itemInput().getNeededAmount(stack));
                    }
                }
            }
            case REPROCESSING -> {
                for (var recipe : ReprocessingRecipeCache.all()) {
                    try {
                        if (recipe.getItemInput().testType(stack)) {
                            max = Math.max(max, recipe.getItemInput().getNeededAmount(stack));
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            case GRINDING -> {
                for (GrindingRecipe recipe : GrindingRecipeCache.all()) {
                    if (recipe.mainInput().testType(stack)) {
                        max = Math.max(max, recipe.mainInput().getNeededAmount(stack));
                    }
                }
            }
            case ADSORPTION -> {
                for (var recipe : com.mppl.recipe.AdsorptionRecipeCache.all()) {
                    if (recipe.getItemInput().testType(stack)) {
                        max = Math.max(max, recipe.getItemInput().getNeededAmount(stack));
                    }
                }
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, max));
    }

    /** 处理第 i 个并行列 */
    private boolean processSlot(int i) {
        return switch (factorySeries()) {
            case LEACHING -> processExtracting(i);
            case STELLARATOR -> processStellarator(i);
            case TOKAMAK -> processTokamak(i);
            case REPROCESSING -> processReprocessing(i);
            case GRINDING -> processGrinding(i);
            case ADSORPTION -> processAdsorption(i);
        };
    }

    /** 当前可用能量可支持多少次并行操作（只计算，不扣能）。 */
    private int capByEnergy(int operations) {
        if (operations <= 0 || creativeMode()) {
            return operations;
        }
        long usage = energyContainer.getEnergyPerTick();
        if (usage <= 0) {
            return operations;
        }
        long byEnergy = energyContainer.getEnergy() / usage;
        if (byEnergy <= 0) {
            return 0;
        }
        return (int) Math.min(operations, byEnergy);
    }

    /** 为本次 tick 选定并行操作数并扣除对应能量；返回 0 表示无法启动/继续。 */
    private int beginOperations(int column, int resourceLimitedOps) {
        int operations = capByEnergy(resourceLimitedOps);
        if (operations <= 0) {
            // There is a valid recipe/input and enough resources, but not enough energy for
            // even one operation. This is the only case where the GUI should show low power.
            if (resourceLimitedOps > 0 && !creativeMode() && energyContainer.getEnergyPerTick() > 0L) {
                workReadyNoPower = true;
            }
            progresses[column] = 0;
            return 0;
        }
        if (!creativeMode()) {
            long usage = energyContainer.getEnergyPerTick();
            if (usage > 0) {
                long cost;
                try {
                    cost = Math.multiplyExact(usage, (long) operations);
                } catch (ArithmeticException overflow) {
                    progresses[column] = 0;
                    return 0;
                }
                if (energyContainer.extract(cost, Action.EXECUTE, AutomationType.INTERNAL) < cost) {
                    progresses[column] = 0;
                    return 0;
                }
                clientEnergyUsed += cost;
            }
        }
        return operations;
    }

    private static int limitBy(int max, long available, long needed) {
        if (max <= 0 || needed <= 0) {
            return 0;
        }
        return (int) Math.min(max, available / needed);
    }

    /** 物品输出槽还能容纳多少次本配方输出。 */
    private static int itemOutputCapacity(IInventorySlot slot, ItemStack output, int requested) {
        if (slot == null || output.isEmpty() || output.getCount() <= 0 || requested <= 0) {
            return 0;
        }
        ItemStack single = output.copyWithCount(1);
        ItemStack current = slot.getStack();
        if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, single)) {
            return 0;
        }
        int limit = slot.getLimit(single);
        int free = limit - (current.isEmpty() ? 0 : current.getCount());
        if (free <= 0) {
            return 0;
        }
        return Math.min(requested, free / output.getCount());
    }

    /** 化学品输出罐还能容纳多少次本配方输出。 */
    private static int chemicalOutputCapacity(IChemicalTank tank, ChemicalStack output, int requested) {
        if (tank == null || output.isEmpty() || output.getAmount() <= 0 || requested <= 0) {
            return 0;
        }
        ChemicalStack current = tank.getStack();
        if (!current.isEmpty() && current.getChemical() != output.getChemical()) {
            return 0;
        }
        long free = tank.getNeeded();
        if (free <= 0) {
            return 0;
        }
        return (int) Math.min(requested, free / output.getAmount());
    }

    private boolean processExtracting(int i) {
        FluidStack fluid = fluidTank.getFluid();
        ChemicalStack chemical = inputTank.getStack();
        ItemStack input = itemInputs[i].getStack();
        ExtractingRecipe recipe = ExtractingRecipeCache.find(fluid, chemical, input);
        if (recipe == null) {
            progresses[i] = 0;
            return false;
        }

        long neededFluid = recipe.fluidInput().getNeededAmount(fluid);
        long neededChemical = MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.chemicalInput().getNeededAmount(chemical));
        long neededItems = recipe.itemInput().getNeededAmount(input);
        if (neededFluid <= 0 || neededChemical <= 0 || neededItems <= 0) {
            progresses[i] = 0;
            return false;
        }
        ItemStack output = recipe.output();
        if (output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        operations = limitBy(operations, input.getCount(), neededItems);
        operations = limitBy(operations, chemical.getAmount(), neededChemical);
        operations = limitBy(operations, fluid.getAmount(), neededFluid);
        operations = itemOutputCapacity(itemOutputs[i], output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            fluidTank.shrinkStack((int) (neededFluid * operations), Action.EXECUTE);
            inputTank.extract(neededChemical * operations, Action.EXECUTE, AutomationType.INTERNAL);
            itemInputs[i].shrinkStack((int) (neededItems * operations), Action.EXECUTE);
            itemOutputs[i].insertItem(output.copyWithCount(output.getCount() * operations),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    private boolean processStellarator(int i) {
        ItemStack input = itemInputs[i].getStack();
        ChemicalStack chemical = inputTank.getStack();
        ProcessingRecipe recipe = ProcessingRecipeCache.find(MPPLRegistration.CRACKING_TYPE.get(), chemical, input);
        if (recipe == null || recipe.itemOutput().isEmpty() || recipe.chemicalInput().isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        long neededChemical = MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.chemicalInput().get().getNeededAmount(chemical));
        long neededItems = recipe.itemInput().getNeededAmount(input);
        ItemStack output = recipe.itemOutput().get();
        if (neededChemical <= 0 || neededItems <= 0 || output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        operations = limitBy(operations, input.getCount(), neededItems);
        operations = limitBy(operations, chemical.getAmount(), neededChemical);
        operations = itemOutputCapacity(itemOutputs[i], output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            inputTank.extract(neededChemical * operations, Action.EXECUTE, AutomationType.INTERNAL);
            itemInputs[i].shrinkStack((int) (neededItems * operations), Action.EXECUTE);
            itemOutputs[i].insertItem(output.copyWithCount(output.getCount() * operations),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    private boolean processTokamak(int i) {
        ItemStack input = itemInputs[i].getStack();
        ChemicalStack chemical = inputTank.getStack();
        ProcessingRecipe recipe = ProcessingRecipeCache.find(MPPLRegistration.PLASMA_IONIZING_TYPE.get(), chemical, input);
        if (recipe == null || recipe.chemicalOutput().isEmpty() || recipe.chemicalInput().isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        long neededChemical = MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.chemicalInput().get().getNeededAmount(chemical));
        long neededItems = recipe.itemInput().getNeededAmount(input);
        ChemicalStack output = recipe.chemicalOutput().get();
        IChemicalTank outputTank = outputTanks == null || i >= outputTanks.length ? null : outputTanks[i];
        if (outputTank == null || neededChemical <= 0 || neededItems <= 0 || output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        operations = limitBy(operations, input.getCount(), neededItems);
        operations = limitBy(operations, chemical.getAmount(), neededChemical);
        operations = chemicalOutputCapacity(outputTank, output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            inputTank.extract(neededChemical * operations, Action.EXECUTE, AutomationType.INTERNAL);
            itemInputs[i].shrinkStack((int) (neededItems * operations), Action.EXECUTE);
            outputTank.insert(output.copyWithAmount(output.getAmount() * operations),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    /**
     * 研磨处理：主输入槽 + 共享砂叶粉槽 → 输出槽；每操作消耗 1 矿粉 + 1 砂叶粉，
     * 产出 {@code grindingMultiplier} 份致密粉。共享砂叶粉槽在完成时按实际剩余数量封顶，
     * 多列同 tick 完成时也不会超量消耗。
     */
    private boolean processGrinding(int i) {
        if (grindingExtraSlot == null || itemOutputs == null || i < 0 || i >= itemInputs.length
                || i >= itemOutputs.length) {
            return false;
        }
        double multiplier = com.mppl.MPPLConfig.grindingRatio();
        if (multiplier <= 0.0) {
            progresses[i] = 0;
            return false;
        }
        ItemStack input = itemInputs[i].getStack();
        ItemStack extra = grindingExtraSlot.getStack();
        boolean eternalCatalyst = GrindingRecipeCache.isEternalCatalyst(extra);
        GrindingRecipe recipe = GrindingRecipeCache.find(input, extra);
        if (recipe == null) {
            progresses[i] = 0;
            return false;
        }
        long neededMain = recipe.mainInput().getNeededAmount(input);
        long neededExtra = recipe.extraInput().getNeededAmount(extra);
        if (neededMain <= 0 || neededExtra <= 0) {
            progresses[i] = 0;
            return false;
        }
        ItemStack baseOutput = recipe.baseOutput();
        if (baseOutput.isEmpty() || baseOutput.getCount() <= 0) {
            progresses[i] = 0;
            return false;
        }
        long perOperation = Math.min(Integer.MAX_VALUE, baseOutput.getCount() * (long) multiplier);
        ItemStack output = baseOutput.copyWithCount((int) perOperation);
        if (output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        operations = limitBy(operations, input.getCount(), neededMain);
        if (!eternalCatalyst) {
            operations = limitBy(operations, extra.getCount(), neededExtra);
        }
        operations = itemOutputCapacity(itemOutputs[i], output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            // 共享砂叶粉槽可能被同一 tick 的其他列先消耗，完成时按真实剩余量封顶。
            int actual = operations;
            if (!eternalCatalyst) {
                actual = limitBy(actual, extra.getCount(), neededExtra);
            }
            actual = limitBy(actual, input.getCount(), neededMain);
            actual = itemOutputCapacity(itemOutputs[i], output, actual);
            if (actual <= 0) {
                return false;
            }
            if (!eternalCatalyst) {
                grindingExtraSlot.shrinkStack((int) (neededExtra * actual), Action.EXECUTE);
            }
            itemInputs[i].shrinkStack((int) (neededMain * actual), Action.EXECUTE);
            itemOutputs[i].insertItem(output.copyWithCount((int) perOperation * actual),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    private boolean processReprocessing(int i) {
        ItemStack input = itemInputs[i].getStack();
        ChemicalStack chemical = inputTank.getStack();
        fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe recipe =
                ReprocessingRecipeCache.find(chemical, input);
        if (recipe == null) {
            progresses[i] = 0;
            return false;
        }
        long neededItems = recipe.getItemInput().getNeededAmount(input);
        long neededChemical = MPPLUpgradeHelper.chemicalUsagePerOperation(this,
                recipe.getChemicalInput().getNeededAmount(chemical));
        if (neededItems <= 0 || neededChemical <= 0) {
            progresses[i] = 0;
            return false;
        }
        ItemStack output = recipe.getOutput(input, chemical).copy();
        if (output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        operations = limitBy(operations, input.getCount(), neededItems);
        operations = limitBy(operations, chemical.getAmount(), neededChemical);
        operations = itemOutputCapacity(itemOutputs[i], output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            inputTank.extract(neededChemical * operations, Action.EXECUTE, AutomationType.INTERNAL);
            itemInputs[i].shrinkStack((int) (neededItems * operations), Action.EXECUTE);
            itemOutputs[i].insertItem(output.copyWithCount(output.getCount() * operations),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    /**
     * Adsorption column. Each thread/column owns its catalyst slot, fluid input tank and chemical
     * output tank; no column reads another column's catalyst or fluid. The catalyst is not
     * consumed, but its stack size caps this thread's operations per tick (each slot holds 256,
     * matching the full STACK parallelism).
     */
    private boolean processAdsorption(int i) {
        if (fluidTanks == null || outputTanks == null
                || i < 0 || i >= fluidTanks.length || i >= outputTanks.length) {
            return false;
        }
        BasicFluidTank fluidTank = fluidTanks[i];
        IChemicalTank outputTank = outputTanks[i];
        if (fluidTank == null || outputTank == null) {
            return false;
        }
        FluidStack fluid = fluidTank.getFluid();
        ItemStack catalyst = itemInputs[i].getStack();
        fixdol.mekanismelements.api.recipes.AdsorptionRecipe recipe =
                com.mppl.recipe.AdsorptionRecipeCache.find(fluid, catalyst);
        if (recipe == null) {
            progresses[i] = 0;
            return false;
        }
        long neededFluid = recipe.getFluidInput().getNeededAmount(fluid);
        long neededItems = recipe.getItemInput().getNeededAmount(catalyst);
        if (neededFluid <= 0 || neededItems <= 0 || catalyst.getCount() < neededItems) {
            progresses[i] = 0;
            return false;
        }
        ChemicalStack output = recipe.getOutput(catalyst, fluid);
        if (output.isEmpty()) {
            progresses[i] = 0;
            return false;
        }
        int operations = operationsPerTick();
        // Each column may only use the catalyst sitting in its own item slot. The catalyst is not
        // consumed, but the count still caps how many parallel operations this thread can run.
        operations = limitBy(operations, catalyst.getCount(), neededItems);
        operations = limitBy(operations, fluid.getAmount(), neededFluid);
        operations = chemicalOutputCapacity(outputTank, output, operations);
        operations = beginOperations(i, operations);
        if (operations <= 0) {
            return false;
        }

        // MekanismElements' adsorption recipe input is a per-tick amount: the 50 mB/t
        // seawater recipe on the 20-tick separator consumes 1000 mB per completed operation,
        // and JEI shows that total. Consume fluid for every operation on each tick, not once
        // at completion, so this factory has the same resource semantics as the reference.
        int fluidToConsume = (int) Math.min(Integer.MAX_VALUE, neededFluid * operations);
        if (fluidToConsume <= 0) {
            return false;
        }
        fluidTank.shrinkStack(fluidToConsume, Action.EXECUTE);

        progresses[i] += 1;
        if (progresses[i] >= getTicksRequired()) {
            progresses[i] = 0;
            // The output tank belongs to this thread. Re-check anyway so external insertion
            // cannot overfill it; this no longer needs cross-column reservation.
            int actual = operations;
            actual = chemicalOutputCapacity(outputTank, output, actual);
            if (actual <= 0) {
                return false;
            }
            outputTank.insert(output.copyWithAmount(output.getAmount() * actual),
                    Action.EXECUTE, AutomationType.INTERNAL);
        }
        return true;
    }

    /** Dump 按钮：清空液体与化学品储罐 */
    @Override
    public void dump() {
        if (fluidTanks != null) {
            for (BasicFluidTank tank : fluidTanks) {
                if (tank != null) {
                    tank.setEmpty();
                }
            }
        } else if (fluidTank != null) {
            fluidTank.setEmpty();
        }
        if (inputTank != null) {
            inputTank.setEmpty();
        }
        if (outputTanks != null) {
            for (IChemicalTank tank : outputTanks) {
                if (tank != null) {
                    tank.setEmpty();
                }
            }
        }
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        // 每列独立同步
        for (int i = 0; i < progresses.length; i++) {
            final int index = i;
            container.track(SyncableInt.create(() -> this.progresses[index], value -> this.progresses[index] = value));
        }
        // 自动平分开关同步（GUI 页签显示 On/Off）
        container.track(SyncableBoolean.create(this::isSorting, value -> this.sorting = value));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableBoolean.create(this::isEnergyShortForWarning, value -> workReadyNoPower = value));
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(NBT_SORTING, sorting);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.sorting = tag.getBoolean(NBT_SORTING);
        this.sortingNeeded = this.sorting;
    }

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    /** True only when a column has work to do but the buffer cannot pay for one operation. */
    public boolean isEnergyShortForWarning() {
        return workReadyNoPower;
    }

    public MachineEnergyContainer<TileEntityLeachingFactory> getEnergyContainer() {
        return energyContainer;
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
        List<IInventorySlot> inputs = new ArrayList<>(HostLists.nonNull(getItemInputs()));
        // 研磨配方的砂叶粉槽也是实际物品输入，需暴露给 ME SPI / 公共 API。
        if (factorySeries() == FactorySeries.GRINDING && grindingExtraSlot != null) {
            inputs.add(grindingExtraSlot);
        }
        return inputs;
    }

    @Override
    public List<IInventorySlot> itemOutputs() {
        return HostLists.nonNull(getItemOutputs());
    }

    @Override
    public List<IExtendedFluidTank> fluidInputs() {
        if (fluidTanks != null) {
            return new ArrayList<IExtendedFluidTank>(Arrays.asList(fluidTanks));
        }
        return fluidTank == null ? List.of() : List.of(fluidTank);
    }

    @Override
    public List<IChemicalTank> chemicalInputs() {
        return inputTank == null ? List.of() : List.of(inputTank);
    }

    @Override
    public List<IChemicalTank> chemicalOutputs() {
        return HostLists.nonNull(outputTanks);
    }

    @Override
    public List<IInventorySlot> manualOnlyItemSlots() {
        if (factorySeries() == FactorySeries.STELLARATOR && extraSlot != null) {
            return List.of(extraSlot);
        }
        return List.of();
    }

    @Override
    public IEnergyContainer energyContainer() {
        return energyContainer;
    }

    @Override
    public boolean groupParallelItemInputs() {
        return processes() > 1;
    }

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

    /** 把配置的所有面默认设为输入（Mek 默认是“无”） */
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
