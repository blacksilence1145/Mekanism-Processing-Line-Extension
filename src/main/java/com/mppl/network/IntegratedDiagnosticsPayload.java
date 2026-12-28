package com.mppl.network;

import com.mppl.MPPLMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** 服务端生成的一体机吞吐诊断快照；行内是翻译组件，由客户端按自身语言解析。 */
public record IntegratedDiagnosticsPayload(BlockPos pos, List<Component> lines)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<IntegratedDiagnosticsPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID, "integrated_diagnostics"));

    public static final StreamCodec<RegistryFriendlyByteBuf, IntegratedDiagnosticsPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public IntegratedDiagnosticsPayload decode(RegistryFriendlyByteBuf buf) {
                    BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                    int count = Math.max(0, buf.readVarInt());
                    List<Component> lines = new ArrayList<>(Math.min(count, 256));
                    for (int i = 0; i < count; i++) {
                        lines.add(ComponentSerialization.STREAM_CODEC.decode(buf));
                    }
                    return new IntegratedDiagnosticsPayload(pos, lines);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, IntegratedDiagnosticsPayload payload) {
                    BlockPos.STREAM_CODEC.encode(buf, payload.pos());
                    buf.writeVarInt(payload.lines().size());
                    for (Component line : payload.lines()) {
                        ComponentSerialization.STREAM_CODEC.encode(buf, line);
                    }
                }
            };

    public IntegratedDiagnosticsPayload {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
