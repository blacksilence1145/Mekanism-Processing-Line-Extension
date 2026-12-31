package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityEnrichingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiUpArrow;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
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

/** Enrichment-Chamber-style screen for the first casuality factory prototype. */
public class GuiCasualityEnrichingFactory extends GuiConfigurableTile<TileEntityCasualityEnrichingFactory,
        MekanismTileContainer<TileEntityCasualityEnrichingFactory>> {

    public GuiCasualityEnrichingFactory(MekanismTileContainer<TileEntityCasualityEnrichingFactory> container,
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
        addRenderableWidget(new GuiUpArrow(this, 68, 38));
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.BAR, this, 86, 38));
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 164, 16, 50);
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
            event.register(MPPLRegistration.CASUALITY_ENRICHING_FACTORY_CONTAINER.get(),
                    GuiCasualityEnrichingFactory::new);
        }
    }
}
