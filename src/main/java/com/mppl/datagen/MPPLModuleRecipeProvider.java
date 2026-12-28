package com.mppl.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mppl.content.module.IntegratedModuleKind;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.content.module.IntegratedModuleStage;
import com.mppl.content.module.IntegratedModuleTier;
import com.mppl.content.module.IntegratedModules;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 处理模块配方数据生成。
 *
 * <p>2026-12-28 起只有 31 个模块、48 条模块配方：</p>
 * <ul>
 *   <li>9 个原型模块：沿用原单机模块 A 配方（中心为对应单机）；</li>
 *   <li>4 个反质子合成模块：沿用原链式配方；</li>
 *   <li>1 条转化：9 个原型模块无序合成 9 个通用单机模块；</li>
 *   <li>17 条一般升级线：照抄旧工厂升级配方 B，将上一级阶段模块换成通用模块；EME 四条保持
 *       MEKE/EM 双前驱；</li>
 *   <li>17 条安装器升级线：上一级通用模块 + 目标等级安装器，全部 shapeless；EME 安装器线
 *       起点为 ULTIMATE → ABSOLUTE_OVERCLOCKED。</li>
 * </ul>
 */
public final class MPPLModuleRecipeProvider implements DataProvider {

    private static final String MODID = MPPLRegistration.MODID;

    private final PackOutput output;

