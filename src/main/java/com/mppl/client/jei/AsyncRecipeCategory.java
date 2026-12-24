package com.mppl.client.jei;

import com.mppl.recipe.async.AsyncPlan;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.recipe_viewer.jei.ChemicalStackRenderer;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * 化学品异步处理工厂的 JEI 分类。
 *
 * <p>每条配方是一个运行时展开出来的 {@link AsyncPlan}：左侧 5×2 输入 gauge（最多 10 个，
 * 对应机器的 10 个输入罐），右侧一个输出 gauge；下方显示最小批产量、总操作数和层数。</p>
 */
public final class AsyncRecipeCategory implements IRecipeCategory<AsyncPlan> {

    private static final int WIDTH = 176;
    private static final int HEIGHT = 122;
    private static final int GAUGE_X = 20;
    private static final int GAUGE_Y_FIRST = 10;
    private static final int GAUGE_Y_SECOND = 40;
    private static final int INPUT_GAUGE_W = 16;
    private static final int INPUT_GAUGE_H = 28;
    private static final int OUTPUT_GAUGE_X = 128;
    private static final int OUTPUT_GAUGE_Y = 10;
    private static final int OUTPUT_GAUGE_H = 58;
    private static final int ARROW_X = 72;
    private static final int ARROW_Y = 70;

    private static final ResourceLocation ARROW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/progress/right.png");
    private static final MekGaugeOverlay INPUT_OVERLAY = MekGaugeOverlay.small(MekGaugeOverlay.color("red"));
    private static final MekGaugeOverlay OUTPUT_OVERLAY = new MekGaugeOverlay(MekGaugeOverlay.color("blue"));

    private final IDrawable icon;
    private final IDrawable background;
    private final Component title;

    public AsyncRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(
                new ItemStack(MPPLRegistration.CHEMICAL_ASYNC_ITEM.get()));
        this.title = Component.translatable("jei." + MPPLRegistration.MODID + ".chemical_async");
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
    }

    @Override
    public mezz.jei.api.recipe.RecipeType<AsyncPlan> getRecipeType() {
        return CEJeiPlugin.ASYNC_TYPE;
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
    public void setRecipe(IRecipeLayoutBuilder builder, AsyncPlan recipe, IFocusGroup focuses) {
        int index = 0;
        for (Map.Entry<mekanism.api.chemical.Chemical, Long> entry : recipe.leaves().entrySet()) {
            if (index >= 10) {
                break;
            }
            int x = GAUGE_X + (index % 5) * 18;
            int y = index < 5 ? GAUGE_Y_FIRST : GAUGE_Y_SECOND;
            long amount = Math.max(1L, entry.getValue());
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                    .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                            new ChemicalStackRenderer(amount, INPUT_GAUGE_W, INPUT_GAUGE_H))
                    .setOverlay(INPUT_OVERLAY, 0, 0);
            var group = recipe.leafGroups().get(entry.getKey());
            if (group == null) {
                slot.addIngredient(MekanismJEI.TYPE_CHEMICAL,
                        new ChemicalStack(entry.getKey(), amount));
            } else {
                // 标签叶子在一个槽位里循环显示全部候选，仍然只对应一条方案/一个输入罐。
                for (var candidate : group.candidates()) {
                    slot.addIngredient(MekanismJEI.TYPE_CHEMICAL,
                            new ChemicalStack(candidate, amount));
                }
            }
            index++;
        }
        ChemicalStack output = new ChemicalStack(recipe.target(), recipe.batchOutput());
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_GAUGE_X, OUTPUT_GAUGE_Y)
                .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                        new ChemicalStackRenderer(Math.max(1L, recipe.batchOutput()), INPUT_GAUGE_W, OUTPUT_GAUGE_H))
                .setOverlay(OUTPUT_OVERLAY, 0, 0)
                .addIngredient(MekanismJEI.TYPE_CHEMICAL, output);
    }

    @Override
    public void draw(AsyncPlan recipe, IRecipeSlotsView slotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        drawArrow(graphics);
        var font = Minecraft.getInstance().font;
        Component target = recipe.target().getTextComponent();
        graphics.drawString(font, target, 8, 82, 0x404040, false);
        String info = Component.translatable("jei." + MPPLRegistration.MODID + ".chemical_async.plan_info",
                recipe.batchOutput(), recipe.totalOperations(), recipe.depth()).getString();
        graphics.drawString(font, info, 8, 94, 0x404040, false);
        String leafCount = Component.translatable("jei." + MPPLRegistration.MODID + ".chemical_async.leaf_count",
                recipe.leaves().size(), recipe.steps().size()).getString();
        graphics.drawString(font, leafCount, 8, 106, 0x404040, false);
    }

    private static void drawArrow(GuiGraphics graphics) {
        graphics.blit(ARROW_TEXTURE, ARROW_X, ARROW_Y, 0.0F, 0.0F, 32, 8, 32, 24);
        long phase = System.currentTimeMillis() % 1000L;
        int filled = (int) Math.round(32.0 * phase / 1000.0);
        if (filled > 0) {
            graphics.blit(ARROW_TEXTURE, ARROW_X, ARROW_Y, filled, 8, 0.0F, 8.0F, filled, 8, 32, 24);
        }
    }

    /** 供测试/日志：当前分类的配方类型。 */
    public static List<AsyncPlan> recipes() {
        return com.mppl.recipe.async.AsyncPlanCache.allPlans();
    }
}
