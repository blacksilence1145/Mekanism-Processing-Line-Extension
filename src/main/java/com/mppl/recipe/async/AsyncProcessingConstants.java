package com.mppl.recipe.async;

/** 化学品异步处理工厂的固定结构参数。 */
public final class AsyncProcessingConstants {

    /** 输入化学品罐数量。方案的叶子原料种类不能超过它。 */
    public static final int INPUT_TANKS = 10;
    /** 内部中间体罐数量。 */
    public static final int INTERMEDIATE_TANKS = 5;
    /** 并行虚拟灌注机进程数量（K）。 */
    public static final int VIRTUAL_PROCESSES = 4;

    private AsyncProcessingConstants() {
    }
}
