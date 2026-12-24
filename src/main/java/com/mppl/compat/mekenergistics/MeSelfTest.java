package com.mppl.compat.mekenergistics;

import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.beipuo.mekenergistics.api.upgrade.MePatternAutomation;
import com.beipuo.mekenergistics.upgrade.MeMekanismUpgrades;
import com.beipuo.mekenergistics.upgrade.MePatternAutomationProfiles;
import com.beipuo.mekenergistics.upgrade.MePatternAutomationRuntimes;
import com.mppl.MPPLMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.tile.base.TileEntityMekanism;

import java.lang.reflect.Method;

/** Selftest-only probe; loaded only when Mek-Energistics is present. */
public final class MeSelfTest {
    public static void log(ServerLevel level, BlockPos... positions) {
        try {
            long registered = MePatternAutomation.registeredBlockIds().stream()
                    .filter(id -> id.getNamespace().equals(com.mppl.api.v1.MPPLApi.MODID))
                    .count();
            int hosts = 0;
            int targets = 0;
            int withCards = 0;
            int patternSlots = 0;
            int busyResolved = 0;
            int busyErrors = 0;
            StringBuilder details = new StringBuilder();
            for (BlockPos pos : positions) {
                if (pos == null) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(pos);
                if (!(be instanceof TileEntityMekanism tile)) {
                    continue;
                }
                boolean isHost = tile instanceof IMePatternAutomationHost;
                boolean isTarget = MePatternAutomationProfiles.isUpgradeTarget(tile);
                var support = Attribute.get(level.getBlockState(pos), AttributeUpgradeSupport.class);
                boolean cards = support != null
                        && support.supportedUpgrades().contains(MeMekanismUpgrades.patternProvider())
                        && support.supportedUpgrades().contains(MeMekanismUpgrades.passiveCrafting())
                        && support.supportedUpgrades().contains(MeMekanismUpgrades.outputInterface());
                int slots = -1;
                try {
                    slots = MePatternAutomationRuntimes.getOrCreate(tile).support().getPatternSlots().size();
                } catch (Throwable ignored) {
                }
                if (isHost) hosts++;
                if (isTarget) targets++;
                if (cards) withCards++;
                if (slots > 0) patternSlots++;
                // Regression probe for the ME/AE2 default-method clash: invoking isBusy()
                // used to throw IncompatibleClassChangeError when the grid ticked.
                // Reflection avoids needing AE2 on this project's compile classpath.
                if (isHost) {
                    try {
                        Method isBusy = tile.getClass().getMethod("isBusy");
                        isBusy.invoke(tile);
                        busyResolved++;
                    } catch (Throwable error) {
                        busyErrors++;
                    }
                }
                String io = "-";
                if (tile instanceof IMePatternAutomationHost host) {
                    io = host.mePatternItemInputs().size() + "/" + host.mePatternItemOutputs().size()
                            + "/" + host.mePatternFluidInputs().size() + "/" + host.mePatternFluidOutputs().size()
                            + "/" + host.mePatternChemicalInputs().size() + "/" + host.mePatternChemicalOutputs().size()
                            + "/" + host.meManualOnlyItemSlots().size();
                }
                details.append(level.getBlockState(pos).getBlock().getDescriptionId())
                        .append("(host=").append(isHost).append(",target=").append(isTarget)
                        .append(",cards=").append(cards).append(",patternSlots=").append(slots)
                        .append(",io=").append(io).append(") ");
            }
            MPPLMod.LOGGER.info("[selftest] me spi registeredBlocks={} hosts={} targets={} withCards={} withPatternSlots={} busyResolved={} busyErrors={} details=[{}]",
                    registered, hosts, targets, withCards, patternSlots, busyResolved, busyErrors, details.toString().trim());
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] me spi probe failed: {}", error.toString());
        }
    }

    private MeSelfTest() {
    }
}
