package com.tyami.forlaism.playdamage;

import com.tyami.forlaism.aaitoka.mkr.MkrConceptBreaker;
import com.tyami.forlaism.aaitoka.mkr.MkrConnectorTracer;
import com.tyami.forlaism.aaitoka.mkr.MkrSystemPurge;
import com.tyami.forlaism.aaitoka.mkr.MkrTargetRegistry;
import com.tyami.forlaism.annihilation.GMBAnnihilation;
import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.List;

/**
 * 【戯ダメージ執行エンジン (Play Damage Engine)】
 *
 * バニラの hurt() や AttackEntityEvent / LivingAttackEvent などの防御・無敵・キャンセル処理を一切介さず、
 * 直接対象のHPメモリおよび存在構造を書き換えて平等にダメージを与える。
 *
 * 対策対象:
 *   - 無敵時間 (invulnerableTime)
 *   - 防御力 (Armor, Toughness, 属性, 耐性)
 *   - 相手の常時HPmax処理 (PlayDamageDebtTracker との連動)
 *   - アンチMixin / アンチメモリ書き換え (Unsafe メモリ直接更新 + SynchedEntityData 直接同期)
 *   - レンダリングだけして仮エンティティを無限召喚復活させる手口 (Non-Entity / コネクター連鎖探知 + スポーン窒息トラップ)
 */
