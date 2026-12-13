package com.tyami.forlaism.playdamage;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 戯ダメージの負債管理（Debt Tracker）。
 *
 * 相手の「常時HPmax処理」「Tickごとのメモリ書き戻し」「アンチメモリ書き換え」に対抗し、
 * 与えられた戯ダメージ（累積ダメージ）を記録・強制適用し続ける。
 * 相手がどれだけHPを全回復しようとしても、戯ダメージ分が引かれた状態を強制維持する。
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID)
public final class PlayDamageDebtTracker {

    private static final Map<UUID, Float> DEBT_MAP = new ConcurrentHashMap<>();

    private PlayDamageDebtTracker() {}

    /**
     * 戯ダメージの負債を追加。
     */
    public static void addDebt(Entity target, float damage) {
        if (target == null) return;
        // 遊戯者の剣で保護された敵は「干渉不可」。負債による追加削りは行わない。
        if (com.tyami.forlaism.playdamage.PlayDamageShield.isProtected(target)) return;
        UUID uuid = target.getUUID();
        DEBT_MAP.compute(uuid, (k, current) -> (current == null ? 0.0F : current) + damage);
    }

    public static float getDebt(UUID uuid) {
        return DEBT_MAP.getOrDefault(uuid, 0.0F);
    }

    public static void clearDebt(UUID uuid) {
        DEBT_MAP.remove(uuid);
    }

    /**
     * サーバーの毎Tick終了時に、負債を抱えたEntityのHPを強制減算・上限抑制する。
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (DEBT_MAP.isEmpty()) return;

        net.minecraft.server.MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        for (Map.Entry<UUID, Float> entry : DEBT_MAP.entrySet()) {
            UUID targetUUID = entry.getKey();
            float debt = entry.getValue();

            boolean found = false;
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(targetUUID);
                if (entity != null) {
                    found = true;
                    // 遊戯者の剣で保護された敵は「干渉不可」。負債処理を一切行わない。
                    if (com.tyami.forlaism.playdamage.PlayDamageShield.isProtected(entity)) {
                        DEBT_MAP.remove(targetUUID);
                        break;
                    }
                    if (entity.isAlive() && entity instanceof LivingEntity living) {
                        float maxHealth = living.getMaxHealth();
                        float allowedMaxHealth = Math.max(0.0F, maxHealth - debt);

                        if (allowedMaxHealth <= 0.0F) {
                            // 戯ダメージにより完全に死亡
                            living.setHealth(0.0F);
                            PlayDamageEngine.forceKill(level, living);
                            DEBT_MAP.remove(targetUUID);
                        } else if (living.getHealth() > allowedMaxHealth) {
                            // 相手が常時HPmaxや回復を行っていた場合、戯ダメージ分を強制減算して抑え込む
                            PlayDamageEngine.directSetHealth(living, allowedMaxHealth);
                        }
                    } else {
                        // すでに死亡または消滅済み
                        DEBT_MAP.remove(targetUUID);
                    }
                    break;
                }
            }

            if (!found) {
                // ワールドに存在しない場合はクリーンアップ
                DEBT_MAP.remove(targetUUID);
            }
        }
    }
}
