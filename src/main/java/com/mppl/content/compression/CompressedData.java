package com.mppl.content.compression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Data recorded on a compressed intermediate item.
 *
 * <p>The compressed item type identifies the intermediate category (pellet, fragment, ...);
 * this component identifies the authoritative base item, the represented amount, the ore
 * metadata and the component schema version. {@code count} is the number of base items
 * represented, not a production multiplier.</p>
 */
public record CompressedData(ResourceLocation baseItem, int count, String ore, int schema) {

    public static final int CURRENT_SCHEMA = 1;

    public static final Codec<CompressedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("base_item").forGetter(CompressedData::baseItem),
            Codec.INT.fieldOf("count").forGetter(CompressedData::count),
            Codec.STRING.fieldOf("ore").forGetter(CompressedData::ore),
            Codec.INT.fieldOf("schema").forGetter(CompressedData::schema)
    ).apply(instance, CompressedData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CompressedData> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CompressedData::baseItem,
            ByteBufCodecs.VAR_INT, CompressedData::count,
            ByteBufCodecs.STRING_UTF8, CompressedData::ore,
            ByteBufCodecs.VAR_INT, CompressedData::schema,
            CompressedData::new
    );

    public boolean valid() {
        return count > 0 && schema == CURRENT_SCHEMA && !ore.isBlank()
                && !baseItem.getPath().isBlank();
    }
}
