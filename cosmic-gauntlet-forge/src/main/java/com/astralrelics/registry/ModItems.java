package com.astralrelics.registry;

import com.astralrelics.AstralRelics;
import com.astralrelics.item.CosmicGauntletItem;
import com.astralrelics.item.CosmicRelicItem;
import com.astralrelics.item.RelicPower;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, AstralRelics.MOD_ID);

    public static final RegistryObject<Item> CHRONO_RELIC = relic("chrono_relic", RelicPower.CHRONO);
    public static final RegistryObject<Item> RIFT_RELIC = relic("rift_relic", RelicPower.RIFT);
    public static final RegistryObject<Item> EMBER_RELIC = relic("ember_relic", RelicPower.EMBER);
    public static final RegistryObject<Item> GRAVITY_RELIC = relic("gravity_relic", RelicPower.GRAVITY);
    public static final RegistryObject<Item> AEGIS_RELIC = relic("aegis_relic", RelicPower.AEGIS);
    public static final RegistryObject<Item> VITALITY_RELIC = relic("vitality_relic", RelicPower.VITALITY);

    public static final RegistryObject<Item> ASTRAL_GAUNTLET = ITEMS.register(
            "astral_gauntlet",
            () -> new CosmicGauntletItem(new Item.Properties().stacksTo(1))
    );

    private ModItems() {
    }

    private static RegistryObject<Item> relic(String name, RelicPower power) {
        return ITEMS.register(name, () -> new CosmicRelicItem(
                power,
                new Item.Properties().stacksTo(1)
        ));
    }
}
