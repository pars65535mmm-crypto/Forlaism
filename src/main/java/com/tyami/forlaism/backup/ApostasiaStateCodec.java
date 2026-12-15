package com.tyami.forlaism.backup;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.tyami.forlaism.magusevoker.MagusEvokerState;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;

import java.util.UUID;

/** アポスタシアの状態をJVM外のJSONへ往復させる。 */
public final class ApostasiaStateCodec {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private ApostasiaStateCodec() {}

    public static String toJson(MagusEvokerState b) {
        JsonObject o = new JsonObject();
        o.addProperty("id", b.id.toString());
        o.addProperty("dimension", b.dimension.location().toString());
        o.addProperty("form", b.form);
        o.addProperty("x", b.x);
        o.addProperty("y", b.y);
        o.addProperty("z", b.z);
        o.addProperty("yaw", b.yaw);
        o.addProperty("headYaw", b.headYaw);
        o.addProperty("hp", b.hp);
        o.addProperty("virtualShieldHp", b.virtualShieldHp);
        o.addProperty("invulnerableTicks", b.invulnerableTicks);
        o.addProperty("tickCount", b.tickCount);
        o.addProperty("phase", b.phase.name());
        o.addProperty("phaseTicks", b.phaseTicks);
        o.addProperty("subStep", b.subStep);
        o.addProperty("subTicks", b.subTicks);
        o.addProperty("lastPatternIndex", b.lastPatternIndex);
        o.addProperty("isCasting", b.isCasting);
        o.addProperty("castTicks", b.castTicks);
        o.addProperty("castMaxTicks", b.castMaxTicks);
        o.addProperty("showStrikeWarning", b.showStrikeWarning);
        o.addProperty("strikeX", b.strikeX);
        o.addProperty("strikeY", b.strikeY);
        o.addProperty("strikeZ", b.strikeZ);
        o.addProperty("strikeLocked", b.strikeLocked);
        o.addProperty("hasRightHandAxe", b.hasRightHandAxe);
        o.addProperty("hasGiantAxe", b.hasGiantAxe);
        o.addProperty("giantAxeSwingProgress", b.giantAxeSwingProgress);
        o.addProperty("isShielded", b.isShielded);
        o.addProperty("isRedGlowing", b.isRedGlowing);
        o.addProperty("showBackMagicCircles", b.showBackMagicCircles);
        o.addProperty("visibleCircleCount", b.visibleCircleCount);
        o.addProperty("showSkyMagicCircle", b.showSkyMagicCircle);
        o.addProperty("showFrontMagicCircle", b.showFrontMagicCircle);
        o.addProperty("skyCircleX", b.skyCircleX);
        o.addProperty("skyCircleY", b.skyCircleY);
        o.addProperty("skyCircleZ", b.skyCircleZ);
        o.addProperty("showGiantBook", b.showGiantBook);
        o.addProperty("bookOpenAmount", b.bookOpenAmount);
        o.addProperty("bookX", b.bookX);
        o.addProperty("bookY", b.bookY);
        o.addProperty("bookZ", b.bookZ);
        o.addProperty("bookYaw", b.bookYaw);
        o.addProperty("bookPitch", b.bookPitch);
        o.addProperty("isTimeStopped", b.isTimeStopped);
        o.addProperty("fangCurX", b.fangCurX);
        o.addProperty("fangCurY", b.fangCurY);
        o.addProperty("fangCurZ", b.fangCurZ);
        o.addProperty("transitionBaseY", b.transitionBaseY);
        o.addProperty("dialogIndex", b.dialogIndex);
        o.addProperty("targetPlayerId", b.targetPlayerId == null ? "" : b.targetPlayerId.toString());

        JsonArray minions = new JsonArray();
        for (UUID id : b.summonedMinions) minions.add(id.toString());
        o.add("summonedMinions", minions);

        JsonArray fangs = new JsonArray();
        for (MagusEvokerState.FangInstance f : b.fangs) {
            JsonObject e = new JsonObject();
            e.addProperty("x", f.x); e.addProperty("y", f.y); e.addProperty("z", f.z);
            e.addProperty("ageTicks", f.ageTicks); e.addProperty("damaged", f.damaged);
            fangs.add(e);
        }
        o.add("fangs", fangs);

        JsonArray telegraphs = new JsonArray();
        for (MagusEvokerState.BeamTelegraph t : b.beamTelegraphs) {
            JsonObject e = new JsonObject();
            e.addProperty("startX", t.startX); e.addProperty("startY", t.startY); e.addProperty("startZ", t.startZ);
            e.addProperty("targetX", t.targetX); e.addProperty("targetY", t.targetY); e.addProperty("targetZ", t.targetZ);
            e.addProperty("fireAttributed", t.fireAttributed);
            e.addProperty("ageTicks", t.ageTicks); e.addProperty("triggerTicks", t.triggerTicks);
            telegraphs.add(e);
        }
        o.add("beamTelegraphs", telegraphs);

        JsonArray projectiles = new JsonArray();
        for (MagusEvokerState.ProjectileInstance p : b.projectiles) {
            JsonObject e = new JsonObject();
            e.addProperty("kind", p.kind.name());
            e.addProperty("x", p.x); e.addProperty("y", p.y); e.addProperty("z", p.z);
            e.addProperty("startX", p.startX); e.addProperty("startY", p.startY); e.addProperty("startZ", p.startZ);
            e.addProperty("vx", p.vx); e.addProperty("vy", p.vy); e.addProperty("vz", p.vz);
            e.addProperty("ageTicks", p.ageTicks); e.addProperty("maxAgeTicks", p.maxAgeTicks);
            e.addProperty("isHoming", p.isHoming); e.addProperty("frozen", p.frozen);
            e.addProperty("pendingVx", p.pendingVx); e.addProperty("pendingVy", p.pendingVy); e.addProperty("pendingVz", p.pendingVz);
            projectiles.add(e);
        }
        o.add("projectiles", projectiles);

        JsonArray spikes = new JsonArray();
        for (MagusEvokerState.ObsidianSpikeInstance s : b.obsidianSpikes) {
            JsonObject e = new JsonObject();
            e.addProperty("x", s.x); e.addProperty("y", s.y); e.addProperty("z", s.z);
            e.addProperty("ageTicks", s.ageTicks);
            spikes.add(e);
        }
        o.add("obsidianSpikes", spikes);

        if (b.flameWall != null) {
            JsonObject e = new JsonObject();
            e.addProperty("x", b.flameWall.x); e.addProperty("y", b.flameWall.y); e.addProperty("z", b.flameWall.z);
            e.addProperty("dirX", b.flameWall.dirX); e.addProperty("dirZ", b.flameWall.dirZ);
            e.addProperty("ageTicks", b.flameWall.ageTicks);
            o.add("flameWall", e);
        }
        if (b.closingBeamSet != null) {
            JsonObject e = new JsonObject();
            e.addProperty("centerX", b.closingBeamSet.centerX); e.addProperty("centerY", b.closingBeamSet.centerY);
            e.addProperty("centerZ", b.closingBeamSet.centerZ); e.addProperty("currentRadius", b.closingBeamSet.currentRadius);
            e.addProperty("ageTicks", b.closingBeamSet.ageTicks);
            o.add("closingBeam", e);
        }
        if (b.blackHole != null) {
            JsonObject e = new JsonObject();
            e.addProperty("x", b.blackHole.x); e.addProperty("y", b.blackHole.y); e.addProperty("z", b.blackHole.z);
            e.addProperty("remainingTicks", b.blackHole.remainingTicks); e.addProperty("maxTicks", b.blackHole.maxTicks);
            o.add("blackHole", e);
        }
        return GSON.toJson(o);
    }

