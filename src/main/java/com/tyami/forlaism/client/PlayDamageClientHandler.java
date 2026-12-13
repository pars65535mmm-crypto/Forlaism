package com.tyami.forlaism.client;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.item.TheBladeOfPlayerItem;
import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.network.PlayDamageAttackPacket;
import com.tyami.forlaism.playdamage.PlayDamageRaycast;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * クライアント側での「遊戯者の剣」左クリック検知ハンドラー。
 * バニラの通常攻撃や AttackEntityEvent のキャンセルを迂回し、
 * 10マスの独自レイキャストで検知した相手へ戯ダメージパケットを即座に発射する。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, value = Dist.CLIENT)
public final class PlayDamageClientHandler {

    private static long lastAttackTime = 0L;

    private PlayDamageClientHandler() {}

    /**
     * 左クリック（攻撃キー）押下時のトリガー
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null) return;

        if (player.getMainHandItem().getItem() instanceof TheBladeOfPlayerItem) {
            triggerPlayDamageAttack(player);
            // バニラ攻撃を抑止（戯ダメージとの二重適用を防ぐ）
            event.setCanceled(true);
        }
    }

    /**
     * 空クリック時のフォールバック
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        Player player = event.getEntity();
        if (player.level().isClientSide && player.getMainHandItem().getItem() instanceof TheBladeOfPlayerItem) {
            triggerPlayDamageAttack(player);
        }
    }

    /**
     * ブロック左クリック時のフォールバック（ブロック越しや至近距離での攻撃）
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide && player.getMainHandItem().getItem() instanceof TheBladeOfPlayerItem) {
            triggerPlayDamageAttack(player);
            // ブロック破壊を抑止（戯ダメージ執行と両立させない）
            event.setCanceled(true);
        }
    }

    private static void triggerPlayDamageAttack(Player player) {
        long now = System.currentTimeMillis();
        // クールダウン（連続送信防止: 100ms）
        if (now - lastAttackTime < 100L) return;
        lastAttackTime = now;

        Entity target = PlayDamageRaycast.findTarget(player);
        int targetId = target != null ? target.getId() : -1;

        FactotumPacketHandler.CHANNEL.sendToServer(new PlayDamageAttackPacket(targetId));
        player.swing(InteractionHand.MAIN_HAND);
    }
}
