package com.mppl.content.block;

import com.mppl.registration.MPPLRegistration;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

/**
 * 钨回退矿石的掉落不走战利品表：回退方块/物品只会在没有外部钨来源时注册，
 * 静态战利品表中的物品引用会在其他来源存在时触发“Unknown registry key”加载错误。
 * 这里直接实现普通、时运和精准采集三种掉落。
 */
public final class TungstenOreBlock extends Block {

    public TungstenOreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        int silk = 0;
        int fortune = 0;
        if (tool != null && !tool.isEmpty()) {
            var enchantments = params.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            silk = EnchantmentHelper.getItemEnchantmentLevel(
                    enchantments.getOrThrow(Enchantments.SILK_TOUCH), tool);
            fortune = EnchantmentHelper.getItemEnchantmentLevel(
                    enchantments.getOrThrow(Enchantments.FORTUNE), tool);
        }
        if (silk > 0) {
            return List.of(new ItemStack(this));
        }
        // 与 minecraft:ore_drops 同一公式：基础 1，时运每级按三角分布增加，最低 0。
        int bonus = 0;
        if (fortune > 0) {
            bonus = Math.max(0, params.getLevel().getRandom().nextInt(fortune + 2) - 1);
        }
        return List.of(new ItemStack(MPPLRegistration.RAW_TUNGSTEN.get(), 1 + bonus));
    }
}
