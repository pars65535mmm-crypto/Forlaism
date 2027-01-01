package com.tyami.forlaism.magusevoker;

import com.tyami.forlaism.mixin.magusevoker.LivingEntityDataAccessor;
import com.tyami.forlaism.mixin.magusevoker.SynchedEntityDataAccessor;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * プレイヤーのあらゆる無敵・Mixin防具を貫通して固定ダメージを与える「王水」ダメージ処理。
 */
public final class MagusPiercingDamage {

    /** 貫通処理実行中フラグ（他Modによる die/setHealth 妨害の回避用） */
    public static final ThreadLocal<Boolean> PIERCING_ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** 毎Tick回復するMixin防具に対抗するため、一時的にHP上限を押し下げるトラッカー */
    private static final Map<UUID, CapEntry> HEALTH_CAPS = new ConcurrentHashMap<>();
    private static final long CAP_DURATION_TICKS = 15L;

    /** 最大HP削減スタック（30秒＝600tick、重複可能） */
    private static final UUID MAX_HP_REDUCTION_MOD_UUID = UUID.fromString("9b3e4a12-7c8d-4e5f-a1b2-3c4d5e6f7a8b");
    private static final Map<UUID, List<MaxHpReduction>> MAX_HP_REDUCTIONS = new ConcurrentHashMap<>();

    private record CapEntry(float cappedHp, long expireGameTime) {}
    private record MaxHpReduction(float amount, long expireGameTime) {}

    private MagusPiercingDamage() {}

