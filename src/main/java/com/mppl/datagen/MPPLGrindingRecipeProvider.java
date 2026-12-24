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
 * 1.2.0 研磨配方与致密粉烧炼配方数据生成。
 *
 * <p>研磨：{@code main_input = c:dusts/<ore>}、{@code extra_input = c:dusts/sandleaf}、
 * {@code output = dense_<ore>_dust}，基准数量 1；运行时由 {@code grindingMultiplier} 放大。
 * 致密粉可用熔炉/高炉烧成对应矿锭，按锭提供者优先级生成条件变体。</p>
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
            if (ore.isSelfFallback()) {
                addSelfFallbackCooking(cache, recipePath, futures, ore);
            } else {
                List<String> providers = new ArrayList<>();
                if (!ore.ingotProviders().isEmpty()) {
                    providers.addAll(ore.ingotProviders());
                } else {
                    providers.add(ore.primaryIngotItem());
                }
                addCookingVariants(cache, recipePath, futures, ore, providers);
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static void addSelfFallbackCooking(CachedOutput cache, PackOutput.PathProvider recipePath,
                                               List<CompletableFuture<?>> futures, OreKind ore) {
        List<String> providers = List.of("neoecoae:tungsten_ingot", "anvilcraft:tungsten_ingot",
                MPPLRegistration.MODID + ":tungsten_ingot");
        for (int index = 0; index < providers.size(); index++) {
            String provider = providers.get(index);
            String suffix = index == 0 ? "" : "_" + provider.substring(0, provider.indexOf(':'));
            futures.add(write(cache, recipePath,
                    "grinding/" + ore.id() + "/ingot/from_dense_dust_smelting" + suffix,
                    cooking(ore, "minecraft:smelting", 200, provider, index, providers)));
            futures.add(write(cache, recipePath,
                    "grinding/" + ore.id() + "/ingot/from_dense_dust_blasting" + suffix,
                    cooking(ore, "minecraft:blasting", 100, provider, index, providers)));
        }
    }

    private static void addCookingVariants(CachedOutput cache, PackOutput.PathProvider recipePath,
                                           List<CompletableFuture<?>> futures, OreKind ore,
                                           List<String> providers) {
        for (int index = 0; index < providers.size(); index++) {
            String provider = providers.get(index);
            String suffix = index == 0 ? "" : "_" + provider.substring(0, provider.indexOf(':'));
            futures.add(write(cache, recipePath,
                    "grinding/" + ore.id() + "/ingot/from_dense_dust_smelting" + suffix,
                    cooking(ore, "minecraft:smelting", 200, provider, index, providers)));
            futures.add(write(cache, recipePath,
                    "grinding/" + ore.id() + "/ingot/from_dense_dust_blasting" + suffix,
                    cooking(ore, "minecraft:blasting", 100, provider, index, providers)));
        }
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path,
                                              String id, JsonObject json) {
        return DataProvider.saveStable(cache, json,
                path.json(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, id)));
    }

    private static JsonObject grinding(OreKind ore) {
        JsonObject json = new JsonObject();
        json.addProperty("type", MPPLRegistration.MODID + ":grinding");
        json.add("main_input", tagIngredient("c:dusts/" + ore.id(), 1));
        json.add("extra_input", tagIngredient("c:dusts/sandleaf", 1));
        json.add("output", itemOutput(MPPLRegistration.MODID, ore.denseDustName(), 1));
        json.add("neoforge:conditions", baseConditions(ore));
        return json;
    }

    private static JsonObject cooking(OreKind ore, String type, int time, String provider,
                                      int providerIndex, List<String> providers) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        json.addProperty("category", "misc");
        json.addProperty("cookingtime", time);
        json.addProperty("experience", 0.35);
        json.add("ingredient", tagIngredient("c:dense_dusts/" + ore.id(), 1));
        int colon = provider.indexOf(':');
        json.add("result", itemOutput(provider.substring(0, colon), provider.substring(colon + 1), 1));
        JsonArray conditions = baseConditions(ore);
        if (ore.isSelfFallback()) {
            for (int higher = 0; higher < providerIndex; higher++) {
                conditions.add(not(modLoaded(providers.get(higher).substring(0,
                        providers.get(higher).indexOf(':')))));
            }
            String providerNamespace = provider.substring(0, colon);
            if (!MPPLRegistration.MODID.equals(providerNamespace)) {
                // 保底锭来自本模组；外部锭分别要求对应提供者存在。
                String providerMod = providerNamespace;
                if (providerNamespace.equals("neoecoae") || providerNamespace.equals("anvilcraft")) {
                    conditions.add(modLoaded(providerMod));
                }
            } else {
                // 本模组保底锭要求 AnvilCraft/NeoECOAE 都不存在。
                conditions.add(not(modLoaded("neoecoae")));
                conditions.add(not(modLoaded("anvilcraft")));
            }
        } else {
            String providerMod = provider.substring(0, colon);
            if (!providerMod.equals("minecraft")) {
                conditions.add(modLoaded(providerMod));
            }
            for (int higher = 0; higher < providerIndex; higher++) {
                String higherMod = providers.get(higher).substring(0, providers.get(higher).indexOf(':'));
                conditions.add(not(modLoaded(higherMod)));
            }
        }
        json.add("neoforge:conditions", conditions);
        return json;
    }

    private static JsonArray baseConditions(OreKind ore) {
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
        JsonObject scale = new JsonObject();
        scale.addProperty("type", MPPLRegistration.MODID + ":scale_enabled");
        scale.addProperty("scale", "grinding");
        conditions.add(scale);
        return conditions;
    }

    private static JsonObject oreEnabled(OreKind ore) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", MPPLRegistration.MODID + ":ore_enabled");
        condition.addProperty("ore", ore.id());
        return condition;
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        return condition;
    }

    private static JsonObject not(JsonObject value) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:not");
        condition.add("value", value);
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
