package com.mppl.content.compression;

/** One generic compressed-item type per intermediate category (not per ore). */
public enum CompressionType {
    PELLET("compressed_pellet"),
    FRAGMENT("compressed_fragment"),
    DIRTY_CRYSTAL("compressed_dirty_crystal"),
    CRYSTAL("compressed_crystal"),
    SHARD("compressed_shard"),
    CLUMP("compressed_clump"),
    DIRTY_DUST("compressed_dirty_dust"),
    DUST("compressed_dust"),
    HALOGEN_REMAINING_DUST("compressed_halogen_remaining_dust"),
    DENSE_DUST("compressed_dense_dust"),
    INGOT("compressed_ingot");

    private final String itemId;

    CompressionType(String itemId) {
        this.itemId = itemId;
    }

    public String itemId() {
        return itemId;
    }
}
