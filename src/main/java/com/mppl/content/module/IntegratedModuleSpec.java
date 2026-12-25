package com.mppl.content.module;

import net.minecraft.network.chat.TextColor;
import org.jetbrains.annotations.Nullable;

/**
 * 一个处理模块物品的静态规格。
 *
 * <p>处理模块是独立于工厂方块 / {@code ExtractingTier} 的物品；它没有升级、能量、内部槽位或方块实体。
 * {@code processes} 是一个模块提供的基础并行数，槽内数量由一体机在运行时相乘。</p>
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
        if ((kind == IntegratedModuleKind.ADMIN) != (stage == IntegratedModuleStage.ALL_STAGES)) {
            throw new IllegalArgumentException("Only the admin protocol may target all stages: " + id);
        }
    }

    public int stageNumber() {
        return stage.number();
    }

    /** 管理员协议适用于任意阶段；其余模块只适用于自己的阶段。 */
    public boolean appliesTo(int stageNumber) {
        return stage == IntegratedModuleStage.ALL_STAGES || stageNumber == stage.number();
    }

    public boolean isAllStages() {
        return stage == IntegratedModuleStage.ALL_STAGES;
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
