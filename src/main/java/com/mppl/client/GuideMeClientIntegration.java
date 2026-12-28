package com.mppl.client;

import com.mppl.compat.guideme.GuideCompat;
import guideme.GuidesCommon;
import net.minecraft.world.entity.player.Player;

/** 仅在 GuideME 已安装的客户端由 {@link GuideCompat} 反射加载。 */
public final class GuideMeClientIntegration {

    private GuideMeClientIntegration() {
    }

    public static void openGuide(Player player) {
        GuidesCommon.openGuide(player, GuideCompat.GUIDE_ID);
    }
}
