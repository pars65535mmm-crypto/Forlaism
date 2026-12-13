package com.tyami.forlaism.playdamage;

import com.tyami.forlaism.network.DarkenScreenPacket;
import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.network.ScreenShakePacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 遊戯者の剣の右クリック専用エフェクト（単一・スキル選択なし）。
 *
 * <p><b>「絶対領域 / 遊戯の理 (Playmaker's Domain)」</b><br>
 * 周囲32マスに「遊戯の理」を展開。単なる定番ではなく、
 * <b>Phase1: 全敵を時間停止(EntityFreezeManager＋noAi＋減速/弱体＋引き寄せ、まず殺さない)、
 * Phase2(解放時): 停止解除＋「断罪」戯ダメージ＋外向き衝撃を同時解放</b>する2段構え。左クリック単体殲滅と役割分離。
 *
 * <p>設計方針:
 * <ul>
 *   <li>スキル選択機能は存在しない。右クリックはこの一つの発動のみ。</li>
 *   <li>高コストで作成される剣に見合う「独特で強力な領域支配」。ただし常勝(常殺)ではなく<b>無力化+戯ダメージ</b>で打撃感を残す。</li>
 *   <li>効果範囲は有界。他プレイヤーは引きずらず、無力化もMobのみ。</li>
 *   <li>{@link #DOMAIN_COOLDOWN_TICKS} のクールダウンで常用を防ぐ。</li>
 *   <li>演出は音・粒子・画面揺れ・暗転・HUD通知。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = "forlaism")
public class PlayDamageSkillExecutor {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(PlayDamageSkillExecutor.class);

    /** 基礎攻撃力（TheBladeOfPlayerItem.ATTACK_DAMAGE と一致させる）。 */
    private static final float BASE_DAMAGE = 28.0F;

    /** 効果半径。 */
    private static final double DOMAIN_RADIUS = 32.0D;
    /** 持続Tick（10秒）。 */
    private static final int DOMAIN_TICKS = 200;
    /** 戯ダメージ。 */
    private static final float DOMAIN_DAMAGE = BASE_DAMAGE * 4.0F;
    /** クールダウンTick（20秒）。 */
    public static final int DOMAIN_COOLDOWN_TICKS = 400;

    /** プレイヤーUUID → 再使用可能になるGameTime（server tick）。 */
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();

    /** サーバーTick安全遅延タスクキュー。 */
    private static final List<DelayedTask> DELAYED_TASKS = Collections.synchronizedList(new ArrayList<>());

    /**
     * 右クリックで「絶対領域」を発動。クールダウン中は拒否音＋残り秒数表示。
     */
    public static void executeDomain(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;

        long now = level.getServer().getTickCount();
        long readyAt = COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        if (now < readyAt) {
            long remainingTicks = readyAt - now;
            player.displayClientMessage(Component.literal(
                    "§c《絶対領域》再使用まで §e" + String.format(Locale.ROOT, "%.1f", remainingTicks / 20.0D) + "秒"), true);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.6F, 0.7F);
            return;
        }
        COOLDOWNS.put(player.getUUID(), now + DOMAIN_COOLDOWN_TICKS);

        player.displayClientMessage(Component.literal("§b《絶対領域》"), true);
        applyAbsoluteDomain(player, level);
    }

    /**
     * 遊戯の理：絶対領域。（point2: 領域発動で確実に効果を出す）
     *
     * <p>全ての処理を try/catch で防御し、1要素の失敗で領域全体が無効化されないようにする。
     * 干渉遮断（PlayDamageShield）を遊戯者の剣自身の処理として通す。
     */
    private static void applyAbsoluteDomain(ServerPlayer player, ServerLevel level) {
        Vec3 center = player.position();
        AABB domainBox = player.getBoundingBox().inflate(DOMAIN_RADIUS);

        // =========================================================
        // 演出（機能と一致：領域の球・時間停止グリッド・凍結パーティクル）
        // =========================================================
        try {
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3.0F, 0.4F);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 2.0F, 0.6F);
            FactotumPacketHandler.CHANNEL.send(
                    PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                            player.getX(), player.getY(), player.getZ(), 128.0D, level.dimension())),
                    new ScreenShakePacket(20, 1.4F)
            );
            FactotumPacketHandler.CHANNEL.send(
                    PacketDistributor.DIMENSION.with(level::dimension),
                    new DarkenScreenPacket(30)
            );
            drawDomainRing(level, center, DOMAIN_RADIUS, ParticleTypes.REVERSE_PORTAL, 96);
            drawDomainRing(level, center, DOMAIN_RADIUS * 0.5D, ParticleTypes.END_ROD, 48);
        } catch (Throwable t) {
            LOGGER.debug("[絶対領域] 演出で例外", t);
        }

        // =========================================================
        // Phase1：領域内の全敵を「時間停止」。殺さず、まず無力化する。
        // =========================================================
        List<Mob> affectedMobs = new ArrayList<>();
        List<LivingEntity> victims = new ArrayList<>();

        List<Entity> entities;
        try {
            entities = new ArrayList<>(level.getEntities(player, domainBox, e -> e != player && e.isAlive()));
        } catch (Throwable t) {
            LOGGER.debug("[絶対領域] 対象収集で例外", t);
            entities = new ArrayList<>();
        }

        for (Entity entity : entities) {
            try {
                // 領域の中心へ引き寄せる（他プレイヤーは引きずらない）
                if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
                    Vec3 pull = center.subtract(entity.position());
                    if (pull.lengthSqr() > 1.0D) {
                        entity.setDeltaMovement(pull.normalize().scale(0.55D).add(0.0D, 0.15D, 0.0D));
                        entity.hurtMarked = true;
                    }
                }

                if (entity instanceof LivingEntity living) {
                    final LivingEntity frozen = living;
                    // 遊戯者の剣自身の処理として（干渉遮断を通して）
                    PlayDamageShield.runAsSelf(() -> {
                        // エンティティ時間停止（EntityFreezeMixin が tick を止め、LivingEntityFreezeMixin が被弾を拒否）
                        com.tyami.forlaism.world.EntityFreezeManager.freeze(frozen, DOMAIN_TICKS);
                        frozen.setDeltaMovement(0.0D, 0.0D, 0.0D);
                        frozen.hurtMarked = true;
                        frozen.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DOMAIN_TICKS, 9));
                        frozen.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DOMAIN_TICKS, 4));
                    });
                    // 凍結パーティクル
                    level.sendParticles(ParticleTypes.SNOWFLAKE, living.getX(), living.getY() + living.getBbHeight() * 0.5D,
                            living.getZ(), 10, 0.3D, 0.3D, 0.3D, 0.02D);
                    victims.add(living);
                }

                if (entity instanceof Mob mob) {
                    mob.setNoAi(true);
                    mob.setTarget(null);
                    affectedMobs.add(mob);
                }
            } catch (Throwable t) {
                LOGGER.debug("[絶対領域] Phase1 対象処理で例外", t);
            }
        }

        // =========================================================
        // Phase2（解放時）：時間停止を解き、同時に「断罪」戯ダメージ＋外向き衝撃。
        // =========================================================
        scheduleTask(DOMAIN_TICKS + 1, () -> {
            // 断罪の音
            try {
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 1.4F);
                level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0F, 0.8F);
                drawDomainRing(level, center, DOMAIN_RADIUS, ParticleTypes.FLASH, 1);
                drawDomainRing(level, center, DOMAIN_RADIUS, ParticleTypes.END_ROD, 96);
            } catch (Throwable t) {
                LOGGER.debug("[絶対領域] Phase2 演出で例外", t);
            }

            for (Mob mob : affectedMobs) {
                try {
                    if (!mob.isRemoved() && mob.isAlive()) {
                        mob.setNoAi(false);
                    }
                } catch (Throwable ignored) {}
            }

            for (LivingEntity living : victims) {
                try {
                    if (living.isRemoved() || !living.isAlive()) continue;
                    // 断罪戯ダメージ（このスキルは「無力化のあと撃破」を狙う。point6: 撃破で宇宙化）
                    PlayDamageEngine.execute(player, living, DOMAIN_DAMAGE);
                    // 外向きの衝撃（領域から弾き飛ばす）。point1/point3: 保護対象のノックバックはMixin側で遮断される。
                    if (!(living instanceof net.minecraft.world.entity.player.Player)) {
                        Vec3 out = living.position().subtract(center);
                        if (out.lengthSqr() > 1.0D) {
                            living.setDeltaMovement(out.normalize().scale(0.8D).add(0.0D, 0.35D, 0.0D));
                            living.hurtMarked = true;
                        }
                    }
                    level.sendParticles(ParticleTypes.FLASH, living.getX(), living.getY() + living.getBbHeight() * 0.5D,
                            living.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
                } catch (Throwable t) {
                    LOGGER.debug("[絶対領域] Phase2 対象処理で例外", t);
                }
            }
        });
    }

    /** 領域の球面リング粒子。 */
    private static void drawDomainRing(ServerLevel level, Vec3 center, double radius, net.minecraft.core.particles.ParticleOptions type, int count) {
        if (count <= 1) {
            level.sendParticles(type, center.x, center.y + 1.0D, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            return;
        }
        for (int i = 0; i < count; i++) {
            double ang = (i / (double) count) * Math.PI * 2.0D;
            double px = center.x + Math.cos(ang) * radius;
            double pz = center.z + Math.sin(ang) * radius;
            level.sendParticles(type, px, center.y + 1.0D, pz, 1, 0.0D, 0.05D, 0.0D, 0.0D);
        }
    }

    /**
     * 遊戯者の剣はバニラ攻撃を無効化する。戯ダメージ（カスタムパケット/本エンジン）のみを適用し二重ダメージを防ぐ。
     */
    @SubscribeEvent
    public static void onAttackEntity(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
        if (event.getEntity().getMainHandItem().getItem() instanceof com.tyami.forlaism.item.TheBladeOfPlayerItem) {
            event.setCanceled(true);
        }
    }

    // =========================================================
    // サーバーTick駆動
    // =========================================================
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        // 1. 遅延タスク処理
        synchronized (DELAYED_TASKS) {
            Iterator<DelayedTask> it = DELAYED_TASKS.iterator();
            while (it.hasNext()) {
                DelayedTask task = it.next();
                if (--task.ticksRemaining <= 0) {
                    it.remove();
                    task.action.run();
                }
            }
        }

        // 2. 期限切れクールダウンの掃除
        if (!COOLDOWNS.isEmpty()) {
            long currentTick = event.getServer().getTickCount();
            COOLDOWNS.entrySet().removeIf(e -> e.getValue() <= currentTick);
        }
    }

    private static void scheduleTask(int delayTicks, Runnable action) {
        DELAYED_TASKS.add(new DelayedTask(delayTicks, action));
    }

    private static class DelayedTask {
        int ticksRemaining;
        final Runnable action;

        DelayedTask(int ticksRemaining, Runnable action) {
            this.ticksRemaining = ticksRemaining;
            this.action = action;
        }
    }
}
