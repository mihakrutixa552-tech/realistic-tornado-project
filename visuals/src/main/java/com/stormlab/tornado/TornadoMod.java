package com.stormlab.tornado;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

@Mod(TornadoMod.ID)
public class TornadoMod {
    public static final String ID = "tornadomod";
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<SoundEvent> ROAR = sound("roar"), RUMBLE = sound("rumble"), WIND = sound("wind"),
            RAIN = sound("rain"), THUNDER = sound("thunder"), DEBRIS = sound("debris"), WOOD = sound("wood"),
            CRASH = sound("crash"), SIREN = sound("siren");

    public static final RegistryObject<Item> STORM_MAP = ITEMS.register("storm_map",
            () -> new com.stormlab.tornado.item.StormMapItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    private static RegistryObject<SoundEvent> sound(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, n)));
    }

    public TornadoMod() {
        SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        Net.register();
        MinecraftForge.EVENT_BUS.register(ServerLogic.class);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.stormlab.tornado.client.ClientSetup.init());
    }
}
