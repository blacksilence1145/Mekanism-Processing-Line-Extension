package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import com.mppl.MPPLCommonEvents;
import com.mppl.MPPLMod;
import com.mppl.content.OreKind;
import com.mppl.content.MekTierCompat;
import com.mppl.content.item.IntegratedModuleItem;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedSpeedProfile;
import com.mppl.inventory.slot.IntegratedSlot;
import com.mppl.recipe.integrated.IntegratedOrePlan;
import com.mppl.util.MPPLUpgradeHelper;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.MekanismAPI;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.Capabilities;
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
import mekanism.common.integration.energy.EnergyCompatUtils;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.sync.SyncableFluidStack;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableItemStack;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.container.sync.chemical.SyncableChemicalStack;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.interfaces.IBoundingBlock;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * 集成矿物处理系统：把从托卡马克/浸出/溶解/压射/提纯入口到粉碎机的线性倍矿链装进一台 5×2×3 机器。
 *
 * <p>模块槽只接受独立的处理模块物品，由模块规格提供基准线程数与速度档案；机器保持单线程多并行的
 * 串行批处理，不创建真实线程实例。全局最低模块线程数 P_min 与全局最低模块数量 N_min 决定逻辑线程
 * 数 L=P_min×N_min；入口矿石与外部试剂按 L 放大消耗，中间产物不放大，最终产出在出口按 L 放大。
 * 阶段 2 不参与 P_min/N_min，并保持反质子合成模块原有的并行逻辑。模块自身的升级、能量或存储不存在
 * 也不读取。所有阶段共享一体机的速度、堆叠、创造和能量升级，阶段 6 洗涤使用原生 {@code 2^速度升级}
 * 批处理模型。机器本身不向控制器暴露对外资源能力，物品/化学品/流体/能量全部走固定端口。</p>
 */
public class TileEntityIntegratedOreProcessor extends TileEntityConfigurableMachine implements IBoundingBlock {

    public static final int MODULE_COUNT = 10;
    public static final int STAGE_COUNT = 10;
    public static final int EXTERNAL_CHEMICAL_COUNT = 6;
    public static final int EXTERNAL_FLUID_COUNT = 2;
    public static final int INTERMEDIATE_ITEM_COUNT = 6;
    /** 9×n 输出缓存区的列数。 */
    public static final int OUTPUT_BUFFER_COLUMNS = 9;
    /** 输出缓存区每次显示的固定行数（其余行用鼠标滚轮滚动）。 */
    public static final int OUTPUT_BUFFER_VISIBLE_ROWS = 2;
    /** 输出缓存区行数 n 的配置边界。 */
    public static final int OUTPUT_BUFFER_MIN_ROWS = 6;
    public static final int OUTPUT_BUFFER_MAX_ROWS = 1024;

    public static final int GUI_WIDTH = 300;
    public static final int GUI_HEIGHT = 235;
    public static final int PLAYER_INVENTORY_TOP = 153;

    public static final int ORE_INPUT_X = 9;
    public static final int ORE_INPUT_Y = 41;
    /** 氟石粉槽移到 1–2 号缓存之间的 stage2 进度箭头上方。 */
    public static final int FLUORITE_SLOT_X = 87;
    public static final int FLUORITE_SLOT_Y = 20;
    /** U 形链末端的单个蓝色成品输出槽（下排整体左移半列后，紧邻输电口右侧）。 */
    public static final int FINAL_OUTPUT_X = 38;
    public static final int FINAL_OUTPUT_Y = 79;
    /** 绿色输电口：固定在矿输入槽正下方，不参与下排的水平错开。 */
    public static final int ENERGY_SLOT_X = 9;
    public static final int ENERGY_SLOT_Y = 79;
    public static final int ENERGY_BAR_X = 288;
    public static final int ENERGY_BAR_Y = 24;
    public static final int ENERGY_BAR_HEIGHT = 90;

    /** 9×n 输出缓存区的左上角；9 列固定、每次显示 2 行，行数由配置控制。 */
    public static final int OUTPUT_BUFFER_X = (GUI_WIDTH - 9 * 18) / 2;
    public static final int OUTPUT_BUFFER_Y = 114;
    /** 上/下产物缓存的纵向位置（物品 18px，化学品 gauge 28px 且居中）。 */
    public static final int TOP_ROW_ITEM_Y = 41;
    public static final int TOP_ROW_CHEM_Y = 35;
    public static final int BOTTOM_ROW_ITEM_Y = 79;
    public static final int BOTTOM_ROW_CHEM_Y = 73;
    /** 上/下催化剂带的纵向位置；顶部 bar 共用 y=29 的基线（第 4 步两条下 bar 同基线）。 */
    public static final int TOP_CATALYST_Y = 29;
    public static final int TOP_CATALYST_ITEM_Y = 20;
    public static final int TOP_CATALYST_STACKED_TOP_Y = 24;
    public static final int TOP_CATALYST_STACKED_BOTTOM_Y = 29;
    /** 下排水平催化剂 bar 也移到对应进度箭头上方（箭头 y=83）。 */
    public static final int BOTTOM_CATALYST_Y = 70;

    /**
     * 各阶段产物缓存（1=plasma ... 9=clump, 10=链末端成品单槽）的最左侧 x。
     * 阶段 2–10 整体右移 4px，让 1 号 gauge 与 stage2 箭头之间有 4px 间距；
     * 下排 6-10 相对上排 1-5 仍左移 25px，形成半格错位。
     */
    public static final int[] STAGE_PRODUCT_X = {60, 113, 163, 213, 264, 239, 188, 138, 88, 38};
    /** 各阶段产物缓存的 y；化学品 gauge 与相邻物品槽垂直居中。 */
    public static final int[] STAGE_PRODUCT_Y = {35, 41, 41, 41, 35, 73, 79, 79, 79, 79};
    /** 各阶段机器槽的最左侧 x；机器模式下就地替换同阶段产物槽。 */
    public static final int[] STAGE_MACHINE_X = {60, 113, 163, 213, 264, 239, 188, 138, 88, 38};
    /** 各阶段机器槽的 y；化学品步骤取产物槽中线，和物品槽行对齐。 */
    public static final int[] STAGE_MACHINE_Y = {41, 41, 41, 41, 41, 79, 79, 79, 79, 79};

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_RUNNING = 1;
    public static final int STATUS_INVALID_MODULES = 2;
    public static final int STATUS_NO_RECIPE = 3;

    public static final int[] INTERMEDIATE_STAGES = {2, 3, 4, 7, 8, 9};
    private static final int[] ITEM_OUTPUT_STAGES = {2, 3, 4, 7, 8, 9};

    private static final String NBT_TARGET = "TargetEntry";
    /** 每阶段一个模块槽，容量固定 64，不参与缓存缩放。 */
    private static final int MODULE_LIMIT = 64;

    private static final ResourceLocation[] EXTERNAL_CHEMICAL_IDS = {
            ResourceLocation.fromNamespaceAndPath("mekanism", "antimatter"),
            ResourceLocation.fromNamespaceAndPath("mekanismgenerators", "fusion_fuel"),
            ResourceLocation.fromNamespaceAndPath("mekanismelements", "aqua_regia"),
            ResourceLocation.fromNamespaceAndPath("mekanism", "sulfuric_acid"),
            ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen_chloride"),
            ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen")
    };

    private IntegratedSlot[] moduleSlots;
    private IntegratedSlot[] stageItemSlots;
    private IntegratedSlot[] intermediateSlots;
    private IntegratedSlot oreInputSlot;
    private IntegratedSlot fluoriteSlot;
    private IntegratedSlot[] outputSlots;
    private EnergyInventorySlot energySlot;

    private IChemicalTank[] externalChemicalTanks;
    private Chemical[] externalChemicals;
    private IChemicalTank[] internalChemicalTanks;
    private IChemicalTank plasmaTank;
    private IChemicalTank dirtySlurryTank;
    private IChemicalTank cleanSlurryTank;
    private IExtendedFluidTank[] externalFluidTanks;

    private MachineEnergyContainer<TileEntityIntegratedOreProcessor> energyContainer;

    private @Nullable IntegratedOrePlan.Plan plan;
    private ItemStack targetEntry = ItemStack.EMPTY;
    private int routeStart;
    private int status = STATUS_IDLE;
    /** 物品形态重新放置后目标丢失时，仅尝试一次从内部缓存推断目标。 */
    private transient boolean targetInferenceAttempted;
    private int[] stageProgress = new int[STAGE_COUNT + 1];
    private int[] stageBatch = new int[STAGE_COUNT + 1];
    private int[] stageProgressPercent = new int[STAGE_COUNT + 1];
    private long lastSeenReloadGeneration = -1;
    /** 模块物品/数量与本机速度、堆叠、化学品、创造升级的组合签名；变化时丢弃缓存的阶段批次。 */
    private String lastModuleSignature;

