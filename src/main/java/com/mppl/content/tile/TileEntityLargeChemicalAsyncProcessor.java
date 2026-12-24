package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.integration.energy.EnergyCompatUtils;
import mekanism.common.tile.interfaces.IBoundingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * 大型化学品异步处理工厂（3×3×3；端口仍位于下两层，顶层为结构层）。
 *
 * <p>控制器在结构底面中心。控制器自身提供与固定端口一致的化学品/能量能力（供 Jade 与相邻自动化读取/交互），
 * 同时仍由 {@code AttributeHasBounding} 生成的 bounding block 通过
 * {@link IBoundingBlock#getOffsetCapabilityIfEnabled} 按端口位置暴露：</p>
 * <ul>
 *   <li>背面 3×2 六个化学品输入面；</li>
 *   <li>左右两侧底部前/后共四个化学品输入面，中间各一个能量输入面；</li>
 *   <li>正面底部中心一个化学品输出面（与后侧输入面合计 10 个化学品输入口）。</li>
 * </ul>
 *
 * <p>所有输入口都是“通用端口”：每个输入面都能向当前变体允许的任意输入罐投料，不做固定端口→罐映射。
 * 所有端口均不做侧配置；端口能力会按世界朝向从控制器四向旋转计算。</p>
 */
public class TileEntityLargeChemicalAsyncProcessor extends TileEntityChemicalAsyncProcessor implements IBoundingBlock {

    private IChemicalHandler inputPortHandler;
    private IChemicalHandler outputPortHandler;
    private IStrictEnergyHandler energyPortHandler;

    public TileEntityLargeChemicalAsyncProcessor(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    public TileEntityLargeChemicalAsyncProcessor(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected boolean exposesIntermediateDisplayTanks() {
        return true;
    }

    /**
     * 对齐 MekMM 大型化学灌注器的缓存配方速度：
     * {@code baseOperations = 4 × max(1, 速度升级数)}，再乘小型机共用的 {@code 2^速度升级数}。
     * 因此 8 次速度升级时相对小型机基础值为 4×8×2^8 = 8192 倍；无速度升级时为 4 倍。
     * 配置项 largeChemicalAsyncSpeedMultiplier 是其中的 baseOperations 常数（默认 4.0）。
     */
    @Override
    protected double speedUpgradeFactor() {
        int speedUpgrades = getComponent().getUpgrades(mekanism.api.Upgrade.SPEED);
        double baseOperations = MPPLConfig.largeChemicalAsyncSpeedMultiplier()
                * Math.max(1, speedUpgrades);
        double factor = super.speedUpgradeFactor() * baseOperations;
        if (!Double.isFinite(factor) || factor <= 0.0D) {
            return 1.0D;
        }
        return Math.min(MAX_SPEED_FACTOR, factor);
    }

    @Override
    protected long inputTankCapacity() {
        return MPPLConfig.LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY.get();
    }

    @Override
    protected long intermediateTankCapacity() {
        return MPPLConfig.LARGE_CHEMICAL_ASYNC_INPUT_TANK_CAPACITY.get();
    }

    @Override
    protected long outputTankCapacity() {
        return MPPLConfig.LARGE_CHEMICAL_ASYNC_OUTPUT_TANK_CAPACITY.get();
    }

    private enum PortType {
        NONE, INPUT, OUTPUT, ENERGY
    }

    /**
     * 按 bounding 块相对控制器的偏移与查询面判断端口类型。
     * 10.7.19 的 TileEntityBoundingBlock 回调传的是“该块 - 控制器”的世界偏移
     * （boundingPos - mainPos），不是反方向。
     */
    private PortType portType(Vec3i offset, Direction side) {
        if (offset == null || side == null) {
            return PortType.NONE;
        }
        Direction facing = LargeAsyncGeometry.facing(getBlockState());
        int worldDx = offset.getX();
        int worldDy = offset.getY();
        int worldDz = offset.getZ();
        int[] localXZ = LargeAsyncGeometry.toLocal(facing, worldDx, worldDz);
        int localX = localXZ[0];
        int localY = worldDy;
        int localZ = localXZ[1];
        Direction front = LargeAsyncGeometry.front(facing);
        Direction back = LargeAsyncGeometry.back(facing);
        Direction left = LargeAsyncGeometry.left(facing);
        Direction right = LargeAsyncGeometry.right(facing);

        // 正面底部中心输出。
        if (localX == 0 && localY == 0 && localZ == -1 && side == front) {
            return PortType.OUTPUT;
        }
        // 背面 3×2 六个输入面。
        if (localZ == 1 && localY >= 0 && localY <= 1
                && localX >= -1 && localX <= 1 && side == back) {
            return PortType.INPUT;
        }
        // 左右两侧底部前/后化学品输入面；两个后角与背面下方共用块，但各有自己的侧面输入面。
        if (localY == 0 && (localZ == -1 || localZ == 1)) {
            if (localX == -1 && side == left) {
                return PortType.INPUT;
            }
            if (localX == 1 && side == right) {
                return PortType.INPUT;
            }
        }
        // 左右两侧底部中间能量输入面。
        if (localY == 0 && localZ == 0) {
            if (localX == -1 && side == left) {
                return PortType.ENERGY;
            }
            if (localX == 1 && side == right) {
                return PortType.ENERGY;
            }
        }
        return PortType.NONE;
    }

    @Override
    public <T> T getOffsetCapabilityIfEnabled(BlockCapability<T, Direction> capability,
                                              Direction side, Vec3i offset) {
        PortType port = portType(offset, side);
        if (port == PortType.INPUT && capability == Capabilities.CHEMICAL.block()) {
            @SuppressWarnings("unchecked")
            T result = (T) inputPortHandler();
            return result;
        }
        if (port == PortType.OUTPUT && capability == Capabilities.CHEMICAL.block()) {
            @SuppressWarnings("unchecked")
            T result = (T) outputPortHandler();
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
        if (capability == Capabilities.CHEMICAL.block()) {
            return port != PortType.INPUT && port != PortType.OUTPUT;
        }
        if (EnergyCompatUtils.isEnergyCapability(capability)) {
            return port != PortType.ENERGY;
        }
        return true;
    }

    private IChemicalHandler inputPortHandler() {
        if (inputPortHandler == null) {
            inputPortHandler = new MultiTankPortHandler(false);
        }
        return inputPortHandler;
    }

    private IChemicalHandler outputPortHandler() {
        if (outputPortHandler == null) {
            outputPortHandler = new MultiTankPortHandler(true);
        }
        return outputPortHandler;
    }

    private IStrictEnergyHandler energyPortHandler() {
        if (energyPortHandler == null) {
            energyPortHandler = new EnergyPortHandler();
        }
        return energyPortHandler;
    }

    /**
     * 输入端口：暴露全部 10 个输入罐，自动选择接受当前化学品的罐；只允许注入，不暴露输入罐抽取。
     * 输出端口：只暴露输出罐，只允许抽取。
     */
    private final class MultiTankPortHandler implements IChemicalHandler {
        private final boolean output;

        private MultiTankPortHandler(boolean output) {
            this.output = output;
        }

        private IChemicalTank tank(int index) {
            if (output) {
                return index == 0 ? getOutputTank() : null;
            }
            IChemicalTank[] tanks = getInputTanks();
            return tanks == null || index < 0 || index >= tanks.length ? null : tanks[index];
        }

        @Override
        public int getChemicalTanks() {
            return output ? 1 : (getInputTanks() == null ? 0 : getInputTanks().length);
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            IChemicalTank handler = tank(tank);
            return handler == null ? ChemicalStack.EMPTY : handler.getStack();
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            IChemicalTank handler = tank(tank);
            if (handler != null) {
                handler.setStackUnchecked(stack);
            }
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            IChemicalTank handler = tank(tank);
            return handler == null ? 0L : handler.getCapacity();
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            IChemicalTank handler = tank(tank);
            return handler != null && handler.isValid(stack);
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            if (output) {
                return stack;
            }
            IChemicalTank handler = tank(tank);
            return handler == null ? stack : handler.insert(stack, action, AutomationType.EXTERNAL);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            if (!output) {
                return ChemicalStack.EMPTY;
            }
            IChemicalTank handler = tank(tank);
            return handler == null ? ChemicalStack.EMPTY
                    : handler.extract(amount, action, AutomationType.EXTERNAL);
        }
    }

    private final class EnergyPortHandler implements IStrictEnergyHandler {

        @Override
        public int getEnergyContainerCount() {
            return 1;
        }

        @Override
        public long getEnergy(int container) {
            return getEnergyContainer() == null ? 0L : getEnergyContainer().getEnergy();
        }

        @Override
        public void setEnergy(int container, long energy) {
            if (getEnergyContainer() != null) {
                getEnergyContainer().setEnergy(energy);
            }
        }

        @Override
        public long getMaxEnergy(int container) {
            return getEnergyContainer() == null ? 0L : getEnergyContainer().getMaxEnergy();
        }

        @Override
        public long getNeededEnergy(int container) {
            return getEnergyContainer() == null ? 0L : getEnergyContainer().getNeeded();
        }

        @Override
        public long insertEnergy(int container, long amount, Action action) {
            return getEnergyContainer() == null ? 0L
                    : getEnergyContainer().insert(amount, action, AutomationType.EXTERNAL);
        }

        @Override
        public long extractEnergy(int container, long amount, Action action) {
            return getEnergyContainer() == null ? 0L
                    : getEnergyContainer().extract(amount, action, AutomationType.EXTERNAL);
        }
    }
}
