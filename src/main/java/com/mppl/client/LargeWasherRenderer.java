package com.mppl.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mppl.content.tile.LargeAsyncGeometry;
import com.mppl.content.tile.TileEntityLargeChemicalWasher;
import com.mppl.registration.MPPLRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 大型化学清洗机的正文方块渲染：控制器自身画一格，其余 26 个 bounding 格复用同一个占位方块模型，
 * 凑出 3×3×3 外观；端口用自发光 LED 面片标出。
 */
public final class LargeWasherRenderer implements BlockEntityRenderer<TileEntityLargeChemicalWasher> {

    private static final ResourceLocation FLUID_LED = texture("port_led_fluid");
    private static final ResourceLocation CHEMICAL_LED = texture("port_led_chemical");
    private static final ResourceLocation ENERGY_LED = texture("port_led_energy");

    private enum PortFace {
        FRONT, BACK, LEFT, RIGHT
    }

    private enum PortKind {
        FLUID_INPUT, CHEMICAL_INPUT, CHEMICAL_OUTPUT, ENERGY
    }

    private record Port(int x, int y, int z, PortFace face, PortKind kind) {
    }

    private static final List<Port> PORTS = ports();

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID,
                "textures/block/port/" + name + ".png");
    }

    private static List<Port> ports() {
        List<Port> ports = new ArrayList<>();
        // 左面正中：水输入。
        ports.add(new Port(-1, 1, 0, PortFace.LEFT, PortKind.FLUID_INPUT));
        // 右面正中：污浊浆液输入。
        ports.add(new Port(1, 1, 0, PortFace.RIGHT, PortKind.CHEMICAL_INPUT));
        // 背面底部中心：能量输入。
        ports.add(new Port(0, 0, 1, PortFace.BACK, PortKind.ENERGY));
        // 正面底部中心：纯净浆液输出。
        ports.add(new Port(0, 0, -1, PortFace.FRONT, PortKind.CHEMICAL_OUTPUT));
        return List.copyOf(ports);
    }

    @Override
    public void render(TileEntityLargeChemicalWasher tile, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = tile.getBlockState();
        Direction facing = LargeAsyncGeometry.facing(state);
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();

        for (int[] cell : LargeAsyncGeometry.BOUNDING_CELLS) {
            poseStack.pushPose();
            poseStack.translate(
                    LargeAsyncGeometry.worldX(facing, cell[0], cell[2]),
                    cell[1],
                    LargeAsyncGeometry.worldZ(facing, cell[0], cell[2]));
            blockRenderer.renderSingleBlock(state, poseStack, bufferSource, packedLight, packedOverlay);
            poseStack.popPose();
        }

        for (Port port : PORTS) {
            ResourceLocation texture = switch (port.kind) {
                case FLUID_INPUT -> FLUID_LED;
                case CHEMICAL_INPUT, CHEMICAL_OUTPUT -> CHEMICAL_LED;
                case ENERGY -> ENERGY_LED;
            };
            renderPort(poseStack, bufferSource, packedLight, packedOverlay, texture, facing, port);
        }
    }

    private static void renderPort(PoseStack poseStack, MultiBufferSource bufferSource,
                                   int packedLight, int packedOverlay, ResourceLocation texture,
                                   Direction facing, Port port) {
        Direction normal = switch (port.face) {
            case FRONT -> LargeAsyncGeometry.front(facing);
            case BACK -> LargeAsyncGeometry.back(facing);
            case LEFT -> LargeAsyncGeometry.left(facing);
            case RIGHT -> LargeAsyncGeometry.right(facing);
        };
        int dx = LargeAsyncGeometry.worldX(facing, port.x, port.z);
        int dz = LargeAsyncGeometry.worldZ(facing, port.x, port.z);
        float centerX = dx + 0.5F + normal.getStepX() * 0.503F;
        float centerY = port.y + 0.5F + normal.getStepY() * 0.503F;
        float centerZ = dz + 0.5F + normal.getStepZ() * 0.503F;
        Direction tangent = normal.getClockWise();
        float half = 0.1875F;
        float tx = tangent.getStepX() * half;
        float tz = tangent.getStepZ() * half;
        float y0 = centerY - half;
        float y1 = centerY + half;
        float x0 = centerX - tx;
        float z0 = centerZ - tz;
        float x1 = centerX + tx;
        float z1 = centerZ + tz;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = poseStack.last();
        int ledLight = LightTexture.FULL_BRIGHT;
        float nx = normal.getStepX();
        float ny = normal.getStepY();
        float nz = normal.getStepZ();
        vertex(consumer, pose, x0, y0, z0, 0.0F, 1.0F, nx, ny, nz, ledLight, packedOverlay);
        vertex(consumer, pose, x1, y0, z1, 1.0F, 1.0F, nx, ny, nz, ledLight, packedOverlay);
        vertex(consumer, pose, x1, y1, z1, 1.0F, 0.0F, nx, ny, nz, ledLight, packedOverlay);
        vertex(consumer, pose, x0, y1, z0, 0.0F, 0.0F, nx, ny, nz, ledLight, packedOverlay);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int packedLight, int packedOverlay) {
        consumer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(TileEntityLargeChemicalWasher tile) {
        BlockPos pos = tile.getBlockPos();
        return new AABB(pos.getX() - 1, pos.getY(), pos.getZ() - 1,
                pos.getX() + 2, pos.getY() + 3, pos.getZ() + 2);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Renderers {
        private Renderers() {
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(
                    MPPLRegistration.LARGE_CHEMICAL_WASHER_TILE.get(),
                    context -> new LargeWasherRenderer());
        }
    }
}
