package com.tyami.forlaism.world;

import com.tyami.forlaism.Forlaism;
import com.tyami.forlaism.network.FactotumPacketHandler;
import com.tyami.forlaism.network.InfinityCosmosSyncPacket;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * infinity of blade の宇宙空間。
 *
 * 発動:
 *   - 1秒右クリック後、半径30マス
 *   - 10秒クールタイムはアイテム側で処理
 *
 * 効果:
 *   - 発動者以外の全ブロックとEntityを宇宙空間に放り込む
 *   - 「無限」の時間を数秒（INFINITY_TIME_TICKS）体験させる
 *   - その後永遠に動かなくなる
 *
 * 永遠に動かなくなる実装:
 *   - ブロック: 凍結ブロック集合。破壊/設置/更新/ピストン/流体/成長をキャンセル
 *   - Entity: NoGravity + noPhysics + deltaMovement=0 + NoAI
 *   - 毎tick再適用
 */
@Mod.EventBusSubscriber(modid = Forlaism.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class InfinityCosmosManager {

    public static final int RADIUS_BLOCKS = 30;
    public static final int COOLDOWN_TICKS = 200;
    public static final int CHARGE_TICKS = 20;

    /** 「無限という時間を数秒にて体験」。3秒。その後永遠に動かない。 */
    public static final int INFINITY_TIME_TICKS = 60;

    private static final Set<String> FROZEN_BLOCKS = new HashSet<>();
    private static final Set<UUID> FROZEN_ENTITIES = new HashSet<>();

    /** シェーダー用レンダー領域。 */
    private static final List<CosmosRegion> REGIONS = new CopyOnWriteArrayList<>();
    private static final List<CosmosRegion> CLIENT_REGIONS = new CopyOnWriteArrayList<>();

    private InfinityCosmosManager() {}

    // =========================================================
    // 発動
    // =========================================================

    public static void activate(ServerLevel level, ServerPlayer caster, double radius) {
        Vec3 center = caster.position();
        ResourceKey<Level> dimension = level.dimension();
        long renderUntil = level.getGameTime() + INFINITY_TIME_TICKS;

        // 発動者以外の全ブロック
        freezeBlocks(level, center, radius);

        // 発動者以外の全Entity
        AABB box = new AABB(
                center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius
        );

        for (Entity entity : level.getEntities(caster, box, e -> !e.is(caster) && e.isAlive())) {
            if (entity.distanceToSqr(center) <= radius * radius) {
                freezeEntity(entity, caster.getUUID());
            }
        }

        CosmosRegion region = new CosmosRegion(
                dimension,
                center,
                radius,
                renderUntil,
                caster.getUUID()
        );

        REGIONS.add(region);

        // クライアントへシェーダー空間を同期
        FactotumPacketHandler.CHANNEL.send(
                PacketDistributor.ALL.noArg(),
                new InfinityCosmosSyncPacket(region)
        );
    }

    private static void freezeBlocks(ServerLevel level, Vec3 center, double radius) {
        BlockPos centerPos = BlockPos.containing(center);
        int r = (int) Math.ceil(radius);
        double r2 = radius * radius;
        String dim = dimensionKey(level);

        for (int x = centerPos.getX() - r; x <= centerPos.getX() + r; x++) {
            for (int y = centerPos.getY() - r; y <= centerPos.getY() + r; y++) {
                for (int z = centerPos.getZ() - r; z <= centerPos.getZ() + r; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.isLoaded(pos)) continue;
                    if (pos.distSqr(centerPos) > r2) continue;

                    // 全ブロックを凍結。空気は凍結対象にしない。
                    if (level.getBlockState(pos).isAir()) continue;
                    FROZEN_BLOCKS.add(dim + "|" + pos.asLong());
                }
            }
        }
    }

    // =========================================================
    // Entity永遠に動かない
    // =========================================================

    public static void freezeEntity(Entity entity, UUID casterUUID) {
        if (entity == null || entity.isRemoved()) return;
        if (entity instanceof Player player && player.getUUID().equals(casterUUID)) return;

        FROZEN_ENTITIES.add(entity.getUUID());
        applyEntityFreeze(entity);
    }

    public static void applyEntityFreeze(Entity entity) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.setNoGravity(true);
        entity.noPhysics = true;
        entity.fallDistance = 0.0F;
        entity.hurtMarked = true;

        // 位置を毎tick固定
        entity.moveTo(entity.getX(), entity.getY(), entity.getZ());
        entity.xOld = entity.getX();
        entity.yOld = entity.getY();
        entity.zOld = entity.getZ();

        if (entity instanceof LivingEntity living) {
            living.setSpeed(0.0F);
            living.setSprinting(false);
            living.setJumping(false);
        }

        if (entity instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setTarget(null);
            mob.setAggressive(false);
        }
    }

    public static boolean isFrozenEntity(Entity entity) {
        return entity != null && FROZEN_ENTITIES.contains(entity.getUUID());
    }

    // =========================================================
    // ブロック永遠に動かない
    // =========================================================

    public static boolean isFrozenBlock(Level level, BlockPos pos) {
        return FROZEN_BLOCKS.contains(dimensionKey(level) + "|" + pos.asLong());
    }

    public static boolean isFrozenBlock(net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
        // LevelAccessorはdimensionを持たないため、保存キーはdimension|pos。
        // BlockEventはLevelを渡す実装が大半。ここではposキーも互換として見る。
        String suffix = "|" + pos.asLong();
        for (String key : FROZEN_BLOCKS) {
            if (key.endsWith(suffix)) return true;
        }
        return false;
    }

    // =========================================================
    // シェーダー領域
    // =========================================================

    public static List<CosmosRegion> getRenderRegions() {
        List<CosmosRegion> result = new ArrayList<>();
        result.addAll(REGIONS);
        result.addAll(CLIENT_REGIONS);
        return result;
    }

    public static void addClientRegion(CosmosRegion region) {
        CLIENT_REGIONS.add(region);
    }

    // =========================================================
    // tick: 永遠に動かない
    // =========================================================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (isFrozenEntity(entity)) {
                    applyEntityFreeze(entity);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (isFrozenEntity(event.getEntity())) {
            applyEntityFreeze(event.getEntity());
        }
    }

    // =========================================================
    // Entity動かさない
    // =========================================================

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (isFrozenEntity(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (isFrozenEntity(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    // =========================================================
    // ブロック動かさない / 更新しない
    // =========================================================

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFluidPlace(BlockEvent.FluidPlaceBlockEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPistonPre(PistonEvent.Pre event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
            return;
        }

        BlockPos face = event.getPos().relative(event.getDirection());
        if (isFrozenBlock(event.getLevel(), face)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockToolModification(BlockEvent.BlockToolModificationEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        if (isFrozenBlock(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    // =========================================================
    // util
    // =========================================================

    private static String dimensionKey(Level level) {
        return level.dimension().location().toString();
    }

    /** シェーダー宇宙領域。 */
    public record CosmosRegion(
            ResourceKey<Level> dimension,
            Vec3 center,
            double radius,
            long renderUntilGameTime,
            UUID casterUUID
    ) {}
}
