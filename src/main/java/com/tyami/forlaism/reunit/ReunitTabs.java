package com.tyami.forlaism.reunit;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ReunitTabs {
    public static final String MOD_ID = "forlaism";

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CreativeModeTab> REITEMS_TAB = CREATIVE_MODE_TABS.register("reitems",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ReunitItems.GOLDEN_LONG_SWORD.get()))
                    .title(Component.literal("§§w§§Areitems"))
                    .displayItems((parameters, output) -> {
                        output.accept(ReunitItems.GOLDEN_LONG_SWORD.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
