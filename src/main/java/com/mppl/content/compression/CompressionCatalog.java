package com.mppl.content.compression;

import com.mppl.content.OreKind;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Maps concrete ore intermediate items to compressed categories and builds compressed stacks. */
public final class CompressionCatalog {

    private CompressionCatalog() {
    }

    public record Target(CompressionType type, OreKind ore) {
    }

    private static Map<Item, Target> byBase;
    private static Map<CompressionType, Target> firstByType;
    private static final Map<Item, Target> RAW_TARGETS = new ConcurrentHashMap<>();

    private static void ensureBuilt() {
        if (byBase != null) {
            return;
        }
        Map<Item, Target> bases = new HashMap<>();
        Map<CompressionType, Target> first = new EnumMap<>(CompressionType.class);
        for (OreKind ore : OreKind.values()) {
            add(bases, first, CompressionType.PELLET, ore, MPPLRegistration.ORE_PELLET.get(ore.id()));
            add(bases, first, CompressionType.FRAGMENT, ore, MPPLRegistration.ORE_FRAGMENT.get(ore.id()));
            add(bases, first, CompressionType.DIRTY_CRYSTAL, ore, MPPLRegistration.ORE_CRYSTAL.get(ore.id()));
            add(bases, first, CompressionType.CRYSTAL, ore, MPPLRegistration.ORE_NATIVE_CRYSTAL.get(ore.id()));
            add(bases, first, CompressionType.SHARD, ore, MPPLRegistration.ORE_SHARD.get(ore.id()));
            add(bases, first, CompressionType.CLUMP, ore, MPPLRegistration.ORE_CLUMP.get(ore.id()));
            add(bases, first, CompressionType.DIRTY_DUST, ore, MPPLRegistration.ORE_DIRTY_DUST.get(ore.id()));
            add(bases, first, CompressionType.DUST, ore, MPPLRegistration.ORE_DUST.get(ore.id()));
            add(bases, first, CompressionType.HALOGEN_REMAINING_DUST, ore, MPPLRegistration.ORE_HALOGEN_DUST.get(ore.id()));
            add(bases, first, CompressionType.DENSE_DUST, ore, MPPLRegistration.ORE_DENSE_DUST.get(ore.id()));
            ResourceLocation ingotId = ResourceLocation.tryParse(ore.primaryIngotItem());
            if (ingotId != null) {
                addItem(bases, first, CompressionType.INGOT, ore, BuiltInRegistries.ITEM.get(ingotId));
            }
        }
        byBase = Map.copyOf(bases);
        firstByType = first;
    }

    private static void addItem(Map<Item, Target> bases, Map<CompressionType, Target> first,
                                CompressionType type, OreKind ore, Item value) {
        if (value == null || value == Items.AIR) {
            return;
        }
        Target target = new Target(type, ore);
        bases.put(value, target);
        first.putIfAbsent(type, target);
    }

    private static void add(Map<Item, Target> bases, Map<CompressionType, Target> first,
                            CompressionType type, OreKind ore,
                            mekanism.common.registration.impl.ItemRegistryObject<Item> item) {
        if (item == null) {
            return;
        }
        Item value = item.get();
        if (value == Items.AIR) {
            return;
        }
        Target target = new Target(type, ore);
        bases.put(value, target);
        first.putIfAbsent(type, target);
    }

    public static Target target(Item item) {
        ensureBuilt();
        Target known = byBase.get(item);
        if (known != null) {
            return known;
        }
        return rawTarget(new ItemStack(item));
    }

    public static Target target(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ensureBuilt();
        Target known = byBase.get(stack.getItem());
        return known != null ? known : rawTarget(stack);
    }

