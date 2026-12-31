package com.mppl.content.tile;

import com.mppl.content.compression.CompressionCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** White-hole decompressor: one compressed item -> its recorded number of base items. */
public class TileEntityWhiteHoleHorizonDecompressor extends TileEntityCompressionMachine {

    public TileEntityWhiteHoleHorizonDecompressor(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityWhiteHoleHorizonDecompressor(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected Mode mode() {
        return Mode.DECOMPRESS;
    }

    @Override
    protected boolean acceptsInput(ItemStack stack) {
        return !stack.isEmpty() && !CompressionCatalog.decompress(stack).isEmpty();
    }

    @Override
    protected boolean canProcess() {
        ItemStack output = CompressionCatalog.decompress(inputSlot.getStack());
        return !output.isEmpty() && canAcceptOutput(output);
    }

    @Override
    protected void processOnce() {
        ItemStack output = CompressionCatalog.decompress(inputSlot.getStack());
        if (output.isEmpty() || !canAcceptOutput(output)) {
            return;
        }
        consumeInput(1);
        setOutput(output);
    }
}
