package com.mppl.content.item;

import com.mppl.content.module.IntegratedModuleKind;
import com.mppl.content.module.IntegratedModuleSpec;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 处理模块物品。
 *
 * <p>只是一个物品：没有升级、能量、内部槽位或方块实体，也不能作为方块放置。
 * 工厂模块的名称颜色沿用对应工厂等级；单机和反质子模块保持默认白色；
 * 管理员级操作协议与 MekanismExtras 的 Creative Upgrade 名称同色（Rarity.EPIC 的浅紫 #FF55FF）。</p>
 */
public class IntegratedModuleItem extends Item {

    private static final TextColor ADMIN_NAME_COLOR = TextColor.fromRgb(0xFF55FF);

    private final IntegratedModuleSpec spec;

    public IntegratedModuleItem(IntegratedModuleSpec spec) {
        super(new Item.Properties().stacksTo(IntegratedModuleSpec.MAX_STACK));
        this.spec = spec;
    }

    public IntegratedModuleSpec spec() {
        return spec;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        TextColor color = spec.kind() == IntegratedModuleKind.ADMIN
                ? ADMIN_NAME_COLOR : spec.nameColor();
        if (color == null) {
            return base;
        }
        return base.copy().withStyle(style -> style.withColor(color));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.stage",
                Component.translatable(spec.stage().translationKey())));
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.parallel",
                spec.processes()));
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.speed",
                Component.translatable(spec.speedProfile().translationKey())));
    }
}
