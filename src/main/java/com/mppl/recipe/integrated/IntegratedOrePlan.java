package com.mppl.recipe.integrated;

import com.mppl.MPPLConfig;
import com.mppl.content.OreKind;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
import mekanism.api.recipes.ChemicalDissolutionRecipe;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.ItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.MekanismRecipeTypes;
import mekanism.api.recipes.NucleosynthesizingRecipe;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.common.registries.MekanismItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 集成矿物处理系统在某一入口范围和当前第一件矿石上解析出的线性生产计划。
 *
 * <p>计划只记录配方和每步的输入/输出量；并行数与速度仍由机器槽和一体机升级在运行时决定。
 * 入口阶段使用该阶段的“原矿输入”配方，后续阶段使用上一阶段中间体配方。</p>
 */
public final class IntegratedOrePlan {

    public enum ItemSource {
        NONE,
        ENTRY,
        FLUORITE,
        PREVIOUS_ITEM
    }

    public enum ChemicalSource {
        NONE,
        PREVIOUS_CHEMICAL,
        EXTERNAL
    }

    public record StagePlan(
            int stage,
            ItemStack itemInput,
            long itemInputAmount,
            ItemSource itemSource,
            ChemicalStack chemicalInput,
            long chemicalInputAmount,
            ChemicalSource chemicalSource,
            FluidStack fluidInput,
            long fluidInputAmount,
            ItemStack itemOutput,
            ChemicalStack chemicalOutput,
            int baseTicks
    ) {
    }

    public record Plan(int startStage, ItemStack entryItem, Map<Integer, StagePlan> stages) {

        @Nullable
        public StagePlan stage(int stage) {
            return stages.get(stage);
        }
    }

    private static final long LOOKUP_AMOUNT = 1_000_000L;
    private static final int SEARCH_ITEM_COUNT = 64;
    private static final int NATIVE_BASE_TICKS = 200;
    /**
     * Mekanism 化学品清洗机的 1 mB 洗涤 recipe 没有配方时长，CachedRecipe 默认 requiredTicks=1；
     * 工厂的并行只提高每 tick 可执行的 recipe 次数。这里若沿用 200 tick，会把每个矿物的 200 mB
     * 洗涤放大成 200×200 tick，看起来像并行升级完全失效。
     */
    private static final int WASHING_BASE_TICKS = 1;

    private IntegratedOrePlan() {
    }

    private static final TagKey<Item> ORES_TAG = itemTag("c:ores");
    private static final TagKey<Item> RAW_MATERIALS_TAG = itemTag("c:raw_materials");
    private static final TagKey<Item> STORAGE_BLOCKS_TAG = itemTag("c:storage_blocks");
    private static final List<TagKey<Item>> SOURCE_ENTRY_TAGS = sourceEntryTags();

