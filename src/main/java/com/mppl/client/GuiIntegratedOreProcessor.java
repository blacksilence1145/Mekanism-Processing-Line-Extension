package com.mppl.client;

import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import com.mppl.inventory.IntegratedOreProcessorContainer;
import com.mppl.inventory.slot.IntegratedSlot;
import com.mppl.inventory.slot.PanelContainerSlot;
import com.mppl.inventory.slot.ScrollableOutputContainerSlot;
import com.mppl.network.IntegratedDiagnosticsRequestPayload;
import com.mppl.registration.MPPLRegistration;
import com.mppl.util.MPPLText;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.bar.GuiChemicalBar;
import mekanism.client.gui.element.bar.GuiFluidBar;
import mekanism.client.gui.element.bar.GuiTankBar;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.tile.component.config.DataType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 集成矿物处理系统的 U 形链式 GUI。
 *
 * <p>上排：矿输入 + 缓存 1–5；下排从右到左：缓存 6–9 + 单个成品输出 + 绿色输电口。
 * 下排 6–10 相对上排左移 25px，形成半格错位。机器模式下只把 1–10 产物槽就地替换成
 * 对应阶段的机器槽，其余链、箭头、催化剂 bar 和 9×n 输出缓存都保留。</p>
 */
public class GuiIntegratedOreProcessor extends GuiMekanismTile<TileEntityIntegratedOreProcessor,
        IntegratedOreProcessorContainer> implements ScrollableOutputContainerSlot.Viewport {

    private static final ResourceLocation PLUS_OVERLAY =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/overlay_plus.png");
    private static final int INACTIVE_TINT = 0x88202020;
    /** 水平催化剂短 bar 宽 30px、高 3px，居中在对应 progress 箭头上方。 */
    private static final int CATALYST_BAR_WIDTH = 30;
    private static final int CATALYST_BAR_HEIGHT = 3;
    /** 第 6 步的水是唯一竖直催化剂 bar，贴在 L 箭头的右侧。 */
    private static final int WATER_BAR_WIDTH = 4;
    private static final int WATER_BAR_HEIGHT = 30;
    private static final int MACHINE_BUTTON_X = TileEntityIntegratedOreProcessor.GUI_WIDTH - 78;
    private static final int MACHINE_BUTTON_Y = 6;
    private static final int MACHINE_BUTTON_WIDTH = 64;
    private static final int MACHINE_BUTTON_HEIGHT = 16;
    /** 9×n 输出缓存右侧的纵向滑块：轨道与两行缓存等高。 */
    private static final int OUTPUT_SCROLLBAR_X = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X
            + TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS * 18 + 4;
    private static final int OUTPUT_SCROLLBAR_Y = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y;
    private static final int OUTPUT_SCROLLBAR_WIDTH = 8;
    private static final int OUTPUT_SCROLLBAR_HEIGHT =
            TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS * 18;
    private static final int OUTPUT_SCROLLBAR_MIN_THUMB = 8;

    /** 各阶段进度箭头：上排右向、右端 INSTALLING 拐角、下排左向。 */
    private static final ProgressType[] ARROW_TYPES = {
            ProgressType.SMALL_RIGHT, ProgressType.SMALL_RIGHT, ProgressType.SMALL_RIGHT,
            ProgressType.SMALL_RIGHT, ProgressType.SMALL_RIGHT,
            ProgressType.INSTALLING,
            ProgressType.SMALL_LEFT, ProgressType.SMALL_LEFT, ProgressType.SMALL_LEFT,
            ProgressType.SMALL_LEFT
    };
    /**
     * 阶段 2–10 整体比阶段 1 右移 4px，为 1 号等离子体缓存 gauge 与其后的箭头留出 4px 间距。
     * 旧布局中 gauge 元素宽 18px（x60..78），箭头从 x78 开始，实际是 0px 间隙。
     */
    private static final int[] ARROW_X = {29, 82, 132, 182, 233, 264, 208, 157, 107, 57};
    private static final int[] ARROW_Y = {45, 45, 45, 45, 45, 77, 83, 83, 83, 83};
    private static final int[] ARROW_WIDTH = {28, 28, 28, 28, 28, 10, 28, 28, 28, 28};
    private static final int[] ARROW_HEIGHT = {8, 8, 8, 8, 8, 14, 8, 8, 8, 8};
    /** 竖直水 bar 放在 L 箭头（第 6 阶段）右边，垂直居中于该箭头。 */
    private static final int WATER_BAR_X = ARROW_X[5] + ARROW_WIDTH[5] + 3;
    private static final int WATER_BAR_Y = ARROW_Y[5] - 9;

    /** 催化剂短 bar：fluid=是否流体，stage=阶段，tank=外部罐索引，x/y=GUI 坐标，vertical=是否竖直。 */
    private record CatalystSpec(boolean fluid, int stage, int tankIndex, int x, int y, boolean vertical) {
    }

    private static final CatalystSpec[] CATALYST_BARS = {
            new CatalystSpec(false, 1, 0, ARROW_X[0] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_Y, false),
            new CatalystSpec(false, 3, 1, ARROW_X[2] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_Y, false),
            new CatalystSpec(false, 4, 2, ARROW_X[3] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_STACKED_TOP_Y, false),
            new CatalystSpec(true, 4, 0, ARROW_X[3] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_STACKED_BOTTOM_Y, false),
            new CatalystSpec(false, 5, 3, ARROW_X[4] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_STACKED_TOP_Y, false),
            new CatalystSpec(false, 5, 6, ARROW_X[4] - 1,
                    TileEntityIntegratedOreProcessor.TOP_CATALYST_STACKED_BOTTOM_Y, false),
            new CatalystSpec(true, 6, 1, WATER_BAR_X, WATER_BAR_Y, true),
            new CatalystSpec(false, 8, 4, ARROW_X[7] - 1,
                    TileEntityIntegratedOreProcessor.BOTTOM_CATALYST_Y, false),
            new CatalystSpec(false, 9, 5, ARROW_X[8] - 1,
                    TileEntityIntegratedOreProcessor.BOTTOM_CATALYST_Y, false)
    };

    private enum View { PRODUCTS, MACHINES, ORDERS, DIAGNOSTICS }

    private static final int DIAGNOSTICS_VISIBLE_LINES = 14;

    /** 产物/机器/订单视图共用的主链 GUI 元素（只在产物与机器视图显示）。 */
    private final List<GuiElement> chainElements = new ArrayList<>();
    /** 产物视图：化学产物 gauge 和产物物品槽的 GUI 元素（机器视图隐藏）。 */
    private final List<GuiElement> productElements = new ArrayList<>();
    /** 机器视图：十个阶段机器槽的 GUI 槽框。 */
    private final List<GuiElement> machineElements = new ArrayList<>();
    /** 订单视图：九个订单槽的 GUI 槽框。 */
    private final List<GuiElement> orderElements = new ArrayList<>();
    private MekanismButton machineButton;
    private View view = View.PRODUCTS;
    private int diagnosticsTick;
    private int diagnosticsScroll;
    private List<Component> diagnosticsLines = List.of();
    private int outputScrollRow;
    private boolean outputScrollbarDragging;
    private boolean outputViewportBound;
    private ScrollableOutputContainerSlot[] outputBufferSlots;

    public GuiIntegratedOreProcessor(IntegratedOreProcessorContainer container,
                                     Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = TileEntityIntegratedOreProcessor.GUI_WIDTH;
        this.imageHeight = TileEntityIntegratedOreProcessor.GUI_HEIGHT;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        bindOutputViewport();
        super.init();
        bindPanelSlots();
        applyView();
    }

    /** 把阶段产物槽/机器槽的客户端活动状态绑定到当前视图；服务端不绑定，保持默认活动。 */
    private void bindPanelSlots() {
        for (Slot slot : menu.slots) {
            if (slot instanceof PanelContainerSlot panelSlot) {
                switch (panelSlot.getPanel()) {
                    case ALWAYS -> panelSlot.bindActiveSupplier(
                            () -> view == View.PRODUCTS || view == View.MACHINES);
                    case PRODUCT -> panelSlot.bindActiveSupplier(() -> view == View.PRODUCTS);
                    case MACHINES -> panelSlot.bindActiveSupplier(() -> view == View.MACHINES);
                    case ORDER -> panelSlot.bindActiveSupplier(() -> view == View.ORDERS);
                }
            }
        }
    }

    /** 玩家物品栏标签删除；标题由本类单独绘制保留。 */
    @Override
    protected void renderInventoryText(GuiGraphics graphics) {
    }

    @Override
    protected void renderInventoryText(GuiGraphics graphics, int xOffset) {
    }

    private void bindOutputViewport() {
        if (outputViewportBound) {
            return;
        }
        int bufferSlots = tile.getOutputBufferRows() * TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS;
        outputBufferSlots = new ScrollableOutputContainerSlot[bufferSlots];
        for (Slot slot : menu.slots) {
            if (slot instanceof ScrollableOutputContainerSlot scrollable) {
                scrollable.bindViewport(this);
                int index = scrollable.getBufferRow()
                        * TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS + scrollable.getBufferColumn();
                if (index >= 0 && index < outputBufferSlots.length) {
                    outputBufferSlots[index] = scrollable;
                }
            }
        }
        outputViewportBound = true;
    }

    @Override
    protected void addGuiElements() {
        chainElements.clear();
        productElements.clear();
        machineElements.clear();
        orderElements.clear();
        super.addGuiElements();

        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(),
                TileEntityIntegratedOreProcessor.ENERGY_BAR_X,
                TileEntityIntegratedOreProcessor.ENERGY_BAR_Y,
                TileEntityIntegratedOreProcessor.ENERGY_BAR_HEIGHT);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        chainElements.add(addRenderableWidget(powerBar));
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));

        // 三个内部化学品中间产物仍留在 U 形链中。
        addInternalChemicalCache(0, 0); // plasma（上排，第 1 步）
        addInternalChemicalCache(1, 4); // dirty slurry（上排，第 5 步）
        addInternalChemicalCache(2, 5); // clean slurry（下排，第 6 步）

        for (CatalystSpec catalyst : CATALYST_BARS) {
            GuiElement bar;
            if (catalyst.vertical()) {
                bar = fluidBar(catalyst.tankIndex(), catalyst.x(), catalyst.y(),
                        WATER_BAR_WIDTH, WATER_BAR_HEIGHT, false);
            } else {
                bar = catalyst.fluid()
                        ? fluidBar(catalyst.tankIndex(), catalyst.x(), catalyst.y())
                        : chemicalBar(catalyst.tankIndex(), catalyst.x(), catalyst.y());
            }
            chainElements.add(addRenderableWidget(bar));
        }
        addProgressArrows();
        machineButton = addRenderableWidget(new MekanismButton(this,
                MACHINE_BUTTON_X, MACHINE_BUTTON_Y, MACHINE_BUTTON_WIDTH, MACHINE_BUTTON_HEIGHT,
                Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.machines"),
                (element, mouseX, mouseY) -> {
                    setMachineView(!isMachineView());
                    return true;
                }));
        addRenderableWidget(new MekanismButton(this, 8, 153, 56, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.products"),
                (element, mouseX, mouseY) -> {
                    setView(View.PRODUCTS);
                    return true;
                }));
        addRenderableWidget(new MekanismButton(this, 8, 171, 56, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.orders"),
                (element, mouseX, mouseY) -> {
                    setView(View.ORDERS);
                    return true;
                }));
        addRenderableWidget(new MekanismButton(this, 8, 189, 56, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.stats"),
                (element, mouseX, mouseY) -> {
                    setView(View.DIAGNOSTICS);
                    return true;
                }));
        addSlots();
    }

    private void addProgressArrows() {
        for (int stage = 1; stage <= TileEntityIntegratedOreProcessor.STAGE_COUNT; stage++) {
            final int captured = stage;
            var handler = MPPLGuiHelper.progressHandler(
                    () -> tile.getStageProgressPercent(captured), () -> 100);
            var progress = stage == 6
                    ? MPPLGuiHelper.installingProgress(this, handler, ARROW_X[stage - 1], ARROW_Y[stage - 1])
                    : MPPLGuiHelper.progress(this, handler, ARROW_TYPES[stage - 1],
                    ARROW_X[stage - 1], ARROW_Y[stage - 1]);
            chainElements.add(addRenderableWidget(progress));
        }
    }

    /**
     * 客户端本地罐列表，顺序必须与服务端化学能力一致：7 个外部罐 + 3 个内部缓存罐。
     * gauge 的 TankInfoProvider 用 indexOf(主罐) 计算滴管包里的罐索引；不能用
     * {@code tile.getChemicalTanks(null)}，因为服务端空方向列表里内部罐已被换成滴管专用视图。
     */
    private List<IChemicalTank> allChemicalTanks() {
        List<IChemicalTank> tanks = new ArrayList<>(TileEntityIntegratedOreProcessor.EXTERNAL_CHEMICAL_COUNT + 3);
        for (int i = 0; i < TileEntityIntegratedOreProcessor.EXTERNAL_CHEMICAL_COUNT; i++) {
            IChemicalTank tank = tile.getExternalChemicalTank(i);
            if (tank != null) {
                tanks.add(tank);
            }
        }
        for (int i = 0; i < 3; i++) {
            IChemicalTank tank = tile.getInternalChemicalTank(i);
            if (tank != null) {
                tanks.add(tank);
            }
        }
        return tanks;
    }

    private void addInternalChemicalCache(int tankIndex, int stageIndex) {
        int x = TileEntityIntegratedOreProcessor.STAGE_PRODUCT_X[stageIndex];
        int y = TileEntityIntegratedOreProcessor.STAGE_PRODUCT_Y[stageIndex];
        productElements.add(addRenderableWidget(new GuiChemicalGauge(
                () -> tile.getInternalChemicalTank(tankIndex),
                this::allChemicalTanks,
                GaugeType.get(GaugeInfo.RED, GaugeOverlay.SMALL),
                this, x, y) {
            @Override
            public int getScaledLevel() {
                int scaled = super.getScaledLevel();
                IChemicalTank tank = tile.getInternalChemicalTank(tankIndex);
                // 内部罐容量随 P_min 动态变化；像 650 mB 等离子体可能只占极小比例，原版会画成
                // 0px，看起来像空罐。只要非空至少显示 1px，精确数值仍由悬浮提示给出。
                return scaled == 0 && tank != null && !tank.getStack().isEmpty() ? 1 : scaled;
            }
        }));
    }

    /** 与工厂底部同款的横 bar：无边框、无刻度，仅底槽 + 内容物颜色填充。 */
    private GuiChemicalBar chemicalBar(int tankIndex, int x, int y) {
        return new GuiChemicalBar(this, new GuiTankBar.TankInfoProvider<ChemicalStack>() {
            @Override
            public ChemicalStack getStack() {
                IChemicalTank tank = tile.getExternalChemicalTank(tankIndex);
                return tank == null ? ChemicalStack.EMPTY : tank.getStack();
            }

            @Override
            public int getTankIndex() {
                return tankIndex;
            }

            @Override
            public double getLevel() {
                IChemicalTank tank = tile.getExternalChemicalTank(tankIndex);
                return tank == null || tank.getCapacity() <= 0 ? 0
                        : (double) tank.getStack().getAmount() / tank.getCapacity();
            }

            @Override
            public Component getTooltip() {
                IChemicalTank tank = tile.getExternalChemicalTank(tankIndex);
                return tank == null ? Component.empty() : MPPLText.chemicalTooltip(tank.getStack());
            }
        }, x, y, CATALYST_BAR_WIDTH, CATALYST_BAR_HEIGHT, true) {
            @Override
            public Optional<?> getIngredient(double mouseX, double mouseY) {
                // 与工厂底部 bar 一致：不叠加 JEI ingredient 提示。
                return Optional.empty();
            }
        };
    }

    private GuiFluidBar fluidBar(int tankIndex, int x, int y) {
        return fluidBar(tankIndex, x, y, CATALYST_BAR_WIDTH, CATALYST_BAR_HEIGHT, true);
    }

    private GuiFluidBar fluidBar(int tankIndex, int x, int y, int width, int height, boolean horizontal) {
        return new GuiFluidBar(this, new GuiTankBar.TankInfoProvider<FluidStack>() {
            @Override
            public FluidStack getStack() {
                IExtendedFluidTank tank = tile.getExternalFluidTank(tankIndex);
                return tank == null ? FluidStack.EMPTY : tank.getFluid();
            }

            @Override
            public int getTankIndex() {
                return tankIndex;
            }

            @Override
            public double getLevel() {
                IExtendedFluidTank tank = tile.getExternalFluidTank(tankIndex);
                return tank == null || tank.getCapacity() <= 0 ? 0
                        : (double) tank.getFluidAmount() / tank.getCapacity();
            }

            @Override
            public Component getTooltip() {
                IExtendedFluidTank tank = tile.getExternalFluidTank(tankIndex);
                return tank == null ? Component.empty() : MPPLText.fluidTooltip(tank.getFluid());
            }
        }, x, y, width, height, horizontal) {
            @Override
            public Optional<?> getIngredient(double mouseX, double mouseY) {
                return Optional.empty();
            }
        };
    }

    /**
     * 复制 Mekanism 的普通槽位框创建逻辑，但跳过 9×n 输出缓存区的虚拟槽；
     * 这些槽的蓝色框和物品由本类在 drawOutputBuffer 中按当前滚动位置绘制。
     */
    @Override
    protected void addSlots() {
        int size = menu.slots.size();
        for (int i = 0; i < size; i++) {
            Slot slot = menu.slots.get(i);
            if (slot instanceof ScrollableOutputContainerSlot) {
                continue;
            }
            if (slot instanceof InventoryContainerSlot inventorySlot) {
                ContainerSlotType slotType = inventorySlot.getSlotType();
                DataType dataType = findDataType(inventorySlot);
                SlotType renderSlotType;
                if (dataType != null) {
                    renderSlotType = SlotType.get(dataType);
                } else if (slotType == ContainerSlotType.INPUT || slotType == ContainerSlotType.OUTPUT
                        || slotType == ContainerSlotType.EXTRA) {
                    renderSlotType = SlotType.NORMAL;
                } else if (slotType == ContainerSlotType.POWER) {
                    renderSlotType = SlotType.POWER;
                } else if (slotType == ContainerSlotType.NORMAL || slotType == ContainerSlotType.VALIDITY) {
                    renderSlotType = SlotType.NORMAL;
                } else {
                    continue;
                }
                GuiSlot guiSlot = new GuiSlot(renderSlotType, this, slot.x - 1, slot.y - 1);
                inventorySlot.addWarnings(guiSlot);
                SlotOverlay overlay = inventorySlot.getSlotOverlay();
                if (overlay != null) {
                    guiSlot.with(overlay);
                }
                if (slotType == ContainerSlotType.VALIDITY) {
                    int menuIndex = i;
                    guiSlot.validity(() -> checkValidity(menuIndex));
                }
                addRenderableWidget(guiSlot);
                trackSlotFrame(slot, guiSlot);
            } else {
                addRenderableWidget(new GuiSlot(SlotType.NORMAL, this, slot.x - 1, slot.y - 1));
            }
        }
    }

    private void trackSlotFrame(Slot slot, GuiSlot guiSlot) {
        if (slot instanceof PanelContainerSlot panelSlot) {
            switch (panelSlot.getPanel()) {
                case PRODUCT -> productElements.add(guiSlot);
                case MACHINES -> machineElements.add(guiSlot);
                case ORDER -> orderElements.add(guiSlot);
                case ALWAYS -> chainElements.add(guiSlot);
            }
        } else if (isEnergySlot(slot)) {
            // 原版能量槽是普通 InventoryContainerSlot，不是 PanelContainerSlot；
            // 仍绑定到链视图，订单/诊断视图会隐藏其槽框。
            chainElements.add(guiSlot);
        }
    }

    private boolean isEnergySlot(Slot slot) {
        return slot instanceof InventoryContainerSlot inventorySlot
                && inventorySlot.getInventorySlot() == tile.getEnergySlot();
    }

    /** 供渲染 mixin 判断是否应跳过能量槽物品绘制。 */
    public boolean shouldHideSlot(Slot slot) {
        return (view == View.ORDERS || view == View.DIAGNOSTICS) && isEnergySlot(slot);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
        if (shouldHideSlot(slot)) {
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (shouldHideSlot(slot)) {
            return;
        }
        super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
    }

    private void setView(View newView) {
        if (newView == null) {
            newView = View.PRODUCTS;
        }
        if (this.view != newView) {
            this.hoveredSlot = null;
            if (newView == View.DIAGNOSTICS) {
                diagnosticsScroll = 0;
                diagnosticsTick = 0;
            }
        }
        this.view = newView;
        applyView();
    }

    private void applyView() {
        boolean chainVisible = view == View.PRODUCTS || view == View.MACHINES;
        for (GuiElement element : chainElements) {
            element.visible = chainVisible;
        }
        for (GuiElement element : productElements) {
            element.visible = view == View.PRODUCTS;
        }
        for (GuiElement element : machineElements) {
            element.visible = view == View.MACHINES;
        }
        for (GuiElement element : orderElements) {
            element.visible = view == View.ORDERS;
        }
        if (machineButton != null) {
            machineButton.setMessage(Component.translatable("gui." + MPPLRegistration.MODID
                    + ".integrated." + (view == View.MACHINES ? "back" : "machines")));
        }
        this.hoveredSlot = null;
    }

    /** 兼容既有自检/外部调用：产物视图 ↔ 机器视图。 */
    public void setMachineView(boolean showMachines) {
        setView(showMachines ? View.MACHINES : View.PRODUCTS);
    }

    public boolean isMachineView() {
        return view == View.MACHINES;
    }

    public void setOrderView(boolean showOrders) {
        setView(showOrders ? View.ORDERS : View.PRODUCTS);
    }

    public void setDiagnosticsView(boolean showDiagnostics) {
        setView(showDiagnostics ? View.DIAGNOSTICS : View.PRODUCTS);
    }

    public boolean isDiagnosticsView() {
        return view == View.DIAGNOSTICS;
    }

    /** 当前 9×n 输出缓存视口的第一行（供客户端自检核对滚轮/滑块状态）。 */
    public int getOutputScrollRow() {
        return outputScrollRow;
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        super.drawForegroundText(graphics, mouseX, mouseY);
        if (view == View.ORDERS) {
            drawOrderPanel(graphics);
            return;
        }
        if (view == View.DIAGNOSTICS) {
            drawDiagnosticsPanel(graphics);
            return;
        }

        int start = tile.getRouteStart();
        if (view == View.MACHINES) {
            drawEmptyModulePlus(graphics);
        }
        // 箭头、催化剂 bar 和氟石粉槽两个视图都显示，未启用阶段都要变暗。
        drawInactiveArrowsAndCatalystBars(graphics, start);
        if (view == View.MACHINES) {
            drawInactiveMachineSlots(graphics, start);
        } else {
            drawInactiveProductCaches(graphics, start);
        }
        drawOutputBuffer(graphics, mouseX, mouseY);
        drawThreadCount(graphics);
    }

    /** 9×n 输出缓存右侧空白区的“当前线程：Lx”提示；L=P_min×N_min，仅为伪多线程显示值。 */
    private void drawThreadCount(GuiGraphics graphics) {
        int x = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X
                + TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS * 18 + 14;
        int y = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y + 16;
        graphics.drawString(font, Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.threads"), x, y, 0x404040, false);
        graphics.drawString(font, tile.getLogicalThreadCount() + "x", x, y + 11, 0x404040, false);
    }

    public void applyDiagnostics(BlockPos pos, List<Component> lines) {
        if (pos == null || !tile.getBlockPos().equals(pos)) {
            return;
        }
        diagnosticsLines = lines == null ? List.of() : List.copyOf(lines);
        diagnosticsScroll = Mth.clamp(diagnosticsScroll, 0,
                Math.max(0, diagnosticsLines.size() - DIAGNOSTICS_VISIBLE_LINES));
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (view == View.DIAGNOSTICS) {
            if ((diagnosticsTick++ % 20) == 0) {
                PacketDistributor.sendToServer(
                        new IntegratedDiagnosticsRequestPayload(tile.getBlockPos()));
            }
        } else {
            diagnosticsTick = 0;
        }
    }

    private void drawDiagnosticsPanel(GuiGraphics graphics) {
        int x = 8;
        int y = 24;
        if (diagnosticsLines.isEmpty()) {
            String loading = Component.translatable("gui." + MPPLRegistration.MODID
                    + ".integrated.diag.loading").getString();
            graphics.drawString(font, loading, x, y, 0x404040, false);
            return;
        }
        int maxScroll = Math.max(0, diagnosticsLines.size() - DIAGNOSTICS_VISIBLE_LINES);
        diagnosticsScroll = Mth.clamp(diagnosticsScroll, 0, maxScroll);
        for (int i = 0; i < DIAGNOSTICS_VISIBLE_LINES; i++) {
            int index = diagnosticsScroll + i;
            if (index >= diagnosticsLines.size()) {
                break;
            }
            String text = diagnosticsLines.get(index).getString();
            graphics.drawString(font, font.plainSubstrByWidth(text, 282),
                    x, y + i * 9, 0x404040, false);
        }
        if (maxScroll > 0) {
            int barX = 296;
            int barY = 24;
            int barH = DIAGNOSTICS_VISIBLE_LINES * 9;
            graphics.fill(barX, barY, barX + 2, barY + barH, 0xFF808080);
            int thumbH = Math.max(8, barH * DIAGNOSTICS_VISIBLE_LINES / diagnosticsLines.size());
            int thumbY = barY + (barH - thumbH) * diagnosticsScroll / maxScroll;
            graphics.fill(barX, thumbY, barX + 2, thumbY + thumbH, 0xFFD0D0D0);
        }
    }

    private void drawOrderPanel(GuiGraphics graphics) {
        int x = 8;
        graphics.drawString(font, Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.order.title").getString(), x, 22, 0x404040, false);
        Component current = orderLabel(tile.getCurrentOrderStack());
        int active = tile.getActiveOrderSlot();
        var orders = tile.getOrderSlots();
        if (active >= 0 && orders != null && active < orders.length && orders[active] != null
                && orders[active].isEmpty() && !tile.getTargetEntry().isEmpty()) {
            current = Component.translatable("gui." + MPPLRegistration.MODID
                    + ".integrated.diag.clearing", current);
        }
        String currentText = Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.order.current", current).getString();
        graphics.drawString(font, font.plainSubstrByWidth(currentText, 282), x, 32, 0x404040, false);
        String nextText = Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.order.next", orderLabel(tile.getNextOrderStack())).getString();
        graphics.drawString(font, font.plainSubstrByWidth(nextText, 282), x, 42, 0x404040, false);
        int currentSlot = tile.getCurrentOrderSlotIndex();
        for (int i = 0; i < TileEntityIntegratedOreProcessor.ORDER_SLOT_COUNT; i++) {
            int slotX = TileEntityIntegratedOreProcessor.ORDER_SLOT_X + i * 18;
            graphics.drawString(font, Integer.toString(i + 1), slotX + 6, 52, 0x404040, false);
            if (i == currentSlot) {
                int slotY = TileEntityIntegratedOreProcessor.ORDER_SLOT_Y;
                graphics.fill(slotX - 2, slotY - 2, slotX + 18, slotY - 1, 0xFFFFD700);
                graphics.fill(slotX - 2, slotY + 18, slotX + 18, slotY + 19, 0xFFFFD700);
                graphics.fill(slotX - 2, slotY - 2, slotX - 1, slotY + 19, 0xFFFFD700);
                graphics.fill(slotX + 18, slotY - 2, slotX + 19, slotY + 19, 0xFFFFD700);
            }
        }
        String hint1 = Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.order.hint_slot").getString();
        graphics.drawString(font, font.plainSubstrByWidth(hint1, 282), x, 86, 0x404040, false);
        String hint2 = Component.translatable("gui." + MPPLRegistration.MODID
                + ".integrated.order.hint").getString();
        graphics.drawString(font, font.plainSubstrByWidth(hint2, 282), x, 96, 0x404040, false);
    }

    private Component orderLabel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.none");
        }
        return Component.translatable("gui." + MPPLRegistration.MODID + ".integrated.order_entry",
                stack.getHoverName(), Integer.toString(stack.getCount()));
    }

    private void drawEmptyModulePlus(GuiGraphics graphics) {
        var modules = tile.getModuleSlots();
        if (modules == null) {
            return;
        }
        for (int i = 0; i < modules.length && i < TileEntityIntegratedOreProcessor.MODULE_COUNT; i++) {
            if (modules[i] != null && modules[i].isEmpty()) {
                graphics.blit(PLUS_OVERLAY,
                        TileEntityIntegratedOreProcessor.STAGE_MACHINE_X[i],
                        TileEntityIntegratedOreProcessor.STAGE_MACHINE_Y[i],
                        0.0F, 0.0F, 18, 18, 18, 18);
            }
        }
    }

    /** 产物视图灰显：阶段产物缓存；机器视图此处隐藏。 */
    private void drawInactiveProductCaches(GuiGraphics graphics, int routeStart) {
        if (routeStart <= 1) {
            return;
        }
        for (int stage = 1; stage < routeStart && stage <= TileEntityIntegratedOreProcessor.STAGE_COUNT; stage++) {
            boolean chemical = stage == 1 || stage == 5 || stage == 6;
            fillInactive(graphics,
                    TileEntityIntegratedOreProcessor.STAGE_PRODUCT_X[stage - 1],
                    TileEntityIntegratedOreProcessor.STAGE_PRODUCT_Y[stage - 1],
                    chemical ? 16 : 18, chemical ? 28 : 18);
        }
    }

    /** 两种视图都显示：阶段箭头、催化剂 bar 和第 2 步氟石粉槽。 */
    private void drawInactiveArrowsAndCatalystBars(GuiGraphics graphics, int routeStart) {
        if (routeStart <= 1) {
            return;
        }
        for (int stage = 1; stage < routeStart && stage <= TileEntityIntegratedOreProcessor.STAGE_COUNT; stage++) {
            fillInactive(graphics,
                    ARROW_X[stage - 1], ARROW_Y[stage - 1],
                    ARROW_WIDTH[stage - 1], ARROW_HEIGHT[stage - 1]);
            for (CatalystSpec catalyst : CATALYST_BARS) {
                if (catalyst.stage() == stage) {
                    fillInactive(graphics, catalyst.x(), catalyst.y(),
                            catalyst.vertical() ? WATER_BAR_WIDTH : CATALYST_BAR_WIDTH,
                            catalyst.vertical() ? WATER_BAR_HEIGHT : CATALYST_BAR_HEIGHT);
                }
            }
            if (stage == 2) {
                fillInactive(graphics,
                        TileEntityIntegratedOreProcessor.FLUORITE_SLOT_X,
                        TileEntityIntegratedOreProcessor.FLUORITE_SLOT_Y, 18, 18);
            }
        }
    }

    /** 机器视图灰显：同阶段机器槽。 */
    private void drawInactiveMachineSlots(GuiGraphics graphics, int routeStart) {
        if (routeStart <= 1) {
            return;
        }
        for (int stage = 1; stage < routeStart && stage <= TileEntityIntegratedOreProcessor.STAGE_COUNT; stage++) {
            fillInactive(graphics,
                    TileEntityIntegratedOreProcessor.STAGE_MACHINE_X[stage - 1],
                    TileEntityIntegratedOreProcessor.STAGE_MACHINE_Y[stage - 1], 18, 18);
        }
    }

    /**
     * 9×n 输出缓存区只显示两行；帧和物品由这里直接绘画，避免把 9n 个 GUI 元素塞进 children。
     * 真正的菜单槽是我们自己的 ScrollableOutputContainerSlot，它的实际坐标/活动状态由 viewport 控制。
     */
    private void drawOutputBuffer(GuiGraphics graphics, int mouseX, int mouseY) {
        int rows = tile.getOutputBufferRows();
        for (int visibleRow = 0; visibleRow < TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS;
             visibleRow++) {
            int bufferRow = outputScrollRow + visibleRow;
            if (bufferRow >= rows) {
                continue;
            }
            int y = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y + visibleRow * 18;
            for (int col = 0; col < TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS; col++) {
                int x = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X + col * 18;
                graphics.blit(SlotType.OUTPUT.getTexture(), x - 1, y - 1,
                        0.0F, 0.0F, 18, 18, 18, 18);
                IntegratedSlot slot = tile.getOutputSlot(1 + bufferRow * 9 + col);
                if (slot != null) {
                    ItemStack stack = slot.getStack();
                    if (!stack.isEmpty()) {
                        graphics.renderItem(stack, x, y);
                        graphics.renderItemDecorations(font, stack, x, y);
                    }
                }
            }
        }

        // 虚拟槽的基类悬停判定使用固定的 Slot.x/y，滚动后可能认错具体槽位；
        // 这里按当前滚动窗口重新计算真正的可见槽，并用它驱动 tooltip 与高亮。
        ScrollableOutputContainerSlot hoveredBufferSlot = bufferSlotAt(mouseX, mouseY);
        if (hoveredBufferSlot != null) {
            hoveredSlot = hoveredBufferSlot;
            int x = hoveredBufferSlot.getActualX();
            int y = hoveredBufferSlot.getActualY();
            graphics.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
        } else if (hoveredSlot instanceof ScrollableOutputContainerSlot) {
            hoveredSlot = null;
        }
        drawOutputScrollbar(graphics, mouseX, mouseY);
    }

    private int maxOutputScroll() {
        return Math.max(0, tile.getOutputBufferRows()
                - TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS);
    }

    private int outputScrollbarThumbHeight() {
        int rows = Math.max(1, tile.getOutputBufferRows());
        int height = (int) Math.round(OUTPUT_SCROLLBAR_HEIGHT
                * (double) TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS / rows);
        return Mth.clamp(height, OUTPUT_SCROLLBAR_MIN_THUMB, OUTPUT_SCROLLBAR_HEIGHT);
    }

    private void drawOutputScrollbar(GuiGraphics graphics, int mouseX, int mouseY) {
        int maxScroll = maxOutputScroll();
        if (maxScroll <= 0) {
            return;
        }
        int x = OUTPUT_SCROLLBAR_X;
        int y = OUTPUT_SCROLLBAR_Y;
        int thumbHeight = outputScrollbarThumbHeight();
        int thumbY = y + (int) Math.round((OUTPUT_SCROLLBAR_HEIGHT - thumbHeight)
                * (outputScrollRow / (double) maxScroll));
        boolean hovered = isMouseOverOutputScrollbar(mouseX, mouseY);
        // 轨道
        graphics.fill(x, y, x + OUTPUT_SCROLLBAR_WIDTH, y + OUTPUT_SCROLLBAR_HEIGHT, 0xFF2E2E2E);
        graphics.fill(x + 1, y + 1, x + OUTPUT_SCROLLBAR_WIDTH - 1,
                y + OUTPUT_SCROLLBAR_HEIGHT - 1, 0xFF4B4B4B);
        // 滑块
        int thumbColor = hovered || outputScrollbarDragging ? 0xFFE4E4E4 : 0xFFBEBEBE;
        graphics.fill(x, thumbY, x + OUTPUT_SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xFF555555);
        graphics.fill(x + 1, thumbY + 1, x + OUTPUT_SCROLLBAR_WIDTH - 1,
                thumbY + thumbHeight - 1, thumbColor);
    }

    private boolean isMouseOverOutputScrollbar(double mouseX, double mouseY) {
        int x = leftPos + OUTPUT_SCROLLBAR_X;
        int y = topPos + OUTPUT_SCROLLBAR_Y;
        return mouseX >= x && mouseX < x + OUTPUT_SCROLLBAR_WIDTH
                && mouseY >= y && mouseY < y + OUTPUT_SCROLLBAR_HEIGHT;
    }

    private void scrollOutputFromMouse(double mouseY) {
        int maxScroll = maxOutputScroll();
        if (maxScroll <= 0) {
            outputScrollRow = 0;
            return;
        }
        int trackY = topPos + OUTPUT_SCROLLBAR_Y;
        int thumbHeight = outputScrollbarThumbHeight();
        double usable = Math.max(1, OUTPUT_SCROLLBAR_HEIGHT - thumbHeight);
        double fraction = Mth.clamp((mouseY - trackY - thumbHeight / 2.0D) / usable, 0.0D, 1.0D);
        outputScrollRow = (int) Math.round(fraction * maxScroll);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && maxOutputScroll() > 0 && isMouseOverOutputScrollbar(mouseX, mouseY)) {
            outputScrollbarDragging = true;
            scrollOutputFromMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (outputScrollbarDragging) {
            scrollOutputFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (outputScrollbarDragging) {
            scrollOutputFromMouse(mouseY);
            outputScrollbarDragging = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private ScrollableOutputContainerSlot bufferSlotAt(double mouseX, double mouseY) {
        if (outputBufferSlots == null || !isMouseOverOutputBuffer(mouseX, mouseY)) {
            return null;
        }
        int relX = (int) mouseX - leftPos - TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X;
        int relY = (int) mouseY - topPos - TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y;
        int col = relX / 18;
        int visibleRow = relY / 18;
        if (col < 0 || col >= TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS
                || visibleRow < 0 || visibleRow >= TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS) {
            return null;
        }
        int index = (outputScrollRow + visibleRow) * TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS + col;
        return index >= 0 && index < outputBufferSlots.length ? outputBufferSlots[index] : null;
    }

    private void fillInactive(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, INACTIVE_TINT);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (view == View.DIAGNOSTICS && scrollY != 0
                && mouseY < topPos + TileEntityIntegratedOreProcessor.PLAYER_INVENTORY_TOP) {
            int maxScroll = Math.max(0, diagnosticsLines.size() - DIAGNOSTICS_VISIBLE_LINES);
            diagnosticsScroll = Mth.clamp(diagnosticsScroll + (scrollY < 0 ? 1 : -1), 0, maxScroll);
            return true;
        }
        if (scrollY != 0 && (isMouseOverOutputBuffer(mouseX, mouseY)
                || isMouseOverOutputScrollbar(mouseX, mouseY))) {
            scrollOutputBuffer(scrollY < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean isMouseOverOutputBuffer(double mouseX, double mouseY) {
        int x = leftPos + TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X;
        int y = topPos + TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y;
        int width = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS * 18;
        int height = TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS * 18;
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void scrollOutputBuffer(int delta) {
        outputScrollRow = Mth.clamp(outputScrollRow + delta, 0, maxOutputScroll());
    }

    @Override
    public int outputBufferSlotX(int column) {
        return TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X + column * 18;
    }

    @Override
    public int outputBufferSlotY(int row) {
        return TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y
                + (row - outputScrollRow) * 18;
    }

    @Override
    public boolean isOutputBufferRowVisible(int row) {
        return (view == View.PRODUCTS || view == View.MACHINES)
                && row >= outputScrollRow
                && row < outputScrollRow + TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS;
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM_CONTAINER.get(),
                    GuiIntegratedOreProcessor::new);
        }
    }
}
