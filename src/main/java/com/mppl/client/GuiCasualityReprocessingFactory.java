package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityReprocessingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.List;

/** Infinity-Ore-Reprocessing-style screen for the casuality reprocessing factory. */
public class GuiCasualityReprocessingFactory extends GuiConfigurableTile<TileEntityCasualityReprocessingFactory,
        MekanismTileContainer<TileEntityCasualityReprocessingFactory>> {

    public GuiCasualityReprocessingFactory(MekanismTileContainer<TileEntityCasualityReprocessingFactory> container,
                                        Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getChemicalTank(),
                () -> List.of(tile.getChemicalTank()),
                GaugeType.STANDARD, this, 42, 13));
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.LARGE_RIGHT, this, 64, 40));
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 164, 15, 50);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        addSlots();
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
            event.register(MPPLRegistration.CASUALITY_REPROCESSING_FACTORY_CONTAINER.get(),
                    GuiCasualityReprocessingFactory::new);
        }
    }
}
