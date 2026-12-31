package com.stormlab.tornado.client;

import com.stormlab.tornado.Tornado;
import com.stormlab.tornado.TornadoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.ArrayList;
import java.util.List;

public class ClientState {
    public static List<Tornado> list = new ArrayList<>();
    /** Насколько игрок "внутри шторма", плавно 0..1. */
    public static float storm = 0;
    private static LoopSound[] loops;
    private static int ticks, thunderIn = 100, sirenIn = 0;
    private static CloudStatus previousClouds;
    private static boolean cloudsMuted;

    public static void receive(List<Tornado> l, boolean open) {
        list = l;
        if (open) Minecraft.getInstance().setScreen(new ConsoleScreen());
    }

    public static Tornado nearest() {
        var p = Minecraft.getInstance().player;
        Tornado best = null;
        double bd = Double.MAX_VALUE;
        if (p == null) return null;
        for (Tornado t : list) {
            double d = p.distanceToSqr(t.x, p.getY(), t.z);
            if (d < bd) { bd = d; best = t; }
        }
        return best;
    }

    public static double distance(Tornado t) {
        var p = Minecraft.getInstance().player;
        return Math.hypot(t.x - p.getX(), t.z - p.getZ());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        list = new ArrayList<>();
        storm = 0;
        loops = null;
        Minecraft mc = Minecraft.getInstance();
        if (cloudsMuted && previousClouds != null) mc.options.cloudStatus().set(previousClouds);
        cloudsMuted = false;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.player == null) return;
        while (ClientSetup.CONSOLE_KEY.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new ConsoleScreen());
        }
        while (ClientSetup.RADAR_KEY.consumeClick()) {
            ClientSetup.RADAR.set(!ClientSetup.RADAR.get());
            ClientSetup.RADAR.save();
        }
        if (ClientSetup.REPLACE_CLOUDS.get()) {
            if (!cloudsMuted) { previousClouds = mc.options.cloudStatus().get(); cloudsMuted = true; }
            if (mc.options.cloudStatus().get() != CloudStatus.OFF) mc.options.cloudStatus().set(CloudStatus.OFF);
        } else if (cloudsMuted) {
            if (previousClouds != null) mc.options.cloudStatus().set(previousClouds);
            cloudsMuted = false;
        }
        if (mc.isPaused()) return;
        ticks++;
        list.forEach(Tornado::advance);
        Tornado t = nearest();
        float target = t == null ? 0 : t.strength() * (float) Mth.clamp(1.3 - distance(t) / 500, 0, 1);
        storm += (target - storm) * 0.02f;
        if (t == null) return;

        if (loops == null || loops[0].isStopped()) {
            loops = new LoopSound[]{new LoopSound(TornadoMod.RUMBLE.get(), 0), new LoopSound(TornadoMod.ROAR.get(), 1),
                    new LoopSound(TornadoMod.WIND.get(), 2), new LoopSound(TornadoMod.RAIN.get(), 3)};
            for (LoopSound s : loops) mc.getSoundManager().play(s);
        }
        float fx = ClientSetup.FX_VOL.get() / 100f * ClientSetup.VOLUME.get() / 100f;
        var r = mc.level.random;
        if (--thunderIn <= 0) {
            thunderIn = 60 + r.nextInt(260 - t.ef * 25);
            shot(TornadoMod.THUNDER.get(), storm * fx, 0.7f + r.nextFloat() * 0.5f);
        }
        float near = (float) Mth.clamp(1 - distance(t) / 160, 0, 1);
        if (t.touchdown() > 0.8f && r.nextFloat() < near * 0.06f)
            shot((r.nextInt(3) == 0 ? TornadoMod.WOOD : TornadoMod.DEBRIS).get(), near * fx, 0.6f + r.nextFloat() * 0.7f);
        if (sirenIn > 0) sirenIn--;
        else if (ClientSetup.SIREN.get() && distance(t) < 450 && t.age < 600) {
            shot(TornadoMod.SIREN.get(), 0.5f * fx, 1);
            sirenIn = 200;
        }
    }

    private static void shot(SoundEvent s, float vol, float pitch) {
        if (vol < 0.01f) return;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(s.getLocation(), SoundSource.WEATHER,
                vol, pitch, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor e) {
        if (!ClientSetup.SKY.get() || storm < 0.01f) return;
        float k = storm * 0.75f;
        e.setRed(Mth.lerp(k, e.getRed(), 0.30f));
        e.setGreen(Mth.lerp(k, e.getGreen(), 0.34f));
        e.setBlue(Mth.lerp(k, e.getBlue(), 0.35f));
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        Tornado t = nearest();
        if (t == null || t.touchdown() < 1) return;
        float near = (float) Mth.clamp(1 - distance(t) / (t.damageRadius * 3), 0, 1);
        float k = near * near * ClientSetup.SHAKE.get() / 100f * (1 + t.ef * 0.3f);
        double time = ticks + e.getPartialTick();
        e.setRoll(e.getRoll() + (float) Math.sin(time * 1.9) * k);
        e.setPitch(e.getPitch() + (float) Math.sin(time * 2.7) * k * 0.6f);
    }
}
