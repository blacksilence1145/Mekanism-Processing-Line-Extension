package com.mppl.client;

import com.mppl.content.tile.TileEntityAdvancedSeawaterPump;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.MekanismLang;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.util.text.EnergyDisplay;
import mekanism.common.util.text.TextUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.List;

/** Advanced seawater pump GUI, modelled on the MekanismElements seawater pump. */
public class GuiAdvancedSeawaterPump extends GuiConfigurableTile<TileEntityAdvancedSeawaterPump,
        MekanismTileContainer<TileEntityAdvancedSeawaterPump>> {

    public GuiAdvancedSeawaterPump(MekanismTileContainer<TileEntityAdvancedSeawaterPump> container,
                                   Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    public TileEntityAdvancedSeawaterPump getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addRenderableWidget(new GuiFluidGauge(() -> tile.getFluidTank(), () -> List.of(tile.getFluidTank()),
                GaugeType.get(GaugeInfo.BLUE, GaugeOverlay.STANDARD), this, 6, 14));
        addRenderableWidget(new GuiInnerScreen(this, 54, 23, 80, 41, this::screenText));
        GuiVerticalPowerBar powerBar = new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 163, 21, 50);
        powerBar.warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyShortForWarning);
        addRenderableWidget(powerBar);
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getEnergyUsed));
        addSlots();
    }

    private List<Component> screenText() {
        List<Component> info = new java.util.ArrayList<>(2);
        info.add(EnergyDisplay.of(tile.getEnergyContainer()).getTextComponent());
        FluidStack fluid = tile.getFluidTank().getFluid();
        if (fluid.isEmpty()) {
            info.add(MekanismLang.NO_FLUID.translate());
        } else {
            info.add(MekanismLang.GENERIC_STORED_MB.translate(fluid, TextUtils.format(fluid.getAmount())));
        }
        return info;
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
            event.register(MPPLRegistration.ADVANCED_SEAWATER_PUMP_CONTAINER.get(), GuiAdvancedSeawaterPump::new);
        }
    }
}
