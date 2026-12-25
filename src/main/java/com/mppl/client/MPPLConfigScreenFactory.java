package com.mppl.client;

import com.mppl.MPPLConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * 游戏内「模组配置」界面：基于 NeoForge 自带的 {@link ConfigurationScreen}
 * （与 productive-bees-genesis 的 {@code CustomConfigScreenFactory} 同一套机制：
 * 模组构造函数里 {@code ModContainer#registerExtensionPoint(IConfigScreenFactory.class, ...)} 注册）。
 *
 * <p>打开方式：模组列表里本模组的「Config」按钮。分组/条目来自
 * {@code config/mekanism_processing_line_extension-common.toml}：
 * <ul>
 *   <li>general：矿物辞典（oreDictionary）与标签输出优先级；</li>
 *   <li>machines：机器能耗 / 储能 / 基础 tick；</li>
 *   <li>multipliers：托卡马克倍矿系数、仿星器高能反应系数、浸出倍矿系数、Mek 四台倍矿机器系数。</li>
 * </ul>
 * 保存后机器数值与自研配方倍率立即生效；覆写 Mek 配方的四个系数需要 {@code /reload}
 * （或重进世界）才会重算配方。</p>
 */
public class MPPLConfigScreenFactory implements IConfigScreenFactory {

    @Override
    public Screen createScreen(ModContainer container, Screen modListScreen) {
        return new ConfigurationScreen(container, modListScreen, (screen, type, modConfig, title) ->
                new MPPLConfigSectionScreen(screen, type, modConfig, title));
    }

    /**
     * Top-level section screen for this mod's config. Before NeoForge saves the file on close,
     * normalize the linked ore coefficients so the written TOML and the UI show the same values.
     */
    private static final class MPPLConfigSectionScreen extends ConfigurationScreen.ConfigurationSectionScreen {

        private MPPLConfigSectionScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
            super(parent, type, modConfig, title);
        }

        @Override
        public void onClose() {
            if (MPPLConfig.normalizeLoadedConfig()) {
                changed = true;
            }
            super.onClose();
        }
    }
}
