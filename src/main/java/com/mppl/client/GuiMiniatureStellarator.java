package com.mppl.client;

import com.mppl.content.tile.TileEntityMiniatureStellarator;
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
 * 微缩仿星器 GUI：化学品（氘氚燃料）+ 物品（球）+ 额外槽 -> 残片。
 *
 * <p>布局参考 Mek 的加压反应室（化学入 + 物品入 → 物品出 + 额外容器槽）：
 * 能量槽在左上角 (8,18)，化学品 gauge (26,14)，物品输入 (52,30)，额外槽 (52,54)，
 * 箭头 (76,38)，输出 (112,30)，最右竖直电量条 (160,18)。
 * 额外槽的边框由 Mek 的 GUI 槽位系统按 DataType.EXTRA 自动绘制（gui/slot/extra.png），
 * 与 JEI 的 SlotType.EXTRA 槽完全相同，不再自绘。</p>
 */
public class GuiMiniatureStellarator extends GuiConfigurableTile<TileEntityMiniatureStellarator,
        MekanismTileContainer<TileEntityMiniatureStellarator>> {

    public GuiMiniatureStellarator(MekanismTileContainer<TileEntityMiniatureStellarator> container,
                                   Inventory inventory, Component title) {
        super(container, inventory, title);
        this.dynamicSlots = true;
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
    }

    /** 供 JEI 点击区计算箭头位置 */
    public TileEntityMiniatureStellarator getTile() {
        return tile;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();

        addRenderableWidget(new GuiChemicalGauge(() -> tile.getInputTank(), () -> List.of(tile.getInputTank()),
                GaugeType.get(GaugeInfo.ORANGE, GaugeOverlay.STANDARD), this, 31, 14));

        addRenderableWidget(MPPLGuiHelper.progress(this,
                MPPLGuiHelper.progressHandler(tile::getProgress, tile::getTicksRequired),
                ProgressType.RIGHT, 77, 39));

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
            event.register(MPPLRegistration.STELLARATOR_CONTAINER.get(), GuiMiniatureStellarator::new);
        }
    }
}
