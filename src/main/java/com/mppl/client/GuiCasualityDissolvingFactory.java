package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityDissolvingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiHorizontalPowerBar;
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

/** Chemical-Dissolution-Chamber-style screen for the casuality dissolving factory. */
public class GuiCasualityDissolvingFactory extends GuiConfigurableTile<TileEntityCasualityDissolvingFactory,
        MekanismTileContainer<TileEntityCasualityDissolvingFactory>> {

    private GuiChemicalGauge inputGauge;

    public GuiCasualityDissolvingFactory(MekanismTileContainer<TileEntityCasualityDissolvingFactory> container,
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
        addRenderableWidget(new GuiHorizontalPowerBar(this, tile.getEnergyContainer(), 115, 75));
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        this.inputGauge = new GuiChemicalGauge(() -> tile.getInputTank(),
                () -> List.of(tile.getInputTank()), GaugeType.STANDARD, this, 7, 4);
        addRenderableWidget(inputGauge);
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getOutputTank(),
                () -> List.of(tile.getOutputTank()), GaugeType.STANDARD, this, 131, 13));
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.LARGE_RIGHT, this, 64, 40));
        addSlots();
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleTextWithOffset(graphics, inputGauge.getRelativeRight());
        super.drawForegroundText(graphics, mouseX, mouseY);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.CASUALITY_DISSOLVING_FACTORY_CONTAINER.get(),
                    GuiCasualityDissolvingFactory::new);
        }
    }
}
