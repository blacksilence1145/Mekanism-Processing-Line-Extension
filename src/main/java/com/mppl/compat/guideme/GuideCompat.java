package com.mppl.compat.guideme;

import com.mppl.MPPLMod;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * GuideME 软兼容入口。
 *
 * <p>本类不引用任何 GuideME 类型；只通过字符串反射加载实际集成类，确保 GuideME
 * 未安装时不会触发 NoClassDefFoundError，也不影响本模组加载。</p>
 */
public final class GuideCompat {

    public static final ResourceLocation GUIDE_ID =
            ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID, "guide");
    public static final ResourceLocation START_PAGE =
            ResourceLocation.fromNamespaceAndPath(MPPLMod.MODID, "index.md");
    private static final String INTEGRATION_CLASS = "com.mppl.compat.guideme.GuideMeIntegration";
    private static final String CLIENT_INTEGRATION_CLASS = "com.mppl.client.GuideMeClientIntegration";

    private GuideCompat() {
    }

    public static boolean isAvailable() {
        return ModList.get().isLoaded("guideme");
    }

    /** 在 common setup 阶段调用；GuideME 缺失时静默跳过。 */
    public static void register() {
        if (!isAvailable()) {
            return;
        }
        try {
            Class.forName(INTEGRATION_CLASS).getMethod("register").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            MPPLMod.LOGGER.warn("[mppl] Failed to register GuideME guide", e);
        }
    }

    /** 客户端点击指南物品时调用；缺 GuideME 或打开失败时给玩家一句提示。 */
    public static void openGuide(Player player) {
        if (player == null) {
            return;
        }
        if (!isAvailable()) {
            missing(player);
            return;
        }
        if (!FMLEnvironment.dist.isClient()) {
            return;
        }
        try {
            Class.forName(CLIENT_INTEGRATION_CLASS)
                    .getMethod("openGuide", Player.class)
                    .invoke(null, player);
        } catch (ReflectiveOperationException | LinkageError e) {
            MPPLMod.LOGGER.warn("[mppl] Failed to open GuideME guide", e);
            missing(player);
        }
    }

    private static void missing(Player player) {
        player.displayClientMessage(Component.translatable("gui." + MPPLMod.MODID + ".guide.missing"), false);
    }
}
