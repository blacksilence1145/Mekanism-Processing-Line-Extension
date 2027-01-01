package com.mppl.content.tile;

import com.mppl.MPPLConfig;
import com.mppl.content.compression.CompressionCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Black-hole compressor: compressionAmount matching base items -> one compressed item. */
public class TileEntityBlackHoleHorizonCompressor extends TileEntityCompressionMachine {

    public TileEntityBlackHoleHorizonCompressor(BlockPos pos, BlockState state) {
        this(state.getBlock(), pos, state);
    }

    public TileEntityBlackHoleHorizonCompressor(Block block, BlockPos pos, BlockState state) {
        super(block, pos, state);
    }

    @Override
    protected Mode mode() {
        return Mode.COMPRESS;
    }

    @Override
    protected boolean acceptsInput(ItemStack stack) {
        return !stack.isEmpty() && CompressionCatalog.target(stack) != null;
    }

    @Override
    protected boolean canProcess() {
        ItemStack input = inputSlot.getStack();
        CompressionCatalog.Target target = CompressionCatalog.target(input);
        if (target == null) {
            return false;
        }
        int amount = CompressionCatalog.compressionCount(target.type(), MPPLConfig.compressionAmount());
        if (amount <= 0 || input.getCount() < amount) {
            return false;
        }
        ItemStack output = CompressionCatalog.compressedStack(input, amount);
        return !output.isEmpty() && canAcceptOutput(output);
    }

    @Override
    protected void processOnce() {
        ItemStack input = inputSlot.getStack();
        CompressionCatalog.Target target = CompressionCatalog.target(input);
        if (target == null) {
            return;
        }
        int amount = CompressionCatalog.compressionCount(target.type(), MPPLConfig.compressionAmount());
        ItemStack output = CompressionCatalog.compressedStack(input, amount);
        if (amount <= 0 || output.isEmpty() || input.getCount() < amount) {
            return;
        }
        consumeInput(amount);
        setOutput(output);
    }
}
