package com.mppl.client;

import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.network.ToggleSortingPayload;
import mekanism.client.SpecialColors;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiInsetElement;
import mekanism.client.render.IFancyFontRenderer;
import mekanism.client.render.MekanismRenderer;
import mekanism.common.MekanismLang;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.text.BooleanStateDisplay;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 「自动平分」侧栏页签。
 *
 * <p>外观与行为对齐 Mekanism 工厂自带的 {@code GuiSortingTab}：复用同一张 {@code mekanism:gui/sorting.png}
 * 与同一套文案 / 配色，位置也放在同一处（左侧 y=62），因此在原生工厂 GUI 与本模组工厂 GUI 里观感一致。</p>
 *
 * <p>区别只在点击后发的包：原生工厂走 {@code PacketGuiInteract.AUTO_SORT_BUTTON}（只认 {@code TileEntityFactory}），
 * 这里走本模组的 {@link ToggleSortingPayload}。</p>
 */
public class GuiSortingTab extends GuiInsetElement<TileEntityLeachingFactory> {

    public GuiSortingTab(IGuiWrapper gui, TileEntityLeachingFactory tile) {
        super(MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "sorting.png"),
                gui, tile, -26, 62, 35, 18, true);
        setTooltip(MekanismLang.AUTO_SORT);
    }

    @Override
    public void drawBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.drawBackground(graphics, mouseX, mouseY, partialTick);
        drawScrollingString(graphics,
                BooleanStateDisplay.OnOff.of(dataSource.isSorting()).getTextComponent(),
                0, 24, IFancyFontRenderer.TextAlignment.CENTER, titleTextColor(), 3, false);
    }

    @Override
    protected void colorTab(GuiGraphics graphics) {
        MekanismRenderer.color(graphics, SpecialColors.TAB_FACTORY_SORT);
    }

    @Override
    public void onClick(double mouseX, double mouseY, int button) {
        PacketDistributor.sendToServer(new ToggleSortingPayload(dataSource.getBlockPos()));
    }
}
