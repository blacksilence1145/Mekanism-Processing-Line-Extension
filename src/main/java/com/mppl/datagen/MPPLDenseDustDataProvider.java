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
 * 致密粉方块的全矿种资源。
 *
 * <p>注册阶段会按来源模组过滤矿石，但数据生成环境不一定加载全部来源模组；因此这里
 * 为全部 {@link OreKind} 生成方块状态、方块/物品模型和掉落表。存在来源模组时对应
 * 方块才会在运行时注册，未注册矿石的资源不会加载。</p>
 */
public final class MPPLDenseDustDataProvider implements DataProvider {

    private final PackOutput output;

    public MPPLDenseDustDataProvider(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        PackOutput.PathProvider blockstates =
                output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "blockstates");
        PackOutput.PathProvider blockModels =
                output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/block");
        PackOutput.PathProvider itemModels =
                output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
        PackOutput.PathProvider loot =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "loot_table/blocks");
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (OreKind ore : OreKind.values()) {
            String name = ore.denseDustName();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, name);
            ResourceLocation model = ResourceLocation.fromNamespaceAndPath(
                    MPPLRegistration.MODID, "block/" + name);
            futures.add(DataProvider.saveStable(cache, blockstate(model), blockstates.json(id)));
            futures.add(DataProvider.saveStable(cache, blockModel(name), blockModels.json(id)));
            futures.add(DataProvider.saveStable(cache, itemModel(model), itemModels.json(id)));
            futures.add(DataProvider.saveStable(cache, lootTable(id), loot.json(id)));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    @Override
    public String getName() {
        return "MPPL dense dust block resources";
    }

    private static JsonObject blockstate(ResourceLocation model) {
        JsonObject root = new JsonObject();
        JsonObject variants = new JsonObject();
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        variants.add("", variant);
        root.add("variants", variants);
        return root;
    }

    private static JsonObject blockModel(String name) {
        JsonObject root = new JsonObject();
        root.addProperty("parent", "minecraft:block/cube_all");
        JsonObject textures = new JsonObject();
        textures.addProperty("all", MPPLRegistration.MODID + ":block/dense_dust/" + name);
        root.add("textures", textures);
        return root;
    }

    private static JsonObject itemModel(ResourceLocation model) {
        JsonObject root = new JsonObject();
        root.addProperty("parent", model.toString());
        return root;
    }

    private static JsonObject lootTable(ResourceLocation id) {
        JsonObject root = new JsonObject();
        root.addProperty("type", "minecraft:block");
        JsonArray pools = new JsonArray();
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1.0D);
        pool.addProperty("bonus_rolls", 0.0D);
        JsonArray conditions = new JsonArray();
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:survives_explosion");
        conditions.add(condition);
        pool.add("conditions", conditions);
        JsonArray entries = new JsonArray();
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", id.toString());
        entries.add(entry);
        pool.add("entries", entries);
        pools.add(pool);
        root.add("pools", pools);
        root.addProperty("random_sequence", id.getNamespace() + ":blocks/" + id.getPath());
        return root;
    }
}
