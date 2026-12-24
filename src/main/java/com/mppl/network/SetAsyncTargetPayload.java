package com.mppl.network;

import com.mppl.MPPLMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 玩家在目标/停点变体选择界面上选定/清除变体时发给服务端的请求。 */
public record SetAsyncTargetPayload(BlockPos pos, String variantId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SetAsyncTargetPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID, "set_async_target"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetAsyncTargetPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SetAsyncTargetPayload::pos,
                    ByteBufCodecs.STRING_UTF8, SetAsyncTargetPayload::variantId,
                    SetAsyncTargetPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
