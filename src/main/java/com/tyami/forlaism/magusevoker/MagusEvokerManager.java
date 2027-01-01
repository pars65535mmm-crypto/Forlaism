package com.tyami.forlaism.magusevoker;

import com.tyami.forlaism.backup.ApostasiaExternalStore;
import com.tyami.forlaism.backup.ApostasiaStateCodec;
import com.tyami.forlaism.network.FactotumPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「アポスタシア」（非Entityボス）のサーバー側統合管理。
 */
public final class MagusEvokerManager {

    private static final Map<UUID, MagusEvokerState> ACTIVE_BOSSES = new ConcurrentHashMap<>();
    private static final Map<UUID, MagusEvokerState> MIRROR_BOSSES = new ConcurrentHashMap<>();
    private static final Map<UUID, MagusEvokerState.Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();
    private static final Set<UUID> LEGITIMATELY_REMOVED = ConcurrentHashMap.newKeySet();

    /**
     * 正規の状態置き場。ACTIVE / MIRROR / SNAPSHOTS はここから毎Tick再構築される。
     * どれか1つが外部から消されても、ここから復活できる。
     */
    private static final Map<UUID, MagusEvokerState> CANONICAL_BOSSES = new ConcurrentHashMap<>();

    /** 同一サーバーティックでの二重駆動を防ぐ（予備Tickルート用）。 */
    private static long lastDrivenServerTick = Long.MIN_VALUE;

    private static final double TARGET_RANGE = 64.0D;
    private static final double MOVE_SPEED = 0.08D;
    private static final Random RNG = new Random();

    private MagusEvokerManager() {}

    public static MagusEvokerState spawn(ServerLevel level, double x, double y, double z, float yaw) {
        UUID id = UUID.randomUUID();
        MagusEvokerState state = new MagusEvokerState(id, level.dimension(), x, y, z, yaw);
        ACTIVE_BOSSES.put(id, state);
        MIRROR_BOSSES.put(id, state);
        SNAPSHOTS.put(id, state.createSnapshot());
        CANONICAL_BOSSES.put(id, state);
        ApostasiaExternalStore.onSummon(state);
        syncDimension(level);
        return state;
    }

    public static int clearAll(MinecraftServer server) {
        int count = Math.max(ACTIVE_BOSSES.size(), MIRROR_BOSSES.size());
        List<UUID> removed = new ArrayList<>(CANONICAL_BOSSES.keySet());
        for (UUID id : removed) {
            LEGITIMATELY_REMOVED.add(id);
        }
        ACTIVE_BOSSES.clear();
        MIRROR_BOSSES.clear();
        SNAPSHOTS.clear();
        CANONICAL_BOSSES.clear();
        ApostasiaExternalStore.onDefeat();
        for (ServerLevel level : server.getAllLevels()) {
            syncDimension(level, removed);
        }
        return count;
    }

    public static void onServerLevelTick(ServerLevel level) {
        lastDrivenServerTick = level.getServer().getTickCount();
        verifyIntegrity();

        ResourceKey<Level> dim = level.dimension();
        boolean changed = false;
        List<UUID> defeated = new ArrayList<>();

        for (MagusEvokerState boss : ACTIVE_BOSSES.values()) {
            if (boss.id == null || boss.dimension == null || boss.phase == null
                    || boss.summonedMinions == null || boss.fangs == null) {
                // フィールドを消された個体は例外で落とさず、外部JSONから作り直す
                rebuildFromExternalJson();
                continue;
            }
            if (!boss.dimension.equals(dim)) continue;

            if (boss.hp <= 0.0F || Float.isNaN(boss.hp)) {
                MagusEvokerState.Snapshot snap = SNAPSHOTS.get(boss.id);
                if (snap != null && snap.hp() <= 0.0F) {
                    defeated.add(boss.id);
                    continue;
                } else if (snap != null) {
                    boss.restoreFrom(snap);
                }
            }

            tickBoss(level, boss);
            SNAPSHOTS.put(boss.id, boss.createSnapshot());
            ApostasiaExternalStore.onTick(boss);
            changed = true;
        }

        for (UUID id : defeated) {
            MagusEvokerState removed = ACTIVE_BOSSES.get(id);
            if (removed == null) removed = CANONICAL_BOSSES.get(id);
            LEGITIMATELY_REMOVED.add(id);
            ACTIVE_BOSSES.remove(id);
            MIRROR_BOSSES.remove(id);
            SNAPSHOTS.remove(id);
            CANONICAL_BOSSES.remove(id);
            if (removed != null) {
                onBossDefeated(level, removed);
            }
            ApostasiaExternalStore.onDefeat();
            changed = true;
        }

        if (changed) {
            syncDimension(level, defeated);
        }
    }

    /**
     * ServerLevel#tick が何らかの理由で止まったときの予備駆動。
     * 通常は ServerLevel 側の TAIL 注入が先に回るので、ここでは何もしない。
     */
    public static void onServerTick(MinecraftServer server) {
        if (lastDrivenServerTick == server.getTickCount()) return;
        // 時間停止中は ServerLevel#tick が意図的に止まっているので、予備ルートで動かさない
        if (com.tyami.forlaism.world.WorldTimeFreezeManager.isFrozen()) return;
        for (ServerLevel level : server.getAllLevels()) {
            onServerLevelTick(level);
        }
    }

