package com.tyami.forlaism.client;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.item.HaloOfTheAdventAbility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Halo装備者のクライアント表示・入力状態を、破損したHPや死亡フラグから復旧する。
 * Haloを持たない通常の死亡/リスポーンには一切触れない。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, value = Dist.CLIENT)
public final class TrialHaloClientRecovery {

    private TrialHaloClientRecovery() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        if (!HaloOfTheAdventAbility.isProtected(player)) return;

        // サーバー側の実HP復元パケットが来る前でも、クライアントの表示・入力ロックを解除する。
        float hp = player.getHealth();
        boolean needsRepair = hp <= 0.0F
                || Float.isNaN(hp)
                || Float.isInfinite(hp)
                || player.isDeadOrDying()
                || player.deathTime > 0;

        if (needsRepair) {
            float maxHp = player.getMaxHealth();
            float validHp = Float.isNaN(maxHp) || maxHp <= 0.0F
                    ? HaloOfTheAdventAbility.SAFE_HEALTH
                    : Math.min(maxHp, HaloOfTheAdventAbility.SAFE_HEALTH);
            if (maxHp == Float.POSITIVE_INFINITY || maxHp >= HaloOfTheAdventAbility.SAFE_HEALTH) {
                validHp = HaloOfTheAdventAbility.SAFE_HEALTH;
            }

            player.deathTime = 0;
            player.setHealth(validHp);
            player.revive();
        }

        // DeathScreenがすでに開いていても、Halo装備者だけ閉じる。リスポーンはサーバー側の生存状態に任せる。
        if (mc.screen instanceof DeathScreen) {
            mc.setScreen(null);
        }
    }
}
