package com.mppl.api.v1;

import com.mppl.MPPLConfig;
import com.mppl.recipe.ExtractingRecipe;
import com.mppl.recipe.ProcessingRecipe;
import com.mppl.recipe.tagged.TagOutputResolver;
import fixdol.mekanismelements.api.recipes.InfinityOreReprocessingRecipe;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.basic.BasicChemicalCrystallizerRecipe;
import mekanism.api.recipes.basic.BasicChemicalDissolutionRecipe;
import mekanism.api.recipes.basic.BasicItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.basic.BasicItemStackToItemStackRecipe;
import mekanism.api.recipes.basic.BasicNucleosynthesizingRecipe;
import mekanism.api.recipes.basic.BasicWashingRecipe;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Public recipe catalog for one-click AE pattern encoding and other automation.
 *
 * <p>The catalog contains every active recipe in this mod's {@code processing/},
 * {@code processing_native/} and {@code infinity_ore_reprocessing/} namespaces, including both
 * MPPL machine recipes and the generated native Mekanism chain. Call this on the server: the
 * no-argument overload uses the current server and returns an empty list when there is none.</p>
 */
public final class MPPLRecipeCatalog {

    private MPPLRecipeCatalog() {
    }

    /** Stable hash of all recipe-affecting config values. */
    public static String snapshotId() {
        StringBuilder source = new StringBuilder("mppl-recipe-v2|")
                .append(MPPLApi.API_VERSION).append('|')
                .append(MPPLConfig.plasmaIonizingMultiplier()).append('|')
                .append(MPPLConfig.leachingMultiplier()).append('|')
                .append(MPPLConfig.dissolvingMultiplier()).append('|')
                .append(MPPLConfig.adsorptionMultiplier()).append('|')
                .append(MPPLConfig.injectingMultiplier()).append('|')
                .append(MPPLConfig.purifyingMultiplier()).append('|')
                .append(MPPLConfig.enrichingMultiplier()).append('|')
                .append(MPPLConfig.pelletRatio()).append('|')
                .append(MPPLConfig.crackingRatio()).append('|')
                .append(MPPLConfig.leachingRatio()).append('|')
                .append(MPPLConfig.dissolvingRatio()).append('|')
                .append(MPPLConfig.crystallizingRatio()).append('|')
                .append(MPPLConfig.injectingRatio()).append('|')
                .append(MPPLConfig.purifyingRatio()).append('|')
                .append(MPPLConfig.crushingRatio()).append('|')
                .append(MPPLConfig.reprocessingRatio()).append('|')
                .append(MPPLConfig.grindingRatio()).append('|')
                .append(MPPLConfig.dirtyDustEnrichingRatio()).append('|')
                .append(MPPLConfig.denseDustEnrichingRatio()).append('|')
                .append(String.join(",", MPPLConfig.recipeOutputPriority())).append('|')
                .append(String.join(",", MPPLConfig.oreDictionary().stream().sorted().toList()));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(source.toString().getBytes(StandardCharsets.UTF_8));
            return "mppl1-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static boolean isSnapshotCurrent(String snapshotId) {
        return snapshotId != null && snapshotId.equals(snapshotId());
    }

