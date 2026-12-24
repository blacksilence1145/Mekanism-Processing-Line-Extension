package com.mppl.content.block;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/**
 * 粗钨块的回退掉落：回退物品只在没有外部钨来源时注册，所以同样不使用静态战利品表。
 */
public final class RawTungstenBlock extends Block {

    public RawTungstenBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }
}
