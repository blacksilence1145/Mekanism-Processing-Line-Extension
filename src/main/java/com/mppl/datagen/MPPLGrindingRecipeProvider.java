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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 1.2.0 研磨配方与致密粉富集配方数据生成。
 *
 * <p>研磨：{@code main_input = c:halogen_remaining_dusts/<ore>}、{@code extra_input = c:dusts/sandleaf}、
 * {@code output = dense_<ore>_dust}，基准数量 1；运行时由 {@code grindingMultiplier} 放大。
 * 致密粉不再烧炼成锭，而是在 Mekanism 富集仓中 1:1 富集成对应 {@code c:dusts/<ore>}。</p>
 */
public final class MPPLGrindingRecipeProvider implements DataProvider {

    private final PackOutput output;

    public MPPLGrindingRecipeProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        PackOutput.PathProvider recipePath = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (OreKind ore : OreKind.values()) {
            String id = ore.id();
            futures.add(write(cache, recipePath, "grinding/" + id, grinding(ore)));
            futures.add(write(cache, recipePath, "grinding/" + id + "/dust/from_dense_dust",
                    denseDustEnriching(ore)));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path,
                                              String id, JsonObject json) {
        return DataProvider.saveStable(cache, json,
                path.json(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, id)));
    }

    private static JsonObject grinding(OreKind ore) {
        JsonObject json = new JsonObject();
        json.addProperty("type", MPPLRegistration.MODID + ":grinding");
        json.add("main_input", tagIngredient("c:halogen_remaining_dusts/" + ore.id(), 1));
        json.add("extra_input", tagIngredient("c:dusts/sandleaf", 1));
        json.add("output", itemOutput(MPPLRegistration.MODID, ore.denseDustName(), 1));
        JsonArray conditions = baseConditions(ore);
        conditions.add(scaleCondition("reprocessing"));
        json.add("neoforge:conditions", conditions);
        return json;
    }

    private static JsonObject denseDustEnriching(OreKind ore) {
        JsonObject json = new JsonObject();
        json.addProperty("type", MPPLRegistration.MODID + ":tag_enriching");
        json.add("input", tagIngredient("c:dense_dusts/" + ore.id(), 1));
        json.add("output", tagIngredient("c:dusts/" + ore.id(), 1));
        json.addProperty("scale", "dense_dust_enriching");
        JsonArray conditions = oreConditions(ore);
        conditions.add(scaleCondition("dense_dust_enriching"));
        conditions.add(scaleCondition("grinding"));
        json.add("neoforge:conditions", conditions);
        return json;
    }

    private static JsonArray oreConditions(OreKind ore) {
        JsonArray conditions = new JsonArray();
        conditions.add(oreEnabled(ore));
        if (!ore.isSelfFallback() && !ore.requiredMods().isEmpty()) {
            if (ore.requiredMods().size() == 1) {
                conditions.add(modLoaded(ore.requiredMods().get(0)));
            } else {
                JsonObject or = new JsonObject();
                or.addProperty("type", "neoforge:or");
                JsonArray values = new JsonArray();
                for (String mod : new LinkedHashSet<>(ore.requiredMods())) {
                    values.add(modLoaded(mod));
                }
                or.add("values", values);
                conditions.add(or);
            }
        }
        return conditions;
    }

    private static JsonArray baseConditions(OreKind ore) {
        JsonArray conditions = oreConditions(ore);
        conditions.add(scaleCondition("grinding"));
        return conditions;
    }

    private static JsonObject oreEnabled(OreKind ore) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", MPPLRegistration.MODID + ":ore_enabled");
        condition.addProperty("ore", ore.id());
        return condition;
    }

    private static JsonObject scaleCondition(String scale) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", MPPLRegistration.MODID + ":scale_enabled");
        condition.addProperty("scale", scale);
        return condition;
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        return condition;
    }

    private static JsonObject tagIngredient(String tag, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("count", count);
        json.addProperty("tag", tag);
        return json;
    }

    private static JsonObject itemOutput(String namespace, String id, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("count", count);
        json.addProperty("id", namespace + ":" + id);
        return json;
    }

    @Override
    public String getName() {
        return "MPPL Grinding Recipes";
    }
}
