package com.tyami.forlaism.magusevoker;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * クライアント側で保持するアポスタシアの描画・レイキャスト用状態。
 */
public final class MagusClientState {

    public static final class ClientBoss {
        public final UUID id;
        public final String dimension;
        public final int form;
        public final double x, y, z;
        public final float yaw, headYaw;
        public final float hp, maxHp, virtualShieldHp;
        public final int invulnerableTicks, tickCount;
        public final boolean isCasting;
        public final int castTicks, castMaxTicks;
        public final boolean showStrikeWarning;
        public final double strikeX, strikeY, strikeZ;
        public final boolean strikeLocked;
        public final boolean hasRightHandAxe, hasGiantAxe;
        public final float giantAxeSwingProgress;
        public final boolean isShielded, isRedGlowing;
        public final boolean showBackMagicCircles;
        public final int visibleCircleCount;
        public final boolean showSkyMagicCircle;
        public final double skyCircleX, skyCircleY, skyCircleZ;
        public final boolean showFrontMagicCircle;
        public final boolean showGiantBook;
        public final float bookOpenAmount;
        public final double bookX, bookY, bookZ;
        public final float bookYaw, bookPitch;
        public final boolean isTimeStopped;
        public final boolean isBlackShield;
        public final int circle4Mask;
        public final float circle4SpinAngle, circle4ConvergeProgress;
        public final boolean showGiantLaser;
        public final float laserChargeProgress;
        public final boolean hasDualSwords, hasRedAxe, hasBow, forceThirdPerson;
        public final boolean isBwShield, isInfiniteBarrier, hasRightSwordLeftBook, forceOverheadCamera;
        public final List<MagusSyncPacket.FangEntry> fangs;
        public final List<MagusSyncPacket.TelegraphEntry> telegraphs;
        public final List<MagusSyncPacket.ProjectileEntry> projectiles;
        public final List<MagusSyncPacket.SpikeEntry> spikes;
        public final List<MagusSyncPacket.AfterimageEntry> afterimages;
        public final List<MagusSyncPacket.SlashLineEntry> slashLines;
        public final List<MagusSyncPacket.DashTrailEntry> dashTrails;
        public final MagusSyncPacket.BlackHoleEntry blackHole;
        public final MagusSyncPacket.FlameWallEntry flameWall;
        public final MagusSyncPacket.ClosingBeamEntry closingBeam;

        public ClientBoss(String dimension, MagusSyncPacket.Entry e) {
            this.id = e.id();
            this.dimension = dimension;
            this.form = e.form();
            this.x = e.x();
            this.y = e.y();
            this.z = e.z();
            this.yaw = e.yaw();
            this.headYaw = e.headYaw();
            this.hp = e.hp();
            this.maxHp = e.maxHp();
            this.virtualShieldHp = e.virtualShieldHp();
            this.invulnerableTicks = e.invulnerableTicks();
            this.tickCount = e.tickCount();
            this.isCasting = e.isCasting();
            this.castTicks = e.castTicks();
            this.castMaxTicks = Math.max(1, e.castMaxTicks());
            this.showStrikeWarning = e.showStrikeWarning();
            this.strikeX = e.strikeX();
            this.strikeY = e.strikeY();
            this.strikeZ = e.strikeZ();
            this.strikeLocked = e.strikeLocked();
            this.hasRightHandAxe = e.hasRightHandAxe();
            this.hasGiantAxe = e.hasGiantAxe();
            this.giantAxeSwingProgress = e.giantAxeSwingProgress();
            this.isShielded = e.isShielded();
            this.isRedGlowing = e.isRedGlowing();
            this.showBackMagicCircles = e.showBackMagicCircles();
            this.visibleCircleCount = e.visibleCircleCount();
            this.showSkyMagicCircle = e.showSkyMagicCircle();
            this.skyCircleX = e.skyCircleX();
            this.skyCircleY = e.skyCircleY();
            this.skyCircleZ = e.skyCircleZ();
            this.showFrontMagicCircle = e.showFrontMagicCircle();
            this.showGiantBook = e.showGiantBook();
            this.bookOpenAmount = e.bookOpenAmount();
            this.bookX = e.bookX();
            this.bookY = e.bookY();
            this.bookZ = e.bookZ();
            this.bookYaw = e.bookYaw();
            this.bookPitch = e.bookPitch();
            this.isTimeStopped = e.isTimeStopped();
            this.isBlackShield = e.isBlackShield();
            this.circle4Mask = e.circle4Mask();
            this.circle4SpinAngle = e.circle4SpinAngle();
            this.circle4ConvergeProgress = e.circle4ConvergeProgress();
            this.showGiantLaser = e.showGiantLaser();
            this.laserChargeProgress = e.laserChargeProgress();
            this.hasDualSwords = e.hasDualSwords();
            this.hasRedAxe = e.hasRedAxe();
            this.hasBow = e.hasBow();
            this.forceThirdPerson = e.forceThirdPerson();
            this.isBwShield = e.isBwShield();
            this.isInfiniteBarrier = e.isInfiniteBarrier();
            this.hasRightSwordLeftBook = e.hasRightSwordLeftBook();
            this.forceOverheadCamera = e.forceOverheadCamera();
            this.fangs = e.fangs();
            this.telegraphs = e.telegraphs();
            this.projectiles = e.projectiles();
            this.spikes = e.spikes();
            this.afterimages = e.afterimages();
            this.slashLines = e.slashLines();
            this.dashTrails = e.dashTrails();
            this.blackHole = e.blackHole();
            this.flameWall = e.flameWall();
            this.closingBeam = e.closingBeam();
        }

