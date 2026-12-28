package com.mppl.content.module;

import com.mppl.registration.MPPLRegistration;

/**
 * 阶段速度档案。
 *
 * <ul>
 *   <li>{@link #GENERIC}：沿用 {@code MekanismUtils.getTicks} 通用 tick 模型，
 *       速度升级缩短周期，不改变每个批次的并行数；</li>
 *   <li>{@link #WASHING_2N}：洗涤阶段使用 Mekanism 化学洗涤机的原生模型，
 *       周期固定 1 tick，每 tick 操作数乘 {@code 2^速度升级数}；</li>
 *   <li>{@link #ADAPTIVE}：跨阶段通用模块按实际阶段解析为第 6 步
 *       {@link #WASHING_2N}，其余阶段 {@link #GENERIC}（供后续通用模块使用）。</li>
 * </ul>
 */
public enum IntegratedSpeedProfile {
    GENERIC("generic"),
    WASHING_2N("washing"),
    ADAPTIVE("adaptive");

    private final String id;

    IntegratedSpeedProfile(String id) {
        this.id = id;
    }

    public String translationKey() {
        return "module." + MPPLRegistration.MODID + ".speed." + id;
    }

    /** 跨阶段模块按实际阶段选择速度档案；普通档案原样返回。 */
    public IntegratedSpeedProfile resolveForStage(int stage) {
        if (this == ADAPTIVE) {
            return stage == 6 ? WASHING_2N : GENERIC;
        }
        return this;
    }
}
