package com.mppl.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mppl.content.OreKind;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 全部矿种的倍矿产线配方数据生成。
 *
 * <p>每种矿都生成 10 条本模组机器配方（带 {@code scale} 字段，由现有 RecipeScaling 缩放）；
 * 对 {@link OreKind#ownNativeIntermediates()} 的新矿种（Ad Astra + 新适配 35 种）额外生成 21 条 Mek 原生
 * 机器配方（{@code mppl:tag_*} 包装类型，按 {@code general.recipeOutputPriority} 解析标签输出，
 * 并按四个 Mek 倍矿系数缩放）。需要外部模组的矿种会自动带 {@code neoforge:mod_loaded} 条件。</p>
 */
public final class MPPLNewOreRecipeProvider implements DataProvider {

    private final PackOutput output;

    public MPPLNewOreRecipeProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        PackOutput.PathProvider recipePath = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (OreKind ore : OreKind.values()) {
            String id = ore.id();
            // ---- 本模组管线 ----
            futures.add(write(cache, recipePath, "processing/crystal_from_ore/" + id,
                    leaching(ore, ore.sourceTag(), 1, 200, 25, "leaching")));
            futures.add(write(cache, recipePath, "processing/crystal_raw/" + id,
                    leaching(ore, "c:raw_materials/" + id, 3, 200, 50, "leaching")));
            futures.add(write(cache, recipePath, "processing/crystal_raw_block/" + id,
                    leaching(ore, "c:storage_blocks/raw_" + id, 1, 400, 150, "leaching")));
            JsonObject fragmentCrystal = leaching(ore, MPPLRegistration.MODID + ":fragments/" + id, 1, 200, 1, null);
            addScaleCondition(fragmentCrystal, "cracking");
            futures.add(write(cache, recipePath, "processing/crystal_from_fragment/" + id, fragmentCrystal));
            futures.add(write(cache, recipePath, "processing/pellet/" + id, pellet(ore)));
            futures.add(write(cache, recipePath, "processing/fragment/" + id,
                    cracking(ore, "c:pellets/" + id, 1, "mekanismgenerators:fusion_fuel", 300,
                            ore.fragmentName(), 10, "cracking")));
            futures.add(write(cache, recipePath, "processing/plasma/" + id,
                    plasmaIonizing(ore, ore.sourceTag(), 1, "mekanism:antimatter", 5,
                            ore.plasmaName(), 325, "plasma_ionizing")));
            futures.add(write(cache, recipePath, "processing/plasma_raw/" + id,
                    plasmaIonizing(ore, "c:raw_materials/" + id, 3, "mekanism:antimatter", 5,
                            ore.plasmaName(), 650, "plasma_ionizing")));
            futures.add(write(cache, recipePath, "processing/plasma_raw_block/" + id,
                    plasmaIonizing(ore, "c:storage_blocks/raw_" + id, 1, "mekanism:antimatter", 10,
                            ore.plasmaName(), 1950, "plasma_ionizing")));
            futures.add(write(cache, recipePath, "processing/slurry/" + id, ourSlurry(ore)));

            // ---- Oleum (smoking sulfuric acid) routes ----
            futures.add(write(cache, recipePath, "processing_oleum/" + id + "/from_ore",
                    oleumDissolution(ore, ore.sourceTag(), 1, 1, 200, true)));
            futures.add(write(cache, recipePath, "processing_oleum/" + id + "/from_raw_ore",
                    oleumDissolution(ore, "c:raw_materials/" + id, 3, 1, 400, true)));
            futures.add(write(cache, recipePath, "processing_oleum/" + id + "/from_raw_block",
                    oleumDissolution(ore, "c:storage_blocks/raw_" + id, 1, 2, 1200, true)));
            futures.add(write(cache, recipePath, "processing_oleum/" + id + "/from_dirty_crystal",
                    oleumDissolution(ore, "c:dirty_crystals/" + id, 1, 200, 200, false)));

            // ---- Seawater adsorption and adsorbent construction ----
            futures.add(write(cache, recipePath, "adsorbent/" + id, adsorbentCombining(ore)));
            futures.add(write(cache, recipePath, "adsorption/seawater/" + id, seawaterAdsorption(ore)));

            if (ore.definesNativeIntermediates()) {
                // ---- Mek 原生管线 ----
                futures.add(write(cache, recipePath, "processing_native/" + id + "/clump/from_ore",
                        tagPurifying(ore, "c:ores/" + id, 1, "c:clumps/" + id, 1, "purifying", 1)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/clump/from_raw_ore",
                        tagPurifying(ore, "c:raw_materials/" + id, 3, "c:clumps/" + id, 2, "purifying", 1)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/clump/from_raw_block",
                        tagPurifying(ore, "c:storage_blocks/raw_" + id, 1, "c:clumps/" + id, 6, "purifying", 2)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/clump/from_shard",
                        tagPurifying(ore, "c:shards/" + id, 1, "c:clumps/" + id, 1, "none", 1)));

                futures.add(write(cache, recipePath, "processing_native/" + id + "/dirty_dust/from_clump",
                        tagCrushing(ore, "c:clumps/" + id, "c:dirty_dusts/" + id)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/dust/from_dirty_dust",
                        tagEnriching(ore, "c:dirty_dusts/" + id, 1, "c:dusts/" + id, 1, "none")));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/dust/from_ore",
                        tagEnriching(ore, "c:ores/" + id, 1, "c:dusts/" + id, 1, "enriching")));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/dust/from_raw_ore",
                        tagEnriching(ore, "c:raw_materials/" + id, 3, "c:dusts/" + id, 2, "enriching")));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/dust/from_raw_block",
                        tagEnriching(ore, "c:storage_blocks/raw_" + id, 1, "c:dusts/" + id, 6, "enriching")));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/dust/from_ingot",
                        tagCrushing(ore, "c:ingots/" + id, "c:dusts/" + id)));

                futures.add(write(cache, recipePath, "processing_native/" + id + "/shard/from_crystal",
                        tagInjecting(ore, "c:crystals/" + id, 1, "c:shards/" + id, 1, "none", 1)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/shard/from_ore",
                        tagInjecting(ore, "c:ores/" + id, 1, "c:shards/" + id, 1, "injecting", 1)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/shard/from_raw_ore",
                        tagInjecting(ore, "c:raw_materials/" + id, 3, "c:shards/" + id, 2, "injecting", 1)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/shard/from_raw_block",
                        tagInjecting(ore, "c:storage_blocks/raw_" + id, 1, "c:shards/" + id, 6, "injecting", 2)));

                futures.add(write(cache, recipePath, "processing_native/" + id + "/crystal/from_slurry",
                        tagCrystallizing(ore, ore.cleanSlurryName(), 200, "c:crystals/" + id)));

                futures.add(write(cache, recipePath, "processing_native/" + id + "/slurry/dirty/from_ore",
                        tagDissolution(ore, "c:ores/" + id, 1, 1, 200)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/slurry/dirty/from_raw_ore",
                        tagDissolution(ore, "c:raw_materials/" + id, 3, 1, 400)));
                futures.add(write(cache, recipePath, "processing_native/" + id + "/slurry/dirty/from_raw_block",
                        tagDissolution(ore, "c:storage_blocks/raw_" + id, 1, 2, 1200)));

                futures.add(write(cache, recipePath, "processing_native/" + id + "/slurry/clean", washing(ore)));
                List<String> providers = ore.isSelfFallback()
                        ? List.of("mekanism_processing_line_extension:tungsten_ingot")
                        : ore.ingotProviders();
                for (int providerIndex = 0; providerIndex < providers.size(); providerIndex++) {
                    String provider = providers.get(providerIndex);
                    String suffix = providerIndex == 0 ? "" : "_" + provider.substring(0, provider.indexOf(':'));
                    futures.add(write(cache, recipePath, "processing_native/" + id + "/ingot/from_dust_smelting" + suffix,
                            cooking(ore, "minecraft:smelting", 200, provider, providerIndex)));
                    futures.add(write(cache, recipePath, "processing_native/" + id + "/ingot/from_dust_blasting" + suffix,
                            cooking(ore, "minecraft:blasting", 100, provider, providerIndex)));
                }
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path, String id, JsonObject json) {
        return DataProvider.saveStable(cache, json, path.json(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, id)));
    }

    private static JsonObject condition(OreKind ore, String type) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        JsonArray conditions = new JsonArray();
        conditions.add(oreEnabledCondition(ore));
        if (ore.isSelfFallback()) {
            // 钨自有链只在外部钨来源全部缺失时加载。
            addNoExternalConditions(conditions, ore);
        } else if (!ore.requiredMods().isEmpty()) {
            if (ore.requiredMods().size() == 1) {
                conditions.add(modLoaded(ore.requiredMods().get(0)));
            } else {
                JsonObject or = new JsonObject();
                or.addProperty("type", "neoforge:or");
                JsonArray values = new JsonArray();
                for (String mod : ore.requiredMods()) {
                    values.add(modLoaded(mod));
                }
                or.add("values", values);
                conditions.add(or);
            }
        }
        json.add("neoforge:conditions", conditions);
        return json;
    }

    /** 追加“所有外部提供者都未加载”的条件（数组内条件为 AND）。 */
    private static void addNoExternalConditions(JsonArray conditions, OreKind ore) {
        for (String mod : ore.requiredMods()) {
            JsonObject not = new JsonObject();
            not.addProperty("type", "neoforge:not");
            not.add("value", modLoaded(mod));
            conditions.add(not);
        }
    }

    private static JsonObject oreEnabledCondition(OreKind ore) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", MPPLRegistration.MODID + ":ore_enabled");
        condition.addProperty("ore", ore.id());
        return condition;
    }

    private static void addScaleCondition(JsonObject json, String scale) {
        if (scale == null || scale.isEmpty() || "none".equals(scale)) {
            return;
        }
        JsonArray conditions = json.has("neoforge:conditions")
                ? json.getAsJsonArray("neoforge:conditions") : new JsonArray();
        JsonObject condition = new JsonObject();
        condition.addProperty("type", MPPLRegistration.MODID + ":scale_enabled");
        condition.addProperty("scale", scale);
        conditions.add(condition);
        json.add("neoforge:conditions", conditions);
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        return condition;
    }

    /** 同一矿有多个锭提供者时，低优先级提供者的配方只在更高优先级提供者缺失时才加载。 */
    private static void addProviderConditions(JsonObject json, OreKind ore, int providerIndex) {
        JsonArray conditions = new JsonArray();
        conditions.add(oreEnabledCondition(ore));
        if (ore.isSelfFallback()) {
            addNoExternalConditions(conditions, ore);
        }
        conditions.add(modLoaded(ore.ingotProviders().get(providerIndex).substring(0,
                ore.ingotProviders().get(providerIndex).indexOf(':'))));
        for (int higher = 0; higher < providerIndex; higher++) {
            JsonObject higherLoaded = modLoaded(ore.ingotProviders().get(higher).substring(0,
                    ore.ingotProviders().get(higher).indexOf(':')));
            JsonObject not = new JsonObject();
            not.addProperty("type", "neoforge:not");
            not.add("value", higherLoaded);
            conditions.add(not);
        }
        json.add("neoforge:conditions", conditions);
    }

    private static JsonObject leaching(OreKind ore, String inputTag, int inputCount, int fluidAmount, int outputCount, String scale) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:leaching");
        json.add("fluid_input", tagFluid("minecraft:lava", fluidAmount));
        json.add("chemical_input", chemicalInput("mekanismelements:aqua_regia", fluidAmount));
        json.add("item_input", tagIngredient(inputTag, inputCount));
        json.add("output", itemOutput(MPPLRegistration.MODID, ore.crystalName(), outputCount));
        if (scale != null) {
            json.addProperty("scale", scale);
        }
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject pellet(OreKind ore) {
        JsonObject json = condition(ore, "mekanism:nucleosynthesizing");
        json.add("chemical_input", chemicalInput(MPPLRegistration.MODID + ":" + ore.plasmaName(), 1));
        json.add("item_input", tagIngredient("c:dusts/fluorite", 1));
        json.addProperty("duration", 200);
        json.add("output", itemOutput(MPPLRegistration.MODID, ore.pelletName(), 1));
        json.addProperty("per_tick_usage", false);
        addScaleCondition(json, "cracking");
        return json;
    }

    private static JsonObject oleumDissolution(OreKind ore, String inputTag, int inputCount,
                                               int oleumAmount, int baseOutput, boolean perTick) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_dissolution");
        json.add("item_input", tagIngredient(inputTag, inputCount));
        json.add("chemical_input", chemicalInput(MPPLRegistration.MODID + ":oleum", oleumAmount));
        json.add("output", chemicalOutputById(ore.dirtySlurryId(), baseOutput));
        json.addProperty("per_tick_usage", perTick);
        String scale = perTick ? "oleum_dissolving" : "oleum_ratio";
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject adsorbentCombining(OreKind ore) {
        JsonObject json = condition(ore, "mekanism:combining");
        json.add("main_input", itemIngredient("mekanismelements:high_performance_adsorbent", 1));
        json.add("extra_input", tagIngredient("c:halogen_remaining_dusts/" + ore.id(), 64));
        json.add("output", itemOutput(MPPLRegistration.MODID, "adsorbent_" + ore.id(), 1));
        return json;
    }

    private static JsonObject seawaterAdsorption(OreKind ore) {
        JsonObject json = condition(ore, "mekanismelements:adsorption");
        // MekanismElements consumes adsorption fluid per tick; the 20-tick separator
        // operation therefore uses 50 mB/t x 20 = 1000 mB per completed operation.
        json.add("fluid_input", fluidIngredient("mekanismelements:seawater", 50));
        json.add("item_input", tagIngredient(MPPLRegistration.MODID + ":adsorbents/" + ore.id(), 1));
        json.add("output", chemicalOutputById(ore.dirtySlurryId(), 200));
        addScaleCondition(json, "adsorption");
        return json;
    }

    private static JsonObject fluidIngredient(String fluid, int amount) {
        JsonObject json = new JsonObject();
        json.addProperty("amount", amount);
        json.addProperty("fluid", fluid);
        return json;
    }

    private static JsonObject itemIngredient(String item, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("count", count);
        json.addProperty("item", item);
        return json;
    }

    private static JsonObject cracking(OreKind ore, String itemTag, int itemCount, String chemicalId,
                                             int chemicalAmount, String outputId, int outputCount, String scale) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:cracking");
        json.add("chemical_input", chemicalInput(chemicalId, chemicalAmount));
        json.add("item_input", tagIngredient(itemTag, itemCount));
        json.add("item_output", itemOutput(MPPLRegistration.MODID, outputId, outputCount));
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject plasmaIonizing(OreKind ore, String itemTag, int itemCount, String chemicalId,
                                                 int chemicalAmount, String outputId, int outputAmount, String scale) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:plasma_ionizing");
        json.add("chemical_input", chemicalInput(chemicalId, chemicalAmount));
        json.add("item_input", tagIngredient(itemTag, itemCount));
        json.add("chemical_output", chemicalOutput(MPPLRegistration.MODID, outputId, outputAmount));
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject ourSlurry(OreKind ore) {
        JsonObject json = condition(ore, "mekanism:dissolution");
        json.add("chemical_input", chemicalInput("mekanism:sulfuric_acid", 200));
        json.add("item_input", tagIngredient("c:dirty_crystals/" + ore.id(), 1));
        String slurryId = ore.dirtySlurryId();
        json.add("output", chemicalOutputById(slurryId, 200));
        json.addProperty("per_tick_usage", false);
        // 银的污浊浆液由 mekmm 提供（矿本身在 alltheores），原有的手写配方同时要求两个模组。
        String namespace = slurryId.contains(":") ? slurryId.substring(0, slurryId.indexOf(':')) : "mekanism";
        if (!namespace.equals(MPPLRegistration.MODID) && !namespace.equals(ore.requiredMod())
                && !(ore.requiredMod() == null && namespace.equals("mekanism"))) {
            addModCondition(json, namespace);
        }
        return json;
    }

    private static void addModCondition(JsonObject json, String modid) {
        JsonArray conditions = json.has("neoforge:conditions")
                ? json.getAsJsonArray("neoforge:conditions") : new JsonArray();
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        conditions.add(condition);
        json.add("neoforge:conditions", conditions);
    }

    private static JsonObject tagPurifying(OreKind ore, String inputTag, int inputCount, String outputTag,
                                           int baseCount, String scale, int oxygenAmount) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_purifying");
        json.add("item_input", tagIngredient(inputTag, inputCount));
        json.add("chemical_input", chemicalInput("mekanism:oxygen", oxygenAmount));
        json.add("output", tagIngredient(outputTag, baseCount));
        json.addProperty("per_tick_usage", true);
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject tagInjecting(OreKind ore, String inputTag, int inputCount, String outputTag,
                                           int baseCount, String scale, int hclAmount) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_injecting");
        json.add("item_input", tagIngredient(inputTag, inputCount));
        json.add("chemical_input", chemicalInput("mekanism:hydrogen_chloride", hclAmount));
        json.add("output", tagIngredient(outputTag, baseCount));
        json.addProperty("per_tick_usage", true);
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject tagEnriching(OreKind ore, String inputTag, int inputCount, String outputTag,
                                           int baseCount, String scale) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_enriching");
        json.add("input", tagIngredient(inputTag, inputCount));
        json.add("output", tagIngredient(outputTag, baseCount));
        json.addProperty("scale", scale);
        addScaleCondition(json, scale);
        return json;
    }

    private static JsonObject tagCrushing(OreKind ore, String inputTag, String outputTag) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_crushing");
        json.add("input", tagIngredient(inputTag, 1));
        json.add("output", tagIngredient(outputTag, 1));
        json.addProperty("scale", "none");
        return json;
    }

    private static JsonObject tagCrystallizing(OreKind ore, String chemicalId, int amount, String outputTag) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_crystallizing");
        json.add("input", chemicalInput(MPPLRegistration.MODID + ":" + chemicalId, amount));
        json.add("output", tagIngredient(outputTag, 1));
        json.addProperty("scale", "none");
        return json;
    }

    private static JsonObject tagDissolution(OreKind ore, String inputTag, int inputCount, int acidAmount, int baseAmount) {
        JsonObject json = condition(ore, "mekanism_processing_line_extension:tag_dissolution");
        json.add("item_input", tagIngredient(inputTag, inputCount));
        json.add("chemical_input", chemicalInput("mekanism:sulfuric_acid", acidAmount));
        json.add("output", chemicalOutput(MPPLRegistration.MODID, ore.dirtySlurryName(), baseAmount));
        json.addProperty("per_tick_usage", true);
        json.addProperty("scale", "dissolving");
        addScaleCondition(json, "dissolving");
        return json;
    }

    private static JsonObject washing(OreKind ore) {
        JsonObject json = condition(ore, "mekanism:washing");
        json.add("chemical_input", chemicalInput(MPPLRegistration.MODID + ":" + ore.dirtySlurryName(), 1));
        json.add("fluid_input", tagFluid("minecraft:water", 5));
        json.add("output", chemicalOutput(MPPLRegistration.MODID, ore.cleanSlurryName(), 1));
        return json;
    }

    private static JsonObject cooking(OreKind ore, String type, int time, String provider, int providerIndex) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        json.addProperty("category", "misc");
        json.addProperty("cookingtime", time);
        json.addProperty("experience", 0.35);
        json.add("ingredient", tagIngredient("c:dusts/" + ore.id(), 1));
        int colon = provider.indexOf(':');
        json.add("result", itemOutput(provider.substring(0, colon), provider.substring(colon + 1), 1));
        addProviderConditions(json, ore, providerIndex);
        return json;
    }

    private static JsonObject tagIngredient(String tag, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("count", count);
        json.addProperty("tag", tag);
        return json;
    }

    private static JsonObject tagFluid(String tag, int amount) {
        JsonObject json = new JsonObject();
        json.addProperty("amount", amount);
        json.addProperty("tag", tag);
        return json;
    }

    private static JsonObject chemicalInput(String chemical, int amount) {
        JsonObject json = new JsonObject();
        json.addProperty("amount", amount);
        json.addProperty("chemical", chemical);
        return json;
    }

    private static JsonObject itemOutput(String namespace, String id, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("count", count);
        json.addProperty("id", namespace + ":" + id);
        return json;
    }

    private static JsonObject chemicalOutput(String namespace, String id, int amount) {
        JsonObject json = new JsonObject();
        json.addProperty("amount", amount);
        json.addProperty("id", namespace + ":" + id);
        return json;
    }

    private static JsonObject chemicalOutputById(String fullId, int amount) {
        int colon = fullId.indexOf(':');
        String namespace = colon < 0 ? "mekanism" : fullId.substring(0, colon);
        String id = colon < 0 ? fullId : fullId.substring(colon + 1);
        return chemicalOutput(namespace, id, amount);
    }

    @Override
    public String getName() {
        return "MPPL New Ore Recipes";
    }
}
