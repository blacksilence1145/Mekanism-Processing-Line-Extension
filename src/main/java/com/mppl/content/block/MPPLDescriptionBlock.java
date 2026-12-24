package com.mppl.content.block;

import mekanism.api.text.ILangEntry;
import mekanism.common.block.interfaces.IHasDescription;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** 仅用于让普通方块物品也能通过 Mekanism 的 ItemBlockTooltip 显示 Shift+N 描述。 */
public class MPPLDescriptionBlock extends Block implements IHasDescription {

    private final ILangEntry description;

    public MPPLDescriptionBlock(BlockBehaviour.Properties properties, ILangEntry description) {
        super(properties);
        this.description = description;
    }

    @Override
    public ILangEntry getDescription() {
        return description;
    }
}
