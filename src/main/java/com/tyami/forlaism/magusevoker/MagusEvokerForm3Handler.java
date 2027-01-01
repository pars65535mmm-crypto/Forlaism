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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.Random;

/**
 * 「-運命に囚われた者- アポスタシア」（第三形態：HP 30%以下〜6%以上）の移行演出・特殊行動・通常パターン。
 */
public final class MagusEvokerForm3Handler {

    private static final Random RNG = new Random();

    private MagusEvokerForm3Handler() {}

    public static void startTransition(ServerLevel level, MagusEvokerState boss) {
        boss.form = 3;
        boss.isShielded = true;
        boss.isBlackShield = true;
        boss.isRedGlowing = false;
        boss.hasRightHandAxe = false;
        boss.hasGiantAxe = false;
        boss.hasDualSwords = false;
        boss.hasRedAxe = false;
        boss.hasBow = false;
        boss.showGiantBook = false;
        boss.showSkyMagicCircle = false;
        boss.showFrontMagicCircle = false;
        boss.showBackMagicCircles = false;
        boss.showStrikeWarning = false;
        boss.isTimeStopped = false;
        boss.forceThirdPerson = false;
        boss.blackHole = null;
        boss.flameWall = null;
        boss.closingBeamSet = null;
        boss.fangs.clear();
        boss.beamTelegraphs.clear();
        boss.projectiles.clear();
        boss.obsidianSpikes.clear();
        boss.summonedMinions.clear();
        boss.virtualShieldHp = 0.0F;

        boss.transitionBaseY = boss.y;
        boss.circle4Mask = 0;
        boss.circle4SpinAngle = 0.0F;
        boss.circle4ConvergeProgress = 0.0F;
        boss.showGiantLaser = false;
        boss.laserChargeProgress = 0.0F;

        boss.phase = MagusEvokerState.AttackPhase.F3_TRANSITION_RISE;
        boss.phaseTicks = 0;
        boss.subStep = 0;
        boss.isCasting = true;
        boss.castTicks = 0;
        boss.castMaxTicks = 160;

        broadcast(level, "§8§l[アポスタシア] §7そうか..そうだったのか..");
        level.playSound(null, boss.x, boss.y, boss.z,
                SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.6F, 0.55F);
    }

