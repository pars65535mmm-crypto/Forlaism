package com.tyami.forlaism.magusevoker;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 非Entityボス「アポスタシア」のサーバー側状態。
 * 第一形態（HP 70%以上）: -聖者を裁きし者- アポスタシア
 * 第二形態（HP 70%未満〜30%以上）: -愚者を定めし者- アポスタシア
 */
public final class MagusEvokerState {

    public static final String BOSS_NAME_FORM1 = "-聖者を裁きし者- アポスタシア";
    public static final String BOSS_NAME_FORM2 = "-愚者を定めし者- アポスタシア";
    public static final String BOSS_NAME_FORM3 = "-運命に囚われた者- アポスタシア";
    public static final String BOSS_NAME_FORM4 = "-何者にも成れなかった者- アポスタシア";
    public static final float MAX_HP = 256.0F;
    public static final float PHASE2_ENTER_HP = MAX_HP * 0.7F; // 179.2F
    public static final float PHASE3_ENTER_HP = MAX_HP * 0.3F; // 76.8F
    public static final float PHASE4_ENTER_HP = MAX_HP * 0.05F; // 12.8F (HP5%以下で最終形態)
    public static final float MAX_DAMAGE_PER_HIT = 1.0F;
    public static final int HIT_COOLDOWN_TICKS = 5;

    public static final int CAST_DURATION_TICKS = 60;
    public static final int LOCK_TICK = 45;
    public static final double LIGHTNING_RADIUS = 2.2D;

    public static final double HIT_HALF_WIDTH = 0.5D;
    public static final double HIT_HEIGHT = 2.15D;

    public enum AttackPhase {
        IDLE,
        // ===== 第一形態 =====
        LOOP_LIGHTNING_CAST,
        FANG_CAST,
        FANG_CHASE,
        P1_AXE_GRAB_LIGHTNING,
        P1_AXE_BARRAGE_CAST,
        P1_AXE_BARRAGE_FIRE,
        P1_AXE_THROW_WAIT,
        P2_BH_CAST,
        P2_BH_ACTIVE,
        P3_BEAM_CAST,
        P3_BEAM_FIRE,
        P3_VINDICATOR_CAST,
        P3_VINDICATOR_SHIELD,

        // ===== 第二形態移行演出 =====
        F2_TRANSITION_RISE,
        F2_TRANSITION_METEOR,
        F2_TRANSITION_ARENA_CAST,
        F2_TRANSITION_CHAOS_LIGHTNING,
        F2_INTRO_SKY_RAIN_CAST,
        F2_INTRO_SKY_RAIN_ACTIVE,
        F2_INTRO_FLAME_WALL_CAST,
        F2_INTRO_FLAME_WALL_ACTIVE,
        F2_INTRO_SPIN_CAST,
        F2_INTRO_SPIN_ACTIVE,
        F2_INTRO_BACK3_CAST,

        // ===== 第二形態パターンループ =====
        F2_PAT_SPIKE_CAST,
        F2_PAT_HOMING_FLAME_CAST,
        F2_PAT_HOMING_FLAME_ACTIVE,
        F2_PAT_WITHER_SKELETON_CAST,
        F2_PAT_WITHER_SKELETON_SHIELD,
        F2_PAT_GIANT_AXE_CAST,
        F2_PAT_CLOSING_BEAM_CAST,
        F2_PAT_CLOSING_BEAM_ACTIVE,
        F2_PAT_SKULL_CAST,
        F2_PAT_SKULL_FIRE,
        F2_PAT_FIRE_BEAM40_CAST,
        F2_PAT_FIRE_BEAM40_FIRE,
        F2_PAT_LIGHTNING3_CAST,
        F2_PAT_LIGHTNING3_ACTIVE,
        F2_PAT_TOME_CAST,
        F2_PAT_TOME_FIRE,
        F2_PAT_TIMESTOP_CAST,
        F2_PAT_TIMESTOP_ACTIVE,

        // ===== 第三形態移行演出 =====
        F3_TRANSITION_RISE,
        F3_TRANSITION_CIRCLES,
        F3_TRANSITION_CHARGE,
        F3_TRANSITION_LASER,
        F3_TRANSITION_FALL,

        // ===== 第三形態 特殊行動 =====
        F3_SPEC_FAR_BEAM,
        F3_SPEC_SHIELD_BREAK,
        F3_SPEC_CLOSE_WALL,

