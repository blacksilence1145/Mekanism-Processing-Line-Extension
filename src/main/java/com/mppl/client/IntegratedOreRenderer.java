package com.mppl.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mppl.content.tile.IntegratedOreGeometry;
import com.mppl.content.tile.IntegratedOrePorts;
import com.mppl.content.tile.TileEntityIntegratedOreProcessor;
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

/**
 * 集成矿物处理系统的占位 BER：控制器方块自身画一格，其余 29 格用同一占位方块模型补齐 5×2×3。
 * 正/背面固定端口沿用 Mek/MekMM 的 6×6 LED 环贴图，以自发光叠加面片绘制；
 * 等正式分体模型完成后，可只保留端口绘制部分。
 */
public final class IntegratedOreRenderer implements BlockEntityRenderer<TileEntityIntegratedOreProcessor> {

    private static final ResourceLocation ITEM_LED = texture("port_led_item");
    private static final ResourceLocation CHEMICAL_LED = texture("port_led_chemical");
    private static final ResourceLocation FLUID_LED = texture("port_led_fluid");
    private static final ResourceLocation ENERGY_LED = texture("port_led_energy");

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(MPPLRegistration.MODID, "textures/block/port/" + name + ".png");
    }

    @Override
    public void render(TileEntityIntegratedOreProcessor tile, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = tile.getBlockState();
        Direction facing = IntegratedOreGeometry.facing(state);
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();

        for (int[] cell : IntegratedOreGeometry.BOUNDING_CELLS) {
            poseStack.pushPose();
            poseStack.translate(
                    IntegratedOreGeometry.worldX(facing, cell[0], cell[2]),
                    cell[1],
                    IntegratedOreGeometry.worldZ(facing, cell[0], cell[2]));
            blockRenderer.renderSingleBlock(state, poseStack, bufferSource, packedLight, packedOverlay);
            poseStack.popPose();
        }

        for (IntegratedOrePorts.Port port : IntegratedOrePorts.PORTS) {
            ResourceLocation texture = switch (port.kind()) {
                case ORE_INPUT, ORDER_INPUT, FLUORITE_INPUT, ITEM_OUTPUT -> ITEM_LED;
                case CHEMICAL_INPUT -> CHEMICAL_LED;
                case FLUID_INPUT -> FLUID_LED;
                case ENERGY_INPUT -> ENERGY_LED;
            };
            Direction normal = port.face() == IntegratedOrePorts.Face.FRONT
                    ? facing : facing.getOpposite();
            renderPort(poseStack, bufferSource, packedLight, packedOverlay, texture, facing, port, normal);
        }
    }

    private static void renderPort(PoseStack poseStack, MultiBufferSource bufferSource,
                                   int packedLight, int packedOverlay, ResourceLocation texture,
                                   Direction facing, IntegratedOrePorts.Port port, Direction normal) {
        int dx = IntegratedOreGeometry.worldX(facing, port.x(), port.z());
        int dz = IntegratedOreGeometry.worldZ(facing, port.x(), port.z());
        float centerX = dx + 0.5F + normal.getStepX() * 0.503F;
        float centerY = port.y() + 0.5F + normal.getStepY() * 0.503F;
        float centerZ = dz + 0.5F + normal.getStepZ() * 0.503F;
        Direction tangent = normal.getClockWise();
        // Mek/MekMM 的端口 LED 是 6×6px；在 16px 方块面上就是 0.375 格，半宽 0.1875。
        float half = 0.1875F;
        float tx = tangent.getStepX() * half;
        float tz = tangent.getStepZ() * half;
        float halfY = half;

        float x0 = centerX - tx;
        float z0 = centerZ - tz;
        float x1 = centerX + tx;
        float z1 = centerZ + tz;
        float y0 = centerY - halfY;
        float y1 = centerY + halfY;

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = poseStack.last();
        float nx = normal.getStepX();
        float ny = normal.getStepY();
        float nz = normal.getStepZ();
        // 端口 LED 自发光，不随环境光变暗。
        int ledLight = LightTexture.FULL_BRIGHT;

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
    public AABB getRenderBoundingBox(TileEntityIntegratedOreProcessor tile) {
        BlockPos pos = tile.getBlockPos();
        return new AABB(pos.getX() - 2, pos.getY(), pos.getZ() - 2,
                pos.getX() + 3, pos.getY() + 3, pos.getZ() + 3);
    }

    @EventBusSubscriber(modid = MPPLRegistration.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Renderers {
        private Renderers() {
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(
                    MPPLRegistration.INTEGRATED_ORE_PROCESSING_SYSTEM_TILE.get(),
                    context -> new IntegratedOreRenderer());
        }
    }
}
