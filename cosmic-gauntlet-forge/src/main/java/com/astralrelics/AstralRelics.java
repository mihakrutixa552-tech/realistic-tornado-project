package com.astralrelics;

import com.astralrelics.registry.ModItems;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(AstralRelics.MOD_ID)
public class AstralRelics {
    public static final String MOD_ID = "astralrelics";

    public AstralRelics() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(modEventBus);
        modEventBus.addListener(this::addToCreativeTabs);
    }

    private void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.INGREDIENTS) {
            event.accept(ModItems.CHRONO_RELIC.get());
            event.accept(ModItems.RIFT_RELIC.get());
            event.accept(ModItems.EMBER_RELIC.get());
            event.accept(ModItems.GRAVITY_RELIC.get());
            event.accept(ModItems.AEGIS_RELIC.get());
            event.accept(ModItems.VITALITY_RELIC.get());
        } else if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.COMBAT) {
            event.accept(ModItems.ASTRAL_GAUNTLET.get());
        }
    }
}
