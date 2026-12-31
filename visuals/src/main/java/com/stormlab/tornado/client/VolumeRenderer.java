package com.stormlab.tornado.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.stormlab.tornado.Tornado;
import com.stormlab.tornado.TornadoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Random;

/** Объёмные облака и воронка (raymarching). */
public class VolumeRenderer {
    private static final ResourceLocation NOISE = new ResourceLocation(TornadoMod.ID, "textures/cloud.png");
    /** По качеству LOW..ULTRA: масштаб разрешения облаков, шаги луча, пробы света. */
    private static final float[] SCALE = {0.30f, 0.37f, 0.48f, 0.66f};
    // Cap only the offscreen storm pass, independently of the launcher's render scale.
    private static final int[] PIXELS = {112_000, 210_000, 390_000, 710_000};
    private static final int[] STEPS = {48, 64, 84, 120}, TAPS = {2, 2, 3, 4};
    private static ShaderInstance shader, upscale;
    private static RenderTarget depth, small;

    public static void register(RegisterShadersEvent e) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(),
                    new ResourceLocation(TornadoMod.ID, "storm"), DefaultVertexFormat.POSITION), s -> shader = s);
            e.registerShader(new ShaderInstance(e.getResourceProvider(),
                    new ResourceLocation(TornadoMod.ID, "storm_up"), DefaultVertexFormat.POSITION), s -> upscale = s);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public static boolean ready() { return shader != null && upscale != null && ClientSetup.VOLUMETRIC.get(); }

    /** pose: матрица, уже сдвинутая в основание торнадо. */
    public static void draw(Tornado t, double time, Matrix4f pose, boolean copyDepth) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (depth == null || depth.width != main.width || depth.height != main.height) {
            if (depth != null) depth.destroyBuffers();
            depth = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            copyDepth = true;
        }
        // TornadoRenderer keeps depth writes off across the whole batch.
        if (copyDepth) depth.copyDepthFrom(main);
        int q = ClientSetup.QUALITY.get();
        float scale = Math.min(SCALE[q], (float)Math.sqrt(PIXELS[q] / ((double)main.width * main.height)));
        int sw = Math.max(1, Math.round(main.width * scale)), sh = Math.max(1, Math.round(main.height * scale));
        if (small == null || small.width != sw || small.height != sh) {
            if (small != null) small.destroyBuffers();
            small = new TextureTarget(sw, sh, false, Minecraft.ON_OSX);
            small.setClearColor(0, 0, 0, 0);
        }
        small.clear(Minecraft.ON_OSX);

        Matrix4f vp = new Matrix4f(RenderSystem.getProjectionMatrix())
                .mul(RenderSystem.getModelViewMatrix()).mul(pose);
        shader.safeGetUniform("InvVP").set(new Matrix4f(vp).invert());

        float H = t.height;
        float cloudR = 100 + t.width * 2 + t.ef * 14;
        set("Shape", H, cloudR, (float) (time % 100000), t.strength());
        set("Look", t.touchdown(), 1f - t.ef * 0.07f, t.dust, t.rain ? 1 : 0);
        float flash = Minecraft.getInstance().level.getSkyFlashTime() > 0 ? 0.5f : 0;
        double distance = ClientState.distance(t);
        float far = Mth.clamp((float)((distance - cloudR * 1.7) / 320.0), 0, 1);
        int steps = Math.round(STEPS[q] * (1 - 0.30f * far));
        set("Misc", t.form.subCount(), t.wind * 0.0004f, steps, flash);
        light(TAPS[q]);
        lightning(t, time, H, cloudR);

        float[] r = new float[8], x = new float[8], z = new float[8];
        for (int i = 0; i < 8; i++) {
            float h = i / 7f;
            double[] b = t.form.bend(h, H, time, t.wobble);
            r[i] = t.form.radius(h, t.width) * t.form.pulse(h, time);
            x[i] = (float) b[0];
            z[i] = (float) b[1];
        }
        set("Rad0", r[0], r[1], r[2], r[3]);
        set("Rad1", r[4], r[5], r[6], r[7]);
        set("BendX0", x[0], x[1], x[2], x[3]);
        set("BendX1", x[4], x[5], x[6], x[7]);
        set("BendZ0", z[0], z[1], z[2], z[3]);
        set("BendZ1", z[4], z[5], z[6], z[7]);
        float[] s = new float[8];
        for (int i = 0; i < Mth.clamp(t.form.subCount(), 0, 4); i++) {
            double[] o = t.form.sub(i, time, t.width);
            s[i * 2] = (float) o[0];
            s[i * 2 + 1] = (float) o[1];
        }
        set("Sub0", s[0], s[1], s[2], s[3]);
        set("Sub1", s[4], s[5], s[6], s[7]);
        set("SubR", t.form.subRadius(0, t.width), t.form.subRadius(1, t.width), t.form.separate() ? 1 : 0, 0);
        double[] lean = t.form.subLean(H);
        set("Lean", (float) lean[0], (float) lean[1], 0, 0);
        set("Style", t.form.squash(), t.form.tiers(), t.form.spiral(), 0);

        // "blend" в storm*.json обязан совпадать с ванильным: Minecraft кэширует BlendMode, и любой
        // другой режим включит смешивание при выводе кадра на экран, то есть чёрный экран.
        // Поэтому нужное смешивание задаётся только здесь.
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
        small.bindWrite(true);
        RenderSystem.setShaderTexture(0, NOISE);
        RenderSystem.setShaderTexture(1, depth.getDepthTextureId());
        RenderSystem.setShader(() -> shader);
        quad();

        main.bindWrite(true);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.colorMask(true, true, true, false);
        RenderSystem.setShaderTexture(0, small.getColorTextureId());
        RenderSystem.setShaderTexture(1, depth.getDepthTextureId());
        RenderSystem.setShader(() -> upscale);
        quad();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    private static void quad() {
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buf.vertex(-1, -1, 0).endVertex();
        buf.vertex(1, -1, 0).endVertex();
        buf.vertex(1, 1, 0).endVertex();
        buf.vertex(-1, 1, 0).endVertex();
        BufferUploader.drawWithShader(buf.end());
    }

    /** Цвет и направление света по времени суток: день, закат/рассвет, луна. */
    private static void light(int taps) {
        float ang = Minecraft.getInstance().level.getSunAngle(1);
        float sy = Mth.cos(ang), sx = -Mth.sin(ang);
        float day = Mth.clamp(sy * 2.5f + 0.35f, 0, 1);
        float dusk = Mth.clamp(1 - Math.abs(sy) * 2.6f, 0, 1) * day;
        Vector3f dir = sy < -0.08f ? new Vector3f(-sx, -sy, -0.35f) : new Vector3f(sx, Math.max(sy, 0.10f), -0.35f);
        dir.normalize();
        Vector3f sun = new Vector3f(0.20f, 0.25f, 0.38f).lerp(new Vector3f(1.06f, 1.0f, 0.91f), day)
                .lerp(new Vector3f(1.45f, 0.72f, 0.34f), dusk);
        Vector3f sky = new Vector3f(0.055f, 0.07f, 0.115f).lerp(new Vector3f(0.40f, 0.47f, 0.56f), day)
                .lerp(new Vector3f(0.36f, 0.33f, 0.44f), dusk * 0.8f);
        float[] fog = RenderSystem.getShaderFogColor();
        set("Sun", dir.x, dir.y, dir.z, taps);
        set("SunCol", sun.x, sun.y, sun.z, 0);
        set("SkyCol", sky.x, sky.y, sky.z, 0);
        set("Haze", fog[0], fog[1], fog[2], 0.0011f);
    }

    /** Зарницы внутри тучи. Зависят только от времени торнадо, поэтому не требуют состояния. */
    private static void lightning(Tornado t, double time, float H, float cloudR) {
        if (t.lightning <= 0) {
            set("Bolt", 0, 0, 0, 0);
            return;
        }
        double period = 110 / (0.4 + t.lightning);
        long window = (long) (time / period);
        Random r = new Random(window * 7919L + t.ef);
        double since = time - window * period - r.nextDouble() * period * 0.6;
        double a = r.nextDouble() * Math.PI * 2, rad = cloudR * (0.15 + 0.45 * r.nextDouble());
        float y = H + (58 + cloudR * 0.42f) * (0.08f + 0.5f * r.nextFloat());
        double glow = since < 0 ? 0 : Math.exp(-since / 3.5) + (since > 5 ? 0.6 * Math.exp(-(since - 5) / 5) : 0);
        set("Bolt", (float) (Math.cos(a) * rad), y, (float) (Math.sin(a) * rad), (float) glow * 1.3f);
    }

    private static void set(String n, float a, float b, float c, float d) {
        shader.safeGetUniform(n).set(a, b, c, d);
    }
}