    public static boolean tickForm3Phase(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        if (boss.shieldReactionCooldown > 0) {
            boss.shieldReactionCooldown--;
        }

        // 特殊行動の割り込み監視（通常パターン中のみ）
        if (isNormalPattern(boss.phase) && target != null) {
            double dist = Math.sqrt(target.distanceToSqr(boss.x, boss.y, boss.z));
            if (dist <= 3.0D) {
                boss.closeStayTicks++;
            } else {
                boss.closeStayTicks = 0;
            }

            if (dist > 30.0D) {
                resetForSpecial(boss);
                boss.phase = MagusEvokerState.AttackPhase.F3_SPEC_FAR_BEAM;
                boss.phaseTicks = 0;
                boss.showBackMagicCircles = true;
                boss.visibleCircleCount = 6;
                return true;
            } else if (target.isBlocking() && boss.shieldReactionCooldown == 0) {
                resetForSpecial(boss);
                boss.phase = MagusEvokerState.AttackPhase.F3_SPEC_SHIELD_BREAK;
                boss.phaseTicks = 0;
                boss.hasRightHandAxe = true;
                boss.jumpVelY = 0.72D;
                boss.shieldReactionCooldown = 140;
                level.playSound(null, boss.x, boss.y, boss.z,
                        SoundEvents.GOAT_LONG_JUMP, SoundSource.HOSTILE, 1.4F, 0.7F);
                return true;
            } else if (boss.closeStayTicks >= 120) {
                boss.closeStayTicks = 0;
                resetForSpecial(boss);
                boss.phase = MagusEvokerState.AttackPhase.F3_SPEC_CLOSE_WALL;
                boss.phaseTicks = 0;
                boss.subStep = 0;
                // バックステップ
                double dx = boss.x - target.getX();
                double dz = boss.z - target.getZ();
                double len = Math.max(0.1D, Math.hypot(dx, dz));
                moveWithTrail(boss, boss.x + (dx / len) * 5.5D, boss.y, boss.z + (dz / len) * 5.5D);
                boss.savedTargetX = target.getX();
                boss.savedTargetY = target.getY();
                boss.savedTargetZ = target.getZ();
                spawnObsidianWall(level, boss, target);
                boss.hasBow = true;
                return true;
            }
        } else {
            boss.closeStayTicks = 0;
        }

        switch (boss.phase) {
            // ===== 移行演出 =====
            case F3_TRANSITION_RISE -> {
                boss.castTicks++;
                boss.y = boss.transitionBaseY + 7.0D * (boss.castTicks / 160.0D);
                if (boss.castTicks == 40) broadcast(level, "§8§l[アポスタシア] §7やはり我でも..我さえも..");
                if (boss.castTicks == 80) broadcast(level, "§8§l[アポスタシア] §7\"奴\"の影響は受けるという事か...");
                if (boss.castTicks == 120) broadcast(level, "§8§l[アポスタシア] §7ならば......");
                if (boss.castTicks >= 160) {
                    boss.phase = MagusEvokerState.AttackPhase.F3_TRANSITION_CIRCLES;
                    boss.phaseTicks = 0;
                    boss.castTicks = 0;
                }
                return true;
            }

            case F3_TRANSITION_CIRCLES -> {
                if (boss.phaseTicks == 1) {
                    broadcast(level, "§8§l[アポスタシア] §7我は....");
                    boss.circle4Mask |= 1; // 前方
                } else if (boss.phaseTicks == 26) {
                    broadcast(level, "§8§l[アポスタシア] §7\"奴\"に...運命に....");
                    boss.circle4Mask |= 2; // 右方
                } else if (boss.phaseTicks == 51) {
                    broadcast(level, "§8§l[アポスタシア] §7操られたままでも...");
                    boss.circle4Mask |= 4; // 左方
                } else if (boss.phaseTicks == 76) {
                    broadcast(level, "§8§l[アポスタシア] §7それでもよい...");
                    boss.circle4Mask |= 8; // 後方
                } else if (boss.phaseTicks == 101) {
                    broadcast(level, "§8§l[アポスタシア] §7ただ..囚われさえしなければ...");
                } else if (boss.phaseTicks == 151) {
                    broadcast(level, "§8§l[アポスタシア] §fそれでいいのだ...そうでなければいけないのだから。");
                }

                if (boss.phaseTicks >= 101) {
                    float accel = (boss.phaseTicks - 101) * 0.6F;
                    boss.circle4SpinAngle = (boss.circle4SpinAngle + 4.0F + accel) % 360.0F;
                }
                if (boss.phaseTicks >= 151) {
                    boss.circle4ConvergeProgress = Math.min(1.0F, (boss.phaseTicks - 151) / 30.0F);
                }

                if (boss.phaseTicks >= 185) {
                    boss.phase = MagusEvokerState.AttackPhase.F3_TRANSITION_CHARGE;
                    boss.phaseTicks = 0;
                    boss.laserChargeProgress = 0.0F;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0F, 0.5F);
                }
                return true;
            }

            case F3_TRANSITION_CHARGE -> {
                boss.laserChargeProgress = boss.phaseTicks / 20.0F;
                boss.circle4SpinAngle = (boss.circle4SpinAngle + 28.0F) % 360.0F;
                if (boss.phaseTicks >= 20) {
                    boss.phase = MagusEvokerState.AttackPhase.F3_TRANSITION_LASER;
                    boss.phaseTicks = 0;
                    boss.showGiantLaser = true;
                    boss.laserChargeProgress = 1.0F;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0F, 0.7F);
                }
                return true;
            }

