package com.mppl.client.jei;

import com.mppl.recipe.ProcessingRecipe;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.client.recipe_viewer.jei.ChemicalStackRenderer;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 单体机器的 JEI 分类（微缩托卡马克 / 微缩仿星器），版面照机器 GUI，参考 Mek 的
 * {@code BaseRecipeCategory} 做法。
 *
 * <ul>
 *   <li>化学 gauge：JEI 槽 + {@code ChemicalStackRenderer(capacity=配方量, 16, 58)} 做罐体填充，
 *       再用 {@code setOverlay(Mek 的 gauge overlay)} 盖上边框与刻度；整条 16×58 是悬停热区。</li>
 *   <li>物品/能量/额外槽：真实 Mek {@code GuiSlot} 元素（能量槽带 {@code SlotOverlay.POWER} 闪电）。</li>
 *   <li>箭头：Mek 机器 GUI 的长箭头 {@code gui/progress/right.png}(32×8)，用 JEI 的
 *       {@code createAnimatedDrawable(..., StartDirection.LEFT)} 做进度动画。</li>
 *   <li>能量条：Mek {@code gui/bar/base.png} 边框 + {@code gui/bar/vertical_power.png} 满电贴图 + 浅灰条纹。</li>
 * </ul>
 */
public class ProcessingRecipeCategory extends net.minecraft.client.gui.components.events.AbstractContainerEventHandler
        implements IRecipeCategory<ProcessingRecipe>, IGuiWrapper {

    private static final int WIDTH = 176;
    private static final int HEIGHT = 84;

    private static final int ENERGY_X = 7;
    private static final int ENERGY_Y = 14;
    private static final int GAUGE_Y = 14;
    private static final int GAUGE_W = 16;
    private static final int GAUGE_H = 58;
    private static final int IN_GAUGE_X = 31;
    private static final int ITEM_IN_X = 55;
    private static final int ITEM_IN_Y = 34;
    private static final int EXTRA_Y = 55;
    private static final int ARROW_X = 76;
    private static final int ARROW_Y = 39;
    private static final int OUT_GAUGE_X = 115;
    private static final int ITEM_OUT_X = 113;
    private static final int POWER_BAR_X = 160;
    private static final int POWER_BAR_Y = 18;
    private static final int POWER_BAR_W = 6;
    private static final int POWER_BAR_H = 50;

    private static final ResourceLocation GAUGE_OVERLAY =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/gauge/standard.png");
    private static final ResourceLocation BAR_BASE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/base.png");
    private static final ResourceLocation BAR_POWER =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/vertical_power.png");
    private static final ResourceLocation ARROW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/progress/right.png");

    private final List<GuiElement> guiElements = new ArrayList<>();
    private final mezz.jei.api.recipe.RecipeType<ProcessingRecipe> type;
    private final Component title;
    private final IDrawable icon;
    private final IDrawable background;
    private final IDrawable inOverlay;
    private final IDrawable outOverlay;
    private final boolean chemicalOutput;
    private final boolean extraSlot;

    public ProcessingRecipeCategory(IGuiHelper guiHelper,
                                    mezz.jei.api.recipe.RecipeType<ProcessingRecipe> type,
                                    Component title, ItemStack iconStack,
                                    boolean chemicalOutput, boolean extraSlot,
                                    ResourceLocation inColor, ResourceLocation outColor) {
        this.type = type;
        this.title = title;
        this.icon = guiHelper.createDrawableItemStack(iconStack);
        this.chemicalOutput = chemicalOutput;
        this.extraSlot = extraSlot;
        // Mek 的 gauge 边框 + 刻度（盖在罐体上层）
        this.inOverlay = new MekGaugeOverlay(inColor);
        this.outOverlay = new MekGaugeOverlay(outColor);


        // 面板：只保留浅色边框（深色那圈去掉）
        this.background = new IDrawable() {
            @Override
            public int getWidth() {
                return WIDTH;
            }

            @Override
            public int getHeight() {
                return HEIGHT;
            }

            @Override
            public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
                graphics.fill(xOffset, yOffset, xOffset + WIDTH, yOffset + HEIGHT, 0xFFC6C6C6);
            }
        };

        // 真实 Mek 槽框；能量槽补上闪电（SlotOverlay.POWER）
        addSlot(SlotType.POWER, ENERGY_X, ENERGY_Y).with(SlotOverlay.POWER);
        addSlot(SlotType.INPUT, ITEM_IN_X, ITEM_IN_Y);
        if (extraSlot) {
            // 恢复为空白额外槽贴图（不带 ghost 物品）
            addSlot(SlotType.EXTRA, ENERGY_X, EXTRA_Y);
        }
        if (!chemicalOutput) {
            addSlot(SlotType.OUTPUT, ITEM_OUT_X, ITEM_IN_Y);
        }
    }

    private GuiSlot addSlot(SlotType slotType, int x, int y) {
        GuiSlot slot = new GuiSlot(slotType, this, x - 1, y - 1);
        slot.setRenderHover(true);
        guiElements.add(slot);
        return slot;
    }

    // ---- IGuiWrapper ----

    @Override
    public int getGuiLeft() {
        return 0;
    }

    @Override
    public int getGuiTop() {
        return 0;
    }

    @Override
    public int getXSize() {
        return WIDTH;
    }

    @Override
    public int getYSize() {
        return HEIGHT;
    }

    @Override
    public List<GuiElement> children() {
        return guiElements;
    }

    // ---- IRecipeCategory ----

    @Override
    public mezz.jei.api.recipe.RecipeType<ProcessingRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ProcessingRecipe recipe, IFocusGroup focuses) {
        // 化学 gauge：罐体填充 + Mek overlay（刻度/边框），整条 16×58 都是热区
        recipe.chemicalInput().ifPresent(ingredient -> {
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, IN_GAUGE_X, GAUGE_Y)
                    .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                            rendererFor(ingredient.getRepresentations()))
                    .setOverlay(inOverlay, 0, 0);
            for (ChemicalStack chemical : ingredient.getRepresentations()) {
                slot.addIngredient(MekanismJEI.TYPE_CHEMICAL, chemical);
            }
        });

        builder.addSlot(RecipeIngredientRole.INPUT, ITEM_IN_X, ITEM_IN_Y)
                .addItemStacks(recipe.itemInput().getRepresentations());


        if (chemicalOutput) {
            recipe.chemicalOutput().ifPresent(stack ->
                    builder.addSlot(RecipeIngredientRole.OUTPUT, OUT_GAUGE_X, GAUGE_Y)
                            .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                                    rendererFor(List.of(stack)))
                            .setOverlay(outOverlay, 0, 0)
                            .addIngredient(MekanismJEI.TYPE_CHEMICAL, stack));
        } else {
            recipe.itemOutput().ifPresent(stack ->
                    builder.addSlot(RecipeIngredientRole.OUTPUT, ITEM_OUT_X, ITEM_IN_Y)
                            .addItemStack(stack));
        }
    }

    /** gauge 渲染器：容量取配方用量 → 满格；16×58 决定 JEI 槽大小（整条热区） */
    private static ChemicalStackRenderer rendererFor(List<ChemicalStack> stacks) {
        long capacity = 10_000L;
        for (ChemicalStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                capacity = Math.max(1L, stack.getAmount());
                break;
            }
        }
        return new ChemicalStackRenderer(capacity, GAUGE_W, GAUGE_H);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, ProcessingRecipe recipe, IFocusGroup focuses) {
        // 与 Mek BaseRecipeCategory 一致：元素作为 GUI 事件监听器，并在 draw 里用真实鼠标坐标渲染，
        // 这样 GuiSlot 的悬停高亮/ghost 槽效果才会生效。
        for (GuiElement element : guiElements) {
            extras.addGuiEventListener(new mekanism.client.recipe_viewer.jei.MekJeiWidget(element));
        }
    }

    @Override
    public void draw(ProcessingRecipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        int mx = (int) mouseX;
        int my = (int) mouseY;
        for (GuiElement element : guiElements) {
            element.renderShifted(graphics, mx, my, 0);
        }
        for (GuiElement element : guiElements) {
            element.onRenderForeground(graphics, mx, my, 0, 0);
        }
        drawPowerBar(graphics);
        drawArrow(graphics);
    }

    /** Mek 机器 GUI 的长箭头（gui/progress/right.png，32×8）+ 从左向右的进度填充 */
    private static void drawArrow(GuiGraphics graphics) {
        graphics.blit(ARROW_TEXTURE, ARROW_X, ARROW_Y, 0.0F, 0.0F, 32, 8, 32, 24);
        long phase = System.currentTimeMillis() % 1000L;
        int filled = (int) Math.round(32.0 * phase / 1000.0);
        if (filled > 0) {
            graphics.blit(ARROW_TEXTURE, ARROW_X, ARROW_Y, filled, 8, 0.0F, 8.0F, filled, 8, 32, 24);
        }
    }

    /** 能量条：Mek base.png 边框 + 满电贴图 + 浅灰条纹 */
    private static void drawPowerBar(GuiGraphics graphics) {
        int x = POWER_BAR_X;
        int y = POWER_BAR_Y;
        int w = POWER_BAR_W;
        int h = POWER_BAR_H;
        int ix = x + 1;
        int iy = y + 1;
        int iw = w - 2;
        int ih = h - 2;

        graphics.blit(BAR_BASE, x, y, 1, 1, 0, 0, 1, 1, 5, 5);
        graphics.blit(BAR_BASE, x + w - 1, y, 1, 1, 4, 0, 1, 1, 5, 5);
        graphics.blit(BAR_BASE, x, y + h - 1, 1, 1, 0, 4, 1, 1, 5, 5);
        graphics.blit(BAR_BASE, x + w - 1, y + h - 1, 1, 1, 4, 4, 1, 1, 5, 5);
        graphics.blit(BAR_BASE, ix, y, iw, 1, 1, 0, 3, 1, 5, 5);
        graphics.blit(BAR_BASE, ix, y + h - 1, iw, 1, 1, 4, 3, 1, 5, 5);
        graphics.blit(BAR_BASE, x, iy, 1, ih, 0, 1, 1, 3, 5, 5);
        graphics.blit(BAR_BASE, x + w - 1, iy, 1, ih, 4, 1, 1, 3, 5, 5);

        // 满电：整条铺 Mek 的能量贴图
        graphics.blit(BAR_POWER, ix, iy, iw, ih, 0.0F, 0.0F, 4, 52, 4, 52);
        // 浅灰分段条纹
        for (int i = 1; i <= 3; i++) {
            int ly = iy + i * (ih / 4);
            graphics.fill(ix, ly, ix + iw, ly + 1, 0x66FFFFFF);
        }
    }

    /** 把单个 Mek GUI 元素包装成 JEI 可渲染的 drawable（元素自带坐标） */
    private record ElementDrawable(GuiElement element) implements IDrawable {
        @Override
        public int getWidth() {
            return element.getWidth();
        }

        @Override
        public int getHeight() {
            return element.getHeight();
        }

        @Override
        public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
            element.renderShifted(graphics, -1, -1, 0);
        }
    }
}

