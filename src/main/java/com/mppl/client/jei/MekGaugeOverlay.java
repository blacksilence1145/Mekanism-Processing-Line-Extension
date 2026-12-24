package com.mppl.client.jei;

import mezz.jei.api.gui.drawable.IDrawable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * gauge 的 overlay（盖在 JEI 罐体填充之上），照 Mek 的组成：
 * {@code gui/gauge/<color>.png}（5×5 颜色块）只画**边框**给出彩色描边，
 * 再叠 {@code gui/gauge/<overlay>.png} 的刻度。
 *
 * <p>注意：overlay 由 JEI 的槽渲染器绘制，所以这里可以放心用裸 `blit`。</p>
 */
public record MekGaugeOverlay(ResourceLocation colorBorder, ResourceLocation ticks,
                              int width, int height) implements IDrawable {

    public static final int WIDTH = 16;
    public static final int HEIGHT = 58;

    private static final ResourceLocation STANDARD_TICKS =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/gauge/standard.png");
    private static final ResourceLocation SMALL_TICKS =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/gauge/small.png");

    public MekGaugeOverlay(ResourceLocation colorBorder) {
        this(colorBorder, STANDARD_TICKS, WIDTH, HEIGHT);
    }

    public static MekGaugeOverlay small(ResourceLocation colorBorder) {
        return new MekGaugeOverlay(colorBorder, SMALL_TICKS, 16, 28);
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void draw(GuiGraphics graphics, int x, int y) {
        int w = width;
        int h = height;
        // 5×5 颜色块只取边框（1px 四角 + 拉伸的四边），中心留空不盖住罐体
        graphics.blit(colorBorder, x, y, 1, 1, 0, 0, 1, 1, 5, 5);
        graphics.blit(colorBorder, x + w - 1, y, 1, 1, 4, 0, 1, 1, 5, 5);
        graphics.blit(colorBorder, x, y + h - 1, 1, 1, 0, 4, 1, 1, 5, 5);
        graphics.blit(colorBorder, x + w - 1, y + h - 1, 1, 1, 4, 4, 1, 1, 5, 5);
        graphics.blit(colorBorder, x + 1, y, w - 2, 1, 1, 0, 3, 1, 5, 5);
        graphics.blit(colorBorder, x + 1, y + h - 1, w - 2, 1, 1, 4, 3, 1, 5, 5);
        graphics.blit(colorBorder, x, y + 1, 1, h - 2, 0, 1, 1, 3, 5, 5);
        graphics.blit(colorBorder, x + w - 1, y + 1, 1, h - 2, 4, 1, 1, 3, 5, 5);
        // Mek 的刻度
        graphics.blit(ticks, x, y, 0.0F, 0.0F, w, h, w, h);
    }

    /** 常用颜色块路径 */
    public static ResourceLocation color(String name) {
        return ResourceLocation.fromNamespaceAndPath("mekanism", "gui/gauge/" + name + ".png");
    }
}
