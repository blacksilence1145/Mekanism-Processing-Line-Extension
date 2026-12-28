package com.mppl.recipe.async;

import com.mppl.MPPLConfig;
import net.minecraft.server.MinecraftServer;

/**
 * 所有化学品异步处理阵列共享的服务器级每 tick 操作预算。
 *
 * <p>单机预算由 {@link MPPLConfig#chemicalAsyncMaxOperationsPerTick()} 控制；当多台阵列同时
 * 高速度运行时，单机预算之和仍可能超出服务器能力，因此本类再做一层服务器级预算。预算在每个
 * 服务器 tick 首次被申请时重置；按上一 tick 的活跃阵列数为每台阵列计算公平份额，再以服务器
 * 总预算作为硬上限。阵列没有用完的份额会退回，让同 tick 后续阵列可以使用。</p>
 *
 * <p>只在服务端主线程调用（方块实体 tick）；不做跨线程同步。</p>
 */
public final class ChemicalAsyncTickBudget {

    private static MinecraftServer server;
    private static long tick = Long.MIN_VALUE;
    private static int remaining;
    private static int fairShare;
    private static int activeThisTick;
    private static int activeLastTick;

    private ChemicalAsyncTickBudget() {
    }

    /**
     * 申请本 tick 的操作预算。
     *
     * @param currentServer 当前服务器
     * @param requested     本机希望使用的操作数（单机预算）
     * @return 实际获得的操作数；可能为 0
     */
    public static int grant(MinecraftServer currentServer, int requested) {
        if (currentServer == null || requested <= 0) {
            return 0;
        }
        rollTick(currentServer);
        activeThisTick++;
        int grant = Math.min(requested, Math.min(fairShare, remaining));
        grant = Math.max(0, grant);
        remaining -= grant;
        return grant;
    }

    /** 退回本 tick 未使用的预算。 */
    public static void refund(MinecraftServer currentServer, int unused) {
        if (currentServer == null || unused <= 0
                || currentServer != server || currentServer.getTickCount() != tick) {
            return;
        }
        int serverBudget = MPPLConfig.chemicalAsyncServerMaxOperationsPerTick();
        remaining = Math.min(serverBudget, remaining + unused);
    }

    private static void rollTick(MinecraftServer currentServer) {
        long currentTick = currentServer.getTickCount();
        if (currentServer == server && currentTick == tick) {
            return;
        }
        activeLastTick = activeThisTick;
        activeThisTick = 0;
        int serverBudget = MPPLConfig.chemicalAsyncServerMaxOperationsPerTick();
        int active = Math.max(1, activeLastTick);
        fairShare = Math.max(1, serverBudget / active);
        remaining = serverBudget;
        server = currentServer;
        tick = currentTick;
    }
}
