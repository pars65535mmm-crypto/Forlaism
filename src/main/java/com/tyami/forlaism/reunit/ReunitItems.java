package com.tyami.forlaism.reunit;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ReunitItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, "forlaism");

    public static final RegistryObject<Item> GOLDEN_LONG_SWORD =
            ITEMS.register("golden_long_sword", GoldenLongSwordItem::new);

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
