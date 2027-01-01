package com.mppl.client.jei;

import com.mppl.MPPLConfig;
import com.mppl.MPPLMod;
import com.mppl.content.tile.TileEntityDarkMatterDetector;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.content.FactorySeries;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** JEI 插件：浸出工厂分类 + 等离子化器/微缩仿星器两个独立分类 */
@JeiPlugin
public class CEJeiPlugin implements IModPlugin {

    private static mezz.jei.api.runtime.IJeiRuntime runtime;
    /** Items hidden from JEI by the current ore-ratio configuration. */
    private static final Set<Item> hiddenItems = new LinkedHashSet<>();
    /** Chemicals hidden from JEI by the current ore-ratio configuration. */
    private static final Set<mekanism.api.chemical.Chemical> hiddenChemicals = new LinkedHashSet<>();

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "jei_plugin");

    public static final mezz.jei.api.recipe.RecipeType<ProcessingRecipe> PLASMA_TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "plasma_ionizing"),
                    ProcessingRecipe.class);

    public static final mezz.jei.api.recipe.RecipeType<ProcessingRecipe> STELLARATOR_TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "cracking"),
                    ProcessingRecipe.class);

    /** 研磨机 / 17 级研磨工厂：1 矿粉 + 1 砂叶粉 → 致密粉。 */
    public static final mezz.jei.api.recipe.RecipeType<com.mppl.recipe.GrindingRecipe> GRINDING_TYPE =
            GrindingRecipeCategory.TYPE;

    /** 暗物质探测器：高纯液态氙 → 暗物质（固定转换，无 JSON 配方）。 */
    public static final mezz.jei.api.recipe.RecipeType<DarkMatterDetectorRecipeCategory.Display> DARK_MATTER_DETECTOR_TYPE =
            DarkMatterDetectorRecipeCategory.TYPE;

    /** 化学品异步处理工厂：配方对象是运行时展开的 AsyncPlan，不是 Minecraft Recipe 注册表。 */
    public static final mezz.jei.api.recipe.RecipeType<com.mppl.recipe.async.AsyncPlan> ASYNC_TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "chemical_async"),
                    com.mppl.recipe.async.AsyncPlan.class);

    /** MekanismElements 的无限矿石再处理分类（UID 与原模组一致，只追加催化剂） */
    public static final mezz.jei.api.recipe.RecipeType<fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe> REPROCESSING_TYPE =
            new mezz.jei.api.recipe.RecipeType<>(
                    ResourceLocation.fromNamespaceAndPath("mekanismelements", "infinity_ore_reprocessing"),
                    fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe.class);

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime newRuntime) {
        runtime = newRuntime;
        hiddenItems.clear();
        hiddenChemicals.clear();
        refreshHiddenItems();
    }

    /**
     * Recompute which intermediate items must be hidden from JEI. This is called when JEI becomes
     * available; the config values are normalized during config load. A running client needs a
     * recipe reload/restart for recipe conditions to change, so this mirrors the startup state.
     */
    public static void refreshHiddenItems() {
        if (runtime == null) {
            return;
        }
        Set<Item> desired = new LinkedHashSet<>();
        Set<mekanism.api.chemical.Chemical> desiredChemicals = new LinkedHashSet<>();
        if (MPPLConfig.crackingRatio() <= 0L || MPPLConfig.pelletRatio() <= 0L) {
            MPPLRegistration.ORE_FRAGMENT.values().forEach(item -> desired.add(item.get()));
            MPPLRegistration.ORE_PELLET.values().forEach(item -> desired.add(item.get()));
        }
        if (MPPLConfig.crackingRatio() <= 0L) {
            MPPLRegistration.ORE_PLASMA.values().forEach(item -> desiredChemicals.add(item.get()));
        }
        if (MPPLConfig.grindingRatio() <= 0L) {
            MPPLRegistration.ORE_HALOGEN_DUST.values().forEach(item -> desired.add(item.get()));
            MPPLRegistration.ORE_DENSE_DUST.values().forEach(item -> desired.add(item.get()));
        }

        Set<Item> toHide = new LinkedHashSet<>(desired);
        toHide.removeAll(hiddenItems);
        Set<Item> toRestore = new LinkedHashSet<>(hiddenItems);
        toRestore.removeAll(desired);

        var manager = runtime.getIngredientManager();
        if (!toRestore.isEmpty()) {
            manager.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                    toRestore.stream().map(ItemStack::new).toList());
            hiddenItems.removeAll(toRestore);
        }
        if (!toHide.isEmpty()) {
            manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                    toHide.stream().map(ItemStack::new).toList());
            hiddenItems.addAll(toHide);
        }
        Set<mekanism.api.chemical.Chemical> chemicalsToHide = new LinkedHashSet<>(desiredChemicals);
        chemicalsToHide.removeAll(hiddenChemicals);
        Set<mekanism.api.chemical.Chemical> chemicalsToRestore = new LinkedHashSet<>(hiddenChemicals);
        chemicalsToRestore.removeAll(desiredChemicals);
        if (!chemicalsToRestore.isEmpty()) {
            manager.addIngredientsAtRuntime(MekanismJEI.TYPE_CHEMICAL,
                    chemicalsToRestore.stream()
                            .map(chemical -> new mekanism.api.chemical.ChemicalStack(chemical, 1L))
                            .toList());
            hiddenChemicals.removeAll(chemicalsToRestore);
        }
        if (!chemicalsToHide.isEmpty()) {
            manager.removeIngredientsAtRuntime(MekanismJEI.TYPE_CHEMICAL,
                    chemicalsToHide.stream()
                            .map(chemical -> new mekanism.api.chemical.ChemicalStack(chemical, 1L))
                            .toList());
            hiddenChemicals.addAll(chemicalsToHide);
        }
        if (!toHide.isEmpty() || !toRestore.isEmpty() || !chemicalsToHide.isEmpty() || !chemicalsToRestore.isEmpty()) {
            MPPLMod.LOGGER.info("[mppl] JEI hidden ore intermediates={} chemicals={} (crackingRatio={}, grindingRatio={})",
                    hiddenItems.size(), hiddenChemicals.size(),
                    MPPLConfig.crackingRatio(), MPPLConfig.grindingRatio());
        }
    }

    /** 供客户端自检打开 JEI 页面截图用 */
    public static mezz.jei.api.runtime.IJeiRuntime runtime() {
        return runtime;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    private static net.minecraft.resources.ResourceLocation gauge(String color) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "gui/gauge/" + color + ".png");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ExtractingRecipeCategory(guiHelper),
                // 微缩托卡马克：化学入 + 物品入 -> 化学出
                new ProcessingRecipeCategory(guiHelper, PLASMA_TYPE,
                        Component.translatable("jei." + MPPLRegistration.MODID + ".plasma_ionizing"),
                        new ItemStack(MPPLRegistration.PLASMA_IONIZER.get()),
                        true, false, gauge("red"), gauge("blue")),
                // 微缩仿星器：化学入 + 物品入（+额外槽）-> 物品出
                new ProcessingRecipeCategory(guiHelper, STELLARATOR_TYPE,
                        Component.translatable("jei." + MPPLRegistration.MODID + ".cracking"),
                        new ItemStack(MPPLRegistration.STELLARATOR.get()),
                        false, true, gauge("red"), gauge("blue")),
                new AsyncRecipeCategory(guiHelper),
                new GrindingRecipeCategory(guiHelper),
                new DarkMatterDetectorRecipeCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;

        List<com.mppl.recipe.ExtractingRecipe> extracting = new ArrayList<>();
        List<ProcessingRecipe> plasma = new ArrayList<>();
        List<ProcessingRecipe> cracking = new ArrayList<>();
        List<com.mppl.recipe.GrindingRecipe> grinding = new ArrayList<>();
        if (level != null) {
            for (RecipeHolder<com.mppl.recipe.ExtractingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(MPPLRegistration.LEACHING_TYPE.get())) {
                extracting.add(holder.value());
            }
            for (RecipeHolder<ProcessingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(MPPLRegistration.PLASMA_IONIZING_TYPE.get())) {
                plasma.add(holder.value());
            }
            for (RecipeHolder<ProcessingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(MPPLRegistration.CRACKING_TYPE.get())) {
                cracking.add(holder.value());
            }
            for (RecipeHolder<com.mppl.recipe.GrindingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(MPPLRegistration.GRINDING_TYPE.get())) {
                grinding.add(holder.value());
            }
        }
        registration.addRecipes(ExtractingRecipeCategory.TYPE, extracting);
        registration.addRecipes(PLASMA_TYPE, plasma);
        registration.addRecipes(STELLARATOR_TYPE, cracking);
        registration.addRecipes(GRINDING_TYPE, grinding);
        if (level != null) {
            registration.addRecipes(DARK_MATTER_DETECTOR_TYPE, List.of(darkMatterDetectorRecipe()));
        }
        if (level != null && com.mppl.recipe.async.AsyncPlanCache.recipeCount() == 0) {
            // JEI 配方列表来自运行时计划缓存；仅缓存尚未建立时兜底重建（RecipesUpdatedEvent 已负责刷新）。
            com.mppl.recipe.async.AsyncPlanCache.rebuild(level.getRecipeManager());
        }
        registration.addRecipes(ASYNC_TYPE, com.mppl.recipe.async.AsyncPlanCache.allPlans());
    }

    private static DarkMatterDetectorRecipeCategory.Display darkMatterDetectorRecipe() {
        var energy = mekanism.common.block.attribute.Attribute.get(
                MPPLRegistration.DARK_MATTER_DETECTOR.get(),
                mekanism.common.block.attribute.AttributeEnergy.class);
        long usage = energy == null ? 0L : energy.getUsage();
        return new DarkMatterDetectorRecipeCategory.Display(
                new FluidStack(MPPLRegistration.HIGH_PURITY_LIQUID_XENON.get(),
                        (int) TileEntityDarkMatterDetector.INPUT_AMOUNT),
                new ChemicalStack(MPPLRegistration.DARK_MATTER.get(),
                        TileEntityDarkMatterDetector.OUTPUT_AMOUNT),
                usage);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (var block : MPPLRegistration.MACHINES.values()) {
            registration.addRecipeCatalysts(ExtractingRecipeCategory.TYPE, block.get());
        }
        registration.addRecipeCatalysts(PLASMA_TYPE, MPPLRegistration.PLASMA_IONIZER.get());
        registration.addRecipeCatalysts(STELLARATOR_TYPE, MPPLRegistration.STELLARATOR.get());
        registration.addRecipeCatalysts(ASYNC_TYPE, MPPLRegistration.CHEMICAL_ASYNC.get());
        registration.addRecipeCatalysts(ASYNC_TYPE, MPPLRegistration.LARGE_CHEMICAL_ASYNC.get());
        registration.addRecipeCatalysts(GRINDING_TYPE, MPPLRegistration.GRINDER.get());
        registration.addRecipeCatalysts(DARK_MATTER_DETECTOR_TYPE, MPPLRegistration.DARK_MATTER_DETECTOR.get());
        addFactoryCatalysts(registration, GRINDING_TYPE, FactorySeries.GRINDING);
        addFactoryCatalysts(registration, STELLARATOR_TYPE, FactorySeries.STELLARATOR);
        addFactoryCatalysts(registration, PLASMA_TYPE, FactorySeries.TOKAMAK);
        addFactoryCatalysts(registration, REPROCESSING_TYPE, FactorySeries.REPROCESSING);
        // Let the 17 adsorption factories show up as catalysts in MekanismElements' own
        // adsorption/seawater category. The existing separator remains the SINGLE catalyst.
        addFactoryCatalysts(registration,
                MekanismJEI.recipeType(fixdol.mekanismelements.client.MSJEIRecipeType.ADSORPTION_SEPARATOR),
                FactorySeries.ADSORPTION);
        // 大型清洗机使用 Mekanism 原生 WASHING 配方；原版催化剂列表不会包含本模组方块，需显式注册。
        registration.addRecipeCatalysts(MekanismJEI.genericRecipeType(RecipeViewerRecipeType.WASHING),
                MPPLRegistration.LARGE_CHEMICAL_WASHER.get());
    }

    private static <T> void addFactoryCatalysts(IRecipeCatalystRegistration registration,
                                                mezz.jei.api.recipe.RecipeType<T> type, FactorySeries series) {
        java.util.Map<com.mppl.content.ExtractingTier, net.neoforged.neoforge.registries.DeferredBlock<net.minecraft.world.level.block.Block>> blocks =
                MPPLRegistration.FACTORY_MACHINES.get(series);
        if (blocks == null) {
            return;
        }
        blocks.values().forEach(block -> registration.addRecipeCatalysts(type, block.get()));
    }

    /**
     * 进度箭头统一成「悬停显示『显示配方』、点击查看配方」：
     * JEI 的点击区（{@link mezz.jei.api.gui.handlers.IGuiClickableArea}）负责 tooltip 与跳转，
     * 我们只提供每台机器的箭头矩形。
     */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(com.mppl.client.GuiLeachingFactory.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<com.mppl.client.GuiLeachingFactory>() {
                    @Override
                    public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                            com.mppl.client.GuiLeachingFactory gui, double mouseX, double mouseY) {
                        int columns = Math.max(1, gui.getTile().processes());
                        mezz.jei.api.recipe.RecipeType<?> type = switch (gui.getTile().factorySeries()) {
                            case LEACHING -> ExtractingRecipeCategory.TYPE;
                            case STELLARATOR -> STELLARATOR_TYPE;
                            case TOKAMAK -> PLASMA_TYPE;
                            case REPROCESSING -> REPROCESSING_TYPE;
                            case GRINDING -> GRINDING_TYPE;
                            case ADSORPTION -> MekanismJEI.recipeType(
                                    fixdol.mekanismelements.client.MSJEIRecipeType.ADSORPTION_SEPARATOR);
                        };
                        java.util.List<mezz.jei.api.gui.handlers.IGuiClickableArea> areas = new ArrayList<>();
                        if (columns > 1) {
                            boolean adsorption = gui.getTile().factorySeries() == FactorySeries.ADSORPTION;
                            int arrowY = adsorption
                                    ? com.mppl.content.tile.TileEntityLeachingFactory.FACTORY_ADSORPTION_ARROW_Y
                                    : 41;
                            for (int i = 0; i < columns; i++) {
                                int x = com.mppl.content.tile.TileEntityLeachingFactory.factoryStartX(columns)
                                        + i * com.mppl.content.tile.TileEntityLeachingFactory.factorySpacing(columns)
                                        + 4;
                                areas.add(mezz.jei.api.gui.handlers.IGuiClickableArea
                                        .createBasic(x, arrowY, 8, 20, type));
                            }
                        } else if (gui.getTile().factorySeries() == FactorySeries.GRINDING) {
                            areas.add(mezz.jei.api.gui.handlers.IGuiClickableArea
                                    .createBasic(86, 38, 25, 9, GRINDING_TYPE));
                        } else {
                            areas.add(mezz.jei.api.gui.handlers.IGuiClickableArea
                                    .createBasic(99, 39, 32, 8, ExtractingRecipeCategory.TYPE));
                        }
                        return areas;
                    }
                });
        registration.addGuiContainerHandler(com.mppl.client.GuiMiniatureStellarator.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<com.mppl.client.GuiMiniatureStellarator>() {
                    @Override
                    public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                            com.mppl.client.GuiMiniatureStellarator gui, double mouseX, double mouseY) {
                        return List.of(mezz.jei.api.gui.handlers.IGuiClickableArea
                                .createBasic(77, 39, 32, 8, STELLARATOR_TYPE));
                    }
                });
        registration.addGuiContainerHandler(com.mppl.client.GuiPlasmaIonizer.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<com.mppl.client.GuiPlasmaIonizer>() {
                    @Override
                    public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                            com.mppl.client.GuiPlasmaIonizer gui, double mouseX, double mouseY) {
                        return List.of(mezz.jei.api.gui.handlers.IGuiClickableArea
                                .createBasic(79, 39, 32, 8, PLASMA_TYPE));
                    }
                });
        registration.addGuiContainerHandler(com.mppl.client.GuiDarkMatterDetector.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<com.mppl.client.GuiDarkMatterDetector>() {
                    @Override
                    public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(
                            com.mppl.client.GuiDarkMatterDetector gui, double mouseX, double mouseY) {
                        return List.of(mezz.jei.api.gui.handlers.IGuiClickableArea
                                .createBasic(54, 23, 80, 41, DARK_MATTER_DETECTOR_TYPE));
                    }
                });
        // v0.5 起删除单进度箭头，原箭头位置改为“进程/返回”按钮；不再注册与按钮冲突的 JEI 点击区。
    }
}
