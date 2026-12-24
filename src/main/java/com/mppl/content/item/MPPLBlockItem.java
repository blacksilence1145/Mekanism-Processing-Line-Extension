package com.mppl.content.item;

import com.mppl.content.ExtractingTier;
import com.mppl.content.tile.TileEntityLeachingFactory;
import mekanism.common.block.prefab.BlockTile;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.item.block.ItemBlockTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;

/**
 * 化学浸出器物品。
 *
 * 完全走 Mekanism 原生提示链路：
 *   - 物品用 Mekanism 的 ItemDeferredRegister 注册，ItemRegistryObject 会自动调用
 *     attachAttachments / attachCapabilities，因此 Shift 详情（储能、安全、升级等）与原生机器一致；
 *   - 描述来自 BlockType 的 description（Machine 构造时传入的 ILangEntry），SHIFT+N 显示。
 * 这里额外做等级名称上色：普通等级取静态色；EME 等级与 EMExtras 同名物品一致，
 * 每次取名字时读取 EMExtraTier.getRgbSupplier() 的实时值，因此颜色会像 EMExtras 原生物品一样闪烁。
 * 反射仅用于保持 EMExtras 为可选依赖；EMExtras 不存在或旧版本没有该供应器时退回静态色。
 */
public class MPPLBlockItem extends ItemBlockTooltip<BlockTile.BlockTileModel<TileEntityLeachingFactory,
        Machine<TileEntityLeachingFactory>>> {

    private static final Map<ExtractingTier, IntSupplier> DYNAMIC_COLOR_SUPPLIERS = new ConcurrentHashMap<>();

    private final ExtractingTier tier;

    public MPPLBlockItem(BlockTile.BlockTileModel<TileEntityLeachingFactory,
            Machine<TileEntityLeachingFactory>> block, ExtractingTier tier) {
        super(block, true, new Properties());
        this.tier = tier;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        TextColor color = nameColor();
        if (color == null) {
            return base;
        }
        return base.copy().withStyle(style -> style.withColor(color));
    }

    /**
     * 名称颜色。EME 等级使用 EMExtraTier 的动态 RGB supplier，每次渲染都重新取色；
     * 其它等级维持原来的静态等级色。
     */
    private TextColor nameColor() {
        if (tier.family() == ExtractingTier.Family.EME) {
            IntSupplier supplier = DYNAMIC_COLOR_SUPPLIERS.get(tier);
            if (supplier == null) {
                supplier = resolveDynamicColorSupplier(tier);
                if (supplier != null) {
                    DYNAMIC_COLOR_SUPPLIERS.put(tier, supplier);
                }
            }
            if (supplier != null) {
                try {
                    return TextColor.fromRgb(supplier.getAsInt() & 0xFFFFFF);
                } catch (RuntimeException ignored) {
                    // EMExtras 异常时保持静态兜底，不影响物品名渲染。
                }
            }
        }
        return tier.textColor();
    }

    /**
     * EMExtraFactoryTier#getEMExtraTier() → EMExtraTier#getRgbSupplier()。
     * 使用反射避免把 EMExtras 变成编译期必需依赖。
     */
    private static IntSupplier resolveDynamicColorSupplier(ExtractingTier tier) {
        Object rawTier = tier.rawTier();
        if (rawTier == null) {
            return null;
        }
        try {
            Method extraTierGetter = rawTier.getClass().getMethod("getEMExtraTier");
            Object extraTier = extraTierGetter.invoke(rawTier);
            if (extraTier == null) {
                return null;
            }
            Method supplierGetter = extraTier.getClass().getMethod("getRgbSupplier");
            Object supplier = supplierGetter.invoke(extraTier);
            return supplier instanceof IntSupplier intSupplier ? intSupplier : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
