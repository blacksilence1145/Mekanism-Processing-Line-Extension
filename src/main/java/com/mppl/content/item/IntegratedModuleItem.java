package com.mppl.content.item;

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
 * 带等级的通用模块名称颜色沿用对应工厂等级；通用单机、原型和反质子模块保持默认白色。</p>
 */
public class IntegratedModuleItem extends Item {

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
        TextColor color = spec.nameColor();
        if (color == null) {
            return base;
        }
        return base.copy().withStyle(style -> style.withColor(color));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        Component stageText = spec.stage() == null
                ? Component.translatable("module." + MPPLRegistration.MODID + ".stage.all_except_2")
                : Component.translatable(spec.stage().translationKey());
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.stage", stageText));
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.parallel",
                spec.processes()));
        tooltip.add(Component.translatable("module." + MPPLRegistration.MODID + ".tooltip.speed",
                Component.translatable(spec.speedProfile().translationKey())));
    }
}
