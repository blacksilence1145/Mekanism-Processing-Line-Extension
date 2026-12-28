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
 *
 * <p>2026-12-28 起只有通用模块带等级（tier）。通用模块没有单一阶段，适用于除阶段 2 外的全部阶段；
 * 原型模块只适用于自己的阶段；反质子合成模块只适用于阶段 2。</p>
 */
public record IntegratedModuleSpec(
        String id,
        @Nullable IntegratedModuleStage stage,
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
        if (processes <= 0 || speedProfile == null || kind == null
                || zhName == null || zhName.isBlank() || enName == null || enName.isBlank()) {
            throw new IllegalArgumentException("Invalid module spec: " + id);
        }
        if (kind == IntegratedModuleKind.UNIVERSAL) {
            if (stage != null) {
                throw new IllegalArgumentException("Universal modules must not bind one stage: " + id);
            }
        } else {
            if (stage == null) {
                throw new IllegalArgumentException("Non-universal modules require a stage: " + id);
            }
            if (tier != null) {
                throw new IllegalArgumentException("Only universal modules may have a tier: " + id);
            }
        }
    }

    /** 原型/反质子模块的绑定阶段；通用模块返回 -1。 */
    public int stageNumber() {
        return stage == null ? -1 : stage.number();
    }

    /** 该模块是否可用于指定阶段。通用模块覆盖阶段 1、3–10，但绝不覆盖阶段 2。 */
    public boolean appliesTo(int stageNumber) {
        if (kind == IntegratedModuleKind.UNIVERSAL) {
            return stageNumber >= 1
                    && stageNumber <= 10
                    && stageNumber != IntegratedModuleStage.ANTIPROTON_SYNTHESIS.number();
        }
        return stage != null && stageNumber == stage.number();
    }

    /** 只有带等级的通用模块受来源模组门控；其它模块始终可用。 */
    public boolean isAvailable() {
        return tier == null || tier.isAvailable();
    }

    /** 带等级的通用模块使用等级颜色；通用单机、原型和反质子模块保持默认白色。 */
    public @Nullable TextColor nameColor() {
        return tier == null ? null : tier.nameColor();
    }
}
