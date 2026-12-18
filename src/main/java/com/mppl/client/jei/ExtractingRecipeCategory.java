package com.mppl.client.jei;

import com.mppl.content.ExtractingTier;
import com.mppl.recipe.ExtractingRecipe;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.client.recipe_viewer.jei.ChemicalStackRenderer;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.common.inventory.container.slot.SlotOverlay;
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
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 化学浸出室（单体）的 JEI 分类，排版照 7.28 固化的做法：
 *
 * <ul>
 *   <li>坐标 = 机器 GUI 机器区：能量槽 (7,14)、液体 gauge (31,14)、化学品 gauge (54,14)、
 *       物品输入 (77,34)、长箭头 (99,39)、物品输出 (135,34)、能量条 (160,18)。</li>
 *   <li>液体 gauge：`setFluidRenderer(容量, false, 16, 58)` → 整条 gauge 是热区，tooltip 带用量。</li>
 *   <li>化学品 gauge：`ChemicalStackRenderer(配方量, 16, 58)` 同理。</li>
 *   <li>两种 gauge 都叠 {@link MekGaugeOverlay}（彩色描边 + Mek 刻度）。</li>
 *   <li>物品/能量槽用真实 Mek {@code GuiSlot} 元素，箭头用裸 blit 画在 {@code draw()}。</li>
 * </ul>
 */
