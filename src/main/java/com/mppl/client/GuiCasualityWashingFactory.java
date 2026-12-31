package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityWashingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDownArrow;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.bar.GuiHorizontalPowerBar;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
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

/** Chemical-Washer-style screen for the casuality washing factory. */
public class GuiCasualityWashingFactory extends GuiConfigurableTile<TileEntityCasualityWashingFactory,
        MekanismTileContainer<TileEntityCasualityWashingFactory>> {

    public GuiCasualityWashingFactory(MekanismTileContainer<TileEntityCasualityWashingFactory> container,
                                      Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    @Override
    protected void addGuiElements() {
        addRenderableWidget(GuiSideHolder.create(this, imageWidth, 66, 57, false, true,
                SpecialColors.TAB_CHEMICAL_WASHER));
        super.addGuiElements();
        addRenderableWidget(new GuiDownArrow(this, imageWidth + 8, 91));
        GuiHorizontalPowerBar powerBar = new GuiHorizontalPowerBar(this, tile.getEnergyContainer(), 115, 75);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        addRenderableWidget(new GuiFluidGauge(() -> tile.getFluidTank(), () -> List.of(tile.getFluidTank()),
                GaugeType.STANDARD, this, 7, 13));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getInputTank(), () -> List.of(tile.getInputTank()),
                GaugeType.STANDARD, this, 28, 13));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getOutputTank(), () -> List.of(tile.getOutputTank()),
                GaugeType.STANDARD, this, 131, 13));
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.LARGE_RIGHT, this, 64, 39));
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
            event.register(MPPLRegistration.CASUALITY_WASHING_FACTORY_CONTAINER.get(),
                    GuiCasualityWashingFactory::new);
        }
    }
}