            case F3_TRANSITION_LASER -> {
                // 6秒(120tick)極太レーザー：直進レーザーでアポスタシアがゆっくり回転（ダッシュで逃げられる角速度）
                if (target != null) {
                    double dx = target.getX() - boss.x;
                    double dz = target.getZ() - boss.z;
                    float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
                    boss.yaw = rotlerp(boss.yaw, desiredYaw, 2.6F);
                    boss.headYaw = boss.yaw;
                }
                double rad = Math.toRadians(boss.yaw);
                Vec3 dir = new Vec3(-Math.sin(rad), -0.18D, Math.cos(rad)).normalize();
                Vec3 start = new Vec3(boss.x, boss.y + 1.4D, boss.z);
                for (ServerPlayer p : level.players()) {
                    if (!MagusEvokerManager.isBossTarget(p)) continue;
                    Vec3 pPos = new Vec3(p.getX(), p.getY() + 0.9D, p.getZ());
                    if (distanceToSegment(pPos, start, start.add(dir.scale(42.0D))) <= 1.5D) {
                        MagusPiercingDamage.applyFixedDamage(p, 99999.0F, level);
                    }
                }

                if (boss.phaseTicks >= 120) {
                    boss.showGiantLaser = false;
                    boss.circle4Mask = 0;
                    boss.circle4ConvergeProgress = 0.0F;
                    boss.isCasting = false;
                    broadcast(level, "§8§l[アポスタシア] §fさて..遊戯を始めようか");
                    boss.phase = MagusEvokerState.AttackPhase.F3_TRANSITION_FALL;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F3_TRANSITION_FALL -> {
                double groundY = findGroundY(level, boss.x, boss.y, boss.z);
                boss.y = Math.max(groundY, boss.y - 0.55D);
                if (boss.y <= groundY + 0.05D || boss.phaseTicks >= 25) {
                    boss.y = groundY;
                    boss.isShielded = false;
                    boss.isBlackShield = false;
                    startNormalPattern(boss);
                }
                return true;
            }

            // ===== 特殊行動 =====
            case F3_SPEC_FAR_BEAM -> {
                if (target == null) {
                    boss.showBackMagicCircles = false;
                    startNormalPattern(boss);
                    return true;
                }
                double dist = Math.sqrt(target.distanceToSqr(boss.x, boss.y, boss.z));
                if (dist <= 30.0D) {
                    boss.showBackMagicCircles = false;
                    boss.visibleCircleCount = 0;
                    startNormalPattern(boss);
                    return true;
                }
                if (boss.phaseTicks % 6 == 0) {
                    Vec3 origin = MagusEvokerManager.getBackMagicCirclePos(boss, (boss.phaseTicks / 6) % 6);
                    boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                            origin.x, origin.y, origin.z,
                            target.getX(), target.getY() + 0.1D, target.getZ(), false, 16));
                }
                return true;
            }

