package com.mppl.client;

import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.FactorySeries;
import com.mppl.inventory.LeachingFactoryContainer;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDownArrow;
import mekanism.client.gui.element.GuiDumpButton;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.GuiUpArrow;
import mekanism.client.gui.element.bar.GuiChemicalBar;
import mekanism.client.gui.element.bar.GuiFluidBar;
import mekanism.client.gui.element.bar.GuiTankBar;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * 化学浸出器 GUI。
 *
 * <p>布局对齐 mekmm/EME 的加压反应工厂：
 * 能量槽在左上角 (8,19)，列区 x = startX + 19·i，输入行 y=19、输出行 y=65；
 * 底部横条右端停在最右列左侧，DUMP 移到最右物品输出槽下方，竖直电量条紧贴最右列右侧
 * （4px 间隙），从而把 GUI 右侧宽度收紧。</p>
 *
 * <p>单体机器同理：能量槽左上角 → 液体 gauge → 化学品 gauge → 输入槽 → 箭头 → 输出槽 → 电量条。</p>
 *
 * <p>箭头统一用 Mek 原生 {@code GuiProgress}：工作时按进度填充；悬停/点击的「显示配方」
 * 来自 {@code CEJeiPlugin} 注册的 JEI 点击区。</p>
 */
public class GuiLeachingFactory extends GuiConfigurableTile<TileEntityLeachingFactory,
        LeachingFactoryContainer> {

    private final int columns;
    private final boolean factory;

    public GuiLeachingFactory(LeachingFactoryContainer container,
                              Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.columns = Math.max(1, tile.processes());
        this.factory = columns > 1;
        this.imageWidth = TileEntityLeachingFactory.guiWidthFor(columns);
        this.imageHeight = tile != null ? tile.guiHeight() : TileEntityLeachingFactory.guiHeightFor(columns);
        this.titleLabelY = tile != null && tile.factorySeries() == FactorySeries.ADSORPTION ? 4 : 6;
        // 物品栏标题要压在玩家槽位上方（工厂界面整体下移）
        this.inventoryLabelY = (tile != null ? tile.playerInventoryTop() : TileEntityLeachingFactory.playerInventoryTop(columns)) - 11;
    }

    @Override
    protected void init() {
        super.init();
        int offset = (imageWidth - 176) / 2;
        if (offset > 0) {
            this.inventoryLabelX += offset;
        }
    }

    /** 供 JEI 点击区计算箭头位置 */
    public TileEntityLeachingFactory getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        // The leaching series keeps its fluid-container slots beside the player inventory.
        // Reuse Mekanism's 26x57 side-holder nine-patch so those slots sit on a proper plate
        // instead of floating over the screen background.
        if (tile.factorySeries() == FactorySeries.LEACHING) {
            addRenderableWidget(GuiSideHolder.create(this, imageWidth,
                    tile.playerInventoryTop() - 18, 57, false, true,
                    SpecialColors.TAB_CHEMICAL_WASHER));
        }
        super.addGuiElements();
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));

        if (factory) {
            int lastSlotX = TileEntityLeachingFactory.factoryLastSlotX(columns);
            int barWidth = TileEntityLeachingFactory.factoryBottomBarWidth(columns);
            // 「自动平分」页签：与 Mek 工厂同位置、同贴图、同配色
            addRenderableWidget(new GuiSortingTab(this, tile));
            // 能量条贴到最右列右侧 4px，不再挂在 GUI 最右边。
            int powerBarHeight = tile.factorySeries() == FactorySeries.ADSORPTION ? 96 : 62;
            GuiVerticalPowerBar factoryPowerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(),
                    TileEntityLeachingFactory.factoryEnergyX(columns), 19, powerBarHeight);
            factoryPowerBar.warning(WarningType.NOT_ENOUGH_ENERGY, this::energyShortForWarning);
            addRenderableWidget(factoryPowerBar);
            if (tile.factorySeries() != FactorySeries.GRINDING
                    && tile.factorySeries() != FactorySeries.ADSORPTION) {
                // DUMP 直接放在最右物品输出槽下方；等离子化工厂没有物品输出槽，则放在最右输出 gauge 下方。
                int dumpY = tile.factorySeries() == FactorySeries.TOKAMAK ? 97 : 85;
                addRenderableWidget(new GuiDumpButton<>(this, tile, lastSlotX, dumpY));
            }

            switch (tile.factorySeries()) {
                case LEACHING -> {
                    addRenderableWidget(fluidBar(barWidth));
                    addRenderableWidget(chemicalBar(tile.inputTank, 6, 90, barWidth));
                    addRenderableWidget(new GuiDownArrow(this, imageWidth + 8, tile.playerInventoryTop() + 7));
                }
                case STELLARATOR -> addRenderableWidget(chemicalBar(tile.inputTank, 6, 85, barWidth));
                case REPROCESSING -> addRenderableWidget(chemicalBar(tile.inputTank, 6, 85, barWidth));
                case ADSORPTION -> {
                    // Per-thread: catalyst slot (frame 12..30, y=13) above the red fluid
                    // gauge (y=33), centered down arrow between the two gauge rows (y=64),
                    // then the blue chemical output gauge (y=87). No shared bar / DUMP.
                    // Use x=slotX for a 16px gauge so its center matches the 18px slot frame
                    // centered at slotX+8.
                    int startX = TileEntityLeachingFactory.factoryStartX(columns);
                    int spacing = TileEntityLeachingFactory.factorySpacing(columns);
                    for (int i = 0; i < columns; i++) {
                        final int index = i;
                        int x = startX + i * spacing;
                        addRenderableWidget(new GuiFluidGauge(
                                () -> tile.getFluidTank(index),
                                () -> List.of(tile.getFluidTank(index)),
                                GaugeType.get(GaugeInfo.RED, GaugeOverlay.SMALL), this, x,
                                TileEntityLeachingFactory.FACTORY_ADSORPTION_FLUID_GAUGE_Y));
                        addRenderableWidget(new GuiChemicalGauge(
                                () -> tile.getOutputTanks()[index],
                                () -> List.of(tile.getOutputTanks()[index]),
                                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.SMALL), this, x,
                                TileEntityLeachingFactory.FACTORY_ADSORPTION_OUTPUT_GAUGE_Y));
                    }
                }
                case GRINDING -> {
                    // 研磨工厂没有液体/化学品横条；额外的砂叶粉槽由 tile 提供并自动绘制。
                }
                case TOKAMAK -> {
                    // 参考 mekmm 溶解工厂：每列一条化学品输出 gauge（小号 16×28，位于箭头下方），
                    // 化学品输入用底部横条（下移到 gauge 下方）
                    int startX = TileEntityLeachingFactory.factoryStartX(columns);
                    int spacing = TileEntityLeachingFactory.factorySpacing(columns);
                    for (int i = 0; i < columns; i++) {
                        final int index = i;
                        addRenderableWidget(new GuiChemicalGauge(
                                () -> tile.getOutputTanks()[index],
                                () -> java.util.List.of(tile.getOutputTanks()[index]),
                                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.SMALL), this,
                                startX + i * spacing + 1, 65));
                    }
                    addRenderableWidget(chemicalBar(tile.inputTank, 6, 97, barWidth));
                }
            }

            // 每列一个向下进度箭头，落在两排储罐/槽位之间。
            boolean adsorptionArrows = tile.factorySeries() == FactorySeries.ADSORPTION;
            int arrowY = adsorptionArrows ? TileEntityLeachingFactory.FACTORY_ADSORPTION_ARROW_Y : 41;
            int arrowOffset = 4;
            for (int i = 0; i < columns; i++) {
                final int index = i;
                int x = TileEntityLeachingFactory.factoryStartX(columns)
                        + i * TileEntityLeachingFactory.factorySpacing(columns) + arrowOffset;
                addRenderableWidget(MPPLGuiHelper.progress(this,
                        MPPLGuiHelper.progressHandler(() -> tile.getProgress(index), tile::getTicksRequired),
                        ProgressType.DOWN, x, arrowY));
            }
        } else {
            if (tile.factorySeries() == FactorySeries.GRINDING) {
                // 单体研磨机 GUI 参考 Mek 融合机：上箭头 + 盒状进度条，无液体/化学品 gauge。
                addRenderableWidget(new GuiUpArrow(this, 68, 38));
                addRenderableWidget(MPPLGuiHelper.progress(this,
                        MPPLGuiHelper.progressHandler(() -> tile.getProgress(0), tile::getTicksRequired),
                        ProgressType.BAR, 86, 38));
                GuiVerticalPowerBar grindingPowerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 164, 15, 52);
                grindingPowerBar.warning(WarningType.NOT_ENOUGH_ENERGY, this::energyShortForWarning);
                addRenderableWidget(grindingPowerBar);
            } else {
                // 单体机器：能量槽已由 BE 放在 (8,18)
                addRenderableWidget(new GuiFluidGauge(() -> tile.fluidTank, () -> List.of(tile.fluidTank),
                        GaugeType.get(GaugeInfo.RED, GaugeOverlay.STANDARD), this, 31, 14));
                addRenderableWidget(new GuiChemicalGauge(() -> tile.inputTank, () -> List.of(tile.inputTank),
                        GaugeType.get(GaugeInfo.YELLOW, GaugeOverlay.STANDARD), this, 54, 14));
                addRenderableWidget(MPPLGuiHelper.progress(this,
                        MPPLGuiHelper.progressHandler(() -> tile.getProgress(0), tile::getTicksRequired),
                        ProgressType.RIGHT, 99, 39));
                GuiVerticalPowerBar singlePowerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 160, 18, 50);
                singlePowerBar.warning(WarningType.NOT_ENOUGH_ENERGY, this::energyShortForWarning);
                addRenderableWidget(singlePowerBar);
                if (tile.factorySeries() == FactorySeries.LEACHING) {
                    addRenderableWidget(new GuiDownArrow(this, imageWidth + 8, tile.playerInventoryTop() + 7));
                }
            }
        }

        addSlots();
    }

    private GuiFluidBar fluidBar(int barWidth) {
        return new GuiFluidBar(this, new GuiTankBar.TankInfoProvider<FluidStack>() {
            @Override
            public FluidStack getStack() {
                return tile.fluidTank.getFluid();
            }

            @Override
            public int getTankIndex() {
                return 0;
            }

            @Override
            public double getLevel() {
                return tile.fluidTank.getCapacity() <= 0 ? 0
                        : (double) tile.fluidTank.getFluidAmount() / tile.fluidTank.getCapacity();
            }

            @Override
            public Component getTooltip() {
                return com.mppl.util.MPPLText.fluidTooltip(tile.fluidTank.getFluid());
            }
        }, 6, 85, barWidth, 3, true) {
            @Override
            public java.util.Optional<?> getIngredient(double mouseX, double mouseY) {
                // 关掉 JEI 的 ingredient 提示，否则会盖住上面「名称: 数量 mB」的原生 tooltip
                return java.util.Optional.empty();
            }
        };
    }

    private GuiChemicalBar chemicalBar(mekanism.api.chemical.IChemicalTank tank, int x, int y, int barWidth) {
        return new GuiChemicalBar(this, new GuiTankBar.TankInfoProvider<ChemicalStack>() {
            @Override
            public ChemicalStack getStack() {
                return tank.getStack();
            }

            @Override
            public int getTankIndex() {
                return 0;
            }

            @Override
            public double getLevel() {
                return tank.getCapacity() <= 0 ? 0
                        : (double) tank.getStack().getAmount() / tank.getCapacity();
            }

            @Override
            public Component getTooltip() {
                return com.mppl.util.MPPLText.chemicalTooltip(tank.getStack());
            }
        }, x, y, barWidth, 3, true) {
            @Override
            public java.util.Optional<?> getIngredient(double mouseX, double mouseY) {
                return java.util.Optional.empty();
            }
        };
    }

    private boolean energyShortForWarning() {
        return tile.isEnergyShortForWarning();
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        super.drawForegroundText(graphics, mouseX, mouseY);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.CONTAINER.get(), GuiLeachingFactory::new);
        }
    }
}
