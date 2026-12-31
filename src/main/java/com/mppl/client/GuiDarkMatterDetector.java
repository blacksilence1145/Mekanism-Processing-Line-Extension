package com.mppl.client;

import com.mppl.content.tile.TileEntityDarkMatterDetector;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDownArrow;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.SpecialColors;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.ArrayList;
import java.util.List;

/** Dark matter detector GUI, following the seawater pump layout. */
public class GuiDarkMatterDetector extends GuiConfigurableTile<TileEntityDarkMatterDetector,
        MekanismTileContainer<TileEntityDarkMatterDetector>> {

    public GuiDarkMatterDetector(MekanismTileContainer<TileEntityDarkMatterDetector> container,
                                 Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
        // Same two-pixel offset as the seawater pump GUI.
        this.inventoryLabelY += 2;
    }

    public TileEntityDarkMatterDetector getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        addRenderableWidget(GuiSideHolder.create(this, imageWidth, 66, 57, false, true,
                SpecialColors.TAB_CHEMICAL_WASHER));
        super.addGuiElements();
        addRenderableWidget(new GuiDownArrow(this, imageWidth + 8, 90));
        addRenderableWidget(new GuiFluidGauge(() -> tile.getInputTank(), () -> List.of(tile.getInputTank()),
                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.STANDARD), this, 6, 13));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getOutputTank(), () -> List.of(tile.getOutputTank()),
                GaugeType.get(GaugeInfo.RED, GaugeOverlay.STANDARD), this, 28, 13));
        GuiInnerScreen screen = new GuiInnerScreen(this, 54, 23, 80, 41, this::screenText);
        addRenderableWidget(screen);
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 164, 15);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        addSlots();
    }

    private List<Component> screenText() {
        Component energy = Component.translatable("gui.mppl.detector.energy_usage",
                MekanismUtils.getEnergyDisplayShort(tile.getEnergyContainer().getEnergyPerTick())
                        .copy().append(Component.literal("/t")));
        Component lowY = Component.translatable("gui.mppl.detector.low_y",
                Component.translatable(tile.isLowEnough() ? "gui.mppl.yes" : "gui.mppl.no"));
        List<Component> info = new ArrayList<>(3);
        info.add(energy);
        info.add(lowY);
        if (tile.isEndBonus()) {
            info.add(Component.translatable("gui.mppl.detector.end_bonus"));
        }
        return info;
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX,
                this.inventoryLabelY, this.titleTextColor(), false);
        super.drawForegroundText(graphics, mouseX, mouseY);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.DARK_MATTER_DETECTOR_CONTAINER.get(), GuiDarkMatterDetector::new);
        }
    }
}
