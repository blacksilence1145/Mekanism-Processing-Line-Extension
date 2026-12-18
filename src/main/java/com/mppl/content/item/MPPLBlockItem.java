package com.mppl.content.item;

import com.mppl.content.ExtractingTier;
import com.mppl.content.tile.TileEntityLeachingFactory;
import mekanism.common.block.prefab.BlockTile;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.item.block.ItemBlockTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

/**
 * 化学浸出器物品。
 *
 * 完全走 Mekanism 原生提示链路：
 *   - 物品用 Mekanism 的 ItemDeferredRegister 注册，ItemRegistryObject 会自动调用
 *     attachAttachments / attachCapabilities，因此 Shift 详情（储能、安全、升级等）与原生机器一致；
 *   - 描述来自 BlockType 的 description（Machine 构造时传入的 ILangEntry），SHIFT+N 显示。
 * 这里只额外做一件事：名字按等级上色（原生工厂方块没有实现 IColoredBlock）。
 */
public class MPPLBlockItem extends ItemBlockTooltip<BlockTile.BlockTileModel<TileEntityLeachingFactory,
        Machine<TileEntityLeachingFactory>>> {

    private final ExtractingTier tier;

    public MPPLBlockItem(BlockTile.BlockTileModel<TileEntityLeachingFactory,
            Machine<TileEntityLeachingFactory>> block, ExtractingTier tier) {
        super(block, true, new Properties());
        this.tier = tier;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        TextColor color = tier.textColor();
        if (color == null) {
            return base;
        }
        return base.copy().withStyle(style -> style.withColor(color));
    }
}
