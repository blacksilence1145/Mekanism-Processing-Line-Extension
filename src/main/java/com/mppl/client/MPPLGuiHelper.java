package com.mppl.client;

import com.mppl.recipe.async.AsyncVariant;
import com.mppl.recipe.async.ChemicalLeafGroup;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.IProgressInfoHandler;
import mekanism.client.gui.element.progress.ProgressType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** GUI 公共小工具：统一进度箭头、bar 悬浮文本与变体标签 */
public final class MPPLGuiHelper {

    /** Mekanism installing.png 的同形重着色版本；base/阴影/进度高亮改成 SMALL_LEFT/RIGHT 的浅灰系。 */
    private static final ResourceLocation INSTALLING_LIGHT = ResourceLocation.fromNamespaceAndPath(
            MPPLRegistration.MODID, "gui/progress/installing_light.png");

    private MPPLGuiHelper() {
    }

    /**
     * 与 SMALL_RIGHT/SMALL_LEFT 同配色的阶段 6 L 形箭头。
     *
     * <p>保留 INSTALLING 的 10×14 尺寸、竖向进度与 L 形贴图布局，只把资源换成重着色贴图。</p>
     */
    public static GuiProgress installingProgress(IGuiWrapper gui, IProgressInfoHandler handler, int x, int y) {
        return new GuiProgress(handler, ProgressType.INSTALLING, gui, x, y) {
            @Override
            protected ResourceLocation getResource() {
                return INSTALLING_LIGHT;
            }
        };
    }

    /**
     * 统一进度箭头：用 Mek 原生 {@link GuiProgress}，工作时按进度填充（不是单纯亮起）。
     * 「鼠标悬停显示『显示配方』、点击查看配方」由 {@code CEJeiPlugin#registerGuiHandlers}
     * 注册的 JEI 点击区提供。
     */
    public static GuiProgress progress(IGuiWrapper gui, IProgressInfoHandler handler,
                                       ProgressType type, int x, int y) {
        return new GuiProgress(handler, type, gui, x, y);
    }

    /** 把「当前进度 / 需要 tick」包成 Mek 的进度回调 */
    public static IProgressInfoHandler progressHandler(java.util.function.IntSupplier current,
                                                       java.util.function.IntSupplier required) {
        return new IProgressInfoHandler() {
            @Override
            public double getProgress() {
                int need = required.getAsInt();
                return need <= 0 ? 0 : Math.min(1.0, current.getAsInt() / (double) need);
            }

            /**
             * 恒为 true：Mek 的箭头贴图只在 isActive 时才画（见 GuiProgress#drawBackground），
             * 原生工厂是靠背景图里烧死的箭头，我们不这么做就必须让箭头常显，
             * 进度填充由 getProgress() 决定。
             */
            @Override
            public boolean isActive() {
                return true;
            }
        };
    }

    /** 停点变体的显示名：完整展开 / 停 X / 停 X + Y。 */
    public static Component variantLabel(AsyncVariant variant) {
        if (variant == null || variant.stopChemicals().isEmpty()) {
            return Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.full_expansion");
        }
        return stopLabel(variant.stopChemicals());
    }

    public static Component stopLabel(List<Chemical> stops) {
        if (stops.isEmpty()) {
            return Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.full_expansion");
        }
        MutableComponent joined = Component.empty();
        for (int i = 0; i < stops.size(); i++) {
            if (i > 0) {
                joined.append(" + ");
            }
            joined.append(stops.get(i).getTextComponent());
        }
        return Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.stop_variant", joined);
    }

    public static Component targetAndVariant(AsyncVariant variant) {
        if (variant == null) {
            return Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.no_target");
        }
        return Component.empty()
                .append(variant.target().getTextComponent())
                .append(" · ")
                .append(variantLabel(variant));
    }

    /** 标签输入组的显示名，例如“任意 c:nitrogen”。 */
    public static Component leafGroupLabel(ChemicalLeafGroup group) {
        if (group == null) {
            return Component.empty();
        }
        MutableComponent names = Component.empty();
        if (!group.tagIds().isEmpty()) {
            for (int i = 0; i < group.tagIds().size(); i++) {
                if (i > 0) {
                    names.append(" / ");
                }
                names.append("#" + group.tagIds().get(i));
            }
        } else {
            // 客户端同步配方后标签 ID 可能丢失，此时直接显示候选化学品名称。
            for (int i = 0; i < group.candidates().size(); i++) {
                if (i > 0) {
                    names.append(" / ");
                }
                names.append(group.candidates().get(i).getTextComponent());
            }
        }
        return Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.leaf_group", names);
    }
}
