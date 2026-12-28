package com.mppl.network;

import com.mppl.MPPLMod;
import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
import com.mppl.content.tile.TileEntityLeachingFactory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 本模组的简单网络通道。
 *
 * <p>Mekanism 的 {@code PacketGuiInteract.AUTO_SORT_BUTTON} 只认 {@code TileEntityFactory}，
 * 我们的浸出工厂不是工厂类，所以「自动平分」页签需要自己的包。</p>
 */
@EventBusSubscriber(modid = MPPLMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class MPPLNetwork {

    /** 允许远程点击的最大距离（方块中心，16 格） */
    private static final double MAX_DISTANCE_SQR = 16.0 * 16.0;

    private MPPLNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ToggleSortingPayload.TYPE, ToggleSortingPayload.STREAM_CODEC,
                MPPLNetwork::handleToggleSorting);
        registrar.playToServer(SetAsyncTargetPayload.TYPE, SetAsyncTargetPayload.STREAM_CODEC,
                MPPLNetwork::handleSetAsyncTarget);
        registrar.playToServer(IntegratedDiagnosticsRequestPayload.TYPE,
                IntegratedDiagnosticsRequestPayload.STREAM_CODEC, MPPLNetwork::handleDiagnosticsRequest);
        registrar.playToClient(IntegratedDiagnosticsPayload.TYPE,
                IntegratedDiagnosticsPayload.STREAM_CODEC, MPPLNetwork::handleDiagnosticsResponse);
    }

    private static void handleToggleSorting(ToggleSortingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE_SQR) {
                MPPLMod.LOGGER.warn("[mppl] rejected distant sorting toggle from {} at {}",
                        player.getGameProfile().getName(), payload.pos());
                return;
            }
            BlockEntity tile = level.getBlockEntity(payload.pos());
            if (tile instanceof TileEntityLeachingFactory factory) {
                factory.toggleSorting();
            }
        });
    }

    private static void handleSetAsyncTarget(SetAsyncTargetPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE_SQR) {
                MPPLMod.LOGGER.warn("[mppl] rejected distant async target from {} at {}",
                        player.getGameProfile().getName(), payload.pos());
                return;
            }
            BlockEntity tile = level.getBlockEntity(payload.pos());
            if (!(tile instanceof com.mppl.content.tile.TileEntityChemicalAsyncProcessor machine)) {
                return;
            }
            String variantId = payload.variantId() == null ? "" : payload.variantId();
            if (!variantId.isEmpty() && com.mppl.recipe.async.AsyncPlanCache.variantById(variantId) == null) {
                variantId = "";
            }
            machine.setVariant(variantId);
            // 目标选择界面关闭后重新打开机器界面；即使目标未改变（例如运行中锁定）也回到机器。
            machine.openGui(player);
        });
    }

    private static void handleDiagnosticsRequest(IntegratedDiagnosticsRequestPayload payload,
                                                  IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player instanceof ServerPlayer serverPlayer)
                    || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > MAX_DISTANCE_SQR) {
                return;
            }
            BlockEntity tile = level.getBlockEntity(payload.pos());
            if (tile instanceof TileEntityIntegratedOreProcessor machine) {
                PacketDistributor.sendToPlayer(serverPlayer,
                        new IntegratedDiagnosticsPayload(payload.pos(), machine.buildDiagnosticsLines()));
            }
        });
    }

    private static void handleDiagnosticsResponse(IntegratedDiagnosticsPayload payload,
                                                   IPayloadContext context) {
        context.enqueueWork(() -> {
            try {
                Class.forName("com.mppl.client.IntegratedDiagnosticsClient")
                        .getMethod("apply", IntegratedDiagnosticsPayload.class)
                        .invoke(null, payload);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Dedicated server never receives this clientbound payload; keep the common class free
                // of a hard client-class reference.
            }
        });
    }
}
