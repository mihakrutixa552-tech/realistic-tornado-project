package com.stormlab.tornado.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.stormlab.tornado.Form;
import com.stormlab.tornado.Tornado;
import com.stormlab.tornado.TornadoMod;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class TornadoRenderer {
    private static final ResourceLocation NOISE = new ResourceLocation(TornadoMod.ID, "textures/funnel.png");
    private static final ResourceLocation PUFF = new ResourceLocation(TornadoMod.ID, "textures/puff.png");
    private static BufferBuilder buf;
    private static Matrix4f mat;
    private static Vector3f left, up;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ClientState.list.isEmpty()) return;
        Camera cam = e.getCamera();
        var c = cam.getPosition();
        left = cam.getLeftVector();
        up = cam.getUpVector();
        PoseStack ps = e.getPoseStack();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        List<Tornado> sorted = new ArrayList<>(ClientState.list);
        sorted.sort(Comparator.comparingDouble(ClientState::distance).reversed());
        boolean firstVolume = true;
        for (Tornado t : sorted) {
            if (ClientState.distance(t) > ClientSetup.VIEW.get()) continue;
            float pt = e.getPartialTick();
            ps.pushPose();
            ps.translate(t.x - c.x, t.y - c.y, t.z - c.z);
            mat = ps.last().pose();
            if (VolumeRenderer.ready()) {
                VolumeRenderer.draw(t, t.age + pt, mat, firstVolume);
                firstVolume = false;
                RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
                drawDebris(t, t.age + pt);
            } else {
                draw(t, t.age + pt);
            }
            ps.popPose();
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void begin(ResourceLocation tex) {
        RenderSystem.setShaderTexture(0, tex);
        buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
    }

    private static void end() { BufferUploader.drawWithShader(buf.end()); }

    private static void v(double x, double y, double z, float g, float a, float u, float w) {
        buf.vertex(mat, (float) x, (float) y, (float) z).color(g * 0.96f, g, g * 1.03f > 1 ? 1 : g * 1.03f, a).uv(u, w).endVertex();
    }

    /** Билборд-клуб облака или пыли. */
    private static void puff(double x, double y, double z, float s, float r, float g, float b, float a) {
        float ax = left.x() * s, ay = left.y() * s, az = left.z() * s;
        float bx = up.x() * s, by = up.y() * s, bz = up.z() * s;
        buf.vertex(mat, (float) x - ax - bx, (float) y - ay - by, (float) z - az - bz).color(r, g, b, a).uv(0, 1).endVertex();
        buf.vertex(mat, (float) x - ax + bx, (float) y - ay + by, (float) z - az + bz).color(r, g, b, a).uv(0, 0).endVertex();
        buf.vertex(mat, (float) x + ax + bx, (float) y + ay + by, (float) z + az + bz).color(r, g, b, a).uv(1, 0).endVertex();
        buf.vertex(mat, (float) x + ax - bx, (float) y + ay - by, (float) z + az - bz).color(r, g, b, a).uv(1, 1).endVertex();
    }

    /** Вращающаяся оболочка воронки. */
    private static void funnel(Tornado t, double time, double ox, double oz, boolean sub,
                               float scale, float gray, float alpha, float spin) {
        int q = ClientSetup.QUALITY.get();
        int seg = 14 + q * 6, rings = 18 + q * 7;
        if (sub || ClientState.distance(t) > 320) { seg = Math.max(10, seg*2/3); rings = Math.max(14, rings*2/3); }
        float low = 1 - t.touchdown();
        double rot = time * t.wind * 0.00012 * spin;
        for (int i = 0; i < rings; i++) {
            float h0 = i / (float) rings, h1 = (i + 1) / (float) rings;
            if (h1 < low) continue;
            double[] b0 = t.form.bend(h0, t.height, time, t.wobble), b1 = t.form.bend(h1, t.height, time, t.wobble);
            if (sub) {
                double[] lean = t.form.subLean(t.height);
                b0 = new double[]{lean[0] * h0 * h0, lean[1] * h0 * h0};
                b1 = new double[]{lean[0] * h1 * h1, lean[1] * h1 * h1};
            }
            float r0 = ring(t, h0, time, sub, scale, low), r1 = ring(t, h1, time, sub, scale, low);
            float a0 = alpha * Mth.clamp((h0 - low) * 5 + 0.1f, 0, 1), a1 = alpha * Mth.clamp((h1 - low) * 5 + 0.1f, 0, 1);
            float g0 = gray * (1 - 0.45f * h0), g1 = gray * (1 - 0.45f * h1);
            for (int s = 0; s < seg; s++) {
                double p = s * Math.PI * 2 / seg, n = (s + 1) * Math.PI * 2 / seg;
                float u0 = (float) (s * 2.0 / seg - rot % 1), u1 = (float) ((s + 1) * 2.0 / seg - rot % 1);
                float tw0 = h0 * 1.2f, tw1 = h1 * 1.2f;
                float lp = 0.73f + 0.24f * (float)Math.cos(p + 0.64);
                float ln = 0.73f + 0.24f * (float)Math.cos(n + 0.64);
                v(ox + b0[0] + Math.cos(p) * r0, h0 * t.height, oz + b0[1] + Math.sin(p) * r0, g0*lp, a0, u0 + tw0, h0 * 2);
                v(ox + b0[0] + Math.cos(n) * r0, h0 * t.height, oz + b0[1] + Math.sin(n) * r0, g0*ln, a0, u1 + tw0, h0 * 2);
                v(ox + b1[0] + Math.cos(n) * r1, h1 * t.height, oz + b1[1] + Math.sin(n) * r1, g1*ln, a1, u1 + tw1, h1 * 2);
                v(ox + b1[0] + Math.cos(p) * r1, h1 * t.height, oz + b1[1] + Math.sin(p) * r1, g1*lp, a1, u0 + tw1, h1 * 2);
            }
        }
    }

    private static float ring(Tornado t, float h, double time, boolean sub, float scale, float low) {
        float r = sub ? t.form.subRadius(h, t.width) : t.form.radius(h, t.width) * t.form.pulse(h, time);
        // острый кончик во время опускания
        float tip = low > 0 ? Mth.clamp((h - low) * 3, 0.04f, 1) : 1;
        float bell = Mth.clamp((h - 0.68f) / 0.32f, 0, 1);
        return r * scale * tip * (1 + 0.85f * bell * bell) * (1 + 0.06f * Mth.sin((float) (h * 17 - time * 0.11)));
    }

    private static void drawDebris(Tornado t, double time) {
        if (t.touchdown() < 0.85f) return;
        Random r = new Random(11);
        begin(PUFF);
        int count = ClientState.distance(t) > 250 ? 42 : 80 + ClientSetup.QUALITY.get()*24 + t.ef*24;
        for (int i = 0; i < count; i++) {
            float h = (float) ((r.nextFloat() + time * 0.003 * t.lift) % 1) * 0.55f;
            double a = r.nextFloat() * Math.PI * 2 + time * t.wind * 0.0019;
            double rad = t.form.radius(h, t.width) * (1.1 + r.nextFloat()) + 2;
            puff(Math.cos(a) * rad, h * t.height, Math.sin(a) * rad, 0.25f + r.nextFloat() * 0.5f,
                    0.12f, 0.09f, 0.07f, t.strength());
        }
        end();
    }

    private static void draw(Tornado t, double time) {
        int q = ClientSetup.QUALITY.get();
        float s = t.strength(), H = t.height;
        float dark = 0.95f - t.ef * 0.09f;
        float dense = 0.45f + t.ef * 0.07f;

        // --- грозовое облако ---
        begin(PUFF);
        Random r = new Random(7);
        float cr = 100 + t.width * 2 + t.ef * 14;
        double[] anchor = t.form.bend(1, H, time, t.wobble);
        int clouds = 112 + q * 94;
        for (int i = 0; i < clouds; i++) {
            float k = (float) Math.sqrt(r.nextFloat());
            double a = r.nextFloat() * Math.PI * 2 + time * 0.0022 * (1.5 - k) * (t.wind / 60);
            double y = H + 5 + r.nextFloat() * 23 + k * 12 + 5 * Math.sin(3*a + k*6);
            float g = (0.22f + 0.28f * r.nextFloat() + 0.2f * k) * (0.7f + 0.3f * dark) + (float) ((y - H) * 0.003);
            g *= 0.76f + 0.17f*(float)Math.cos(a+0.64);
            puff(anchor[0]+Math.cos(a)*cr*k, y, anchor[1]+Math.sin(a)*cr*k, 22+r.nextFloat()*23, g*0.86f,g,g*1.09f,0.73f*s);
            if(i%3==0) {
                float light=0.64f+0.12f*(float)Math.cos(a);
                puff(anchor[0]+cr*(0.15+Math.cos(a)*k*0.81),y+27+(1-k)*21,anchor[1]+Math.sin(a)*cr*k*0.74,
                    28+16*(1-k),light*0.94f,light,light*1.04f,0.68f*s);
            }
        }
        // стеновое облако (опускающийся "воротник")
        for (int i = 0; i < 70 + q * 40; i++) {
            float k = r.nextFloat();
            double a = r.nextFloat() * Math.PI * 2 + time * 0.012 * (t.wind / 60);
            float rad = (t.form.radius(1, t.width) + 6) * (0.4f + 1.4f * k);
            float g = 0.26f + 0.2f * r.nextFloat();
            puff(anchor[0]+Math.cos(a) * rad, H - 10 + k * 16 + r.nextFloat() * 5 + 3*Math.sin(3*a+k*5), anchor[1]+Math.sin(a) * rad,
                    7 + r.nextFloat() * 9, g * 0.96f, g, g * 1.04f, 0.75f * s);
        }
        // дождевые шлейфы
        if (t.rain) {
            for (int i = 0; i < 30 + q * 15; i++) {
                double a = r.nextFloat() * Math.PI * 1.3 + 0.4, rad = 50 + r.nextFloat() * (cr - 50);
                for (int j = 0; j < 4; j++)
                    puff(Math.cos(a) * rad, H * (0.12 + j * 0.25), Math.sin(a) * rad, H * 0.17f, 0.45f, 0.5f, 0.54f, 0.13f * s);
            }
        }
        end();

        // --- воронка: внутреннее ядро + внешние слои ---
        begin(NOISE);
        funnel(t, time, 0, 0, false, 0.72f, dark * 0.8f, Math.min(1, dense + 0.25f) * s, 1.4f);
        funnel(t, time, 0, 0, false, 1.0f, dark, dense * s, 1.0f);
        if (q > 0) funnel(t, time, 0, 0, false, 1.22f, dark * 0.9f, dense * 0.4f * s, 0.65f);
        for (int i = 0; i < t.form.subCount(); i++) {
            double[] o = t.form.sub(i, time, t.width);
            funnel(t, time, o[0], o[1], true, 1, dark * 0.9f, 0.85f * s * t.touchdown(), 2.2f);
        }
        end();

        // --- объём, пыль и мелкие обломки ---
        begin(PUFF);
        float low = 1 - t.touchdown();
        for (int i = 0; i < 60 + q * 60; i++) {
            float h = r.nextFloat();
            double a = r.nextFloat() * Math.PI * 2 + time * t.wind * 0.0016;
            if (h < low) continue;
            double[] b = t.form.bend(h, H, time, t.wobble);
            float rad = t.form.radius(h, t.width), g = dark * (0.9f - 0.4f * h);
            puff(b[0] + Math.cos(a) * rad, h * H, b[1] + Math.sin(a) * rad, 1.5f + rad * 0.3f, g, g, g, 0.25f * s);
        }
        if (t.touchdown() > 0.85f) {
            float base = Math.max(5, t.form.radius(0, t.width));
            for (int i = 0; i < (int) ((50 + q * 60) * t.dust); i++) {
                float k = r.nextFloat(), up01 = (float) ((r.nextFloat() + time * 0.008) % 1);
                double a = r.nextFloat() * Math.PI * 2 + time * t.wind * 0.0011 * (1.4 - k);
                double rad = base * (0.8 + k * 1.6 + up01 * 0.5);
                puff(Math.cos(a) * rad, up01 * (6 + t.ef * 4), Math.sin(a) * rad, 3 + k * 4 + t.ef,
                        0.40f, 0.33f, 0.25f, 0.45f * s * (1 - up01));
            }
            for (int i = 0; i < 60 + q * 100 + t.ef * 20; i++) {
                float h = (float) ((r.nextFloat() + time * 0.003 * t.lift) % 1) * 0.6f;
                double a = r.nextFloat() * Math.PI * 2 + time * t.wind * 0.0019;
                double rad = t.form.radius(h, t.width) * (1.1 + r.nextFloat()) + 2;
                puff(Math.cos(a) * rad, h * H, Math.sin(a) * rad, 0.25f + r.nextFloat() * 0.5f, 0.12f, 0.09f, 0.07f, s);
            }
        }
        end();
    }
}
