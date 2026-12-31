package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityCrashingFactory;
import com.mppl.content.tile.TileEntityCasualityInjectingFactory;
import com.mppl.content.tile.TileEntityCasualityNativeItemFactory;
import com.mppl.content.tile.TileEntityCasualityPurifyingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiUpArrow;
import mekanism.client.gui.element.bar.GuiChemicalBar;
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

import java.util.List;

/** Screens copied from Mekanism's crusher and advanced electric machine layouts. */
public abstract class GuiCasualityNativeItemFactory<T extends TileEntityCasualityNativeItemFactory,
        C extends MekanismTileContainer<T>> extends GuiConfigurableTile<T, C> {

    protected GuiCasualityNativeItemFactory(C container, Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        if (tile.isCrushing()) {
            addRenderableWidget(new GuiUpArrow(this, 68, 38));
        }
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.BAR, this, 86, 38));
        if (!tile.isCrushing()) {
            addRenderableWidget(new GuiChemicalBar(this,
                    GuiChemicalBar.getProvider(tile.getChemicalTank(),
                            List.of(tile.getChemicalTank())), 68, 36, 6, 12, false));
        }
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

    public static class Crashing extends GuiCasualityNativeItemFactory<TileEntityCasualityCrashingFactory,
            MekanismTileContainer<TileEntityCasualityCrashingFactory>> {
        public Crashing(MekanismTileContainer<TileEntityCasualityCrashingFactory> container,
                        Inventory inventory, Component title) {
            super(container, inventory, title);
        }
    }

    public static class Purifying extends GuiCasualityNativeItemFactory<TileEntityCasualityPurifyingFactory,
            MekanismTileContainer<TileEntityCasualityPurifyingFactory>> {
        public Purifying(MekanismTileContainer<TileEntityCasualityPurifyingFactory> container,
                         Inventory inventory, Component title) {
            super(container, inventory, title);
        }
    }

    public static class Injecting extends GuiCasualityNativeItemFactory<TileEntityCasualityInjectingFactory,
            MekanismTileContainer<TileEntityCasualityInjectingFactory>> {
        public Injecting(MekanismTileContainer<TileEntityCasualityInjectingFactory> container,
                         Inventory inventory, Component title) {
            super(container, inventory, title);
        }
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.CASUALITY_CRASHING_FACTORY_CONTAINER.get(), Crashing::new);
            event.register(MPPLRegistration.CASUALITY_PURIFYING_FACTORY_CONTAINER.get(), Purifying::new);
            event.register(MPPLRegistration.CASUALITY_INJECTING_FACTORY_CONTAINER.get(), Injecting::new);
        }
    }
}
