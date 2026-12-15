package com.tyami.forlaism.magusevoker;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public class MagusSyncPacket {

    public record FangEntry(double x, double y, double z, int ageTicks) {}

    public record TelegraphEntry(
            double startX, double startY, double startZ,
            double targetX, double targetY, double targetZ,
            boolean fireAttributed, int ageTicks, int triggerTicks
    ) {}

    public record ProjectileEntry(
            MagusEvokerState.ProjectileKind kind,
            double x, double y, double z,
            double startX, double startY, double startZ,
            double vx, double vy, double vz,
            int ageTicks
    ) {}

    public record BlackHoleEntry(double x, double y, double z, int remainingTicks, int maxTicks) {}

    public record SpikeEntry(double x, double y, double z, int ageTicks) {}

    public record FlameWallEntry(double x, double y, double z, double dirX, double dirZ, int ageTicks) {}

    public record ClosingBeamEntry(double centerX, double centerY, double centerZ, double currentRadius, int ageTicks) {}

    public record Entry(
            UUID id,
            int form,
            double x, double y, double z,
            float yaw, float headYaw,
            float hp, float maxHp, float virtualShieldHp,
            int invulnerableTicks, int tickCount,
            boolean isCasting, int castTicks, int castMaxTicks,
            boolean showStrikeWarning, double strikeX, double strikeY, double strikeZ, boolean strikeLocked,
            boolean hasRightHandAxe, boolean hasGiantAxe, float giantAxeSwingProgress,
            boolean isShielded, boolean isRedGlowing,
            boolean showBackMagicCircles, int visibleCircleCount,
            boolean showSkyMagicCircle, double skyCircleX, double skyCircleY, double skyCircleZ,
            boolean showFrontMagicCircle,
            boolean showGiantBook, float bookOpenAmount, double bookX, double bookY, double bookZ,
            float bookYaw, float bookPitch, boolean isTimeStopped,
            List<FangEntry> fangs,
            List<TelegraphEntry> telegraphs,
            List<ProjectileEntry> projectiles,
            List<SpikeEntry> spikes,
            BlackHoleEntry blackHole,
            FlameWallEntry flameWall,
            ClosingBeamEntry closingBeam
    ) {}

    /** このパケットが対象とするディメンション（文字列ID）。 */
    private final String dimensionId;

    private final List<Entry> entries;

    /** 明示的に削除されたボスID。空パケットでもこれだけで消す。 */
    private final List<UUID> removedIds;

    public MagusSyncPacket(String dimensionId, List<Entry> entries, List<UUID> removedIds) {
        this.dimensionId = dimensionId;
        this.entries = entries;
        this.removedIds = removedIds;
    }

    public MagusSyncPacket(FriendlyByteBuf buf) {
        this.dimensionId = buf.readUtf();
        int removedCount = buf.readVarInt();
        this.removedIds = new ArrayList<>(removedCount);
        for (int i = 0; i < removedCount; i++) {
            this.removedIds.add(buf.readUUID());
        }
        int size = buf.readVarInt();
        this.entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            UUID id = buf.readUUID();
            int form = buf.readVarInt();
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float yaw = buf.readFloat();
            float headYaw = buf.readFloat();
            float hp = buf.readFloat();
            float maxHp = buf.readFloat();
            float vShield = buf.readFloat();
            int invuln = buf.readVarInt();
            int tickCount = buf.readVarInt();
            boolean isCasting = buf.readBoolean();
            int castTicks = buf.readVarInt();
            int castMaxTicks = buf.readVarInt();
            boolean showWarning = buf.readBoolean();
            double sx = buf.readDouble();
            double sy = buf.readDouble();
            double sz = buf.readDouble();
            boolean locked = buf.readBoolean();
            boolean hasAxe = buf.readBoolean();
            boolean hasGiantAxe = buf.readBoolean();
            float swingProg = buf.readFloat();
            boolean shielded = buf.readBoolean();
            boolean redGlow = buf.readBoolean();
            boolean showCircles = buf.readBoolean();
            int circleCount = buf.readVarInt();
            boolean showSky = buf.readBoolean();
            double skyX = buf.readDouble();
            double skyY = buf.readDouble();
            double skyZ = buf.readDouble();
            boolean showFront = buf.readBoolean();
            boolean showBook = buf.readBoolean();
            float bookOpen = buf.readFloat();
            double bx = buf.readDouble();
            double by = buf.readDouble();
            double bz = buf.readDouble();
            float bYaw = buf.readFloat();
            float bPitch = buf.readFloat();
            boolean timeStop = buf.readBoolean();

            int fangCount = buf.readVarInt();
            List<FangEntry> fangs = new ArrayList<>(fangCount);
            for (int f = 0; f < fangCount; f++) {
                fangs.add(new FangEntry(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt()));
            }

            int teleCount = buf.readVarInt();
            List<TelegraphEntry> telegraphs = new ArrayList<>(teleCount);
            for (int t = 0; t < teleCount; t++) {
                telegraphs.add(new TelegraphEntry(
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readBoolean(), buf.readVarInt(), buf.readVarInt()
                ));
            }

            int projCount = buf.readVarInt();
            List<ProjectileEntry> projs = new ArrayList<>(projCount);
            for (int p = 0; p < projCount; p++) {
                MagusEvokerState.ProjectileKind kind = buf.readEnum(MagusEvokerState.ProjectileKind.class);
                projs.add(new ProjectileEntry(
                        kind,
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readVarInt()
                ));
            }

            int spikeCount = buf.readVarInt();
            List<SpikeEntry> spikes = new ArrayList<>(spikeCount);
            for (int s = 0; s < spikeCount; s++) {
                spikes.add(new SpikeEntry(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt()));
            }

            BlackHoleEntry bh = buf.readBoolean()
                    ? new BlackHoleEntry(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt())
                    : null;

            FlameWallEntry fw = buf.readBoolean()
                    ? new FlameWallEntry(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt())
                    : null;

            ClosingBeamEntry cb = buf.readBoolean()
                    ? new ClosingBeamEntry(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt())
                    : null;

            entries.add(new Entry(id, form, x, y, z, yaw, headYaw, hp, maxHp, vShield, invuln, tickCount,
                    isCasting, castTicks, castMaxTicks, showWarning, sx, sy, sz, locked,
                    hasAxe, hasGiantAxe, swingProg, shielded, redGlow,
                    showCircles, circleCount, showSky, skyX, skyY, skyZ, showFront,
                    showBook, bookOpen, bx, by, bz, bYaw, bPitch, timeStop,
                    fangs, telegraphs, projs, spikes, bh, fw, cb));
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(dimensionId);
        buf.writeVarInt(removedIds.size());
        for (UUID id : removedIds) {
            buf.writeUUID(id);
        }
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeUUID(e.id());
            buf.writeVarInt(e.form());
            buf.writeDouble(e.x());
            buf.writeDouble(e.y());
            buf.writeDouble(e.z());
            buf.writeFloat(e.yaw());
            buf.writeFloat(e.headYaw());
            buf.writeFloat(e.hp());
            buf.writeFloat(e.maxHp());
            buf.writeFloat(e.virtualShieldHp());
            buf.writeVarInt(e.invulnerableTicks());
            buf.writeVarInt(e.tickCount());
            buf.writeBoolean(e.isCasting());
            buf.writeVarInt(e.castTicks());
            buf.writeVarInt(e.castMaxTicks());
            buf.writeBoolean(e.showStrikeWarning());
            buf.writeDouble(e.strikeX());
            buf.writeDouble(e.strikeY());
            buf.writeDouble(e.strikeZ());
            buf.writeBoolean(e.strikeLocked());
            buf.writeBoolean(e.hasRightHandAxe());
            buf.writeBoolean(e.hasGiantAxe());
            buf.writeFloat(e.giantAxeSwingProgress());
            buf.writeBoolean(e.isShielded());
            buf.writeBoolean(e.isRedGlowing());
            buf.writeBoolean(e.showBackMagicCircles());
            buf.writeVarInt(e.visibleCircleCount());
            buf.writeBoolean(e.showSkyMagicCircle());
            buf.writeDouble(e.skyCircleX());
            buf.writeDouble(e.skyCircleY());
            buf.writeDouble(e.skyCircleZ());
            buf.writeBoolean(e.showFrontMagicCircle());
            buf.writeBoolean(e.showGiantBook());
            buf.writeFloat(e.bookOpenAmount());
            buf.writeDouble(e.bookX());
            buf.writeDouble(e.bookY());
            buf.writeDouble(e.bookZ());
            buf.writeFloat(e.bookYaw());
            buf.writeFloat(e.bookPitch());
            buf.writeBoolean(e.isTimeStopped());

            buf.writeVarInt(e.fangs().size());
            for (FangEntry f : e.fangs()) {
                buf.writeDouble(f.x());
                buf.writeDouble(f.y());
                buf.writeDouble(f.z());
                buf.writeVarInt(f.ageTicks());
            }

            buf.writeVarInt(e.telegraphs().size());
            for (TelegraphEntry t : e.telegraphs()) {
                buf.writeDouble(t.startX());
                buf.writeDouble(t.startY());
                buf.writeDouble(t.startZ());
                buf.writeDouble(t.targetX());
                buf.writeDouble(t.targetY());
                buf.writeDouble(t.targetZ());
                buf.writeBoolean(t.fireAttributed());
                buf.writeVarInt(t.ageTicks());
                buf.writeVarInt(t.triggerTicks());
            }

            buf.writeVarInt(e.projectiles().size());
            for (ProjectileEntry p : e.projectiles()) {
                buf.writeEnum(p.kind());
                buf.writeDouble(p.x());
                buf.writeDouble(p.y());
                buf.writeDouble(p.z());
                buf.writeDouble(p.startX());
                buf.writeDouble(p.startY());
                buf.writeDouble(p.startZ());
                buf.writeDouble(p.vx());
                buf.writeDouble(p.vy());
                buf.writeDouble(p.vz());
                buf.writeVarInt(p.ageTicks());
            }

            buf.writeVarInt(e.spikes().size());
            for (SpikeEntry s : e.spikes()) {
                buf.writeDouble(s.x());
                buf.writeDouble(s.y());
                buf.writeDouble(s.z());
                buf.writeVarInt(s.ageTicks());
            }

            buf.writeBoolean(e.blackHole() != null);
            if (e.blackHole() != null) {
                buf.writeDouble(e.blackHole().x());
                buf.writeDouble(e.blackHole().y());
                buf.writeDouble(e.blackHole().z());
                buf.writeVarInt(e.blackHole().remainingTicks());
                buf.writeVarInt(e.blackHole().maxTicks());
            }

            buf.writeBoolean(e.flameWall() != null);
            if (e.flameWall() != null) {
                buf.writeDouble(e.flameWall().x());
                buf.writeDouble(e.flameWall().y());
                buf.writeDouble(e.flameWall().z());
                buf.writeDouble(e.flameWall().dirX());
                buf.writeDouble(e.flameWall().dirZ());
                buf.writeVarInt(e.flameWall().ageTicks());
            }

            buf.writeBoolean(e.closingBeam() != null);
            if (e.closingBeam() != null) {
                buf.writeDouble(e.closingBeam().centerX());
                buf.writeDouble(e.closingBeam().centerY());
                buf.writeDouble(e.closingBeam().centerZ());
                buf.writeDouble(e.closingBeam().currentRadius());
                buf.writeVarInt(e.closingBeam().ageTicks());
            }
        }
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        MagusClientState.updateBosses(dimensionId, entries, removedIds))
        );
        ctx.get().setPacketHandled(true);
    }
}
