package com.mppl.client;

import com.mppl.content.tile.TileEntityRadioisotopeThermoelectricGenerator;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.tab.window.GuiSideConfigurationTab;
import mekanism.client.gui.element.tab.window.GuiTransporterConfigTab;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.List;
import java.util.Locale;

/** Radioisotope thermoelectric generator GUI, following the gas generator layout. */
public class GuiRadioisotopeGenerator extends GuiConfigurableTile<TileEntityRadioisotopeThermoelectricGenerator,
        MekanismTileContainer<TileEntityRadioisotopeThermoelectricGenerator>> {

    public GuiRadioisotopeGenerator(MekanismTileContainer<TileEntityRadioisotopeThermoelectricGenerator> container,
                                    Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 4;
    }

    public TileEntityRadioisotopeThermoelectricGenerator getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        // Fixed ports (left chemical input, right waste output, front/back energy output):
        // no side-config or transporter-config tabs are offered.
        for (GuiEventListener child : List.copyOf(children())) {
            if (child instanceof GuiSideConfigurationTab<?>
                    || child instanceof GuiTransporterConfigTab) {
                removeWidget(child);
            }
        }
        // The gas generator uses one 64x48 wide gauge; two 32x58 medium gauges occupy exactly
        // the same width.  Fuel is on the left, spent nuclear waste on the right.
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getFuelTank(), () -> List.of(tile.getFuelTank()),
                GaugeType.MEDIUM, this, 55, 14));
        addRenderableWidget(new GuiChemicalGauge(() -> tile.getWasteTank(), () -> List.of(tile.getWasteTank()),
                GaugeType.MEDIUM, this, 87, 14));
        addRenderableWidget(new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 164, 15));
        addRenderableWidget(new GuiEnergyTab(this, () -> List.of(
                Component.translatable("gui.mppl.generator.output",
                        MekanismUtils.getEnergyDisplayShort(tile.getEnergyUsed()).copy()
                                .append(Component.literal("/t"))),
                Component.translatable("gui.mppl.generator.max_output",
                        MekanismUtils.getEnergyDisplayShort(
                                        TileEntityRadioisotopeThermoelectricGenerator.MAX_OUTPUT).copy()
                                .append(Component.literal("/t"))))));
        addSlots();
    }

    @Override
    protected void drawForegroundText(GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        double used = tile.getActive() ? TileEntityRadioisotopeThermoelectricGenerator.FUEL_PER_TICK : 0.0;
        Component burnRate = Component.translatable("gui.mppl.generator.fuel_rate",
                String.format(Locale.ROOT, "%.1f", used));
        renderInventoryTextAndOther(graphics, burnRate);
        super.drawForegroundText(graphics, mouseX, mouseY);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Screens {
        private Screens() {
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MPPLRegistration.RADIOISOTOPE_THERMOELECTRIC_GENERATOR_CONTAINER.get(),
                    GuiRadioisotopeGenerator::new);
        }
    }
}
