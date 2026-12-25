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
 * <p>模块配方 a：对应工厂/单机置于中心，上下 {@code #c:glass_blocks}，左右为当前等级合金
 * （单机用 {@code #c:ingots/osmium}）。反质子 4 条按单独给定的链式配方生成。
 * 模块配方 b：沿用本模组工厂升级配方的等级材料表与图案，只把机器输入替换为模块；
 * EME 四条使用 {@code ACT/PXQ/TCA} 的两台模块二合一链路。</p>
 *
 * <p>所有配方都是 {@code minecraft:crafting_shaped}，不参与 NBT 合成；外部来源的配方按
 * 引用到的模组自动加 {@code neoforge:mod_loaded} 条件。管理员协议没有配方。</p>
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
        int recipesA = 0;
        int recipesB = 0;

        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            if (stage == IntegratedModuleStage.ALL_STAGES
                    || stage == IntegratedModuleStage.ANTIPROTON_SYNTHESIS) {
                continue;
            }
            IntegratedModuleSpec single = IntegratedModules.forStage(stage.number()).stream()
                    .filter(spec -> spec.kind() == IntegratedModuleKind.SINGLE)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing single module for " + stage));
            futures.add(write(cache, recipePath, "module/a/" + single.id(),
                    moduleASingle(stage)));
            recipesA++;

            for (IntegratedModuleTier tier : IntegratedModuleTier.values()) {
                IntegratedModuleSpec module = IntegratedModules.byId(moduleId(stage, tier));
                if (module == null) {
                    throw new IllegalStateException("Missing factory module " + stage + "/" + tier);
                }
                futures.add(write(cache, recipePath, "module/a/" + module.id(),
                        moduleAFactory(stage, tier)));
                futures.add(write(cache, recipePath, "module/b/" + module.id(),
                        moduleB(stage, tier)));
                recipesA++;
                recipesB++;
            }
        }

        for (int level = 1; level <= 4; level++) {
            futures.add(write(cache, recipePath, "module/a/antiproton_synthesis_module_" + level,
                    moduleAAntiproton(level)));
            recipesA++;
        }

        if (recipesA != 166 || recipesB != 153) {
            throw new IllegalStateException("Unexpected module recipe counts: a=" + recipesA
                    + " b=" + recipesB);
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path,
                                              String id, JsonObject json) {
        return DataProvider.saveStable(cache, json,
                path.json(ResourceLocation.fromNamespaceAndPath(MODID, id)));
    }

    private static String moduleId(IntegratedModuleStage stage, IntegratedModuleTier tier) {
        return tier.id() + "_" + stage.id() + "_module";
    }

    private static String singleModuleId(IntegratedModuleStage stage) {
        return IntegratedModules.forStage(stage.number()).stream()
                .filter(spec -> spec.kind() == IntegratedModuleKind.SINGLE)
                .map(IntegratedModuleSpec::id)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing single module for " + stage));
    }

    private static JsonObject moduleASingle(IntegratedModuleStage stage) {
        String module = singleModuleId(stage);
        Map<String, JsonObject> key = new LinkedHashMap<>();
        key.put("G", tag("c:glass_blocks"));
        key.put("A", tag("c:ingots/osmium"));
        key.put("F", item(singleMachine(stage)));
        return shaped(List.of(" G ", "AFA", " G "), key, module);
    }

    private static JsonObject moduleAFactory(IntegratedModuleStage stage, IntegratedModuleTier tier) {
        TierData data = tierData(tier);
        Map<String, JsonObject> key = new LinkedHashMap<>();
        key.put("G", tag("c:glass_blocks"));
        String pattern;
        if (tier.family() == IntegratedModuleTier.Family.EME) {
            key.put("L", tag(data.alloy()));
            key.put("R", tag(data.emAlloy()));
            key.put("F", item(factoryItem(stage, tier)));
            pattern = "LFR";
        } else {
            key.put("A", tag(data.alloy()));
            key.put("F", item(factoryItem(stage, tier)));
            pattern = "AFA";
        }
        JsonObject json = shaped(List.of(" G ", pattern, " G "), key, moduleId(stage, tier));
        addConditions(json, tier);
        return json;
    }

    private static JsonObject moduleB(IntegratedModuleStage stage, IntegratedModuleTier tier) {
        TierData data = tierData(tier);
        String module = moduleId(stage, tier);
        String p = previousModule(stage, tier);
        Map<String, JsonObject> key = new LinkedHashMap<>();
        key.put("A", tag(data.alloy()));
        key.put("C", tag(data.circuit()));
        List<String> pattern;
        if (tier.family() == IntegratedModuleTier.Family.EME) {
            key.put("T", tag(data.emAlloy()));
            key.put("X", item(data.casing()));
            key.put("P", item(MODID + ":" + p));
            key.put("Q", item(MODID + ":" + previousModule(stage, tier, false)));
            pattern = List.of("ACT", "PXQ", "TCA");
        } else if ("infinite".equals(tier.id())) {
            key.put("I", tag(data.item()));
            key.put("J", tag(data.extraItem()));
            key.put("P", item(MODID + ":" + p));
            pattern = List.of("ACA", "IPJ", "ACA");
        } else {
            key.put("I", tag(data.item()));
            key.put("P", item(MODID + ":" + p));
            pattern = List.of("ACA", "IPI", "ACA");
        }
        JsonObject json = shaped(pattern, key, module);
        addConditions(json, tier);
        return json;
    }

    /** 按本模组工厂升级配方的同一条线取上一级模块。 */
    private static String previousModule(IntegratedModuleStage stage, IntegratedModuleTier tier) {
        return switch (tier) {
            case BASIC -> singleModuleId(stage);
            case ADVANCED -> moduleId(stage, IntegratedModuleTier.BASIC);
            case ELITE -> moduleId(stage, IntegratedModuleTier.ADVANCED);
            case ULTIMATE -> moduleId(stage, IntegratedModuleTier.ELITE);
            case OVERCLOCKED -> moduleId(stage, IntegratedModuleTier.ULTIMATE);
            case QUANTUM -> moduleId(stage, IntegratedModuleTier.OVERCLOCKED);
            case DENSE -> moduleId(stage, IntegratedModuleTier.QUANTUM);
            case MULTIVERSAL -> moduleId(stage, IntegratedModuleTier.DENSE);
            case CREATIVE -> moduleId(stage, IntegratedModuleTier.MULTIVERSAL);
            case ABSOLUTE -> moduleId(stage, IntegratedModuleTier.ULTIMATE);
            case SUPREME -> moduleId(stage, IntegratedModuleTier.ABSOLUTE);
            case COSMIC -> moduleId(stage, IntegratedModuleTier.SUPREME);
            case INFINITE -> moduleId(stage, IntegratedModuleTier.COSMIC);
            case ABSOLUTE_OVERCLOCKED -> moduleId(stage, IntegratedModuleTier.ABSOLUTE);
            case SUPREME_QUANTUM -> moduleId(stage, IntegratedModuleTier.SUPREME);
            case COSMIC_DENSE -> moduleId(stage, IntegratedModuleTier.COSMIC);
            case INFINITE_MULTIVERSAL -> moduleId(stage, IntegratedModuleTier.INFINITE);
        };
    }

    /** EME 的 Q 输入：EM 线的平行等级模块；非 EME 不使用。 */
    private static String previousModule(IntegratedModuleStage stage, IntegratedModuleTier tier,
                                         boolean mekeSide) {
        if (mekeSide) {
            return previousModule(stage, tier);
        }
        return switch (tier) {
            case ABSOLUTE_OVERCLOCKED -> moduleId(stage, IntegratedModuleTier.OVERCLOCKED);
            case SUPREME_QUANTUM -> moduleId(stage, IntegratedModuleTier.QUANTUM);
            case COSMIC_DENSE -> moduleId(stage, IntegratedModuleTier.DENSE);
            case INFINITE_MULTIVERSAL -> moduleId(stage, IntegratedModuleTier.MULTIVERSAL);
            default -> throw new IllegalArgumentException("Not an EME tier: " + tier);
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

    /**
     * 主来源工厂：阶段 5-7 的基础/EM 级来自 MekMM；阶段 8-10 的基础级来自 Mekanism、
     * EM 级来自 EvolvedMekanism；MEKE/EME 级来自各自模组；阶段 1/3/4 来自本模组。
     */
    private static String factoryItem(IntegratedModuleStage stage, IntegratedModuleTier tier) {
        String id = tier.id() + "_" + stage.id() + "_factory";
        return switch (stage) {
            case PLASMA_IONIZING, CRACKING, LEACHING -> MODID + ":" + id;
            case DISSOLVING, WASHING, CRYSTALLIZING -> switch (tier.family()) {
                case BASE, EM -> "mekmm:" + id;
                case MEKE -> "mekanism_extras:" + id;
                case EME -> "emextras:" + id;
            };
            case INJECTING, PURIFYING, CRUSHING -> switch (tier.family()) {
                case BASE -> "mekanism:" + id;
                case EM -> "evolvedmekanism:" + id;
                case MEKE -> "mekanism_extras:" + id;
                case EME -> "emextras:" + id;
            };
            default -> throw new IllegalArgumentException("No factory for " + stage);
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
        JsonObject result = new JsonObject();
        result.addProperty("count", 1);
        result.addProperty("id", MODID + ":" + resultId);
        json.add("result", result);
        return json;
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
