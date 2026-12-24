package com.mppl.client.jei;

import com.mppl.MPPLConfig;
import com.mppl.recipe.GrindingRecipe;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.gui.GuiUtils;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 研磨机 JEI 分类；排版参考 Mekanism 融合机（combiner）：两个物品输入槽、一个输出槽、
 * 盒状进度条（ProgressType.BAR）和上箭头。分类尺寸 144×54，坐标采用融合机分类的相对坐标。
 */
public final class GrindingRecipeCategory implements IRecipeCategory<GrindingRecipe> {

    public static final mezz.jei.api.recipe.RecipeType<GrindingRecipe> TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "grinding"),
                    GrindingRecipe.class);

    private static final int WIDTH = 144;
    private static final int HEIGHT = 54;
    private static final int MAIN_X = 36;
    private static final int MAIN_Y = 1;
    private static final int EXTRA_X = 36;
    private static final int EXTRA_Y = 37;
    private static final int OUTPUT_X = 88;
    private static final int OUTPUT_Y = 19;
    private static final int POWER_X = 11;
    private static final int POWER_Y = 19;
    private static final int ARROW_X = 40;
    private static final int ARROW_Y = 22;
    private static final int PROGRESS_X = 58;
    private static final int PROGRESS_Y = 22;
    // 融合机 JEI 的能量条元素在 GUI 坐标 (164,15)，分类偏移 (-28,-16) 后落在 (136,-1)。
    private static final int ENERGY_X = 136;
    private static final int ENERGY_Y = -1;

    private static final ResourceLocation INPUT_SLOT =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/input.png");
    private static final ResourceLocation EXTRA_SLOT =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/extra.png");
    private static final ResourceLocation OUTPUT_SLOT =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/output.png");
    private static final ResourceLocation POWER_SLOT =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/power.png");
    private static final ResourceLocation POWER_OVERLAY =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/slot/overlay_power.png");
    private static final ResourceLocation POWER_BAR_BASE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/base.png");
    private static final ResourceLocation POWER_BAR_FILL =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/vertical_power.png");
    private static final ResourceLocation UP_ARROW =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/up_arrow.png");
    private static final ResourceLocation PROGRESS_BAR =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/progress/bar.png");

    private final IDrawable icon;
    private final Component title;

    public GrindingRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(MPPLRegistration.GRINDER_ITEM.get()));
        this.title = Component.translatable("jei." + MPPLRegistration.MODID + ".grinding");
    }

    @Override
    public mezz.jei.api.recipe.RecipeType<GrindingRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return title;
    }

    @Override
    public IDrawable getBackground() {
        // 与融合机一致：不绘制额外的浅灰面板，让 JEI 默认边框和槽位显示。
        return null;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, GrindingRecipe recipe, IFocusGroup focuses) {
        // Mekanism 的槽位贴图比 JEI 物品热区大 1px，物品热区要落在 18x18 槽框内部。
        builder.addSlot(RecipeIngredientRole.INPUT, MAIN_X + 1, MAIN_Y + 1)
                .addItemStacks(recipe.mainInput().getRepresentations());
        builder.addSlot(RecipeIngredientRole.INPUT, EXTRA_X + 1, EXTRA_Y + 1)
                .addItemStacks(recipe.extraInput().getRepresentations());
        long multiplier = Math.max(1L, MPPLConfig.grindingMultiplier());
        ItemStack output = recipe.baseOutput().copy();
        if (!output.isEmpty()) {
            output.setCount((int) Math.min(Integer.MAX_VALUE, output.getCount() * multiplier));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X + 1, OUTPUT_Y + 1)
                .addItemStack(output);
    }

    @Override
    public void draw(GrindingRecipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        graphics.blit(INPUT_SLOT, MAIN_X, MAIN_Y, 0.0F, 0.0F, 18, 18, 18, 18);
        graphics.blit(EXTRA_SLOT, EXTRA_X, EXTRA_Y, 0.0F, 0.0F, 18, 18, 18, 18);
        graphics.blit(OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y, 0.0F, 0.0F, 18, 18, 18, 18);
        graphics.blit(POWER_SLOT, POWER_X, POWER_Y, 0.0F, 0.0F, 18, 18, 18, 18);
        graphics.blit(POWER_OVERLAY, POWER_X, POWER_Y, 0.0F, 0.0F, 18, 18, 18, 18);
        graphics.blit(UP_ARROW, ARROW_X, ARROW_Y, 0.0F, 0.0F, 8, 10, 8, 10);
        graphics.blit(PROGRESS_BAR, PROGRESS_X, PROGRESS_Y, 0.0F, 0.0F, 25, 9, 25, 27);
        int filled = (int) Math.round(23.0 * (System.currentTimeMillis() % 1000L) / 1000.0);
        if (filled > 0) {
            graphics.fill(PROGRESS_X + 1, PROGRESS_Y + 1, PROGRESS_X + 1 + filled,
                    PROGRESS_Y + 8, 0xFFD8E8D8);
        }
        // 与 Mekanism 融合机 JEI 同款的满能量条（6x54 底框 + 4x52 绿色填充）。
        GuiUtils.renderExtendedTexture(graphics, POWER_BAR_BASE, 2, 2,
                ENERGY_X, ENERGY_Y, 6, 54);
        graphics.blit(POWER_BAR_FILL, ENERGY_X + 1, ENERGY_Y + 1,
                0.0F, 0.0F, 4, 52, 4, 52);
    }
}