        // ===== 第三形態 通常パターン + オリジナル4種 =====
        F3_PAT_XSLASH_CAST,
        F3_PAT_XSLASH_CHARGE,
        F3_PAT_TP_BACK_CAST,
        F3_PAT_ILLUSION_CAST,
        F3_PAT_ILLUSION_BEAM,
        F3_PAT_WAVE3_CAST,
        F3_PAT_WAVE3_SLASH,
        F3_PAT_Y5_CAST,
        F3_PAT_TIMESTOP_DROP_KICK,
        F3_PAT_RAINBOW66,
        F3_ORIG_1_CROSS,
        F3_ORIG_2_STAR,
        F3_ORIG_3_CLOCK,
        F3_ORIG_4_RUSH,

        // ===== 最終形態（第四形態） =====
        F4_TRANSITION_DIALOG,
        F4_ENDURANCE_MAIN,
        F4_BARRIER_BROKEN,
        F4_ENDING_DEFEAT
    }

    public enum ProjectileKind {
        AXE,
        BIG_AXE,
        FIREBALL,
        BEAM,
        FIRE_BEAM,
        METEOR,
        WITHER_SKULL,
        HOMING_FLAME,
        BOOK_LASER,
        ARROW,
        BLACK_X_SLASH,
        BLACK_WAVE,
        BLACK_BEAM,
        STAR_ORB,
        THROWN_SWORD,
        METEOR_SHARD
    }

    public static final class FangInstance {
        public final double x, y, z;
        public int ageTicks;
        public final int maxAgeTicks = 22;
        public boolean damaged = false;

        public FangInstance(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static final class BeamTelegraph {
        public final double startX, startY, startZ;
        public final double targetX, targetY, targetZ;
        public final boolean fireAttributed;
        public int ageTicks;
        public final int triggerTicks;

        public boolean damaged = false;
        public final boolean reducesMaxHp;

        public BeamTelegraph(double startX, double startY, double startZ,
                             double targetX, double targetY, double targetZ,
                             boolean fireAttributed, int triggerTicks) {
            this(startX, startY, startZ, targetX, targetY, targetZ, fireAttributed, false, triggerTicks);
        }

        public BeamTelegraph(double startX, double startY, double startZ,
                             double targetX, double targetY, double targetZ,
                             boolean fireAttributed, boolean reducesMaxHp, int triggerTicks) {
            this.startX = startX;
            this.startY = startY;
            this.startZ = startZ;
            this.targetX = targetX;
            this.targetY = targetY;
            this.targetZ = targetZ;
            this.fireAttributed = fireAttributed;
            this.reducesMaxHp = reducesMaxHp;
            this.triggerTicks = triggerTicks;
        }
    }

    public static final class ProjectileInstance {
        public final UUID id = UUID.randomUUID();
        public final ProjectileKind kind;
        public double x, y, z;
        public double startX, startY, startZ;
        public double vx, vy, vz;
        public int ageTicks;
        public int maxAgeTicks;
        public boolean isHoming;
        public boolean frozen;
        public double pendingVx, pendingVy, pendingVz;

        public ProjectileInstance(ProjectileKind kind, double x, double y, double z,
                                  double vx, double vy, double vz, int maxAgeTicks) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.startX = x;
            this.startY = y;
            this.startZ = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.maxAgeTicks = maxAgeTicks;
        }
    }

    public static final class BlackHoleInstance {
        public final double x, y, z;
        public int remainingTicks;
        public final int maxTicks;

        public BlackHoleInstance(double x, double y, double z, int maxTicks) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.remainingTicks = maxTicks;
            this.maxTicks = maxTicks;
        }
    }

    public static final class ObsidianSpikeInstance {
        public final double x, y, z;
        public int ageTicks;
        public final int maxAgeTicks = 45;

        public ObsidianSpikeInstance(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static final class FlameWallInstance {
        public double x, y, z;
        public final double dirX, dirZ;
        public int ageTicks;
        public final int maxAgeTicks = 60;

        public FlameWallInstance(double x, double y, double z, double dirX, double dirZ) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dirX = dirX;
            this.dirZ = dirZ;
        }
    }

    public static final class ClosingBeamSet {
        public final double centerX, centerY, centerZ;
        public double currentRadius;
        public final double startRadius = 11.0D;
        public int ageTicks;
        public final int maxAgeTicks = 80;

        public ClosingBeamSet(double centerX, double centerY, double centerZ) {
            this.centerX = centerX;
            this.centerY = centerY;
            this.centerZ = centerZ;
            this.currentRadius = startRadius;
        }
    }