public final class PlayDamageEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlayDamageEngine.class);
    private static final Unsafe UNSAFE;
    private static long HEALTH_FIELD_OFFSET = -1L;
    private static long REMOVAL_REASON_OFFSET = -1L;
    private static long DEAD_FIELD_OFFSET = -1L;
    private static EntityDataAccessor<Float> DATA_HEALTH_ID = null;

    static {
        Unsafe u = null;
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            u = (Unsafe) f.get(null);
        } catch (Throwable t) {
            try {
                Field f = Unsafe.class.getDeclaredField("THE_ONE");
                f.setAccessible(true);
                u = (Unsafe) f.get(null);
            } catch (Throwable ignored) {}
        }
        UNSAFE = u;

        // LivingEntity の health フィールドオフセットを探す
        if (UNSAFE != null) {
            for (Class<?> c = LivingEntity.class; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() == float.class) {
                        String name = f.getName().toLowerCase();
                        if (name.contains("health") || name.equals("f_20894_")) {
                            HEALTH_FIELD_OFFSET = UNSAFE.objectFieldOffset(f);
                        }
                    } else if (f.getType() == boolean.class) {
                        String name = f.getName().toLowerCase();
                        if (name.equals("dead") || name.equals("f_20899_")) {
                            DEAD_FIELD_OFFSET = UNSAFE.objectFieldOffset(f);
                        }
                    }
                }
            }

            // Entity の removalReason フィールドオフセット
            for (Class<?> c = Entity.class; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (f.getType() == Entity.RemovalReason.class) {
                        REMOVAL_REASON_OFFSET = UNSAFE.objectFieldOffset(f);
                        break;
                    }
                }
                if (REMOVAL_REASON_OFFSET != -1L) break;
            }
        }

        // LivingEntity.DATA_HEALTH_ID のリフレクション取得。
        // 重要: 最初の EntityDataAccessor を掴んではいけない。
        // LivingEntity では DATA_LIVING_ENTITY_FLAGS(Byte) が DATA_HEALTH_ID(Float) より先に宣言されており、
        // 間違った accessor に float を書き込むと同期データ破損 → ClassCastException(Float→Byte) でサーバーが停止する。
        // シリアライザが FLOAT の accessor（= 体力）だけを採用する。
        try {
            for (Field f : LivingEntity.class.getDeclaredFields()) {
                if (EntityDataAccessor.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object val = f.get(null);
                    if (val instanceof EntityDataAccessor<?> accessor
                            && accessor.getSerializer() == net.minecraft.network.syncher.EntityDataSerializers.FLOAT) {
                        // Float 型の accessor を確認
                        DATA_HEALTH_ID = (EntityDataAccessor<Float>) accessor;
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private PlayDamageEngine() {}

    /**
     * 戯ダメージを実行する。
     *
     * @param attacker 攻撃者（プレイヤー）
     * @param target   攻撃対象
     * @param damage   ダメージ量（通常 28.0F）
     */
    public static void execute(Player attacker, Entity target, float damage) {
        executeInternal(attacker, target, damage, new java.util.HashSet<>());
    }

    private static void executeInternal(Player attacker, Entity target, float damage, java.util.Set<Entity> visited) {
        if (target == null || attacker == null) return;
        if (!visited.add(target)) return; // 循環防止
        if (target.level().isClientSide) return;
        if (!(target.level() instanceof ServerLevel serverLevel)) return;

        // =========================================================
        // 【point4】殴った敵を「干渉不可」にする + 【全NBTを0/falseに】
        // 【point5】このMod自身を含むあらゆるMixin/Unsafe/ASM/イベント干渉を遮断
        // =========================================================
        PlayDamageShield.protect(target);
        PlayDamageShield.resetAllNbt(target);

        // 遊戯者の剣自身の処理として実行（干渉遮断を自己適用しない）
        PlayDamageShield.runAsSelf(() -> {
            // 1. 無敵時間を強制剥奪
            target.invulnerableTime = 0;

            // 2. 演出（黒と白のパーティクル & 斬撃ヒット音）
            spawnPlayDamageEffects(serverLevel, target);

            // 3. レンダリングだけの仮エンティティ・無限召喚・Non-Entity対策
            handleProxyAndNonEntity(serverLevel, attacker, target, damage, visited);

            // 4. 直接HP減算（ノックバック/倒れ込みは一切付与しない → point1 / point3）
            if (target instanceof LivingEntity living) {
                float currentHealth = living.getHealth();
                float newHealth = Math.max(0.0F, currentHealth - damage);

                // 【貫通】無敵時間は既に剥奪。ダメージが通っている感の被弾フラッシュ＋被弾者記録
                try {
                    living.hurtTime = 10;
                    living.hurtDuration = 10;
                    living.setLastHurtByPlayer(attacker);
                } catch (Throwable ignored) {}

                // 直接メモリ・フィールド書き換え
                directSetHealth(living, newHealth);

                // 死亡判定 → 【point6】倒した敵を「宇宙」にする
                if (newHealth <= 0.0F) {
                    forceKill(serverLevel, living);
                }
            } else {
                // LivingEntity でないダミーエンティティの場合、即座に破棄
                try {
                    target.setRemoved(Entity.RemovalReason.KILLED);
                    target.discard();
                    TrialHaloEngine.erase(serverLevel, target);
                } catch (Throwable ignored) {}
            }
        });
    }

    /**
     * メモリ直接書き換え (Unsafe) + リフレクション + SynchedEntityData による強制HP設定。
     * バニラの hurt() メソッドを通さず、あらゆるイベントや防御計算を迂回する。
     */
    public static void directSetHealth(LivingEntity living, float health) {
        if (living == null) return;
        // 遊戯者の剣自身の処理として実行（干渉遮断を通す）
        PlayDamageShield.runAsSelf(() -> {
            // 1. Unsafe による生メモリ書き換え（アンチMixin・セキュリティ制限回避）
            if (UNSAFE != null && HEALTH_FIELD_OFFSET != -1L) {
                try {
                    UNSAFE.putFloat(living, HEALTH_FIELD_OFFSET, health);
                } catch (Throwable ignored) {}
            }

            // 2. SynchedEntityData 直接同期
            try {
                if (DATA_HEALTH_ID != null) {
                    living.getEntityData().set(DATA_HEALTH_ID, health);
                }
            } catch (Throwable ignored) {}

            // 3. バニラ setHealth（同期フラグ更新用）
            try {
                living.setHealth(health);
            } catch (Throwable ignored) {}
        });
    }

    /**
     * 仮エンティティ・無限召喚・身代わり・Non-Entityの裏に潜む本体を追跡し、連鎖的に戯ダメージを与える。
     */
    private static void handleProxyAndNonEntity(ServerLevel level, Player attacker, Entity target, float damage, java.util.Set<Entity> visited) {
        // 親エンティティ、搭乗者、車両の走査
        if (target.getVehicle() != null && target.getVehicle() != target) {
            executeInternal(attacker, target.getVehicle(), damage, visited);
        }
        for (Entity passenger : target.getPassengers()) {
            if (passenger != null && passenger != target) {
                executeInternal(attacker, passenger, damage, visited);
            }
        }

        // 明示的にMkr標的ロックされている不正エンティティのみNon-Entity追跡
        if (MkrTargetRegistry.isLocked(target)) {
            try {
                List<MkrConnectorTracer.NonEntityCore> cores = MkrConnectorTracer.trace(target);
                if (!cores.isEmpty()) {
                    MkrConceptBreaker.breakFromAnchor(level, target);
                }
            } catch (Throwable ignored) {}
            MkrSystemPurge.setTrap(target.getClass().getName(), true);
        }
    }

    /**
     * 確実にエンティティを消滅・完全抹殺させる処理。
     * Mixin による setHealth / setRemoved / discard のキャンセルを直接メモリ書き換えと管理層除去で完全突破する。
     */
    public static void forceKill(ServerLevel level, LivingEntity living) {
        if (living == null) return;

        // 1. BossCoreEntity (kumorizoraneko等) の専用解体
        if (living instanceof com.tyami.forlaism.entity.BossCoreEntity bossCore) {
            java.util.UUID bossId = bossCore.getBossId();
            if (bossId != null) {
                try {
                    com.tyami.forlaism.world.BossManager.destroyBoss(level.getServer(), bossId);
                } catch (Throwable ignored) {}
            }
            // サーバーの全BossDataから kumorizoraneko を一掃
            try {
                com.tyami.forlaism.world.BossData data = com.tyami.forlaism.world.BossData.get(level.getServer());
                List<java.util.UUID> toRemove = new java.util.ArrayList<>();
                for (com.tyami.forlaism.world.BossInstance bi : data.bosses.values()) {
                    if ("kumorizoraneko".equals(bi.skinId) || "???".equals(bi.displayName)) {
                        toRemove.add(bi.id);
                    }
                }
                for (java.util.UUID id : toRemove) {
                    com.tyami.forlaism.world.BossManager.destroyBoss(level.getServer(), id);
                }
                data.setDirty();
                com.tyami.forlaism.world.BossManager.broadcastSync(level.getServer());
            } catch (Throwable ignored) {}
        }

        killCleanly(level, living);
    }

    /**
     * 確実に「死なせる」が、エンティティ自体は削除しない（無限復活のみ最終手段で Overnull）。
     *
     * <p>【戯ダメージ改善】:
     * <ul>
     *   <li>倒したら消滅させない（removeEntity / forceRemove / setRemoved / discard を使わない）</li>
     *   <li>ドロップ・XP・バニラの死亡アニメーションを通す（{@code living.die(...)} をバニラ経路で1回）</li>
     *   <li>パーティクルだけのダサい消失でなく、閃光+音+画面+シェーダー（KillShaderRenderer）で撃破演出</li>
     *   <li>【貫通】上位防御/無限復活に対し、生メモリHP0 + 復活無効化 + executingフラグ + 再試行 + Overnull</li>
     * </ul>
     */
    public static void killCleanly(ServerLevel level, LivingEntity living) {
        if (living == null || living.isRemoved()) return;
        if (living.level().isClientSide) return;

        // 遊戯者の剣自身の処理として実行（干渉遮断を通す）
        PlayDamageShield.runAsSelf(() -> killCleanlyInternal(level, living));
    }

    private static void killCleanlyInternal(ServerLevel level, LivingEntity living) {
        net.minecraft.world.damagesource.DamageSource source = level.damageSources().genericKill();

        // raw HP=0 & dead=true（防御MixinのsetHealthキャンセルをバイパス）
        directSetHealth(living, 0.0F);
        rawSetDead(living, true);

        // 【point3】「倒れたまま永遠に停止」ではなく【point6】「倒した敵を宇宙にする」。
        // 倒した敵を消さず、宇宙（Cosmos）として描画・保護し、tickDeathによる自動removeを抑止する。
        try {
            PlayDamageShield.markCosmos(living); // 干渉遮断 + 宇宙化 + tickDeath抑止
        } catch (Throwable ignored) {}

        // 復活/不死/防御を無効化
        neutralizeDefenses(living);

        // 実行中フラグで防御Mixinを迂回しつつ、バニラの死亡を1回（演出・ドロップ・XP）
        com.tyami.forlaism.erase.EraseTracker.begin();
        try {
            living.die(source);
        } catch (Throwable ignored) {
        }

        // 復活してきた場合は再度壊して殺す
        if (living.isAlive() || living.getHealth() > 0.0F) {
            neutralizeDefenses(living);
            directSetHealth(living, 0.0F);
            rawSetDead(living, true);
            try {
                living.die(source);
            } catch (Throwable ignored) {
            }
        }
        com.tyami.forlaism.erase.EraseTracker.end();

        // 撃破演出（パーティクル以上：閃光+大爆発+音+画面揺れ）
        spawnKillEffects(level, living);

        // 【貫通】それでも生きている（無限復活/不死）なら Overnull で最終突破。
        // 通常の死亡はここに来ないので、通常キルは「消滅しない・宇宙化・ドロップあり」を保つ。
        if (living.isAlive() || living.getHealth() > 0.0F) {
            try {
                com.tyami.forlaism.util.Overnull.execute(living);
            } catch (Throwable ignored) {
            }
            // Overnull 後も宇宙化状態を維持
            try { PlayDamageShield.markCosmos(living); } catch (Throwable ignored) {}
        }

        PlayDamageDebtTracker.clearDebt(living.getUUID());
    }

    /** 生メモリで dead フラグを立てる。 */
    private static void rawSetDead(LivingEntity living, boolean dead) {
        if (UNSAFE != null && DEAD_FIELD_OFFSET != -1L) {
            try {
                UNSAFE.putBoolean(living, DEAD_FIELD_OFFSET, dead);
            } catch (Throwable ignored) {}
        }
    }

    /** このmodの復活/不死/防御/iフレームを無効化する。 */
    private static void neutralizeDefenses(LivingEntity living) {
        try {
            living.invulnerableTime = 0;
            living.hurtTime = 0;
            living.hurtDuration = 0;
            living.fallDistance = 0.0F;
        } catch (Throwable ignored) {}

        try {
            net.minecraft.nbt.CompoundTag data = living.getPersistentData();
            if (data != null) {
                data.putBoolean("ForlaismImmortal", false); // MinionHaloMixin の不死を解除
            }
        } catch (Throwable ignored) {}

        try {
            com.tyami.forlaism.damage.RinneRecoveryBlocker.clearRecovery(living.getUUID()); // 輪廻の回復阻害解除
        } catch (Throwable ignored) {}

        try {
            net.minecraft.world.entity.ai.attributes.AttributeInstance maxHp =
                    living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            com.tyami.forlaism.damage.RinneRecoveryBlocker.unlockMaxHealth(maxHp); // 最大HP固定解除
        } catch (Throwable ignored) {}

        try {
            living.removeAllEffects(); // 防御バフ類を剥がす
        } catch (Throwable ignored) {}
    }

    /** 撃破演出：閃光・爆発・粒子・音・画面揺れ（シェーダーは KillShaderRenderer で死亡演出に重ねる）。 */
    private static void spawnKillEffects(ServerLevel level, LivingEntity target) {
        Vec3 pos = target.position().add(0, target.getBbHeight() * 0.5D, 0);
        // 閃光+爆発
        level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        // 粒子（黒・白・ポータル・END_ROD）
        for (int i = 0; i < 24; i++) {
            double ox = (level.random.nextDouble() - 0.5D) * 1.2D;
            double oy = (level.random.nextDouble() - 0.5D) * 1.2D;
            double oz = (level.random.nextDouble() - 0.5D) * 1.2D;
            level.sendParticles(ParticleTypes.END_ROD, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.08D);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.05D);
            level.sendParticles(ParticleTypes.SQUID_INK, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.03D);
        }
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 1.4F);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.8F, 1.2F);
        // 画面揺れ
        com.tyami.forlaism.network.FactotumPacketHandler.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.NEAR.with(() ->
                        new net.minecraftforge.network.PacketDistributor.TargetPoint(pos.x, pos.y, pos.z, 64.0D, level.dimension())),
                new com.tyami.forlaism.network.ScreenShakePacket(10, 1.2F)
        );
    }

    /**
     * 戯ダメージ専用の黒と白のエフェクト
     */
    private static void spawnPlayDamageEffects(ServerLevel level, Entity target) {
        Vec3 pos = target.position().add(0, target.getBbHeight() * 0.5D, 0);

        // 斬撃・重厚ヒット音
        level.playSound(
                null,
                pos.x, pos.y, pos.z,
                SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.PLAYERS,
                1.5F,
                0.7F
        );
        level.playSound(
                null,
                pos.x, pos.y, pos.z,
                SoundEvents.ZOMBIE_VILLAGER_CURE,
                SoundSource.PLAYERS,
                0.8F,
                1.6F
        );
        // ダメージが通っている感の追加ヒット音
        level.playSound(
                null,
                pos.x, pos.y, pos.z,
                SoundEvents.GENERIC_HURT,
                SoundSource.PLAYERS,
                1.0F,
                0.9F
        );

        // バニラのダメージ数値インジケータ＋被弾フラッシュ（hurtTimeは呼び出し側で設定）
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, pos.x, pos.y, pos.z, 6, 0.2D, 0.2D, 0.2D, 0.0D);

        // 白（END_ROD）と黒（SMOKE / SQUID_INK）の粒子演出
        for (int i = 0; i < 15; i++) {
            double ox = (level.random.nextDouble() - 0.5D) * 0.8D;
            double oy = (level.random.nextDouble() - 0.5D) * 0.8D;
            double oz = (level.random.nextDouble() - 0.5D) * 0.8D;

            level.sendParticles(ParticleTypes.END_ROD, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.05D);
            level.sendParticles(ParticleTypes.SMOKE, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.02D);
            level.sendParticles(ParticleTypes.SQUID_INK, pos.x + ox, pos.y + oy, pos.z + oz, 1, 0, 0, 0, 0.02D);
        }

        // 薙ぎ払いエフェクト
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0.0D);
    }
}