        public String getTitle() {
            if (form >= 4) return MagusEvokerState.BOSS_NAME_FORM4;
            if (form >= 3) return MagusEvokerState.BOSS_NAME_FORM3;
            return form >= 2 ? MagusEvokerState.BOSS_NAME_FORM2 : MagusEvokerState.BOSS_NAME_FORM1;
        }

        public AABB getBoundingBox() {
            return new AABB(
                    x - MagusEvokerState.HIT_HALF_WIDTH, y, z - MagusEvokerState.HIT_HALF_WIDTH,
                    x + MagusEvokerState.HIT_HALF_WIDTH, y + MagusEvokerState.HIT_HEIGHT, z + MagusEvokerState.HIT_HALF_WIDTH
            );
        }
    }

    public static final class LightningEffect {
        public final double x, y, z;
        public final boolean isBlack;
        public final long startTimeMs;
        public final long seed;
        public static final long DURATION_MS = 650L;

        public LightningEffect(double x, double y, double z, boolean isBlack, long seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.isBlack = isBlack;
            this.startTimeMs = System.currentTimeMillis();
            this.seed = seed;
        }

        public float getProgress() {
            return Math.min(1.0F, (System.currentTimeMillis() - startTimeMs) / (float) DURATION_MS);
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - startTimeMs >= DURATION_MS;
        }
    }

    private static final List<ClientBoss> BOSSES = new CopyOnWriteArrayList<>();
    private static final List<LightningEffect> LIGHTNINGS = new CopyOnWriteArrayList<>();

    private MagusClientState() {}

    /**
     * 同期パケットで描画一覧を更新する。
     *
     * 前に「BOSSES.clear() → 受信分を追加」だったため、何らかの理由で空パケットが
     * 1枚でも届くとボスが丸ごと消えていた。今は「消すべきID」が明示された時だけ
     * 削除し、それ以外は最後の状態を維持する。ディメンション違いの古い状態は
     * 次回の同期で破棄される。
     */
    public static void updateBosses(String dimensionId, List<MagusSyncPacket.Entry> entries,
                                    List<UUID> removedIds) {
        BOSSES.removeIf(b -> !b.dimension.equals(dimensionId) || removedIds.contains(b.id));
        for (MagusSyncPacket.Entry e : entries) {
            UUID id = e.id();
            BOSSES.removeIf(b -> b.id.equals(id));
            BOSSES.add(new ClientBoss(dimensionId, e));
        }
    }

    public static List<ClientBoss> getBosses() {
        return BOSSES;
    }

    public static void addLightning(double x, double y, double z, boolean isBlack) {
        LIGHTNINGS.add(new LightningEffect(x, y, z, isBlack, System.nanoTime()));
    }

    public static List<LightningEffect> getLightnings() {
        LIGHTNINGS.removeIf(LightningEffect::isExpired);
        return LIGHTNINGS;
    }

    public static void clear() {
        BOSSES.clear();
        LIGHTNINGS.clear();
    }

    public static ClientBoss raycastBoss(Vec3 eyePos, Vec3 lookVec, double reach) {
        Vec3 end = eyePos.add(lookVec.scale(reach));
        ClientBoss closest = null;
        double closestDistSq = Double.MAX_VALUE;

        for (ClientBoss boss : BOSSES) {
            AABB box = boss.getBoundingBox().inflate(0.15D);
            Optional<Vec3> hit = box.clip(eyePos, end);
            if (hit.isPresent()) {
                double d = eyePos.distanceToSqr(hit.get());
                if (d < closestDistSq) {
                    closestDistSq = d;
                    closest = boss;
                }
            }
        }
        return closest;
    }
}