    /** ACTIVE / MIRROR / SNAPSHOTS を正規状態から組み直す。 */
    private static void verifyIntegrity() {
        // 正規状態が消されていたら、残っているミラーから戻す
        for (Map.Entry<UUID, MagusEvokerState> entry : MIRROR_BOSSES.entrySet()) {
            CANONICAL_BOSSES.putIfAbsent(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<UUID, MagusEvokerState> entry : ACTIVE_BOSSES.entrySet()) {
            CANONICAL_BOSSES.putIfAbsent(entry.getKey(), entry.getValue());
        }

        for (Map.Entry<UUID, MagusEvokerState> entry : CANONICAL_BOSSES.entrySet()) {
            UUID id = entry.getKey();
            if (LEGITIMATELY_REMOVED.contains(id)) {
                if (!ApostasiaExternalStore.isLegitDefeat()) {
                    // 正規撃破の記録がないのに消されたことにされている → 改ざんとして拒否する
                    LEGITIMATELY_REMOVED.remove(id);
                    ApostasiaExternalStore.log("tamper: LEGITIMATELY_REMOVED poison rejected for " + id);
                } else {
                    CANONICAL_BOSSES.remove(id);
                    continue;
                }
            }

            MagusEvokerState canonical = entry.getValue();
            ACTIVE_BOSSES.putIfAbsent(id, canonical);
            MIRROR_BOSSES.putIfAbsent(id, canonical);

            if (canonical.id == null || canonical.dimension == null || canonical.phase == null
                    || canonical.summonedMinions == null || canonical.fangs == null) {
                // フィールドだけ消された個体。汚れたスナップショットを作らないよう触らず、
                // tick側で外部JSONから作り直す
                continue;
            }

            MagusEvokerState.Snapshot snap = SNAPSHOTS.get(id);
            if (snap == null) {
                snap = canonical.createSnapshot();
                SNAPSHOTS.put(id, snap);
            }

            // 不正な数値は最後の適正スナップショットへ戻す
            // （hpだけ0に消された場合も、スナップショットが生きていればそちらへ戻す）
            if (Float.isNaN(canonical.hp) || Float.isInfinite(canonical.hp)
                    || canonical.hp < 0.0F || canonical.hp > MagusEvokerState.MAX_HP
                    || (canonical.hp <= 0.0F && snap.hp() > 0.0F)) {
                canonical.restoreFrom(snap);
            }
        }
    }

    private static void tickBoss(ServerLevel level, MagusEvokerState boss) {
        boss.tickCount++;
        if (boss.invulnerableTicks > 0) {
            boss.invulnerableTicks--;
        }

        // HP 70%未満で第二形態へ移行
        if (boss.form == 1 && boss.hp < MagusEvokerState.PHASE2_ENTER_HP) {
            MagusEvokerForm2Handler.startTransition(level, boss);
        }
        // HP 30%以下で第三形態へ移行
        if (boss.form == 2 && boss.hp <= MagusEvokerState.PHASE3_ENTER_HP) {
            MagusEvokerForm3Handler.startTransition(level, boss);
        }
        // HP 5%以下で最終形態へ移行
        if (boss.form == 3 && boss.hp <= MagusEvokerState.PHASE4_ENTER_HP) {
            MagusEvokerForm4Handler.startTransition(level, boss);
        }

        ServerPlayer target = findNearestTarget(level, boss);
        boolean isTransitionFlying = boss.phase == MagusEvokerState.AttackPhase.F2_TRANSITION_RISE
                || boss.phase == MagusEvokerState.AttackPhase.F2_TRANSITION_METEOR
                || boss.phase == MagusEvokerState.AttackPhase.F2_TRANSITION_ARENA_CAST
                || boss.phase == MagusEvokerState.AttackPhase.F2_TRANSITION_CHAOS_LIGHTNING
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_RISE
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_CIRCLES
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_CHARGE
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_LASER
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_FALL
                || boss.phase == MagusEvokerState.AttackPhase.F3_SPEC_SHIELD_BREAK
                || boss.phase == MagusEvokerState.AttackPhase.F3_PAT_Y5_CAST
                || boss.form >= 4;
        boolean isSpinning = boss.phase == MagusEvokerState.AttackPhase.F2_INTRO_SPIN_ACTIVE
                || boss.phase == MagusEvokerState.AttackPhase.F3_TRANSITION_LASER;

        if (target != null && !isSpinning) {
            boss.targetPlayerId = target.getUUID();
            double dx = target.getX() - boss.x;
            double dz = target.getZ() - boss.z;
            float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            boss.yaw = rotlerp(boss.yaw, desiredYaw, 10.0F);
            boss.headYaw = boss.yaw;

            double horizDist = Math.sqrt(dx * dx + dz * dz);
            if (!boss.isCasting && !boss.isShielded && !isTransitionFlying && horizDist > 6.5D) {
                double nx = dx / horizDist;
                double nz = dz / horizDist;
                double nextX = boss.x + nx * MOVE_SPEED;
                double nextZ = boss.z + nz * MOVE_SPEED;
                double groundY = findGroundY(level, nextX, boss.y, nextZ);
                boss.x = nextX;
                boss.y = Mth.lerp(0.2D, boss.y, groundY);
                boss.z = nextZ;
            } else if (!isTransitionFlying) {
                double groundY = findGroundY(level, boss.x, boss.y, boss.z);
                boss.y = Mth.lerp(0.2D, boss.y, groundY);
            }
        } else if (target == null) {
            boss.targetPlayerId = null;
        }

        // 共通ギミックTick
        tickFangs(level, boss);
        tickBeamTelegraphs(level, boss);
        tickProjectiles(level, boss, target);
        tickBlackHole(level, boss);
        tickObsidianSpikes(boss);
        tickFlameWall(level, boss);
        tickAfterimages(boss);
        tickSlashLines(level, boss);
        tickTempBlocks(level, boss);
        tickDashTrails(boss);

        if (boss.isCasting && boss.tickCount % 2 == 0) {
            level.sendParticles(boss.form >= 2 ? ParticleTypes.FLAME : ParticleTypes.WITCH,
                    boss.x, boss.y + 1.8D, boss.z,
                    3, 0.35D, 0.35D, 0.35D, 0.02D);
        }

        boss.phaseTicks++;

        // 最終形態 / 第三形態 / 第二形態フェーズなら専用ハンドラに委譲
        if (MagusEvokerForm4Handler.tickForm4Phase(level, boss, target)) {
            return;
        }
        if (MagusEvokerForm3Handler.tickForm3Phase(level, boss, target)) {
            return;
        }
        if (MagusEvokerForm2Handler.tickForm2Phase(level, boss, target)) {
            return;
        }

        // 第一形態ステートマシン
        switch (boss.phase) {
            case IDLE -> {
                if (boss.phaseTicks >= 20 && target != null) {
                    startLoopLightning(level, boss, target);
                }
            }
            case LOOP_LIGHTNING_CAST -> tickLightningCast(level, boss, target, 60, 45, () -> {
                enterPhase(boss, MagusEvokerState.AttackPhase.FANG_CAST);
                boss.isCasting = true;
                boss.castTicks = 0;
                boss.castMaxTicks = 20;
                boss.showStrikeWarning = false;
                playCastSound(level, boss);
            });
            case FANG_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    enterPhase(boss, MagusEvokerState.AttackPhase.FANG_CHASE);
                    boss.fangCurX = boss.x;
                    boss.fangCurY = boss.y;
                    boss.fangCurZ = boss.z;
                }
            }
            case FANG_CHASE -> tickFangChasePhase(level, boss, target);

            case P1_AXE_GRAB_LIGHTNING -> tickLightningCast(level, boss, target, 60, 45, () -> {
                enterPhase(boss, MagusEvokerState.AttackPhase.P1_AXE_BARRAGE_CAST);
                boss.isCasting = true;
                boss.castTicks = 0;
                boss.castMaxTicks = 40;
                boss.showStrikeWarning = false;
                playCastSound(level, boss);
            });
            case P1_AXE_BARRAGE_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 40) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    enterPhase(boss, MagusEvokerState.AttackPhase.P1_AXE_BARRAGE_FIRE);
                    boss.subStep = 0;
                    boss.subTicks = 0;
                }
            }
            case P1_AXE_BARRAGE_FIRE -> tickPattern1Barrage(level, boss, target);
            case P1_AXE_THROW_WAIT -> tickPattern1BigAxeThrow(level, boss, target);

            case P2_BH_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    double bhX = target != null ? target.getX() : boss.x;
                    double bhY = (target != null ? target.getY() : boss.y) + 1.2D;
                    double bhZ = target != null ? target.getZ() : boss.z;
                    boss.blackHole = new MagusEvokerState.BlackHoleInstance(bhX, bhY, bhZ, 200);
                    level.playSound(null, bhX, bhY, bhZ,
                            SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.4F, 0.6F);
                    enterPhase(boss, MagusEvokerState.AttackPhase.P2_BH_ACTIVE);
                    boss.subStep = 0;
                    boss.subTicks = 0;
                }
            }
            case P2_BH_ACTIVE -> tickPattern2BlackHoleActive(level, boss, target);

            case P3_BEAM_CAST -> {
                boss.castTicks++;
                boss.showBackMagicCircles = true;
                boss.visibleCircleCount = Math.min(20, 1 + (boss.castTicks * 20) / 140);
                if (boss.castTicks >= 140) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.visibleCircleCount = 20;
                    enterPhase(boss, MagusEvokerState.AttackPhase.P3_BEAM_FIRE);
                    boss.subStep = 0;
                    boss.subTicks = 0;
                }
            }
            case P3_BEAM_FIRE -> tickPattern3BeamFire(level, boss, target);
            case P3_VINDICATOR_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 40) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    spawnVindicators(level, boss);
                    enterPhase(boss, MagusEvokerState.AttackPhase.P3_VINDICATOR_SHIELD);
                    boss.isShielded = true;
                }
            }
            case P3_VINDICATOR_SHIELD -> tickPattern3VindicatorShield(level, boss, target);
            default -> {}
        }
    }

    private static void enterPhase(MagusEvokerState boss, MagusEvokerState.AttackPhase next) {
        boss.phase = next;
        boss.phaseTicks = 0;
    }

    private static void startLoopLightning(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        enterPhase(boss, MagusEvokerState.AttackPhase.LOOP_LIGHTNING_CAST);
        boss.isCasting = true;
        boss.castTicks = 0;
        boss.castMaxTicks = 60;
        boss.showStrikeWarning = true;
        boss.strikeLocked = false;
        if (target != null) {
            boss.strikeX = target.getX();
            boss.strikeY = target.getY();
            boss.strikeZ = target.getZ();
        }
        playCastSound(level, boss);
    }

    private static void tickLightningCast(ServerLevel level, MagusEvokerState boss, ServerPlayer target,
                                          int maxTicks, int lockTick, Runnable onComplete) {
        boss.isCasting = true;
        boss.castMaxTicks = maxTicks;
        boss.showStrikeWarning = true;
        boss.castTicks++;

        if (!boss.strikeLocked && boss.castTicks >= lockTick) {
            boss.strikeLocked = true;
        }
        if (!boss.strikeLocked && target != null) {
            boss.strikeX = target.getX();
            boss.strikeY = target.getY();
            boss.strikeZ = target.getZ();
        }

        if (boss.castTicks >= maxTicks) {
            executeRainbowLightning(level, boss);
            boss.isCasting = false;
            boss.castTicks = 0;
            boss.showStrikeWarning = false;
            boss.strikeLocked = false;
            onComplete.run();
        }
    }

    private static void tickFangChasePhase(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        if (boss.phaseTicks % 3 == 0 && target != null) {
            double dx = target.getX() - boss.fangCurX;
            double dz = target.getZ() - boss.fangCurZ;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 0.1D) {
                double step = Math.min(1.15D, dist);
                boss.fangCurX += (dx / dist) * step;
                boss.fangCurZ += (dz / dist) * step;
            }
            boss.fangCurY = findGroundY(level, boss.fangCurX, target.getY(), boss.fangCurZ);
            boss.fangs.add(new MagusEvokerState.FangInstance(boss.fangCurX, boss.fangCurY, boss.fangCurZ));
            level.playSound(null, boss.fangCurX, boss.fangCurY, boss.fangCurZ,
                    SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 0.9F, 1.0F);
        }

        if (boss.phaseTicks >= 100) {
            chooseNextPattern(level, boss, target);
        }
    }

    private static void chooseNextPattern(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        int next = RNG.nextInt(3);
        if (next == boss.lastPatternIndex) {
            next = (next + 1 + RNG.nextInt(2)) % 3;
        }
        boss.lastPatternIndex = next;

        if (next == 0) {
            boss.hasRightHandAxe = true;
            level.playSound(null, boss.x, boss.y, boss.z,
                    SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.HOSTILE, 1.2F, 0.8F);
            enterPhase(boss, MagusEvokerState.AttackPhase.P1_AXE_GRAB_LIGHTNING);
            boss.isCasting = true;
            boss.castTicks = 0;
            boss.castMaxTicks = 60;
            boss.showStrikeWarning = true;
            boss.strikeLocked = false;
            if (target != null) {
                boss.strikeX = target.getX();
                boss.strikeY = target.getY();
                boss.strikeZ = target.getZ();
            }
            playCastSound(level, boss);
        } else if (next == 1) {
            enterPhase(boss, MagusEvokerState.AttackPhase.P2_BH_CAST);
            boss.isCasting = true;
            boss.castTicks = 0;
            boss.castMaxTicks = 60;
            boss.showStrikeWarning = false;
            playCastSound(level, boss);
        } else {
            enterPhase(boss, MagusEvokerState.AttackPhase.P3_BEAM_CAST);
            boss.isCasting = true;
            boss.castTicks = 0;
            boss.castMaxTicks = 140;
            boss.showStrikeWarning = false;
            boss.showBackMagicCircles = true;
            boss.visibleCircleCount = 1;
            playCastSound(level, boss);
        }
    }

    private static void tickPattern1Barrage(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        if (boss.phaseTicks % 3 == 0 && boss.subStep < 10) {
            int idx = boss.subStep++;
            double angleOffset = Math.toRadians((idx - 4.5D) * 16.0D);
            double bossYawRad = Math.toRadians(boss.yaw);
            double backX = boss.x + Math.sin(bossYawRad + angleOffset) * 1.6D;
            double backZ = boss.z - Math.cos(bossYawRad + angleOffset) * 1.6D;
            double backY = boss.y + 1.8D + (idx % 2) * 0.5D;

            double tx = target != null ? target.getX() : boss.x;
            double ty = target != null ? target.getY() + 1.0D : boss.y + 1.0D;
            double tz = target != null ? target.getZ() : boss.z + 5.0D;

            Vec3 dir = new Vec3(tx - backX, ty - backY, tz - backZ).normalize().scale(0.85D);
            boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                    MagusEvokerState.ProjectileKind.AXE, backX, backY, backZ, dir.x, dir.y, dir.z, 60));
            level.playSound(null, backX, backY, backZ,
                    SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 0.9F, 1.2F);
        }

        if (boss.subStep >= 10 && boss.phaseTicks >= 40) {
            enterPhase(boss, MagusEvokerState.AttackPhase.P1_AXE_THROW_WAIT);
            boss.isCasting = true;
            boss.castTicks = 0;
            boss.castMaxTicks = 14;
        }
    }

    private static void tickPattern1BigAxeThrow(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        boss.castTicks++;
        if (boss.castTicks >= 14) {
            boss.isCasting = false;
            boss.castTicks = 0;
            boss.hasRightHandAxe = false;

            double sx = boss.x;
            double sy = boss.y + 1.4D;
            double sz = boss.z;
            double tx = target != null ? target.getX() : boss.x;
            double ty = target != null ? target.getY() + 1.0D : boss.y + 1.0D;
            double tz = target != null ? target.getZ() : boss.z + 5.0D;

            Vec3 dir = new Vec3(tx - sx, ty - sy, tz - sz).normalize().scale(0.68D);
            boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                    MagusEvokerState.ProjectileKind.BIG_AXE, sx, sy, sz, dir.x, dir.y, dir.z, 65));
            level.playSound(null, sx, sy, sz,
                    SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.HOSTILE, 1.5F, 0.7F);

            startLoopLightning(level, boss, target);
        }
    }

    private static void tickPattern2BlackHoleActive(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        if (boss.blackHole == null || boss.blackHole.remainingTicks <= 0) {
            boss.blackHole = null;
            boss.isCasting = false;
            boss.showStrikeWarning = false;
            boss.strikeLocked = false;
            startLoopLightning(level, boss, target);
            return;
        }

        boss.subTicks++;
        switch (boss.subStep) {
            case 0 -> {
                if (boss.subTicks >= 36) {
                    boss.subStep = 1;
                    boss.subTicks = 0;
                    boss.castTicks = 0;
                    boss.strikeLocked = false;
                    if (target != null) {
                        boss.strikeX = target.getX();
                        boss.strikeY = target.getY();
                        boss.strikeZ = target.getZ();
                    }
                }
            }
            case 1, 2, 3 -> tickLightningCast(level, boss, target, 20, 12, () -> {
                boss.subStep++;
                boss.subTicks = 0;
                if (boss.subStep <= 3 && target != null) {
                    boss.strikeX = target.getX();
                    boss.strikeY = target.getY();
                    boss.strikeZ = target.getZ();
                } else if (boss.subStep == 4) {
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 16;
                    playCastSound(level, boss);
                }
            });
            case 4 -> {
                boss.castTicks++;
                if (boss.castTicks >= 16) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.FIREBALL,
                            boss.x, boss.y + 3.4D, boss.z, 0.0D, 0.0D, 0.0D, 80));
                    level.playSound(null, boss.x, boss.y + 3.4D, boss.z,
                            SoundEvents.GHAST_WARN, SoundSource.HOSTILE, 1.4F, 1.0F);
                    boss.subStep = 5;
                    boss.subTicks = 0;
                }
            }
            case 5 -> {
                if (boss.subTicks >= 12) {
                    for (MagusEvokerState.ProjectileInstance p : boss.projectiles) {
                        if (p.kind == MagusEvokerState.ProjectileKind.FIREBALL && p.vx == 0.0D && p.vz == 0.0D) {
                            double tx = target != null ? target.getX() : boss.x;
                            double ty = target != null ? target.getY() + 1.0D : boss.y + 1.0D;
                            double tz = target != null ? target.getZ() : boss.z + 5.0D;
                            Vec3 dir = new Vec3(tx - p.x, ty - p.y, tz - p.z).normalize().scale(0.9D);
                            p.vx = dir.x;
                            p.vy = dir.y;
                            p.vz = dir.z;
                        }
                    }
                    level.playSound(null, boss.x, boss.y + 3.4D, boss.z,
                            SoundEvents.GHAST_SHOOT, SoundSource.HOSTILE, 1.5F, 1.0F);
                    boss.subStep = 6;
                    boss.subTicks = 0;
                    if (target != null) {
                        boss.strikeX = target.getX();
                        boss.strikeY = target.getY();
                        boss.strikeZ = target.getZ();
                    }
                }
            }
            default -> tickLightningCast(level, boss, target, 28, 18, () -> {
                if (target != null) {
                    boss.strikeX = target.getX();
                    boss.strikeY = target.getY();
                    boss.strikeZ = target.getZ();
                }
            });
        }
    }

    private static void tickPattern3BeamFire(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        // ボスの背後魔法陣から着弾地点発光 → 1秒(20tick)後に発射！
        if (boss.phaseTicks % 3 == 0 && boss.subStep < 20) {
            int idx = boss.subStep++;
            Vec3 origin = getBackMagicCirclePos(boss, idx);
            double tx = target != null ? target.getX() : boss.x;
            double ty = target != null ? target.getY() + 0.1D : boss.y;
            double tz = target != null ? target.getZ() : boss.z + 8.0D;

            boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                    origin.x, origin.y, origin.z, tx, ty, tz, false, 20));
            level.playSound(null, origin.x, origin.y, origin.z,
                    SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 0.5F, 1.8F);
        }

        if (boss.subStep >= 20 && boss.beamTelegraphs.isEmpty() && boss.phaseTicks >= 85) {
            boss.showBackMagicCircles = false;
            boss.visibleCircleCount = 0;
            enterPhase(boss, MagusEvokerState.AttackPhase.P3_VINDICATOR_CAST);
            boss.isCasting = true;
            boss.castTicks = 0;
            boss.castMaxTicks = 40;
            playCastSound(level, boss);
        }
    }

    private static void tickBeamTelegraphs(ServerLevel level, MagusEvokerState boss) {
        Iterator<MagusEvokerState.BeamTelegraph> it = boss.beamTelegraphs.iterator();
        while (it.hasNext()) {
            MagusEvokerState.BeamTelegraph tele = it.next();
            tele.ageTicks++;
            if (tele.ageTicks >= tele.triggerTicks) {
                // 1秒後に着弾地点へ貫通ビームを発射＆即着弾爆発
                MagusEvokerState.ProjectileKind kind = tele.reducesMaxHp
                        ? MagusEvokerState.ProjectileKind.BLACK_BEAM
                        : (tele.fireAttributed
                                ? MagusEvokerState.ProjectileKind.FIRE_BEAM
                                : MagusEvokerState.ProjectileKind.BEAM);
                MagusEvokerState.ProjectileInstance beam = new MagusEvokerState.ProjectileInstance(
                        kind, tele.targetX, tele.targetY, tele.targetZ, 0.0D, 0.0D, 0.0D, 8);
                beam.startX = tele.startX;
                beam.startY = tele.startY;
                beam.startZ = tele.startZ;
                boss.projectiles.add(beam);

                level.sendParticles(tele.fireAttributed ? ParticleTypes.LAVA : ParticleTypes.EXPLOSION,
                        tele.targetX, tele.targetY + 0.3D, tele.targetZ, 4, 0.3D, 0.3D, 0.3D, 0.05D);
                level.playSound(null, tele.targetX, tele.targetY, tele.targetZ,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.85F, 1.3F);

                for (ServerPlayer p : level.players()) {
                    if (!isBossTarget(p)) continue;
                    if (p.distanceToSqr(tele.targetX, tele.targetY, tele.targetZ) <= 2.2D * 2.2D) {
                        if (tele.fireAttributed) p.setSecondsOnFire(4);
                        MagusPiercingDamage.applyFixedDamage(p, 8.0F, level);
                        if (tele.reducesMaxHp) {
                            MagusPiercingDamage.applyMaxHealthReduction(p, 1.0F, 600L, level);
                        }
                    }
                }
                it.remove();
            }
        }
    }

    private static void spawnVindicators(ServerLevel level, MagusEvokerState boss) {
        boss.summonedMinions.clear();
        for (int i = 0; i < 3; i++) {
            double ang = i * (2.0D * Math.PI / 3.0D);
            double vx = boss.x + Math.cos(ang) * 2.5D;
            double vz = boss.z + Math.sin(ang) * 2.5D;
            double vy = findGroundY(level, vx, boss.y, vz);

            Vindicator vindicator = EntityType.VINDICATOR.create(level);
            if (vindicator != null) {
                vindicator.moveTo(vx, vy, vz, boss.yaw, 0.0F);
                vindicator.setCustomName(Component.literal("§cアポスタシアの裁定者"));
                vindicator.setPersistenceRequired();
                level.addFreshEntity(vindicator);
                boss.summonedMinions.add(vindicator.getUUID());
                level.sendParticles(ParticleTypes.POOF, vx, vy + 1.0D, vz, 12, 0.3D, 0.5D, 0.3D, 0.05D);
            }
        }
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.5F, 0.9F);
    }

    private static void tickPattern3VindicatorShield(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        int aliveCount = 0;
        for (UUID vid : boss.summonedMinions) {
            Entity e = level.getEntity(vid);
            if (e instanceof Vindicator v && v.isAlive() && !v.isRemoved()) {
                aliveCount++;
            }
        }

        if (aliveCount > 0) {
            boss.isShielded = true;
            if (boss.phaseTicks % 5 == 0 && boss.hp < MagusEvokerState.MAX_HP) {
                boss.hp = Math.min(MagusEvokerState.MAX_HP, boss.hp + 1.0F);
            }
        } else {
            boss.isShielded = false;
            boss.summonedMinions.clear();
            level.playSound(null, boss.x, boss.y, boss.z,
                    SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.3F, 0.8F);
            startLoopLightning(level, boss, target);
        }
    }

    private static void tickFangs(ServerLevel level, MagusEvokerState boss) {
        Iterator<MagusEvokerState.FangInstance> it = boss.fangs.iterator();
        while (it.hasNext()) {
            MagusEvokerState.FangInstance fang = it.next();
            fang.ageTicks++;
            if (!fang.damaged && fang.ageTicks >= 8) {
                fang.damaged = true;
                for (ServerPlayer p : level.players()) {
                    if (!isBossTarget(p)) continue;
                    double dx = p.getX() - fang.x;
                    double dz = p.getZ() - fang.z;
                    double dy = Math.abs(p.getY() - fang.y);
                    if (dx * dx + dz * dz <= 1.1D * 1.1D && dy <= 2.2D) {
                        MagusPiercingDamage.applyFixedDamage(p, 6.0F, level);
                    }
                }
            }
            if (fang.ageTicks >= fang.maxAgeTicks) {
                it.remove();
            }
        }
    }

    private static void tickProjectiles(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        Iterator<MagusEvokerState.ProjectileInstance> it = boss.projectiles.iterator();
        while (it.hasNext()) {
            MagusEvokerState.ProjectileInstance proj = it.next();
            if (!proj.frozen) {
                proj.ageTicks++;
            }
            if (proj.kind == MagusEvokerState.ProjectileKind.ARROW && !proj.frozen && boss.phase == MagusEvokerState.AttackPhase.F3_SPEC_CLOSE_WALL) {
                proj.vy -= 0.021D;
            }

            // 追尾爆炎
            if (proj.kind == MagusEvokerState.ProjectileKind.HOMING_FLAME && target != null) {
                Vec3 dir = new Vec3(target.getX() - proj.x, (target.getY() + 1.0D) - proj.y, target.getZ() - proj.z)
                        .normalize().scale(0.32D);
                proj.vx = dir.x;
                proj.vy = dir.y;
                proj.vz = dir.z;
            }

            proj.x += proj.vx;
            proj.y += proj.vy;
            proj.z += proj.vz;

            if (proj.kind == MagusEvokerState.ProjectileKind.BEAM
                    || proj.kind == MagusEvokerState.ProjectileKind.FIRE_BEAM
                    || proj.kind == MagusEvokerState.ProjectileKind.BLACK_BEAM) {
                if (proj.ageTicks >= proj.maxAgeTicks) {
                    it.remove();
                }
                continue;
            }

            boolean hitPlayer = false;
            double hitR = proj.kind == MagusEvokerState.ProjectileKind.BIG_AXE ? 1.35D
                    : (proj.kind == MagusEvokerState.ProjectileKind.METEOR ? 2.2D : 1.0D);

            if (proj.vx != 0.0D || proj.vy != 0.0D || proj.vz != 0.0D) {
                for (ServerPlayer p : level.players()) {
                    if (!isBossTarget(p)) continue;
                    double dx = p.getX() - proj.x;
                    double dy = (p.getY() + 1.0D) - proj.y;
                    double dz = p.getZ() - proj.z;
                    if (dx * dx + dy * dy + dz * dz <= hitR * hitR) {
                        hitPlayer = true;
                        break;
                    }
                }
            }

            boolean hitBlock = (proj.vx != 0.0D || proj.vy != 0.0D || proj.vz != 0.0D)
                    && !level.getBlockState(BlockPos.containing(proj.x, proj.y, proj.z))
                    .getCollisionShape(level, BlockPos.containing(proj.x, proj.y, proj.z)).isEmpty();

            if (hitPlayer || hitBlock) {
                onProjectileImpact(level, proj);
                it.remove();
                continue;
            }

            if (proj.ageTicks >= proj.maxAgeTicks) {
                it.remove();
            }
        }
    }

    private static void onProjectileImpact(ServerLevel level, MagusEvokerState.ProjectileInstance proj) {
        switch (proj.kind) {
            case AXE -> damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 1.6D, 8.0F, false);
            case BIG_AXE -> {
                level.sendParticles(ParticleTypes.EXPLOSION, proj.x, proj.y, proj.z, 3, 0.3D, 0.3D, 0.3D, 0.0D);
                level.playSound(null, proj.x, proj.y, proj.z,
                        SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, 0.7F);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.2D, 16.0F, false);
            }
            case FIREBALL, HOMING_FLAME -> {
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, proj.x, proj.y, proj.z, 1, 0, 0, 0, 0);
                level.playSound(null, proj.x, proj.y, proj.z,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.3F, 1.0F);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.6D, 10.0F, true);
            }
            case WITHER_SKULL -> {
                level.sendParticles(ParticleTypes.SMOKE, proj.x, proj.y, proj.z, 6, 0.2D, 0.2D, 0.2D, 0.02D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 1.5D, 3.0F, false);
            }
            case BLACK_X_SLASH -> {
                level.sendParticles(ParticleTypes.SQUID_INK, proj.x, proj.y, proj.z, 8, 0.3D, 0.3D, 0.3D, 0.05D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.2D, 10.0F, false);
            }
            case BLACK_WAVE -> {
                level.sendParticles(ParticleTypes.SQUID_INK, proj.x, proj.y, proj.z, 10, 0.5D, 0.5D, 0.5D, 0.08D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.8D, 12.0F, false);
            }
            case STAR_ORB -> {
                level.sendParticles(ParticleTypes.END_ROD, proj.x, proj.y, proj.z, 6, 0.2D, 0.2D, 0.2D, 0.05D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 1.8D, 7.0F, false);
            }
            case THROWN_SWORD -> {
                level.sendParticles(ParticleTypes.CRIT, proj.x, proj.y, proj.z, 10, 0.3D, 0.3D, 0.3D, 0.1D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.2D, 12.0F, false);
            }
            case METEOR_SHARD -> {
                level.sendParticles(ParticleTypes.FLAME, proj.x, proj.y, proj.z, 8, 0.3D, 0.3D, 0.3D, 0.05D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 2.0D, 8.0F, true);
            }
            case BOOK_LASER -> {
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, proj.x, proj.y, proj.z, 4, 0.2D, 0.2D, 0.2D, 0.02D);
                damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 1.5D, 5.0F, false);
            }
            case ARROW -> damageNearbyPlayers(level, proj.x, proj.y - 1.0D, proj.z, 1.2D, 4.0F, false);
            case METEOR -> {
                // 辺り一帯を通常の爆発で粉々にする
                level.explode(null, proj.x, proj.y, proj.z, 5.5F, Level.ExplosionInteraction.BLOCK);
                damageNearbyPlayers(level, proj.x, proj.y, proj.z, 5.5D, 14.0F, true);
            }
            default -> {}
        }
    }

    private static void damageNearbyPlayers(ServerLevel level, double x, double y, double z,
                                            double radius, float damage, boolean ignite) {
        double rSq = radius * radius;
        for (ServerPlayer p : level.players()) {
            if (!isBossTarget(p)) continue;
            if (p.distanceToSqr(x, y, z) <= rSq) {
                if (ignite) p.setSecondsOnFire(4);
                MagusPiercingDamage.applyFixedDamage(p, damage, level);
            }
        }
    }

    private static void tickObsidianSpikes(MagusEvokerState boss) {
        boss.obsidianSpikes.removeIf(s -> ++s.ageTicks >= s.maxAgeTicks);
    }

    private static void tickAfterimages(MagusEvokerState boss) {
        boss.afterimages.removeIf(a -> ++a.ageTicks >= a.maxAgeTicks);
    }

    private static void tickDashTrails(MagusEvokerState boss) {
        boss.dashTrails.removeIf(t -> ++t.ageTicks >= t.maxAgeTicks);
    }

    private static void tickSlashLines(ServerLevel level, MagusEvokerState boss) {
        Iterator<MagusEvokerState.DelayedSlashLine> it = boss.slashLines.iterator();
        while (it.hasNext()) {
            MagusEvokerState.DelayedSlashLine line = it.next();
            line.ageTicks++;
            if (line.ageTicks >= line.triggerTicks) {
                // ライン上で遅延炸裂
                for (int i = 0; i <= 4; i++) {
                    double t = i / 4.0D;
                    double lx = Mth.lerp(t, line.x1, line.x2);
                    double ly = Mth.lerp(t, line.y1, line.y2);
                    double lz = Mth.lerp(t, line.z1, line.z2);
                    level.sendParticles(ParticleTypes.EXPLOSION, lx, ly, lz, 1, 0, 0, 0, 0);
                    damageNearbyPlayers(level, lx, ly - 0.8D, lz, 2.0D, 8.0F, false);
                }
                level.playSound(null, line.x2, line.y2, line.z2,
                        SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0F, 1.4F);
                it.remove();
            }
        }
    }

    private static void tickTempBlocks(ServerLevel level, MagusEvokerState boss) {
        long now = level.getGameTime();
        Iterator<MagusEvokerState.TempBlockEntry> it = boss.tempBlocks.iterator();
        while (it.hasNext()) {
            MagusEvokerState.TempBlockEntry e = it.next();
            if (now >= e.expireGameTime) {
                if (level.getBlockState(e.pos).is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
                    level.removeBlock(e.pos, false);
                }
                it.remove();
            }
        }
    }

    private static void tickFlameWall(ServerLevel level, MagusEvokerState boss) {
        MagusEvokerState.FlameWallInstance fw = boss.flameWall;
        if (fw == null) return;
        fw.ageTicks++;
        fw.x += fw.dirX;
        fw.z += fw.dirZ;

        if (fw.ageTicks % 4 == 0) {
            for (ServerPlayer p : level.players()) {
                if (!isBossTarget(p)) continue;
                if (p.distanceToSqr(fw.x, fw.y, fw.z) <= 3.2D * 3.2D) {
                    p.setSecondsOnFire(4);
                    MagusPiercingDamage.applyFixedDamage(p, 7.0F, level);
                }
            }
        }
        if (fw.ageTicks >= fw.maxAgeTicks) {
            boss.flameWall = null;
        }
    }

    private static void tickBlackHole(ServerLevel level, MagusEvokerState boss) {
        MagusEvokerState.BlackHoleInstance bh = boss.blackHole;
        if (bh == null) return;

        bh.remainingTicks--;
        if (bh.remainingTicks <= 0) {
            boss.blackHole = null;
            return;
        }

        for (ServerPlayer p : level.players()) {
            if (!isBossTarget(p)) continue;
            Vec3 toCenter = new Vec3(bh.x - p.getX(), bh.y - (p.getY() + 0.5D), bh.z - p.getZ());
            double dist = toCenter.length();
            if (dist > 0.4D && dist <= 24.0D) {
                Vec3 pull = toCenter.normalize().scale(0.072D);
                p.push(pull.x, Math.max(-0.02D, pull.y * 0.35D), pull.z);
                p.hurtMarked = true;
            }
        }

        if (bh.remainingTicks % 2 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, bh.x, bh.y, bh.z, 6, 1.5D, 1.5D, 1.5D, 0.5D);
        }
    }

    public static Vec3 getBackMagicCirclePos(MagusEvokerState boss, int index) {
        double bossYawRad = Math.toRadians(boss.yaw);
        int row = index / 10;
        int col = index % 10;
        double angle = Math.toRadians((col - 4.5D) * 20.0D);
        double radius = 2.0D + row * 1.1D;
        double rightX = Math.cos(bossYawRad);
        double rightZ = Math.sin(bossYawRad);
        double backX = Math.sin(bossYawRad);
        double backZ = -Math.cos(bossYawRad);

        double ox = Math.sin(angle) * radius;
        double oy = 1.6D + Math.cos(angle) * radius * 0.65D + row * 0.6D;
        return new Vec3(
                boss.x + backX * 1.4D + rightX * ox,
                boss.y + oy,
                boss.z + backZ * 1.4D + rightZ * ox
        );
    }

    private static void executeRainbowLightning(ServerLevel level, MagusEvokerState boss) {
        double sx = boss.strikeX;
        double sy = boss.strikeY;
        double sz = boss.strikeZ;

        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.DIMENSION.with(level::dimension),
                new MagusLightningPacket(sx, sy, sz)
        );

        level.playSound(null, sx, sy, sz,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2.0F, 1.1F);
        level.playSound(null, sx, sy, sz,
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.5F, 1.2F);

        damageNearbyPlayers(level, sx, sy, sz, MagusEvokerState.LIGHTNING_RADIUS, 10.0F, false);
    }

    public static void forceCommitSnapshotHpZero(MagusEvokerState boss) {
        boss.hp = 0.0F;
        SNAPSHOTS.put(boss.id, boss.createSnapshot());
    }

    public static void handlePlayerAttack(ServerPlayer player, UUID bossId) {
        MagusEvokerState boss = ACTIVE_BOSSES.get(bossId);
        if (boss == null) boss = MIRROR_BOSSES.get(bossId);
        if (boss == null) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        if (!boss.dimension.equals(level.dimension())) return;

        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(6.5D));
        AABB box = boss.getBoundingBox().inflate(0.35D);
        if (box.clip(eye, end).isEmpty() && eye.distanceToSqr(boss.x, boss.y + 1.0D, boss.z) > 4.0D) {
            return;
        }

        // 無敵だけど「無敵」って表示しない撃破演出中
        if (boss.isSilentInvuln) {
            return;
        }

        // 最終形態バリア崩壊後の攻撃で撃破シーケンス開始
        if (boss.barrierBroken) {
            MagusEvokerForm4Handler.triggerFinalDefeat(level, boss);
            syncDimension(level);
            return;
        }

        if (boss.isShielded || boss.isInfiniteBarrier) {
            level.playSound(null, boss.x, boss.y + 1.0D, boss.z,
                    SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0F, 1.2F);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT,
                    boss.x, boss.y + 1.2D, boss.z, 8, 0.4D, 0.5D, 0.4D, 0.1D);
            return;
        }

        if (boss.invulnerableTicks > 0) {
            return;
        }

        float damage = MagusEvokerState.MAX_DAMAGE_PER_HIT;
        if (boss.virtualShieldHp > 0.0F) {
            boss.virtualShieldHp = Math.max(0.0F, boss.virtualShieldHp - damage);
            level.playSound(null, boss.x, boss.y, boss.z,
                    SoundEvents.ANVIL_PLACE, SoundSource.HOSTILE, 0.8F, 1.5F);
        } else {
            boss.hp = Math.max(0.0F, boss.hp - damage);
            level.playSound(null, boss.x, boss.y, boss.z,
                    SoundEvents.EVOKER_HURT, SoundSource.HOSTILE, 1.0F, 1.0F);
        }

        boss.invulnerableTicks = MagusEvokerState.HIT_COOLDOWN_TICKS;
        SNAPSHOTS.put(boss.id, boss.createSnapshot());

        level.sendParticles(ParticleTypes.CRIT,
                boss.x, boss.y + 1.2D, boss.z,
                8, 0.3D, 0.4D, 0.3D, 0.1D);

        syncDimension(level);
    }

    private static void onBossDefeated(ServerLevel level, MagusEvokerState boss) {
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.EVOKER_DEATH, SoundSource.HOSTILE, 1.5F, 0.85F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                boss.x, boss.y + 1.0D, boss.z,
                40, 0.5D, 0.8D, 0.5D, 0.25D);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.literal("§d" + boss.getCurrentTitle() + " §fを撃破した！"));
        }
    }

    private static void playCastSound(ServerLevel level, MagusEvokerState boss) {
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.5F, 0.9F);
    }

    /** ボスの敵として扱うプレイヤーか。クリエイティブとスペクテイターは敵扱いしない。 */
    static boolean isBossTarget(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    private static ServerPlayer findNearestTarget(ServerLevel level, MagusEvokerState boss) {
        ServerPlayer nearest = null;
        double bestDistSq = TARGET_RANGE * TARGET_RANGE;
        for (ServerPlayer player : level.players()) {
            if (!isBossTarget(player)) continue;
            double d = player.distanceToSqr(boss.x, boss.y, boss.z);
            if (d < bestDistSq) {
                bestDistSq = d;
                nearest = player;
            }
        }
        return nearest;
    }

    private static double findGroundY(ServerLevel level, double x, double currentY, double z) {
        BlockPos pos = BlockPos.containing(x, currentY + 1.5D, z);
        for (int dy = 0; dy <= 6; dy++) {
            BlockPos check = pos.below(dy);
            if (!level.getBlockState(check).getCollisionShape(level, check).isEmpty()) {
                return check.getY() + 1.0D;
            }
        }
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        if (Math.abs(surfaceY - currentY) <= 8.0D) {
            return surfaceY;
        }
        return currentY;
    }

    private static float rotlerp(float angle, float target, float maxIncrease) {
        float f = Mth.wrapDegrees(target - angle);
        if (f > maxIncrease) f = maxIncrease;
        if (f < -maxIncrease) f = -maxIncrease;
        return angle + f;
    }

    public static void syncDimension(ServerLevel level) {
        syncDimension(level, List.of());
    }

    public static void syncDimension(ServerLevel level, Collection<UUID> removedIds) {
        ResourceKey<Level> dim = level.dimension();
        List<MagusSyncPacket.Entry> entries = new ArrayList<>();
        for (MagusEvokerState boss : ACTIVE_BOSSES.values()) {
            if (!boss.dimension.equals(dim)) continue;

            List<MagusSyncPacket.FangEntry> fangEntries = new ArrayList<>(boss.fangs.size());
            for (MagusEvokerState.FangInstance f : boss.fangs) {
                fangEntries.add(new MagusSyncPacket.FangEntry(f.x, f.y, f.z, f.ageTicks));
            }

            List<MagusSyncPacket.TelegraphEntry> teleEntries = new ArrayList<>(boss.beamTelegraphs.size());
            for (MagusEvokerState.BeamTelegraph t : boss.beamTelegraphs) {
                teleEntries.add(new MagusSyncPacket.TelegraphEntry(
                        t.startX, t.startY, t.startZ, t.targetX, t.targetY, t.targetZ,
                        t.fireAttributed, t.ageTicks, t.triggerTicks));
            }

            List<MagusSyncPacket.ProjectileEntry> projEntries = new ArrayList<>(boss.projectiles.size());
            for (MagusEvokerState.ProjectileInstance p : boss.projectiles) {
                projEntries.add(new MagusSyncPacket.ProjectileEntry(
                        p.kind, p.x, p.y, p.z, p.startX, p.startY, p.startZ,
                        p.vx, p.vy, p.vz, p.ageTicks));
            }

            List<MagusSyncPacket.SpikeEntry> spikeEntries = new ArrayList<>(boss.obsidianSpikes.size());
            for (MagusEvokerState.ObsidianSpikeInstance s : boss.obsidianSpikes) {
                spikeEntries.add(new MagusSyncPacket.SpikeEntry(s.x, s.y, s.z, s.ageTicks));
            }

            List<MagusSyncPacket.AfterimageEntry> afterEntries = new ArrayList<>(boss.afterimages.size());
            for (MagusEvokerState.AfterimageInstance a : boss.afterimages) {
                afterEntries.add(new MagusSyncPacket.AfterimageEntry(
                        a.x, a.y, a.z, a.yaw, a.ageTicks, a.maxAgeTicks, a.isIllusion));
            }

            List<MagusSyncPacket.SlashLineEntry> lineEntries = new ArrayList<>(boss.slashLines.size());
            for (MagusEvokerState.DelayedSlashLine l : boss.slashLines) {
                lineEntries.add(new MagusSyncPacket.SlashLineEntry(
                        l.x1, l.y1, l.z1, l.x2, l.y2, l.z2, l.ageTicks, l.triggerTicks));
            }

            List<MagusSyncPacket.DashTrailEntry> trailEntries = new ArrayList<>(boss.dashTrails.size());
            for (MagusEvokerState.DashTrailInstance tr : boss.dashTrails) {
                trailEntries.add(new MagusSyncPacket.DashTrailEntry(
                        tr.x1, tr.y1, tr.z1, tr.x2, tr.y2, tr.z2, tr.ageTicks, tr.maxAgeTicks));
            }

            MagusSyncPacket.BlackHoleEntry bhEntry = boss.blackHole != null
                    ? new MagusSyncPacket.BlackHoleEntry(boss.blackHole.x, boss.blackHole.y, boss.blackHole.z,
                            boss.blackHole.remainingTicks, boss.blackHole.maxTicks)
                    : null;

            MagusSyncPacket.FlameWallEntry fwEntry = boss.flameWall != null
                    ? new MagusSyncPacket.FlameWallEntry(boss.flameWall.x, boss.flameWall.y, boss.flameWall.z,
                            boss.flameWall.dirX, boss.flameWall.dirZ, boss.flameWall.ageTicks)
                    : null;

            MagusSyncPacket.ClosingBeamEntry cbEntry = boss.closingBeamSet != null
                    ? new MagusSyncPacket.ClosingBeamEntry(boss.closingBeamSet.centerX, boss.closingBeamSet.centerY,
                            boss.closingBeamSet.centerZ, boss.closingBeamSet.currentRadius, boss.closingBeamSet.ageTicks)
                    : null;

            entries.add(new MagusSyncPacket.Entry(
                    boss.id, boss.form, boss.x, boss.y, boss.z, boss.yaw, boss.headYaw,
                    boss.hp, MagusEvokerState.MAX_HP, boss.virtualShieldHp, boss.invulnerableTicks, boss.tickCount,
                    boss.isCasting, boss.castTicks, boss.castMaxTicks,
                    boss.showStrikeWarning, boss.strikeX, boss.strikeY, boss.strikeZ, boss.strikeLocked,
                    boss.hasRightHandAxe, boss.hasGiantAxe, boss.giantAxeSwingProgress,
                    boss.isShielded, boss.isRedGlowing,
                    boss.showBackMagicCircles, boss.visibleCircleCount,
                    boss.showSkyMagicCircle, boss.skyCircleX, boss.skyCircleY, boss.skyCircleZ,
                    boss.showFrontMagicCircle,
                    boss.showGiantBook, boss.bookOpenAmount, boss.bookX, boss.bookY, boss.bookZ,
                    boss.bookYaw, boss.bookPitch, boss.isTimeStopped,
                    boss.isBlackShield, boss.circle4Mask, boss.circle4SpinAngle, boss.circle4ConvergeProgress,
                    boss.showGiantLaser, boss.laserChargeProgress,
                    boss.hasDualSwords, boss.hasRedAxe, boss.hasBow, boss.forceThirdPerson,
                    boss.isBwShield, boss.isInfiniteBarrier, boss.hasRightSwordLeftBook, boss.forceOverheadCamera,
                    fangEntries, teleEntries, projEntries, spikeEntries, afterEntries, lineEntries, trailEntries, bhEntry, fwEntry, cbEntry
            ));
        }
        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.DIMENSION.with(level::dimension),
                new MagusSyncPacket(dim.location().toString(), entries, new ArrayList<>(removedIds))
        );
    }

    /** JMXのヘルスチェック用。 */
    public static int getActiveBossCount() {
        return ACTIVE_BOSSES.size();
    }

    /** JMXの writeBackup 操作から呼ばれる。 */
    public static void writeExternalBackup() {
        MagusEvokerState boss = ACTIVE_BOSSES.values().stream().findFirst().orElse(null);
        if (boss != null) {
            ApostasiaExternalStore.writeBackup(boss);
        }
    }

    /** フィールドだけ消された個体を、外部JSONの状態から作り直して登録し直す。 */
    private static void rebuildFromExternalJson() {
        try {
            String json = ApostasiaExternalStore.getStateJson();
            if (json == null) return;
            MagusEvokerState fresh = ApostasiaStateCodec.fromJson(json);
            if (fresh == null || fresh.id == null || fresh.dimension == null) return;
            ACTIVE_BOSSES.put(fresh.id, fresh);
            MIRROR_BOSSES.put(fresh.id, fresh);
            CANONICAL_BOSSES.put(fresh.id, fresh);
            SNAPSHOTS.put(fresh.id, fresh.createSnapshot());
            ApostasiaExternalStore.log("boss instance rebuilt from external json: " + fresh.id);
        } catch (Throwable ignored) {
        }
    }

    /** 外部バックアップから狀態を復元する（JAR側のクラスからも呼ばれる）。 */
    public static void restoreFromExternal(String json) {
        MagusEvokerState boss = ApostasiaStateCodec.fromJson(json);
        UUID id = boss.id;
        LEGITIMATELY_REMOVED.remove(id);
        ACTIVE_BOSSES.put(id, boss);
        MIRROR_BOSSES.put(id, boss);
        SNAPSHOTS.put(id, boss.createSnapshot());
        CANONICAL_BOSSES.put(id, boss);
        ApostasiaExternalStore.log("state restored: " + id);
    }
}
