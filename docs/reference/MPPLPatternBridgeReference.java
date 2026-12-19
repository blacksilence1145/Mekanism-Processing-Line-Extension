package reference;

import com.mppl.api.v1.MPPLApi;
import com.mppl.api.v1.MPPLRecipeEntry;
import com.mppl.api.v1.MPPLRecipeIngredient;
import com.mppl.api.v1.MPPLRecipeStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/**
 * REFERENCE SKELETON for Mek-Energistics bridge authors (3.1.0+ / 4.0.0-beta1). This file is documentation,
 * not compiled into the MPPL jar. The AE2/ME pattern-item and terminal UI parts are intentionally
 * omitted; their APIs belong to AE2/ME and are added in the Mek-Energistics repository.
 */
public final class MPPLPatternBridgeReference {

    public record CatalogSnapshot(String snapshotId, List<MPPLRecipeEntry> entries) {
    }

    /** Server-side catalog snapshot; use this for one-click encode UIs and sync it to clients. */
    public static CatalogSnapshot fetchCatalog(MinecraftServer server) {
        String snapshot = MPPLApi.recipeSnapshotId();
        List<MPPLRecipeEntry> entries = MPPLApi.recipes(server.getRecipeManager(), server.registryAccess());
        return new CatalogSnapshot(snapshot, entries);
    }

    /**
     * Example of the AE2 conversion step each MPPLRecipeStack needs:
     *
     * <ul>
     *   <li>ITEM: {@code AEItemKey.of(Registry.ITEM.get(id))}, amount = stack.amount()</li>
     *   <li>FLUID: {@code AEFluidKey.of(Registry.FLUID.get(id))}, amount = stack.amount()</li>
     *   <li>CHEMICAL: the Mek-Energistics chemical AE key used by its existing pattern adapter</li>
     * </ul>
     *
     * For an input, iterate {@link MPPLRecipeIngredient#alternatives()} when the encoded pattern can
     * represent alternatives; otherwise use {@link MPPLRecipeIngredient#primary()}.
     */
    public static void exampleConvert(MPPLRecipeEntry entry) {
        for (MPPLRecipeIngredient input : entry.inputs()) {
            MPPLRecipeStack primary = input.primary();
            // AEKey key = toAeKey(primary.type(), primary.id());
            // amount = primary.amount();
        }
        for (MPPLRecipeStack output : entry.outputs()) {
            // AEKey key = toAeKey(output.type(), output.id());
            // amount = output.amount();
        }
    }

    /** Call when the AE pattern item is created; write the snapshot into the pattern's custom tag. */
    public static void stampNewPattern(CompoundTag patternCustomTag) {
        MPPLApi.writePatternSnapshot(patternCustomTag);
    }

    /** Call before accepting/displaying an encoded pattern. False means this pattern is stale. */
    public static boolean isPatternValid(CompoundTag patternCustomTag) {
        return MPPLApi.isPatternSnapshotCurrent(patternCustomTag);
    }

    private MPPLPatternBridgeReference() {
    }
}
