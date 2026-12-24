package com.mppl.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 可选的 Mystical Agriculture 精华合成配方。 */
public final class MPPLMysticalAgricultureRecipeProvider implements DataProvider {

    private final PackOutput output;

    public MPPLMysticalAgricultureRecipeProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        PackOutput.PathProvider recipePath = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        futures.add(write(cache, recipePath, "crafting/mystical_agriculture/tungsten_ingot_from_essence",
                ring("mysticalagriculture:tungsten_essence", "mekanism_processing_line_extension:tungsten_ingot", 8)));
        futures.add(write(cache, recipePath, "crafting/mystical_agriculture/sandleaf_from_essence",
                ring("mysticalagriculture:sandleaf_essence", "mekanism_processing_line_extension:sandleaf", 16)));
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private static CompletableFuture<?> write(CachedOutput cache, PackOutput.PathProvider path,
                                              String id, JsonObject json) {
        return DataProvider.saveStable(cache, json,
                path.json(ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, id)));
    }

    @Override
    public String getName() {
        return "MPPL Mystical Agriculture recipes";
    }

    private static JsonObject ring(String essence, String result, int count) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        JsonArray pattern = new JsonArray();
        pattern.add("EEE");
        pattern.add("E E");
        pattern.add("EEE");
        json.add("pattern", pattern);
        JsonObject key = new JsonObject();
        JsonObject essenceItem = new JsonObject();
        essenceItem.addProperty("item", essence);
        key.add("E", essenceItem);
        json.add("key", key);
        JsonObject output = new JsonObject();
        output.addProperty("count", count);
        output.addProperty("id", result);
        json.add("result", output);
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", "mysticalagriculture");
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        json.add("neoforge:conditions", conditions);
        return json;
    }
}
