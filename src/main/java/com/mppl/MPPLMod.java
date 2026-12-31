package com.mppl;

import com.mppl.registration.MPPLRegistration;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

/**
 * 化学浸出器（P0 骨架）
 *
 * P0 目标：工程可编译、jar 可加载、方块/物品/配方类型注册成功。
 * P1 起再补：配方索引、机器 tile、GUI、JEI、工厂并行逻辑。
 */
@Mod(MPPLMod.MODID)
public class MPPLMod {

    public static final String MODID = "mekanism_processing_line_extension";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MPPLMod(IEventBus modBus, ModContainer container) {
        // 物品/化学品注册早于 common 配置加载：先直接从 TOML 读取矿物/模组黑名单，
        // 以便在注册阶段就能过滤整套中间产物。
        MPPLConfig.loadOreDictionaryEarly();
        MPPLRegistration.register(modBus);
        MPPLRegistration.FLUIDS.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("mekenergistics")) {
            com.mppl.compat.mekenergistics.MeCompatHooks.registerPatternAutomationBlocks(
                    MPPLRegistration.mePatternAutomationBlockIds());
        }
        // Normalize and write back the interlocked ore multipliers whenever the common config
        // loads or reloads. The raw legacy-key migration runs earlier in loadOreDictionaryEarly().
        modBus.addListener(MPPLConfig::onConfigLoading);
        modBus.addListener(MPPLConfig::onConfigReloading);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, MPPLConfig.SPEC);
        // 游戏内「模组配置」界面（NeoForge ConfigurationScreen）：只在客户端注册
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                    new com.mppl.client.MPPLConfigScreenFactory());
        }
        modBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            MPPLRegistration.FLUIDS.registerBucketDispenserBehavior();
            com.mppl.compat.guideme.GuideCompat.register();
            LOGGER.info("[化学浸出器] P0 骨架加载完成，已注册 {} 个等级方块", MPPLRegistration.MACHINES.size());
        });
    }
}