    public static final class AfterimageInstance {
        public final double x, y, z;
        public final float yaw;
        public int ageTicks;
        public final int maxAgeTicks;
        public final boolean isIllusion;

        public AfterimageInstance(double x, double y, double z, float yaw, int maxAgeTicks, boolean isIllusion) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.maxAgeTicks = maxAgeTicks;
            this.isIllusion = isIllusion;
        }
    }

    public static final class DelayedSlashLine {
        public final double x1, y1, z1, x2, y2, z2;
        public int ageTicks;
        public final int triggerTicks;

        public DelayedSlashLine(double x1, double y1, double z1, double x2, double y2, double z2, int triggerTicks) {
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.x2 = x2;
            this.y2 = y2;
            this.z2 = z2;
            this.triggerTicks = triggerTicks;
        }
    }

    public static final class TempBlockEntry {
        public final net.minecraft.core.BlockPos pos;
        public final long expireGameTime;

        public TempBlockEntry(net.minecraft.core.BlockPos pos, long expireGameTime) {
            this.pos = pos;
            this.expireGameTime = expireGameTime;
        }
    }

    public static final class DashTrailInstance {
        public final double x1, y1, z1, x2, y2, z2;
        public int ageTicks;
        public final int maxAgeTicks = 10;

        public DashTrailInstance(double x1, double y1, double z1, double x2, double y2, double z2) {
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.x2 = x2;
            this.y2 = y2;
            this.z2 = z2;
        }
    }

    public final UUID id;
    public final ResourceKey<Level> dimension;

    public int form = 1; // 1: 第一形態, 2: 第二形態
    public double x, y, z;
    public float yaw, headYaw;
    public float hp;
    public float virtualShieldHp = 0.0F;
    public int invulnerableTicks;
    public int tickCount;

    public AttackPhase phase = AttackPhase.LOOP_LIGHTNING_CAST;
    public int phaseTicks = 0;
    public int subStep = 0;
    public int subTicks = 0;
    public int lastPatternIndex = -1;

    public boolean isCasting = false;
    public int castTicks = 0;
    public int castMaxTicks = CAST_DURATION_TICKS;
    public boolean showStrikeWarning = false;
    public double strikeX, strikeY, strikeZ;
    public boolean strikeLocked = false;

    public boolean hasRightHandAxe = false;
    public boolean hasGiantAxe = false;
    public float giantAxeSwingProgress = 0.0F;
    public boolean isShielded = false;
    public boolean isRedGlowing = false;
    public boolean showBackMagicCircles = false;
    public int visibleCircleCount = 0;
    public boolean showSkyMagicCircle = false;
    public boolean showFrontMagicCircle = false;
    public double skyCircleX, skyCircleY, skyCircleZ;

    public boolean showGiantBook = false;
    public float bookOpenAmount = 0.0F;
    public double bookX, bookY, bookZ;
    public float bookYaw, bookPitch;
    public boolean isTimeStopped = false;

    // 第三形態固有フィールド
    public boolean isBlackShield = false;
    public int circle4Mask = 0;
    public float circle4SpinAngle = 0.0F;
    public float circle4ConvergeProgress = 0.0F;
    public boolean showGiantLaser = false;
    public float laserChargeProgress = 0.0F;
    public boolean hasDualSwords = false;
    public boolean hasRedAxe = false;
    public boolean hasBow = false;
    public boolean forceThirdPerson = false;
    public int closeStayTicks = 0;
    public int shieldReactionCooldown = 0;
    public double savedTargetX, savedTargetY, savedTargetZ;
    public int savedPatternIndex = 0;

    // 最終形態固有フィールド
    public boolean isBwShield = false;
    public boolean isInfiniteBarrier = false;
    public boolean barrierBroken = false;
    public boolean isSilentInvuln = false;
    public boolean hasRightSwordLeftBook = false;
    public boolean forceOverheadCamera = false;
    public int enduranceStep = 0;
    public int enduranceTicks = 0;
    public double circleAngle = 0.0D;
    public final List<double[]> pillarCoords = new ArrayList<>();
    public double chargeDirX, chargeDirZ;
    public boolean chargeHit = false;
    public double meteorCenterX, meteorCenterY, meteorCenterZ;
    public double jumpVelY = 0.0D;

    public final List<AfterimageInstance> afterimages = new ArrayList<>();
    public final List<DelayedSlashLine> slashLines = new ArrayList<>();
    public final List<TempBlockEntry> tempBlocks = new ArrayList<>();
    public final List<DashTrailInstance> dashTrails = new ArrayList<>();

