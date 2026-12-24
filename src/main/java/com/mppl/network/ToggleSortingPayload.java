package com.mppl.network;

import com.mppl.MPPLMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端点击「自动平分」页签时发给服务端的请求。
 *
 * <p>只带方块坐标，由服务端取反当前状态，避免客户端伪造任意数值。</p>
 */
public record ToggleSortingPayload(BlockPos pos) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ToggleSortingPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID, "toggle_sorting"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleSortingPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, ToggleSortingPayload::pos,
                    ToggleSortingPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
