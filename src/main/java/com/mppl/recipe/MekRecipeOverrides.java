package com.mppl.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mppl.MPPLConfig;
import com.mppl.MPPLMod;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 覆写 Mekanium 原生倍矿产线配方（只处理与「倍矿系数」相关的四种矿石加工配方）。
 *
 * <p>改写规则（{@code processing/<ore>/<机器>/from_ore|from_raw_ore|from_raw_block}）：
 * <ul>
 *   <li>矿石：1 原矿 → {@code 倍矿系数} 份中间产物；</li>
 *   <li>粗矿：3 粗矿 → {@code 2 × 倍矿系数} 份（严格 2/3，自动配平为 3 个一组）；</li>
 *   <li>粗矿块：1 粗矿块 → {@code 6 × 倍矿系数} 份（两份催化剂不变）。</li>
 * </ul>
 * 溶解室（slurry/dirty）的产出是化学品，按 {@code 200 mB = 1 份} 换算成 mB。
 * 改写后把配方 id 的命名空间从 {@code mekanism:} 换成本模组，原 id 删除。</p>
 */
public final class MekRecipeOverrides {

    private static final String MEK_NAMESPACE = "mekanism";
    private static final String OUR_NAMESPACE = "mekanism_processing_line_extension";

    /** processing/<ore>/<dust|clump|shard|slurry/dirty>/from_<ore|raw_ore|raw_block> */
    private static final Pattern TARGET = Pattern.compile(
            "^processing/([^/]+)/(dust|clump|shard|slurry/dirty)/from_(ore|raw_ore|raw_block)$");

    /** 最近一次加载时 iron 的改写结果摘要（自检用） */
    public static volatile String lastSummary = "(未运行)";

    /** 最近一次再处理配方覆写摘要（selftest 用） */
    public static volatile String lastReprocessingSummary = "";