    private IItemHandler orePortHandler;
    private IItemHandler fluoritePortHandler;
    private IItemHandler outputPortHandler;
    private IChemicalHandler chemicalPortHandler;
    private IFluidHandler fluidPortHandler;
    private IStrictEnergyHandler energyPortHandler;

    public TileEntityIntegratedOreProcessor(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityIntegratedOreProcessor(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state);
        this.targetEntry = ItemStack.EMPTY;
        this.ejectorComponent = new TileComponentEjector(this);

        List<IInventorySlot> inputs = new ArrayList<>();
        if (moduleSlots != null) {
            inputs.addAll(Arrays.asList(moduleSlots));
        }
        if (oreInputSlot != null) {
            inputs.add(oreInputSlot);
        }
        if (fluoriteSlot != null) {
            inputs.add(fluoriteSlot);
        }
        List<IInventorySlot> outputs = new ArrayList<>();
        if (outputSlots != null) {
            outputs.addAll(Arrays.asList(outputSlots));
        }
        if (intermediateSlots != null) {
            outputs.addAll(Arrays.asList(intermediateSlots));
        }
        if (energySlot != null) {
            // 控制器自身也暴露与外接端口一致的物品输入/输出；模块槽/中间槽仍由槽位自动化谓词挡住。
            var itemConfig = configComponent.setupItemIOConfig(inputs, outputs, energySlot, true);
            if (itemConfig != null) {
                for (RelativeSide side : RelativeSide.values()) {
                    itemConfig.setDataType(DataType.INPUT_OUTPUT, side);
                }
            }
        }
        if (externalChemicalTanks != null && externalChemicalTanks.length > 0) {
            configureDirectInput(TransmissionType.CHEMICAL, (Object[]) externalChemicalTanks);
        }
        if (externalFluidTanks != null && externalFluidTanks.length > 0) {
            configureDirectInput(TransmissionType.FLUID, (Object[]) externalFluidTanks);
        }
        if (energyContainer != null) {
            configureDirectInput(TransmissionType.ENERGY, energyContainer);
        }
    }

