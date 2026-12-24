package com.mppl.client;

import com.mppl.network.SetAsyncTargetPayload;
import com.mppl.recipe.async.AsyncPlan;
import com.mppl.recipe.async.AsyncPlanCache;
import com.mppl.recipe.async.AsyncVariant;
import com.mppl.registration.MPPLRegistration;
import mekanism.api.chemical.Chemical;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 化学品异步处理工厂的目标/停点变体选择界面。
 *
 * <p>每个条目是一个 {@link AsyncVariant}（目标 + 停点组）；选中后由服务端锁定具体变体并重新
 * 打开机器界面。目标/停点组内部的生产者/标签子方案仍由机器自动选择。</p>
 */
public final class AsyncTargetScreen extends Screen {

    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_HEIGHT = 212;
    private static final int ROW_HEIGHT = 18;
    private static final int ROW_GAP = 2;

    private final BlockPos pos;
    private final String currentVariantId;
    private final List<AsyncVariant> allVariants = new ArrayList<>();
    private final List<AsyncVariant> filtered = new ArrayList<>();

    private EditBox search;
    private int left;
    private int top;
    private int listTop;
    private int listBottom;
    private int visibleRows;
    private int scroll;

    public AsyncTargetScreen(BlockPos pos, String currentVariantId) {
        super(Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.select_variant_title"));
        this.pos = pos;
        this.currentVariantId = currentVariantId == null ? "" : currentVariantId;
    }

    @Override
    protected void init() {
        if (minecraft != null && minecraft.level != null && AsyncPlanCache.allVariants().isEmpty()) {
            AsyncPlanCache.rebuild(minecraft.level.getRecipeManager());
        }
        allVariants.clear();
        allVariants.addAll(AsyncPlanCache.allVariants());
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        listTop = top + 48;
        listBottom = top + PANEL_HEIGHT - 34;
        visibleRows = Math.max(1, (listBottom - listTop + ROW_GAP) / (ROW_HEIGHT + ROW_GAP));

        search = new EditBox(font, left + 10, top + 22, PANEL_WIDTH - 20, 16,
                Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.search_variant"));
        search.setResponder(text -> {
            scroll = 0;
            applyFilter();
        });
        search.setHint(Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.search_variant"));
        addRenderableWidget(search);

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.clear"),
                button -> select(""))
                .bounds(left + 10, top + PANEL_HEIGHT - 26, 72, 18).build());
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.close"),
                button -> onClose())
                .bounds(left + PANEL_WIDTH - 82, top + PANEL_HEIGHT - 26, 72, 18).build());
        applyFilter();
    }

    private void applyFilter() {
        filtered.clear();
        String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        for (AsyncVariant variant : allVariants) {
            if (query.isEmpty()) {
                filtered.add(variant);
                continue;
            }
            String name = variant.target().getTextComponent().getString().toLowerCase(Locale.ROOT);
            String id = AsyncPlanCache.chemicalId(variant.target()).toLowerCase(Locale.ROOT);
            if (name.contains(query) || id.contains(query) || matchesStops(variant, query)) {
                filtered.add(variant);
            }
        }
        int maxScroll = Math.max(0, filtered.size() - visibleRows);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private static boolean matchesStops(AsyncVariant variant, String query) {
        for (Chemical stop : variant.stopChemicals()) {
            if (stop.getTextComponent().getString().toLowerCase(Locale.ROOT).contains(query)
                    || AsyncPlanCache.chemicalId(stop).toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }

    private void select(String variantId) {
        PacketDistributor.sendToServer(new SetAsyncTargetPayload(pos, variantId));
        onClose();
    }

    private int maxScroll() {
        return Math.max(0, filtered.size() - visibleRows);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top + 7, 0xFFFFFF);

        graphics.fill(left + 8, listTop - 2, left + PANEL_WIDTH - 8, listBottom + 2, 0xB0000000);

        if (filtered.isEmpty()) {
            graphics.drawCenteredString(font,
                    Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.no_targets"),
                    width / 2, listTop + 12, 0xA0A0A0);
            return;
        }

        int end = Math.min(filtered.size(), scroll + visibleRows);
        for (int index = scroll; index < end; index++) {
            AsyncVariant variant = filtered.get(index);
            int row = index - scroll;
            int y = listTop + row * (ROW_HEIGHT + ROW_GAP);
            boolean hovered = mouseX >= left + 8 && mouseX < left + PANEL_WIDTH - 8
                    && mouseY >= y && mouseY < y + ROW_HEIGHT;
            if (variant.variantId().equals(currentVariantId)) {
                graphics.fill(left + 8, y, left + PANEL_WIDTH - 8, y + ROW_HEIGHT, 0x803C8C3C);
            } else if (hovered) {
                graphics.fill(left + 8, y, left + PANEL_WIDTH - 8, y + ROW_HEIGHT, 0x40FFFFFF);
            }
            int tint = variant.target().getTint();
            graphics.fill(left + 12, y + 3, left + 24, y + 15, 0xFF000000 | (tint & 0xFFFFFF));
            String name = variant.target().getTextComponent().getString();
            String label = MPPLGuiHelper.variantLabel(variant).getString();
            String shownName = font.plainSubstrByWidth(name + " · " + label, 150);
            graphics.drawString(font, shownName, left + 30, y + 5, 0xFFFFFF, false);

            AsyncPlan representative = variant.representativePlan();
            String info = Component.translatable("gui." + MPPLRegistration.MODID + ".chemical_async.plan_info",
                    representative.batchOutput(), representative.totalOperations()).getString();
            graphics.drawString(font, info,
                    left + PANEL_WIDTH - 10 - font.width(info), y + 5, 0xC0C0C0, false);
        }
        if (filtered.size() > visibleRows) {
            String page = (scroll + 1) + "-" + end + "/" + filtered.size();
            graphics.drawString(font, page, left + PANEL_WIDTH - 10 - font.width(page), top + 7, 0xC0C0C0, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && mouseX >= left + 8 && mouseX < left + PANEL_WIDTH - 8) {
            int row = (int) ((mouseY - listTop) / (ROW_HEIGHT + ROW_GAP));
            if (row >= 0 && row < visibleRows && mouseY >= listTop) {
                int index = scroll + row;
                if (index >= 0 && index < filtered.size()) {
                    select(filtered.get(index).variantId());
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (filtered.size() > visibleRows && mouseX >= left && mouseX <= left + PANEL_WIDTH
                && mouseY >= listTop && mouseY <= listBottom + 8) {
            int delta = (int) Math.signum(scrollY);
            scroll = Math.max(0, Math.min(maxScroll(), scroll - delta));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
