package com.mppl.recipe.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mppl.MPPLConfig;
import net.neoforged.neoforge.common.conditions.ICondition;

/** 配方条件：指定倍矿系数（scale）不为 0 才加载该配方。 */
public record ScaleEnabledCondition(String scale) implements ICondition {

    public static final MapCodec<ScaleEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(Codec.STRING.fieldOf("scale").forGetter(ScaleEnabledCondition::scale))
                    .apply(instance, ScaleEnabledCondition::new));

    @Override
    public boolean test(ICondition.IContext context) {
        return MPPLConfig.isScaleEnabled(scale);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
