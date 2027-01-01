package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityPlasmaIonizingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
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

/** Causality plasma ionizer, sharing the miniature tokamak layout. */
public class GuiCasualityPlasmaIonizingFactory extends GuiConfigurableTile<TileEntityCasualityPlasmaIonizingFactory,
        MekanismTileContainer<TileEntityCasualityPlasmaIonizingFactory>> {

    public GuiCasualityPlasmaIonizingFactory(
            MekanismTileContainer<TileEntityCasualityPlasmaIonizingFactory> container,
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

        addRenderableWidget(new GuiChemicalGauge(() -> tile.getInputTank(), () -> List.of(tile.getInputTank()),
                GaugeType.get(GaugeInfo.RED, GaugeOverlay.STANDARD), this, 31, 14));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getOutputTank(), () -> List.of(tile.getOutputTank()),
                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.STANDARD), this, 115, 14));

        addRenderableWidget(MPPLGuiHelper.progress(this,
                MPPLGuiHelper.progressHandler(tile::getProgress, tile::getTicksRequired),
                ProgressType.RIGHT, 79, 39));

        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 160, 18, 50);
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
            event.register(MPPLRegistration.CASUALITY_PLASMA_IONIZING_FACTORY_CONTAINER.get(),
                    GuiCasualityPlasmaIonizingFactory::new);
        }
    }
}
