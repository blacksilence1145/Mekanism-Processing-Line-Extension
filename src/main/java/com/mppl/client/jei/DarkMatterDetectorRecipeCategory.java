package com.mppl.client.jei;

import com.mppl.content.tile.TileEntityDarkMatterDetector;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.recipe_viewer.jei.ChemicalStackRenderer;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.common.util.MekanismUtils;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * JEI page for the dark matter detector. The detector has no JSON recipe type; this category
 * mirrors its GUI: liquid xenon input gauge, dark matter output gauge, an information screen and
 * the vertical power bar. One synthetic recipe is registered by {@link CEJeiPlugin}.
 */
public final class DarkMatterDetectorRecipeCategory
        implements IRecipeCategory<DarkMatterDetectorRecipeCategory.Display> {

    public record Display(FluidStack input, ChemicalStack output, long energyPerTick) {
    }

    public static final RecipeType<Display> TYPE = new RecipeType<>(
            ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "dark_matter_detector"),
            Display.class);

    private static final int WIDTH = 176;
    private static final int HEIGHT = 96;
    private static final int FLUID_X = 6;
    private static final int CHEMICAL_X = 28;
    private static final int GAUGE_Y = 13;
    private static final int GAUGE_W = 16;
    private static final int GAUGE_H = 58;
    private static final int SCREEN_X = 54;
    private static final int SCREEN_Y = 13;
    private static final int SCREEN_W = 100;
    private static final int SCREEN_H = 58;
    private static final int POWER_BAR_X = 164;
    private static final int POWER_BAR_Y = 15;
    private static final int POWER_BAR_W = 6;
    private static final int POWER_BAR_H = 50;
    private static final int TEXT_Y = HEIGHT - 20;

    private static final ResourceLocation BAR_BASE =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/base.png");
    private static final ResourceLocation BAR_POWER =
            ResourceLocation.fromNamespaceAndPath("mekanism", "gui/bar/vertical_power.png");

    private final IDrawable icon;
    private final IDrawable background;
    private final IDrawable fluidOverlay;
    private final IDrawable chemicalOverlay;

    public DarkMatterDetectorRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(MPPLRegistration.DARK_MATTER_DETECTOR_ITEM.get()));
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
        this.fluidOverlay = new MekGaugeOverlay(MekGaugeOverlay.color("blue"));
        this.chemicalOverlay = new MekGaugeOverlay(MekGaugeOverlay.color("red"));
    }

    @Override
    public RecipeType<Display> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei." + MPPLRegistration.MODID + ".dark_matter_detector");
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
    public void setRecipe(IRecipeLayoutBuilder builder, Display recipe, IFocusGroup focuses) {
        FluidStack input = recipe.input();
        long fluidCapacity = Math.max(1L, input.getAmount());
        builder.addSlot(RecipeIngredientRole.INPUT, FLUID_X, GAUGE_Y)
                .setFluidRenderer(fluidCapacity, false, GAUGE_W, GAUGE_H)
                .setOverlay(fluidOverlay, 0, 0)
                .addFluidStack(input.getFluid(), input.getAmount());

        ChemicalStack output = recipe.output();
        long chemicalCapacity = Math.max(1L, output.getAmount());
        builder.addSlot(RecipeIngredientRole.OUTPUT, CHEMICAL_X, GAUGE_Y)
                .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL,
                        new ChemicalStackRenderer(chemicalCapacity, GAUGE_W, GAUGE_H))
                .setOverlay(chemicalOverlay, 0, 0)
                .addIngredient(MekanismJEI.TYPE_CHEMICAL, output);
    }

    @Override
    public void draw(Display recipe, IRecipeSlotsView slotsView, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        graphics.fill(SCREEN_X, SCREEN_Y, SCREEN_X + SCREEN_W, SCREEN_Y + SCREEN_H, 0xFF101010);

        Minecraft minecraft = Minecraft.getInstance();
        int textX = SCREEN_X + 4;
        int textY = SCREEN_Y + 4;
        Component energy = Component.translatable("gui.mppl.detector.energy_usage",
                MekanismUtils.getEnergyDisplayShort(recipe.energyPerTick()).copy()
                        .append(Component.literal("/t")));
        graphics.drawString(minecraft.font, energy, textX, textY, 0xFFE0E0E0, false);
        textY += 11;
        graphics.drawString(minecraft.font,
                Component.translatable("jei." + MPPLRegistration.MODID + ".dark_matter_detector.ticks",
                        TileEntityDarkMatterDetector.BASE_TICKS_REQUIRED),
                textX, textY, 0xFFE0E0E0, false);
        textY += 11;
        graphics.drawString(minecraft.font,
                Component.translatable("jei." + MPPLRegistration.MODID + ".dark_matter_detector.speed"),
                textX, textY, 0xFFE0E0E0, false);

        graphics.drawString(minecraft.font,
                Component.translatable("jei." + MPPLRegistration.MODID + ".dark_matter_detector.depth"),
                6, TEXT_Y, 0xFF404040, false);
        graphics.drawString(minecraft.font,
                Component.translatable("jei." + MPPLRegistration.MODID + ".dark_matter_detector.end"),
                6, TEXT_Y + 10, 0xFF404040, false);

        drawPowerBar(graphics);
    }

    /** Full power bar in the same style as the machine GUI. */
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
}
