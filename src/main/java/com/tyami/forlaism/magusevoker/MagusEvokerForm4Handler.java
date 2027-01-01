package com.tyami.forlaism.magusevoker;

import com.tyami.forlaism.network.FactotumPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.Random;

/**
 * 「-何者にも成れなかった者- アポスタシア」（最終形態：HP 5%以下）の演出・耐久戦・撃破消滅。
 */
public final class MagusEvokerForm4Handler {

    private static final Random RNG = new Random();

    private static final String[] INTRO_DIALOGS = {
            "§f§l[アポスタシア] §7そうだったな..",
            "§f§l[アポスタシア] §7我は..いや僕は..",
            "§f§l[アポスタシア] §7何者にも成れなかった...",
            "§f§l[アポスタシア] §7ただただ\"奴\"に抗いたくて...",
            "§f§l[アポスタシア] §7運命って物が嫌いで..",
            "§f§l[アポスタシア] §7ただ...",
            "§f§l[アポスタシア] §7それだけだった...",
            "§f§l[アポスタシア] §7嗚呼..§f§kA§8§kB§f§kC§r§7...僕の望みは...届かなかったよ...",
            "§f§l[アポスタシア] §7君が\"プレイヤー\"なんだろう？",
            "§f§l[アポスタシア] §7だからさ...もう終わりにしよう...",
            "§f§l[アポスタシア] §f頼んだぞ、小童。"
    };

    private static final String[] DEFEAT_DIALOGS = {
            "§f§l[アポスタシア] §7.....",
            "§f§l[アポスタシア] §f君の..勝ちだ....",
            "§f§l[アポスタシア] §f思っていたより良かったよ...",
            "§f§l[アポスタシア] §fありがとう、小童。"
    };

    private MagusEvokerForm4Handler() {}