    public static MagusEvokerState fromJson(String json) {
        JsonObject o = GSON.fromJson(json, JsonObject.class);
        UUID id = UUID.fromString(str(o, "id"));
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(str(o, "dimension")));
        MagusEvokerState b = new MagusEvokerState(id, dim, num(o, "x"), num(o, "y"), num(o, "z"), (float) num(o, "yaw"));

        b.form = integer(o, "form", 1);
        b.headYaw = (float) num(o, "headYaw");
        b.hp = (float) num(o, "hp");
        b.virtualShieldHp = (float) num(o, "virtualShieldHp", 0.0);
        b.invulnerableTicks = integer(o, "invulnerableTicks");
        b.tickCount = integer(o, "tickCount");
        b.phase = parse(MagusEvokerState.AttackPhase.class, str(o, "phase"));
        b.phaseTicks = integer(o, "phaseTicks");
        b.subStep = integer(o, "subStep");
        b.subTicks = integer(o, "subTicks");
        b.lastPatternIndex = integer(o, "lastPatternIndex", -1);
        b.isCasting = bool(o, "isCasting");
        b.castTicks = integer(o, "castTicks");
        b.castMaxTicks = integer(o, "castMaxTicks", MagusEvokerState.CAST_DURATION_TICKS);
        b.showStrikeWarning = bool(o, "showStrikeWarning");
        b.strikeX = num(o, "strikeX"); b.strikeY = num(o, "strikeY"); b.strikeZ = num(o, "strikeZ");
        b.strikeLocked = bool(o, "strikeLocked");
        b.hasRightHandAxe = bool(o, "hasRightHandAxe"); b.hasGiantAxe = bool(o, "hasGiantAxe");
        b.giantAxeSwingProgress = (float) num(o, "giantAxeSwingProgress");
        b.isShielded = bool(o, "isShielded"); b.isRedGlowing = bool(o, "isRedGlowing");
        b.showBackMagicCircles = bool(o, "showBackMagicCircles");
        b.visibleCircleCount = integer(o, "visibleCircleCount");
        b.showSkyMagicCircle = bool(o, "showSkyMagicCircle"); b.showFrontMagicCircle = bool(o, "showFrontMagicCircle");
        b.skyCircleX = num(o, "skyCircleX"); b.skyCircleY = num(o, "skyCircleY"); b.skyCircleZ = num(o, "skyCircleZ");
        b.showGiantBook = bool(o, "showGiantBook"); b.bookOpenAmount = (float) num(o, "bookOpenAmount");
        b.bookX = num(o, "bookX"); b.bookY = num(o, "bookY"); b.bookZ = num(o, "bookZ");
        b.bookYaw = (float) num(o, "bookYaw"); b.bookPitch = (float) num(o, "bookPitch");
        b.isTimeStopped = bool(o, "isTimeStopped");
        b.fangCurX = num(o, "fangCurX"); b.fangCurY = num(o, "fangCurY"); b.fangCurZ = num(o, "fangCurZ");
        b.transitionBaseY = num(o, "transitionBaseY");
        b.dialogIndex = integer(o, "dialogIndex");
        String target = str(o, "targetPlayerId", "");
        b.targetPlayerId = target.isEmpty() ? null : UUID.fromString(target);