    public static List<MPPLRecipeEntry> entries() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        return entries(server.getRecipeManager(), server.registryAccess());
    }

    public static List<MPPLRecipeEntry> entries(RecipeManager manager, HolderLookup.Provider registries) {
        if (manager == null) {
            return List.of();
        }
        String snapshot = snapshotId();
        List<MPPLRecipeEntry> entries = new ArrayList<>();
        manager.getRecipeIds()
                .filter(id -> MPPLApi.MODID.equals(id.getNamespace()) && isCatalogPath(id.getPath()))
                .sorted(Comparator.comparing(ResourceLocation::toString))
                .forEach(id -> {
                    var holder = manager.byKey(id).orElse(null);
                    if (holder == null) {
                        return;
                    }
                    buildEntry(id, holder.value(), registries, snapshot).ifPresent(entries::add);
                });
        return List.copyOf(entries);
    }

    private static boolean isCatalogPath(String path) {
        return path.startsWith("processing/")
                || path.startsWith("processing_native/")
                || path.startsWith("infinity_ore_reprocessing/");
    }

    private static Optional<MPPLRecipeEntry> buildEntry(ResourceLocation id, Recipe<?> recipe,
                                                        HolderLookup.Provider registries, String snapshot) {
        List<MPPLRecipeIngredient> inputs = new ArrayList<>();
        List<MPPLRecipeStack> outputs = new ArrayList<>();

        if (recipe instanceof ExtractingRecipe r) {
            add(inputs, itemIngredient(r.itemInput()));
            add(inputs, chemicalIngredient(r.chemicalInput()));
            add(inputs, fluidIngredient(r.fluidInput()));
            add(outputs, itemStack(r.output()));
        } else if (recipe instanceof ProcessingRecipe r) {
            add(inputs, itemIngredient(r.itemInput()));
            r.chemicalInput().ifPresent(input -> add(inputs, chemicalIngredient(input)));
            r.fluidInput().ifPresent(input -> add(inputs, fluidIngredient(input)));
            r.itemOutput().ifPresent(output -> add(outputs, itemStack(output)));
            r.chemicalOutput().ifPresent(output -> add(outputs, chemicalStack(output)));
        } else if (recipe instanceof InfinityOreReprocessingRecipe r) {
            add(inputs, itemIngredient(r.getItemInput()));
            add(inputs, chemicalIngredient(r.getChemicalInput()));
            for (ItemStack output : r.getOutputDefinition()) {
                add(outputs, itemStack(output));
            }
        } else if (recipe instanceof BasicChemicalDissolutionRecipe r) {
            add(inputs, itemIngredient(r.getItemInput()));
            add(inputs, chemicalIngredient(r.getChemicalInput()));
            add(outputs, chemicalStack(r.getOutputRaw()));
        } else if (recipe instanceof BasicItemStackChemicalToItemStackRecipe r) {
            add(inputs, itemIngredient(r.getItemInput()));
            add(inputs, chemicalIngredient(r.getChemicalInput()));
            add(outputs, itemStack(r.getOutputRaw()));
        } else if (recipe instanceof BasicItemStackToItemStackRecipe r) {
            add(inputs, itemIngredient(r.getInput()));
            add(outputs, itemStack(r.getOutputRaw()));
        } else if (recipe instanceof BasicChemicalCrystallizerRecipe r) {
            add(inputs, chemicalIngredient(r.getInput()));
            add(outputs, itemStack(r.getOutputRaw()));
        } else if (recipe instanceof BasicNucleosynthesizingRecipe r) {
            add(inputs, itemIngredient(r.getItemInput()));
            add(inputs, chemicalIngredient(r.getChemicalInput()));
            add(outputs, itemStack(r.getOutputRaw()));
        } else if (recipe instanceof BasicWashingRecipe r) {
            add(inputs, fluidIngredient(r.getFluidInput()));
            add(inputs, chemicalIngredient(r.getChemicalInput()));
            add(outputs, chemicalStack(r.getOutputRaw()));
        } else if (recipe instanceof AbstractCookingRecipe r) {
            for (Ingredient ingredient : r.getIngredients()) {
                add(inputs, vanillaIngredient(ingredient));
            }
            if (registries != null) {
                add(outputs, itemStack(r.getResultItem(registries)));
            }
        } else {
            return Optional.empty();
        }

        if (inputs.isEmpty() || outputs.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation typeId = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        if (typeId == null) {
            typeId = ResourceLocation.fromNamespaceAndPath(MPPLApi.MODID, "unknown");
        }
        String target = targetFor(id);
        if (target == null) {
            target = typeId.toString();
        }
        return Optional.of(new MPPLRecipeEntry(id, target, typeId, inputs, outputs, snapshot));
    }

    private static String targetFor(ResourceLocation id) {
        String path = id.getPath();
        if (path.startsWith("infinity_ore_reprocessing/")) {
            return MPPLApi.targetId(MachineSeries.REPROCESSING);
        }
        String[] parts = path.split("/");
        if (path.startsWith("processing_native/")) {
            if (parts.length >= 3) {
                return switch (parts[2]) {
                    case "clump" -> "mekanism:purifying";
                    case "dirty_dust" -> "mekanism:crushing";
                    case "dust" -> path.endsWith("from_ingot") ? "mekanism:crushing" : "mekanism:enriching";
                    case "shard" -> "mekanism:injecting";
                    case "crystal" -> "mekanism:crystallizing";
                    case "slurry" -> parts.length >= 4 && "clean".equals(parts[3])
                            ? "mekanism:washing" : "mekanism:dissolution";
                    case "ingot" -> path.endsWith("_blasting") ? "minecraft:blasting" : "minecraft:smelting";
                    default -> null;
                };
            }
        }
        if (path.startsWith("processing/")) {
            if (parts.length == 3) {
                return switch (parts[1]) {
                    case "crystal_from_ore", "crystal_from_fragment", "crystal_raw", "crystal_raw_block" ->
                            MPPLApi.targetId(MachineSeries.LEACHING);
                    case "fragment" -> MPPLApi.targetId(MachineSeries.STELLARATOR);
                    case "plasma", "plasma_raw", "plasma_raw_block" -> MPPLApi.targetId(MachineSeries.TOKAMAK);
                    case "slurry" -> "mekanism:dissolution";
                    case "pellet" -> "mekanism:nucleosynthesizing";
                    default -> null;
                };
            }
            if (path.contains("/slurry/dirty/")) {
                return "mekanism:dissolution";
            }
            if (parts.length >= 3) {
                return switch (parts[2]) {
                    case "dust" -> "mekanism:enriching";
                    case "clump" -> "mekanism:purifying";
                    case "shard" -> "mekanism:injecting";
                    default -> null;
                };
            }
        }
        return null;
    }

    private static MPPLRecipeIngredient vanillaIngredient(Ingredient ingredient) {
        if (ingredient == null) {
            return null;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : ingredient.getItems()) {
            if (stack != null && !stack.isEmpty()) {
                stacks.add(stack);
            }
        }
        if (stacks.isEmpty()) {
            return null;
        }
        stacks.sort(TagOutputResolver::compareStacks);
        Map<ResourceLocation, MPPLRecipeStack> options = new LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id != null) {
                options.putIfAbsent(id, new MPPLRecipeStack(MPPLRecipeStackType.ITEM, id, 1L));
            }
        }
        if (options.isEmpty()) {
            return null;
        }
        return new MPPLRecipeIngredient(MPPLRecipeStackType.ITEM, 1L, List.copyOf(options.values()));
    }

    private static MPPLRecipeIngredient itemIngredient(ItemStackIngredient ingredient) {
        if (ingredient == null) {
            return null;
        }
        List<ItemStack> reps = new ArrayList<>();
        for (ItemStack stack : ingredient.getRepresentations()) {
            if (stack != null && !stack.isEmpty()) {
                reps.add(stack);
            }
        }
        if (reps.isEmpty()) {
            return null;
        }
        reps.sort(TagOutputResolver::compareStacks);
        Map<ResourceLocation, MPPLRecipeStack> options = new LinkedHashMap<>();
        for (ItemStack rep : reps) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(rep.getItem());
            if (id == null) {
                continue;
            }
            long amount = Math.max(1L, ingredient.getNeededAmount(rep));
            options.putIfAbsent(id, new MPPLRecipeStack(MPPLRecipeStackType.ITEM, id, amount));
        }
        if (options.isEmpty()) {
            return null;
        }
        List<MPPLRecipeStack> alternatives = List.copyOf(options.values());
        return new MPPLRecipeIngredient(MPPLRecipeStackType.ITEM, alternatives.get(0).amount(), alternatives);
    }

    private static MPPLRecipeIngredient fluidIngredient(FluidStackIngredient ingredient) {
        if (ingredient == null) {
            return null;
        }
        List<FluidStack> reps = new ArrayList<>();
        for (FluidStack stack : ingredient.getRepresentations()) {
            if (stack != null && !stack.isEmpty()) {
                reps.add(stack);
            }
        }
        if (reps.isEmpty()) {
            return null;
        }
        boolean hasNonFlowing = reps.stream().anyMatch(stack -> !isFlowing(stack.getFluid()));
        if (hasNonFlowing) {
            reps.removeIf(stack -> isFlowing(stack.getFluid()));
        }
        reps.sort(Comparator.comparing(stack -> {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
            return id == null ? "" : id.toString();
        }));
        Map<ResourceLocation, MPPLRecipeStack> options = new LinkedHashMap<>();
        for (FluidStack rep : reps) {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(rep.getFluid());
            if (id == null) {
                continue;
            }
            long amount = Math.max(1L, ingredient.getNeededAmount(rep));
            options.putIfAbsent(id, new MPPLRecipeStack(MPPLRecipeStackType.FLUID, id, amount));
        }
        if (options.isEmpty()) {
            return null;
        }
        List<MPPLRecipeStack> alternatives = List.copyOf(options.values());
        return new MPPLRecipeIngredient(MPPLRecipeStackType.FLUID, alternatives.get(0).amount(), alternatives);
    }

    private static boolean isFlowing(Fluid fluid) {
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        return id != null && id.getPath().startsWith("flowing_");
    }

    private static MPPLRecipeIngredient chemicalIngredient(ChemicalStackIngredient ingredient) {
        if (ingredient == null) {
            return null;
        }
        List<ChemicalStack> reps = new ArrayList<>();
        for (ChemicalStack stack : ingredient.getRepresentations()) {
            if (stack != null && !stack.isEmpty()) {
                reps.add(stack);
            }
        }
        if (reps.isEmpty()) {
            return null;
        }
        reps.sort(Comparator.comparing(stack -> {
            ResourceLocation id = chemicalId(stack);
            return id == null ? "" : id.toString();
        }));
        Map<ResourceLocation, MPPLRecipeStack> options = new LinkedHashMap<>();
        for (ChemicalStack rep : reps) {
            ResourceLocation id = chemicalId(rep);
            if (id == null) {
                continue;
            }
            long amount = Math.max(1L, ingredient.getNeededAmount(rep));
            options.putIfAbsent(id, new MPPLRecipeStack(MPPLRecipeStackType.CHEMICAL, id, amount));
        }
        if (options.isEmpty()) {
            return null;
        }
        List<MPPLRecipeStack> alternatives = List.copyOf(options.values());
        return new MPPLRecipeIngredient(MPPLRecipeStackType.CHEMICAL, alternatives.get(0).amount(), alternatives);
    }

    private static void add(List<MPPLRecipeIngredient> inputs, MPPLRecipeIngredient ingredient) {
        if (ingredient != null) {
            inputs.add(ingredient);
        }
    }

    private static void add(List<MPPLRecipeStack> outputs, MPPLRecipeStack stack) {
        if (stack != null) {
            outputs.add(stack);
        }
    }

    private static MPPLRecipeStack itemStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? null : new MPPLRecipeStack(MPPLRecipeStackType.ITEM, id, stack.getCount());
    }

    private static MPPLRecipeStack chemicalStack(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = chemicalId(stack);
        return id == null ? null : new MPPLRecipeStack(MPPLRecipeStackType.CHEMICAL, id, stack.getAmount());
    }

    private static ResourceLocation chemicalId(ChemicalStack stack) {
        return stack.getChemicalHolder().unwrapKey().map(key -> key.location()).orElse(null);
    }
}