    /** Resolve raw ore, raw material and raw block items by their conventional tags. */
    private static Target rawTarget(ItemStack stack) {
        Target cached = RAW_TARGETS.get(stack.getItem());
        if (cached != null) {
            return cached;
        }
        for (OreKind ore : OreKind.values()) {
            if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:storage_blocks/raw_" + ore.id())))) {
                return cacheRaw(stack, new Target(CompressionType.RAW_ORE_BLOCK, ore));
            }
            if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:raw_materials/" + ore.id())))) {
                return cacheRaw(stack, new Target(CompressionType.RAW_ORE, ore));
            }
            if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ores/" + ore.id())))) {
                return cacheRaw(stack, new Target(CompressionType.ORE, ore));
            }
        }
        return null;
    }

    private static Target cacheRaw(ItemStack stack, Target target) {
        RAW_TARGETS.put(stack.getItem(), target);
        return target;
    }

    public static boolean isRawInput(CompressionType type) {
        return type == CompressionType.ORE || type == CompressionType.RAW_ORE
                || type == CompressionType.RAW_ORE_BLOCK;
    }

    public static Target firstTarget(CompressionType type) {
        ensureBuilt();
        return firstByType.get(type);
    }

    public static CompressionType compressedType(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!MPPLRegistration.MODID.equals(id.getNamespace())) {
            return null;
        }
        for (CompressionType type : CompressionType.values()) {
            if (type.itemId().equals(id.getPath())) {
                return type;
            }
        }
        return null;
    }

    public static ItemStack compressedStack(ItemStack base, int count) {
        Target target = target(base);
        if (target == null) {
            return ItemStack.EMPTY;
        }
        ItemStack out = new ItemStack(MPPLRegistration.COMPRESSED_ITEMS.get(target.type().itemId()).get());
        out.set(MPPLRegistration.COMPRESSED_DATA.get(), new CompressedData(
                BuiltInRegistries.ITEM.getKey(base.getItem()), count, target.ore().id(),
                CompressedData.CURRENT_SCHEMA));
        return out;
    }

    public static ItemStack compressedStack(CompressionType type, OreKind ore, int count) {
        ItemStack out = new ItemStack(MPPLRegistration.COMPRESSED_ITEMS.get(type.itemId()).get());
        Item base = itemFor(type, ore);
        if (base == Items.AIR) {
            return ItemStack.EMPTY;
        }
        out.set(MPPLRegistration.COMPRESSED_DATA.get(), new CompressedData(
                BuiltInRegistries.ITEM.getKey(base), count, ore.id(), CompressedData.CURRENT_SCHEMA));
        return out;
    }

    /** Raw ore recipes consume 3 items per operation, so keep compressed raw-ore counts compatible. */
    public static int compressionCount(CompressionType type, int amount) {
        if (type == CompressionType.RAW_ORE) {
            return Math.max(0, (amount / 3) * 3);
        }
        return Math.max(0, amount);
    }

    public static ItemStack displayStack(CompressionType type) {
        // Main-tab entries use a stable iron representative regardless of internal enum order.
        if (itemFor(type, OreKind.IRON) != Items.AIR) {
            return compressedStack(type, OreKind.IRON,
                    compressionCount(type, com.mppl.MPPLConfig.compressionAmount()));
        }
        Target target = firstTarget(type);
        if (target == null) {
            return new ItemStack(MPPLRegistration.COMPRESSED_ITEMS.get(type.itemId()).get());
        }
        return compressedStack(target.type(), target.ore(), com.mppl.MPPLConfig.compressionAmount());
    }

    public static Item itemFor(CompressionType type, OreKind ore) {
        if (type == CompressionType.ORE) {
            return Items.IRON_ORE;
        }
        if (type == CompressionType.RAW_ORE) {
            return Items.RAW_IRON;
        }
        if (type == CompressionType.RAW_ORE_BLOCK) {
            return Items.RAW_IRON_BLOCK;
        }
        mekanism.common.registration.impl.ItemRegistryObject<Item> holder = switch (type) {
            case ORE, RAW_ORE, RAW_ORE_BLOCK -> null;
            case PELLET -> MPPLRegistration.ORE_PELLET.get(ore.id());
            case FRAGMENT -> MPPLRegistration.ORE_FRAGMENT.get(ore.id());
            case DIRTY_CRYSTAL -> MPPLRegistration.ORE_CRYSTAL.get(ore.id());
            case CRYSTAL -> MPPLRegistration.ORE_NATIVE_CRYSTAL.get(ore.id());
            case SHARD -> MPPLRegistration.ORE_SHARD.get(ore.id());
            case CLUMP -> MPPLRegistration.ORE_CLUMP.get(ore.id());
            case DIRTY_DUST -> MPPLRegistration.ORE_DIRTY_DUST.get(ore.id());
            case DUST -> MPPLRegistration.ORE_DUST.get(ore.id());
            case HALOGEN_REMAINING_DUST -> MPPLRegistration.ORE_HALOGEN_DUST.get(ore.id());
            case DENSE_DUST -> MPPLRegistration.ORE_DENSE_DUST.get(ore.id());
            case INGOT -> null;
        };
        if (type == CompressionType.INGOT) {
            ResourceLocation ingotId = ResourceLocation.tryParse(ore.primaryIngotItem());
            return ingotId == null ? Items.AIR : BuiltInRegistries.ITEM.get(ingotId);
        }
        return holder == null ? Items.AIR : holder.get();
    }

    /** Returns a validated base stack for a compressed item, or EMPTY if the component is invalid. */
    public static ItemStack decompress(ItemStack compressed) {
        CompressionType type = compressedType(compressed);
        CompressedData data = compressed.get(MPPLRegistration.COMPRESSED_DATA.get());
        if (type == null || data == null || !data.valid()) {
            return ItemStack.EMPTY;
        }
        Item base = BuiltInRegistries.ITEM.get(data.baseItem());
        if (base == Items.AIR) {
            return ItemStack.EMPTY;
        }
        Target target = target(base);
        if (target == null || target.type() != type) {
            return ItemStack.EMPTY;
        }
        if (!data.ore().equals(target.ore().id())) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(base, data.count());
    }

    public static boolean isCompressed(ItemStack stack) {
        return compressedType(stack) != null;
    }
}