        b.summonedMinions.clear();
        for (JsonElement e : array(o, "summonedMinions")) {
            b.summonedMinions.add(UUID.fromString(e.getAsString()));
        }
        b.fangs.clear();
        for (JsonElement e : array(o, "fangs")) {
            JsonObject x = e.getAsJsonObject();
            MagusEvokerState.FangInstance f = new MagusEvokerState.FangInstance(
                    num(x, "x"), num(x, "y"), num(x, "z"));
            f.ageTicks = integer(x, "ageTicks");
            f.damaged = bool(x, "damaged");
            b.fangs.add(f);
        }
        b.beamTelegraphs.clear();
        for (JsonElement e : array(o, "beamTelegraphs")) {
            JsonObject x = e.getAsJsonObject();
            MagusEvokerState.BeamTelegraph t = new MagusEvokerState.BeamTelegraph(
                    num(x, "startX"), num(x, "startY"), num(x, "startZ"),
                    num(x, "targetX"), num(x, "targetY"), num(x, "targetZ"),
                    bool(x, "fireAttributed"), integer(x, "triggerTicks"));
            t.ageTicks = integer(x, "ageTicks");
            b.beamTelegraphs.add(t);
        }
        b.projectiles.clear();
        for (JsonElement e : array(o, "projectiles")) {
            JsonObject x = e.getAsJsonObject();
            MagusEvokerState.ProjectileInstance p = new MagusEvokerState.ProjectileInstance(
                    parse(MagusEvokerState.ProjectileKind.class, str(x, "kind")),
                    num(x, "x"), num(x, "y"), num(x, "z"),
                    num(x, "vx"), num(x, "vy"), num(x, "vz"), integer(x, "maxAgeTicks"));
            p.startX = num(x, "startX"); p.startY = num(x, "startY"); p.startZ = num(x, "startZ");
            p.ageTicks = integer(x, "ageTicks");
            p.isHoming = bool(x, "isHoming"); p.frozen = bool(x, "frozen");
            p.pendingVx = num(x, "pendingVx"); p.pendingVy = num(x, "pendingVy"); p.pendingVz = num(x, "pendingVz");
            b.projectiles.add(p);
        }
        b.obsidianSpikes.clear();
        for (JsonElement e : array(o, "obsidianSpikes")) {
            JsonObject x = e.getAsJsonObject();
            MagusEvokerState.ObsidianSpikeInstance s = new MagusEvokerState.ObsidianSpikeInstance(
                    num(x, "x"), num(x, "y"), num(x, "z"));
            s.ageTicks = integer(x, "ageTicks");
            b.obsidianSpikes.add(s);
        }
        if (o.has("flameWall")) {
            JsonObject x = o.getAsJsonObject("flameWall");
            b.flameWall = new MagusEvokerState.FlameWallInstance(
                    num(x, "x"), num(x, "y"), num(x, "z"), num(x, "dirX"), num(x, "dirZ"));
            b.flameWall.ageTicks = integer(x, "ageTicks");
        }
        if (o.has("closingBeam")) {
            JsonObject x = o.getAsJsonObject("closingBeam");
            b.closingBeamSet = new MagusEvokerState.ClosingBeamSet(
                    num(x, "centerX"), num(x, "centerY"), num(x, "centerZ"));
            b.closingBeamSet.currentRadius = num(x, "currentRadius");
            b.closingBeamSet.ageTicks = integer(x, "ageTicks");
        }
        if (o.has("blackHole")) {
            JsonObject x = o.getAsJsonObject("blackHole");
            MagusEvokerState.BlackHoleInstance bh = new MagusEvokerState.BlackHoleInstance(
                    num(x, "x"), num(x, "y"), num(x, "z"), integer(x, "maxTicks"));
            bh.remainingTicks = integer(x, "remainingTicks");
            b.blackHole = bh;
        }
        return b;
    }

    private static <T extends Enum<T>> T parse(Class<T> type, String name) {
        try { return Enum.valueOf(type, name); }
        catch (Exception e) { return type.getEnumConstants()[0]; }
    }

    private static String str(JsonObject o, String k) { return o.get(k).getAsString(); }
    private static String str(JsonObject o, String k, String d) { return o.has(k) ? o.get(k).getAsString() : d; }
    private static double num(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsDouble() : 0.0; }
    private static double num(JsonObject o, String k, double d) { return o.has(k) ? o.get(k).getAsDouble() : d; }
    private static int integer(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsInt() : 0; }
    private static int integer(JsonObject o, String k, int d) { return o.has(k) ? o.get(k).getAsInt() : d; }
    private static boolean bool(JsonObject o, String k) { return o.has(k) && o.get(k).getAsBoolean(); }
    private static JsonArray array(JsonObject o, String k) { return o.has(k) ? o.getAsJsonArray(k) : new JsonArray(); }
}
