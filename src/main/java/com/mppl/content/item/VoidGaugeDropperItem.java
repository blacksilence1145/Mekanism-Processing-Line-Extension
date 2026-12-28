package com.mppl.content.item;

import com.mppl.MPPLMod;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
import mekanism.common.attachments.containers.chemical.ComponentBackedChemicalTank;
import mekanism.common.attachments.containers.chemical.merged.MergedTankCreator;
import mekanism.common.attachments.containers.creator.IBasicContainerCreator;
import mekanism.common.attachments.containers.fluid.ComponentBackedFluidTank;
import mekanism.common.item.ItemGaugeDropper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * 虚空量规滴管：普通左键点击罐体时，Mekanism 的 FILL_DROPPER 路径会把介质“灌入”本物品；
 * 本物品的化学品/流体罐是一个无限容量、插入即丢弃的 sink，因此点击后罐体内容被完整销毁，
 * 物品本身不保留任何介质。Shift+左键的 DUMP_TANK 路径同样会清空整罐。
 */
public final class VoidGaugeDropperItem extends ItemGaugeDropper {

    private static final IBasicContainerCreator<ComponentBackedChemicalTank> CHEMICAL_CREATOR =
            (type, stack, tankIndex) -> new ComponentBackedChemicalTank(stack, tankIndex,
                    (chemical, automation) -> true,
                    (chemical, automation) -> true,
                    chemical -> true,
                    () -> Long.MAX_VALUE,
                    () -> Long.MAX_VALUE,
                    ChemicalAttributeValidator.ALWAYS_ALLOW) {
                @Override
                public ChemicalStack insert(ChemicalStack stack, Action action, AutomationType automationType) {
                    // FILL_DROPPER 用 SIMULATE 查询可接收量，再用 EXECUTE 实际灌入；两次都必须报告“全部接收”。
                    return ChemicalStack.EMPTY;
                }
            };

    private static final IBasicContainerCreator<ComponentBackedFluidTank> FLUID_CREATOR =
            (type, stack, tankIndex) -> new ComponentBackedFluidTank(stack, tankIndex,
                    (fluid, automation) -> true,
                    (fluid, automation) -> true,
                    fluid -> true,
                    () -> Integer.MAX_VALUE,
                    () -> Integer.MAX_VALUE) {
                @Override
                public FluidStack insert(FluidStack stack, Action action, AutomationType automationType) {
                    return FluidStack.EMPTY;
                }
            };

    public static final MergedTankCreator VOID_TANK_CREATOR =
            new MergedTankCreator(CHEMICAL_CREATOR, FLUID_CREATOR);

    public VoidGaugeDropperItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item." + MPPLMod.MODID + ".void_gauge_dropper.tooltip")
                .withStyle(ChatFormatting.GRAY));
    }
}
