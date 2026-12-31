package com.mppl.client;

import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
import com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor;
import com.mppl.inventory.ChemicalAsyncProcessorContainer;
import com.mppl.recipe.async.AsyncVariant;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDumpButton;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.client.gui.element.tab.window.GuiSideConfigurationTab;
import mekanism.client.gui.element.tab.window.GuiTransporterConfigTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.ArrayList;
import java.util.List;

/** 化学品异步处理工厂 GUI：输入/输出、内部中间体、虚拟灌注进程面板、目标/变体选择与 Dump。 */
public class GuiChemicalAsyncProcessor extends GuiConfigurableTile<TileEntityChemicalAsyncProcessor,
        ChemicalAsyncProcessorContainer> {

    private final List<GuiElement> baseElements = new ArrayList<>();
    private final List<GuiElement> processElements = new ArrayList<>();
    private MekanismButton processButton;
    private boolean processView;

    public GuiChemicalAsyncProcessor(ChemicalAsyncProcessorContainer container,
                                     Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = TileEntityChemicalAsyncProcessor.GUI_WIDTH;
        this.imageHeight = TileEntityChemicalAsyncProcessor.GUI_HEIGHT;
        this.titleLabelY = 6;
        this.inventoryLabelY = TileEntityChemicalAsyncProcessor.PLAYER_INVENTORY_TOP - 11;
    }

    public TileEntityChemicalAsyncProcessor getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        // 大型异步工厂使用固定端口，移除侧面配置和传输配置页签；小型工厂保持原样。
        if (tile instanceof TileEntityLargeChemicalAsyncProcessor) {
            for (GuiEventListener child : List.copyOf(children())) {
                if (child instanceof GuiSideConfigurationTab<?>
                        || child instanceof GuiTransporterConfigTab) {
                    removeWidget(child);
                }
            }
        }

        // 输入罐 5+5 两行，每个小 gauge 16×28；输出罐放在右侧。
        for (int i = 0; i < TileEntityChemicalAsyncProcessor.INPUT_TANKS; i++) {
            final int index = i;
            int x = 28 + (index % 5) * 18;
            int y = index < 5 ? 14 : 44;
            GuiChemicalGauge gauge = new GuiChemicalGauge(
                    () -> tile.getInputTank(index),
                    () -> List.of(tile.getInputTank(index)),
                    GaugeType.get(GaugeInfo.RED, GaugeOverlay.SMALL), this, x, y) {
                @Override
                public Component getLabel() {
                    Chemical assigned = tile.getAssignedInput(index);
                    if (assigned == null) {
                        return Component.translatable("gui." + MPPLRegistration.MODID
                                + ".chemical_async.tank_idle");
                    }
                    var group = tile.getAssignedInputGroup(index);
                    return group == null
                            ? Component.translatable("gui." + MPPLRegistration.MODID
                            + ".chemical_async.tank_input", assigned.getTextComponent())
                            : MPPLGuiHelper.leafGroupLabel(group);
                }
            };
            baseElements.add(addRenderableWidget(gauge));
        }
        baseElements.add(addRenderableWidget(new GuiChemicalGauge(
                tile::getOutputTank, () -> List.of(tile.getOutputTank()),
                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.STANDARD), this, 128, 14)));

        // 中间体 gauge（最多 10 个，两行五列）：只在进程视图中显示，隐藏输入/输出/目标/Dump 后不重叠。
        for (int i = 0; i < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS; i++) {
            final int index = i;
            int x = 28 + (index % 5) * 18;
            int y = 14 + (index / 5) * 30;
            GuiChemicalGauge gauge = new GuiChemicalGauge(
                    () -> tile.getIntermediateTank(index),
                    () -> List.of(tile.getIntermediateTank(index)),
                    GaugeType.get(GaugeInfo.YELLOW, GaugeOverlay.SMALL), this, x, y) {
                @Override
                public Component getLabel() {
                    Chemical assigned = tile.getAssignedIntermediate(index);
                    return assigned == null
                            ? Component.translatable("gui." + MPPLRegistration.MODID
                            + ".chemical_async.tank_idle")
                            : Component.translatable("gui." + MPPLRegistration.MODID
                            + ".chemical_async.tank_input", assigned.getTextComponent());
                }
            };
            gauge.visible = false;
            processElements.add(addRenderableWidget(gauge));
        }

        // 电量条在两种视图都保留。
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 160, 18, 50);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));

        baseElements.add(addRenderableWidget(new GuiDumpButton<>(this, tile, 152, 80)));
        baseElements.add(addRenderableWidget(new MekanismButton(this, 116, 78, 34, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.select_short"),
                (element, mouseX, mouseY) -> {
                    Minecraft.getInstance().setScreen(new AsyncTargetScreen(
                            tile.getBlockPos(), tile.getSelectedVariantId()));
                    return true;
                })));

        processButton = addRenderableWidget(new MekanismButton(this, 82, 78, 32, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.processes"),
                (element, mouseX, mouseY) -> {
                    setProcessView(!processView);
                    return true;
                }));

        addSlots();
    }

    /** 切换到/离开进程/中间体面板；客户端自检也走同一入口。 */
    public void setProcessView(boolean showProcesses) {
        this.processView = showProcesses;
        for (GuiElement element : baseElements) {
            element.visible = !showProcesses;
        }
        for (GuiElement element : processElements) {
            element.visible = showProcesses;
        }
        processButton.setMessage(Component.translatable("gui." + MPPLRegistration.MODID
                + ".chemical_async." + (showProcesses ? "back" : "processes")));
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        super.drawForegroundText(graphics, mouseX, mouseY);
        if (processView) {
            drawProcessPanel(graphics);
        } else {
            AsyncVariant variant = tile.getSelectedVariant();
            Component text = variant == null
                    ? Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.no_target")
                    : MPPLGuiHelper.targetAndVariant(variant);
            String shown = font.plainSubstrByWidth(text.getString(), 70);
            graphics.drawString(font, shown, 8, 82, titleTextColor(), false);
        }
    }

    private void drawProcessPanel(GuiGraphics graphics) {
        Component summary = Component.translatable("gui." + MPPLRegistration.MODID
                + ".chemical_async.worker_active", tile.getWorkerCount());
        if (tile.isThrottled()) {
            summary = summary.copy().append(" ")
                    .append(Component.translatable("gui." + MPPLRegistration.MODID
                            + ".chemical_async.throttled"));
        }
        String shownSummary = font.plainSubstrByWidth(summary.getString(), 140);
        graphics.drawString(font, shownSummary, 8, 82, titleTextColor(), false);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.CHEMICAL_ASYNC_CONTAINER.get(), GuiChemicalAsyncProcessor::new);
        }
    }
}
