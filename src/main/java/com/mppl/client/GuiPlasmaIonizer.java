package com.mppl.client;

import com.mppl.content.tile.TileEntityPlasmaIonizer;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.client.gui.element.gauge.GaugeInfo;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.progress.ProgressType;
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

/**
 * 等离子化器 GUI：化学品（反物质）+ 物品（原矿）-> 化学品（等离子体）。
 *
 * <p>与仿星器同一套排版规则（参考加压反应室）：能量槽左上角 (8,18)、
 * 输入 gauge (26,14)、物品槽 (52,38)、箭头 (76,38)、输出 gauge (112,14)、电量条 (160,18)。</p>
 */
public class GuiPlasmaIonizer extends GuiConfigurableTile<TileEntityPlasmaIonizer,
        MekanismTileContainer<TileEntityPlasmaIonizer>> {

    public GuiPlasmaIonizer(MekanismTileContainer<TileEntityPlasmaIonizer> container,
                            Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    /** 供 JEI 点击区计算箭头位置 */
    public TileEntityPlasmaIonizer getTile() {
        return tile;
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
            event.register(MPPLRegistration.PLASMA_IONIZER_CONTAINER.get(), GuiPlasmaIonizer::new);
        }
    }
}