    public double fangCurX, fangCurY, fangCurZ;
    public double transitionBaseY;
    public int dialogIndex = 0;

    public final List<UUID> summonedMinions = new ArrayList<>();
    public final List<FangInstance> fangs = new ArrayList<>();
    public final List<BeamTelegraph> beamTelegraphs = new ArrayList<>();
    public final List<ProjectileInstance> projectiles = new ArrayList<>();
    public final List<ObsidianSpikeInstance> obsidianSpikes = new ArrayList<>();
    public FlameWallInstance flameWall = null;
    public ClosingBeamSet closingBeamSet = null;
    public BlackHoleInstance blackHole = null;

    public UUID targetPlayerId;

    public MagusEvokerState(UUID id, ResourceKey<Level> dimension, double x, double y, double z, float yaw) {
        this.id = id;
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.headYaw = yaw;
        this.hp = MAX_HP;
        this.strikeX = x;
        this.strikeY = y;
        this.strikeZ = z;
        this.isCasting = true;
        this.showStrikeWarning = true;
        this.castMaxTicks = CAST_DURATION_TICKS;
    }

    public String getCurrentTitle() {
        if (form >= 4) return BOSS_NAME_FORM4;
        if (form >= 3) return BOSS_NAME_FORM3;
        return form >= 2 ? BOSS_NAME_FORM2 : BOSS_NAME_FORM1;
    }

    public AABB getBoundingBox() {
        return new AABB(
                x - HIT_HALF_WIDTH, y, z - HIT_HALF_WIDTH,
                x + HIT_HALF_WIDTH, y + HIT_HEIGHT, z + HIT_HALF_WIDTH
        );
    }

    public Snapshot createSnapshot() {
        return new Snapshot(form, x, y, z, yaw, headYaw, hp, virtualShieldHp, invulnerableTicks, tickCount,
                phase, phaseTicks, subStep, subTicks, isCasting, castTicks, castMaxTicks,
                showStrikeWarning, strikeX, strikeY, strikeZ, strikeLocked,
                hasRightHandAxe, hasGiantAxe, isShielded, isRedGlowing,
                showBackMagicCircles, visibleCircleCount, showSkyMagicCircle, showFrontMagicCircle);
    }

    public void restoreFrom(Snapshot s) {
        this.form = s.form;
        this.x = s.x;
        this.y = s.y;
        this.z = s.z;
        this.yaw = s.yaw;
        this.headYaw = s.headYaw;
        this.hp = s.hp;
        this.virtualShieldHp = s.virtualShieldHp;
        this.invulnerableTicks = s.invulnerableTicks;
        this.tickCount = s.tickCount;
        this.phase = s.phase;
        this.phaseTicks = s.phaseTicks;
        this.subStep = s.subStep;
        this.subTicks = s.subTicks;
        this.isCasting = s.isCasting;
        this.castTicks = s.castTicks;
        this.castMaxTicks = s.castMaxTicks;
        this.showStrikeWarning = s.showStrikeWarning;
        this.strikeX = s.strikeX;
        this.strikeY = s.strikeY;
        this.strikeZ = s.strikeZ;
        this.strikeLocked = s.strikeLocked;
        this.hasRightHandAxe = s.hasRightHandAxe;
        this.hasGiantAxe = s.hasGiantAxe;
        this.isShielded = s.isShielded;
        this.isRedGlowing = s.isRedGlowing;
        this.showBackMagicCircles = s.showBackMagicCircles;
        this.visibleCircleCount = s.visibleCircleCount;
        this.showSkyMagicCircle = s.showSkyMagicCircle;
        this.showFrontMagicCircle = s.showFrontMagicCircle;
    }

    public record Snapshot(
            int form, double x, double y, double z,
            float yaw, float headYaw,
            float hp, float virtualShieldHp, int invulnerableTicks, int tickCount,
            AttackPhase phase, int phaseTicks, int subStep, int subTicks,
            boolean isCasting, int castTicks, int castMaxTicks,
            boolean showStrikeWarning, double strikeX, double strikeY, double strikeZ, boolean strikeLocked,
            boolean hasRightHandAxe, boolean hasGiantAxe, boolean isShielded, boolean isRedGlowing,
            boolean showBackMagicCircles, int visibleCircleCount,
            boolean showSkyMagicCircle, boolean showFrontMagicCircle
    ) {}
}