public class ExtractingRecipeCategory extends net.minecraft.client.gui.components.events.AbstractContainerEventHandler
        implements IRecipeCategory<ExtractingRecipe>, IGuiWrapper {

    public static final mezz.jei.api.recipe.RecipeType<ExtractingRecipe> TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "extracting"),
                    ExtractingRecipe.class);

    private static final int WIDTH = 176;
    private static final int HEIGHT = 84;

    private static final int ENERGY_X = 7;
    private static final int ENERGY_Y = 14;
    private static final int GAUGE_Y = 14;
    private static final int GAUGE_W = MekGaugeOverlay.WIDTH;
    private static final int GAUGE_H = MekGaugeOverlay.HEIGHT;
    private static final int FLUID_GAUGE_X = 31;
    private static final int CHEM_GAUGE_X = 54;
    private static final int ITEM_IN_X = 77;
    private static final int ITEM_IO_Y = 34;
    private static final int ARROW_X = 99;
    private static final int ARROW_Y = 39;
    private static final int ITEM_OUT_X = 135;
    private static final int POWER_BAR_X = 160;
    private static final int POWER_BAR_Y = 18;
    private static final int POWER_BAR_W = 6;
    private static final int POWER_BAR_H = 50;

    private static final long TANK_CAPACITY = 10_000L;

    private static final ResourceLocation BAR_BASE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/base.png");
    private static final ResourceLocation BAR_POWER =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/vertical_power.png");
    private static final ResourceLocation ARROW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/progress/right.png");

    private final List<GuiElement> guiElements = new ArrayList<>();
    private final IDrawable icon;
    private final IDrawable background;
    private final IDrawable fluidOverlay;
    private final IDrawable chemOverlay;

    public ExtractingRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(
                MPPLRegistration.MACHINES.get(ExtractingTier.SINGLE).get()));
        // 浅色面板（边框交给 JEI 自己那圈，不重复画）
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
        this.fluidOverlay = new MekGaugeOverlay(MekGaugeOverlay.color("red"));
        this.chemOverlay = new MekGaugeOverlay(MekGaugeOverlay.color("red"));

        addSlot(SlotType.POWER, ENERGY_X, ENERGY_Y).with(SlotOverlay.POWER);
        addSlot(SlotType.INPUT, ITEM_IN_X, ITEM_IO_Y);
        addSlot(SlotType.OUTPUT, ITEM_OUT_X, ITEM_IO_Y);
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
    public mezz.jei.api.recipe.RecipeType<ExtractingRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei." + MPPLRegistration.MODID + ".extracting");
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
    public void setRecipe(IRecipeLayoutBuilder builder, ExtractingRecipe recipe, IFocusGroup focuses) {
        // 物品输入
        builder.addSlot(RecipeIngredientRole.INPUT, ITEM_IN_X, ITEM_IO_Y)
                .addItemStacks(recipe.itemInput().getRepresentations());

        // 液体：整条 gauge 当槽，tooltip 带用量
        // tag（如 minecraft:lava）会同时给出 lava 与 flowing_lava，JEI 轮播时后者贴图取不到、
        // 看起来像「液体消失」。这里归一化到 still 流体并去重，只显示一条。
        List<FluidStack> fluidReps = stillFluids(recipe.fluidInput());
        long fluidCapacity = TANK_CAPACITY;
        if (!fluidReps.isEmpty()) {
            fluidCapacity = Math.max(1L, fluidReps.get(0).getAmount());
        }
        var fluidSlot = builder.addSlot(RecipeIngredientRole.INPUT, FLUID_GAUGE_X, GAUGE_Y)
                .setFluidRenderer(fluidCapacity, false, GAUGE_W, GAUGE_H)
                .setOverlay(fluidOverlay, 0, 0);
        for (FluidStack fluid : fluidReps) {
            fluidSlot.addFluidStack(fluid.getFluid(), fluid.getAmount());
        }

        // 化学品：容量取配方量 → 满格
        var chemicalSlot = builder.addSlot(RecipeIngredientRole.INPUT, CHEM_GAUGE_X, GAUGE_Y)
                .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                        rendererFor(recipe.chemicalInput().getRepresentations()))
                .setOverlay(chemOverlay, 0, 0);
        for (ChemicalStack chemical : recipe.chemicalInput().getRepresentations()) {
            chemicalSlot.addIngredient(MekanismJEI.TYPE_CHEMICAL, chemical);
        }

        // 物品输出
        builder.addSlot(RecipeIngredientRole.OUTPUT, ITEM_OUT_X, ITEM_IO_Y)
                .addItemStack(recipe.output());
    }

    /**
     * 把流体 ingredient 的表示归一化成「still 流体」并去重。
     * 流体 tag（如 {@code minecraft:lava}）通常同时包含源流体与流动流体两项，
     * JEI 会轮流显示它们，而流动流体的仍体贴图可能取不到 → 观感上像液体消失。
     */

    private static List<FluidStack> stillFluids(
            mekanism.api.recipes.ingredients.FluidStackIngredient ingredient) {
        List<FluidStack> result = new ArrayList<>();
        java.util.Set<net.minecraft.world.level.material.Fluid> seen = new java.util.HashSet<>();
        for (FluidStack stack : ingredient.getRepresentations()) {
            if (stack.isEmpty()) {
                continue;
            }
            net.minecraft.world.level.material.Fluid fluid = stack.getFluid();
            if (fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing
                    && flowing != flowing.getSource()) {
                fluid = flowing.getSource();
            }
            if (seen.add(fluid)) {
                result.add(new FluidStack(fluid, stack.getAmount()));
            }
        }
        return result;
    }

    private static ChemicalStackRenderer rendererFor(List<ChemicalStack> stacks) {
        long capacity = TANK_CAPACITY;
        for (ChemicalStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                capacity = Math.max(1L, stack.getAmount());
                break;
            }
        }
        return new ChemicalStackRenderer(capacity, GAUGE_W, GAUGE_H);
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, ExtractingRecipe recipe, IFocusGroup focuses) {
        // 与 Mek BaseRecipeCategory 相同：GUI 事件监听器 + 在 draw 里用真实鼠标坐标渲染，槽位悬停才会整格高亮
        for (GuiElement element : guiElements) {
            extras.addGuiEventListener(new mekanism.client.recipe_viewer.jei.MekJeiWidget(element));
        }
    }

    @Override
    public void draw(ExtractingRecipe recipe, IRecipeSlotsView slotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        int mx = (int) mouseX;
        int my = (int) mouseY;
        for (GuiElement element : guiElements) {
            element.renderShifted(graphics, mx, my, 0);
        }
        for (GuiElement element : guiElements) {
            element.onRenderForeground(graphics, mx, my, 0, 0);
        }
        drawArrow(graphics);
        drawPowerBar(graphics);
    }

    /** Mek 机器 GUI 的长箭头（32×8）+ 从左到右的进度揭示 */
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

        graphics.blit(BAR_POWER, ix, iy, iw, ih, 0.0F, 0.0F, 4, 52, 4, 52);
        for (int i = 1; i <= 3; i++) {
            int ly = iy + i * (ih / 4);
            graphics.fill(ix, ly, ix + iw, ly + 1, 0x66FFFFFF);
        }
    }

    /** 把单个 Mek GUI 元素包装成 JEI 可渲染的 drawable */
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
