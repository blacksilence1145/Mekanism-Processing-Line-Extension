package com.mppl.client;

import com.mppl.content.tile.TileEntityCasualityCrystallizingFactory;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.custom.GuiQIOCrystallizerScreen;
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

/** Chemical-Crystallizer-style screen for the casuality crystallizing factory. */
public class GuiCasualityCrystallizingFactory extends GuiConfigurableTile<TileEntityCasualityCrystallizingFactory,
        MekanismTileContainer<TileEntityCasualityCrystallizingFactory>> {

    public GuiCasualityCrystallizingFactory(MekanismTileContainer<TileEntityCasualityCrystallizingFactory> container,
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
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 157, 23);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getChemicalTank(),
                () -> List.of(tile.getChemicalTank()), GaugeType.STANDARD, this, 7, 4));
        addRenderableWidget(new GuiProgress(
                () -> (double) tile.getProgress() / tile.getTicksRequired(),
                ProgressType.LARGE_RIGHT, this, 53, 61));
        addRenderableWidget(new GuiQIOCrystallizerScreen(this, 31, 13, 115, 42,
                new GuiQIOCrystallizerScreen.IOreInfo() {
                    @Override
                    public ChemicalStack getInputChemical() {
                        return tile.getChemicalTank().getStack();
                    }

                    @Override
                    public ChemicalCrystallizerRecipe getRecipe() {
                        return tile.getCurrentRecipe();
                    }
                }));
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
            event.register(MPPLRegistration.CASUALITY_CRYSTALLIZING_FACTORY_CONTAINER.get(),
                    GuiCasualityCrystallizingFactory::new);
        }
    }
}
