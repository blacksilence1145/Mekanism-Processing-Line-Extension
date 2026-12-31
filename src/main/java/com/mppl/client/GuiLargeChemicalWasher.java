package com.mppl.client;

import com.mppl.content.tile.TileEntityLargeChemicalWasher;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDownArrow;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.bar.GuiHorizontalPowerBar;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.tab.window.GuiSideConfigurationTab;
import mekanism.client.gui.element.tab.window.GuiTransporterConfigTab;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.List;

/** 大型化学清洗机界面：水输入、污浊浆液输入、纯净浆液输出和能量条。 */
public class GuiLargeChemicalWasher extends GuiConfigurableTile<TileEntityLargeChemicalWasher,
        MekanismTileContainer<TileEntityLargeChemicalWasher>> {

    public GuiLargeChemicalWasher(MekanismTileContainer<TileEntityLargeChemicalWasher> container,
                                  Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 4;
    }

    @Override
    protected void addGuiElements() {
        addRenderableWidget(GuiSideHolder.create(this, imageWidth, 66, 57, false, true,
                SpecialColors.TAB_CHEMICAL_WASHER));
        super.addGuiElements();
        // 大型清洗机的端口固定，移除侧面配置和传输配置页签，保留升级/安全/红石页签。
        for (GuiEventListener child : List.copyOf(children())) {
            if (child instanceof GuiSideConfigurationTab<?>
                    || child instanceof GuiTransporterConfigTab) {
                removeWidget(child);
            }
        }
        addRenderableWidget(new GuiDownArrow(this, imageWidth + 8, 91));
        GuiHorizontalPowerBar powerBar = new GuiHorizontalPowerBar(this, tile.getEnergyContainer(), 115, 75);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY,
                tile.getWarningCheck(RecipeError.NOT_ENOUGH_ENERGY));
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY_REDUCED_RATE,
                tile.getWarningCheck(RecipeError.NOT_ENOUGH_ENERGY_REDUCED_RATE));
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        GuiFluidGauge fluidGauge = new GuiFluidGauge(
                tile::getFluidTank, () -> List.of(tile.getFluidTank()),
                GaugeType.STANDARD, this, 7, 13);
        fluidGauge.warning(WarningType.NO_MATCHING_RECIPE,
                tile.getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT));
        addRenderableWidget(fluidGauge);
        GuiChemicalGauge inputGauge = new GuiChemicalGauge(
                tile::getInputTank, () -> List.of(tile.getInputTank()),
                GaugeType.STANDARD, this, 28, 13);
        inputGauge.warning(WarningType.NO_MATCHING_RECIPE,
                tile.getWarningCheck(RecipeError.NOT_ENOUGH_INPUT));
        addRenderableWidget(inputGauge);
        GuiChemicalGauge outputGauge = new GuiChemicalGauge(
                tile::getOutputTank, () -> List.of(tile.getOutputTank()),
                GaugeType.STANDARD, this, 131, 13);
        outputGauge.warning(WarningType.NO_SPACE_IN_OUTPUT,
                tile.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE));
        addRenderableWidget(outputGauge);
        GuiProgress progress = new GuiProgress(tile::getActive, ProgressType.LARGE_RIGHT,
                this, 64, 39);
        progress.recipeViewerCategory(tile);
        progress.warning(WarningType.INPUT_DOESNT_PRODUCE_OUTPUT,
                tile.getWarningCheck(RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT));
        addRenderableWidget(progress);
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
            event.register(MPPLRegistration.LARGE_CHEMICAL_WASHER_CONTAINER.get(),
                    GuiLargeChemicalWasher::new);
        }
    }
}
