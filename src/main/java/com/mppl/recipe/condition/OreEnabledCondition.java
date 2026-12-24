package com.mppl.recipe.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mppl.MPPLConfig;
import net.neoforged.neoforge.common.conditions.ICondition;

/** 配方条件：矿物 id 在配置的矿物辞典内才加载该配方。 */
public record OreEnabledCondition(String ore) implements ICondition {

    public static final MapCodec<OreEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(Codec.STRING.fieldOf("ore").forGetter(OreEnabledCondition::ore))
                    .apply(instance, OreEnabledCondition::new));

    @Override
    public boolean test(ICondition.IContext context) {
        return MPPLConfig.isOreEnabled(ore);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
