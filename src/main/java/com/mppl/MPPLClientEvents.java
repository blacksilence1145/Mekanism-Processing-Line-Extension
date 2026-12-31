package com.mppl;

import com.mppl.client.AsyncTargetScreen;
import com.mppl.client.GuiLeachingFactory;
import com.mppl.client.GuiPlasmaIonizer;
import com.mppl.content.tile.TileEntityChemicalAsyncProcessor;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityPlasmaIonizer;
import com.mppl.inventory.ChemicalAsyncProcessorContainer;
import com.mppl.inventory.LeachingFactoryContainer;
import com.mppl.recipe.ExtractingRecipeCache;
import com.mppl.registration.MPPLRegistration;
import mekanism.client.ClientRegistrationUtil;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** 客户端收到服务端配方同步后重建索引（数据包 /reload 也会触发） */
@EventBusSubscriber(modid = MPPLMod.MODID, value = Dist.CLIENT)
public final class MPPLClientEvents {

    private static final boolean SELFTEST = Boolean.getBoolean("mekanism_processing_line_extension.selftest");
    /** 依次自检的界面：0=浸出工厂(3 列) 1=微缩托卡马克 2=微缩仿星器 3=最大等级浸出工厂 4=化学浸出室 5=仿星器 JEI 6=托卡马克 JEI 7=浸出 JEI 8=等离子化工厂 9=高能反应工厂 10=世界截图 11=模组配置界面 12=化学品异步处理工厂 GUI 13=化学品异步处理 JEI 14=目标/停点变体选择界面 15=进程/中间体面板 16=研磨机 17=研磨工厂 18=大型异步工厂 19=研磨 JEI 20=集成矿物处理系统 GUI */
    private static final int PROBE_COUNT = 21;
    /** 每个界面停留 tick（自检/截图都要留时间） */
    private static final int PROBE_TICKS = 40;

    private static boolean done;
    private static int probeIndex;
    /** 机器人探针放置时玩家所在的固定原点；避免世界截图机位传送后 18–20 号探针搜索不到机器。 */
    private static net.minecraft.core.BlockPos guiSearchOrigin;
    private static boolean opened;
    private static boolean shotTaken;
    private static boolean grayShotTaken;
    private static boolean scrollShotTaken;
    private static boolean machineShotTaken;
    private static boolean pauseTestPending;
    private static boolean pauseTestOpened;
    private static int openTicks;
    private static int searchTicks;
    private static int csCounter;
    private static BlockPos csStart;
    private static boolean csTeleported;
    private static boolean csStarted;
    private static boolean csShot;
    private static int csShots;

    private MPPLClientEvents() {
    }

    @SubscribeEvent
    public static void onRecipesUpdated(RecipesUpdatedEvent event) {
        com.mppl.recipe.ProcessingRecipeCache.rebuild(event.getRecipeManager());
        ExtractingRecipeCache.rebuild(event.getRecipeManager());
        com.mppl.recipe.async.AsyncPlanCache.rebuild(event.getRecipeManager());
        com.mppl.recipe.GrindingRecipeCache.rebuild(event.getRecipeManager());
    }