    private static TagKey<Item> itemTag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(id));
    }

    private static List<TagKey<Item>> sourceEntryTags() {
        LinkedHashSet<TagKey<Item>> tags = new LinkedHashSet<>();
        for (OreKind ore : OreKind.values()) {
            tags.add(itemTag(ore.sourceTag()));
            tags.add(itemTag("c:ores/" + ore.id()));
            tags.add(itemTag("c:raw_materials/" + ore.id()));
            tags.add(itemTag("c:storage_blocks/raw_" + ore.id()));
        }
        return List.copyOf(tags);
    }

    /** 订单槽使用：原矿 / 粗矿 / 粗矿块（以及扩展矿用 sourceTag 的锭）才允许入队。 */
    public static boolean isEntryItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(ORES_TAG) || stack.is(RAW_MATERIALS_TAG)) {
            return true;
        }
        if (stack.is(STORAGE_BLOCKS_TAG)) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null && id.getPath().contains("raw_")) {
                return true;
            }
        }
        for (TagKey<Item> tag : SOURCE_ENTRY_TAGS) {
            if (stack.is(tag)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAllowedStart(int startStage) {
        return startStage == 1 || startStage == 4 || startStage == 5 || startStage == 8 || startStage == 9;
    }

    @Nullable
    public static Plan build(RecipeManager manager, int startStage, ItemStack entryStack) {
        if (manager == null || entryStack == null || entryStack.isEmpty() || !isAllowedStart(startStage)) {
            return null;
        }
        ItemStack entry = entryStack.copyWithCount(1);
        ItemStack fluorite = fluoriteLookup();
        if (fluorite.isEmpty()) {
            return null;
        }

        Map<Integer, StagePlan> stages = new LinkedHashMap<>();
        ItemStack previousItem = entry.copy();
        ChemicalStack previousChemical = ChemicalStack.EMPTY;

        for (int stage = startStage; stage <= 10; stage++) {
            StagePlan plan = switch (stage) {
                case 1 -> findStage1(manager, entry);
                case 2 -> findStage2(manager, fluorite, previousChemical);
                case 3 -> findStage3(manager, previousItem);
                case 4 -> findStage4(manager, startStage == 4 ? entry : previousItem, startStage == 4);
                case 5 -> findStage5(manager, startStage == 5 ? entry : previousItem, startStage == 5);
                case 6 -> findStage6(manager, previousChemical);
                case 7 -> findStage7(manager, previousChemical);
                case 8 -> findStage8(manager, startStage == 8 ? entry : previousItem, startStage == 8);
                case 9 -> findStage9(manager, startStage == 9 ? entry : previousItem, startStage == 9);
                case 10 -> findStage10(manager, previousItem);
                default -> null;
            };
            if (plan == null) {
                return null;
            }
            stages.put(stage, plan);
            if (!plan.itemOutput().isEmpty()) {
                previousItem = plan.itemOutput().copy();
            }
            if (!plan.chemicalOutput().isEmpty()) {
                previousChemical = plan.chemicalOutput().copy();
            }
        }
        return new Plan(startStage, entry, Map.copyOf(stages));
    }

    /** 当前链使用的氟石粉代表物；配方匹配只看类型/标签，不使用数量。 */
    @Nullable
    public static ItemStack fluoriteLookup() {
        Item fluorite = MekanismItems.FLUORITE_DUST.get();
        return fluorite == null ? ItemStack.EMPTY : new ItemStack(fluorite, SEARCH_ITEM_COUNT);
    }

    @Nullable
    private static StagePlan findStage1(RecipeManager manager, ItemStack entry) {
        ChemicalStack antimatter = chemical("mekanism", "antimatter", LOOKUP_AMOUNT);
        if (antimatter.isEmpty()) {
            return null;
        }
        for (RecipeHolder<com.mppl.recipe.ProcessingRecipe> holder
                : manager.getAllRecipesFor(MPPLRegistration.PLASMA_IONIZING_TYPE.get())) {
            var recipe = holder.value();
            if (!recipe.itemInput().testType(entry) || recipe.fluidInput().isPresent()) {
                continue;
            }
            if (recipe.chemicalInput().isEmpty() || !recipe.chemicalInput().get().testType(antimatter)) {
                continue;
            }
            var chemicalOutput = recipe.chemicalOutput();
            if (chemicalOutput.isEmpty()) {
                continue;
            }
            long itemAmount = recipe.itemInput().getNeededAmount(entry);
            long chemicalAmount = recipe.chemicalInput().get().getNeededAmount(antimatter);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            return new StagePlan(1, entry.copyWithCount(1), itemAmount, ItemSource.ENTRY,
                    antimatter.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    FluidStack.EMPTY, 0, ItemStack.EMPTY, chemicalOutput.get().copy(),
                    MPPLConfig.baseTicks());
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage2(RecipeManager manager, ItemStack fluorite, ChemicalStack plasma) {
        if (plasma.isEmpty()) {
            return null;
        }
        for (RecipeHolder<NucleosynthesizingRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_NUCLEOSYNTHESIZING.get())) {
            var recipe = holder.value();
            if (!recipe.getItemInput().testType(fluorite) || !recipe.getChemicalInput().testType(plasma)) {
                continue;
            }
            long itemAmount = recipe.getItemInput().getNeededAmount(fluorite);
            long chemicalAmount = recipe.getChemicalInput().getNeededAmount(plasma);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.getOutput(fluorite, plasma.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(2, fluorite.copyWithCount(1), itemAmount, ItemSource.FLUORITE,
                    plasma.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.PREVIOUS_CHEMICAL,
                    FluidStack.EMPTY, 0, output.copy(), ChemicalStack.EMPTY, recipe.getDuration());
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage3(RecipeManager manager, ItemStack pellet) {
        if (pellet.isEmpty()) {
            return null;
        }
        ChemicalStack fuel = chemical("mekanismgenerators", "fusion_fuel", LOOKUP_AMOUNT);
        if (fuel.isEmpty()) {
            return null;
        }
        for (RecipeHolder<com.mppl.recipe.ProcessingRecipe> holder
                : manager.getAllRecipesFor(MPPLRegistration.CRACKING_TYPE.get())) {
            var recipe = holder.value();
            if (!recipe.itemInput().testType(pellet) || recipe.fluidInput().isPresent()) {
                continue;
            }
            if (recipe.chemicalInput().isEmpty() || !recipe.chemicalInput().get().testType(fuel)) {
                continue;
            }
            var itemOutput = recipe.itemOutput();
            if (itemOutput.isEmpty()) {
                continue;
            }
            long itemAmount = recipe.itemInput().getNeededAmount(pellet);
            long chemicalAmount = recipe.chemicalInput().get().getNeededAmount(fuel);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            return new StagePlan(3, pellet.copyWithCount(1), itemAmount, ItemSource.PREVIOUS_ITEM,
                    fuel.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    FluidStack.EMPTY, 0, itemOutput.get().copy(), ChemicalStack.EMPTY,
                    MPPLConfig.baseTicks());
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage4(RecipeManager manager, ItemStack item, boolean entry) {
        if (item.isEmpty()) {
            return null;
        }
        ChemicalStack aqua = chemical("mekanismelements", "aqua_regia", LOOKUP_AMOUNT);
        if (aqua.isEmpty()) {
            return null;
        }
        FluidStack lava = fluid(Fluids.LAVA, LOOKUP_AMOUNT);
        for (RecipeHolder<com.mppl.recipe.ExtractingRecipe> holder
                : manager.getAllRecipesFor(MPPLRegistration.LEACHING_TYPE.get())) {
            var recipe = holder.value();
            if (!recipe.itemInput().testType(item) || !recipe.chemicalInput().testType(aqua)
                    || !recipe.fluidInput().testType(lava)) {
                continue;
            }
            long itemAmount = recipe.itemInput().getNeededAmount(item);
            long chemicalAmount = recipe.chemicalInput().getNeededAmount(aqua);
            long fluidAmount = recipe.fluidInput().getNeededAmount(lava);
            if (itemAmount <= 0 || chemicalAmount <= 0 || fluidAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.output();
            if (output.isEmpty()) {
                continue;
            }
            ItemSource itemSource = entry ? ItemSource.ENTRY : ItemSource.PREVIOUS_ITEM;
            return new StagePlan(4, item.copyWithCount(1), itemAmount, itemSource,
                    aqua.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    lava.copyWithAmount((int) Math.min(Integer.MAX_VALUE, fluidAmount)), fluidAmount,
                    output.copy(), ChemicalStack.EMPTY, MPPLConfig.baseTicks());
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage5(RecipeManager manager, ItemStack item, boolean entry) {
        if (item.isEmpty()) {
            return null;
        }
        ChemicalStack acid = entry
                ? chemical("mekanism", "sulfuric_acid", LOOKUP_AMOUNT)
                : chemical(MPPLRegistration.MODID, "oleum", LOOKUP_AMOUNT);
        if (acid.isEmpty()) {
            return null;
        }
        for (RecipeHolder<ChemicalDissolutionRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_DISSOLUTION.get())) {
            var recipe = holder.value();
            if (!recipe.getItemInput().testType(item) || !recipe.getChemicalInput().testType(acid)) {
                continue;
            }
            long itemAmount = recipe.getItemInput().getNeededAmount(item);
            long chemicalAmount = recipe.getChemicalInput().getNeededAmount(acid);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            ChemicalStack output = recipe.getOutput(item.copyWithCount(SEARCH_ITEM_COUNT),
                    acid.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(5, item.copyWithCount(1), itemAmount,
                    entry ? ItemSource.ENTRY : ItemSource.PREVIOUS_ITEM,
                    acid.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    FluidStack.EMPTY, 0, ItemStack.EMPTY, output.copy(), NATIVE_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage6(RecipeManager manager, ChemicalStack dirtySlurry) {
        if (dirtySlurry.isEmpty()) {
            return null;
        }
        FluidStack water = fluid(Fluids.WATER, LOOKUP_AMOUNT);
        for (RecipeHolder<FluidChemicalToChemicalRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_WASHING.get())) {
            var recipe = holder.value();
            if (!recipe.getChemicalInput().testType(dirtySlurry) || !recipe.getFluidInput().testType(water)) {
                continue;
            }
            long chemicalAmount = recipe.getChemicalInput().getNeededAmount(dirtySlurry);
            long fluidAmount = recipe.getFluidInput().getNeededAmount(water);
            if (chemicalAmount <= 0 || fluidAmount <= 0) {
                continue;
            }
            ChemicalStack output = recipe.getOutput(water.copyWithAmount((int) LOOKUP_AMOUNT),
                    dirtySlurry.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(6, ItemStack.EMPTY, 0, ItemSource.NONE,
                    dirtySlurry.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.PREVIOUS_CHEMICAL,
                    water.copyWithAmount((int) Math.min(Integer.MAX_VALUE, fluidAmount)), fluidAmount,
                    ItemStack.EMPTY, output.copy(), WASHING_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage7(RecipeManager manager, ChemicalStack cleanSlurry) {
        if (cleanSlurry.isEmpty()) {
            return null;
        }
        for (RecipeHolder<ChemicalCrystallizerRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_CRYSTALLIZING.get())) {
            var recipe = holder.value();
            if (!recipe.getInput().testType(cleanSlurry)) {
                continue;
            }
            long chemicalAmount = recipe.getInput().getNeededAmount(cleanSlurry);
            if (chemicalAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.getOutput(cleanSlurry.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(7, ItemStack.EMPTY, 0, ItemSource.NONE,
                    cleanSlurry.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.PREVIOUS_CHEMICAL,
                    FluidStack.EMPTY, 0, output.copy(), ChemicalStack.EMPTY, NATIVE_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage8(RecipeManager manager, ItemStack item, boolean entry) {
        if (item.isEmpty()) {
            return null;
        }
        ChemicalStack hcl = chemical("mekanism", "hydrogen_chloride", LOOKUP_AMOUNT);
        if (hcl.isEmpty()) {
            return null;
        }
        for (RecipeHolder<ItemStackChemicalToItemStackRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_INJECTING.get())) {
            var recipe = holder.value();
            if (!recipe.getItemInput().testType(item) || !recipe.getChemicalInput().testType(hcl)) {
                continue;
            }
            long itemAmount = recipe.getItemInput().getNeededAmount(item);
            long chemicalAmount = recipe.getChemicalInput().getNeededAmount(hcl);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.getOutput(item.copyWithCount(SEARCH_ITEM_COUNT),
                    hcl.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(8, item.copyWithCount(1), itemAmount,
                    entry ? ItemSource.ENTRY : ItemSource.PREVIOUS_ITEM,
                    hcl.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    FluidStack.EMPTY, 0, output.copy(), ChemicalStack.EMPTY, NATIVE_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage9(RecipeManager manager, ItemStack item, boolean entry) {
        if (item.isEmpty()) {
            return null;
        }
        ChemicalStack oxygen = chemical("mekanism", "oxygen", LOOKUP_AMOUNT);
        if (oxygen.isEmpty()) {
            return null;
        }
        for (RecipeHolder<ItemStackChemicalToItemStackRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_PURIFYING.get())) {
            var recipe = holder.value();
            if (!recipe.getItemInput().testType(item) || !recipe.getChemicalInput().testType(oxygen)) {
                continue;
            }
            long itemAmount = recipe.getItemInput().getNeededAmount(item);
            long chemicalAmount = recipe.getChemicalInput().getNeededAmount(oxygen);
            if (itemAmount <= 0 || chemicalAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.getOutput(item.copyWithCount(SEARCH_ITEM_COUNT),
                    oxygen.copyWithAmount(LOOKUP_AMOUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(9, item.copyWithCount(1), itemAmount,
                    entry ? ItemSource.ENTRY : ItemSource.PREVIOUS_ITEM,
                    oxygen.copyWithAmount(chemicalAmount), chemicalAmount, ChemicalSource.EXTERNAL,
                    FluidStack.EMPTY, 0, output.copy(), ChemicalStack.EMPTY, NATIVE_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static StagePlan findStage10(RecipeManager manager, ItemStack clump) {
        if (clump.isEmpty()) {
            return null;
        }
        for (RecipeHolder<ItemStackToItemStackRecipe> holder
                : manager.getAllRecipesFor(MekanismRecipeTypes.TYPE_CRUSHING.get())) {
            var recipe = holder.value();
            if (!recipe.getInput().testType(clump)) {
                continue;
            }
            long itemAmount = recipe.getInput().getNeededAmount(clump);
            if (itemAmount <= 0) {
                continue;
            }
            ItemStack output = recipe.getOutput(clump.copyWithCount(SEARCH_ITEM_COUNT));
            if (output.isEmpty()) {
                continue;
            }
            return new StagePlan(10, clump.copyWithCount(1), itemAmount, ItemSource.PREVIOUS_ITEM,
                    ChemicalStack.EMPTY, 0, ChemicalSource.NONE,
                    FluidStack.EMPTY, 0, output.copy(), ChemicalStack.EMPTY, NATIVE_BASE_TICKS);
        }
        return null;
    }

    @Nullable
    private static ChemicalStack chemical(String namespace, String path, long amount) {
        Chemical chemical = MekanismAPI.CHEMICAL_REGISTRY.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
        if (chemical == null || chemical.isEmptyType()) {
            return ChemicalStack.EMPTY;
        }
        return new ChemicalStack(chemical, amount);
    }

    private static FluidStack fluid(Fluid fluid, long amount) {
        return new FluidStack(fluid, (int) Math.min(Integer.MAX_VALUE, amount));
    }

    /** 用于判断输入物品是否是某阶段的直接矿石输入。 */
    public static boolean matchesStageItemInput(int stage, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return switch (stage) {
            case 1 -> true;
            case 4 -> true;
            case 5 -> true;
            case 8 -> true;
            case 9 -> true;
            default -> false;
        };
    }

    @SuppressWarnings("unused")
    private static long amountOf(ItemStackIngredient ingredient, ItemStack stack) {
        return ingredient.getNeededAmount(stack);
    }
}
