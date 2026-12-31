package com.mppl.recipe.async;

/** 化学品异步处理工厂的固定结构参数。 */
public final class AsyncProcessingConstants {

    /** 输入化学品罐数量。方案的叶子原料种类不能超过它。 */
    public static final int INPUT_TANKS = 10;
    /** 内部中间体罐数量（最多支持 10 个）。 */
    public static final int INTERMEDIATE_TANKS = 10;
    /** 默认 worker 容量；实际容量由 chemicalAsyncWorkerCapacity 配置，最多 1024。 */
    public static final int VIRTUAL_PROCESSES = 64;

    private AsyncProcessingConstants() {
    }
}