    /**
     * 自检：依次自动打开浸出工厂与等离子化器 GUI，验证页签/gauge/槽位能正常构造与绘制，再自动关掉。
     * 只在 -Dmekanism_processing_line_extension.selftest=true 时生效。
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!SELFTEST) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // 冒烟时玩家/自动化按 ESC 会打开暂停界面；单人会暂停集成服务端，导致探针和
        // cleanup 永远走不完。自检期间自动关掉这个意外的暂停界面。
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            boolean intentionalPauseTest = pauseTestOpened;
            pauseTestOpened = false;
            mc.setScreen(null);
            if (intentionalPauseTest) {
                MPPLMod.LOGGER.info("[selftest] pause guard PASS (intentional pause screen closed)");
            } else {
                MPPLMod.LOGGER.info("[selftest] closing unexpected pause screen to keep probes running");
            }
            return;
        }
        if (pauseTestPending) {
            pauseTestPending = false;
            pauseTestOpened = true;
            mc.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
            MPPLMod.LOGGER.info("[selftest] opening intentional pause screen test");
            return;
        }
        if (done) {
            return;
        }
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (opened) {
            // 截图前把真实鼠标移出 GUI，避免探针截图被物品 tooltip 盖住。
            if (probeIndex == 20 && openTicks == 5) {
                try {
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4.0, 4.0);
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] could not move cursor for clean screenshots: {}",
                            error.toString());
                }
            }
            // 关界面之前用 MC 自己的截图 API 存一张，方便核对排版（存到实例 screenshots/ 下）
            if (!shotTaken && openTicks == PROBE_TICKS - 20) {
                shotTaken = true;
                String name = "mppl-probe" + probeIndex;
                try {
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, name,
                            mc.getMainRenderTarget(), component -> {
                            });
                    MPPLMod.LOGGER.info("[selftest] client screenshot {} saved", name);
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] screenshot failed: {}", error.toString());
                }
            }
            // probe 20 的同一界面内再截一张 4-10 局部链：核对未启用槽灰显、空机器槽加号与 25 倍系数。
            if (probeIndex == 20 && openTicks == PROBE_TICKS - 16) {
                if (mc.screen instanceof com.mppl.client.GuiIntegratedOreProcessor gui) {
                    seedIntegratedGuiView(gui.getTileEntity(), 4);
                    MPPLMod.LOGGER.info("[selftest] integrated GUI reseeded to route 4-10 for gray-state screenshot");
                }
            }
            if (probeIndex == 20 && !grayShotTaken && openTicks == PROBE_TICKS - 10) {
                grayShotTaken = true;
                try {
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "mppl-probe20-gray",
                            mc.getMainRenderTarget(), component -> {
                            });
                    MPPLMod.LOGGER.info("[selftest] client screenshot mppl-probe20-gray saved");
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] screenshot failed: {}", error.toString());
                }
            }
            // 再验证 9×n 输出缓存区的鼠标滚轮翻行：截一张滚动后的画面。
            if (probeIndex == 20 && openTicks == PROBE_TICKS - 8) {
                if (mc.screen instanceof com.mppl.client.GuiIntegratedOreProcessor gui) {
                    double scrollX = gui.getGuiLeft()
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS * 18 / 2.0;
                    double scrollY = gui.getGuiTop()
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y + 9;
                    boolean scrolled = gui.mouseScrolled(scrollX, scrollY, 0.0, -1.0);
                    MPPLMod.LOGGER.info("[selftest] integrated GUI output buffer wheel scroll consumed={}", scrolled);
                }
            }
            if (probeIndex == 20 && openTicks == PROBE_TICKS - 7) {
                if (mc.screen instanceof com.mppl.client.GuiIntegratedOreProcessor gui) {
                    try {
                        var method = Class.forName("mekanism.client.gui.VirtualSlotContainerScreen")
                                .getDeclaredMethod("findSlot", double.class, double.class);
                        method.setAccessible(true);
                        double hitX = gui.getGuiLeft()
                                + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X
                                + 4 * 18 + 8;
                        double hitY = gui.getGuiTop()
                                + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y
                                + 18 + 8;
                        Object hit = method.invoke(gui, hitX, hitY);
                        if (hit instanceof com.mppl.inventory.slot.ScrollableOutputContainerSlot slot) {
                            MPPLMod.LOGGER.info("[selftest] integrated GUI output hit after scroll row={} column={} active={}",
                                    slot.getBufferRow(), slot.getBufferColumn(), slot.isActive());
                        } else {
                            MPPLMod.LOGGER.warn("[selftest] integrated GUI output hit after scroll unexpected={}",
                                    hit == null ? "null" : hit.getClass().getName());
                        }
                    } catch (Throwable error) {
                        MPPLMod.LOGGER.warn("[selftest] integrated GUI output hit test failed: {}", error.toString());
                    }
                }
            }
            // 滑块：点住滚动条上端并拖到轨道下端，应该把视口直接拉到最后一页。
            if (probeIndex == 20 && openTicks == PROBE_TICKS - 6) {
                if (mc.screen instanceof com.mppl.client.GuiIntegratedOreProcessor gui) {
                    double sx = gui.getGuiLeft()
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_X
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_COLUMNS * 18 + 8;
                    double topY = gui.getGuiTop()
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y + 1;
                    double bottomY = gui.getGuiTop()
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_Y
                            + com.mppl.content.tile.TileEntityIntegratedOreProcessor.OUTPUT_BUFFER_VISIBLE_ROWS * 18 - 1;
                    boolean clicked = gui.mouseClicked(sx, topY, 0);
                    boolean dragged = gui.mouseDragged(sx, bottomY, 0, 0.0D, 0.0D);
                    boolean released = gui.mouseReleased(sx, bottomY, 0);
                    MPPLMod.LOGGER.info("[selftest] integrated GUI output slider clicked={} dragged={} released={} row={}",
                            clicked, dragged, released, gui.getOutputScrollRow());
                }
            }
            if (probeIndex == 20 && !scrollShotTaken && openTicks == PROBE_TICKS - 5) {
                scrollShotTaken = true;
                try {
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "mppl-probe20-scrolled",
                            mc.getMainRenderTarget(), component -> {
                            });
                    MPPLMod.LOGGER.info("[selftest] client screenshot mppl-probe20-scrolled saved");
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] screenshot failed: {}", error.toString());
                }
            }
            // 点击“机器”按钮切换到独立机器面板，再截图核对 5×2 机器槽、空槽加号与灰显。
            if (probeIndex == 20 && openTicks == PROBE_TICKS - 4) {
                if (mc.screen instanceof com.mppl.client.GuiIntegratedOreProcessor gui) {
                    boolean clicked = gui.mouseClicked(
                            gui.getGuiLeft() + com.mppl.content.tile.TileEntityIntegratedOreProcessor.GUI_WIDTH - 78 + 32,
                            gui.getGuiTop() + 6 + 8, 0);
                    if (!gui.isMachineView()) {
                        gui.setMachineView(true);
                    }
                    MPPLMod.LOGGER.info("[selftest] integrated GUI machine view clicked={} active={}",
                            clicked, gui.isMachineView());
                }
            }
            if (probeIndex == 20 && !machineShotTaken && openTicks == PROBE_TICKS - 2) {
                machineShotTaken = true;
                try {
                    net.minecraft.client.Screenshot.grab(mc.gameDirectory, "mppl-probe20-machines",
                            mc.getMainRenderTarget(), component -> {
                            });
                    MPPLMod.LOGGER.info("[selftest] client screenshot mppl-probe20-machines saved");
                } catch (Throwable error) {
                    MPPLMod.LOGGER.warn("[selftest] screenshot failed: {}", error.toString());
                }
            }
            if (++openTicks > PROBE_TICKS) {
                mc.setScreen(null);
                opened = false;
                searchTicks = 0;
                shotTaken = false;
                MPPLMod.LOGGER.info("[selftest] client GUI closed ok (probe {}/{})", probeIndex, PROBE_COUNT);
                if (++probeIndex >= PROBE_COUNT) {
                    done = true;
                    pauseTestPending = true;
                    MPPLMod.LOGGER.info("[selftest] client GUI probes done");
                }
            }
            return;
        }
        if (mc.screen != null) {
            return;
        }

        // probe 11：游戏内「模组配置」界面（NeoForge ConfigurationScreen）
        if (probeIndex == 11) {
            try {
                var container = net.neoforged.fml.ModList.get()
                        .getModContainerById(MPPLRegistration.MODID).orElse(null);
                if (container == null) {
                    done = true;
                    MPPLMod.LOGGER.warn("[selftest] config screen probe skipped: mod container not found");
                    return;
                }
                var screen = new com.mppl.client.MPPLConfigScreenFactory().createScreen(container, null);
                mc.setScreen(screen);
                opened = true;
                openTicks = 0;
                shotTaken = false;
                MPPLMod.LOGGER.info("[selftest] client GUI opened config screen {}",
                        screen.getClass().getName());
            } catch (Throwable error) {
                done = true;
                MPPLMod.LOGGER.warn("[selftest] config screen probe FAILED: {}", error.toString());
            }
            return;
        }
        // probe 10：不带 GUI 的世界内截图，用固定机位核对模型（透视/缺面/贴图错位都靠它复现）
        if (probeIndex == 10) {
            probeWorldShot(mc);
            return;
        }
        // probe 5/6/7/13：打开 JEI 页面，截一张验证 JEI 排版
        if (probeIndex == 5 || probeIndex == 6 || probeIndex == 7 || probeIndex == 13 || probeIndex == 19) {
            var jeiRuntime = com.mppl.client.jei.CEJeiPlugin.runtime();
            if (jeiRuntime == null) {
                done = true;
                MPPLMod.LOGGER.warn("[selftest] JEI runtime 不可用，跳过 JEI 截图");
                return;
            }
            var recipeType = probeIndex == 13
                    ? com.mppl.client.jei.CEJeiPlugin.ASYNC_TYPE
                    : probeIndex == 19
                        ? com.mppl.client.jei.CEJeiPlugin.GRINDING_TYPE
                        : probeIndex == 7
                            ? com.mppl.client.jei.ExtractingRecipeCategory.TYPE
                            : probeIndex == 5
                                ? com.mppl.client.jei.CEJeiPlugin.STELLARATOR_TYPE
                                : com.mppl.client.jei.CEJeiPlugin.PLASMA_TYPE;
            // 验证 gauge 悬停文本：Mek 的 ChemicalStackRenderer 会带上配方用量
            try {
                var processing = mc.level.getRecipeManager()
                        .getAllRecipesFor(MPPLRegistration.CRACKING_TYPE.get()).stream()
                        .map(net.minecraft.world.item.crafting.RecipeHolder::value)
                        .filter(r -> r.chemicalInput().isPresent())
                        .findFirst().orElse(null);
                if (processing != null) {
                    var stack = processing.chemicalInput().get().getRepresentations().get(0);
                    var renderer = new mekanism.client.recipe_viewer.jei.ChemicalStackRenderer(
                            Math.max(1L, stack.getAmount()), 16, 58);
                    var lines = renderer.getTooltip(stack,
                            net.minecraft.world.item.TooltipFlag.NORMAL);
                    MPPLMod.LOGGER.info("[selftest] jei chemical tooltip for {} -> {}",
                            stack.getChemical().getRegistryName(),
                            lines.stream().map(net.minecraft.network.chat.Component::getString)
                                    .collect(java.util.stream.Collectors.toList()));
                }
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] tooltip probe failed: {}", error.toString());
            }
            // 验证浸出配方的液体表示（tag 是否含 flowing 变体 → JEI 轮播导致「熔岩消失」）
            try {
                mc.level.getRecipeManager()
                        .getAllRecipesFor(MPPLRegistration.LEACHING_TYPE.get()).stream()
                        .map(net.minecraft.world.item.crafting.RecipeHolder::value)
                        .findFirst().ifPresent(first -> MPPLMod.LOGGER.info(
                                "[selftest] leaching fluid reps = {}",
                                first.fluidInput().getRepresentations().stream()
                                        .map(f -> f.getFluid() + "@" + f.getAmount())
                                        .collect(java.util.stream.Collectors.toList())));
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] fluid probe failed: {}", error.toString());
            }            // JEI 侧配方计数（排查 1/69 vs 68 的差异）
            try {
                var lookup = jeiRuntime.getRecipeManager().createRecipeLookup(recipeType);
                MPPLMod.LOGGER.info("[selftest] jei recipes for {} = {}",
                        recipeType.getUid(), lookup.get().toList().size());
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] jei count probe failed: {}", error.toString());
            }            jeiRuntime.getRecipesGui().showTypes(java.util.List.of(recipeType));
            opened = true;
            openTicks = 0;
            shotTaken = false;
            MPPLMod.LOGGER.info("[selftest] client GUI opened JEI category {}",
                    recipeType.getUid());
            return;
        }

        searchTicks++;
        if (guiSearchOrigin == null) {
            guiSearchOrigin = mc.player.blockPosition().immutable();
        }
        BlockPos origin = guiSearchOrigin;
        BlockPos found = null;
        int seen = 0;
        int radius = 12;
        // 用户存档常在地下/洞穴层（例如 y=-72），探针机放在高度图地表（y=-60）；只搜 ±4 会漏掉。
        int radiusY = 24;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radiusY, -radius),
                origin.offset(radius, radiusY, radius))) {
            var be = mc.level.getBlockEntity(pos);
            if (be == null) {
                continue;
            }
            boolean match = false;
            if (be instanceof TileEntityLeachingFactory factoryTile) {
                int processes = factoryTile.processes();
                match = switch (probeIndex) {
                    case 0 -> processes > 1 && processes < 15
                            && factoryTile.factorySeries() == com.mppl.content.FactorySeries.LEACHING;
                    case 3 -> processes >= 15;
                    case 4 -> processes == 1;
                    case 8 -> factoryTile.factorySeries() == com.mppl.content.FactorySeries.TOKAMAK;
                    case 9 -> factoryTile.factorySeries() == com.mppl.content.FactorySeries.STELLARATOR;
                    case 16 -> processes == 1
                            && factoryTile.factorySeries() == com.mppl.content.FactorySeries.GRINDING;
                    case 17 -> processes > 1
                            && factoryTile.factorySeries() == com.mppl.content.FactorySeries.GRINDING;
                    default -> false;
                };
            } else if (be instanceof TileEntityPlasmaIonizer) {
                match = probeIndex == 1;
            } else if (be instanceof com.mppl.content.tile.TileEntityMiniatureStellarator) {
                match = probeIndex == 2;
            } else if (be instanceof com.mppl.content.tile.TileEntityLargeChemicalAsyncProcessor) {
                match = probeIndex == 18;
            } else if (be instanceof TileEntityChemicalAsyncProcessor) {
                match = probeIndex == 12 || probeIndex == 14 || probeIndex == 15;
            } else if (be instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor) {
                match = probeIndex == 20;
            }
            if (match) {
                found = pos.immutable();
                break;
            }
            seen++;
        }
        if (found == null) {
            if (searchTicks > 600) {
                done = true;
                MPPLMod.LOGGER.warn("[selftest] client GUI probe {} skipped: nothing near {}", probeIndex, origin);
            } else if (searchTicks % 100 == 0) {
                MPPLMod.LOGGER.info("[selftest] client searching probe {}: tiles={} tick={}",
                        probeIndex, seen, searchTicks);
            }
            return;
        }

        try {
            var tile = mc.level.getBlockEntity(found);
            // 把鼠标挪到窗口角落，避免截图上盖着物品提示
            try {
                org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4.0, 4.0);
            } catch (Throwable ignored) {
            }
            if (tile instanceof TileEntityLeachingFactory factory) {
                LeachingFactoryContainer container =
                        new LeachingFactoryContainer(0, mc.player.getInventory(), factory);
                mc.setScreen(new GuiLeachingFactory(container, mc.player.getInventory(),
                        Component.literal("selftest")));
                MPPLMod.LOGGER.info("[selftest] client GUI opened factory at {} processes={} sorting={}",
                        found, factory.processes(), factory.isSorting());
            } else if (tile instanceof TileEntityPlasmaIonizer ionizer) {
                MekanismTileContainer<TileEntityPlasmaIonizer> container =
                        new MekanismTileContainer<>(MPPLRegistration.PLASMA_IONIZER_CONTAINER, 0,
                                mc.player.getInventory(), ionizer);
                mc.setScreen(new GuiPlasmaIonizer(container, mc.player.getInventory(),
                        Component.literal("selftest")));
                MPPLMod.LOGGER.info("[selftest] client GUI opened ionizer at {}", found);
            } else if (tile instanceof com.mppl.content.tile.TileEntityMiniatureStellarator stellarator) {
                MekanismTileContainer<com.mppl.content.tile.TileEntityMiniatureStellarator> container =
                        new MekanismTileContainer<>(MPPLRegistration.STELLARATOR_CONTAINER, 0,
                                mc.player.getInventory(), stellarator);
                mc.setScreen(new com.mppl.client.GuiMiniatureStellarator(container, mc.player.getInventory(),
                        Component.literal("selftest")));
                MPPLMod.LOGGER.info("[selftest] client GUI opened stellarator at {}", found);
            } else if (tile instanceof TileEntityChemicalAsyncProcessor asyncTile) {
                if (probeIndex == 14) {
                    mc.setScreen(new AsyncTargetScreen(found, asyncTile.getSelectedVariantId()));
                    MPPLMod.LOGGER.info("[selftest] client target screen opened at {}", found);
                } else {
                    // 客户端 probe 直接 new 容器、没有服务端容器同步；为了验证目标文字与 gauge 填充满，
                    // 在这里把客户端副本的显示数据填成一批王水（只影响客户端探针）。
                    mekanism.api.chemical.Chemical aqua = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                    "mekanismelements", "aqua_regia"));
                    if (aqua != null) {
                        asyncTile.applySyncedTarget(new mekanism.api.chemical.ChemicalStack(aqua, 1));
                        var variants = com.mppl.recipe.async.AsyncPlanCache.variantsFor(aqua);
                        int fullIndex = -1;
                        for (int i = 0; i < variants.size(); i++) {
                            if (variants.get(i).isFullExpansion()) {
                                fullIndex = i;
                                break;
                            }
                        }
                        if (fullIndex < 0 && !variants.isEmpty()) {
                            fullIndex = 0;
                        }
                        if (fullIndex >= 0) {
                            asyncTile.applySyncedVariantIndex(fullIndex);
                            // 按目标/变体锁定的罐位映射填充：每个输入罐只放它分到的化学品，
                            // 空闲罐保持为空；这条路径也验证客户端 getAssignedInput 与缓存一致。
                            for (int inputIndex = 0; inputIndex < TileEntityChemicalAsyncProcessor.INPUT_TANKS;
                                    inputIndex++) {
                                var tank = asyncTile.getInputTank(inputIndex);
                                var assigned = asyncTile.getAssignedInput(inputIndex);
                                if (tank != null && assigned != null) {
                                    tank.setStack(new mekanism.api.chemical.ChemicalStack(
                                            assigned, tank.getCapacity()));
                                }
                            }
                            for (int intermediateIndex = 0;
                                    intermediateIndex < TileEntityChemicalAsyncProcessor.INTERMEDIATE_TANKS;
                                    intermediateIndex++) {
                                var tank = asyncTile.getIntermediateTank(intermediateIndex);
                                var assigned = asyncTile.getAssignedIntermediate(intermediateIndex);
                                if (tank != null && assigned != null) {
                                    tank.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(
                                            assigned, Math.min(2000L, tank.getCapacity())));
                                }
                            }
                            if (asyncTile.getOutputTank() != null) {
                                asyncTile.getOutputTank().setStack(new mekanism.api.chemical.ChemicalStack(
                                        aqua, Math.min(4000L, asyncTile.getOutputTank().getCapacity())));
                            }
                        }
                    }
                    if (probeIndex == 15) {
                        // 进程面板自检：直接打开的客户端容器没有服务端同步，填入显示用的假进程状态。
                        var variant = asyncTile.getSelectedVariant();
                        if (variant != null) {
                            var intermediates = variant.intermediateChemicals();
                            for (int worker = 0; worker < TileEntityChemicalAsyncProcessor.WORKER_COUNT; worker++) {
                                if (worker < 2 && worker < intermediates.size()) {
                                    asyncTile.applySyncedWorkerOutput(worker,
                                            new mekanism.api.chemical.ChemicalStack(intermediates.get(worker), 1));
                                    asyncTile.applySyncedWorkerState(worker,
                                            TileEntityChemicalAsyncProcessor.WORKER_STATE_RUNNING);
                                    asyncTile.applySyncedWorkerProgress(worker, worker == 0 ? 35 : 80);
                                } else {
                                    asyncTile.applySyncedWorkerState(worker,
                                            worker == 2 ? TileEntityChemicalAsyncProcessor.WORKER_STATE_WAITING
                                                    : TileEntityChemicalAsyncProcessor.WORKER_STATE_IDLE);
                                    asyncTile.applySyncedWorkerProgress(worker, 0);
                                }
                            }
                        }
                    }
                    ChemicalAsyncProcessorContainer container =
                            new ChemicalAsyncProcessorContainer(0, mc.player.getInventory(), asyncTile);
                    com.mppl.client.GuiChemicalAsyncProcessor gui =
                            new com.mppl.client.GuiChemicalAsyncProcessor(container, mc.player.getInventory(),
                                    Component.literal("selftest"));
                    mc.setScreen(gui);
                    if (probeIndex == 12 || probeIndex == 15 || probeIndex == 18) {
                        long sideConfigTabs = gui.children().stream()
                                .filter(child -> child instanceof mekanism.client.gui.element.tab.window.GuiSideConfigurationTab<?>)
                                .count();
                        MPPLMod.LOGGER.info(
                                "[selftest] client async side config tabs probe={} count={}",
                                probeIndex, sideConfigTabs);
                    }
                    if (probeIndex == 15) {
                        gui.setProcessView(true);
                        MPPLMod.LOGGER.info("[selftest] client process panel opened at {}", found);
                    } else {
                        MPPLMod.LOGGER.info("[selftest] client GUI opened chemical async at {}", found);
                    }
                }
            } else if (tile instanceof com.mppl.content.tile.TileEntityIntegratedOreProcessor integrated) {
                seedIntegratedGuiView(integrated);
                com.mppl.inventory.IntegratedOreProcessorContainer container =
                        new com.mppl.inventory.IntegratedOreProcessorContainer(0, mc.player.getInventory(), integrated);
                grayShotTaken = false;
                scrollShotTaken = false;
                machineShotTaken = false;
                mc.setScreen(new com.mppl.client.GuiIntegratedOreProcessor(container, mc.player.getInventory(),
                        Component.literal("selftest")));
                MPPLMod.LOGGER.info("[selftest] client GUI opened integrated ore system at {}", found);
            }
            opened = true;
            openTicks = 0;
            shotTaken = false;
        } catch (Throwable error) {
            done = true;
            MPPLMod.LOGGER.warn("[selftest] client GUI probe {} FAILED: {}", probeIndex, error.toString());
            error.printStackTrace();
        }
    }

    /**
     * probe 20：直接 new 客户端容器不会经过服务端容器同步，这里只填客户端副本的显示数据。
     * 默认是 1-10 全链；另用 {@code startStage=4} 的第二张截图核对未启用槽灰显与空机器槽加号。
     */
    private static void seedIntegratedGuiView(com.mppl.content.tile.TileEntityIntegratedOreProcessor tile) {
        seedIntegratedGuiView(tile, 1);
    }

