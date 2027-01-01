package com.tyami.forlaism.magusevoker;

import com.tyami.forlaism.network.FactotumPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.Random;
import java.util.UUID;

/**
 * 「-愚者を定めし者- アポスタシア」（第二形態：HP 70%未満〜30%以上）の移行演出およびパターンロジック。
 */
public final class MagusEvokerForm2Handler {

    private static final Random RNG = new Random();

    private static final String[] CHAOS_DIALOGS = {
            "§4§l[アポスタシア] §c世界はもう\"奴\"の影響を受けている。",
            "§4§l[アポスタシア] §cしかしもう既に遅いのだ。",
            "§4§l[アポスタシア] §c遅すぎた..",
            "§4§l[アポスタシア] §c\"奴\"は我すらも飲み込んだ",
            "§4§l[アポスタシア] §c小童よ..\"火\"は暖かいだろう?",
            "§4§l[アポスタシア] §cしかし\"奴\"はそれを..それすらも...飲み込むのだ....",
            "§4§l[アポスタシア] §cさて..御喋りは辞めにしようか..意味などないのだから..."
    };

    private MagusEvokerForm2Handler() {}

    public static void startTransition(ServerLevel level, MagusEvokerState boss) {
        boss.form = 2;
        boss.isShielded = true;
        boss.isRedGlowing = true;
        boss.hasRightHandAxe = false;
        boss.hasGiantAxe = false;
        boss.showBackMagicCircles = false;
        boss.showStrikeWarning = false;
        boss.strikeLocked = false;
        boss.blackHole = null;
        boss.fangs.clear();
        boss.beamTelegraphs.clear();
        boss.summonedMinions.clear();
        boss.transitionBaseY = boss.y;

        boss.phase = MagusEvokerState.AttackPhase.F2_TRANSITION_RISE;
        boss.phaseTicks = 0;
        boss.subStep = 0;
        boss.subTicks = 0;
        boss.isCasting = true;
        boss.castTicks = 0;
        boss.castMaxTicks = 100;

        broadcast(level, "§4§l[アポスタシア] §c小童が...お前は知らんのだ...進み行く世界に未来など無いと...");
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5F, 0.7F);
    }

    public static boolean tickForm2Phase(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        switch (boss.phase) {
            case F2_TRANSITION_RISE -> {
                boss.castTicks++;
                // 5秒(100tick)かけて5マス上空へ上昇
                boss.y = boss.transitionBaseY + 5.0D * (boss.castTicks / 100.0D);
                if (boss.castTicks % 2 == 0) {
                    level.sendParticles(ParticleTypes.FLAME, boss.x, boss.y + 1.0D, boss.z,
                            6, 0.4D, 0.6D, 0.4D, 0.04D);
                }
                if (boss.castTicks >= 100) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_TRANSITION_METEOR;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                    spawnMeteor(level, boss, target);
                }
                return true;
            }

            case F2_TRANSITION_METEOR -> {
                // 1発目から4秒(80tick)後に2発目落下
                if (boss.subStep == 1 && boss.phaseTicks >= 80) {
                    spawnMeteor(level, boss, target);
                }
                boolean meteorAlive = boss.projectiles.stream()
                        .anyMatch(p -> p.kind == MagusEvokerState.ProjectileKind.METEOR);
                if (boss.subStep >= 2 && !meteorAlive) {
                    broadcast(level, "§4§l[アポスタシア] §cお前は知らんのだ、§k絶望§r§cとやらを");
                    boss.phase = MagusEvokerState.AttackPhase.F2_TRANSITION_ARENA_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 60;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.8F, 0.6F);
                }
                return true;
            }

            case F2_TRANSITION_ARENA_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_TRANSITION_CHAOS_LIGHTNING;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                    boss.dialogIndex = 0;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.5F, 0.8F);
                }
                return true;
            }

            case F2_TRANSITION_CHAOS_LIGHTNING -> {
                // 最初の10tickで200x200を段階的に黒曜石・マグマ・泣く黒曜石フィールドに変換（ラグ防止）
                if (boss.phaseTicks <= 10) {
                    transformArenaSlice(level, (int) boss.x, (int) boss.z, boss.phaseTicks - 1, 10);
                }

                // 20tickごとに狙い撃ち雷1発＋周囲20マスランダム雷2発（計10回＝10連発＋20発）
                if (boss.phaseTicks % 22 == 1 && boss.subStep < 10) {
                    boss.subStep++;
                    if (target != null) {
                        dropRainbowLightning(level, target.getX(), target.getY(), target.getZ());
                    }
                    for (int i = 0; i < 2; i++) {
                        double baseX = target != null ? target.getX() : boss.x;
                        double baseZ = target != null ? target.getZ() : boss.z;
                        double rx = baseX + (RNG.nextDouble() - 0.5D) * 40.0D;
                        double rz = baseZ + (RNG.nextDouble() - 0.5D) * 40.0D;
                        double ry = findGroundY(level, rx, boss.y, rz);
                        dropRainbowLightning(level, rx, ry, rz);
                    }
                }

                // 台詞7つを順次送信
                if (boss.phaseTicks % 32 == 5 && boss.dialogIndex < CHAOS_DIALOGS.length) {
                    broadcast(level, CHAOS_DIALOGS[boss.dialogIndex++]);
                }

                if (boss.phaseTicks >= 240 && boss.dialogIndex >= CHAOS_DIALOGS.length) {
                    boss.isRedGlowing = false;
                    boss.isShielded = false;
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_SKY_RAIN_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 60;
                    boss.showSkyMagicCircle = true;
                    boss.skyCircleX = target != null ? target.getX() : boss.x;
                    boss.skyCircleY = (target != null ? target.getY() : boss.y) + 12.0D;
                    boss.skyCircleZ = target != null ? target.getZ() : boss.z;
                }
                return true;
            }

            case F2_INTRO_SKY_RAIN_CAST -> {
                boss.castTicks++;
                if (target != null) {
                    boss.skyCircleX = target.getX();
                    boss.skyCircleY = target.getY() + 12.0D;
                    boss.skyCircleZ = target.getZ();
                }
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_SKY_RAIN_ACTIVE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_INTRO_SKY_RAIN_ACTIVE -> {
                // 5秒(100tick)上空魔法陣から爆炎を降り注がせる
                if (boss.phaseTicks % 4 == 0) {
                    double ox = boss.skyCircleX + (RNG.nextDouble() - 0.5D) * 10.0D;
                    double oz = boss.skyCircleZ + (RNG.nextDouble() - 0.5D) * 10.0D;
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.FIREBALL,
                            ox, boss.skyCircleY, oz,
                            (RNG.nextDouble() - 0.5D) * 0.1D, -0.75D, (RNG.nextDouble() - 0.5D) * 0.1D, 50));
                }
                if (boss.phaseTicks >= 100) {
                    boss.showSkyMagicCircle = false;
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_FLAME_WALL_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                return true;
            }

            case F2_INTRO_FLAME_WALL_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    Vec3 dir = target != null
                            ? new Vec3(target.getX() - boss.x, 0.0D, target.getZ() - boss.z).normalize()
                            : new Vec3(0.0D, 0.0D, 1.0D);
                    boss.flameWall = new MagusEvokerState.FlameWallInstance(
                            boss.x + dir.x * 2.0D, boss.y, boss.z + dir.z * 2.0D, dir.x * 0.18D, dir.z * 0.18D);
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_FLAME_WALL_ACTIVE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_INTRO_FLAME_WALL_ACTIVE -> {
                if (boss.phaseTicks >= 60) {
                    boss.flameWall = null;
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_SPIN_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                return true;
            }

            case F2_INTRO_SPIN_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_SPIN_ACTIVE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_INTRO_SPIN_ACTIVE -> {
                // 高速回転3周 (30tickで1080度回転) しながら周囲に火炎をばら撒く
                boss.yaw = (boss.yaw + 36.0F) % 360.0F;
                boss.headYaw = boss.yaw;
                double rad = Math.toRadians(boss.yaw);
                boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                        MagusEvokerState.ProjectileKind.FIREBALL,
                        boss.x, boss.y + 1.2D, boss.z,
                        -Math.sin(rad) * 0.7D, -0.04D, Math.cos(rad) * 0.7D, 45));
                if (boss.phaseTicks % 3 == 0) {
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.9F, 1.2F);
                }
                if (boss.phaseTicks >= 30) {
                    boss.phase = MagusEvokerState.AttackPhase.F2_INTRO_BACK3_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                    boss.showBackMagicCircles = true;
                    boss.visibleCircleCount = 3;
                }
                return true;
            }

            case F2_INTRO_BACK3_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.showBackMagicCircles = false;
                    boss.visibleCircleCount = 0;
                    for (int i = 0; i < 3; i++) {
                        Vec3 origin = MagusEvokerManager.getBackMagicCirclePos(boss, i + 3);
                        double tx = target != null ? target.getX() : boss.x;
                        double ty = target != null ? target.getY() + 0.5D : boss.y + 0.5D;
                        double tz = target != null ? target.getZ() : boss.z + 8.0D;
                        boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                                origin.x, origin.y, origin.z, tx, ty, tz, true, 12));
                    }
                    // パターンループ開始（8本の黒曜石スパイク）
                    startPatternSpike(boss);
                }
                return true;
            }

            // ===== 第二形態 パターンループ =====
            case F2_PAT_SPIKE_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 30) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    for (int i = 0; i < 8; i++) {
                        double ang = i * (Math.PI / 4.0D);
                        double sx = boss.x + Math.cos(ang) * 3.8D;
                        double sz = boss.z + Math.sin(ang) * 3.8D;
                        double sy = findGroundY(level, sx, boss.y, sz);
                        boss.obsidianSpikes.add(new MagusEvokerState.ObsidianSpikeInstance(sx, sy, sz));
                    }
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.HOSTILE, 1.5F, 0.7F);
                    for (ServerPlayer p : level.players()) {
                        if (!MagusEvokerManager.isBossTarget(p)) continue;
                        if (p.distanceToSqr(boss.x, boss.y, boss.z) <= 6.2D * 6.2D) {
                            p.setSecondsOnFire(5);
                            MagusPiercingDamage.applyFixedDamage(p, 12.0F, level);
                        }
                    }
                    // 次：3秒詠唱前面魔法陣→3秒追尾爆炎
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_HOMING_FLAME_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 60;
                    boss.showFrontMagicCircle = true;
                }
                return true;
            }

            case F2_PAT_HOMING_FLAME_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.showFrontMagicCircle = false;
                    double rad = Math.toRadians(boss.yaw);
                    double fx = boss.x - Math.sin(rad) * 1.5D;
                    double fz = boss.z + Math.cos(rad) * 1.5D;
                    MagusEvokerState.ProjectileInstance homing = new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.HOMING_FLAME, fx, boss.y + 1.4D, fz,
                            0.0D, 0.0D, 0.0D, 60);
                    homing.isHoming = true;
                    boss.projectiles.add(homing);
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_HOMING_FLAME_ACTIVE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_PAT_HOMING_FLAME_ACTIVE -> {
                if (boss.phaseTicks >= 60) {
                    // 次：3秒詠唱フルネザライトウィザースケルトン5体召喚
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_WITHER_SKELETON_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 60;
                }
                return true;
            }

            case F2_PAT_WITHER_SKELETON_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    spawnNetheriteWitherSkeletons(level, boss);
                    boss.isShielded = true;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_WITHER_SKELETON_SHIELD;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_PAT_WITHER_SKELETON_SHIELD -> {
                int alive = 0;
                for (UUID mid : boss.summonedMinions) {
                    Entity e = level.getEntity(mid);
                    if (e instanceof WitherSkeleton w && w.isAlive() && !w.isRemoved()) {
                        alive++;
                    }
                }
                if (alive > 0) {
                    boss.isShielded = true;
                    // 毎秒仮想HPバリアを3増加（20tickごとに3増加、滑らかに10tickで1.5ずつ）
                    if (boss.phaseTicks % 10 == 0) {
                        boss.virtualShieldHp = Math.min(120.0F, boss.virtualShieldHp + 1.5F);
                    }
                } else {
                    boss.isShielded = false;
                    boss.summonedMinions.clear();
                    // 次：1.6秒(32tick)詠唱巨大ネザライト斧振り下ろし
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_GIANT_AXE_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 32;
                    boss.hasGiantAxe = true;
                    boss.giantAxeSwingProgress = 0.0F;
                }
                return true;
            }

            case F2_PAT_GIANT_AXE_CAST -> {
                boss.castTicks++;
                boss.giantAxeSwingProgress = boss.castTicks / 32.0F;
                if (boss.castTicks >= 32) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.hasGiantAxe = false;
                    boss.giantAxeSwingProgress = 0.0F;

                    // 振り下ろし衝撃波
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.8F, 0.6F);
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.x, boss.y + 0.5D, boss.z, 1, 0, 0, 0, 0);
                    for (ServerPlayer p : level.players()) {
                        if (!MagusEvokerManager.isBossTarget(p)) continue;
                        if (p.distanceToSqr(boss.x, boss.y, boss.z) <= 7.0D * 7.0D) {
                            p.setSecondsOnFire(4);
                            MagusPiercingDamage.applyFixedDamage(p, 14.0F, level);
                        }
                    }

                    // 次：2秒(40tick)詠唱周囲6魔法陣→包囲絞り込みビーム
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_CLOSING_BEAM_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 40;
                }
                return true;
            }

            case F2_PAT_CLOSING_BEAM_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 40) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    double cx = target != null ? target.getX() : boss.x;
                    double cy = target != null ? target.getY() : boss.y;
                    double cz = target != null ? target.getZ() : boss.z;
                    boss.closingBeamSet = new MagusEvokerState.ClosingBeamSet(cx, cy, cz);
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_CLOSING_BEAM_ACTIVE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_PAT_CLOSING_BEAM_ACTIVE -> {
                if (boss.closingBeamSet != null) {
                    boss.closingBeamSet.ageTicks++;
                    double t = boss.closingBeamSet.ageTicks / (double) boss.closingBeamSet.maxAgeTicks;
                    boss.closingBeamSet.currentRadius = boss.closingBeamSet.startRadius * (1.0D - t);

                    // 6本のビーム線に接触したら貫通火炎ダメージ
                    if (boss.closingBeamSet.ageTicks % 6 == 0) {
                        for (ServerPlayer p : level.players()) {
                            if (!MagusEvokerManager.isBossTarget(p)) continue;
                            double dist = Math.hypot(p.getX() - boss.closingBeamSet.centerX, p.getZ() - boss.closingBeamSet.centerZ);
                            if (Math.abs(dist - boss.closingBeamSet.currentRadius) <= 1.1D) {
                                p.setSecondsOnFire(3);
                                MagusPiercingDamage.applyFixedDamage(p, 6.0F, level);
                            }
                        }
                    }

                    if (boss.closingBeamSet.ageTicks >= boss.closingBeamSet.maxAgeTicks) {
                        boss.closingBeamSet = null;
                        // 次：1秒(20tick)詠唱ウィザースカル連射
                        boss.phase = MagusEvokerState.AttackPhase.F2_PAT_SKULL_CAST;
                        boss.phaseTicks = 0;
                        boss.isCasting = true;
                        boss.castTicks = 0;
                        boss.castMaxTicks = 20;
                    }
                } else {
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_SKULL_CAST;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_PAT_SKULL_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_SKULL_FIRE;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                }
                return true;
            }

            case F2_PAT_SKULL_FIRE -> {
                // ウィザースカル発射数35発に制限
                if (boss.phaseTicks % 2 == 0 && boss.subStep < 35 && target != null) {
                    boss.subStep++;
                    double sx = boss.x + (RNG.nextDouble() - 0.5D) * 1.2D;
                    double sy = boss.y + 1.5D + (RNG.nextDouble() - 0.5D) * 0.6D;
                    double sz = boss.z + (RNG.nextDouble() - 0.5D) * 1.2D;
                    Vec3 dir = new Vec3(
                            target.getX() - sx + (RNG.nextDouble() - 0.5D) * 1.5D,
                            (target.getY() + 0.9D) - sy,
                            target.getZ() - sz + (RNG.nextDouble() - 0.5D) * 1.5D
                    ).normalize().scale(1.1D);
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.WITHER_SKULL, sx, sy, sz, dir.x, dir.y, dir.z, 55));
                    if (boss.phaseTicks % 4 == 0) {
                        level.playSound(null, boss.x, boss.y, boss.z,
                                SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.8F, 1.3F);
                    }
                }
                if (boss.subStep >= 35 || boss.phaseTicks >= 100) {
                    // 次：2秒詠唱 → 火属性ビーム40連射
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_FIRE_BEAM40_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 40;
                    boss.showBackMagicCircles = true;
                    boss.visibleCircleCount = 20;
                }
                return true;
            }

            case F2_PAT_FIRE_BEAM40_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 40) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_FIRE_BEAM40_FIRE;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                }
                return true;
            }

            case F2_PAT_FIRE_BEAM40_FIRE -> {
                // 2tickごとに1本、計40本の火属性ビーム予告→1秒後発射
                if (boss.phaseTicks % 2 == 0 && boss.subStep < 40) {
                    int idx = boss.subStep++ % 20;
                    Vec3 origin = MagusEvokerManager.getBackMagicCirclePos(boss, idx);
                    double tx = target != null ? target.getX() + (RNG.nextDouble() - 0.5D) * 2.5D : boss.x;
                    double ty = target != null ? target.getY() + 0.1D : boss.y;
                    double tz = target != null ? target.getZ() + (RNG.nextDouble() - 0.5D) * 2.5D : boss.z + 8.0D;
                    boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                            origin.x, origin.y, origin.z, tx, ty, tz, true, 20));
                }
                if (boss.subStep >= 40 && boss.beamTelegraphs.isEmpty() && boss.phaseTicks >= 105) {
                    boss.showBackMagicCircles = false;
                    boss.visibleCircleCount = 0;
                    // 次：1秒詠唱 → 七色雷3連射
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_LIGHTNING3_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                return true;
            }

            case F2_PAT_LIGHTNING3_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_LIGHTNING3_ACTIVE;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                    boss.subTicks = 0;
                    boss.showStrikeWarning = true;
                    boss.strikeLocked = false;
                    if (target != null) {
                        boss.strikeX = target.getX();
                        boss.strikeY = target.getY();
                        boss.strikeZ = target.getZ();
                    }
                }
                return true;
            }

            case F2_PAT_LIGHTNING3_ACTIVE -> {
                boss.isCasting = true;
                boss.castMaxTicks = 20;
                boss.showStrikeWarning = true;
                boss.subTicks++;
                boss.castTicks = boss.subTicks;
                if (!boss.strikeLocked && boss.subTicks >= 12) {
                    boss.strikeLocked = true;
                }
                if (!boss.strikeLocked && target != null) {
                    boss.strikeX = target.getX();
                    boss.strikeY = target.getY();
                    boss.strikeZ = target.getZ();
                }
                if (boss.subTicks >= 20) {
                    dropRainbowLightning(level, boss.strikeX, boss.strikeY, boss.strikeZ);
                    boss.subStep++;
                    boss.subTicks = 0;
                    boss.castTicks = 0;
                    boss.strikeLocked = false;
                    if (target != null) {
                        boss.strikeX = target.getX();
                        boss.strikeY = target.getY();
                        boss.strikeZ = target.getZ();
                    }
                    if (boss.subStep >= 3) {
                        boss.isCasting = false;
                        boss.showStrikeWarning = false;
                        // 次：4秒詠唱 → 正面に巨本召喚・開く
                        boss.phase = MagusEvokerState.AttackPhase.F2_PAT_TOME_CAST;
                        boss.phaseTicks = 0;
                        boss.isCasting = true;
                        boss.castTicks = 0;
                        boss.castMaxTicks = 80;
                        boss.showGiantBook = true;
                        boss.bookOpenAmount = 0.0F;
                    }
                }
                return true;
            }

            case F2_PAT_TOME_CAST -> {
                boss.castTicks++;
                updateBookTransform(boss, target);
                boss.bookOpenAmount = Math.min(1.0F, Math.max(0.0F, (boss.castTicks - 30) / 50.0F));
                if (boss.castTicks >= 80) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.bookOpenAmount = 1.0F;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_TOME_FIRE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F2_PAT_TOME_FIRE -> {
                updateBookTransform(boss, target);
                boss.bookOpenAmount = 1.0F;
                // 本からレーザーをマシンガンのように発射（2tickごと、3秒間）
                if (boss.phaseTicks % 2 == 0 && target != null) {
                    Vec3 dir = new Vec3(
                            target.getX() - boss.bookX + (RNG.nextDouble() - 0.5D) * 0.8D,
                            (target.getY() + 0.9D) - boss.bookY,
                            target.getZ() - boss.bookZ + (RNG.nextDouble() - 0.5D) * 0.8D
                    ).normalize().scale(1.65D);
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.BOOK_LASER,
                            boss.bookX, boss.bookY, boss.bookZ, dir.x, dir.y, dir.z, 40));
                    if (boss.phaseTicks % 4 == 0) {
                        level.playSound(null, boss.bookX, boss.bookY, boss.bookZ,
                                SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, 0.9F, 1.6F);
                    }
                }
                if (boss.phaseTicks >= 60) {
                    boss.showGiantBook = false;
                    boss.bookOpenAmount = 0.0F;
                    // 次：6秒詠唱 → 2秒時間停止＆大量の弓（矢）を上に発射
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_TIMESTOP_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 120;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.5F, 0.5F);
                }
                return true;
            }

            case F2_PAT_TIMESTOP_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 120) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.isTimeStopped = true;
                    boss.phase = MagusEvokerState.AttackPhase.F2_PAT_TIMESTOP_ACTIVE;
                    boss.phaseTicks = 0;

                    // 大量の矢(50本)を上に発射
                    for (int i = 0; i < 50; i++) {
                        double ox = boss.x + (RNG.nextDouble() - 0.5D) * 6.0D;
                        double oz = boss.z + (RNG.nextDouble() - 0.5D) * 6.0D;
                        double oy = boss.y + 1.8D + RNG.nextDouble() * 1.5D;
                        MagusEvokerState.ProjectileInstance arrow = new MagusEvokerState.ProjectileInstance(
                                MagusEvokerState.ProjectileKind.ARROW, ox, oy, oz,
                                (RNG.nextDouble() - 0.5D) * 0.15D, 0.75D + RNG.nextDouble() * 0.35D, (RNG.nextDouble() - 0.5D) * 0.15D, 120);
                        boss.projectiles.add(arrow);
                    }
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.6F, 0.5F);
                }
                return true;
            }

            case F2_PAT_TIMESTOP_ACTIVE -> {
                // 2秒(40tick)時間停止: プレイヤーを静止させ、矢も空中で静止させる
                for (ServerPlayer p : level.players()) {
                    if (!MagusEvokerManager.isBossTarget(p)) continue;
                    p.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    p.hurtMarked = true;
                }
                if (boss.phaseTicks == 12) {
                    for (MagusEvokerState.ProjectileInstance proj : boss.projectiles) {
                        if (proj.kind == MagusEvokerState.ProjectileKind.ARROW) {
                            proj.frozen = true;
                            proj.vx = 0.0D;
                            proj.vy = 0.0D;
                            proj.vz = 0.0D;
                        }
                    }
                }
                if (boss.phaseTicks >= 40) {
                    // 時間停止解除！矢が一斉にプレイヤーへ降り注ぐ
                    boss.isTimeStopped = false;
                    for (MagusEvokerState.ProjectileInstance proj : boss.projectiles) {
                        if (proj.kind == MagusEvokerState.ProjectileKind.ARROW) {
                            proj.frozen = false;
                            double tx = target != null ? target.getX() + (RNG.nextDouble() - 0.5D) * 3.0D : boss.x;
                            double ty = target != null ? target.getY() + 0.8D : boss.y;
                            double tz = target != null ? target.getZ() + (RNG.nextDouble() - 0.5D) * 3.0D : boss.z;
                            Vec3 dir = new Vec3(tx - proj.x, ty - proj.y, tz - proj.z).normalize().scale(1.35D);
                            proj.vx = dir.x;
                            proj.vy = dir.y;
                            proj.vz = dir.z;
                        }
                    }
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 1.8F, 0.8F);
                    startPatternSpike(boss);
                }
                return true;
            }

            default -> {
                return false;
            }
        }
    }

    private static void startPatternSpike(MagusEvokerState boss) {
        boss.phase = MagusEvokerState.AttackPhase.F2_PAT_SPIKE_CAST;
        boss.phaseTicks = 0;
        boss.isCasting = true;
        boss.castTicks = 0;
        boss.castMaxTicks = 30;
    }

    private static void updateBookTransform(MagusEvokerState boss, ServerPlayer target) {
        double yawRad = Math.toRadians(boss.yaw);
        boss.bookX = boss.x - Math.sin(yawRad) * 2.2D;
        boss.bookY = boss.y + 1.8D;
        boss.bookZ = boss.z + Math.cos(yawRad) * 2.2D;
        if (target != null) {
            double dx = target.getX() - boss.bookX;
            double dy = (target.getY() + 1.0D) - boss.bookY;
            double dz = target.getZ() - boss.bookZ;
            boss.bookYaw = (float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            boss.bookPitch = (float) (-Math.atan2(dy, Math.hypot(dx, dz)) * (180.0D / Math.PI));
        } else {
            boss.bookYaw = boss.yaw;
            boss.bookPitch = 0.0F;
        }
    }

    private static void spawnMeteor(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        boss.subStep++;
        double tx = target != null ? target.getX() : boss.x;
        double ty = target != null ? target.getY() : boss.y - 5.0D;
        double tz = target != null ? target.getZ() : boss.z;
        double startY = ty + 24.0D;
        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                MagusEvokerState.ProjectileKind.METEOR, tx, startY, tz, 0.0D, -0.85D, 0.0D, 60));
        level.playSound(null, tx, startY, tz,
                SoundEvents.GHAST_SHOOT, SoundSource.HOSTILE, 2.0F, 0.5F);
    }

    private static void spawnNetheriteWitherSkeletons(ServerLevel level, MagusEvokerState boss) {
        boss.summonedMinions.clear();
        for (int i = 0; i < 5; i++) {
            double ang = i * (2.0D * Math.PI / 5.0D);
            double wx = boss.x + Math.cos(ang) * 3.0D;
            double wz = boss.z + Math.sin(ang) * 3.0D;
            double wy = findGroundY(level, wx, boss.y, wz);

            WitherSkeleton skel = EntityType.WITHER_SKELETON.create(level);
            if (skel != null) {
                skel.moveTo(wx, wy, wz, boss.yaw, 0.0F);
                skel.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                skel.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                skel.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                skel.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                skel.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
                skel.setCustomName(Component.literal("§4アポスタシアの黒騎士"));
                skel.setPersistenceRequired();
                level.addFreshEntity(skel);
                boss.summonedMinions.add(skel.getUUID());
            }
        }
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.WITHER_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.8F);
    }

    /**
     * 200x200ブロックの地表を黒曜石・泣く黒曜石・マグマブロックに変換する（分割実行）。
     */
    private static void transformArenaSlice(ServerLevel level, int cx, int cz, int sliceIdx, int totalSlices) {
        if (sliceIdx < 0 || sliceIdx >= totalSlices) return;
        int minX = cx - 100;
        int maxX = cx + 100;
        int step = (maxX - minX + 1) / totalSlices;
        int startX = minX + sliceIdx * step;
        int endX = (sliceIdx == totalSlices - 1) ? maxX : (startX + step - 1);

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int x = startX; x <= endX; x++) {
            for (int z = cz - 100; z <= cz + 100; z++) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (y < level.getMinBuildHeight()) continue;
                mpos.set(x, y, z);
                if (level.getBlockState(mpos).isAir()) continue;

                int r = RNG.nextInt(100);
                BlockState state = r < 70 ? Blocks.OBSIDIAN.defaultBlockState()
                        : (r < 90 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState());
                level.setBlock(mpos, state, 2 | 16);
            }
        }
    }

    private static void dropRainbowLightning(ServerLevel level, double sx, double sy, double sz) {
        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.DIMENSION.with(level::dimension),
                new MagusLightningPacket(sx, sy, sz)
        );
        level.playSound(null, sx, sy, sz,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.4F, 1.1F);
        double r = MagusEvokerState.LIGHTNING_RADIUS;
        for (ServerPlayer player : level.players()) {
            if (!MagusEvokerManager.isBossTarget(player)) continue;
            double dx = player.getX() - sx;
            double dz = player.getZ() - sz;
            double dy = Math.abs(player.getY() - sy);
            if (dx * dx + dz * dz <= r * r && dy <= 4.0D) {
                MagusPiercingDamage.applyFixedDamage(player, 10.0F, level);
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
        return Math.abs(surfaceY - currentY) <= 16.0D ? surfaceY : currentY;
    }
}