    public static void startTransition(ServerLevel level, MagusEvokerState boss) {
        boss.form = 4;
        boss.isShielded = true;
        boss.isBwShield = true;
        boss.isBlackShield = false;
        boss.isRedGlowing = false;
        boss.isInfiniteBarrier = false;
        boss.barrierBroken = false;
        boss.isSilentInvuln = false;
        boss.hasRightHandAxe = false;
        boss.hasGiantAxe = false;
        boss.hasDualSwords = false;
        boss.hasRedAxe = false;
        boss.hasBow = false;
        boss.hasRightSwordLeftBook = false;
        boss.showGiantBook = false;
        boss.showSkyMagicCircle = false;
        boss.showFrontMagicCircle = false;
        boss.showBackMagicCircles = false;
        boss.showStrikeWarning = false;
        boss.showGiantLaser = false;
        boss.circle4Mask = 0;
        boss.isTimeStopped = false;
        boss.forceThirdPerson = false;
        boss.forceOverheadCamera = false;
        boss.blackHole = null;
        boss.flameWall = null;
        boss.closingBeamSet = null;
        boss.fangs.clear();
        boss.beamTelegraphs.clear();
        boss.projectiles.clear();
        boss.obsidianSpikes.clear();
        boss.summonedMinions.clear();
        boss.virtualShieldHp = 0.0F;

        boss.phase = MagusEvokerState.AttackPhase.F4_TRANSITION_DIALOG;
        boss.phaseTicks = 0;
        boss.dialogIndex = 0;
        boss.enduranceStep = 0;
        boss.enduranceTicks = 0;

        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.8F, 0.7F);
    }

    public static void triggerFinalDefeat(ServerLevel level, MagusEvokerState boss) {
        boss.phase = MagusEvokerState.AttackPhase.F4_ENDING_DEFEAT;
        boss.phaseTicks = 0;
        boss.dialogIndex = 0;
        boss.isSilentInvuln = true;
        boss.isShielded = false;
        boss.isCasting = false;
        boss.forceThirdPerson = false;
        boss.forceOverheadCamera = false;
        boss.projectiles.clear();
        boss.beamTelegraphs.clear();
    }

    public static boolean tickForm4Phase(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        switch (boss.phase) {
            case F4_TRANSITION_DIALOG -> {
                if (boss.hp > 1.0F) {
                    boss.hp = Math.max(1.0F, boss.hp - 0.05F);
                }
                if (boss.phaseTicks % 24 == 1 && boss.dialogIndex < INTRO_DIALOGS.length) {
                    broadcast(level, INTRO_DIALOGS[boss.dialogIndex++]);
                }
                if (boss.phaseTicks >= 275 && boss.dialogIndex >= INTRO_DIALOGS.length) {
                    boss.hp = 1.0F;
                    boss.isShielded = false;
                    boss.isBwShield = false;
                    boss.isInfiniteBarrier = true;
                    boss.isRedGlowing = true;
                    boss.hasRightSwordLeftBook = true;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.8F, 0.7F);
                    level.sendParticles(ParticleTypes.END_ROD, boss.x, boss.y + 1.2D, boss.z,
                            35, 0.8D, 0.8D, 0.8D, 0.18D);
                    boss.phase = MagusEvokerState.AttackPhase.F4_ENDURANCE_MAIN;
                    boss.phaseTicks = 0;
                    boss.enduranceStep = 0;
                    boss.enduranceTicks = 0;
                }
                return true;
            }

            case F4_ENDURANCE_MAIN -> {
                tickEnduranceSequence(level, boss, target);
                return true;
            }

            case F4_BARRIER_BROKEN -> {
                // バリア崩壊後、殴られなければ再ループへ
                if (boss.phaseTicks >= 60) {
                    boss.phase = MagusEvokerState.AttackPhase.F4_ENDURANCE_MAIN;
                    boss.phaseTicks = 0;
                    boss.enduranceStep = 0;
                    boss.enduranceTicks = 0;
                }
                return true;
            }

            case F4_ENDING_DEFEAT -> {
                if (boss.phaseTicks % 28 == 1 && boss.dialogIndex < DEFEAT_DIALOGS.length) {
                    broadcast(level, DEFEAT_DIALOGS[boss.dialogIndex++]);
                }
                if (boss.phaseTicks >= 120) {
                    level.sendParticles(ParticleTypes.END_ROD, boss.x, boss.y + 1.0D, boss.z,
                            80, 0.6D, 1.0D, 0.6D, 0.12D);
                    level.sendParticles(ParticleTypes.SOUL, boss.x, boss.y + 1.0D, boss.z,
                            40, 0.5D, 0.8D, 0.5D, 0.08D);
                    boss.hp = 0.0F;
                    MagusEvokerManager.forceCommitSnapshotHpZero(boss);
                }
                return true;
            }

            default -> {
                return false;
            }
        }
    }

    private static void tickEnduranceSequence(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        boss.enduranceTicks++;
        int t = boss.enduranceTicks;

        switch (boss.enduranceStep) {
            case 0 -> { // 0.3秒チャージ→X斬撃
                if (t >= 6) {
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.3D, 50);
                    nextStep(boss);
                }
            }
            case 1 -> { // 背後13ブロックにTP
                if (target != null) teleportBehind(level, boss, target, 13.0D);
                nextStep(boss);
            }
            case 2 -> { // 0.8秒チャージ→X斬撃3連発
                if (t == 16 || t == 22 || t == 28) {
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.35D, 50);
                }
                if (t >= 32) nextStep(boss);
            }
            case 3 -> { // プレイヤー中心に半径7の高速円運動(9秒=180t)
                if (target != null) {
                    boss.circleAngle += 0.35D;
                    double nx = target.getX() + Math.cos(boss.circleAngle) * 7.0D;
                    double nz = target.getZ() + Math.sin(boss.circleAngle) * 7.0D;
                    double ny = findGroundY(level, nx, target.getY(), nz);
                    if (t % 2 == 0) {
                        boss.dashTrails.add(new MagusEvokerState.DashTrailInstance(
                                boss.x, boss.y + 1.0D, boss.z, nx, ny + 1.0D, nz));
                        boss.afterimages.add(new MagusEvokerState.AfterimageInstance(
                                boss.x, boss.y, boss.z, boss.yaw, 5, false));
                    }
                    boss.x = nx;
                    boss.y = ny;
                    boss.z = nz;
                }
                if (t >= 180) nextStep(boss);
            }
            case 4 -> { // 背後TP→黒斬撃＋直線黒雷8発(0.1s間隔)
                if (t == 1 && target != null) {
                    teleportBehind(level, boss, target, 3.0D);
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_WAVE, 1.2D, 45);
                    boss.savedTargetX = target.getX() - boss.x;
                    boss.savedTargetZ = target.getZ() - boss.z;
                }
                if (t % 2 == 0 && t <= 16) {
                    int idx = t / 2;
                    double len = Math.max(0.1D, Math.hypot(boss.savedTargetX, boss.savedTargetZ));
                    double lx = boss.x + (boss.savedTargetX / len) * (idx * 2.2D);
                    double lz = boss.z + (boss.savedTargetZ / len) * (idx * 2.2D);
                    dropLightning(level, lx, boss.y, lz, true);
                }
                if (t >= 20) nextStep(boss);
            }
            case 5 -> { // 視線先8ブロックにTP
                if (target != null) {
                    Vec3 p8 = findSafeLookPos(level, target, 8.0D);
                    moveWithTrail(boss, p8.x, p8.y, p8.z);
                }
                nextStep(boss);
            }
            case 6 -> { // 巨大黒斬撃波3連射＋1秒詠唱
                if (t == 1) {
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                boss.castTicks = t;
                if (t == 2 || t == 8 || t == 14) {
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_WAVE, 1.25D, 50);
                }
                if (t >= 20) {
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 7 -> { // 半径13マスにランダム15発七色雷
                if (t <= 15 && target != null) {
                    double ang = RNG.nextDouble() * Math.PI * 2.0D;
                    double r = RNG.nextDouble() * 13.0D;
                    dropLightning(level, target.getX() + Math.cos(ang) * r, target.getY(),
                            target.getZ() + Math.sin(ang) * r, false);
                }
                if (t >= 18) nextStep(boss);
            }
            case 8 -> { // 突進攻撃(吹っ飛ばし＋上少し、ダメ低め)
                if (target != null) {
                    moveWithTrail(boss, target.getX(), target.getY(), target.getZ());
                    Vec3 push = new Vec3(target.getX() - boss.x, 0, target.getZ() - boss.z);
                    if (push.lengthSqr() < 0.01D) push = new Vec3(0, 0, 1);
                    push = push.normalize();
                    target.setDeltaMovement(push.x * 1.4D, 0.45D, push.z * 1.4D);
                    target.hurtMarked = true;
                    MagusPiercingDamage.applyFixedDamage(target, 4.0F, level);
                }
                nextStep(boss);
            }
            case 9 -> { // バックステップ黒斬撃＋幻影が背後9mから黒斬撃
                if (target != null) {
                    double dx = boss.x - target.getX();
                    double dz = boss.z - target.getZ();
                    double len = Math.max(0.1D, Math.hypot(dx, dz));
                    moveWithTrail(boss, boss.x + (dx / len) * 5.0D, boss.y, boss.z + (dz / len) * 5.0D);
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_WAVE, 1.2D, 45);

                    double rad = Math.toRadians(target.getYRot());
                    double ix = target.getX() + Math.sin(rad) * 9.0D;
                    double iz = target.getZ() - Math.cos(rad) * 9.0D;
                    boss.afterimages.add(new MagusEvokerState.AfterimageInstance(ix, target.getY(), iz, boss.yaw, 25, true));
                    Vec3 dir = new Vec3(target.getX() - ix, 0, target.getZ() - iz).normalize().scale(1.2D);
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.BLACK_WAVE, ix, target.getY() + 1.1D, iz,
                            dir.x, 0, dir.z, 45));
                }
                nextStep(boss);
            }
            case 10 -> { // バックステップ1秒詠唱
                if (t == 1) {
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                boss.castTicks = t;
                if (t >= 20) {
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 11 -> { // 背後4mに壁の形で黒き雷*10
                if (target != null) {
                    double rad = Math.toRadians(target.getYRot());
                    double bx = target.getX() + Math.sin(rad) * 4.0D;
                    double bz = target.getZ() - Math.cos(rad) * 4.0D;
                    double rx = Math.cos(rad);
                    double rz = Math.sin(rad);
                    for (int i = 0; i < 10; i++) {
                        double off = (i - 4.5D) * 1.1D;
                        dropLightning(level, bx + rx * off, target.getY(), bz + rz * off, true);
                    }
                }
                nextStep(boss);
            }
            case 12 -> { // X斬撃
                fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.1D, 60);
                nextStep(boss);
            }
            case 13 -> { // (カメラ三人称)背後にTP→プレイヤーをX斬撃にぶつけ→もう一回取りに行ってジャンプ叩きつけ
                boss.forceThirdPerson = true;
                if (t == 1 && target != null) {
                    teleportBehind(level, boss, target, 1.6D);
                    target.setDeltaMovement(0, 0.25D, 0);
                    target.hurtMarked = true;
                    MagusPiercingDamage.applyFixedDamage(target, 6.0F, level);
                } else if (t == 14 && target != null) {
                    moveWithTrail(boss, target.getX(), target.getY() + 6.0D, target.getZ());
                    target.teleportTo(boss.x, boss.y - 0.5D, boss.z);
                } else if (t == 24 && target != null) {
                    double gy = findGroundY(level, boss.x, boss.y, boss.z);
                    moveWithTrail(boss, boss.x, gy, boss.z);
                    target.teleportTo(boss.x, gy, boss.z);
                    MagusPiercingDamage.applyFixedDamage(target, 10.0F, level);
                    level.playSound(null, boss.x, gy, boss.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.5F, 0.7F);
                }
                if (t >= 32) {
                    boss.forceThirdPerson = false;
                    nextStep(boss);
                }
            }
            case 14 -> { // ジャンプして上空から黒斬撃5連撃
                if (t == 1) moveWithTrail(boss, boss.x, boss.y + 8.0D, boss.z);
                if (t % 4 == 0 && t <= 20) {
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.35D, 50);
                }
                if (t >= 22) nextStep(boss);
            }
            case 15 -> { // 落下しながら詠唱1秒
                boss.isCasting = true;
                boss.castMaxTicks = 20;
                boss.castTicks = t;
                double gy = findGroundY(level, boss.x, boss.y, boss.z);
                boss.y = Math.max(gy, boss.y - 0.4D);
                if (t >= 20) {
                    boss.y = gy;
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 16 -> { // バックステップ黒連射レーザー*10
                if (t % 2 == 1 && t <= 20 && target != null) {
                    boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                            boss.x, boss.y + 1.4D, boss.z,
                            target.getX(), target.getY() + 0.2D, target.getZ(), false, true, 10));
                }
                if (t >= 25) nextStep(boss);
            }
            case 17 -> { // 2秒詠唱
                boss.isCasting = true;
                boss.castMaxTicks = 40;
                boss.castTicks = t;
                if (t >= 40) {
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 18 -> { // 半径50mの円形に12本の黒曜石柱を召喚
                boss.pillarCoords.clear();
                double cx = target != null ? target.getX() : boss.x;
                double cz = target != null ? target.getZ() : boss.z;
                long expire = level.getGameTime() + 600L;
                for (int i = 0; i < 12; i++) {
                    double ang = i * (2.0D * Math.PI / 12.0D);
                    double px = cx + Math.cos(ang) * 50.0D;
                    double pz = cz + Math.sin(ang) * 50.0D;
                    double py = findGroundY(level, px, boss.y, pz);
                    boss.pillarCoords.add(new double[]{px, py + 8.0D, pz});
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            for (int dy = 0; dy < 10; dy++) {
                                BlockPos bpos = BlockPos.containing(px + dx, py + dy, pz + dz);
                                if (level.getBlockState(bpos).isAir()) {
                                    level.setBlock(bpos, Blocks.OBSIDIAN.defaultBlockState(), 2 | 16);
                                    boss.tempBlocks.add(new MagusEvokerState.TempBlockEntry(bpos, expire));
                                }
                            }
                        }
                    }
                }
                nextStep(boss);
            }
            case 19 -> { // 最寄り柱へ飛び移り→ランダムな柱に3回飛び移る
                if (t == 1 || t == 12 || t == 24 || t == 36) {
                    if (!boss.pillarCoords.isEmpty()) {
                        double[] p = boss.pillarCoords.get(RNG.nextInt(boss.pillarCoords.size()));
                        moveWithTrail(boss, p[0], p[1], p[2]);
                    }
                }
                if (t >= 44) nextStep(boss);
            }
            case 20 -> { // 三人称に→全力ダッシュ回避可能な速度で突撃→避けられたらバックステップX斬撃、当たったら剣ぶっ刺し即死
                boss.forceThirdPerson = true;
                if (t == 1 && target != null) {
                    Vec3 dir = new Vec3(target.getX() - boss.x, target.getY() - boss.y, target.getZ() - boss.z).normalize();
                    boss.chargeDirX = dir.x * 0.72D;
                    boss.chargeDirZ = dir.z * 0.72D;
                    boss.chargeHit = false;
                }
                if (t <= 35 && !boss.chargeHit) {
                    double nx = boss.x + boss.chargeDirX;
                    double nz = boss.z + boss.chargeDirZ;
                    double ny = target != null ? Mth.lerp(0.2D, boss.y, target.getY()) : boss.y;
                    boss.dashTrails.add(new MagusEvokerState.DashTrailInstance(boss.x, boss.y + 1, boss.z, nx, ny + 1, nz));
                    boss.x = nx;
                    boss.y = ny;
                    boss.z = nz;
                    if (target != null && target.distanceToSqr(boss.x, boss.y, boss.z) <= 1.8D * 1.8D) {
                        boss.chargeHit = true;
                        MagusPiercingDamage.applyFixedDamage(target, 99999.0F, level);
                    }
                }
                if (t >= 36) {
                    boss.forceThirdPerson = false;
                    if (!boss.chargeHit && target != null) {
                        double dx = boss.x - target.getX();
                        double dz = boss.z - target.getZ();
                        double len = Math.max(0.1D, Math.hypot(dx, dz));
                        moveWithTrail(boss, boss.x + (dx / len) * 5.0D, boss.y, boss.z + (dz / len) * 5.0D);
                        fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.3D, 50);
                    }
                    nextStep(boss);
                }
            }
            case 21 -> { // ランダムな柱に飛び移り3秒詠唱
                if (t == 1 && !boss.pillarCoords.isEmpty()) {
                    double[] p = boss.pillarCoords.get(RNG.nextInt(boss.pillarCoords.size()));
                    moveWithTrail(boss, p[0], p[1], p[2]);
                    boss.isCasting = true;
                    boss.castMaxTicks = 60;
                }
                boss.castTicks = t;
                if (t >= 60) {
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 22 -> { // 上空視点になりランダムに100回虹色雷（間隔0.1s=2tick）
                boss.forceOverheadCamera = true;
                if (t % 2 == 0 && t <= 200 && target != null) {
                    double ang = RNG.nextDouble() * Math.PI * 2.0D;
                    double r = RNG.nextDouble() * 18.0D;
                    dropLightning(level, target.getX() + Math.cos(ang) * r, target.getY(),
                            target.getZ() + Math.sin(ang) * r, false);
                }
                if (t >= 204) {
                    boss.forceOverheadCamera = false;
                    nextStep(boss);
                }
            }
            case 23 -> { // 視点戻し1秒詠唱
                boss.isCasting = true;
                boss.castMaxTicks = 20;
                boss.castTicks = t;
                if (t >= 20) {
                    boss.isCasting = false;
                    nextStep(boss);
                }
            }
            case 24 -> { // 隕石召喚→ジャンプで隕石砕いて隕石のかけらがランダム飛散
                if (t == 1) {
                    boss.meteorCenterX = target != null ? target.getX() : boss.x;
                    boss.meteorCenterY = (target != null ? target.getY() : boss.y) + 12.0D;
                    boss.meteorCenterZ = target != null ? target.getZ() : boss.z;
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.METEOR,
                            boss.meteorCenterX, boss.meteorCenterY + 6.0D, boss.meteorCenterZ,
                            0.0D, -0.35D, 0.0D, 30));
                }
                if (t == 18) {
                    moveWithTrail(boss, boss.meteorCenterX, boss.meteorCenterY, boss.meteorCenterZ);
                    boss.projectiles.removeIf(p -> p.kind == MagusEvokerState.ProjectileKind.METEOR);
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2.0F, 0.6F);
                    for (int i = 0; i < 20; i++) {
                        double vx = (RNG.nextDouble() - 0.5D) * 1.4D;
                        double vy = -0.3D - RNG.nextDouble() * 0.6D;
                        double vz = (RNG.nextDouble() - 0.5D) * 1.4D;
                        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                                MagusEvokerState.ProjectileKind.METEOR_SHARD,
                                boss.x, boss.y, boss.z, vx, vy, vz, 60));
                    }
                }
                if (t >= 24) nextStep(boss);
            }
            case 25 -> { // 落下しながら斬撃10連撃
                double gy = findGroundY(level, boss.x, boss.y, boss.z);
                boss.y = Math.max(gy, boss.y - 0.5D);
                if (t % 2 == 1 && t <= 20) {
                    fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.BLACK_X_SLASH, 1.3D, 50);
                }
                if (t >= 24) {
                    boss.y = gy;
                    nextStep(boss);
                }
            }
            case 26 -> { // オリジナル*10 (20tickごとに連続展開)
                if (t % 12 == 1 && t <= 120 && target != null) {
                    triggerOriginalQuick(level, boss, target, (t / 12) % 4);
                }
                if (t >= 125) nextStep(boss);
            }
            case 27 -> { // 乱回転しながら近づき3マス以内で乱れ切り
                boss.yaw = (boss.yaw + 42.0F) % 360.0F;
                if (target != null) {
                    Vec3 toP = new Vec3(target.getX() - boss.x, 0, target.getZ() - boss.z);
                    double dist = toP.length();
                    if (dist > 2.2D) {
                        Vec3 step = toP.normalize().scale(0.45D);
                        boss.x += step.x;
                        boss.z += step.z;
                    }
                    if (dist <= 3.2D && t % 4 == 0) {
                        MagusPiercingDamage.applyFixedDamage(target, 4.0F, level);
                        level.playSound(null, boss.x, boss.y, boss.z,
                                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2F, 1.5F);
                    }
                }
                if (t >= 60) nextStep(boss);
            }
            case 28 -> { // オリジナル*5
                if (t % 12 == 1 && t <= 60 && target != null) {
                    triggerOriginalQuick(level, boss, target, (t / 12) % 4);
                }
                if (t >= 65) nextStep(boss);
            }
            case 29 -> { // 剣を投擲
                boss.hasRightSwordLeftBook = false;
                fireProjectileToTarget(boss, target, MagusEvokerState.ProjectileKind.THROWN_SWORD, 1.4D, 50);
                nextStep(boss);
            }
            case 30 -> { // HPバリア崩壊
                boss.isInfiniteBarrier = false;
                boss.barrierBroken = true;
                boss.isRedGlowing = false;
                level.playSound(null, boss.x, boss.y, boss.z,
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.5F);
                broadcast(level, "§f§l[アポスタシア] §e無限結界が崩壊した……！");
                boss.phase = MagusEvokerState.AttackPhase.F4_BARRIER_BROKEN;
                boss.phaseTicks = 0;
            }
            default -> nextStep(boss);
        }
    }

    private static void triggerOriginalQuick(ServerLevel level, MagusEvokerState boss, ServerPlayer target, int kind) {
        switch (kind) {
            case 0 -> { // 十字斬線
                double tx = target.getX(), ty = target.getY() + 1.0D, tz = target.getZ();
                boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(tx - 4, ty, tz, tx + 4, ty, tz, 14));
                boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(tx, ty, tz - 4, tx, ty, tz + 4, 14));
            }
            case 1 -> { // スターオーブ4方向
                for (int i = 0; i < 4; i++) {
                    double ang = i * (Math.PI / 2.0D) + RNG.nextDouble();
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.STAR_ORB,
                            boss.x, boss.y + 1.6D, boss.z, Math.cos(ang) * 0.8D, -0.05D, Math.sin(ang) * 0.8D, 45));
                }
            }
            case 2 -> { // 空間黒白ビーム
                boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                        boss.x, boss.y + 1.6D, boss.z, target.getX(), target.getY() + 0.1D, target.getZ(), false, true, 14));
            }
            default -> { // 神速TP斬線
                double px = boss.x, py = boss.y + 1.0D, pz = boss.z;
                double ang = RNG.nextDouble() * Math.PI * 2.0D;
                moveWithTrail(boss, target.getX() + Math.cos(ang) * 3.0D, target.getY(), target.getZ() + Math.sin(ang) * 3.0D);
                boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(px, py, pz, boss.x, boss.y + 1.0D, boss.z, 12));
            }
        }
    }

    private static void nextStep(MagusEvokerState boss) {
        boss.enduranceStep++;
        boss.enduranceTicks = 0;
    }

    private static void fireProjectileToTarget(MagusEvokerState boss, ServerPlayer target,
                                               MagusEvokerState.ProjectileKind kind, double speed, int maxAge) {
        double tx = target != null ? target.getX() : boss.x;
        double ty = target != null ? target.getY() + 0.9D : boss.y + 1.0D;
        double tz = target != null ? target.getZ() : boss.z + 5.0D;
        Vec3 dir = new Vec3(tx - boss.x, ty - (boss.y + 1.2D), tz - boss.z).normalize().scale(speed);
        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                kind, boss.x, boss.y + 1.2D, boss.z, dir.x, dir.y, dir.z, maxAge));
    }

    private static void moveWithTrail(MagusEvokerState boss, double nx, double ny, double nz) {
        double ox = boss.x, oy = boss.y, oz = boss.z;
        boss.dashTrails.add(new MagusEvokerState.DashTrailInstance(ox, oy + 1.0D, oz, nx, ny + 1.0D, nz));
        for (int i = 0; i < 3; i++) {
            double t = i / 3.0D;
            boss.afterimages.add(new MagusEvokerState.AfterimageInstance(
                    Mth.lerp(t, ox, nx), Mth.lerp(t, oy, ny), Mth.lerp(t, oz, nz),
                    boss.yaw, 6, false));
        }
        boss.x = nx;
        boss.y = ny;
        boss.z = nz;
    }

    private static void teleportBehind(ServerLevel level, MagusEvokerState boss, ServerPlayer target, double dist) {
        double rad = Math.toRadians(target.getYRot());
        double nx = target.getX() + Math.sin(rad) * dist;
        double nz = target.getZ() - Math.cos(rad) * dist;
        double ny = findGroundY(level, nx, target.getY(), nz);
        moveWithTrail(boss, nx, ny, nz);
        level.playSound(null, nx, ny, nz,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9F, 1.3F);
    }

    private static Vec3 findSafeLookPos(ServerLevel level, ServerPlayer player, double distance) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = new Vec3(player.getViewVector(1.0F).x, 0.0D, player.getViewVector(1.0F).z);
        if (look.lengthSqr() < 1.0E-4D) look = new Vec3(0.0D, 0.0D, 1.0D);
        else look = look.normalize();

        for (double d = distance; d >= 2.0D; d -= 1.0D) {
            double tx = eye.x + look.x * d;
            double tz = eye.z + look.z * d;
            double ty = findGroundY(level, tx, player.getY(), tz);
            BlockPos foot = BlockPos.containing(tx, ty, tz);
            if (level.getBlockState(foot).getCollisionShape(level, foot).isEmpty()) {
                return new Vec3(tx, ty, tz);
            }
        }
        return new Vec3(player.getX(), player.getY(), player.getZ());
    }

    private static void dropLightning(ServerLevel level, double sx, double sy, double sz, boolean isBlack) {
        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.DIMENSION.with(level::dimension),
                new MagusLightningPacket(sx, sy, sz, isBlack)
        );
        level.playSound(null, sx, sy, sz,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.0F, isBlack ? 0.65F : 1.2F);
        double r = MagusEvokerState.LIGHTNING_RADIUS;
        for (ServerPlayer player : level.players()) {
            if (!MagusEvokerManager.isBossTarget(player)) continue;
            double dx = player.getX() - sx;
            double dz = player.getZ() - sz;
            double dy = Math.abs(player.getY() - sy);
            if (dx * dx + dz * dz <= r * r && dy <= 4.0D) {
                MagusPiercingDamage.applyFixedDamage(player, 8.0F, level);
            }
        }
    }

    private static void broadcast(ServerLevel level, String msg) {
        Component comp = Component.literal(msg);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(comp);
        }
    }

    private static double findGroundY(ServerLevel level, double x, double currentY, double z) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(x), (int) Math.floor(z));
        return Math.abs(surfaceY - currentY) <= 14.0D ? surfaceY : currentY;
    }
}