    public static Map<ResourceLocation, JsonElement> transform(Map<ResourceLocation, JsonElement> original) {
        Map<ResourceLocation, JsonElement> result = new LinkedHashMap<>(original);
        int changed = 0;
        StringBuilder summary = new StringBuilder();
        Set<String> overriddenInputs = new HashSet<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : new ArrayList<>(original.entrySet())) {
            ResourceLocation id = entry.getKey();
            if (!MEK_NAMESPACE.equals(id.getNamespace())) {
                continue;
            }
            Matcher matcher = TARGET.matcher(id.getPath());
            if (!matcher.matches()) {
                continue;
            }
            String kind = matcher.group(2);
            String variant = matcher.group(3);
            String ore = matcher.group(1);
            if (!MPPLConfig.isOreEnabled(ore)) {
                // 不在矿物辞典内的矿：保留来源模组原有配方，本模组不覆写、不注册。
                continue;
            }
            long rawMultiplier = switch (kind) {
                case "dust" -> MPPLConfig.enrichingMultiplier();
                case "clump" -> MPPLConfig.purifyingMultiplier();
                case "shard" -> MPPLConfig.injectingMultiplier();
                case "slurry/dirty" -> MPPLConfig.dissolvingMultiplier();
                default -> 1L;
            };
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject json = element.getAsJsonObject().deepCopy();
            if (rawMultiplier <= 0L) {
                // 系数为 0：移除原矿/粗矿/粗矿块配方，且不生成新配方；标记 signature 使
                // alltheores 的平行重复配方一并移除。中间产物配方（from_shard/from_crystal 等）
                // 不经过 TARGET，仍保留。
                result.remove(id);
                overriddenInputs.add(signature(json));
                continue;
            }
            if (!rewrite(json, kind, variant)) {
                continue;
            }
            if ("iron".equals(matcher.group(1))) {
                JsonObject output = json.getAsJsonObject("output");
                if (output != null) {
                    summary.append(kind).append('/').append(variant).append('=')
                            .append(output.has("count") ? output.get("count").getAsString()
                                    : output.has("amount") ? output.get("amount").getAsString() + "mB" : "?")
                            .append(' ');
                }
            }
            overriddenInputs.add(signature(json));
            result.remove(id);
            result.put(ResourceLocation.fromNamespaceAndPath(OUR_NAMESPACE, id.getPath()), json);
            changed++;
        }
        // 去重：alltheores 给原版矿（iron/copper/gold 等）复刻了一套平行的加工配方（同机器 + 同输入 tag），
        // 例如「1 粗矿 → 2 个 alltheores clump」，会绕过倍矿系数。删掉这些重复配方，只保留本模组覆写后的那一条。
        int removedDuplicates = 0;
        for (Map.Entry<ResourceLocation, JsonElement> entry : new ArrayList<>(result.entrySet())) {
            ResourceLocation id = entry.getKey();
            if (!"alltheores".equals(id.getNamespace()) || !id.getPath().startsWith("processing/")) {
                continue;
            }
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject json = element.getAsJsonObject();
            if (!isOreMachineType(json)) {
                continue;
            }
            if (overriddenInputs.contains(signature(json))) {
                result.remove(id);
                removedDuplicates++;
            }
        }
        int reprocessed = overrideReprocessing(result);
        int adsorptionChanged = overrideAdsorption(result);
        int pelletChanged = overridePellet(result);
        if (changed > 0) {
            lastSummary = summary.toString().trim();
            MPPLMod.LOGGER.info("[mppl] 已覆写 {} 条 Mekanism 倍矿配方并移除 {} 条重复配方（来源改为 {}；enrich={} purify={} inject={} dissolve={}）",
                    changed, removedDuplicates, OUR_NAMESPACE, MPPLConfig.enrichingMultiplier(),
                    MPPLConfig.purifyingMultiplier(), MPPLConfig.injectingMultiplier(), MPPLConfig.dissolvingMultiplier());
        }
        return result;
    }

    /**
     * Adsorption integration: remove MekanismElements' legacy dirty seawater recipes (the seven
     * ore-specific dirty recipes; non-ore beryllium/iodine/nitrogen recipes stay), and apply the
     * configured M_s to our own seawater recipes. The latter are generated with a base 200 mB so
     * recipe reloads/config changes scale the catalyst output without rerunning datagen.
     */
    private static int overrideAdsorption(Map<ResourceLocation, JsonElement> result) {
        int changed = 0;
        long multiplier = MPPLConfig.adsorptionMultiplier();
        for (Map.Entry<ResourceLocation, JsonElement> entry : new ArrayList<>(result.entrySet())) {
            ResourceLocation id = entry.getKey();
            if ("mekanismelements".equals(id.getNamespace())
                    && id.getPath().startsWith("adsorption/dirty_")) {
                result.remove(id);
                changed++;
                continue;
            }
            if (!OUR_NAMESPACE.equals(id.getNamespace())
                    || !id.getPath().startsWith("adsorption/seawater/")
                    || !entry.getValue().isJsonObject()) {
                continue;
            }
            if (multiplier <= 0L) {
                result.remove(id);
                changed++;
                continue;
            }
            JsonObject json = entry.getValue().getAsJsonObject().deepCopy();
            if (json.has("output") && json.get("output").isJsonObject()) {
                JsonObject output = json.getAsJsonObject("output");
                if (output.has("amount")) {
                    output.addProperty("amount", 200L * multiplier);
                    result.put(id, json);
                    changed++;
                }
            }
        }
        return changed;
    }


    /** 额外矿种：{矿名, 输出粉物品, 输出粉所在模组（用 | 分隔表示 OR；本模组自有矿留空）。与已有 7 条合共 56 条 */
    private static final String[][] EXTRA_REPROCESSING_ORES = {
            {"allthemodium", "allthemodium:allthemodium_dust", "allthemodium"},
            {"aluminum", "alltheores:aluminum_dust", "alltheores"},
            {"iridium", "alltheores:iridium_dust", "alltheores"},
            {"naquadah", "mekanism_extras:dust_naquadah", "mekanism_extras"},
            {"nickel", "alltheores:nickel_dust", "alltheores"},
            {"platinum", "alltheores:platinum_dust", "alltheores"},
            {"silver", "alltheores:silver_dust", "alltheores"},
            {"zinc", "alltheores:zinc_dust", "alltheores"},
            {"unobtainium", "allthemodium:unobtainium_dust", "allthemodium"},
            {"vibranium", "allthemodium:vibranium_dust", "allthemodium"},
            // Ad Astra 新矿：使用本模组注册的原生污浊粉/粉
            {"desh", "mekanism_processing_line_extension:dust_desh", "ad_astra"},
            {"calorite", "mekanism_processing_line_extension:dust_calorite", "ad_astra"},
            {"ostrum", "mekanism_processing_line_extension:dust_ostrum", "ad_astra"},
            // 新测试实例适配：35 种（mod 列用 | 表示 OR；输出本模组 dust）
            {"abyssium", "mekanism_processing_line_extension:dust_abyssium", "adastraplanets"},
            {"albedon", "mekanism_processing_line_extension:dust_albedon", "adastraplanets"},
            {"antimony", "mekanism_processing_line_extension:dust_antimony", "modern_industrialization"},
            {"aurorium", "mekanism_processing_line_extension:dust_aurorium", "adastraplanets"},
            {"azurane", "mekanism_processing_line_extension:dust_azurane", "adastraplanets"},
            {"azure_silver", "mekanism_processing_line_extension:dust_azure_silver", "silentgear"},
            {"cassinium", "mekanism_processing_line_extension:dust_cassinium", "adastraplanets"},
            {"chasmal", "mekanism_processing_line_extension:dust_chasmal", "adastraplanets"},
            {"cloggrum", "mekanism_processing_line_extension:dust_cloggrum", "undergarden"},
            {"cobalt", "mekanism_processing_line_extension:dust_cobalt", ""},
            {"cordium", "mekanism_processing_line_extension:dust_cordium", "adastraplanets"},
            {"crimson_iron", "mekanism_processing_line_extension:dust_crimson_iron", "silentgear"},
            {"deepsilver", "mekanism_processing_line_extension:dust_deepsilver", "eternal_starlight"},
            {"eonyx", "mekanism_processing_line_extension:dust_eonyx", "adastraplanets"},
            {"ferrolith", "mekanism_processing_line_extension:dust_ferrolith", "adastraplanets"},
            {"froststeel", "mekanism_processing_line_extension:dust_froststeel", "undergarden"},
            {"helionite", "mekanism_processing_line_extension:dust_helionite", "adastraplanets"},
            {"hellforged", "mekanism_processing_line_extension:dust_hellforged", "neovitae"},
            {"iesnium", "mekanism_processing_line_extension:dust_iesnium", "occultism"},
            {"igneum", "mekanism_processing_line_extension:dust_igneum", "adastraplanets"},
            {"mordrine", "mekanism_processing_line_extension:dust_mordrine", "adastraplanets"},
            {"mosaicon", "mekanism_processing_line_extension:dust_mosaicon", "adastraplanets"},
            {"nitralis", "mekanism_processing_line_extension:dust_nitralis", "adastraplanets"},
            {"nivalum", "mekanism_processing_line_extension:dust_nivalum", "adastraplanets"},
            {"obscurex", "mekanism_processing_line_extension:dust_obscurex", "adastraplanets"},
            {"pallorite", "mekanism_processing_line_extension:dust_pallorite", "adastraplanets"},
            {"replica", "mekanism_processing_line_extension:dust_replica", "replication"},
            {"shardex", "mekanism_processing_line_extension:dust_shardex", "adastraplanets"},
            {"starmetal", "mekanism_processing_line_extension:dust_starmetal", "astralsorcery"},
            {"stormium", "mekanism_processing_line_extension:dust_stormium", "adastraplanets"},
            {"tempestine", "mekanism_processing_line_extension:dust_tempestine", "adastraplanets"},
            {"tholinar", "mekanism_processing_line_extension:dust_tholinar", "adastraplanets"},
            {"titanium", "mekanism_processing_line_extension:dust_titanium", "anvilcraft"},
            {"tungsten", "mekanism_processing_line_extension:dust_tungsten", "anvilcraft|neoecoae"},
            {"umbrite", "mekanism_processing_line_extension:dust_umbrite", "adastraplanets"},
            {"vesperine", "mekanism_processing_line_extension:dust_vesperine", "adastraplanets"},
    };

    /** Apply the pellet ratio to this mod's nucleosynthesizing recipes at recipe load. */
    private static int overridePellet(Map<ResourceLocation, JsonElement> result) {
        long ratio = MPPLConfig.pelletRatio();
        int changed = 0;
        for (Map.Entry<ResourceLocation, JsonElement> entry : new ArrayList<>(result.entrySet())) {
            ResourceLocation id = entry.getKey();
            if (!OUR_NAMESPACE.equals(id.getNamespace()) || !id.getPath().startsWith("processing/pellet/")) {
                continue;
            }
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject json = element.getAsJsonObject();
            if (!json.has("type") || !"mekanism:nucleosynthesizing".equals(json.get("type").getAsString())) {
                continue;
            }
            JsonObject output = json.getAsJsonObject("output");
            if (output == null) {
                continue;
            }
            long count = Math.max(0L, Math.min(Integer.MAX_VALUE, ratio));
            if (count <= 0L) {
                result.remove(id);
            } else {
                output.addProperty("count", count);
            }
            changed++;
        }
        return changed;
    }

    /**
     * 无限矿石再处理（mekanismelements:infinity_ore_reprocessing）：共 56 种矿（污浊粉 → 粉；其中 Ad Astra 3 种、其余新适配 36 种，含钴）。
     * <ul>
     *   <li>已有的 7 条（iron/copper/gold/lead/tin/osmium/uranium）覆写：输入统一为
     *       {@code c:dirty_dusts/<ore>} tag，催化剂 9500 → 1000 mB 气态海水，输出含卤矿物粉数量 = 再处理系数；</li>
     *   <li>其余 48 种（allthemodium/aluminum/iridium/naquadah/nickel/platinum/silver/unobtainium/vibranium/zinc/desh/calorite/ostrum + 新适配 35 种）
     *       直接注入同类型配方（tag 输入 + 1000 mB 气态海水 + 含卤矿物粉 × 再处理系数），
     *       带 {@code neoforge:mod_loaded} 条件（输出含卤矿物粉为本模组物品）。</li>
     * </ul>
     * 配方 id 统一改到本模组命名空间 {@code infinity_ore_reprocessing/dirty_<ore>}，配方类型保持不变。
     */
    /** 当前环境下预期会加载的再处理配方数（基础 7 条 + 条件满足的额外矿）。用于 selftest。 */
    public static int expectedReprocessingRecipeCount() {
        if (MPPLConfig.reprocessingRatio() <= 0L) {
            return 0;
        }
        int count = 7;
        for (String[] extra : EXTRA_REPROCESSING_ORES) {
            com.mppl.content.OreKind kind = com.mppl.content.OreKind.byId(extra[0]);
            if (kind != null && kind.isSelfFallback()) {
                if (kind.usesOwnSeries()) {
                    count++;
                }
                continue;
            }
            if (extra[2].isEmpty()) {
                // 本模组自有矿（无来源模组条件）。
                count++;
                continue;
            }
            for (String mod : extra[2].split("\\|")) {
                if (net.neoforged.fml.ModList.get().isLoaded(mod)) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static int overrideReprocessing(Map<ResourceLocation, JsonElement> result) {
        int count = 0;
        long multiplier = com.mppl.MPPLConfig.reprocessingRatio();
        String summary = "";
        java.util.Set<String> handled = new java.util.HashSet<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : new ArrayList<>(result.entrySet())) {
            ResourceLocation id = entry.getKey();
            if (OUR_NAMESPACE.equals(id.getNamespace())) {
                continue;
            }
            JsonElement element = entry.getValue();
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject json = element.getAsJsonObject().deepCopy();
            if (!json.has("type") || !"mekanismelements:infinity_ore_reprocessing".equals(json.get("type").getAsString())) {
                continue;
            }
            if (!json.has("item_input") || !json.get("item_input").isJsonObject()) {
                continue;
            }
            JsonObject itemInput = json.getAsJsonObject("item_input");
            String ident = itemInput.has("item") ? itemInput.get("item").getAsString()
                    : itemInput.has("tag") ? itemInput.get("tag").getAsString() : "";
            String ore = null;
            if (ident.startsWith("c:dirty_dusts/")) {
                ore = ident.substring("c:dirty_dusts/".length());
            } else {
                String path = ident.contains(":") ? ident.substring(ident.indexOf(':') + 1) : ident;
                if (path.startsWith("dirty_dust_")) {
                    ore = path.substring("dirty_dust_".length());
                }
            }
            if (ore == null || ore.isEmpty()) {
                continue;
            }
            if (!MPPLConfig.isOreEnabled(ore)) {
                // 矿物辞典外的矿：保留来源模组原配方，本模组不注入/不覆写。
                continue;
            }
            if (multiplier <= 0L) {
                // 再处理系数为 0：移除原有再处理配方，且不再注入；污浊粉→粉这一步被禁用。
                result.remove(id);
                handled.add(ore);
                count++;
                continue;
            }
            if (!json.has("chemical_input") || !json.get("chemical_input").isJsonObject()) {
                continue;
            }
            // 输入统一为 tag（这样 Mekanism / alltheores 的污浊粉都能用）
            itemInput.remove("item");
            itemInput.addProperty("tag", "c:dirty_dusts/" + ore);
            if (!itemInput.has("count")) {
                itemInput.addProperty("count", 1);
            }
            json.getAsJsonObject("chemical_input").addProperty("amount", 1000L);
            if (json.has("output") && json.get("output").isJsonObject()) {
                JsonObject output = json.getAsJsonObject("output");
                output.addProperty("count", multiplier);
                com.mppl.content.OreKind kind = com.mppl.content.OreKind.byId(ore);
                if (kind != null) {
                    output.remove("tag");
                    output.addProperty("id", halogenDustId(kind));
                }
            }
            if (id.getPath().endsWith("dirty_copper")) {
                summary = "dirty_copper chem=1000 output=" + multiplier;
            }
            result.remove(id);
            result.put(ResourceLocation.fromNamespaceAndPath(OUR_NAMESPACE, id.getPath()), json);
            handled.add(ore);
            count++;
        }
        if (!handled.contains("copper")) {
            // 理论上已有 7 条里必有 copper；这里只在缺省时兜底统计
            summary = "output=" + multiplier;
        }
        for (String[] extra : EXTRA_REPROCESSING_ORES) {
            String ore = extra[0];
            if (!MPPLConfig.isOreEnabled(ore) || multiplier <= 0L || handled.contains(ore)) {
                continue;
            }
            com.mppl.content.OreKind kind = com.mppl.content.OreKind.byId(ore);
            if (kind != null && kind.isSelfFallback() && !kind.usesOwnSeries()) {
                // 外部钨源存在时不重复注册本模组的钨中间产物，也不注入依赖它们的再处理配方。
                continue;
            }
            ResourceLocation newId = ResourceLocation.fromNamespaceAndPath(OUR_NAMESPACE,
                    "infinity_ore_reprocessing/dirty_" + ore);
            if (result.containsKey(newId)) {
                continue;
            }
            JsonObject json = new JsonObject();
            com.google.gson.JsonArray conditions = new com.google.gson.JsonArray();
            if (kind != null && kind.isSelfFallback()) {
                // 保底钨的再处理配方只在没有外部钨源时加载。
                for (String mod : kind.requiredMods()) {
                    JsonObject not = new JsonObject();
                    not.addProperty("type", "neoforge:not");
                    JsonObject loaded = new JsonObject();
                    loaded.addProperty("type", "neoforge:mod_loaded");
                    loaded.addProperty("modid", mod);
                    not.add("value", loaded);
                    conditions.add(not);
                }
            } else if (!extra[2].isEmpty()) {
                String[] mods = extra[2].split("\\|");
                if (mods.length == 1) {
                    JsonObject condition = new JsonObject();
                    condition.addProperty("type", "neoforge:mod_loaded");
                    condition.addProperty("modid", mods[0]);
                    conditions.add(condition);
                } else {
                    JsonObject or = new JsonObject();
                    or.addProperty("type", "neoforge:or");
                    com.google.gson.JsonArray values = new com.google.gson.JsonArray();
                    for (String mod : mods) {
                        JsonObject condition = new JsonObject();
                        condition.addProperty("type", "neoforge:mod_loaded");
                        condition.addProperty("modid", mod);
                        values.add(condition);
                    }
                    or.add("values", values);
                    conditions.add(or);
                }
            }
            json.add("neoforge:conditions", conditions);
            json.addProperty("type", "mekanismelements:infinity_ore_reprocessing");
            JsonObject chemical = new JsonObject();
            chemical.addProperty("amount", 1000L);
            chemical.addProperty("chemical", "mekanismelements:seawater");
            json.add("chemical_input", chemical);
            JsonObject itemInput = new JsonObject();
            itemInput.addProperty("count", 1);
            itemInput.addProperty("tag", "c:dirty_dusts/" + ore);
            json.add("item_input", itemInput);
            JsonObject output = new JsonObject();
            output.addProperty("count", multiplier);
            output.addProperty("id", kind == null ? extra[1] : halogenDustId(kind));
            json.add("output", output);
            result.put(newId, json);
            count++;
        }
        if (count > 0) {
            lastReprocessingSummary = summary;
            MPPLMod.LOGGER.info("[mppl] 已覆写/注入 {} 条无限矿石再处理配方（污浊粉：催化剂 1000mB 气态海水，输出 ×{}）",
                    count, multiplier);
        }
        return count;
    }

    private static String halogenDustId(com.mppl.content.OreKind ore) {
        return OUR_NAMESPACE + ":" + ore.halogenDustName();
    }

    private static boolean isOreMachineType(JsonObject json) {
        if (!json.has("type")) {
            return false;
        }
        String type = json.get("type").getAsString();
        return type.equals("mekanism:enriching") || type.equals("mekanism:purifying")
                || type.equals("mekanism:injecting") || type.equals("mekanism:dissolution");
    }

    /** 配方签名：机器类型 + 输入 identifier（用于识别 alltheores 的平行重复配方，不比较输出物品） */
    private static String signature(JsonObject json) {
        String type = json.has("type") ? json.get("type").getAsString() : "";
        String inputIdent = "?";
        for (String key : new String[]{"item_input", "input"}) {
            if (json.has(key) && json.get(key).isJsonObject()) {
                JsonObject input = json.getAsJsonObject(key);
                if (input.has("tag")) {
                    inputIdent = "tag:" + input.get("tag").getAsString();
                } else if (input.has("item")) {
                    inputIdent = "item:" + input.get("item").getAsString();
                }
                if (!"?".equals(inputIdent)) {
                    break;
                }
            }
        }
        return type + '|' + inputIdent;
    }

    private static boolean rewrite(JsonObject json, String kind, String variant) {
        String expectedType = switch (kind) {
            case "dust" -> "mekanism:enriching";
            case "clump" -> "mekanism:purifying";
            case "shard" -> "mekanism:injecting";
            case "slurry/dirty" -> "mekanism:dissolution";
            default -> null;
        };
        if (expectedType == null || !json.has("type") || !expectedType.equals(json.get("type").getAsString())) {
            return false;
        }
        long multiplier = switch (kind) {
            case "dust" -> MPPLConfig.enrichingMultiplier();
            case "clump" -> MPPLConfig.purifyingMultiplier();
            case "shard" -> MPPLConfig.injectingMultiplier();
            case "slurry/dirty" -> MPPLConfig.dissolvingMultiplier();
            default -> 1L;
        };
        long factor = switch (variant) {
            case "ore" -> 1L;
            case "raw_ore" -> 2L;
            case "raw_block" -> 6L;
            default -> -1L;
        };
        if (factor < 0) {
            return false;
        }
        setInputCount(json, "raw_ore".equals(variant) ? 3 : 1);
        JsonObject output = json.getAsJsonObject("output");
        if (output == null) {
            return false;
        }
        if ("slurry/dirty".equals(kind)) {
            output.addProperty("amount", factor * multiplier * 200L);
        } else {
            output.addProperty("count", factor * multiplier);
        }
        return true;
    }

    /** 富集（enriching）的输入字段叫 item_input 以外的 input；其它机器叫 item_input。 */
    private static void setInputCount(JsonObject json, int count) {
        for (String key : new String[]{"item_input", "input"}) {
            if (json.has(key) && json.get(key).isJsonObject()) {
                JsonObject input = json.getAsJsonObject(key);
                if (input.has("count")) {
                    input.addProperty("count", count);
                    return;
                }
            }
        }
    }

    private MekRecipeOverrides() {
    }
}