    public static void applyFixedDamage(ServerPlayer player, float fixedAmount, ServerLevel level) {
        if (player == null || fixedAmount <= 0.0F) return;
        // クリエイティブとスペクテイターは敵扱いしない
        if (player.isCreative() || player.isSpectator()) return;

        long now = level.getGameTime();
        float currentHp = player.getHealth();
        if (Float.isNaN(currentHp) || Float.isInfinite(currentHp)) {
            currentHp = player.getMaxHealth();
        }
        float targetHp = Math.max(0.0F, currentHp - fixedAmount);

        // 既に直近でキャップ中ならさらに10減らす
        CapEntry existing = HEALTH_CAPS.get(player.getUUID());
        if (existing != null && now <= existing.expireGameTime()) {
            targetHp = Math.min(targetHp, Math.max(0.0F, existing.cappedHp() - fixedAmount));
        }

        HEALTH_CAPS.put(player.getUUID(), new CapEntry(targetHp, now + CAP_DURATION_TICKS));

        PIERCING_ACTIVE.set(Boolean.TRUE);
        try {
            // 1. setHealth / SynchedEntityData#set をバイパスして DATA_HEALTH_ID の DataItem を直接書き換え
            forceSetRawHealth(player, targetHp);

            // 2. クライアントへHPパケットを即時送信
            player.connection.send(new ClientboundSetHealthPacket(
                    targetHp,
                    player.getFoodData().getFoodLevel(),
                    player.getFoodData().getSaturationLevel()
            ));

            // 3. 被弾演出（赤フラッシュ・音）
            player.hurtTime = 10;
            player.hurtDuration = 10;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 0.9F);

            // 4. HPが0以下になった場合は死亡処理を発火
            if (targetHp <= 0.0F) {
                player.die(level.damageSources().magic());
            }
        } finally {
            PIERCING_ACTIVE.set(Boolean.FALSE);
        }
    }

    /**
     * LivingEntity#setHealth や SynchedEntityData#set への Mixin ガードをバイパスし、
     * DataItem を直接書き換えてダーティフラグを立てる。
     */
    @SuppressWarnings("unchecked")
    public static void forceSetRawHealth(LivingEntity entity, float targetHp) {
        EntityDataAccessor<Float> healthKey = LivingEntityDataAccessor.forlaism$getDataHealthId();
        SynchedEntityData entityData = entity.getEntityData();

        if (entityData instanceof SynchedEntityDataAccessor accessor) {
            SynchedEntityData.DataItem<?> rawItem = accessor.forlaism$getItemsById().get(healthKey.getId());
            if (rawItem != null) {
                SynchedEntityData.DataItem<Float> floatItem = (SynchedEntityData.DataItem<Float>) rawItem;
                floatItem.setValue(targetHp);
                floatItem.setDirty(true);
                accessor.forlaism$setDirty(true);
                return;
            }
        }
        // フォールバック
        entityData.set(healthKey, targetHp, true);
    }

    /**
     * 最大HPを指定秒数（例: 30秒=600tick）だけ削る（重複可能）。
     */
    public static void applyMaxHealthReduction(ServerPlayer player, float amount, long durationTicks, ServerLevel level) {
        if (player == null || amount <= 0.0F) return;
        if (player.isCreative() || player.isSpectator()) return;
        long expire = level.getGameTime() + durationTicks;
        MAX_HP_REDUCTIONS.computeIfAbsent(player.getUUID(), k -> new ArrayList<>())
                .add(new MaxHpReduction(amount, expire));
        refreshMaxHealthModifier(player, level.getGameTime());
    }

    private static void refreshMaxHealthModifier(ServerPlayer player, long now) {
        List<MaxHpReduction> list = MAX_HP_REDUCTIONS.get(player.getUUID());
        AttributeInstance attr = player.getAttribute(Attributes.MAX_HEALTH);
        if (attr == null) return;

        attr.removeModifier(MAX_HP_REDUCTION_MOD_UUID);
        if (list == null || list.isEmpty()) return;

        double totalReduction = 0.0D;
        Iterator<MaxHpReduction> it = list.iterator();
        while (it.hasNext()) {
            MaxHpReduction r = it.next();
            if (now >= r.expireGameTime()) {
                it.remove();
            } else {
                totalReduction += r.amount();
            }
        }

        if (totalReduction > 0.0D) {
            double baseMax = attr.getBaseValue();
            double clamped = Math.min(totalReduction, Math.max(0.0D, baseMax - 1.0D));
            if (clamped > 0.0D) {
                attr.addTransientModifier(new AttributeModifier(
                        MAX_HP_REDUCTION_MOD_UUID,
                        "apostasia_max_hp_curse",
                        -clamped,
                        AttributeModifier.Operation.ADDITION
                ));
            }
        }

        float newMax = player.getMaxHealth();
        if (player.getHealth() > newMax) {
            forceSetRawHealth(player, newMax);
        }
    }

    /**
     * LivingEntity#tick の TAIL から呼ばれ、毎Tick全回復系Mixin防具による巻き戻しを防ぐ。
     */
    public static void enforceHealthCapOnTick(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (player.isCreative() || player.isSpectator()) {
            // クリエイティブ/スペクテイターに残っていたキャップと最大HP削減は全部剥がす
            HEALTH_CAPS.remove(player.getUUID());
            if (MAX_HP_REDUCTIONS.remove(player.getUUID()) != null) {
                refreshMaxHealthModifier(player, now);
            }
            return;
        }
        if (MAX_HP_REDUCTIONS.containsKey(player.getUUID())) {
            refreshMaxHealthModifier(player, now);
        }

        CapEntry entry = HEALTH_CAPS.get(player.getUUID());
        if (entry == null) return;

        if (now > entry.expireGameTime() || !player.isAlive()) {
            HEALTH_CAPS.remove(player.getUUID());
            return;
        }

        if (player.getHealth() > entry.cappedHp()) {
            PIERCING_ACTIVE.set(Boolean.TRUE);
            try {
                forceSetRawHealth(player, entry.cappedHp());
                if (entry.cappedHp() <= 0.0F && !player.isDeadOrDying()) {
                    player.die(player.level().damageSources().magic());
                }
            } finally {
                PIERCING_ACTIVE.set(Boolean.FALSE);
            }
        }
    }
}
