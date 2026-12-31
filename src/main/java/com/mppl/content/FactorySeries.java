package com.mppl.content;

/** 工厂系列：决定方块命名、储罐/能耗配置、配方类型与模型目录。 */
public enum FactorySeries {
    LEACHING("leaching_factory", "浸出工厂", "Leaching Factory"),
    STELLARATOR("cracking_factory", "高能反应工厂", "Cracking Factory"),
    TOKAMAK("plasma_ionizing_factory", "等离子化工厂", "Plasma Ionizing Factory"),
    REPROCESSING("reprocessing_factory", "再处理工厂", "Reprocessing Factory"),
    GRINDING("grinding_factory", "研磨工厂", "Grinding Factory"),
    ADSORPTION("adsorption_factory", "吸附分离工厂", "Adsorption Factory");

    private final String idSuffix;
    private final String zhName;
    private final String enName;

    FactorySeries(String idSuffix, String zhName, String enName) {
        this.idSuffix = idSuffix;
        this.zhName = zhName;
        this.enName = enName;
    }

    public String idSuffix() {
        return idSuffix;
    }

    public String zhName() {
        return zhName;
    }

    public String enName() {
        return enName;
    }

    /** 单体机储罐基础容量配置（工厂 = 该值按等级系数放大） */
    public long tankCapacityBase() {
        return switch (this) {
            case LEACHING -> com.mppl.MPPLConfig.SINGLE_CHAMBER_TANK_CAPACITY.get();
            case STELLARATOR -> com.mppl.MPPLConfig.STELLARATOR_TANK_CAPACITY.get();
            case TOKAMAK -> com.mppl.MPPLConfig.TOKAMAK_TANK_CAPACITY.get();
            case REPROCESSING -> com.mppl.MPPLConfig.REPROCESSING_TANK_CAPACITY.get();
            case GRINDING -> com.mppl.MPPLConfig.SINGLE_CHAMBER_TANK_CAPACITY.get();
            case ADSORPTION -> com.mppl.MPPLConfig.ADSORPTION_FACTORY_TANK_CAPACITY.get();
        };
    }
}
