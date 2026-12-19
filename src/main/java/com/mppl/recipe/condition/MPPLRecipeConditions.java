package com.mppl.recipe.condition;

import com.mojang.serialization.MapCodec;
import com.mppl.MPPLMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 本模组的配方条件编解码器（矿物辞典 / 倍矿系数开关）。 */
public final class MPPLRecipeConditions {

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, MPPLMod.MODID);

    static {
        CONDITION_CODECS.register("ore_enabled", () -> OreEnabledCondition.CODEC);
        CONDITION_CODECS.register("scale_enabled", () -> ScaleEnabledCondition.CODEC);
    }

    public static void register(IEventBus modBus) {
        CONDITION_CODECS.register(modBus);
    }

    private MPPLRecipeConditions() {
    }
}
