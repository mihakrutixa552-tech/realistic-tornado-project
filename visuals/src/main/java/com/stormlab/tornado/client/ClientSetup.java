package com.stormlab.tornado.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public class ClientSetup {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue QUALITY, VOLUME, ROAR_VOL, FX_VOL, SHAKE, VIEW;
    public static final ForgeConfigSpec.BooleanValue RADAR, SIREN, SKY, VOLUMETRIC, REPLACE_CLOUDS;
    public static final KeyMapping RADAR_KEY = new KeyMapping("key.tornadomod.radar",
            InputConstants.KEY_R, "key.categories.tornadomod");
    public static final KeyMapping CONSOLE_KEY = new KeyMapping("key.tornadomod.console",
            InputConstants.KEY_K, "key.categories.tornadomod");

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        QUALITY = b.defineInRange("quality", 2, 0, 3);
        VOLUME = b.defineInRange("volume", 100, 0, 100);
        ROAR_VOL = b.defineInRange("roar", 100, 0, 100);
        FX_VOL = b.defineInRange("effects", 100, 0, 100);
        SHAKE = b.defineInRange("shake", 60, 0, 100);
        VIEW = b.defineInRange("viewDistance", 700, 200, 1200);
        RADAR = b.define("radar", true);
        SIREN = b.define("siren", true);
        SKY = b.define("darkSky", true);
        VOLUMETRIC = b.define("volumetricClouds", true);
        REPLACE_CLOUDS = b.define("replaceVanillaClouds", true);
        SPEC = b.build();
    }

    public static void init() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SPEC);
        var mod = FMLJavaModLoadingContext.get().getModEventBus();
        mod.addListener(VolumeRenderer::register);
        mod.addListener((RegisterKeyMappingsEvent e) -> { e.register(RADAR_KEY); e.register(CONSOLE_KEY); });
        mod.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("radar",
                (gui, g, pt, w, h) -> Radar.draw(g, w, h)));
        MinecraftForge.EVENT_BUS.register(ClientState.class);
        MinecraftForge.EVENT_BUS.register(TornadoRenderer.class);
        MinecraftForge.EVENT_BUS.register(CloudRenderer.class);
    }
}