    /** Use the preferred optional-tier module when present, otherwise the always-available base module. */
    private static String availableModule(String preferred, String fallback) {
        return MPPLRegistration.MODULE_ITEMS.containsKey(preferred) ? preferred : fallback;
    }

    private static void seedIntegratedGuiView(com.mppl.content.tile.TileEntityIntegratedOreProcessor tile,
                                               int startStage) {
        try {
            var modules = tile.getModuleSlots();
            String[] moduleIds = new String[11];
            moduleIds[1] = "basic_universal_module";
            moduleIds[2] = "antiproton_synthesis_module_4";
            moduleIds[3] = "ultimate_universal_module";
            moduleIds[4] = availableModule("infinite_multiversal_universal_module", "basic_universal_module");
            moduleIds[5] = availableModule("absolute_overclocked_universal_module", "basic_universal_module");
            moduleIds[6] = availableModule("infinite_multiversal_universal_module", "basic_universal_module");
            moduleIds[7] = availableModule("creative_universal_module", "basic_universal_module");
            moduleIds[8] = "basic_universal_module";
            moduleIds[9] = availableModule("absolute_universal_module", "basic_universal_module");
            moduleIds[10] = availableModule("infinite_multiversal_universal_module", "basic_universal_module");
            for (int stage = 1; stage <= 10; stage++) {
                if (modules != null && modules[stage - 1] != null) {
                    var item = moduleIds[stage] == null ? null
                            : MPPLRegistration.MODULE_ITEMS.get(moduleIds[stage]);
                    if (stage >= startStage && item != null) {
                        modules[stage - 1].setStack(new ItemStack(item.get()));
                    } else {
                        modules[stage - 1].setStack(ItemStack.EMPTY);
                    }
                }
            }
            tile.getOreInputSlot().setStack(new ItemStack(net.minecraft.world.item.Items.COPPER_ORE, 32));
            tile.getFluoriteSlot().setStack(new ItemStack(
                    mekanism.common.registries.MekanismItems.FLUORITE_DUST.get(), 64));

            String[][] intermediates = {
                    {"mekanism_processing_line_extension", "copper_pellet", "16"},
                    {"mekanism_processing_line_extension", "copper_fragment", "64"},
                    {"mekanism_processing_line_extension", "dirty_copper_crystal", "32"},
                    {"mekanism", "crystal_copper", "16"},
                    {"mekanism", "shard_copper", "32"},
                    {"mekanism", "clump_copper", "24"}
            };
            var slots = tile.getIntermediateSlots();
            if (slots != null) {
                var intermediateStages = com.mppl.content.tile.TileEntityIntegratedOreProcessor.INTERMEDIATE_STAGES;
                for (int i = 0; i < slots.length && i < intermediates.length; i++) {
                    if (slots[i] == null) {
                        continue;
                    }
                    if (intermediateStages[i] < startStage) {
                        slots[i].setStack(ItemStack.EMPTY);
                    } else {
                        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                        intermediates[i][0], intermediates[i][1]));
                        if (item != null) {
                            slots[i].setStack(new ItemStack(item, Integer.parseInt(intermediates[i][2])));
                        }
                    }
                }
            }
            var outItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "dirty_dust_copper"));
            var outputs = tile.getOutputSlots();
            if (outItem != null && outputs != null) {
                // 让末端单槽和 9×n 输出缓存区都有可见数量；末端 32768 与缓存每槽 4096 的容量由机器槽定义保证。
                // 每行错开 3 格，这样滚轮翻行截图能直接看出行内容确实变化。
                int[] counts = {64, 56, 48, 40, 32, 24, 16, 8, 1};
                for (int i = 0; i < outputs.length; i++) {
                    if (outputs[i] != null) {
                        int count;
                        if (i == 0) {
                            count = counts[0];
                        } else {
                            int bufferIndex = i - 1;
                            int row = bufferIndex / 9;
                            int col = bufferIndex % 9;
                            count = counts[(col + row * 3) % counts.length];
                        }
                        outputs[i].setStack(new ItemStack(outItem, count));
                    }
                }
            }

            String[][] chemicals = {
                    {"mekanism", "antimatter"}, {"mekanismgenerators", "fusion_fuel"},
                    {"mekanismelements", "aqua_regia"}, {"mekanism", "sulfuric_acid"},
                    {"mekanism", "hydrogen_chloride"}, {"mekanism", "oxygen"}
            };
            for (int i = 0; i < chemicals.length; i++) {
                var chemical = mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(chemicals[i][0], chemicals[i][1]));
                var tank = tile.getExternalChemicalTank(i);
                if (chemical != null && tank != null) {
                    tank.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(chemical, tank.getCapacity()));
                }
            }
            var dirty = tile.getDirtySlurryTank();
            if (dirty != null) {
                dirty.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(
                        mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "dirty_copper")),
                        Math.min(4000L, dirty.getCapacity())));
            }
            var clean = tile.getCleanSlurryTank();
            if (clean != null) {
                clean.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(
                        mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mekanism", "clean_copper")),
                        Math.min(2000L, clean.getCapacity())));
            }
            var plasma = tile.getPlasmaTank();
            if (plasma != null) {
                if (startStage > 1) {
                    plasma.setEmpty();
                } else {
                    plasma.setStackUnchecked(new mekanism.api.chemical.ChemicalStack(
                            mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.get(
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                            MPPLRegistration.MODID, "copper_plasma")),
                            Math.min(800L, plasma.getCapacity())));
                }
            }
            var lava = tile.getExternalFluidTank(0);
            if (lava != null) {
                lava.insert(new net.neoforged.neoforge.fluids.FluidStack(
                        net.minecraft.world.level.material.Fluids.LAVA, lava.getCapacity()),
                        mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            }
            var water = tile.getExternalFluidTank(1);
            if (water != null) {
                water.insert(new net.neoforged.neoforge.fluids.FluidStack(
                        net.minecraft.world.level.material.Fluids.WATER, water.getCapacity()),
                        mekanism.api.Action.EXECUTE, mekanism.api.AutomationType.INTERNAL);
            }
            tile.getEnergyContainer().setEnergy(tile.getEnergyContainer().getMaxEnergy() / 2);
            tile.applySyncedTargetEntry(new ItemStack(net.minecraft.world.item.Items.COPPER_ORE));
            tile.applySyncedRouteStart(startStage);
            for (int stage = 1; stage <= com.mppl.content.tile.TileEntityIntegratedOreProcessor.STAGE_COUNT; stage++) {
                tile.applySyncedStageProgress(stage,
                        stage >= startStage ? 15 + (stage * 13) % 70 : 0);
            }
            tile.applySyncedStatus(com.mppl.content.tile.TileEntityIntegratedOreProcessor.STATUS_RUNNING);
        } catch (Throwable error) {
            MPPLMod.LOGGER.warn("[selftest] integrated GUI display seed failed: {}", error.toString());
        }
    }

    /**
     * probe 8：世界截图。机位由服务端传送（{@code CAMERA_AT_TICK}），这里只等「玩家被打包传走」，
     * 再等 20 tick 让区块/光照稳定后截图。
     */
    private static void probeWorldShot(Minecraft mc) {
        if (!csStarted) {
            csStarted = true;
            csStart = mc.player.blockPosition();
            csTeleported = false;
            csCounter = 0;
        }
        csCounter++;
        if (!csTeleported) {
            if (csStart != null && csStart.distSqr(mc.player.blockPosition()) > 1.5) {
                csTeleported = true;
                csShot = false;
                csCounter = 0;
                csStart = mc.player.blockPosition();
                // 世界截图不要手/快捷栏/HUD tooltip 遮住机器几何；拍完即恢复。
                mc.options.hideGui = true;
                MPPLMod.LOGGER.info("[selftest] world shot camera arrived at {}", mc.player.blockPosition());
            } else if (csCounter > 1800) {
                mc.options.hideGui = false;
                done = true;
                MPPLMod.LOGGER.warn("[selftest] world shot probe skipped: 未收到机位传送");
            }
            return;
        }
        // 注意：这里不能再 ++，否则计数每次 +2 会跳过 25
        if (csCounter >= 25 && !csShot) {
            csShot = true;
            String name = "mppl-world-" + csShots;
            csShots++;
            try {
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), component -> {
                });
                mc.options.hideGui = false;
                MPPLMod.LOGGER.info("[selftest] world screenshot {} saved", name);
            } catch (Throwable error) {
                MPPLMod.LOGGER.warn("[selftest] world screenshot failed: {}", error.toString());
            }
        }
        if (csCounter > 32) {
            csCounter = 0;
            csStarted = false;
            csTeleported = false;
            csShot = false;
            if (csShots < 5) {
                return;
            }
            probeIndex++;
            if (probeIndex >= PROBE_COUNT) {
                done = true;
                MPPLMod.LOGGER.info("[selftest] client GUI probes done");
            }
        }
    }

    /**
     * Mekanism's FluidDeferredRegister only stores the still/flowing textures on its
     * MekanismFluidType; the client extension object must be registered for the bucket
     * (DynamicFluidContainerModel) and fluid rendering to find them. Mekanism does this for
     * its own register, so the extension must be registered for this mod's register too.
     */
    @EventBusSubscriber(modid = MPPLMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ClientExtensions {
        private ClientExtensions() {
        }

        @SubscribeEvent
        public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
            ClientRegistrationUtil.registerFluidExtensions(event, MPPLRegistration.FLUIDS);
        }

        @SubscribeEvent
        public static void registerBucketColors(RegisterColorHandlersEvent.Item event) {
            ClientRegistrationUtil.registerBucketColorHandler(event, MPPLRegistration.FLUIDS);
        }
    }
}