    public MPPLModuleRecipeProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        PackOutput.PathProvider recipePath = output.createPathProvider(
                PackOutput.Target.DATA_PACK, "recipe");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        int prototypes = 0;
        int antiprotons = 0;
        int conversions = 0;
        int general = 0;
        int installer = 0;

        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            if (stage == IntegratedModuleStage.ANTIPROTON_SYNTHESIS) {
                continue;
            }
            IntegratedModuleSpec prototype = IntegratedModules.forStage(stage.number()).stream()
                    .filter(spec -> spec.kind() == IntegratedModuleKind.SINGLE)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing prototype module for " + stage));
            futures.add(write(cache, recipePath, "module/a/" + prototype.id(),
                    moduleAPrototype(stage, prototype)));
            prototypes++;
        }
        for (int level = 1; level <= 4; level++) {
            futures.add(write(cache, recipePath, "module/a/antiproton_synthesis_module_" + level,
                    moduleAAntiproton(level)));
            antiprotons++;
        }

        futures.add(write(cache, recipePath, "module/universal/convert", universalConversionRecipe()));
        conversions++;

        for (IntegratedModuleTier tier : IntegratedModuleTier.values()) {
            String targetId = IntegratedModules.universalModuleId(tier);
            if (IntegratedModules.byId(targetId) == null) {
                throw new IllegalStateException("Missing universal module spec " + targetId);
            }
            futures.add(write(cache, recipePath, "module/universal/general/" + targetId,
                    generalUpgradeRecipe(tier, targetId)));
            general++;
            futures.add(write(cache, recipePath, "module/universal/installer/" + targetId,
                    installerUpgradeRecipe(tier, targetId)));
            installer++;
        }

        if (prototypes != 9 || antiprotons != 4 || conversions != 1 || general != 17 || installer != 17) {
            throw new IllegalStateException("Unexpected module recipe counts: prototypes=" + prototypes
                    + " antiprotons=" + antiprotons + " conversions=" + conversions
                    + " general=" + general + " installer=" + installer);
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path,
                                              String id, JsonObject json) {
        return DataProvider.saveStable(cache, json,
                path.json(ResourceLocation.fromNamespaceAndPath(MODID, id)));
    }

    private static JsonObject moduleAPrototype(IntegratedModuleStage stage, IntegratedModuleSpec prototype) {
        Map<String, JsonObject> key = new LinkedHashMap<>();
        key.put("G", tag("c:glass_blocks"));
        key.put("A", tag("c:ingots/osmium"));
        key.put("F", item(singleMachine(stage)));
        return shaped(List.of(" G ", "AFA", " G "), key, prototype.id());
    }

    private static JsonObject universalConversionRecipe() {
        List<JsonObject> ingredients = new ArrayList<>();
        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            if (stage == IntegratedModuleStage.ANTIPROTON_SYNTHESIS) {
                continue;
            }
            IntegratedModuleSpec prototype = IntegratedModules.forStage(stage.number()).stream()
                    .filter(spec -> spec.kind() == IntegratedModuleKind.SINGLE)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing prototype module for " + stage));
            ingredients.add(item(MODID + ":" + prototype.id()));
        }
        if (ingredients.size() != 9) {
            throw new IllegalStateException("Expected 9 prototype modules, got " + ingredients.size());
        }
        return shapeless(ingredients, 9, IntegratedModules.UNIVERSAL_SINGLE_ID);
    }

    private static JsonObject generalUpgradeRecipe(IntegratedModuleTier tier, String targetId) {
        TierData data = tierData(tier);
        Map<String, JsonObject> key = new LinkedHashMap<>();
        List<String> pattern;
        if (tier.family() == IntegratedModuleTier.Family.EME) {
            key.put("A", tag(data.alloy()));
            key.put("C", tag(data.circuit()));
            key.put("T", tag(data.emAlloy()));
            key.put("X", item(data.casing()));
            key.put("P", item(emeMekePredecessorId(tier)));
            key.put("Q", item(emeEmPredecessorId(tier)));
            pattern = List.of("ACT", "PXQ", "TCA");
        } else if (tier == IntegratedModuleTier.INFINITE) {
            key.put("A", tag(data.alloy()));
            key.put("C", tag(data.circuit()));
            key.put("I", tag(data.item()));
            key.put("J", tag(data.extraItem()));
            key.put("P", item(generalPredecessorId(tier)));
            pattern = List.of("ACA", "IPJ", "ACA");
        } else {
            key.put("A", tag(data.alloy()));
            key.put("C", tag(data.circuit()));
            key.put("I", tag(data.item()));
            key.put("P", item(generalPredecessorId(tier)));
            pattern = List.of("ACA", "IPI", "ACA");
        }
        JsonObject json = shaped(pattern, key, targetId);
        addConditions(json, tier);
        return json;
    }

    private static JsonObject installerUpgradeRecipe(IntegratedModuleTier tier, String targetId) {
        List<JsonObject> ingredients = List.of(
                item(installerPredecessorId(tier)),
                item(installerItemId(tier)));
        JsonObject json = shapeless(ingredients, 1, targetId);
        addConditions(json, tier);
        return json;
    }

    private static String universalSingleItemId() {
        return MODID + ":" + IntegratedModules.UNIVERSAL_SINGLE_ID;
    }

    private static String universalItemId(IntegratedModuleTier tier) {
        return MODID + ":" + IntegratedModules.universalModuleId(tier);
    }

    /** 一般升级线的上一级模块：基础四级和 EM/MEKE 线；EME 用双前驱辅助方法。 */
    private static String generalPredecessorId(IntegratedModuleTier tier) {
        return switch (tier) {
            case BASIC -> universalSingleItemId();
            case ADVANCED -> universalItemId(IntegratedModuleTier.BASIC);
            case ELITE -> universalItemId(IntegratedModuleTier.ADVANCED);
            case ULTIMATE -> universalItemId(IntegratedModuleTier.ELITE);
            case OVERCLOCKED -> universalItemId(IntegratedModuleTier.ULTIMATE);
            case QUANTUM -> universalItemId(IntegratedModuleTier.OVERCLOCKED);
            case DENSE -> universalItemId(IntegratedModuleTier.QUANTUM);
            case MULTIVERSAL -> universalItemId(IntegratedModuleTier.DENSE);
            case CREATIVE -> universalItemId(IntegratedModuleTier.MULTIVERSAL);
            case ABSOLUTE -> universalItemId(IntegratedModuleTier.ULTIMATE);
            case SUPREME -> universalItemId(IntegratedModuleTier.ABSOLUTE);
            case COSMIC -> universalItemId(IntegratedModuleTier.SUPREME);
            case INFINITE -> universalItemId(IntegratedModuleTier.COSMIC);
            case ABSOLUTE_OVERCLOCKED, SUPREME_QUANTUM, COSMIC_DENSE, INFINITE_MULTIVERSAL ->
                    throw new IllegalArgumentException("EME tiers use their two predecessors: " + tier);
        };
    }

    /** EME 一般线 P 位：MEKE 侧平行等级通用模块。 */
    private static String emeMekePredecessorId(IntegratedModuleTier tier) {
        return switch (tier) {
            case ABSOLUTE_OVERCLOCKED -> universalItemId(IntegratedModuleTier.ABSOLUTE);
            case SUPREME_QUANTUM -> universalItemId(IntegratedModuleTier.SUPREME);
            case COSMIC_DENSE -> universalItemId(IntegratedModuleTier.COSMIC);
            case INFINITE_MULTIVERSAL -> universalItemId(IntegratedModuleTier.INFINITE);
            default -> throw new IllegalArgumentException("Not an EME tier: " + tier);
        };
    }

    /** EME 一般线 Q 位：EM 侧平行等级通用模块。 */
    private static String emeEmPredecessorId(IntegratedModuleTier tier) {
        return switch (tier) {
            case ABSOLUTE_OVERCLOCKED -> universalItemId(IntegratedModuleTier.OVERCLOCKED);
            case SUPREME_QUANTUM -> universalItemId(IntegratedModuleTier.QUANTUM);
            case COSMIC_DENSE -> universalItemId(IntegratedModuleTier.DENSE);
            case INFINITE_MULTIVERSAL -> universalItemId(IntegratedModuleTier.MULTIVERSAL);
            default -> throw new IllegalArgumentException("Not an EME tier: " + tier);
        };
    }

    /** 安装器线上一级通用模块。EME 安装器线根为 ULTIMATE → ABSOLUTE_OVERCLOCKED。 */
    private static String installerPredecessorId(IntegratedModuleTier tier) {
        return switch (tier) {
            case BASIC -> universalSingleItemId();
            case ADVANCED -> universalItemId(IntegratedModuleTier.BASIC);
            case ELITE -> universalItemId(IntegratedModuleTier.ADVANCED);
            case ULTIMATE -> universalItemId(IntegratedModuleTier.ELITE);
            case OVERCLOCKED -> universalItemId(IntegratedModuleTier.ULTIMATE);
            case QUANTUM -> universalItemId(IntegratedModuleTier.OVERCLOCKED);
            case DENSE -> universalItemId(IntegratedModuleTier.QUANTUM);
            case MULTIVERSAL -> universalItemId(IntegratedModuleTier.DENSE);
            case CREATIVE -> universalItemId(IntegratedModuleTier.MULTIVERSAL);
            case ABSOLUTE -> universalItemId(IntegratedModuleTier.ULTIMATE);
            case SUPREME -> universalItemId(IntegratedModuleTier.ABSOLUTE);
            case COSMIC -> universalItemId(IntegratedModuleTier.SUPREME);
            case INFINITE -> universalItemId(IntegratedModuleTier.COSMIC);
            case ABSOLUTE_OVERCLOCKED -> universalItemId(IntegratedModuleTier.ULTIMATE);
            case SUPREME_QUANTUM -> universalItemId(IntegratedModuleTier.ABSOLUTE_OVERCLOCKED);
            case COSMIC_DENSE -> universalItemId(IntegratedModuleTier.SUPREME_QUANTUM);
            case INFINITE_MULTIVERSAL -> universalItemId(IntegratedModuleTier.COSMIC_DENSE);
        };
    }

    private static String installerItemId(IntegratedModuleTier tier) {
        return switch (tier) {
            case BASIC -> "mekanism:basic_tier_installer";
            case ADVANCED -> "mekanism:advanced_tier_installer";
            case ELITE -> "mekanism:elite_tier_installer";
            case ULTIMATE -> "mekanism:ultimate_tier_installer";
            case OVERCLOCKED -> "evolvedmekanism:overclocked_tier_installer";
            case QUANTUM -> "evolvedmekanism:quantum_tier_installer";
            case DENSE -> "evolvedmekanism:dense_tier_installer";
            case MULTIVERSAL -> "evolvedmekanism:multiversal_tier_installer";
            case CREATIVE -> "evolvedmekanism:creative_tier_installer";
            case ABSOLUTE -> "mekanism_extras:absolute_tier_installer";
            case SUPREME -> "mekanism_extras:supreme_tier_installer";
            case COSMIC -> "mekanism_extras:cosmic_tier_installer";
            case INFINITE -> "mekanism_extras:infinite_tier_installer";
            case ABSOLUTE_OVERCLOCKED -> "emextras:absolute_overclocked_tier_installer";
            case SUPREME_QUANTUM -> "emextras:supreme_quantum_tier_installer";
            case COSMIC_DENSE -> "emextras:cosmic_dense_tier_installer";
            case INFINITE_MULTIVERSAL -> "emextras:infinite_multiversal_tier_installer";
        };
    }

    private static JsonObject moduleAAntiproton(int level) {
        Map<String, JsonObject> key = new LinkedHashMap<>();
        key.put("A", item("mekanism:hdpe_sheet"));
        key.put("B", tag("c:glass_blocks"));
        key.put("C", item("mekanism:hdpe_sheet"));
        key.put("D", item(switch (level) {
            case 2, 3 -> "mekanism:pellet_plutonium";
            default -> "mekanism:alloy_atomic";
        }));
        key.put("E", item(switch (level) {
            case 1 -> "mekanism:antiprotonic_nucleosynthesizer";
            case 2 -> MODID + ":antiproton_synthesis_module_1";
            case 3 -> MODID + ":antiproton_synthesis_module_2";
            default -> "mekmm:large_antiprotonic_nucleosynthesizer";
        }));
        key.put("F", item(switch (level) {
            case 2, 3 -> "mekanism:pellet_polonium";
            default -> "mekanism:alloy_atomic";
        }));
        key.put("G", item("mekanism:hdpe_sheet"));
        key.put("H", tag("c:glass_blocks"));
        key.put("I", item("mekanism:hdpe_sheet"));
        return shaped(List.of("ABC", "DEF", "GHI"), key,
                "antiproton_synthesis_module_" + level);
    }

    private static String singleMachine(IntegratedModuleStage stage) {
        return switch (stage) {
            case PLASMA_IONIZING -> MODID + ":miniature_tokamak";
            case CRACKING -> MODID + ":miniature_stellarator";
            case LEACHING -> MODID + ":chemical_leaching_chamber";
            case DISSOLVING -> "mekanism:chemical_dissolution_chamber";
            case WASHING -> "mekanism:chemical_washer";
            case CRYSTALLIZING -> "mekanism:chemical_crystallizer";
            case INJECTING -> "mekanism:chemical_injection_chamber";
            case PURIFYING -> "mekanism:purification_chamber";
            case CRUSHING -> "mekanism:crusher";
            default -> throw new IllegalArgumentException("No single machine for " + stage);
        };
    }

    /** 本模组工厂升级配方的等级材料表；EME 的 alloy/emAlloy 分别是 MEKE/EM 两侧合金。 */
    private static TierData tierData(IntegratedModuleTier tier) {
        return switch (tier) {
            case BASIC -> new TierData("mekanism:alloys/basic", "c:circuits/basic",
                    "c:ingots/iron", null, null, null);
            case ADVANCED -> new TierData("mekanism:alloys/infused", "c:circuits/advanced",
                    "c:ingots/osmium", null, null, null);
            case ELITE -> new TierData("mekanism:alloys/reinforced", "c:circuits/elite",
                    "c:ingots/gold", null, null, null);
            case ULTIMATE -> new TierData("mekanism:alloys/atomic", "c:circuits/ultimate",
                    "c:gems/diamond", null, null, null);
            case OVERCLOCKED -> new TierData("evolvedmekanism:alloys/hypercharged",
                    "c:circuits/overclocked", "c:ingots/uranium", null, null, null);
            case QUANTUM -> new TierData("evolvedmekanism:alloys/subatomic",
                    "c:circuits/quantum", "c:ingots/tin", null, null, null);
            case DENSE -> new TierData("evolvedmekanism:alloys/singular",
                    "c:circuits/dense", "c:ingots/bronze", null, null, null);
            case MULTIVERSAL -> new TierData("evolvedmekanism:alloys/exoversal",
                    "c:circuits/multiversal", "c:ingots/netherite", null, null, null);
            case CREATIVE -> new TierData("evolvedmekanism:alloys/creative",
                    "c:circuits/creative", "minecraft:nether_star", null, null, null);
            case ABSOLUTE -> new TierData("mekanism_extras:alloys/radiance",
                    "c:circuits/absolute", "c:gems/emerald", null, null, null);
            case SUPREME -> new TierData("mekanism_extras:alloys/thermonuclear",
                    "c:circuits/supreme", "c:ingots/netherite", null, null, null);
            case COSMIC -> new TierData("mekanism_extras:alloys/shining",
                    "c:circuits/cosmic", "c:ingots/refined_obsidian", null, null, null);
            case INFINITE -> new TierData("mekanism_extras:alloys/spectrum",
                    "c:circuits/infinite", "c:pellets/plutonium", "c:pellets/polonium",
                    null, null);
            case ABSOLUTE_OVERCLOCKED -> new TierData("mekanism_extras:alloys/radiance",
                    "c:circuits/absolute_overclocked", null, null,
                    "evolvedmekanism:alloys/hypercharged", "mekanism:steel_casing");
            case SUPREME_QUANTUM -> new TierData("mekanism_extras:alloys/thermonuclear",
                    "c:circuits/supreme_quantum", null, null,
                    "evolvedmekanism:alloys/subatomic", "mekanism:steel_casing");
            case COSMIC_DENSE -> new TierData("mekanism_extras:alloys/shining",
                    "c:circuits/cosmic_dense", null, null,
                    "evolvedmekanism:alloys/singular", "mekanism:steel_casing");
            case INFINITE_MULTIVERSAL -> new TierData("mekanism_extras:alloys/spectrum",
                    "c:circuits/infinite_multiversal", null, null,
                    "evolvedmekanism:alloys/exoversal", "mekanism:steel_casing");
        };
    }

    private static JsonObject shaped(List<String> pattern, Map<String, JsonObject> key,
                                     String resultId) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        JsonArray patternArray = new JsonArray();
        pattern.forEach(patternArray::add);
        json.add("pattern", patternArray);
        JsonObject keyObject = new JsonObject();
        key.forEach(keyObject::add);
        json.add("key", keyObject);
        result(json, resultId, 1);
        return json;
    }

    private static JsonObject shapeless(List<JsonObject> ingredients, int count, String resultId) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shapeless");
        json.addProperty("category", "misc");
        JsonArray ingredientsArray = new JsonArray();
        ingredients.forEach(ingredientsArray::add);
        json.add("ingredients", ingredientsArray);
        result(json, resultId, count);
        return json;
    }

    private static void result(JsonObject json, String resultId, int count) {
        JsonObject result = new JsonObject();
        result.addProperty("count", count);
        result.addProperty("id", MODID + ":" + resultId);
        json.add("result", result);
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }

    private static JsonObject tag(String tag) {
        JsonObject json = new JsonObject();
        json.addProperty("tag", tag);
        return json;
    }

    private static void addConditions(JsonObject json, IntegratedModuleTier tier) {
        JsonArray conditions = new JsonArray();
        switch (tier.family()) {
            case BASE -> {
            }
            case EM -> conditions.add(modLoaded("evolvedmekanism"));
            case MEKE -> conditions.add(modLoaded("mekanism_extras"));
            case EME -> {
                conditions.add(modLoaded("emextras"));
                conditions.add(modLoaded("mekanism_extras"));
                conditions.add(modLoaded("evolvedmekanism"));
            }
        }
        if (conditions.size() > 0) {
            json.add("neoforge:conditions", conditions);
        }
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        return condition;
    }

    @Override
    public String getName() {
        return "MPPL Module Recipes";
    }

    private record TierData(String alloy, String circuit, String item, String extraItem,
                            String emAlloy, String casing) {
    }
}
