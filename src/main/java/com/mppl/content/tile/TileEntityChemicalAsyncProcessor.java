package com.mppl.content.tile;

import com.mppl.MPPLCommonEvents;
import com.mppl.MPPLConfig;
import com.mppl.MPPLMod;
import com.mppl.recipe.async.AsyncPlan;
import com.mppl.recipe.async.AsyncPlanCache;
import com.mppl.recipe.async.AsyncProcessingConstants;
import com.mppl.recipe.async.AsyncStep;
import com.mppl.recipe.async.AsyncVariant;
import com.mppl.recipe.async.ChemicalAsyncTickBudget;
import com.mppl.recipe.async.ChemicalLeafGroup;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.MekanismAPI;
import mekanism.api.RelativeSide;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.container.sync.chemical.SyncableChemicalStack;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 化学品异步处理工厂（1.2.0 固定 worker 最小配平产线）。
 *
 * <p>10 个输入罐 + 10 个内部中间体罐 + 1 个输出罐。选定目标是“目标 + 停点组”的
 * {@link AsyncVariant}；实际执行时从该变体的子方案中选一个，把最小整数配平批展开为固定
 * worker：每个最小配平操作固定一个 worker（王水完整展开为 51 个）。worker 容量由
 * {@code chemicalAsyncWorkerCapacity} 控制（默认 64），中间罐数量上限 10。</p>
 */
public class TileEntityChemicalAsyncProcessor extends TileEntityConfigurableMachine implements IHasDumpButton {

    /** 输入罐数量（GUI/自检用别名）。 */
    public static final int INPUT_TANKS = AsyncProcessingConstants.INPUT_TANKS;
    /** 内部中间体罐数量。 */
    public static final int INTERMEDIATE_TANKS = AsyncProcessingConstants.INTERMEDIATE_TANKS;
    /** 默认 worker 容量；实际容量由配置 chemicalAsyncWorkerCapacity 决定，当前最高 1024。 */
    public static final int WORKER_COUNT = AsyncProcessingConstants.VIRTUAL_PROCESSES;
    /** worker 数组的最大容量，实际启用数量受配置和配方最小配平限制。 */
    public static final int MAX_WORKER_CAPACITY = 1024;
    /** 界面高度与玩家物品栏起点；容器和 GUI 共用。 */
    public static final int GUI_WIDTH = 176;
    public static final int GUI_HEIGHT = 186;
    public static final int PLAYER_INVENTORY_TOP = 104;

    public static final int WORKER_STATE_IDLE = 0;
    public static final int WORKER_STATE_RUNNING = 1;
    public static final int WORKER_STATE_WAITING = 2;

    private static final String NBT_TARGET = "AsyncTarget";
    private static final String NBT_VARIANT = "AsyncVariant";
    private static final String NBT_ACTIVE_PLAN = "AsyncActivePlan";
    private static final String NBT_REMAINING = "AsyncRemaining";
    private static final String NBT_WORKER_NODES = "AsyncWorkerNodes";
    private static final String NBT_WORKER_PROGRESS = "AsyncWorkerProgress";
    private static final String NBT_INTERMEDIATE_PREFIX = "AsyncIntermediateTank";
    private static final String NBT_BATCH_COPIES = "AsyncBatchCopies";
    /**
     * 与 MekMM 大型化学灌注器在 useless_mod 环境中 16 次速度升级的倍率一致：
     * 4 × 16 × 2^16 = 4194304。它仍作为单个 worker 的操作速度上限与批量份数上限；
     * 单 tick 实际完成的操作数改由配置预算控制（chemicalAsyncMaxOperationsPerTick /
     * chemicalAsyncServerMaxOperationsPerTick）。
     */
    protected static final int MAX_SPEED_FACTOR = 4_194_304;
    private static final int MAX_BATCH_COPIES = MAX_SPEED_FACTOR;

    private IChemicalTank[] inputTanks;
    /** 内部中间体罐：不进入 capability holder，外部管道看不到。 */
    private IChemicalTank[] intermediateTanks;
    private IChemicalTank outputTank;
    private MachineEnergyContainer<TileEntityChemicalAsyncProcessor> energyContainer;
    private EnergyInventorySlot energySlot;
    /** 1.2.0：左下角额外槽，放置 Mekanism 化学品储罐并自动抽取到当前变体匹配的输入罐。 */
    private InputInventorySlot chemicalTankSlot;

    private Chemical targetChemical;
    /** 仅在服务端使用的已选停点变体 ID。 */
    private String selectedVariantId;
    /** 正在运行的一批对应的具体子方案；null 表示没有运行中的批次。 */
    private String activePlanId;
    private long[] remainingOperations;

    private int[] workerNodes;
    private double[] workerProgress;
    /** 当前最小配平产线实际启用的 worker 数（界面只显示这个数量）。 */
    private int activeWorkerCount;
    /** 客户端同步的启用 worker 数。 */
    private int syncedWorkerCount;
    private long[] intermediateReserved;
    private long targetReserved;
    /** 当前作业合并的基准批次数；客户端通过容器同步用于进程面板显示。 */
    private long batchCopies = 1L;
    /** 上一 tick 实际抽取的能量，供能量页签显示。 */
    private long clientEnergyUsed;
    /** 最近一次启动的作业实际批数；用于自检记录（作业结束后仍保留）。 */
    private long lastBatchCopies = 1L;

    /** 上一次看到的重载代数；初始为 -1，首个 tick 只记录不切换。 */
    private long lastSeenReloadGeneration = -1;

    /** 客户端用于从缓存解析当前变体的索引（随容器同步）。 */
    private int syncedVariantIndex = -1;
    private int[] syncedWorkerState;
    private int[] syncedWorkerProgress;
    private Chemical[] syncedWorkerOutput;
    /** 本 tick 是否因单机预算被限流（仅服务端计算）。 */
    private boolean throttledByMachineBudget;
    /** 本 tick 是否因服务器总预算被限流（仅服务端计算）。 */
    private boolean throttledByServerBudget;
    /** 客户端同步的限流标志：bit0 单机预算，bit1 服务器预算。 */
    private int syncedThrottleFlags;
    /** 预算不足以让每个活跃 worker 都完成至少一次时，轮转领取预算的起点。 */
    private int workerRotation;
    /** 热路径复用的单 worker 预算盒，避免每个 tick 为每个 worker 分配 int[1]。 */
    private final int[] workerBudgetScratch = new int[1];

    public TileEntityChemicalAsyncProcessor(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityChemicalAsyncProcessor(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);

        this.workerNodes = new int[MAX_WORKER_CAPACITY];
        this.workerProgress = new double[MAX_WORKER_CAPACITY];
        this.intermediateReserved = new long[INTERMEDIATE_TANKS];
        this.syncedWorkerState = new int[MAX_WORKER_CAPACITY];
        this.syncedWorkerProgress = new int[MAX_WORKER_CAPACITY];
        this.syncedWorkerOutput = new Chemical[MAX_WORKER_CAPACITY];
        this.activeWorkerCount = 0;
        this.syncedWorkerCount = 0;
        Arrays.fill(workerNodes, -1);

        this.ejectorComponent = new TileComponentEjector(this);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank == outputTank);

        // 机器没有物品输入/输出；ITEM 配置只为能量槽和额外化学品储罐槽保留。
        var itemConfig = configComponent.setupItemIOConfig(List.of(), List.of(), energySlot, true);
        applyDefaultItemSides(itemConfig);
        if (itemConfig != null && chemicalTankSlot != null) {
            itemConfig.addSlotInfo(DataType.EXTRA, new InventorySlotInfo(true, true, chemicalTankSlot));
        }

