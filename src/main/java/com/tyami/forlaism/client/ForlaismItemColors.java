package com.tyami.forlaism.client;

import com.tyami.forlaism.registry.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * テクスチャ共通化（アイテムのティント着色システム）。
 *
 * <p>グレースケール（白ベース）素材テクスチャ（{@code textures/item/base/...}）を
 * {@link net.minecraft.client.color.item.ItemColor} で素材ごとの色に着色し、1枚のテクスチャから
 * 大抵の素材アイテムを量産する。
 */
@OnlyIn(Dist.CLIENT)
public final class ForlaismItemColors {

    private ForlaismItemColors() {}

    /** 共通ティント色定義（RGB / ARGB）。 */
    public static final class Tint {
        public static final int FORLAISM_IRON_DUST = 0xFFB8C0C8; // 鉄粉
        public static final int PHOTON_FLIGHT_DEVICE = 0xFF33EEFF; // 光子飛行装置（光子シアン）
    }

    public static void register(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        // バニラ/ベーステクスチャをティント着色
        event.register((stack, tintIndex) -> tintIndex == 0 ? Tint.PHOTON_FLIGHT_DEVICE : -1, Items.PHOTON_FLIGHT_DEVICE.get());

        // 呪いの卵: バニラのゾンビスポーンエッグとまったく同じ色にする
        int zombieBg = event.getItemColors().getColor(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ZOMBIE_SPAWN_EGG), 0);
        int zombieFg = event.getItemColors().getColor(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ZOMBIE_SPAWN_EGG), 1);
        if (zombieBg == -1) zombieBg = 0x449036;
        if (zombieFg == -1) zombieFg = 0x162B0E;
        final int bg = zombieBg;
        final int fg = zombieFg;
        event.register((stack, tintIndex) -> tintIndex == 0 ? bg : tintIndex == 1 ? fg : -1, Items.DOOM_EGG.get());
    }
}
