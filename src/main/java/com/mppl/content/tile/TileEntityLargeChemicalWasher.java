package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.TwoInputCachedRecipe;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.recipes.outputs.OutputHelper;
import mekanism.api.recipes.vanilla_input.SingleFluidChemicalRecipeInput;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.attachments.containers.ContainerType;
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
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.interfaces.IBoundingBlock;
import mekanism.common.tile.prefab.TileEntityRecipeMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

/**
 * 3×3×3 大型化学清洗机。
 *
 * <p>控制器位于结构底面中心，结构与端口布局复用 {@link LargeAsyncGeometry}：
 * 左面正中为水输入、右面正中为污浊浆液输入、背面底部中心为能量输入、
 * 正面底部中心为纯净浆液输出；其余面不暴露接口。</p>
 *
 * <p>配方、缓存和能量语义复制 Mekanism 化学清洗机，升级倍率按 MekMM 大型化学灌注器：
 * {@code baseOperations = 4 × max(1, speed)}，{@code baselineMaxOperations = 2^speed}，
 * 两者乘积作为配方缓存的基线最大操作数。</p>
 */
public class TileEntityLargeChemicalWasher extends TileEntityRecipeMachine<FluidChemicalToChemicalRecipe>
        implements IBoundingBlock, IDoubleRecipeLookupHandler.FluidChemicalRecipeLookupHandler<FluidChemicalToChemicalRecipe> {

    private static final List<CachedRecipe.OperationTracker.RecipeError> TRACKED_ERROR_TYPES = List.of(
            CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_ENERGY,
            CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_ENERGY_REDUCED_RATE,
            CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_INPUT,
            CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
            CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
            CachedRecipe.OperationTracker.RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT);

    private BasicFluidTank fluidTank;
    private IChemicalTank inputTank;
    private IChemicalTank outputTank;
    private MachineEnergyContainer<TileEntityLargeChemicalWasher> energyContainer;
    private FluidInventorySlot fluidSlot;
    private OutputInventorySlot fluidOutputSlot;
    private ChemicalInventorySlot slurryOutputSlot;
    private EnergyInventorySlot energySlot;

    private IInputHandler<FluidStack> fluidInputHandler;
    private IInputHandler<ChemicalStack> slurryInputHandler;
    private IOutputHandler<ChemicalStack> outputHandler;
    private long clientEnergyUsed;

    private IFluidHandler fluidInputPortHandler;
    private IChemicalHandler chemicalInputPortHandler;
    private IChemicalHandler chemicalOutputPortHandler;
    private IStrictEnergyHandler energyPortHandler;

    public TileEntityLargeChemicalWasher(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityLargeChemicalWasher(Block block, BlockPos pos, BlockState state) {
        super(Holder.direct(block), pos, state, TRACKED_ERROR_TYPES);
        this.clientEnergyUsed = 0L;

        // 槽位配置与 Mekanism 化学清洗机一致：液体容器输入/输出、化学品输出容器、能量容器。
        configComponent.setupItemIOConfig(List.of(fluidSlot),
                List.of(slurryOutputSlot, fluidOutputSlot), energySlot, true);
        configComponent.setupIOConfig(TransmissionType.CHEMICAL, inputTank, outputTank, RelativeSide.RIGHT);
        configComponent.setupInputConfig(TransmissionType.FLUID, fluidTank);
        configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer);

        this.ejectorComponent = new TileComponentEjector(this);
        this.ejectorComponent.setOutputData(configComponent, TransmissionType.CHEMICAL)
                .setCanChemicalTankEject((dataType, tank) -> tank == outputTank);

        this.slurryInputHandler = InputHelper.getInputHandler(inputTank,
                CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_INPUT);
        this.fluidInputHandler = InputHelper.getInputHandler(fluidTank,
                CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
        this.outputHandler = OutputHelper.getOutputHandler(outputTank,
                CachedRecipe.OperationTracker.RecipeError.NOT_ENOUGH_OUTPUT_SPACE);
    }

    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener,
                                                       IContentsListener saveOnlyListener,
                                                       IContentsListener unpauseListener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        inputTank = BasicChemicalTank.inputModern(chemicalInputTankCapacity(),
                chemical -> containsRecipeBA(fluidTank.getFluid(), chemical),
                this::containsRecipeB,
                saveOnlyListener);
        builder.addTank(inputTank);
        outputTank = BasicChemicalTank.output(outputTankCapacity(), unpauseListener);
        builder.addTank(outputTank);
        return builder.build();
    }

    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener,
                                                    IContentsListener saveOnlyListener,
                                                    IContentsListener unpauseListener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        fluidTank = BasicFluidTank.input(fluidTankCapacity(),
                fluid -> containsRecipeAB(fluid, inputTank.getStack()),
                this::containsRecipeA,
                saveOnlyListener);
        builder.addTank(fluidTank);
        return builder.build();
    }

    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener,
                                                                IContentsListener saveOnlyListener,
                                                                IContentsListener unpauseListener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        energyContainer = MachineEnergyContainer.input(this, unpauseListener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener,
                                                       IContentsListener saveOnlyListener,
                                                       IContentsListener unpauseListener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        this.fluidSlot = FluidInventorySlot.fill(fluidTank, listener, 180, 71);
        builder.addSlot(fluidSlot);
        this.fluidOutputSlot = OutputInventorySlot.at(listener, 180, 102);
        builder.addSlot(fluidOutputSlot);
        this.slurryOutputSlot = ChemicalInventorySlot.drain(outputTank, listener, 152, 56);
        builder.addSlot(slurryOutputSlot);
        this.energySlot = EnergyInventorySlot.fillOrConvert(energyContainer, this::getLevel, listener,
                152, 14);
        builder.addSlot(energySlot);
        this.slurryOutputSlot.setSlotOverlay(SlotOverlay.MINUS);
        this.fluidSlot.setSlotType(ContainerSlotType.INPUT);
        return builder.build();
    }

    @Override
    protected boolean onUpdateServer() {
        boolean ret = super.onUpdateServer();
        energySlot.fillContainerOrConvert();
        fluidSlot.fillTank(fluidOutputSlot);
        slurryOutputSlot.drainTank();
        clientEnergyUsed = recipeCacheLookupMonitor.updateAndProcess(energyContainer);
        return ret;
    }

    @Override
    public IMekanismRecipeTypeProvider<SingleFluidChemicalRecipeInput,
            FluidChemicalToChemicalRecipe,
            InputRecipeCache.FluidChemical<FluidChemicalToChemicalRecipe>> getRecipeType() {
        return MekanismRecipeType.WASHING;
    }

    @Override
    public IRecipeViewerRecipeType<FluidChemicalToChemicalRecipe> recipeViewerType() {
        return RecipeViewerRecipeType.WASHING;
    }

    @Override
    public FluidChemicalToChemicalRecipe getRecipe(int cacheIndex) {
        return getRecipeType().getInputCache().findFirstRecipe(level,
                fluidInputHandler.getInput(), slurryInputHandler.getInput(), false);
    }

    @Override
    public CachedRecipe<FluidChemicalToChemicalRecipe> createNewCachedRecipe(
            FluidChemicalToChemicalRecipe recipe, int cacheIndex) {
        return TwoInputCachedRecipe.fluidChemicalToChemical(recipe, recheckAllRecipeErrors,
                        fluidInputHandler, slurryInputHandler, outputHandler)
                .setErrorsChanged(this::onErrorsChanged)
                .setCanHolderFunction(this::canFunction)
                .setActive(this::setActive)
                .setEnergyRequirements(energyContainer::getEnergyPerTick, energyContainer)
                .setBaselineMaxOperations(this::baselineMaxOperations)
                .setOnFinish(this::markForSave);
    }

    /**
     * 配方缓存的基线最大操作数：{@code 4 × max(1, speed) × 2^speed}。
     * 使用当前升级动态计算，避免世界重载后忘记重算。
     */
    private int baselineMaxOperations() {
        int speed = upgradeComponent == null ? 0 : Math.max(0, upgradeComponent.getUpgrades(Upgrade.SPEED));
        double operations = 4.0D * Math.max(1, speed) * Math.pow(2.0D, speed);
        if (!(operations < Integer.MAX_VALUE)) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, (int) operations);
    }

    private long chemicalInputTankCapacity() {
        return Math.max(1L, MPPLConfig.LARGE_CHEMICAL_WASHER_CHEMICAL_INPUT_TANK_CAPACITY.get());
    }

    private int fluidTankCapacity() {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE,
                MPPLConfig.LARGE_CHEMICAL_WASHER_FLUID_TANK_CAPACITY.get()));
    }

    private long outputTankCapacity() {
        return Math.max(1L, MPPLConfig.LARGE_CHEMICAL_WASHER_OUTPUT_TANK_CAPACITY.get());
    }

    public BasicFluidTank getFluidTank() {
        return fluidTank;
    }

    public IChemicalTank getInputTank() {
        return inputTank;
    }

    public IChemicalTank getOutputTank() {
        return outputTank;
    }

    public MachineEnergyContainer<TileEntityLargeChemicalWasher> getEnergyContainer() {
        return energyContainer;
    }

    public long getEnergyUsed() {
        return clientEnergyUsed;
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableLong.create(this::getEnergyUsed, value -> clientEnergyUsed = value));
    }

    @Override
    public int getRedstoneLevel() {
        return inputTank == null ? 0
                : MekanismUtils.redstoneLevelFromContents(inputTank.getStored(), inputTank.getCapacity());
    }

    @Override
    protected boolean makesComparatorDirty(ContainerType<?, ?, ?> type) {
        return type == ContainerType.CHEMICAL || type == ContainerType.FLUID;
    }

    // ---------------------------------------------------------------------
    // 端口能力
    // ---------------------------------------------------------------------

    private enum PortType {
        NONE, FLUID_INPUT, CHEMICAL_INPUT, CHEMICAL_OUTPUT, ENERGY
    }

    private PortType portType(Vec3i offset, Direction side) {
        if (offset == null || side == null) {
            return PortType.NONE;
        }
        Direction facing = LargeAsyncGeometry.facing(getBlockState());
        int[] localXZ = LargeAsyncGeometry.toLocal(facing, offset.getX(), offset.getZ());
        int localX = localXZ[0];
        int localY = offset.getY();
        int localZ = localXZ[1];
        Direction front = LargeAsyncGeometry.front(facing);
        Direction back = LargeAsyncGeometry.back(facing);
        Direction left = LargeAsyncGeometry.left(facing);
        Direction right = LargeAsyncGeometry.right(facing);

        // 左面正中：液体输入。
        if (localX == -1 && localY == 1 && localZ == 0 && side == left) {
            return PortType.FLUID_INPUT;
        }
        // 右面正中：化学品输入。
        if (localX == 1 && localY == 1 && localZ == 0 && side == right) {
            return PortType.CHEMICAL_INPUT;
        }
        // 正面底部中心：化学品输出。
        if (localX == 0 && localY == 0 && localZ == -1 && side == front) {
            return PortType.CHEMICAL_OUTPUT;
        }
        // 背面底部中心：能量输入。
        if (localX == 0 && localY == 0 && localZ == 1 && side == back) {
            return PortType.ENERGY;
        }
        return PortType.NONE;
    }

    @Override
    public <T> T getOffsetCapabilityIfEnabled(BlockCapability<T, Direction> capability,
                                              Direction side, Vec3i offset) {
        PortType port = portType(offset, side);
        if (port == PortType.FLUID_INPUT && capability == Capabilities.FLUID.block()) {
            @SuppressWarnings("unchecked")
            T result = (T) fluidInputPortHandler();
            return result;
        }
        if (port == PortType.CHEMICAL_INPUT && capability == Capabilities.CHEMICAL.block()) {
            @SuppressWarnings("unchecked")
            T result = (T) chemicalInputPortHandler();
            return result;
        }
        if (port == PortType.CHEMICAL_OUTPUT && capability == Capabilities.CHEMICAL.block()) {
            @SuppressWarnings("unchecked")
            T result = (T) chemicalOutputPortHandler();
            return result;
        }
        if (port == PortType.ENERGY && EnergyCompatUtils.isEnergyCapability(capability)) {
            @SuppressWarnings("unchecked")
            T result = (T) EnergyCompatUtils.wrapStrictEnergyHandler(capability, energyPortHandler());
            return result;
        }
        return null;
    }

    @Override
    public boolean isOffsetCapabilityDisabled(BlockCapability<?, Direction> capability,
                                              Direction side, Vec3i offset) {
        PortType port = portType(offset, side);
        if (port == PortType.NONE) {
            return true;
        }
        if (capability == Capabilities.FLUID.block()) {
            return port != PortType.FLUID_INPUT;
        }
        if (capability == Capabilities.CHEMICAL.block()) {
            return port != PortType.CHEMICAL_INPUT && port != PortType.CHEMICAL_OUTPUT;
        }
        if (EnergyCompatUtils.isEnergyCapability(capability)) {
            return port != PortType.ENERGY;
        }
        return true;
    }

    private IFluidHandler fluidInputPortHandler() {
        if (fluidInputPortHandler == null) {
            fluidInputPortHandler = new FluidInputPortHandler();
        }
        return fluidInputPortHandler;
    }

    private IChemicalHandler chemicalInputPortHandler() {
        if (chemicalInputPortHandler == null) {
            chemicalInputPortHandler = new ChemicalInputPortHandler();
        }
        return chemicalInputPortHandler;
    }

    private IChemicalHandler chemicalOutputPortHandler() {
        if (chemicalOutputPortHandler == null) {
            chemicalOutputPortHandler = new ChemicalOutputPortHandler();
        }
        return chemicalOutputPortHandler;
    }

    private IStrictEnergyHandler energyPortHandler() {
        if (energyPortHandler == null) {
            energyPortHandler = new EnergyPortHandler();
        }
        return energyPortHandler;
    }

    private final class FluidInputPortHandler implements IFluidHandler {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return fluidTank.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return fluidTank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return fluidTank.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            FluidStack remainder = fluidTank.insert(resource.copy(),
                    action == FluidAction.EXECUTE ? Action.EXECUTE : Action.SIMULATE,
                    AutomationType.EXTERNAL);
            return resource.getAmount() - remainder.getAmount();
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

    private final class ChemicalInputPortHandler implements IChemicalHandler {

        @Override
        public int getChemicalTanks() {
            return 1;
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            return inputTank.getStack();
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            inputTank.setStackUnchecked(stack);
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            return inputTank.getCapacity();
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            return inputTank.isValid(stack);
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            return inputTank.insert(stack, action, AutomationType.EXTERNAL);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            return ChemicalStack.EMPTY;
        }
    }

    private final class ChemicalOutputPortHandler implements IChemicalHandler {

        @Override
        public int getChemicalTanks() {
            return 1;
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            return outputTank.getStack();
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            outputTank.setStackUnchecked(stack);
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            return outputTank.getCapacity();
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            return outputTank.isValid(stack);
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            return stack;
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            return outputTank.extract(amount, action, AutomationType.EXTERNAL);
        }
    }

    private final class EnergyPortHandler implements IStrictEnergyHandler {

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
            return energyContainer == null ? 0L
                    : energyContainer.insert(amount, action, AutomationType.EXTERNAL);
        }

        @Override
        public long extractEnergy(int container, long amount, Action action) {
            return energyContainer == null ? 0L
                    : energyContainer.extract(amount, action, AutomationType.EXTERNAL);
        }
    }
}
