package com.mppl.api.v1;

/** Public machine series identifiers. */
public enum MachineSeries {
    LEACHING("leaching"),
    STELLARATOR("stellarator"),
    TOKAMAK("tokamak"),
    REPROCESSING("reprocessing"),
    GRINDING("grinding"),
    ADSORPTION("adsorption");

    private final String id;

    MachineSeries(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String targetId() {
        return MPPLApi.MODID + ":" + id;
    }
}
