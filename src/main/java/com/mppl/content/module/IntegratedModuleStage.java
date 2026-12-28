package com.mppl.content.module;

import com.mppl.registration.MPPLRegistration;

/**
 * 处理模块对应的处理阶段。
 *
 * <p>这个枚举是一体机模块体系自己的阶段词汇表，不读取 {@code ExtractingTier}、
 * 工厂方块或任何外部模组的等级枚举。阶段编号与一体机流水线的 1..10 保持一致。</p>
 */
public enum IntegratedModuleStage {
    PLASMA_IONIZING(1, "plasma_ionizing", "等离子化", "Plasma Ionizing"),
    ANTIPROTON_SYNTHESIS(2, "antiproton_synthesis", "反质子合成", "Antiproton Synthesis"),
    CRACKING(3, "cracking", "高能反应", "Cracking"),
    LEACHING(4, "leaching", "浸出", "Leaching"),
    DISSOLVING(5, "dissolving", "溶解", "Dissolving"),
    WASHING(6, "washing", "洗涤", "Washing"),
    CRYSTALLIZING(7, "crystallizing", "结晶", "Crystallizing"),
    INJECTING(8, "injecting", "压射", "Injecting"),
    PURIFYING(9, "purifying", "提纯", "Purifying"),
    CRUSHING(10, "crushing", "粉碎", "Crushing");

    private final int number;
    private final String id;
    private final String zhName;
    private final String enName;

    IntegratedModuleStage(int number, String id, String zhName, String enName) {
        this.number = number;
        this.id = id;
        this.zhName = zhName;
        this.enName = enName;
    }

    public int number() {
        return number;
    }

    /** 与工厂类型一致的逻辑 id，例如 washing / dissolving / plasma_ionizing。 */
    public String id() {
        return id;
    }

    public String zhName() {
        return zhName;
    }

    public String enName() {
        return enName;
    }

    public String translationKey() {
        return "module." + MPPLRegistration.MODID + ".stage." + number;
    }

    /** 第 2 阶段由 4 个反质子合成模块独占。 */
    public boolean hasFactoryModules() {
        return this != ANTIPROTON_SYNTHESIS;
    }

    public static IntegratedModuleStage byNumber(int number) {
        for (IntegratedModuleStage stage : values()) {
            if (stage.number == number) {
                return stage;
            }
        }
        throw new IllegalArgumentException("Unknown integrated module stage: " + number);
    }
}
