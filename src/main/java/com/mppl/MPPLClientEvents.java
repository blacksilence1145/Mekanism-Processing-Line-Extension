package com.mppl;

import com.mppl.client.GuiLeachingFactory;
import com.mppl.client.GuiPlasmaIonizer;
import com.mppl.content.tile.TileEntityLeachingFactory;
import com.mppl.content.tile.TileEntityPlasmaIonizer;
import com.mppl.inventory.LeachingFactoryContainer;
import com.mppl.recipe.ExtractingRecipeCache;
import com.mppl.registration.MPPLRegistration;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;

/** 客户端收到服务端配方同步后重建索引（数据包 /reload 也会触发） */
@EventBusSubscriber(modid = MPPLMod.MODID, value = Dist.CLIENT)
public final class MPPLClientEvents {

    private static final boolean SELFTEST = Boolean.getBoolean("mekanism_processing_line_extension.selftest");
    /** 依次自检的界面：0=浸出工厂(3 列) 1=微缩托卡马克 2=微缩仿星器 3=浸出工厂(19 列) 4=化学浸出室 5=仿星器 JEI 6=托卡马克 JEI 7=浸出 JEI 8=世界截图 9=模组配置界面 */
    private static final int PROBE_COUNT = 12;
    /** 每个界面停留 tick（自检/截图都要留时间） */
    private static final int PROBE_TICKS = 40;

    private static boolean done;
    private static int probeIndex;
    private static boolean opened;
    private static boolean shotTaken;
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
    }

    /**
     * 自检：依次自动打开浸出工厂与等离子化器 GUI，验证页签/gauge/槽位能正常构造与绘制，再自动关掉。
     * 只在 -Dmekanism_processing_line_extension.selftest=true 时生效。
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!SELFTEST || done) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        if (opened) {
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
            if (++openTicks > PROBE_TICKS) {
                mc.setScreen(null);
                opened = false;
                searchTicks = 0;
                shotTaken = false;
                MPPLMod.LOGGER.info("[selftest] client GUI closed ok (probe {}/{})", probeIndex, PROBE_COUNT);
                if (++probeIndex >= PROBE_COUNT) {
                    done = true;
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
        // probe 5/6：打开 JEI 里两台单体机的配方页，各截一张验证 JEI 排版
        if (probeIndex == 5 || probeIndex == 6 || probeIndex == 7) {
            var jeiRuntime = com.mppl.client.jei.CEJeiPlugin.runtime();
            if (jeiRuntime == null) {
                done = true;
                MPPLMod.LOGGER.warn("[selftest] JEI runtime 不可用，跳过 JEI 截图");
                return;
            }
            var recipeType = probeIndex == 7
                    ? com.mppl.client.jei.ExtractingRecipeCategory.TYPE
                    : probeIndex == 5
                        ? com.mppl.client.jei.CEJeiPlugin.STELLARATOR_TYPE
                        : com.mppl.client.jei.CEJeiPlugin.PLASMA_TYPE;
            // 验证 gauge 悬停文本：Mek 的 ChemicalStackRenderer 会带上配方用量
            try {
                var processing = mc.level.getRecipeManager()
                        .getAllRecipesFor(MPPLRegistration.PROCESSING_TYPE.get()).stream()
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
                        .getAllRecipesFor(MPPLRegistration.EXTRACTING_TYPE.get()).stream()
                        .map(net.minecraft.world.item.crafting.RecipeHolder::value)
                        .findFirst().ifPresent(first -> MPPLMod.LOGGER.info(
                                "[selftest] extracting fluid reps = {}",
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
        BlockPos origin = mc.player.blockPosition();
        BlockPos found = null;
        int seen = 0;
        int radius = 12;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -4, -radius), origin.offset(radius, 4, radius))) {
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
                    default -> false;
                };
            } else if (be instanceof TileEntityPlasmaIonizer) {
                match = probeIndex == 1;
            } else if (be instanceof com.mppl.content.tile.TileEntityMiniatureStellarator) {
                match = probeIndex == 2;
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
                MPPLMod.LOGGER.info("[selftest] world shot camera arrived at {}", mc.player.blockPosition());
            } else if (csCounter > 1800) {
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
            if (csShots < 2) {
                return;
            }
            probeIndex++;
            if (probeIndex >= PROBE_COUNT) {
                done = true;
                MPPLMod.LOGGER.info("[selftest] client GUI probes done");
            }
        }
    }}