            case F3_SPEC_SHIELD_BREAK -> {
                boss.y += boss.jumpVelY;
                boss.jumpVelY -= 0.08D;
                if (target != null) {
                    boss.x = Mth.lerp(0.18D, boss.x, target.getX());
                    boss.z = Mth.lerp(0.18D, boss.z, target.getZ());
                }
                double groundY = findGroundY(level, boss.x, boss.y, boss.z);
                if (boss.jumpVelY < 0.0D && boss.y <= groundY + 0.1D) {
                    boss.y = groundY;
                    boss.hasRightHandAxe = false;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.8F, 0.7F);
                    level.sendParticles(ParticleTypes.EXPLOSION, boss.x, boss.y + 0.5D, boss.z, 4, 0.5D, 0.3D, 0.5D, 0.0D);
                    for (ServerPlayer p : level.players()) {
                        if (!MagusEvokerManager.isBossTarget(p)) continue;
                        if (p.distanceToSqr(boss.x, boss.y, boss.z) <= 4.0D * 4.0D) {
                            if (p.isBlocking()) {
                                p.stopUsingItem();
                                p.getCooldowns().addCooldown(Items.SHIELD, 100);
                            }
                            MagusPiercingDamage.applyFixedDamage(p, 8.0F, level);
                        }
                    }
                    startNormalPattern(boss);
                }
                return true;
            }

            case F3_SPEC_CLOSE_WALL -> {
                // 0..20t: 上空へ矢を100発連射 (5発/tick)
                if (boss.phaseTicks <= 20) {
                    for (int i = 0; i < 5; i++) {
                        double ang = RNG.nextDouble() * Math.PI * 2.0D;
                        double r = RNG.nextDouble() * 6.0D;
                        double landX = boss.savedTargetX + Math.cos(ang) * r;
                        double landZ = boss.savedTargetZ + Math.sin(ang) * r;
                        // 約8秒(160tick)で落ちるような高い放物線軌道
                        double vx = (landX - boss.x) / 160.0D;
                        double vz = (landZ - boss.z) / 160.0D;
                        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                                MagusEvokerState.ProjectileKind.ARROW,
                                boss.x, boss.y + 2.0D, boss.z,
                                vx, 1.68D, vz, 180));
                    }
                    if (boss.phaseTicks % 4 == 0) {
                        level.playSound(null, boss.x, boss.y, boss.z,
                                SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 1.2F, 1.1F);
                    }
                } else if (boss.phaseTicks == 21) {
                    boss.hasBow = false;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 80;
                } else if (boss.phaseTicks <= 101) {
                    // 4秒詠唱
                    boss.castTicks++;
                } else if (boss.phaseTicks == 102) {
                    // 高速移動して壁を破壊
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    spawnAfterimage(boss, 5, false);
                    destroyTempWall(level, boss);
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.5F, 0.9F);
                } else if (boss.phaseTicks >= 130) {
                    // 1.4秒(28tick)後に神速接近し赤い斧で攻撃（最大HP 30秒間1削る＆重複）
                    if (target != null) {
                        double rad = Math.toRadians(target.getYRot());
                        moveWithTrail(boss, target.getX() + Math.sin(rad) * 1.4D, target.getY(), target.getZ() - Math.cos(rad) * 1.4D);
                        boss.hasRedAxe = true;
                        level.playSound(null, boss.x, boss.y, boss.z,
                                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.6F, 0.7F);
                        MagusPiercingDamage.applyFixedDamage(target, 10.0F, level);
                        MagusPiercingDamage.applyMaxHealthReduction(target, 1.0F, 600L, level);
                    }
                    if (boss.phaseTicks >= 140) {
                        boss.hasRedAxe = false;
                        startNormalPattern(boss);
                    }
                }
                return true;
            }

            // ===== 通常パターン =====
            case F3_PAT_XSLASH_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.hasDualSwords = true;
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_XSLASH_CHARGE;
                    boss.phaseTicks = 0;
                }
                return true;
            }

            case F3_PAT_XSLASH_CHARGE -> {
                if (boss.phaseTicks >= 16) {
                    boss.hasDualSwords = false;
                    if (target != null) {
                        Vec3 dir = new Vec3(target.getX() - boss.x, (target.getY() + 1.0D) - (boss.y + 1.2D), target.getZ() - boss.z)
                                .normalize().scale(1.25D);
                        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                                MagusEvokerState.ProjectileKind.BLACK_X_SLASH,
                                boss.x, boss.y + 1.2D, boss.z, dir.x, dir.y, dir.z, 55));
                        level.playSound(null, boss.x, boss.y, boss.z,
                                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.6F, 0.6F);
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_TP_BACK_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 20;
                }
                return true;
            }

            case F3_PAT_TP_BACK_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 20) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    if (target != null) {
                        teleportBehindPlayer(level, boss, target, 2.5D);
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_ILLUSION_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 40;
                }
                return true;
            }

            case F3_PAT_ILLUSION_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 40) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    if (target != null) {
                        Vec3 pos13 = findSafeLookPos(level, target, 13.0D);
                        boss.afterimages.add(new MagusEvokerState.AfterimageInstance(
                                pos13.x, pos13.y, pos13.z, boss.yaw, 40, true));
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_ILLUSION_BEAM;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                    boss.showBackMagicCircles = true;
                    boss.visibleCircleCount = 10;
                }
                return true;
            }

            case F3_PAT_ILLUSION_BEAM -> {
                if (boss.phaseTicks % 3 == 0 && boss.subStep < 10 && target != null) {
                    Vec3 origin = MagusEvokerManager.getBackMagicCirclePos(boss, boss.subStep++);
                    boss.beamTelegraphs.add(new MagusEvokerState.BeamTelegraph(
                            origin.x, origin.y, origin.z,
                            target.getX(), target.getY() + 0.1D, target.getZ(), false, true, 18));
                }
                if (boss.subStep >= 10 && boss.beamTelegraphs.isEmpty() && boss.phaseTicks >= 52) {
                    boss.showBackMagicCircles = false;
                    boss.visibleCircleCount = 0;
                    if (target != null) {
                        Vec3 pos26 = findSafeLookPos(level, target, 26.0D);
                        moveWithTrail(boss, pos26.x, pos26.y, pos26.z);
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_WAVE3_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 60;
                }
                return true;
            }

            case F3_PAT_WAVE3_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 60) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_WAVE3_SLASH;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                    boss.hasDualSwords = true;
                }
                return true;
            }

            case F3_PAT_WAVE3_SLASH -> {
                if (boss.phaseTicks % 8 == 1 && boss.subStep < 3 && target != null) {
                    boss.subStep++;
                    Vec3 dir = new Vec3(target.getX() - boss.x, (target.getY() + 0.9D) - (boss.y + 1.2D), target.getZ() - boss.z)
                            .normalize().scale(1.15D);
                    boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                            MagusEvokerState.ProjectileKind.BLACK_WAVE,
                            boss.x, boss.y + 1.2D, boss.z, dir.x, dir.y, dir.z, 55));
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.4F, 0.5F);
                }
                if (boss.phaseTicks == 30 && target != null) {
                    double prevX = boss.x, prevY = boss.y + 1.1D, prevZ = boss.z;
                    teleportBehindPlayer(level, boss, target, 1.8D);
                    boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(
                            prevX, prevY, prevZ, boss.x, boss.y + 1.1D, boss.z, 22));
                    MagusPiercingDamage.applyFixedDamage(target, 10.0F, level);
                }
                if (boss.phaseTicks >= 45) {
                    boss.hasDualSwords = false;
                    if (target != null) {
                        double ang = RNG.nextDouble() * Math.PI * 2.0D;
                        moveWithTrail(boss,
                                target.getX() + Math.cos(ang) * 13.0D,
                                target.getY() + 5.0D,
                                target.getZ() + Math.sin(ang) * 13.0D);
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_Y5_CAST;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 120;
                }
                return true;
            }

            case F3_PAT_Y5_CAST -> {
                boss.castTicks++;
                if (boss.castTicks >= 120) {
                    boss.isCasting = false;
                    boss.castTicks = 0;
                    boss.isTimeStopped = true;
                    boss.forceThirdPerson = true;
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_TIMESTOP_DROP_KICK;
                    boss.phaseTicks = 0;
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.6F, 0.5F);
                }
                return true;
            }

            case F3_PAT_TIMESTOP_DROP_KICK -> {
                for (ServerPlayer p : level.players()) {
                    if (!MagusEvokerManager.isBossTarget(p)) continue;
                    p.setDeltaMovement(0.0D, 0.0D, 0.0D);
                    p.hurtMarked = true;
                }
                if (boss.phaseTicks == 50 && target != null) {
                    teleportBehindPlayer(level, boss, target, 1.8D);
                }
                if (boss.phaseTicks >= 60) {
                    boss.isTimeStopped = false;
                    if (target != null) {
                        // ドロップキックで8マスくらい吹っ飛ばす
                        Vec3 kick = new Vec3(target.getX() - boss.x, 0.0D, target.getZ() - boss.z).normalize();
                        target.setDeltaMovement(kick.x * 2.1D, 0.55D, kick.z * 2.1D);
                        target.hurtMarked = true;
                        MagusPiercingDamage.applyFixedDamage(target, 12.0F, level);
                        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.8F, 0.7F);
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_PAT_RAINBOW66;
                    boss.phaseTicks = 0;
                    boss.subStep = 0;
                }
                return true;
            }

            case F3_PAT_RAINBOW66 -> {
                // 0.1秒(2tick)間隔で虹色雷66連発
                if (boss.phaseTicks % 2 == 0 && boss.subStep < 66) {
                    boss.subStep++;
                    if (target != null) {
                        double rx = target.getX() + (RNG.nextDouble() - 0.5D) * 5.0D;
                        double rz = target.getZ() + (RNG.nextDouble() - 0.5D) * 5.0D;
                        dropRainbowLightning(level, rx, target.getY(), rz);
                    }
                }
                if (boss.phaseTicks == 20) {
                    boss.forceThirdPerson = false;
                }
                if (boss.subStep >= 66) {
                    boss.forceThirdPerson = false;
                    boss.phase = MagusEvokerState.AttackPhase.F3_ORIG_1_CROSS;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 24;
                }
                return true;
            }

            // ===== オリジナル技 x4 =====
            case F3_ORIG_1_CROSS -> {
                // 運命の鎖・四方十字斬
                if (boss.phaseTicks <= 24) {
                    boss.castTicks = boss.phaseTicks;
                } else if (boss.phaseTicks == 25 && target != null) {
                    boss.isCasting = false;
                    double tx = target.getX(), ty = target.getY() + 1.0D, tz = target.getZ();
                    boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(tx - 5, ty, tz, tx + 5, ty, tz, 18));
                    boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(tx, ty, tz - 5, tx, ty, tz + 5, 18));
                } else if (boss.phaseTicks >= 48) {
                    boss.phase = MagusEvokerState.AttackPhase.F3_ORIG_2_STAR;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 30;
                }
                return true;
            }

            case F3_ORIG_2_STAR -> {
                // 虚無の星辰：8方向へ2回スターオーブ拡散
                if (boss.phaseTicks <= 30) {
                    boss.castTicks = boss.phaseTicks;
                } else if (boss.phaseTicks == 31 || boss.phaseTicks == 45) {
                    boss.isCasting = false;
                    for (int i = 0; i < 8; i++) {
                        double ang = i * (Math.PI / 4.0D) + (boss.phaseTicks == 45 ? 0.39D : 0.0D);
                        boss.projectiles.add(new MagusEvokerState.ProjectileInstance(
                                MagusEvokerState.ProjectileKind.STAR_ORB,
                                boss.x, boss.y + 2.0D, boss.z,
                                Math.cos(ang) * 0.75D, -0.05D, Math.sin(ang) * 0.75D, 50));
                    }
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 0.7F);
                } else if (boss.phaseTicks >= 60) {
                    boss.phase = MagusEvokerState.AttackPhase.F3_ORIG_3_CLOCK;
                    boss.phaseTicks = 0;
                    boss.isCasting = true;
                    boss.castTicks = 0;
                    boss.castMaxTicks = 30;
                    boss.showStrikeWarning = true;
                    boss.strikeLocked = true;
                    if (target != null) {
                        boss.strikeX = target.getX();
                        boss.strikeY = target.getY();
                        boss.strikeZ = target.getZ();
                    }
                }
                return true;
            }

            case F3_ORIG_3_CLOCK -> {
                // 裁きの時針：足元魔法陣爆裂＋最大HP1減少
                if (boss.phaseTicks <= 30) {
                    boss.castTicks = boss.phaseTicks;
                } else {
                    boss.isCasting = false;
                    boss.showStrikeWarning = false;
                    boss.strikeLocked = false;
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.strikeX, boss.strikeY, boss.strikeZ, 1, 0, 0, 0, 0);
                    level.playSound(null, boss.strikeX, boss.strikeY, boss.strikeZ,
                            SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.6F);
                    for (ServerPlayer p : level.players()) {
                        if (!MagusEvokerManager.isBossTarget(p)) continue;
                        if (p.distanceToSqr(boss.strikeX, boss.strikeY, boss.strikeZ) <= 3.0D * 3.0D) {
                            MagusPiercingDamage.applyFixedDamage(p, 10.0F, level);
                            MagusPiercingDamage.applyMaxHealthReduction(p, 1.0F, 600L, level);
                        }
                    }
                    boss.phase = MagusEvokerState.AttackPhase.F3_ORIG_4_RUSH;
                    boss.phaseTicks = 0;
                    boss.hasDualSwords = true;
                }
                return true;
            }

            case F3_ORIG_4_RUSH -> {
                // 終焉の連閃：3連続神速TP斬撃
                if ((boss.phaseTicks == 15 || boss.phaseTicks == 30 || boss.phaseTicks == 45) && target != null) {
                    double px = boss.x, py = boss.y + 1.0D, pz = boss.z;
                    double ang = RNG.nextDouble() * Math.PI * 2.0D;
                    moveWithTrail(boss, target.getX() + Math.cos(ang) * 2.4D, target.getY(), target.getZ() + Math.sin(ang) * 2.4D);
                    boss.slashLines.add(new MagusEvokerState.DelayedSlashLine(px, py, pz, boss.x, boss.y + 1.0D, boss.z, 12));
                    level.playSound(null, boss.x, boss.y, boss.z,
                            SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.3F, 1.2F);
                }
                if (boss.phaseTicks >= 60) {
                    boss.hasDualSwords = false;
                    startNormalPattern(boss);
                }
                return true;
            }

            default -> {
                return false;
            }
        }
    }

    private static boolean isNormalPattern(MagusEvokerState.AttackPhase phase) {
        return switch (phase) {
            case F3_PAT_XSLASH_CAST, F3_PAT_XSLASH_CHARGE, F3_PAT_TP_BACK_CAST,
                    F3_PAT_ILLUSION_CAST, F3_PAT_ILLUSION_BEAM, F3_PAT_WAVE3_CAST,
                    F3_PAT_WAVE3_SLASH, F3_PAT_Y5_CAST, F3_PAT_TIMESTOP_DROP_KICK,
                    F3_PAT_RAINBOW66, F3_ORIG_1_CROSS, F3_ORIG_2_STAR,
                    F3_ORIG_3_CLOCK, F3_ORIG_4_RUSH -> true;
            default -> false;
        };
    }

    private static void resetForSpecial(MagusEvokerState boss) {
        boss.isCasting = false;
        boss.castTicks = 0;
        boss.hasDualSwords = false;
        boss.hasRightHandAxe = false;
        boss.hasRedAxe = false;
        boss.hasBow = false;
        boss.showBackMagicCircles = false;
        boss.showStrikeWarning = false;
        boss.isTimeStopped = false;
        boss.forceThirdPerson = false;
    }

    private static void startNormalPattern(MagusEvokerState boss) {
        boss.phase = MagusEvokerState.AttackPhase.F3_PAT_XSLASH_CAST;
        boss.phaseTicks = 0;
        boss.isCasting = true;
        boss.castTicks = 0;
        boss.castMaxTicks = 20;
    }

    private static void moveWithTrail(MagusEvokerState boss, double nx, double ny, double nz) {
        double ox = boss.x, oy = boss.y, oz = boss.z;
        boss.dashTrails.add(new MagusEvokerState.DashTrailInstance(ox, oy + 1.0D, oz, nx, ny + 1.0D, nz));
        // 点と点の間を補完する中間残像を配置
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

    private static void spawnAfterimage(MagusEvokerState boss, int maxAgeTicks, boolean isIllusion) {
        boss.afterimages.add(new MagusEvokerState.AfterimageInstance(
                boss.x, boss.y, boss.z, boss.yaw, maxAgeTicks, isIllusion));
    }

    private static void teleportBehindPlayer(ServerLevel level, MagusEvokerState boss, ServerPlayer target, double dist) {
        double rad = Math.toRadians(target.getYRot());
        double nx = target.getX() + Math.sin(rad) * dist;
        double nz = target.getZ() - Math.cos(rad) * dist;
        double ny = findGroundY(level, nx, target.getY(), nz);
        moveWithTrail(boss, nx, ny, nz);
        level.playSound(null, nx, ny, nz,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.2F);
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
            if (level.getBlockState(foot).getCollisionShape(level, foot).isEmpty()
                    && level.getBlockState(foot.above()).getCollisionShape(level, foot.above()).isEmpty()) {
                return new Vec3(tx, ty, tz);
            }
        }
        return new Vec3(player.getX(), player.getY(), player.getZ());
    }

    private static void spawnObsidianWall(ServerLevel level, MagusEvokerState boss, ServerPlayer target) {
        double dx = target.getX() - boss.x;
        double dz = target.getZ() - boss.z;
        double len = Math.max(0.1D, Math.hypot(dx, dz));
        double fx = dx / len;
        double fz = dz / len;
        double rx = -fz;
        double rz = fx;

        double baseX = boss.x + fx * 2.2D;
        double baseZ = boss.z + fz * 2.2D;
        long expire = level.getGameTime() + 200L; // 10秒後

        for (int w = -3; w <= 3; w++) {
            for (int h = 0; h < 3; h++) {
                BlockPos pos = BlockPos.containing(baseX + rx * w, boss.y + h, baseZ + rz * w);
                if (level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
                    boss.tempBlocks.add(new MagusEvokerState.TempBlockEntry(pos, expire));
                }
            }
        }
    }

    private static void destroyTempWall(ServerLevel level, MagusEvokerState boss) {
        for (MagusEvokerState.TempBlockEntry entry : boss.tempBlocks) {
            if (level.getBlockState(entry.pos).is(Blocks.OBSIDIAN)) {
                level.destroyBlock(entry.pos, false);
            }
        }
        boss.tempBlocks.clear();
    }

    private static void dropRainbowLightning(ServerLevel level, double sx, double sy, double sz) {
        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.DIMENSION.with(level::dimension),
                new MagusLightningPacket(sx, sy, sz)
        );
        level.playSound(null, sx, sy, sz,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.2F, 1.15F);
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

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1.0E-6D) return p.distanceTo(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / lenSq, 0.0D, 1.0D);
        return p.distanceTo(a.add(ab.scale(t)));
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
        return Math.abs(surfaceY - currentY) <= 12.0D ? surfaceY : currentY;
    }

    private static float rotlerp(float angle, float target, float maxIncrease) {
        float f = Mth.wrapDegrees(target - angle);
        if (f > maxIncrease) f = maxIncrease;
        if (f < -maxIncrease) f = -maxIncrease;
        return angle + f;
    }
}