    /**
     * 为控制器外壳能力配置“全部面输入”。端口能力仍然独立保留；这里让 Jade 可读、并让直接贴近控制器的
     * 外部管道也能访问同一批外部罐/能量，而不开放内部中间产物槽。
     */
    private void configureDirectInput(TransmissionType type, Object... holders) {
        if (holders.length == 0) {
            return;
        }
        ConfigInfo info = configComponent.setupInputConfig(type, holders[0]);
        if (info == null) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            info.setDataType(DataType.INPUT, side);
        }
        info.addSlotInfo(DataType.INPUT, TileComponentConfig.createInfo(type, true, false, holders));
    }

    // ---------------------------------------------------------------------
    // 组件/槽位
    // ---------------------------------------------------------------------

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener,
                ENERGY_SLOT_X, ENERGY_SLOT_Y);
        builder.addSlot(energySlot);

        this.moduleSlots = new IntegratedSlot[MODULE_COUNT];
        for (int i = 0; i < MODULE_COUNT; i++) {
            final int stage = i + 1;
            IntegratedSlot slot = IntegratedSlot.of(MODULE_LIMIT,
                    (stack, automation) -> automation == AutomationType.MANUAL && !isMachineLocked(),
                    (stack, automation) -> automation == AutomationType.MANUAL
                            && !isMachineLocked() && validModule(stage, stack),
                    stack -> validModule(stage, stack),
                    listener, STAGE_MACHINE_X[i], STAGE_MACHINE_Y[i], ContainerSlotType.INPUT)
                    .markMachinePanel();
            moduleSlots[i] = slot;
            builder.addSlot(slot);
        }

        this.oreInputSlot = IntegratedSlot.of(this::oreInputCapacity,
                (stack, automation) -> automation == AutomationType.INTERNAL
                        || automation == AutomationType.MANUAL,
                (stack, automation) -> canAcceptEntryItem(stack),
                stack -> true,
                listener, ORE_INPUT_X, ORE_INPUT_Y, ContainerSlotType.INPUT);
        builder.addSlot(oreInputSlot);

        this.fluoriteSlot = IntegratedSlot.of(this::itemSlotCapacity,
                (stack, automation) -> automation != AutomationType.EXTERNAL,
                (stack, automation) -> true,
                stack -> isFluorite(stack),
                listener, FLUORITE_SLOT_X, FLUORITE_SLOT_Y, ContainerSlotType.INPUT);
        builder.addSlot(fluoriteSlot);

        int outputBufferRows = getOutputBufferRows();
        int outputBufferSlots = outputBufferRows * OUTPUT_BUFFER_COLUMNS;
        this.outputSlots = new IntegratedSlot[1 + outputBufferSlots];
        for (int i = 0; i < outputSlots.length; i++) {
            final int bufferRow = i == 0 ? -1 : (i - 1) / OUTPUT_BUFFER_COLUMNS;
            final int bufferColumn = i == 0 ? 0 : (i - 1) % OUTPUT_BUFFER_COLUMNS;
            int x;
            int y;
            if (i == 0) {
                x = FINAL_OUTPUT_X;
                y = FINAL_OUTPUT_Y;
            } else {
                x = OUTPUT_BUFFER_X + bufferColumn * 18;
                // 客户端的滚动容器槽会覆盖实际坐标；这里给容器槽一个稳定的基础位置。
                y = OUTPUT_BUFFER_Y + Math.min(bufferRow % OUTPUT_BUFFER_VISIBLE_ROWS, OUTPUT_BUFFER_VISIBLE_ROWS - 1) * 18;
            }
            IntegratedSlot slot = IntegratedSlot.of(this::outputSlotCapacity,
                    (stack, automation) -> true,
                    (stack, automation) -> automation == AutomationType.INTERNAL,
                    stack -> true,
                    listener, x, y, ContainerSlotType.OUTPUT);
            if (i == 0) {
                slot.markProductPanel();
            } else {
                slot.markScrolledOutput(bufferRow, bufferColumn);
            }
            outputSlots[i] = slot;
        }
        // 1.3.x 的旧输出槽保留在原来的槽位索引；其余槽追加在六个中间槽之后。
        // 旧输出槽 0 保留为 U 形链末端成品槽，旧输出槽 1..8 会自然落到输出缓存区前 8 格。
        builder.addSlot(outputSlots[0]);

        this.stageItemSlots = new IntegratedSlot[STAGE_COUNT + 1];
        this.intermediateSlots = new IntegratedSlot[INTERMEDIATE_ITEM_COUNT];
        for (int i = 0; i < INTERMEDIATE_STAGES.length; i++) {
            int stage = INTERMEDIATE_STAGES[i];
            IntegratedSlot slot = IntegratedSlot.of(this::itemSlotCapacity,
                    (stack, automation) -> automation == AutomationType.INTERNAL,
                    (stack, automation) -> automation == AutomationType.INTERNAL,
                    stack -> true,
                    listener, STAGE_PRODUCT_X[stage - 1], STAGE_PRODUCT_Y[stage - 1],
                    ContainerSlotType.INPUT).markProductPanel();
            intermediateSlots[i] = slot;
            stageItemSlots[stage] = slot;
            builder.addSlot(slot);
        }
        for (int i = 1; i < outputSlots.length; i++) {
            builder.addSlot(outputSlots[i]);
        }
        return builder.build();
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        this.externalChemicalTanks = new IChemicalTank[EXTERNAL_CHEMICAL_COUNT];
        this.externalChemicals = new Chemical[EXTERNAL_CHEMICAL_COUNT];
        for (int i = 0; i < EXTERNAL_CHEMICAL_COUNT; i++) {
            Chemical chemical = MekanismAPI.CHEMICAL_REGISTRY.get(EXTERNAL_CHEMICAL_IDS[i]);
            externalChemicals[i] = chemical;
            externalChemicalTanks[i] = new DynamicChemicalTank(externalTankCapacityLong(),
                    this::externalTankCapacityLong,
                    chem -> chemical != null && !chemical.isEmptyType() && chem == chemical,
                    listener);
            builder.addTank(externalChemicalTanks[i]);
        }
        this.plasmaTank = new DynamicChemicalTank(tankCapacityLong(), this::tankCapacityLong,
                chem -> true, listener);
        this.dirtySlurryTank = new DynamicChemicalTank(tankCapacityLong(), this::tankCapacityLong,
                chem -> true, listener);
        this.cleanSlurryTank = new DynamicChemicalTank(tankCapacityLong(), this::tankCapacityLong,
                chem -> true, listener);
        this.internalChemicalTanks = new IChemicalTank[]{plasmaTank, dirtySlurryTank, cleanSlurryTank};
        // 内部罐仅以只读视图暴露给 Jade；外部输入仍由背面化学端口和控制器外壳能力访问。
        for (IChemicalTank tank : internalChemicalTanks) {
            builder.addTank(new DisplayTanks.Chemical(tank));
        }
        return builder.build();
    }

    /**
     * 量筒滴管使用 {@code PacketDropperUse}，它在服务端通过
     * {@code tile.getChemicalTank(index, null)} 取罐。这里只对空方向把内部缓存的只读视图
     * 换成「可抽出、不可注入」的视图，让玩家可以吸出卡住的中间产物；带方向的外部自动化
     * 仍从化学能力拿到完全只读的 {@link DisplayTanks.Chemical}。索引顺序保持 6 个外部罐 +
     * 3 个内部罐不变。
     */
    @Override
    public List<IChemicalTank> getChemicalTanks(@Nullable Direction side) {
        List<IChemicalTank> tanks = super.getChemicalTanks(side);
        if (side != null || internalChemicalTanks == null || tanks.isEmpty()) {
            return tanks;
        }
        List<IChemicalTank> result = null;
        for (int i = 0; i < tanks.size(); i++) {
            IChemicalTank tank = tanks.get(i);
            if (!(tank instanceof DisplayTanks.Chemical display)
                    || tank instanceof DisplayTanks.ChemicalDrainOnly) {
                continue;
            }
            IChemicalTank delegate = display.getDelegate();
            for (IChemicalTank internal : internalChemicalTanks) {
                if (delegate == internal) {
                    if (result == null) {
                        result = new ArrayList<>(tanks);
                    }
                    result.set(i, new DisplayTanks.ChemicalDrainOnly(delegate));
                    break;
                }
            }
        }
        return result == null ? tanks : result;
    }

    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        this.externalFluidTanks = new IExtendedFluidTank[EXTERNAL_FLUID_COUNT];
        this.externalFluidTanks[0] = new DynamicFluidTank(externalTankCapacityInt(),
                this::externalTankCapacityInt,
                fluid -> fluid.getFluid() == Fluids.LAVA,
                listener);
        this.externalFluidTanks[1] = new DynamicFluidTank(externalTankCapacityInt(),
                this::externalTankCapacityInt,
                fluid -> fluid.getFluid() == Fluids.WATER,
                listener);
        // 两个外部流体罐同时供 Jade 显示和控制器外壳能力访问；固定端口仍可访问同一批罐。
        for (IExtendedFluidTank tank : externalFluidTanks) {
            builder.addTank(tank);
        }
        return builder.build();
    }

    /**
     * 处理模块基准线程数 P 对应的单线程物品槽容量。
     * 1–9 → 64；11–12 → 512；13–14 → 1024；15–16 → 2048；17–19 → 4096。
     * P=10 不是现有等级，按 1–9 档处理。
     */
    public static int itemCapacityForProcesses(int processes) {
        if (processes <= 9) {
            return 64;
        }
        if (processes >= 17) {
            return 4096;
        }
        if (processes >= 15) {
            return 2048;
        }
        if (processes >= 13) {
            return 1024;
        }
        if (processes >= 11) {
            return 512;
        }
        return 64;
    }

    /** 除矿物入口与最终输出缓存外，其余物品槽的聚合容量。 */
    private int itemSlotCapacity() {
        return itemCapacityForProcesses(getStandardProcesses());
    }

    /** 矿物入口槽、全部 9×n+1 输出缓存：在单线程容量上再乘 N_min。 */
    private int oreInputCapacity() {
        return scaledItemCapacity();
    }

    private int outputSlotCapacity() {
        return scaledItemCapacity();
    }

    private int scaledItemCapacity() {
        long capacity = (long) itemCapacityForProcesses(getStandardProcesses())
                * Math.max(1, getMinimumModuleCount());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, capacity));
    }

    /** 所有化学品/流体储罐的统一容量基数（已按 P_min² 缩放）；化学品使用 long。 */
    private long tankCapacityLong() {
        long base = Math.max(1L, MPPLConfig.integratedOreTankBaseCapacity());
        long p = Math.max(1L, getStandardProcesses());
        if (p > Long.MAX_VALUE / p) {
            return Long.MAX_VALUE;
        }
        long scaled = p * p;
        if (base > Long.MAX_VALUE / scaled) {
            return Long.MAX_VALUE;
        }
        return base * scaled;
    }

    /** 流体罐容量为 int，因此对超大数据截断。 */
    private int tankCapacityInt() {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, tankCapacityLong()));
    }

    /**
     * 外部试剂储罐：在基础 × P_min² 之上再乘 N_min，匹配外部试剂消耗的 L=P_min×N_min 缩放。
     * 内部中间体罐仍只按 P_min²。
     */
    private long externalTankCapacityLong() {
        return saturatingMultiply(tankCapacityLong(), Math.max(1, getMinimumModuleCount()));
    }

    private int externalTankCapacityInt() {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, externalTankCapacityLong()));
    }

    /** 动态化学品罐：容量按传入的容量提供器实时计算，避免模块变更时重建/丢失库存。 */
    private final class DynamicChemicalTank extends BasicChemicalTank {
        private final LongSupplier capacity;

        DynamicChemicalTank(long initialCapacity, LongSupplier capacity,
                            Predicate<Chemical> validator, IContentsListener listener) {
            super(Math.max(1L, initialCapacity), BasicChemicalTank.alwaysTrueBi,
                    BasicChemicalTank.alwaysTrueBi, validator, null, listener);
            this.capacity = capacity;
        }

        @Override
        public long getCapacity() {
            return capacity.getAsLong();
        }
    }

    /** 动态流体罐：容量按传入的容量提供器实时计算；容量按 int 截断。 */
    private final class DynamicFluidTank extends BasicFluidTank {
        private final IntSupplier capacity;

        DynamicFluidTank(int initialCapacity, IntSupplier capacity,
                         Predicate<FluidStack> validator, IContentsListener listener) {
            super(Math.max(1, initialCapacity), (fluid, automation) -> true,
                    (fluid, automation) -> true, validator, listener);
            this.capacity = capacity;
        }

        @Override
        public int getCapacity() {
            return capacity.getAsInt();
        }
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        this.energyContainer = MachineEnergyContainer.input(this, listener);
        // 控制器外壳能力也提供能量（供 Jade 与贴近控制器的管道使用）；背面能量端口仍可用。
        builder.addContainer(energyContainer);
        return builder.build();
    }

    public MachineEnergyContainer<TileEntityIntegratedOreProcessor> getEnergyContainer() {
        return energyContainer;
    }

    public IChemicalTank getExternalChemicalTank(int index) {
        return externalChemicalTanks == null || index < 0 || index >= externalChemicalTanks.length
                ? null : externalChemicalTanks[index];
    }

    public IChemicalTank getInternalChemicalTank(int index) {
        return internalChemicalTanks == null || index < 0 || index >= internalChemicalTanks.length
                ? null : internalChemicalTanks[index];
    }

    public IChemicalTank getPlasmaTank() {
        return plasmaTank;
    }

    public IChemicalTank getDirtySlurryTank() {
        return dirtySlurryTank;
    }

    public IChemicalTank getCleanSlurryTank() {
        return cleanSlurryTank;
    }

    public IExtendedFluidTank getExternalFluidTank(int index) {
        return externalFluidTanks == null || index < 0 || index >= externalFluidTanks.length
                ? null : externalFluidTanks[index];
    }

    public ItemStack getTargetEntry() {
        return targetEntry == null ? ItemStack.EMPTY : targetEntry;
    }

    public int getRouteStart() {
        return routeStart;
    }

    /** GUI 的“当前倍矿系数”：按当前入口显示对应配置倍率；无有效入口时为 0。 */
    public long getCurrentOreMultiplier() {
        return switch (routeStart) {
            case 1 -> MPPLConfig.plasmaIonizingMultiplier();
            case 4 -> MPPLConfig.leachingMultiplier();
            case 5 -> MPPLConfig.dissolvingMultiplier();
            case 8 -> MPPLConfig.injectingMultiplier();
            case 9 -> MPPLConfig.purifyingMultiplier();
            default -> 0L;
        };
    }

    public int getStatus() {
        return status;
    }

    public int getStageProgressPercent(int stage) {
        return stage <= 0 || stage > STAGE_COUNT ? 0 : stageProgressPercent[stage];
    }

    public IntegratedSlot getOreInputSlot() {
        return oreInputSlot;
    }

    public IntegratedSlot getFluoriteSlot() {
        return fluoriteSlot;
    }

    /** 输出缓存区行数 n（配置 6..1024，默认 6；一旦库存已创建，以实际槽数为准）。 */
    public int getOutputBufferRows() {
        if (outputSlots != null) {
            return Math.max(1, (outputSlots.length - 1) / OUTPUT_BUFFER_COLUMNS);
        }
        return MPPLConfig.integratedOreOutputRows();
    }

    /** 全部成品输出槽数量：U 形链末端 1 个 + 9×n 蓝色输出缓存区。 */
    public int getOutputSlotCount() {
        return outputSlots == null ? 0 : outputSlots.length;
    }

    /** 输出缓存区可见行索引（客户端滚动偏移由 GUI 自己保存）。 */
    public IntegratedSlot getOutputSlot(int index) {
        return outputSlots == null || index < 0 || index >= outputSlots.length ? null : outputSlots[index];
    }

    public IntegratedSlot[] getOutputSlots() {
        return outputSlots;
    }

    /** 所有成品输出槽内的物品总数；自检/ME/端口都使用全部 9n+1 个槽。 */
    public long getOutputCount() {
        if (outputSlots == null) {
            return 0L;
        }
        long total = 0L;
        for (IntegratedSlot slot : outputSlots) {
            if (slot != null) {
                total += slot.getCount();
            }
        }
        return total;
    }

    public IntegratedSlot[] getModuleSlots() {
        return moduleSlots;
    }

    public IntegratedSlot[] getIntermediateSlots() {
        return intermediateSlots;
    }

    /** ME/SPI 用忙碌判定：只要目标计划还在（含等待输入/中间体）就视为忙碌。 */
    public boolean isMachineBusy() {
        return plan != null;
    }

    /** 客户端同步目标物品时使用。 */
    public void applySyncedTargetEntry(ItemStack stack) {
        targetEntry = stack == null ? ItemStack.EMPTY : stack;
    }

    /** 客户端同步入口路线时使用。 */
    public void applySyncedRouteStart(int start) {
        routeStart = start;
    }

    /** 客户端同步运行状态时使用。 */
    public void applySyncedStatus(int value) {
        status = value;
    }

    /** 客户端同步单阶段进度百分比时使用。 */
    public void applySyncedStageProgress(int stage, int percent) {
        if (stage >= 1 && stage <= STAGE_COUNT) {
            stageProgressPercent[stage] = Math.max(0, Math.min(100, percent));
        }
    }

    // ---------------------------------------------------------------------
    // 保存/同步
    // ---------------------------------------------------------------------

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableItemStack.create(this::getTargetEntry, this::applySyncedTargetEntry));
        container.track(SyncableInt.create(this::getRouteStart, this::applySyncedRouteStart));
        container.track(SyncableInt.create(this::getStatus, this::applySyncedStatus));
        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            final int index = stage;
            container.track(SyncableInt.create(() -> stageProgressPercent[index],
                    value -> applySyncedStageProgress(index, value)));
        }
        if (!canHandleEnergy() && energyContainer != null) {
            container.track(SyncableLong.create(energyContainer::getEnergy, energyContainer::setEnergy));
        }
        if (!canHandleChemicals() && externalChemicalTanks != null) {
            for (IChemicalTank tank : externalChemicalTanks) {
                container.track(SyncableChemicalStack.create(tank));
            }
        }
        // 内部罐以 DisplayTanks.Chemical 只读视图进入化学能力供 Jade 读取；GUI 读的是
        // 真实内部罐。无论能力是否接管，都显式同步真实内部罐，确保客户端 gauge 可见。
        if (internalChemicalTanks != null) {
            for (IChemicalTank tank : internalChemicalTanks) {
                container.track(SyncableChemicalStack.create(tank));
            }
        }
        if (!canHandleFluid() && externalFluidTanks != null) {
            for (IExtendedFluidTank tank : externalFluidTanks) {
                container.track(SyncableFluidStack.create(tank));
            }
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!targetEntry.isEmpty()) {
            tag.put(NBT_TARGET, targetEntry.save(registries));
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        targetEntry = tag.contains(NBT_TARGET)
                ? ItemStack.parse(registries, tag.get(NBT_TARGET)).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        plan = null;
        Arrays.fill(stageProgress, 0);
        Arrays.fill(stageBatch, 0);
        Arrays.fill(stageProgressPercent, 0);
        lastModuleSignature = null;
    }

    // ---------------------------------------------------------------------
    // 模块/路线
    // ---------------------------------------------------------------------

    private boolean isMachineLocked() {
        if (plan != null) {
            return true;
        }
        return hasBuffers();
    }

    private boolean hasBuffers() {
        if (stageItemSlots != null) {
            for (int stage : ITEM_OUTPUT_STAGES) {
                IntegratedSlot slot = stageItemSlots[stage];
                if (slot != null && !slot.isEmpty()) {
                    return true;
                }
            }
        }
        if (outputSlots != null) {
            for (IntegratedSlot slot : outputSlots) {
                if (slot != null && !slot.isEmpty()) {
                    return true;
                }
            }
        }
        if (internalChemicalTanks != null) {
            for (IChemicalTank tank : internalChemicalTanks) {
                if (tank != null && !tank.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private int currentRouteStart() {
        if (moduleSlots == null) {
            return 0;
        }
        int first = 0;
        for (int i = 0; i < moduleSlots.length; i++) {
            if (!moduleSlots[i].isEmpty()) {
                first = i + 1;
                break;
            }
        }
        if (!IntegratedOrePlan.isAllowedStart(first)) {
            return 0;
        }
        for (int stage = first; stage <= STAGE_COUNT; stage++) {
            ItemStack stack = moduleSlots[stage - 1].getStack();
            if (stack.isEmpty() || !validModule(stage, stack)) {
                return 0;
            }
        }
        return first;
    }

    private boolean validModule(int stage, ItemStack stack) {
        if (stack == null || stack.isEmpty()
                || !(stack.getItem() instanceof IntegratedModuleItem module)) {
            return false;
        }
        return module.spec().appliesTo(stage);
    }

    /**
     * 全局基准线程数 P_min：当前已安装模块中（排除阶段 2）最低的单模块线程数；
     * 模块安装数量不影响该值。没有可用模块时退回 1。
     */
    public int getStandardProcesses() {
        int minProcesses = Integer.MAX_VALUE;
        if (moduleSlots != null) {
            for (int stage = 1; stage <= STAGE_COUNT; stage++) {
                IntegratedSlot slot = moduleSlots[stage - 1];
                if (stage == 2 || slot == null || !validModule(stage, slot.getStack())) {
                    continue;
                }
                IntegratedModuleSpec spec = ((IntegratedModuleItem) slot.getStack().getItem()).spec();
                minProcesses = Math.min(minProcesses, spec.processes());
            }
        }
        return minProcesses == Integer.MAX_VALUE ? 1 : minProcesses;
    }

    /**
     * 全局模块安装数 N_min：当前已安装模块中（排除阶段 2）最低的槽内数量；
     * 不受模块等级影响。没有可用模块时退回 1。
     */
    public int getMinimumModuleCount() {
        int minCount = Integer.MAX_VALUE;
        if (moduleSlots != null) {
            for (int stage = 1; stage <= STAGE_COUNT; stage++) {
                IntegratedSlot slot = moduleSlots[stage - 1];
                if (stage == 2 || slot == null || !validModule(stage, slot.getStack())) {
                    continue;
                }
                minCount = Math.min(minCount, Math.max(1, slot.getCount()));
            }
        }
        return minCount == Integer.MAX_VALUE ? 1 : minCount;
    }

    /** 伪多线程逻辑线程数 L = P_min × N_min；不是真实并行数。 */
    public long getLogicalThreadCount() {
        return (long) getStandardProcesses() * getMinimumModuleCount();
    }

    /**
     * 面向单阶段并行计算的基础并行数：
     * 阶段 2 仍按反质子合成模块自身的 processes × 数量；其余阶段统一取全局 N_min。
     */
    private int baseParallel(int stage) {
        if (moduleSlots == null || stage < 1 || stage > STAGE_COUNT) {
            return 1;
        }
        if (stage == 2) {
            return baseParallelForModule(stage, moduleSlots[stage - 1].getStack());
        }
        return Math.max(1, getMinimumModuleCount());
    }

    /**
     * 某个处理模块自身规格的 processes × 槽内数量。
     * 模块没有自己的升级、能量或存储，也不读取任何工厂等级；阶段 2 以及模块验收仍使用该口径。
     */
    public static int baseParallelForModule(int stage, ItemStack stack) {
        if (stage < 1 || stage > STAGE_COUNT || stack == null || stack.isEmpty()
                || !(stack.getItem() instanceof IntegratedModuleItem module)
                || !module.spec().appliesTo(stage)) {
            return 1;
        }
        long parallel = (long) module.spec().processes() * Math.max(1, stack.getCount());
        return (int) Math.min(Integer.MAX_VALUE, parallel);
    }

    /** 当前模块槽决定该阶段使用哪种速度档案；没有有效模块时退回通用模型。 */
    private IntegratedSpeedProfile speedProfileForStage(int stage) {
        if (moduleSlots == null || stage < 1 || stage > STAGE_COUNT) {
            return IntegratedSpeedProfile.GENERIC;
        }
        ItemStack stack = moduleSlots[stage - 1].getStack();
        if (stack.getItem() instanceof IntegratedModuleItem module
                && module.spec().appliesTo(stage)) {
            return module.spec().speedProfile().resolveForStage(stage);
        }
        return IntegratedSpeedProfile.GENERIC;
    }

    private long stackParallelFactor() {
        Upgrade stack = MekTierCompat.stackUpgrade();
        if (stack == null || upgradeComponent == null) {
            return 1L;
        }
        int level = Math.max(0, upgradeComponent.getUpgrades(stack));
        if (level >= 30) {
            return 1_000_000_000L;
        }
        return 1L << level;
    }

    private boolean creativeMode() {
        Upgrade creative = MekTierCompat.creativeUpgrade();
        return creative != null && upgradeComponent != null && upgradeComponent.isUpgradeInstalled(creative);
    }

    /**
     * WASHING_2N 的每 tick 操作数倍率。速度升级为 n 时等价于 2^n；
     * n ≥ 31 时已经超过整数并行上限，直接饱和到 Integer.MAX_VALUE。
     */
    private long speedParallelFactor() {
        if (upgradeComponent == null) {
            return 1L;
        }
        int level = Math.max(0, upgradeComponent.getUpgrades(Upgrade.SPEED));
        if (level >= 31) {
            return Integer.MAX_VALUE;
        }
        return 1L << level;
    }

    private static long saturatingMultiply(long a, long b) {
        if (a <= 0L || b <= 0L) {
            return 0L;
        }
        if (a > Long.MAX_VALUE / b) {
            return Long.MAX_VALUE;
        }
        return a * b;
    }

    /** 模块槽/升级组件变化时丢弃阶段批次缓存，下一次 tick 按新配置重新计算。 */
    private void invalidateStageBatchesIfConfigurationChanged() {
        String signature = moduleStateSignature();
        if (signature.equals(lastModuleSignature)) {
            return;
        }
        lastModuleSignature = signature;
        Arrays.fill(stageProgress, 0);
        Arrays.fill(stageBatch, 0);
        Arrays.fill(stageProgressPercent, 0);
    }

    private String moduleStateSignature() {
        StringBuilder builder = new StringBuilder(128);
        if (moduleSlots != null) {
            for (IntegratedSlot slot : moduleSlots) {
                ItemStack stack = slot == null ? ItemStack.EMPTY : slot.getStack();
                if (stack.isEmpty()) {
                    builder.append('-');
                } else {
                    builder.append(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                            .append('*').append(stack.getCount());
                }
                builder.append('|');
            }
        }
        builder.append("speed=").append(upgradeLevel(Upgrade.SPEED));
        builder.append(";stack=").append(upgradeLevel(MekTierCompat.stackUpgrade()));
        builder.append(";chemical=").append(upgradeLevel(Upgrade.CHEMICAL));
        builder.append(";creative=").append(creativeMode());
        return builder.toString();
    }

    private int upgradeLevel(@Nullable Upgrade upgrade) {
        if (upgrade == null || upgradeComponent == null) {
            return 0;
        }
        return Math.max(0, upgradeComponent.getUpgrades(upgrade));
    }

    private boolean isFluorite(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(MekanismItems.FLUORITE_DUST.get())
                || stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "dusts/fluorite")));
    }

    private boolean canAcceptEntryItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ItemStack target = getTargetEntry();
        return target.isEmpty() || ItemStack.isSameItemSameComponents(target, stack);
    }

    // ---------------------------------------------------------------------
    // 配方计划与处理
    // ---------------------------------------------------------------------

    @Override
    protected boolean onUpdateServer() {
        boolean result = super.onUpdateServer();
        if (level == null || level.isClientSide) {
            return result;
        }
        tickServerIntegrated();
        return result;
    }

    private void tickServerIntegrated() {
        long reloadGeneration = MPPLCommonEvents.asyncReloadGeneration();
        if (lastSeenReloadGeneration == -1) {
            lastSeenReloadGeneration = reloadGeneration;
        } else if (lastSeenReloadGeneration != reloadGeneration) {
            lastSeenReloadGeneration = reloadGeneration;
            if (!hasBuffers()) {
                plan = null;
                Arrays.fill(stageProgress, 0);
                Arrays.fill(stageBatch, 0);
            }
        }

        invalidateStageBatchesIfConfigurationChanged();

        int detectedRoute = currentRouteStart();
        this.routeStart = detectedRoute;
        if (detectedRoute == 0) {
            status = hasBuffers() || !targetEntry.isEmpty() ? STATUS_INVALID_MODULES : STATUS_IDLE;
            resetProgressDisplay();
            return;
        }

        if (plan == null && targetEntry.isEmpty()
                && (oreInputSlot == null || oreInputSlot.isEmpty())
                && hasBuffers() && !targetInferenceAttempted) {
            // 带内容物的机器物品放置/拆装后不保存目标；若内部还有中间体，按缓存里的矿物身份
            // 恢复目标，使流水线能从剩余中间体继续，而不是永久停在“无目标”。
            targetInferenceAttempted = true;
            ItemStack inferred = inferTargetFromBuffers(detectedRoute);
            if (!inferred.isEmpty()) {
                targetEntry = inferred.copyWithCount(1);
                setChanged();
                MPPLMod.LOGGER.info("[mppl] integrated machine at {} recovered missing target {} from cached buffers",
                        worldPosition, BuiltInRegistries.ITEM.getKey(inferred.getItem()));
            }
        }
        if (plan == null) {
            RecipeManager manager = level.getRecipeManager();
            ItemStack candidate = !targetEntry.isEmpty() ? targetEntry
                    : (oreInputSlot != null && !oreInputSlot.isEmpty() ? oreInputSlot.getStack() : ItemStack.EMPTY);
            if (!candidate.isEmpty()) {
                IntegratedOrePlan.Plan built = IntegratedOrePlan.build(manager, detectedRoute, candidate);
                if (built != null) {
                    plan = built;
                    if (targetEntry.isEmpty()) {
                        targetEntry = candidate.copyWithCount(1);
                    }
                    Arrays.fill(stageProgress, 0);
                    Arrays.fill(stageBatch, 0);
                    setChanged();
                } else {
                    status = STATUS_NO_RECIPE;
                    resetProgressDisplay();
                    return;
                }
            } else {
                status = hasBuffers() ? STATUS_IDLE : STATUS_IDLE;
                resetProgressDisplay();
                if (hasBuffers()) {
                    // 目标物品丢失但有中间体：无法重建计划，保持只读状态。
                    return;
                }
                return;
            }
        }

        if (plan == null) {
            return;
        }
        status = STATUS_RUNNING;

        boolean anyBatch = false;
        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            IntegratedOrePlan.StagePlan stagePlan = plan.stage(stage);
            if (stagePlan == null) {
                stageProgress[stage] = 0;
                stageBatch[stage] = 0;
                stageProgressPercent[stage] = 0;
                continue;
            }
            if (stageBatch[stage] == 0) {
                int batch = chooseBatch(stage, stagePlan);
                if (batch > 0) {
                    stageBatch[stage] = batch;
                    stageProgress[stage] = 0;
                }
            }
            if (stageBatch[stage] > 0) {
                anyBatch = true;
            }
        }

        if (!anyBatch) {
            updateProgressDisplay();
            maybeClearTarget();
            return;
        }

        boolean energyOk = creativeMode() || energyChecksOut();
        if (!energyOk) {
            updateProgressDisplay();
            return;
        }

        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            if (stageBatch[stage] <= 0) {
                continue;
            }
            IntegratedOrePlan.StagePlan stagePlan = plan.stage(stage);
            if (stagePlan == null) {
                stageBatch[stage] = 0;
                stageProgress[stage] = 0;
                continue;
            }
            int ticks = requiredTicks(stagePlan);
            stageProgress[stage]++;
            if (stageProgress[stage] >= ticks) {
                completeBatch(stage, stagePlan, stageBatch[stage]);
                stageBatch[stage] = 0;
                stageProgress[stage] = 0;
            }
        }
        updateProgressDisplay();
        maybeClearTarget();
    }

    private boolean energyChecksOut() {
        if (energyContainer == null) {
            return false;
        }
        long usage = energyContainer.getEnergyPerTick();
        if (usage <= 0) {
            return true;
        }
        if (energyContainer.getEnergy() < usage) {
            return false;
        }
        return energyContainer.extract(usage, Action.EXECUTE, AutomationType.INTERNAL) >= usage;
    }

    private int requiredTicks(IntegratedOrePlan.StagePlan stagePlan) {
        if (creativeMode()) {
            return 1;
        }
        if (speedProfileForStage(stagePlan.stage()) == IntegratedSpeedProfile.WASHING_2N) {
            // Mekanism 化学洗涤机没有配方时长：周期固定 1 tick，速度升级改由每 tick 批量放大。
            return 1;
        }
        return Math.max(1, MekanismUtils.getTicks(this, stagePlan.baseTicks()));
    }

    private void resetProgressDisplay() {
        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            stageProgressPercent[stage] = 0;
        }
    }

    private void updateProgressDisplay() {
        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            if (stageBatch[stage] <= 0) {
                stageProgressPercent[stage] = 0;
                continue;
            }
            IntegratedOrePlan.StagePlan stagePlan = plan == null ? null : plan.stage(stage);
            if (stagePlan == null) {
                stageProgressPercent[stage] = 0;
                continue;
            }
            int ticks = requiredTicks(stagePlan);
            stageProgressPercent[stage] = Math.min(100,
                    (int) Math.round(stageProgress[stage] * 100.0 / Math.max(1, ticks)));
        }
    }

    private void maybeClearTarget() {
        if (plan == null) {
            return;
        }
        if (hasBuffers() || !targetEntry.isEmpty() && oreInputSlot != null && !oreInputSlot.isEmpty()) {
            return;
        }
        for (int stage = 1; stage <= STAGE_COUNT; stage++) {
            if (stageBatch[stage] > 0) {
                return;
            }
        }
        plan = null;
        targetEntry = ItemStack.EMPTY;
        Arrays.fill(stageProgress, 0);
        Arrays.fill(stageBatch, 0);
        resetProgressDisplay();
        setChanged();
    }

    /**
     * 机器物品被移动/重新放置后，目标选择（TargetEntry）不随物品保存；若内部还留有
     * 上一批的等离子体/浆液/中间物品，从这些内容物的矿物身份恢复目标。
     * 只有所有可见中间体都指向同一 OreKind 时才恢复，避免混矿时误判。
     */
    private ItemStack inferTargetFromBuffers(int routeStart) {
        if (routeStart == 0) {
            return ItemStack.EMPTY;
        }
        EnumSet<OreKind> found = EnumSet.noneOf(OreKind.class);
        if (internalChemicalTanks != null) {
            for (IChemicalTank tank : internalChemicalTanks) {
                if (tank == null || tank.isEmpty()) {
                    continue;
                }
                OreKind kind = oreKindFromChemical(tank.getStack().getChemical());
                if (kind == null) {
                    return ItemStack.EMPTY;
                }
                found.add(kind);
            }
        }
        if (stageItemSlots != null) {
            for (int stage : INTERMEDIATE_STAGES) {
                IntegratedSlot slot = stageItemSlots[stage];
                if (slot == null || slot.isEmpty()) {
                    continue;
                }
                OreKind kind = oreKindFromItem(slot.getStack());
                if (kind == null) {
                    return ItemStack.EMPTY;
                }
                found.add(kind);
            }
        }
        if (found.size() != 1) {
            return ItemStack.EMPTY;
        }
        return findRecoveryTarget(found.iterator().next(), routeStart);
    }

    @Nullable
    private static OreKind oreKindFromChemical(Chemical chemical) {
        ResourceLocation key = MekanismAPI.CHEMICAL_REGISTRY.getKey(chemical);
        if (key == null) {
            return null;
        }
        String path = key.getPath();
        String ore;
        if (path.endsWith("_plasma")) {
            ore = path.substring(0, path.length() - "_plasma".length());
        } else if (path.startsWith("dirty_")) {
            ore = path.substring("dirty_".length());
        } else if (path.startsWith("clean_")) {
            ore = path.substring("clean_".length());
        } else {
            return null;
        }
        return OreKind.byId(ore);
    }

    @Nullable
    private static OreKind oreKindFromItem(ItemStack stack) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null) {
            return null;
        }
        String path = key.getPath();
        for (OreKind kind : OreKind.values()) {
            if (path.equals(kind.pelletName()) || path.equals(kind.fragmentName())
                    || path.equals(kind.crystalName()) || path.equals(kind.nativeCrystalName())
                    || path.equals(kind.clumpName()) || path.equals(kind.shardName())) {
                return kind;
            }
        }
        return null;
    }

    @Nullable
    private ItemStack findRecoveryTarget(OreKind kind, int routeStart) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(kind.sourceTag()));
        var holders = level.registryAccess().lookupOrThrow(Registries.ITEM).get(tag).orElse(null);
        if (holders == null) {
            return ItemStack.EMPTY;
        }
        RecipeManager manager = level.getRecipeManager();
        for (Holder<Item> holder : holders) {
            ItemStack candidate = new ItemStack(holder.value());
            if (candidate.isEmpty() || candidate.is(net.minecraft.world.item.Items.BARRIER)) {
                continue;
            }
            if (IntegratedOrePlan.build(manager, routeStart, candidate) != null) {
                return candidate;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * 一次操作的物品输入量。入口矿石与外部物品试剂（氟石粉）按逻辑线程数 L 放大；
     * 中间产物输入不放大。
     */
    private long itemInputNeed(IntegratedOrePlan.StagePlan stagePlan) {
        long base = stagePlan.itemInputAmount();
        if (base <= 0L) {
            return 0L;
        }
        if (stagePlan.itemSource() == IntegratedOrePlan.ItemSource.ENTRY
                || stagePlan.itemSource() == IntegratedOrePlan.ItemSource.FLUORITE) {
            return saturatingMultiply(base, getLogicalThreadCount());
        }
        return base;
    }

    /** 一次操作的流体输入量：本链的流体输入全部是外部试剂，按 L 放大。 */
    private long fluidInputNeed(IntegratedOrePlan.StagePlan stagePlan) {
        long base = stagePlan.fluidInputAmount();
        return base <= 0L ? 0L : saturatingMultiply(base, getLogicalThreadCount());
    }

    /**
     * 一次操作的物品产出量。中间阶段不放大；仅链末端（第 10 步）的最终产物按 L 放大。
     * 化学品产出（中间体）不放大。
     */
    private long itemOutputPerOperation(IntegratedOrePlan.StagePlan stagePlan) {
        ItemStack output = stagePlan.itemOutput();
        if (output.isEmpty()) {
            return 0L;
        }
        long base = output.getCount();
        return stagePlan.stage() == STAGE_COUNT
                ? saturatingMultiply(base, getLogicalThreadCount()) : base;
    }

    /**
     * 一次操作实际消耗的化学品数量。链条内部的等离子体、污浊浆液、纯净浆液是
     * 严格按比例传递的中间体，必须按配方原量传递；速度/化学品升级只缩放外部试剂，
     * 外部试剂再按逻辑线程数 L 放大（伪多线程化的入口/试剂消耗缩放）。
     */
    private long chemicalInputNeed(IntegratedOrePlan.StagePlan stagePlan) {
        long base = stagePlan.chemicalInputAmount();
        if (base <= 0L) {
            return 0L;
        }
        if (stagePlan.chemicalSource() == IntegratedOrePlan.ChemicalSource.PREVIOUS_CHEMICAL) {
            return base;
        }
        long upgraded = MPPLUpgradeHelper.chemicalUsagePerOperation(this, base);
        return saturatingMultiply(upgraded, getLogicalThreadCount());
    }

    private int chooseBatch(int stage, IntegratedOrePlan.StagePlan stagePlan) {
        long parallel = saturatingMultiply(baseParallel(stage), stackParallelFactor());
        if (speedProfileForStage(stage) == IntegratedSpeedProfile.WASHING_2N) {
            // 第 6 步：模块并行 × 集成机堆叠/STACK 升级 × 2^速度升级；周期仍由 requiredTicks 固定为 1。
            parallel = saturatingMultiply(parallel, speedParallelFactor());
        }
        long ops = Math.min(Math.max(1L, parallel), Integer.MAX_VALUE);

        // item input
        if (stagePlan.itemSource() != IntegratedOrePlan.ItemSource.NONE) {
            Item input = stagePlan.itemInput().getItem();
            long need = itemInputNeed(stagePlan);
            if (need <= 0) {
                return 0;
            }
            long available;
            switch (stagePlan.itemSource()) {
                case ENTRY -> available = itemCount(oreInputSlot, input);
                // 配方允许 #c:dusts/fluorite 里的任意氟石粉，但计划里的代表物品是
                // Mekanism 氟石粉。整合包常用 AllTheOres 等同标签物品，不能按 item id 精确匹配。
                case FLUORITE -> available = fluoriteCount();
                case PREVIOUS_ITEM -> available = itemCount(previousItemSlot(stage, stagePlan), input);
                default -> available = 0;
            }
            ops = Math.min(ops, available / need);
        }

        // chemical input
        if (stagePlan.chemicalSource() != IntegratedOrePlan.ChemicalSource.NONE) {
            IChemicalTank tank = chemicalInputTank(stage, stagePlan);
            if (tank == null || tank.getStack().getChemical() != stagePlan.chemicalInput().getChemical()) {
                return 0;
            }
            long need = chemicalInputNeed(stagePlan);
            if (need <= 0) {
                return 0;
            }
            ops = Math.min(ops, tank.getStack().getAmount() / need);
        }

        // fluid input (always external in this chain)
        if (!stagePlan.fluidInput().isEmpty()) {
            IExtendedFluidTank tank = fluidInputTank(stagePlan);
            if (tank == null || tank.getFluid().getFluid() != stagePlan.fluidInput().getFluid()) {
                return 0;
            }
            long need = fluidInputNeed(stagePlan);
            if (need <= 0) {
                return 0;
            }
            ops = Math.min(ops, tank.getFluidAmount() / need);
        }

        // item output capacity（最终产物按 L 放大，中间产物不放大）
        if (!stagePlan.itemOutput().isEmpty()) {
            long perOp = itemOutputPerOperation(stagePlan);
            if (perOp <= 0) {
                return 0;
            }
            long remaining = itemOutputCapacity(stage, stagePlan.itemOutput());
            if (remaining <= 0) {
                return 0;
            }
            ops = Math.min(ops, remaining / perOp);
        }

        // chemical output capacity
        if (!stagePlan.chemicalOutput().isEmpty()) {
            IChemicalTank tank = chemicalOutputTank(stage);
            if (tank == null) {
                return 0;
            }
            ChemicalStack existing = tank.getStack();
            if (!existing.isEmpty() && existing.getChemical() != stagePlan.chemicalOutput().getChemical()) {
                return 0;
            }
            long perOp = stagePlan.chemicalOutput().getAmount();
            if (perOp <= 0) {
                return 0;
            }
            long remaining = tank.getCapacity() - tank.getStack().getAmount();
            if (remaining <= 0) {
                return 0;
            }
            ops = Math.min(ops, remaining / perOp);
        }

        return ops <= 0 ? 0 : (int) Math.min(ops, Integer.MAX_VALUE);
    }

    /** 单个中间产品槽或整组最终输出槽还能容纳多少份该物品；已有异种物品时返回 0。 */
    private long itemOutputCapacity(int stage, ItemStack output) {
        if (stage == STAGE_COUNT) {
            if (outputSlots == null) {
                return 0L;
            }
            long remaining = 0L;
            for (IntegratedSlot slot : outputSlots) {
                if (slot == null) {
                    return 0L;
                }
                ItemStack existing = slot.getStack();
                if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, output)) {
                    return 0L;
                }
                long room = (long) slot.getLimit(output) - slot.getCount();
                if (room > 0) {
                    remaining += room;
                }
            }
            return remaining;
        }
        IntegratedSlot slot = stageItemSlots[stage];
        if (slot == null) {
            return 0L;
        }
        ItemStack existing = slot.getStack();
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, output)) {
            return 0L;
        }
        return Math.max(0L, (long) slot.getLimit(output) - slot.getCount());
    }

    private long itemCount(IntegratedSlot slot, Item input) {
        if (slot == null) {
            return 0;
        }
        ItemStack stack = slot.getStack();
        if (stack.isEmpty() || stack.getItem() != input) {
            return 0;
        }
        return stack.getCount();
    }

    private long fluoriteCount() {
        if (fluoriteSlot == null) {
            return 0;
        }
        ItemStack stack = fluoriteSlot.getStack();
        return isFluorite(stack) ? stack.getCount() : 0;
    }

    private IntegratedSlot previousItemSlot(int stage, IntegratedOrePlan.StagePlan stagePlan) {
        if (stage <= 1) {
            return null;
        }
        IntegratedSlot slot = stageItemSlots[stage - 1];
        if (slot == null || slot.isEmpty()
                || !ItemStack.isSameItemSameComponents(slot.getStack(), stagePlan.itemInput())) {
            return null;
        }
        return slot;
    }

    private IChemicalTank chemicalInputTank(int stage, IntegratedOrePlan.StagePlan stagePlan) {
        if (stagePlan.chemicalSource() == IntegratedOrePlan.ChemicalSource.PREVIOUS_CHEMICAL) {
            return switch (stage) {
                case 2 -> plasmaTank;
                case 6 -> dirtySlurryTank;
                case 7 -> cleanSlurryTank;
                default -> null;
            };
        }
        return externalTankFor(stagePlan.chemicalInput().getChemical());
    }

    private IChemicalTank chemicalOutputTank(int stage) {
        return switch (stage) {
            case 1 -> plasmaTank;
            case 5 -> dirtySlurryTank;
            case 6 -> cleanSlurryTank;
            default -> null;
        };
    }

    private @Nullable IChemicalTank externalTankFor(Chemical chemical) {
        if (externalChemicalTanks == null || chemical == null) {
            return null;
        }
        for (IChemicalTank tank : externalChemicalTanks) {
            if (tank != null && tank.isValid(chemical.getStack(1))) {
                return tank;
            }
        }
        return null;
    }

    private @Nullable IExtendedFluidTank fluidInputTank(IntegratedOrePlan.StagePlan stagePlan) {
        if (externalFluidTanks == null) {
            return null;
        }
        for (IExtendedFluidTank tank : externalFluidTanks) {
            if (tank != null && tank.isFluidValid(stagePlan.fluidInput())) {
                return tank;
            }
        }
        return null;
    }

    private void completeBatch(int stage, IntegratedOrePlan.StagePlan stagePlan, int batch) {
        // 批次在开始时只做了预选；完成前按当前库存/输出容量重新校验，输入曾被抽走
        // 或容量变小时按实际可执行量缩小，绝不按原 batch 凭空产出。
        int actualBatch = Math.min(batch, chooseBatch(stage, stagePlan));
        if (actualBatch <= 0) {
            return;
        }
        consumeItem(stagePlan, actualBatch);
        consumeChemical(stagePlan, actualBatch);
        consumeFluid(stagePlan, actualBatch);
        produceItem(stagePlan, actualBatch);
        produceChemical(stagePlan, actualBatch);
    }

    private void consumeItem(IntegratedOrePlan.StagePlan stagePlan, int batch) {
        if (stagePlan.itemSource() == IntegratedOrePlan.ItemSource.NONE) {
            return;
        }
        long amount = Math.multiplyExact(itemInputNeed(stagePlan), batch);
        if (amount <= 0) {
            return;
        }
        IntegratedSlot slot = switch (stagePlan.itemSource()) {
            case ENTRY -> oreInputSlot;
            case FLUORITE -> fluoriteSlot;
            case PREVIOUS_ITEM -> stageItemSlots[stagePlan.stage() - 1];
            default -> null;
        };
        if (slot != null) {
            // 不能使用普通 extractItem：它会把单次抽取量压到物品 maxStack（通常64），
            // 而集成机一次 batch 可能远大于64。
            slot.extractInternal(amount, Action.EXECUTE, AutomationType.INTERNAL);
        }
    }

    private void consumeChemical(IntegratedOrePlan.StagePlan stagePlan, int batch) {
        if (stagePlan.chemicalSource() == IntegratedOrePlan.ChemicalSource.NONE) {
            return;
        }
        IChemicalTank tank = chemicalInputTank(stagePlan.stage(), stagePlan);
        if (tank == null) {
            return;
        }
        long amount = Math.multiplyExact(chemicalInputNeed(stagePlan), batch);
        if (amount > 0) {
            tank.extract(amount, Action.EXECUTE, AutomationType.INTERNAL);
        }
    }

    private void consumeFluid(IntegratedOrePlan.StagePlan stagePlan, int batch) {
        if (stagePlan.fluidInput().isEmpty()) {
            return;
        }
        IExtendedFluidTank tank = fluidInputTank(stagePlan);
        if (tank == null) {
            return;
        }
        long amount = Math.multiplyExact(fluidInputNeed(stagePlan), batch);
        if (amount > 0) {
            tank.extract((int) Math.min(Integer.MAX_VALUE, amount), Action.EXECUTE, AutomationType.INTERNAL);
        }
    }

    private void produceItem(IntegratedOrePlan.StagePlan stagePlan, int batch) {
        if (stagePlan.itemOutput().isEmpty()) {
            return;
        }
        long total = Math.multiplyExact(itemOutputPerOperation(stagePlan), batch);
        if (total <= 0) {
            return;
        }
        ItemStack insert = stagePlan.itemOutput().copyWithCount((int) Math.min(Integer.MAX_VALUE, total));
        if (stagePlan.stage() == STAGE_COUNT) {
            if (outputSlots == null) {
                return;
            }
            for (IntegratedSlot slot : outputSlots) {
                if (slot == null || insert.isEmpty()) {
                    continue;
                }
                insert = slot.insertItem(insert, Action.EXECUTE, AutomationType.INTERNAL);
            }
            return;
        }
        IntegratedSlot slot = stageItemSlots[stagePlan.stage()];
        if (slot == null) {
            return;
        }
        slot.insertItem(insert, Action.EXECUTE, AutomationType.INTERNAL);
    }

    private void produceChemical(IntegratedOrePlan.StagePlan stagePlan, int batch) {
        if (stagePlan.chemicalOutput().isEmpty()) {
            return;
        }
        IChemicalTank tank = chemicalOutputTank(stagePlan.stage());
        if (tank == null) {
            return;
        }
        long total = Math.multiplyExact(stagePlan.chemicalOutput().getAmount(), batch);
        if (total > 0) {
            tank.insert(stagePlan.chemicalOutput().copyWithAmount(total), Action.EXECUTE, AutomationType.INTERNAL);
        }
    }

    // ---------------------------------------------------------------------
    // 端口能力
    // ---------------------------------------------------------------------

    @Override
    public <T> T getOffsetCapabilityIfEnabled(BlockCapability<T, Direction> capability,
                                              Direction side, net.minecraft.core.Vec3i offset) {
        IntegratedOrePorts.Kind kind = portKind(offset, side);
        if (kind == null) {
            return null;
        }
        if (capability == net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK) {
            IItemHandler handler = switch (kind) {
                case ORE_INPUT -> orePortHandler();
                case FLUORITE_INPUT -> fluoritePortHandler();
                case ITEM_OUTPUT -> outputPortHandler();
                default -> null;
            };
            return handler == null ? null : (T) handler;
        }
        if (capability == Capabilities.CHEMICAL.block() && kind == IntegratedOrePorts.Kind.CHEMICAL_INPUT) {
            return (T) chemicalPortHandler();
        }
        if (capability == net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK
                && kind == IntegratedOrePorts.Kind.FLUID_INPUT) {
            return (T) fluidPortHandler();
        }
        if (kind == IntegratedOrePorts.Kind.ENERGY_INPUT && EnergyCompatUtils.isEnergyCapability(capability)) {
            return (T) EnergyCompatUtils.wrapStrictEnergyHandler(capability, energyPortHandler());
        }
        return null;
    }

    @Override
    public boolean isOffsetCapabilityDisabled(BlockCapability<?, Direction> capability,
                                              Direction side, net.minecraft.core.Vec3i offset) {
        IntegratedOrePorts.Kind kind = portKind(offset, side);
        if (kind == null) {
            return true;
        }
        if (capability == net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK) {
            return kind != IntegratedOrePorts.Kind.ORE_INPUT
                    && kind != IntegratedOrePorts.Kind.FLUORITE_INPUT
                    && kind != IntegratedOrePorts.Kind.ITEM_OUTPUT;
        }
        if (capability == Capabilities.CHEMICAL.block()) {
            return kind != IntegratedOrePorts.Kind.CHEMICAL_INPUT;
        }
        if (capability == net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK) {
            return kind != IntegratedOrePorts.Kind.FLUID_INPUT;
        }
        if (EnergyCompatUtils.isEnergyCapability(capability)) {
            return kind != IntegratedOrePorts.Kind.ENERGY_INPUT;
        }
        return true;
    }

    private IntegratedOrePorts.Kind portKind(net.minecraft.core.Vec3i offset, Direction side) {
        if (offset == null || side == null) {
            return null;
        }
        Direction facing = IntegratedOreGeometry.facing(getBlockState());
        int[] local = IntegratedOreGeometry.toLocal(facing, offset.getX(), offset.getZ());
        return IntegratedOrePorts.kindAt(local[0], offset.getY(), local[1], side, facing);
    }

    private IItemHandler orePortHandler() {
        if (orePortHandler == null) {
            orePortHandler = new InputItemPortHandler(oreInputSlot);
        }
        return orePortHandler;
    }

    private IItemHandler fluoritePortHandler() {
        if (fluoritePortHandler == null) {
            fluoritePortHandler = new InputItemPortHandler(fluoriteSlot);
        }
        return fluoritePortHandler;
    }

    private IItemHandler outputPortHandler() {
        if (outputPortHandler == null) {
            outputPortHandler = new OutputItemPortHandler(outputSlots);
        }
        return outputPortHandler;
    }

    private IChemicalHandler chemicalPortHandler() {
        if (chemicalPortHandler == null) {
            chemicalPortHandler = new ChemicalInputPortHandler();
        }
        return chemicalPortHandler;
    }

    private IFluidHandler fluidPortHandler() {
        if (fluidPortHandler == null) {
            fluidPortHandler = new FluidInputPortHandler();
        }
        return fluidPortHandler;
    }

    private IStrictEnergyHandler energyPortHandler() {
        if (energyPortHandler == null) {
            energyPortHandler = new EnergyInputPortHandler();
        }
        return energyPortHandler;
    }

    private final class InputItemPortHandler implements IItemHandler {
        private final IntegratedSlot slot;

        private InputItemPortHandler(IntegratedSlot slot) {
            this.slot = slot;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slotIndex) {
            return slotIndex == 0 ? slot.getStack().copy() : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slotIndex, ItemStack stack, boolean simulate) {
            if (slotIndex != 0 || stack.isEmpty()) {
                return stack;
            }
            return slot.insertItem(stack, simulate ? Action.SIMULATE : Action.EXECUTE, AutomationType.INTERNAL);
        }

        @Override
        public ItemStack extractItem(int slotIndex, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slotIndex) {
            return slotIndex == 0 ? slot.getLimit(slot.getStack()) : 0;
        }

        @Override
        public boolean isItemValid(int slotIndex, ItemStack stack) {
            return slotIndex == 0 && slot.isItemValidForInsertion(stack, AutomationType.MANUAL);
        }
    }

    private final class OutputItemPortHandler implements IItemHandler {
        private final IntegratedSlot[] slots;

        private OutputItemPortHandler(IntegratedSlot[] slots) {
            this.slots = slots == null ? new IntegratedSlot[0] : slots;
        }

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public ItemStack getStackInSlot(int slotIndex) {
            return slotIndex < 0 || slotIndex >= slots.length || slots[slotIndex] == null
                    ? ItemStack.EMPTY : slots[slotIndex].getStack().copy();
        }

        @Override
        public ItemStack insertItem(int slotIndex, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slotIndex, int amount, boolean simulate) {
            if (slotIndex < 0 || slotIndex >= slots.length || slots[slotIndex] == null) {
                return ItemStack.EMPTY;
            }
            return slots[slotIndex].extractItem(amount, simulate ? Action.SIMULATE : Action.EXECUTE,
                    AutomationType.INTERNAL);
        }

        @Override
        public int getSlotLimit(int slotIndex) {
            return slotIndex < 0 || slotIndex >= slots.length || slots[slotIndex] == null
                    ? 0 : slots[slotIndex].getLimit(slots[slotIndex].getStack());
        }

        @Override
        public boolean isItemValid(int slotIndex, ItemStack stack) {
            return false;
        }
    }

    private final class ChemicalInputPortHandler implements IChemicalHandler {
        @Override
        public int getChemicalTanks() {
            return EXTERNAL_CHEMICAL_COUNT;
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            IChemicalTank handler = getExternalChemicalTank(tank);
            return handler == null ? ChemicalStack.EMPTY : handler.getStack();
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            IChemicalTank handler = getExternalChemicalTank(tank);
            if (handler != null) {
                handler.setStackUnchecked(stack);
            }
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            IChemicalTank handler = getExternalChemicalTank(tank);
            return handler == null ? 0L : handler.getCapacity();
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            IChemicalTank handler = getExternalChemicalTank(tank);
            return handler != null && handler.isValid(stack);
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            IChemicalTank handler = getExternalChemicalTank(tank);
            return handler == null ? stack : handler.insert(stack, action, AutomationType.INTERNAL);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            return ChemicalStack.EMPTY;
        }
    }

    private final class FluidInputPortHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return EXTERNAL_FLUID_COUNT;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IExtendedFluidTank handler = getExternalFluidTank(tank);
            return handler == null ? FluidStack.EMPTY : handler.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            IExtendedFluidTank handler = getExternalFluidTank(tank);
            return handler == null ? 0 : handler.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IExtendedFluidTank handler = getExternalFluidTank(tank);
            return handler != null && handler.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource == null || resource.isEmpty()) {
                return 0;
            }
            for (IExtendedFluidTank tank : externalFluidTanks) {
                if (tank == null || !tank.isFluidValid(resource)) {
                    continue;
                }
                FluidStack result = tank.insert(resource, action == FluidAction.SIMULATE ? Action.SIMULATE : Action.EXECUTE,
                        AutomationType.INTERNAL);
                return resource.getAmount() - result.getAmount();
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private final class EnergyInputPortHandler implements IStrictEnergyHandler {
        @Override
        public int getEnergyContainerCount() {
            return 1;
        }

        @Override
        public long getEnergy(int container) {
            return energyContainer == null ? 0L : energyContainer.getEnergy();
        }

        @Override
        public void setEnergy(int container, long energy) {
            if (energyContainer != null) {
                energyContainer.setEnergy(energy);
            }
        }

        @Override
        public long getMaxEnergy(int container) {
            return energyContainer == null ? 0L : energyContainer.getMaxEnergy();
        }

        @Override
        public long getNeededEnergy(int container) {
            return energyContainer == null ? 0L : energyContainer.getNeeded();
        }

        @Override
        public long insertEnergy(int container, long amount, Action action) {
            return energyContainer == null ? 0L : energyContainer.insert(amount, action, AutomationType.EXTERNAL);
        }

        @Override
        public long extractEnergy(int container, long amount, Action action) {
            return 0L;
        }
    }
}
