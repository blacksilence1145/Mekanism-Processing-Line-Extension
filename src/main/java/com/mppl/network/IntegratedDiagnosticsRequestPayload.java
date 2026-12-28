package com.mppl.network;

import com.mppl.MPPLMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 客户端打开一体机吞吐诊断页时向服务端请求一次只读快照。 */
public record IntegratedDiagnosticsRequestPayload(BlockPos pos) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<IntegratedDiagnosticsRequestPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID,
                            "integrated_diagnostics_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, IntegratedDiagnosticsRequestPayload> STREAM_CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, IntegratedDiagnosticsRequestPayload::pos,
                    IntegratedDiagnosticsRequestPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
