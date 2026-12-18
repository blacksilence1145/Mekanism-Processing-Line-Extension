package com.mppl.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * 支持大于原版堆叠上限（64/99）数量的物品栈编解码器。
 *
 * <p>1.21 原版 {@code ItemStack.CODEC} 会对 count 做 “不超过物品最大堆叠数” 的校验，
 * 而后续计划里的配方需要一次产出 150 个污浊晶体（粗矿块路线：倍矿系数 25 × 6）。
 * 这里改用不受堆叠上限限制的写法（id + count + components 中的 components 依旧交给原版组件补丁）。</p>
 */
public final class ItemStackCodecs {

    public static final MapCodec<ItemStack> BIG_STACK = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("id").forGetter(ItemStack::getItemHolder),
            Codec.INT.optionalFieldOf("count", 1).forGetter(ItemStack::getCount),
            net.minecraft.core.component.DataComponentPatch.CODEC.optionalFieldOf("components",
                    net.minecraft.core.component.DataComponentPatch.EMPTY).forGetter(ItemStack::getComponentsPatch)
    ).apply(instance, (holder, count, patch) -> {
        ItemStack stack = new ItemStack(holder);
        stack.applyComponents(patch);
        stack.setCount(count);
        return stack;
    }));

    /** 作为字段使用所需的 Codec 形态（{@code codec().optionalFieldOf(...)}） */
    public static final Codec<ItemStack> CODEC = BIG_STACK.codec();

    /**
     * 支持大数量的网络流编码：先写 count=1 的物品栈（组件等），再单独写一个 VarInt 数量，
     * 避免原版 STREAM_CODEC 对数量做堆叠上限校验。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> STREAM = StreamCodec.of(
            (buf, stack) -> {
                ItemStack.STREAM_CODEC.encode(buf, stack.copyWithCount(1));
                ByteBufCodecs.VAR_INT.encode(buf, stack.getCount());
            },
            buf -> {
                ItemStack stack = ItemStack.STREAM_CODEC.decode(buf);
                stack.setCount(ByteBufCodecs.VAR_INT.decode(buf));
                return stack;
            });

    private ItemStackCodecs() {
    }
}