        if (inputTanks != null && inputTanks.length > 0 && outputTank != null) {
            ConfigInfo chemicalInfo = configComponent.setupIOConfig(TransmissionType.CHEMICAL,
                    inputTanks[0], outputTank, RelativeSide.LEFT, false, false);
            defaultSides(chemicalInfo, DataType.INPUT);
            if (chemicalInfo != null) {
                chemicalInfo.setDataType(DataType.OUTPUT, RelativeSide.LEFT);
                chemicalInfo.addSlotInfo(DataType.INPUT, TileComponentConfig.createInfo(
                        TransmissionType.CHEMICAL, true, false, (Object[]) inputTanks));
                chemicalInfo.addSlotInfo(DataType.OUTPUT, TileComponentConfig.createInfo(
                        TransmissionType.CHEMICAL, false, true, outputTank));
                List<Object> io = new ArrayList<>();
                io.addAll(Arrays.asList(inputTanks));
                io.add(outputTank);
                chemicalInfo.addSlotInfo(DataType.INPUT_OUTPUT, TileComponentConfig.createInfo(
                        TransmissionType.CHEMICAL, true, true, io));
            }
        }
        defaultSides(configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer), DataType.INPUT);
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        long inputCapacity = inputTankCapacity();
        long intermediateCapacity = intermediateTankCapacity();
        long outputCapacity = outputTankCapacity();
        this.inputTanks = new IChemicalTank[INPUT_TANKS];
        for (int i = 0; i < inputTanks.length; i++) {
            final int tankIndex = i;
            inputTanks[i] = BasicChemicalTank.create(inputCapacity,
                    chemical -> true,
                    chemical -> isAssignedInput(tankIndex, chemical),
                    chemical -> isAssignedInput(tankIndex, chemical),
                    listener);
            if (exposesDirectChemicalCapabilities()) {
                builder.addTank(inputTanks[i]);
            }
        }
        this.intermediateTanks = new IChemicalTank[INTERMEDIATE_TANKS];
        for (int i = 0; i < intermediateTanks.length; i++) {
            // 中间体罐只作为内部进程和 GUI 使用；需要显示时只加入只读视图，避免外部自动化抽取/注入。
            intermediateTanks[i] = BasicChemicalTank.create(intermediateCapacity,
                    chemical -> true, chemical -> true, chemical -> true, listener);
            if (exposesIntermediateDisplayTanks()) {
                builder.addTank(new DisplayTanks.Chemical(intermediateTanks[i]));
            }
        }
        this.outputTank = BasicChemicalTank.output(outputCapacity, listener);
        if (exposesDirectChemicalCapabilities()) {
            builder.addTank(outputTank);
        }
        return builder.build();
    }

    protected long inputTankCapacity() {
        return MPPLConfig.CHEMICAL_ASYNC_TANK_CAPACITY.get();
    }

    protected long intermediateTankCapacity() {
        return inputTankCapacity();
    }

    protected long outputTankCapacity() {
        return inputTankCapacity();
    }

    /**
     * 默认把输入/输出罐注册到本方块能力，使 Jade 和自动化可直接访问；
     * 子类仍可通过重写关闭直接能力，只保留固定端口。
     */
    protected boolean exposesDirectChemicalCapabilities() {
        return true;
    }

    /** 是否把中间体罐以只读视图加入外壳能力，供 Jade 显示全部储罐。 */
    protected boolean exposesIntermediateDisplayTanks() {
        return false;
    }

    /** 默认把能量注册到本方块能力；子类可重写为 false，只保留端口。 */
    protected boolean exposesDirectEnergyCapabilities() {
        return true;
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        this.energyContainer = MachineEnergyContainer.input(this, listener);
        if (exposesDirectEnergyCapabilities()) {
            builder.addContainer(energyContainer);
        }
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener, 7, 14);
        builder.addSlot(energySlot);
        this.chemicalTankSlot = InputInventorySlot.at(this::isValidChemicalTankItem, listener, 7, 55);
        builder.addSlot(chemicalTankSlot);
        return builder.build();
    }

    private boolean isValidChemicalTankItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        IChemicalHandler handler = Capabilities.CHEMICAL.getCapability(stack);
        return handler != null && handler.getChemicalTanks() > 0;
    }

    @Override
    protected boolean onUpdateServer() {
        super.onUpdateServer();
        if (level == null || level.isClientSide) {
            return false;
        }
        energySlot.fillContainerOrConvert();

        long reloadGeneration = MPPLCommonEvents.asyncReloadGeneration();
        if (lastSeenReloadGeneration < 0) {
            lastSeenReloadGeneration = reloadGeneration;
        } else if (lastSeenReloadGeneration != reloadGeneration) {
            // /reload 后暂停：保留所有罐内化学品，清空目标/变体和当前批次，等待玩家重新选择。
            lastSeenReloadGeneration = reloadGeneration;
            targetChemical = null;
            selectedVariantId = null;
            resetActiveJob();
            setChanged();
        }

        if (!validateSelection()) {
            return false;
        }
        AsyncVariant variant = getSelectedVariant();
        if (variant == null) {
            resetActiveJob();
            return false;
        }
        if (pruneMismatchedTanks(variant)) {
            setChanged();
        }
        drainChemicalTankSlot();

        AsyncPlan activePlan = activePlanId == null ? null : AsyncPlanCache.planById(activePlanId);
        if (activePlanId != null) {
            if (activePlan == null || activePlan.target() != variant.target()
                    || activePlan.totalOperations() > getWorkerCapacity()) {
                // 配方缓存变化、读档后 plan 失效或 worker 容量变小：停止产线并保留罐内化学品。
                resetActiveJob();
            } else if (activeWorkerCount == 0) {
                // 读档后由计划重新推导固定 worker 分配，不保存旧的 worker 选择状态。
                beginLine(activePlan);
            }
        }
        if (activePlanId == null) {
            tryStartNewLine(variant);
        }
        if (activePlanId == null) {
            return false;
        }
        return tickLineWorkers(variant);
    }

    /** 自动把额外槽内储罐中“当前变体允许且带对应输入罐”的化学品抽入机器。 */
    private void drainChemicalTankSlot() {
        if (chemicalTankSlot == null || inputTanks == null) {
            return;
        }
        ItemStack stack = chemicalTankSlot.getStack();
        if (stack.isEmpty()) {
            return;
        }
        IChemicalHandler handler = Capabilities.CHEMICAL.getCapability(stack);
        if (handler == null) {
            return;
        }
        for (int itemTank = 0; itemTank < handler.getChemicalTanks(); itemTank++) {
            ChemicalStack stored = handler.getChemicalInTank(itemTank);
            if (stored.isEmpty()) {
                continue;
            }
            for (int i = 0; i < inputTanks.length; i++) {
                IChemicalTank tank = inputTanks[i];
                if (tank != null && isAssignedInput(i, stored.getChemical()) && tank.getNeeded() > 0) {
                    ChemicalInventorySlot.fillChemicalTank(chemicalTankSlot, tank, handler);
                    return;
                }
            }
        }
    }

    private boolean validateSelection() {
        if (targetChemical == null) {
            if (selectedVariantId != null || activePlanId != null) {
                clearSelection();
            }
            return false;
        }
        AsyncVariant variant = AsyncPlanCache.variantById(selectedVariantId);
        if (variant == null || variant.target() != targetChemical) {
            clearSelection();
            return false;
        }
        return true;
    }

    private void clearSelection() {
        targetChemical = null;
        selectedVariantId = null;
        resetActiveJob();
        setChanged();
    }

    private void resetActiveJob() {
        if (activePlanId != null || (remainingOperations != null)) {
            setChanged();
        }
        activePlanId = null;
        remainingOperations = null;
        batchCopies = 1L;
        lastBatchCopies = 1L;
        activeWorkerCount = 0;
        Arrays.fill(workerNodes, -1);
        Arrays.fill(workerProgress, 0.0);
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        clearThrottleFlags();
    }

    private boolean pruneMismatchedTanks(AsyncVariant variant) {
        boolean changed = false;
        List<Chemical> inputs = variant.inputChemicals();
        for (int i = 0; i < inputTanks.length; i++) {
            IChemicalTank tank = inputTanks[i];
            if (tank == null || tank.getStack().isEmpty()) {
                continue;
            }
            if (!inputTankAccepts(variant, i, tank.getStack().getChemical())) {
                tank.setEmpty();
                changed = true;
            }
        }
        List<Chemical> intermediates = variant.intermediateChemicals();
        for (int i = 0; i < intermediateTanks.length; i++) {
            IChemicalTank tank = intermediateTanks[i];
            if (tank == null || tank.getStack().isEmpty()) {
                continue;
            }
            Chemical allowed = i < intermediates.size() ? intermediates.get(i) : null;
            if (allowed == null || tank.getStack().getChemical() != allowed) {
                tank.setEmpty();
                changed = true;
            }
        }
        return changed;
    }

    private boolean tryStartNewJob(AsyncVariant variant) {
        if (activePlanId != null || variant == null) {
            return false;
        }
        if (!intermediateTanksEmpty()) {
            return false;
        }
        long desiredCopies = getSpeedBatchCopies();
        for (AsyncPlan plan : variant.plans()) {
            long copies = startCopiesForPlan(variant, plan, desiredCopies);
            if (copies > 0L) {
                beginJob(plan, copies);
                return true;
            }
        }
        return false;
    }

    private boolean intermediateTanksEmpty() {
        for (IChemicalTank tank : intermediateTanks) {
            if (tank != null && !tank.getStack().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 速度升级（以及大型工厂倍率）不仅加快每个操作，还会把一次作业按该倍率合并成更多基准批。
     * 例如王水全展开的基础批是 8 mB；满速度时按 10 批合并，达到 80 mB 的一批。
     * 这避免高速度下固定 4 个进程在层与层之间等待，使速度升级真正转化为吞吐。
     */
    public int getSpeedBatchCopies() {
        int baseTicks = Math.max(1, MPPLConfig.CHEMICAL_ASYNC_TICKS_PER_OPERATION.get());
        double factor = operationSpeed() * baseTicks;
        if (!(factor > 1.0D)) {
            return 1;
        }
        if (!Double.isFinite(factor) || factor >= MAX_BATCH_COPIES) {
            return MAX_BATCH_COPIES;
        }
        return (int) Math.max(1L, (long) Math.ceil(factor - 1.0E-9));
    }

    /**
     * 计算当前资源条件下能一次启动的基础批次份数；0 表示不能启动。
     * 输入资源不足时自动缩小批量，不会让机器等待凑满速度倍率。
     */
    private long startCopiesForPlan(AsyncVariant variant, AsyncPlan plan, long desiredCopies) {
        if (plan == null || plan.steps().isEmpty() || plan.batchOutput() <= 0L) {
            return 0L;
        }
        for (AsyncStep step : plan.steps()) {
            if (step.output() != plan.target()) {
                int index = variant.intermediateChemicals().indexOf(step.output());
                if (index < 0 || index >= intermediateTanks.length) {
                    return 0L;
                }
                IChemicalTank tank = intermediateTanks[index];
                if (tank == null || step.outputAmount() > tank.getCapacity()) {
                    return 0L;
                }
            }
            if (tankForInput(variant, step.left()) == null || tankForInput(variant, step.right()) == null) {
                return 0L;
            }
        }

        long copies = Math.max(1L, Math.min(MAX_BATCH_COPIES, desiredCopies));
        long maxByOperations = Long.MAX_VALUE;
        for (AsyncStep step : plan.steps()) {
            if (step.operations() > 0L) {
                maxByOperations = Math.min(maxByOperations, Long.MAX_VALUE / step.operations());
            }
        }
        copies = Math.min(copies, maxByOperations);

        long freeOutput = 0L;
        if (outputTank != null) {
            ChemicalStack outputStack = outputTank.getStack();
            if (outputStack.isEmpty() || outputStack.getChemical() == plan.target()) {
                freeOutput = outputTank.getCapacity() - (outputStack.isEmpty() ? 0L : outputStack.getAmount());
            }
        }
        copies = Math.min(copies, freeOutput / plan.batchOutput());
        if (copies <= 0L) {
            return 0L;
        }

        for (var entry : plan.leaves().entrySet()) {
            IChemicalTank tank = inputTankFor(variant, entry.getKey());
            if (tank == null) {
                return 0L;
            }
            long available = availableChemical(variant, tank, entry.getKey());
            if (available < entry.getValue()) {
                return 0L;
            }
            copies = Math.min(copies, available / entry.getValue());
            if (copies <= 0L) {
                return 0L;
            }
        }
        return copies;
    }

    private void beginJob(AsyncPlan plan, long copies) {
        activePlanId = plan.planId();
        batchCopies = copies;
        lastBatchCopies = copies;
        remainingOperations = new long[plan.steps().size()];
        for (int i = 0; i < remainingOperations.length; i++) {
            remainingOperations[i] = Math.multiplyExact(plan.steps().get(i).operations(), copies);
        }
        Arrays.fill(workerNodes, -1);
        Arrays.fill(workerProgress, 0.0);
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        setChanged();
    }

    private boolean tickWorkers(AsyncVariant variant) {
        AsyncPlan plan = AsyncPlanCache.planById(activePlanId);
        if (plan == null) {
            resetActiveJob();
            return false;
        }
        throttledByMachineBudget = false;
        throttledByServerBudget = false;
        clientEnergyUsed = 0L;
        rebuildReservations(plan, variant);

        int activeAtStart = 0;
        for (int worker = 0; worker < WORKER_COUNT; worker++) {
            if (workerNodes[worker] >= 0) {
                activeAtStart++;
            }
        }
        long usage = energyContainer.getEnergyPerTick();
        long need = 0;
        if (usage > 0 && activeAtStart > 0) {
            try {
                need = Math.multiplyExact(usage, activeAtStart);
            } catch (ArithmeticException overflow) {
                need = Long.MAX_VALUE;
            }
            if (energyContainer.getEnergy() < need) {
                return false;
            }
        }
        if (need > 0) {
            energyContainer.extract(need, Action.EXECUTE, AutomationType.INTERNAL);
            clientEnergyUsed = need;
        }

        boolean changed = false;
        double speed = operationSpeed();
        int requestedBudget = MPPLConfig.chemicalAsyncMaxOperationsPerTick();
        int grantedBudget = ChemicalAsyncTickBudget.grant(level.getServer(), requestedBudget);
        int usedBudget = 0;
        // 预算按“本 tick 开始活跃的 worker”公平切分；轮转起点保证预算很小时也不会让固定
        // worker 永远拿不到操作，从而避免在途操作一直无法完成。
        int baseShare = activeAtStart > 0 ? grantedBudget / activeAtStart : 0;
        int remainder = activeAtStart > 0 ? grantedBudget % activeAtStart : 0;
        int extraLeft = remainder;
        // 已经在运行的进程在本 tick 内推进；刚在本 tick 结束空闲的进程可以在同一 tick 再领取一次
        // （利用剩余进度），但不额外收取本 tick 的能量。所有 worker 共享本 tick 的预算。
        for (int i = 0; i < WORKER_COUNT; i++) {
            int worker = (workerRotation + i) % WORKER_COUNT;
            if (workerNodes[worker] >= 0) {
                int cap = baseShare + (extraLeft > 0 ? 1 : 0);
                if (extraLeft > 0) {
                    extraLeft--;
                }
                workerBudgetScratch[0] = cap;
                int nodeBefore = workerNodes[worker];
                double progressBefore = workerProgress[worker];
                int operations = advanceWorker(worker, plan, speed, workerBudgetScratch, variant);
                usedBudget += cap - workerBudgetScratch[0];
                if (operations > 0 || nodeBefore != workerNodes[worker]
                        || Double.compare(progressBefore, workerProgress[worker]) != 0) {
                    changed = true;
                }
            }
        }
        workerRotation = (workerRotation + 1) % WORKER_COUNT;
        // 本 tick 开始时或推进后空闲的进程领取操作；它们在下一个 tick 才收费/推进，避免给
        // 尚未真正运行的进程收费，同时保持“每个活跃进程每 tick 一份能量”的语义。
        // 服务器/单机预算为 0 时不再预先开新操作，避免只扣输入却没有预算推进。
        if (grantedBudget > 0) {
            for (int worker = 0; worker < WORKER_COUNT; worker++) {
                if (workerNodes[worker] < 0) {
                    workerProgress[worker] = 0.0;
                    if (tryStartOperation(worker, variant, plan)) {
                        changed = true;
                    }
                }
            }
        }
        boolean jobCompleted = false;
        if (isJobComplete(plan)) {
            completeJob(plan);
            changed = true;
            jobCompleted = true;
        }
        int unusedBudget = Math.max(0, grantedBudget - usedBudget);
        if (unusedBudget > 0) {
            ChemicalAsyncTickBudget.refund(level.getServer(), unusedBudget);
        }
        if (!jobCompleted) {
            throttledByMachineBudget = grantedBudget == requestedBudget && usedBudget >= grantedBudget;
            throttledByServerBudget = grantedBudget < requestedBudget;
        }
        if (changed) {
            setChanged();
        }
        return changed;
    }

    private void rebuildReservations(AsyncPlan plan, AsyncVariant variant) {
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        for (int worker = 0; worker < WORKER_COUNT; worker++) {
            int nodeIndex = workerNodes[worker];
            if (nodeIndex < 0 || nodeIndex >= plan.steps().size()) {
                continue;
            }
            AsyncStep step = plan.steps().get(nodeIndex);
            if (step.output() == plan.target()) {
                targetReserved += step.outputAmount();
            } else {
                int index = intermediateIndexOf(variant, step.output());
                if (index >= 0 && index < intermediateReserved.length) {
                    intermediateReserved[index] += step.outputAmount();
                }
            }
        }
    }

    /**
     * 对应 Mekanism 化学灌注器的 {@code baselineMaxOperations = 2^速度升级数}。
     * 小型灌注器没有额外批量因子；大型灌注器另乘 baseOperations = 4 × max(1, 速度升级数)
     * （见 TileEntityLargeChemicalAsyncProcessor）。这里的值仍以基础 1 操作/tick 为单位。
     */
    protected double speedUpgradeFactor() {
        int speedUpgrades = getComponent().getUpgrades(mekanism.api.Upgrade.SPEED);
        double factor = speedUpgrades >= 31 ? MAX_SPEED_FACTOR : Math.pow(2.0D, speedUpgrades);
        if (!Double.isFinite(factor) || factor <= 0.0D) {
            return 1.0D;
        }
        return Math.min(MAX_SPEED_FACTOR, factor);
    }

    protected double operationSpeed() {
        int baseTicks = Math.max(1, MPPLConfig.CHEMICAL_ASYNC_TICKS_PER_OPERATION.get());
        double speed = speedUpgradeFactor();
        if (!Double.isFinite(speed) || speed <= 0.0D) {
            return 1.0D;
        }
        return Math.min(MAX_SPEED_FACTOR, speed) / baseTicks;
    }

    /**
     * P2 热路径收口（保守版）：本方法在同一次 tick 内复用传入的 variant 和预算盒，
     * 避免每个操作/每个 worker 重新查询选中变体和分配临时数组；批次合并会改变
     * 下游优先调度顺序与中间体 reservation 时机，因此未在这一轮做不安全的批量合并。
     */
    private int advanceWorker(int worker, AsyncPlan plan, double speed, int[] budget,
                             AsyncVariant variant) {
        double progress = workerProgress[worker] + speed;
        int completed = 0;
        while (workerNodes[worker] >= 0) {
            if (progress < 1.0) {
                workerProgress[worker] = progress;
                return completed;
            }
            if (budget[0] <= 0) {
                // 预算耗尽时丢弃超出的速度进度，避免之后提高预算/恢复令牌时一次性释放海量操作。
                workerProgress[worker] = Math.min(progress, 0.999999);
                return completed;
            }
            completeOperation(worker, plan, variant);
            budget[0]--;
            completed++;
            progress -= 1.0;
            if (workerNodes[worker] < 0) {
                if (!tryStartOperation(worker, variant, plan)) {
                    workerProgress[worker] = 0.0;
                    return completed;
                }
            }
        }
        if (workerNodes[worker] >= 0) {
            workerProgress[worker] = Math.min(progress, 0.999999);
        }
        return completed;
    }

    private boolean tryStartOperation(int worker, AsyncVariant variant, AsyncPlan plan) {
        if (variant == null) {
            return false;
        }
        // 下游优先：节点已按层号排序，反向寻找可执行节点，尽快消耗已有中间体。
        for (int nodeIndex = plan.steps().size() - 1; nodeIndex >= 0; nodeIndex--) {
            if (remainingOperations[nodeIndex] <= 0) {
                continue;
            }
            AsyncStep step = plan.steps().get(nodeIndex);
            if (startOperation(worker, variant, plan, nodeIndex, step)) {
                return true;
            }
        }
        return false;
    }

    private boolean startOperation(int worker, AsyncVariant variant, AsyncPlan plan,
                                   int nodeIndex, AsyncStep step) {
        IChemicalTank leftTank = tankForInput(variant, step.left());
        IChemicalTank rightTank = tankForInput(variant, step.right());
        if (leftTank == null || rightTank == null) {
            return false;
        }
        long leftNeed = step.leftAmount();
        long rightNeed = step.rightAmount();
        if (step.left() == step.right()) {
            long totalNeed;
            try {
                totalNeed = Math.addExact(leftNeed, rightNeed);
            } catch (ArithmeticException overflow) {
                return false;
            }
            if (!hasChemical(variant, leftTank, step.left(), totalNeed)) {
                return false;
            }
        } else if (!hasChemical(variant, leftTank, step.left(), leftNeed)
                || !hasChemical(variant, rightTank, step.right(), rightNeed)) {
            return false;
        }

        boolean targetOutput = step.output() == plan.target();
        IChemicalTank destination;
        int destinationIndex = -1;
        if (targetOutput) {
            destination = outputTank;
            long free = outputTank.getCapacity() - outputTank.getStack().getAmount() - targetReserved;
            if (!outputTank.getStack().isEmpty() && outputTank.getStack().getChemical() != step.output()) {
                return false;
            }
            if (free < step.outputAmount()) {
                return false;
            }
        } else {
            destination = tankForOutput(variant, step.output());
            if (destination == null) {
                return false;
            }
            destinationIndex = variant.intermediateChemicals().indexOf(step.output());
            if (destinationIndex < 0 || destinationIndex >= intermediateTanks.length) {
                return false;
            }
            if (!destination.getStack().isEmpty() && destination.getStack().getChemical() != step.output()) {
                return false;
            }
            long free = destination.getCapacity() - destination.getStack().getAmount()
                    - intermediateReserved[destinationIndex];
            if (free < step.outputAmount()) {
                return false;
            }
        }

        // 输入已在上面预检；执行扣除与输出空间预留。
        if (step.left() == step.right()) {
            long totalNeed = step.leftAmount() + step.rightAmount();
            leftTank.extract(totalNeed, Action.EXECUTE, AutomationType.INTERNAL);
        } else {
            leftTank.extract(step.leftAmount(), Action.EXECUTE, AutomationType.INTERNAL);
            rightTank.extract(step.rightAmount(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        if (targetOutput) {
            targetReserved += step.outputAmount();
        } else {
            intermediateReserved[destinationIndex] += step.outputAmount();
        }
        remainingOperations[nodeIndex]--;
        workerNodes[worker] = nodeIndex;
        // 调用方决定是否保留已有 workerProgress；空闲启动时为 0。
        return true;
    }

    private void completeOperation(int worker, AsyncPlan plan, AsyncVariant variant) {
        int nodeIndex = workerNodes[worker];
        if (nodeIndex < 0 || nodeIndex >= plan.steps().size()) {
            workerNodes[worker] = -1;
            workerProgress[worker] = 0.0;
            return;
        }
        AsyncStep step = plan.steps().get(nodeIndex);
        boolean targetOutput = step.output() == plan.target();
        if (targetOutput) {
            ChemicalStack remainder = outputTank.insert(new ChemicalStack(step.output(), step.outputAmount()),
                    Action.EXECUTE, AutomationType.INTERNAL);
            targetReserved = Math.max(0L, targetReserved - step.outputAmount());
            if (!remainder.isEmpty()) {
                MPPLMod.LOGGER.warn("[mppl] async target output insertion failed: remainder={}", remainder);
            }
        } else {
            int index = intermediateIndexOf(variant, step.output());
            if (index >= 0) {
                ChemicalStack remainder = intermediateTanks[index].insert(
                        new ChemicalStack(step.output(), step.outputAmount()),
                        Action.EXECUTE, AutomationType.INTERNAL);
                intermediateReserved[index] = Math.max(0L, intermediateReserved[index] - step.outputAmount());
                if (!remainder.isEmpty()) {
                    MPPLMod.LOGGER.warn("[mppl] async intermediate output insertion failed: {} remainder={}",
                            AsyncPlanCache.chemicalId(step.output()), remainder);
                }
            }
        }
        workerNodes[worker] = -1;
    }

    private boolean isJobComplete(AsyncPlan plan) {
        if (remainingOperations == null) {
            return false;
        }
        for (long remaining : remainingOperations) {
            if (remaining > 0) {
                return false;
            }
        }
        for (int node : workerNodes) {
            if (node >= 0) {
                return false;
            }
        }
        return true;
    }

    private void completeJob(AsyncPlan plan) {
        if (!intermediateTanksEmpty()) {
            MPPLMod.LOGGER.warn("[mppl] async job completed with intermediate leftovers for {}",
                    AsyncPlanCache.chemicalId(plan.target()));
        }
        activePlanId = null;
        remainingOperations = null;
        batchCopies = 1L;
        Arrays.fill(workerNodes, -1);
        Arrays.fill(workerProgress, 0.0);
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        clearThrottleFlags();
        setChanged();
    }

    /** 当前配置允许的最大 worker 数（数组保留最大容量，实际启用数由计划决定）。 */
    public int getWorkerCapacity() {
        return Math.min(MAX_WORKER_CAPACITY, Math.max(1, MPPLConfig.chemicalAsyncWorkerCapacity()));
    }

    private boolean tryStartNewLine(AsyncVariant variant) {
        if (activePlanId != null || variant == null) {
            return false;
        }
        for (AsyncPlan plan : variant.plans()) {
            if (canStartLinePlan(variant, plan)) {
                beginLine(plan);
                return true;
            }
        }
        return false;
    }

    /**
     * 新产线只做最简配平：worker 数为计划的最小整数批操作数（每个最小配平操作固定一个 worker）。
     * 仍要求至少一批叶子原料和一批目标产物空间，避免在完全无输入/无空间时无意义地点亮产线。
     */
    private boolean canStartLinePlan(AsyncVariant variant, AsyncPlan plan) {
        if (plan == null || plan.steps().isEmpty() || plan.batchOutput() <= 0L) {
            return false;
        }
        if (plan.totalOperations() < 1L || plan.totalOperations() > getWorkerCapacity()) {
            return false;
        }
        if (variant.intermediateChemicals().size() > intermediateTanks.length) {
            return false;
        }
        if (outputTank == null || (!outputTank.getStack().isEmpty()
                && outputTank.getStack().getChemical() != plan.target())) {
            return false;
        }
        long freeOutput = outputTank.getCapacity() - outputTank.getStack().getAmount();
        if (freeOutput < plan.batchOutput()) {
            return false;
        }
        for (AsyncStep step : plan.steps()) {
            if (tankForInput(variant, step.left()) == null || tankForInput(variant, step.right()) == null) {
                return false;
            }
            if (step.output() == plan.target()) {
                if (step.outputAmount() > outputTank.getCapacity()) {
                    return false;
                }
            } else {
                int index = variant.intermediateChemicals().indexOf(step.output());
                if (index < 0 || index >= intermediateTanks.length || intermediateTanks[index] == null
                        || step.outputAmount() > intermediateTanks[index].getCapacity()) {
                    return false;
                }
            }
        }
        for (var entry : plan.leaves().entrySet()) {
            IChemicalTank tank = inputTankFor(variant, entry.getKey());
            if (tank == null || availableChemical(variant, tank, entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    /** 把计划的最小整数批展开成固定 worker：每个操作一个 worker，操作数超过容量则计划不可用。 */
    private void beginLine(AsyncPlan plan) {
        long total = plan.totalOperations();
        if (total < 1L || total > getWorkerCapacity()) {
            resetActiveJob();
            return;
        }
        activePlanId = plan.planId();
        workingLineResetArrays();
        int slot = 0;
        for (int stepIndex = 0; stepIndex < plan.steps().size(); stepIndex++) {
            long operations = plan.steps().get(stepIndex).operations();
            for (long i = 0L; i < operations; i++) {
                workerNodes[slot++] = stepIndex;
            }
        }
        activeWorkerCount = slot;
        batchCopies = 1L;
        lastBatchCopies = 1L;
        setChanged();
    }

    private void workingLineResetArrays() {
        remainingOperations = null;
        activeWorkerCount = 0;
        Arrays.fill(workerNodes, -1);
        Arrays.fill(workerProgress, 0.0);
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        clearThrottleFlags();
    }

    /**
     * 每个启用的固定配方 worker 独立执行自己的最小配平节点。只有需要中间体输入的配方受
     * 储罐启动阈值约束：其每个已启用中间产物输入罐必须严格超过容量的 1/5；只吃叶子原料的
     * 上游配方不需要等待中间罐，因此不会在初始空罐时死锁。
     */
    private boolean tickLineWorkers(AsyncVariant variant) {
        AsyncPlan plan = AsyncPlanCache.planById(activePlanId);
        if (plan == null) {
            resetActiveJob();
            return false;
        }
        throttledByMachineBudget = false;
        throttledByServerBudget = false;
        clientEnergyUsed = 0L;
        int active = activeWorkerCount;
        if (active <= 0) {
            return false;
        }

        int readyCount = 0;
        for (int worker = 0; worker < active; worker++) {
            int node = workerNodes[worker];
            if (node >= 0 && node < plan.steps().size()
                    && canExecuteLineStep(variant, plan, plan.steps().get(node))) {
                readyCount++;
            }
        }
        if (readyCount <= 0) {
            return false;
        }

        int requestedBudget = MPPLConfig.chemicalAsyncMaxOperationsPerTick();
        int grantedBudget = ChemicalAsyncTickBudget.grant(level.getServer(), requestedBudget);
        if (grantedBudget <= 0) {
            throttledByServerBudget = true;
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        long need = 0L;
        if (usage > 0L) {
            try {
                need = Math.multiplyExact(usage, readyCount);
            } catch (ArithmeticException overflow) {
                need = Long.MAX_VALUE;
            }
            if (energyContainer.getEnergy() < need) {
                ChemicalAsyncTickBudget.refund(level.getServer(), grantedBudget);
                return false;
            }
            energyContainer.extract(need, Action.EXECUTE, AutomationType.INTERNAL);
            clientEnergyUsed = need;
        }

        int baseShare = grantedBudget / readyCount;
        int remainder = grantedBudget % readyCount;
        int extraLeft = remainder;
        int usedBudget = 0;
        boolean changed = false;
        double speed = operationSpeed();
        for (int offset = 0; offset < active; offset++) {
            int worker = (workerRotation + offset) % active;
            int node = workerNodes[worker];
            if (node < 0 || node >= plan.steps().size()) {
                continue;
            }
            AsyncStep step = plan.steps().get(node);
            if (!canExecuteLineStep(variant, plan, step)) {
                continue;
            }
            int cap = baseShare + (extraLeft > 0 ? 1 : 0);
            if (extraLeft > 0) {
                extraLeft--;
            }
            if (cap <= 0) {
                continue;
            }
            workerBudgetScratch[0] = cap;
            double before = workerProgress[worker];
            int completed = advanceLineWorker(worker, step, variant, plan, speed, workerBudgetScratch);
            usedBudget += cap - workerBudgetScratch[0];
            if (completed > 0 || Double.compare(before, workerProgress[worker]) != 0) {
                changed = true;
            }
        }
        workerRotation = (workerRotation + 1) % active;
        int unusedBudget = Math.max(0, grantedBudget - usedBudget);
        if (unusedBudget > 0) {
            ChemicalAsyncTickBudget.refund(level.getServer(), unusedBudget);
        }
        throttledByMachineBudget = grantedBudget == requestedBudget && usedBudget >= grantedBudget;
        throttledByServerBudget = grantedBudget < requestedBudget;
        if (changed) {
            setChanged();
        }
        return changed;
    }

    private int advanceLineWorker(int worker, AsyncStep step, AsyncVariant variant, AsyncPlan plan,
                                  double speed, int[] budget) {
        double progress = workerProgress[worker] + speed;
        int completed = 0;
        while (progress >= 1.0D && budget[0] > 0) {
            if (!executeLineStep(variant, plan, step)) {
                break;
            }
            budget[0]--;
            completed++;
            progress -= 1.0D;
        }
        workerProgress[worker] = progress < 1.0D ? Math.max(0.0D, progress) : Math.min(progress, 0.999999D);
        return completed;
    }

    private boolean canExecuteLineStep(AsyncVariant variant, AsyncPlan plan, AsyncStep step) {
        return canConsumeLineStep(variant, step) && canProduceLineStep(variant, plan, step);
    }

    private boolean canConsumeLineStep(AsyncVariant variant, AsyncStep step) {
        IChemicalTank leftTank = tankForInput(variant, step.left());
        IChemicalTank rightTank = tankForInput(variant, step.right());
        if (leftTank == null || rightTank == null) {
            return false;
        }
        if (step.left() == step.right()) {
            if (isLineIntermediate(variant, step.left()) && !aboveIntermediateThreshold(leftTank)) {
                return false;
            }
            long total;
            try {
                total = Math.addExact(step.leftAmount(), step.rightAmount());
            } catch (ArithmeticException overflow) {
                return false;
            }
            return hasChemical(variant, leftTank, step.left(), total);
        }
        if (isLineIntermediate(variant, step.left()) && !aboveIntermediateThreshold(leftTank)) {
            return false;
        }
        if (isLineIntermediate(variant, step.right()) && !aboveIntermediateThreshold(rightTank)) {
            return false;
        }
        return hasChemical(variant, leftTank, step.left(), step.leftAmount())
                && hasChemical(variant, rightTank, step.right(), step.rightAmount());
    }

    private boolean canProduceLineStep(AsyncVariant variant, AsyncPlan plan, AsyncStep step) {
        if (step.output() == plan.target()) {
            if (outputTank == null) {
                return false;
            }
            if (!outputTank.getStack().isEmpty() && outputTank.getStack().getChemical() != step.output()) {
                return false;
            }
            return outputTank.getCapacity() - outputTank.getStack().getAmount() >= step.outputAmount();
        }
        int index = variant.intermediateChemicals().indexOf(step.output());
        if (index < 0 || index >= intermediateTanks.length) {
            return false;
        }
        IChemicalTank destination = intermediateTanks[index];
        if (destination == null) {
            return false;
        }
        if (!destination.getStack().isEmpty() && destination.getStack().getChemical() != step.output()) {
            return false;
        }
        return destination.getCapacity() - destination.getStack().getAmount() >= step.outputAmount();
    }

    private boolean executeLineStep(AsyncVariant variant, AsyncPlan plan, AsyncStep step) {
        if (!canConsumeLineStep(variant, step) || !canProduceLineStep(variant, plan, step)) {
            return false;
        }
        IChemicalTank leftTank = tankForInput(variant, step.left());
        IChemicalTank rightTank = tankForInput(variant, step.right());
        if (leftTank == null || rightTank == null) {
            return false;
        }
        if (step.left() == step.right()) {
            leftTank.extract(step.leftAmount() + step.rightAmount(), Action.EXECUTE, AutomationType.INTERNAL);
        } else {
            leftTank.extract(step.leftAmount(), Action.EXECUTE, AutomationType.INTERNAL);
            rightTank.extract(step.rightAmount(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        ChemicalStack output = new ChemicalStack(step.output(), step.outputAmount());
        if (step.output() == plan.target()) {
            ChemicalStack remainder = outputTank.insert(output, Action.EXECUTE, AutomationType.INTERNAL);
            if (!remainder.isEmpty()) {
                MPPLMod.LOGGER.warn("[mppl] async target output insertion failed: remainder={}", remainder);
            }
        } else {
            int index = variant.intermediateChemicals().indexOf(step.output());
            if (index >= 0) {
                ChemicalStack remainder = intermediateTanks[index].insert(output,
                        Action.EXECUTE, AutomationType.INTERNAL);
                if (!remainder.isEmpty()) {
                    MPPLMod.LOGGER.warn("[mppl] async intermediate output insertion failed: {} remainder={}",
                            AsyncPlanCache.chemicalId(step.output()), remainder);
                }
            }
        }
        return true;
    }

    private static boolean isLineIntermediate(AsyncVariant variant, Chemical chemical) {
        return variant != null && variant.intermediateChemicals().contains(chemical);
    }

    private static boolean aboveIntermediateThreshold(IChemicalTank tank) {
        if (tank == null || tank.getStack().isEmpty()) {
            return false;
        }
        return tank.getStack().getAmount() > tank.getCapacity() / 5L;
    }

    private void clearThrottleFlags() {
        throttledByMachineBudget = false;
        throttledByServerBudget = false;
    }

    private IChemicalTank inputTankFor(AsyncVariant variant, Chemical chemical) {
        int index = variant.inputChemicals().indexOf(chemical);
        if (index < 0 || index >= inputTanks.length) {
            return null;
        }
        return inputTanks[index];
    }

    private IChemicalTank tankForInput(AsyncVariant variant, Chemical chemical) {
        int intermediate = variant.intermediateChemicals().indexOf(chemical);
        if (intermediate >= 0 && intermediate < intermediateTanks.length) {
            return intermediateTanks[intermediate];
        }
        return inputTankFor(variant, chemical);
    }

    private IChemicalTank tankForOutput(AsyncVariant variant, Chemical chemical) {
        int intermediate = variant.intermediateChemicals().indexOf(chemical);
        if (intermediate < 0 || intermediate >= intermediateTanks.length) {
            return null;
        }
        return intermediateTanks[intermediate];
    }

    private int intermediateIndexOf(Chemical chemical) {
        return intermediateIndexOf(getSelectedVariant(), chemical);
    }

    private int intermediateIndexOf(AsyncVariant variant, Chemical chemical) {
        return variant == null ? -1 : variant.intermediateChemicals().indexOf(chemical);
    }

    /**
     * 检查一个罐是否满足某个计划输入。中间体按具体化学品核对；叶子输入则接受标签组内任一候选。
     */
    private static boolean hasChemical(AsyncVariant variant, IChemicalTank tank,
                                       Chemical required, long amount) {
        return availableChemical(variant, tank, required) >= amount;
    }

    /** 罐内当前化学品若是该输入（或中间体）的合法候选，返回其实际存量。 */
    private static long availableChemical(AsyncVariant variant, IChemicalTank tank, Chemical required) {
        if (variant == null || tank == null || tank.getStack().isEmpty()) {
            return 0L;
        }
        Chemical held = tank.getStack().getChemical();
        if (variant.intermediateChemicals().contains(required)) {
            return held == required ? tank.getStack().getAmount() : 0L;
        }
        return variant.inputCandidates(required).contains(held) ? tank.getStack().getAmount() : 0L;
    }

    private static boolean inputTankAccepts(AsyncVariant variant, int index, Chemical chemical) {
        if (variant == null || chemical == null || chemical.isEmptyType() || index < 0) {
            return false;
        }
        List<Chemical> inputs = variant.inputChemicals();
        return index < inputs.size()
                && variant.inputCandidates(inputs.get(index)).contains(chemical);
    }

    /** 由服务端/选择界面调用；切换目标会停止当前产线并等待新目标重新配平。 */
    public boolean setVariant(String variantId) {
        boolean server = level == null || !level.isClientSide;
        if (variantId == null || variantId.isEmpty()) {
            this.targetChemical = null;
            this.selectedVariantId = null;
            resetActiveJob();
            if (server) {
                setChanged();
            }
            return true;
        }
        AsyncVariant variant = AsyncPlanCache.variantById(variantId);
        if (variant == null) {
            return false;
        }
        if (variant.target() == targetChemical && variantId.equals(selectedVariantId)) {
            return true;
        }
        this.targetChemical = variant.target();
        this.selectedVariantId = variant.variantId();
        resetActiveJob();
        if (server) {
            pruneMismatchedTanks(variant);
            setChanged();
        }
        return true;
    }

    /** 兼容旧自检/调用：目标选择完整展开变体（或第一个可用变体）。 */
    public boolean setTarget(Chemical newTarget) {
        if (newTarget == null) {
            return setVariant(null);
        }
        for (AsyncVariant variant : AsyncPlanCache.variantsFor(newTarget)) {
            if (variant.isFullExpansion()) {
                return setVariant(variant.variantId());
            }
        }
        List<AsyncVariant> variants = AsyncPlanCache.variantsFor(newTarget);
        return !variants.isEmpty() && setVariant(variants.get(0).variantId());
    }

    public AsyncVariant getSelectedVariant() {
        if (level != null && level.isClientSide) {
            List<AsyncVariant> variants = AsyncPlanCache.variantsFor(targetChemical);
            return syncedVariantIndex >= 0 && syncedVariantIndex < variants.size()
                    ? variants.get(syncedVariantIndex) : null;
        }
        return AsyncPlanCache.variantById(selectedVariantId);
    }

    public String getSelectedVariantId() {
        AsyncVariant variant = getSelectedVariant();
        return variant == null ? "" : variant.variantId();
    }

    public AsyncPlan getActivePlan() {
        return activePlanId == null ? null : AsyncPlanCache.planById(activePlanId);
    }

    public int getWorkerCount() {
        if (level != null && level.isClientSide) {
            return syncedWorkerCount;
        }
        return activeWorkerCount;
    }

    /** 由容器同步/客户端自检调用：更新当前启用的 worker 数。 */
    public void applySyncedWorkerCount(int count) {
        this.syncedWorkerCount = Math.max(0, Math.min(MAX_WORKER_CAPACITY, count));
    }

    /** 当前作业合并的基准批次数（无作业时为 1）。 */
    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    public long getBatchCopies() {
        return batchCopies;
    }

    /** 最近一次作业启动时使用的批次数；用于自检在作业结束后核对。 */
    public long getLastBatchCopies() {
        return lastBatchCopies;
    }

    public void applySyncedBatchCopies(long copies) {
        this.batchCopies = Math.max(1L, copies);
    }

    /** 本 tick 是否被单机操作预算限流。 */
    public boolean isThrottledByMachineBudget() {
        if (level != null && level.isClientSide) {
            return (syncedThrottleFlags & 1) != 0;
        }
        return throttledByMachineBudget;
    }

    /** 本 tick 是否被服务器总预算限流。 */
    public boolean isThrottledByServerBudget() {
        if (level != null && level.isClientSide) {
            return (syncedThrottleFlags & 2) != 0;
        }
        return throttledByServerBudget;
    }

    /** 是否处于任一限流状态。 */
    public boolean isThrottled() {
        return isThrottledByMachineBudget() || isThrottledByServerBudget();
    }

    private int getThrottleFlagsForSync() {
        if (level != null && level.isClientSide) {
            return syncedThrottleFlags;
        }
        return (throttledByMachineBudget ? 1 : 0) | (throttledByServerBudget ? 2 : 0);
    }

    /** 由容器同步调用。 */
    public void applySyncedThrottleFlags(int flags) {
        syncedThrottleFlags = flags & 3;
    }

    public Chemical getTargetChemical() {
        return targetChemical;
    }

    public ChemicalStack getTargetStack() {
        return targetChemical == null ? ChemicalStack.EMPTY : new ChemicalStack(targetChemical, 1);
    }

    /** 由客户端同步包/容器同步调用：只更新显示用的目标。 */
    public void applySyncedTarget(ChemicalStack stack) {
        this.targetChemical = stack == null || stack.isEmpty() ? null : stack.getChemical();
    }

    private int getSelectedVariantIndexForSync() {
        if (level != null && level.isClientSide) {
            return syncedVariantIndex;
        }
        if (targetChemical == null || selectedVariantId == null) {
            return -1;
        }
        List<AsyncVariant> variants = AsyncPlanCache.variantsFor(targetChemical);
        for (int i = 0; i < variants.size(); i++) {
            if (variants.get(i).variantId().equals(selectedVariantId)) {
                return i;
            }
        }
        return -1;
    }

    /** 由容器同步/客户端自检调用：设置显示用的变体索引。 */
    public void applySyncedVariantIndex(int index) {
        this.syncedVariantIndex = index;
    }

    public int getWorkerState(int worker) {
        if (worker < 0 || worker >= workerNodes.length) {
            return WORKER_STATE_IDLE;
        }
        if (level != null && level.isClientSide) {
            return syncedWorkerState[worker];
        }
        if (activePlanId == null) {
            return WORKER_STATE_IDLE;
        }
        return workerNodes[worker] >= 0 ? WORKER_STATE_RUNNING : WORKER_STATE_WAITING;
    }

    public int getWorkerProgressPercent(int worker) {
        if (worker < 0 || worker >= WORKER_COUNT) {
            return 0;
        }
        if (level != null && level.isClientSide) {
            return syncedWorkerProgress[worker];
        }
        if (workerNodes[worker] < 0) {
            return 0;
        }
        // 以该进程当前节点“已开始的操作数 / 节点总操作数”显示；基础 t=1 时单次操作进度几乎
        // 永远处于 tick 边界，节点进度对玩家更有意义。
        AsyncPlan plan = getActivePlan();
        int node = workerNodes[worker];
        if (plan == null || node < 0 || node >= plan.steps().size() || remainingOperations == null) {
            return 0;
        }
        long total = plan.steps().get(node).operations();
        long remaining = node < remainingOperations.length ? remainingOperations[node] : 0L;
        if (total <= 0) {
            return 0;
        }
        long started = Math.max(0L, total - remaining);
        int percent = (int) Math.round(Math.min(1.0, started / (double) total) * 100.0);
        return Math.min(99, percent);
    }

    public Chemical getWorkerOutput(int worker) {
        if (worker < 0 || worker >= WORKER_COUNT) {
            return null;
        }
        if (level != null && level.isClientSide) {
            return syncedWorkerOutput[worker];
        }
        AsyncPlan plan = getActivePlan();
        int node = workerNodes[worker];
        if (plan == null || node < 0 || node >= plan.steps().size()) {
            return null;
        }
        return plan.steps().get(node).output();
    }

    private ChemicalStack getWorkerOutputStack(int worker) {
        Chemical output = getWorkerOutput(worker);
        return output == null ? ChemicalStack.EMPTY : new ChemicalStack(output, 1);
    }

    /** 由容器同步/客户端自检调用。 */
    public void applySyncedWorkerState(int worker, int state) {
        syncedWorkerState[worker] = state;
    }

    public void applySyncedWorkerProgress(int worker, int progress) {
        syncedWorkerProgress[worker] = progress;
    }

    public void applySyncedWorkerOutput(int worker, ChemicalStack stack) {
        syncedWorkerOutput[worker] = stack == null || stack.isEmpty() ? null : stack.getChemical();
    }

    private ChemicalStack getIntermediateStack(int index) {
        return intermediateTanks[index].getStack();
    }

    private void applySyncedIntermediate(int index, ChemicalStack stack) {
        if (level != null && level.isClientSide) {
            intermediateTanks[index].setStackUnchecked(stack == null ? ChemicalStack.EMPTY : stack);
        }
    }

    @Override
    public void dump() {
        if (inputTanks != null) {
            for (IChemicalTank tank : inputTanks) {
                if (tank != null) {
                    tank.setEmpty();
                }
            }
        }
        if (intermediateTanks != null) {
            for (IChemicalTank tank : intermediateTanks) {
                if (tank != null) {
                    tank.setEmpty();
                }
            }
        }
        resetActiveJob();
        setChanged();
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        // 目标必须先于变体索引同步，客户端才能正确解析当前变体。
        container.track(SyncableChemicalStack.create(this::getTargetStack, this::applySyncedTarget));
        container.track(SyncableInt.create(this::getSelectedVariantIndexForSync, this::applySyncedVariantIndex));
        container.track(SyncableInt.create(this::getWorkerCountForSync, this::applySyncedWorkerCount));
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
        container.track(SyncableInt.create(this::getThrottleFlagsForSync, this::applySyncedThrottleFlags));
        for (int i = 0; i < intermediateTanks.length; i++) {
            final int index = i;
            container.track(SyncableChemicalStack.create(() -> getIntermediateStack(index),
                    stack -> applySyncedIntermediate(index, stack)));
        }
    }

    private int getWorkerCountForSync() {
        return level != null && level.isClientSide ? syncedWorkerCount : activeWorkerCount;
    }

    @Override
    public void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (targetChemical != null) {
            tag.putString(NBT_TARGET, AsyncPlanCache.chemicalId(targetChemical));
        }
        if (selectedVariantId != null) {
            tag.putString(NBT_VARIANT, selectedVariantId);
        }
        if (activePlanId != null) {
            tag.putString(NBT_ACTIVE_PLAN, activePlanId);
        }
        if (intermediateTanks != null) {
            for (int i = 0; i < intermediateTanks.length; i++) {
                IChemicalTank tank = intermediateTanks[i];
                if (tank != null && !tank.getStack().isEmpty()) {
                    tag.put(NBT_INTERMEDIATE_PREFIX + i, tank.getStack().save(registries));
                }
            }
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.targetChemical = null;
        String targetId = tag.getString(NBT_TARGET);
        if (!targetId.isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(targetId);
            Chemical chemical = id == null ? null : MekanismAPI.CHEMICAL_REGISTRY.get(id);
            if (chemical != null && !chemical.isEmptyType()) {
                this.targetChemical = chemical;
            }
        }
        String variant = tag.getString(NBT_VARIANT);
        this.selectedVariantId = variant.isEmpty() ? null : variant;
        this.activePlanId = tag.getString(NBT_ACTIVE_PLAN).isEmpty() ? null : tag.getString(NBT_ACTIVE_PLAN);
        this.batchCopies = 1L;
        this.lastBatchCopies = 1L;
        this.remainingOperations = null;
        this.activeWorkerCount = 0;
        Arrays.fill(workerNodes, -1);
        Arrays.fill(workerProgress, 0.0);
        Arrays.fill(intermediateReserved, 0L);
        targetReserved = 0L;
        if (intermediateTanks != null) {
            for (int i = 0; i < intermediateTanks.length; i++) {
                String key = NBT_INTERMEDIATE_PREFIX + i;
                if (tag.contains(key)) {
                    ChemicalStack stack = ChemicalStack.parse(registries, tag.get(key))
                            .orElse(ChemicalStack.EMPTY);
                    intermediateTanks[i].setStackUnchecked(stack);
                } else {
                    intermediateTanks[i].setEmpty();
                }
            }
        }
    }

    public IChemicalTank getInputTank(int index) {
        return inputTanks == null || index < 0 || index >= inputTanks.length ? null : inputTanks[index];
    }

    public IChemicalTank[] getInputTanks() {
        return inputTanks;
    }

    public IChemicalTank getIntermediateTank(int index) {
        return intermediateTanks == null || index < 0 || index >= intermediateTanks.length
                ? null : intermediateTanks[index];
    }

    public IChemicalTank[] getIntermediateTanks() {
        return intermediateTanks;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
    }

    /** 当前变体下第 index 个输入罐分配的化学品；null 表示空闲/不接受任何化学品。 */
    public Chemical getAssignedInput(int index) {
        if (index < 0 || index >= INPUT_TANKS) {
            return null;
        }
        AsyncVariant variant = getSelectedVariant();
        if (variant == null) {
            return null;
        }
        List<Chemical> assigned = variant.inputChemicals();
        return index < assigned.size() ? assigned.get(index) : null;
    }

    public int getAssignedInputCount() {
        AsyncVariant variant = getSelectedVariant();
        return variant == null ? 0 : variant.inputChemicals().size();
    }

    /** 当前变体第 index 个输入罐允许的全部候选化学品；标签输入会有多个。 */
    public List<Chemical> getAssignedInputCandidates(int index) {
        Chemical assigned = getAssignedInput(index);
        if (assigned == null) {
            return List.of();
        }
        AsyncVariant variant = getSelectedVariant();
        return variant == null ? List.of(assigned) : variant.inputCandidates(assigned);
    }

    /** 当前变体第 index 个输入罐对应的标签组；普通输入返回 null。 */
    public ChemicalLeafGroup getAssignedInputGroup(int index) {
        Chemical assigned = getAssignedInput(index);
        if (assigned == null) {
            return null;
        }
        AsyncVariant variant = getSelectedVariant();
        return variant == null ? null : variant.inputGroup(assigned);
    }

    private boolean isAssignedInput(int index, Chemical chemical) {
        return chemical != null && !chemical.isEmptyType()
                && getAssignedInputCandidates(index).contains(chemical);
    }

    /** 当前变体下第 index 个中间体罐分配的化学品；null 表示空闲。 */
    public Chemical getAssignedIntermediate(int index) {
        if (index < 0 || index >= INTERMEDIATE_TANKS) {
            return null;
        }
        AsyncVariant variant = getSelectedVariant();
        if (variant == null) {
            return null;
        }
        List<Chemical> assigned = variant.intermediateChemicals();
        return index < assigned.size() ? assigned.get(index) : null;
    }

    public int getAssignedIntermediateCount() {
        AsyncVariant variant = getSelectedVariant();
        return variant == null ? 0 : variant.intermediateChemicals().size();
    }

    public MachineEnergyContainer<TileEntityChemicalAsyncProcessor> getEnergyContainer() {
        return energyContainer;
    }

    public EnergyInventorySlot getEnergySlot() {
        return energySlot;
    }

    /** GUI 输电条警告用：当前启用 worker 数所需的本 tick 能量是否不足。 */
    public boolean isEnergyShortForWarning() {
        if (energyContainer == null) {
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        int workers = getWorkerCount();
        if (usage <= 0L || workers <= 0) {
            return false;
        }
        long need;
        try {
            need = Math.multiplyExact(usage, (long) workers);
        } catch (ArithmeticException overflow) {
            need = Long.MAX_VALUE;
        }
        return energyContainer.getEnergy() < need;
    }

    public InputInventorySlot getChemicalTankSlot() {
        return chemicalTankSlot;
    }

    private static void applyDefaultItemSides(ConfigInfo info) {
        if (info == null) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            DataType type = side == RelativeSide.BACK ? DataType.ENERGY
                    : side == RelativeSide.RIGHT ? DataType.OUTPUT : DataType.INPUT;
            info.setDataType(type, side);
        }
    }

    private static void defaultSides(ConfigInfo info, DataType type) {
        if (info == null) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            info.setDataType(type, side);
        }
    }
}
