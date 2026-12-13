package com.tyami.forlaism.network;

import com.tyami.forlaism.item.TheBladeOfPlayerItem;
import com.tyami.forlaism.playdamage.PlayDamageEngine;
import com.tyami.forlaism.playdamage.PlayDamageRaycast;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 遊戯者の剣の左クリック攻撃パケット。
 * バニラの AttackEntityEvent や LivingAttackEvent のキャンセルを迂回し、
 * サーバー側で確実に戯ダメージを執行する。
 */
public class PlayDamageAttackPacket {

    private final int targetEntityId;

    public PlayDamageAttackPacket(int targetEntityId) {
        this.targetEntityId = targetEntityId;
    }

    public PlayDamageAttackPacket(FriendlyByteBuf buf) {
        this.targetEntityId = buf.readInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(targetEntityId);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !player.isAlive()) return;

            // メインハンドが遊戯者の剣であるか検証
            if (!(player.getMainHandItem().getItem() instanceof TheBladeOfPlayerItem)) {
                return;
            }

            Entity target = null;
            if (targetEntityId != -1) {
                target = player.level().getEntity(targetEntityId);
            }

            // フォールバック: クライアントで捕捉できなかった場合はサーバー側レイキャスト
            if (target == null) {
                target = PlayDamageRaycast.findTarget(player);
            }

            if (target != null && target.isAlive() && target != player) {
                // 距離検証（10マス + 通信ラグ許容 2マス = 12マス）
                double maxReachSqr = 12.0D * 12.0D;
                if (player.distanceToSqr(target) <= maxReachSqr) {
                    PlayDamageEngine.execute(player, target, TheBladeOfPlayerItem.ATTACK_DAMAGE);
                }
            }

            // 視線10マス以内にBossInstance (kumorizoraneko等) が存在すれば完全抹殺
            net.minecraft.server.level.ServerLevel serverLevel = player.serverLevel();
            net.minecraft.world.phys.Vec3 eyePos = player.getEyePosition(1.0F);
            net.minecraft.world.phys.Vec3 lookVec = player.getViewVector(1.0F);
            try {
                com.tyami.forlaism.world.BossData data = com.tyami.forlaism.world.BossData.get(serverLevel.getServer());
                java.util.List<java.util.UUID> toDestroy = new java.util.ArrayList<>();
                for (com.tyami.forlaism.world.BossInstance bi : data.bosses.values()) {
                    net.minecraft.world.phys.Vec3 bossPos = new net.minecraft.world.phys.Vec3(bi.x, bi.y + 0.9D, bi.z);
                    net.minecraft.world.phys.Vec3 toBoss = bossPos.subtract(eyePos);
                    double proj = toBoss.dot(lookVec);
                    if (proj > 0 && proj <= 12.0D) {
                        net.minecraft.world.phys.Vec3 closest = eyePos.add(lookVec.scale(proj));
                        if (bossPos.distanceToSqr(closest) <= 4.0D * 4.0D) {
                            toDestroy.add(bi.id);
                        }
                    }
                }
                for (java.util.UUID id : toDestroy) {
                    com.tyami.forlaism.world.BossManager.destroyBoss(serverLevel.getServer(), id);
                }
                if (!toDestroy.isEmpty()) {
                    data.setDirty();
                    com.tyami.forlaism.world.BossManager.broadcastSync(serverLevel.getServer());
                }
            } catch (Throwable ignored) {}
        });
        context.setPacketHandled(true);
    }
}
