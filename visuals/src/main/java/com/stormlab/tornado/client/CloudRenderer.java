package com.stormlab.tornado.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.Random;

/** Client-only replacement for the flat vanilla cloud sheet. */
public final class CloudRenderer {
    private static final ResourceLocation PUFF = new ResourceLocation("tornadomod", "textures/puff.png");
    private static final int GRID = 7;

    private CloudRenderer() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY
                || !ClientSetup.REPLACE_CLOUDS.get()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Camera camera = event.getCamera();
        var cp = camera.getPosition();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        int q = ClientSetup.QUALITY.get();
        int grid = q == 0 ? 4 : q == 1 ? 5 : q == 2 ? 6 : GRID;
        float weather = mc.level.isThundering() ? 1.0f : mc.level.isRaining() ? 0.82f : 0.54f;
        float alpha = mc.level.isThundering() ? 0.67f : mc.level.isRaining() ? 0.60f : 0.48f;
        long seed = mc.level.getGameTime() / 4;
        double originX = Math.floor(cp.x / 32.0) * 32.0;
        double originZ = Math.floor(cp.z / 32.0) * 32.0;
        float altitude = (float) Math.max(cp.y + 42.0, 128.0);
        PoseStackAccess.draw(event, camera, left, up, originX, originZ, altitude, grid, seed, weather, alpha);
    }

    /** Kept separate so the render state has one small, allocation-free hot path. */
    private static final class PoseStackAccess {
        static void draw(RenderLevelStageEvent event, Camera camera, Vector3f left, Vector3f up,
                         double ox, double oz, float altitude, int grid, long seed,
                         float weather, float alpha) {
            var poseStack = event.getPoseStack();
            var cam = camera.getPosition();
            Matrix4f mat = poseStack.last().pose();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
            RenderSystem.setShaderTexture(0, PUFF);
            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            for (int gx = -grid; gx <= grid; gx++) for (int gz = -grid; gz <= grid; gz++) {
                Random random = new Random(seed + gx * 73428767L + gz * 912931L);
                double x = ox + gx * 32.0 + (random.nextDouble() - 0.5) * 24.0;
                double z = oz + gz * 32.0 + (random.nextDouble() - 0.5) * 24.0;
                double y = altitude + (random.nextDouble() - 0.5) * 18.0;
                float size = 13.0f + random.nextFloat() * 18.0f;
                float light = 0.79f + random.nextFloat() * 0.21f;
                float gray = light * (1.0f - 0.34f * weather);
                float blue = gray * (1.0f - 0.06f * weather);
                float a = alpha * (0.72f + random.nextFloat() * 0.28f);
                float ax = left.x() * size, ay = left.y() * size, az = left.z() * size;
                float bx = up.x() * size * 0.60f, by = up.y() * size * 0.60f, bz = up.z() * size * 0.60f;
                float px = (float)(x - cam.x), py = (float)(y - cam.y), pz = (float)(z - cam.z);
                vertex(buf, mat, px-ax-bx, py-ay-by, pz-az-bz, gray, gray, blue, a, 0, 1);
                vertex(buf, mat, px-ax+bx, py-ay+by, pz-az+bz, gray, gray, blue, a, 0, 0);
                vertex(buf, mat, px+ax+bx, py+ay+by, pz+az+bz, gray, gray, blue, a, 1, 0);
                vertex(buf, mat, px+ax-bx, py+ay-by, pz+az-bz, gray, gray, blue, a, 1, 1);
            }
            BufferUploader.drawWithShader(buf.end());
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }

        private static void vertex(BufferBuilder buf, Matrix4f mat, float x, float y, float z,
                                   float r, float g, float b, float a, float u, float v) {
            buf.vertex(mat, x, y, z).color(r, g, b, a).uv(u, v).endVertex();
        }
    }
}
