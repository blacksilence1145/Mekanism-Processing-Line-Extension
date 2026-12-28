package com.mppl.content.module;

import net.minecraft.network.chat.TextColor;
import org.jetbrains.annotations.Nullable;

/**
 * 一个处理模块物品的静态规格。
 *
 * <p>处理模块是独立于工厂方块 / {@code ExtractingTier} 的物品；它没有升级、能量、内部槽位或方块实体。
 * {@code processes} 是单个模块的基准线程数（用户可见名称）；模块槽内的数量另行统计。
 * 一体机用全局最小值计算“伪多线程”逻辑线程数和缓存，实际并行仍按全局最低模块数量。
 * 模块的物品 ID、NBT 和槽位映射保持兼容。</p>
 */
public record IntegratedModuleSpec(
        String id,
        IntegratedModuleStage stage,
        int processes,
        IntegratedSpeedProfile speedProfile,
        IntegratedModuleKind kind,
        @Nullable IntegratedModuleTier tier,
        String zhName,
        String enName) {

    public static final int MAX_STACK = 64;

    public IntegratedModuleSpec {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Module id must not be blank");
        }
        if (stage == null || processes <= 0 || speedProfile == null || kind == null
                || zhName == null || zhName.isBlank() || enName == null || enName.isBlank()) {
            throw new IllegalArgumentException("Invalid module spec: " + id);
        }
        if ((kind == IntegratedModuleKind.FACTORY) != (tier != null)) {
            throw new IllegalArgumentException("Factory modules require a tier and other modules must not have one: " + id);
        }
    }

    public int stageNumber() {
        return stage.number();
    }

    /** 处理模块只适用于自己的阶段；第 2 阶段仍由反质子合成模块独占。 */
    public boolean appliesTo(int stageNumber) {
        return stageNumber == stage.number();
    }

    /** Factory modules follow their tier's source-mod gate; other module kinds are always available. */
    public boolean isAvailable() {
        return tier == null || tier.isAvailable();
    }

    /** 工厂模块返回等级颜色；单机与反质子模块保持默认白色。 */
    public @Nullable TextColor nameColor() {
        return tier == null ? null : tier.nameColor();
    }
}
