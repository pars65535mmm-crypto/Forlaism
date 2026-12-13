package com.tyami.forlaism.playdamage;

import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.EndTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【遊戯者の剣 干渉遮断シールド (Play Damage Shield)】
 *
 * <p>遊戯者の剣で殴った敵を「干渉不可能」な状態にするための中央管理クラス。
 *
 * <h3>提供するもの</h3>
 * <ul>
 *   <li><b>NBT全消去</b>: {@link #resetAllNbt(Entity)} で対象の<b>全NBT</b>を
 *       0 / false（文字列は空・リストは空）にし、Forge persistent data も空にする。
 *       ただし、エンティティを破壊せず「存続」させるための<b>構造・生存に必須のキー</b>
 *       （UUID / Pos / Rotation / Dimension / Attributes / Health / Air / id 等）は保全する。
 *       これは要件「全NBTを0/false」と「干渉させない/壊さない」を両立するための最小限の例外。</li>
 *   <li><b>干渉遮断</b>: {@link #isProtected(Entity)} の対象に対し、
 *       ダメージ・回復・死亡・ノックバック・テレポート・装備変更・効果付与・NBT読込・
 *       位置変更・消滅・変身 等の<b>あらゆる外部干渉</b>を、
 *       このMod自身のMixin/Forgeイベント層で遮断する。</li>
 *   <li><b>自己実行フラグ</b>: 遊戯者の剣自身（PlayDamageEngine）の処理中は遮断を通す
 *       （{@link #runAsSelf(Runnable)}）。</li>
 *   <li><b>宇宙化</b>: 遊戯者の剣で倒した敵を「宇宙（Cosmos）」として描画するための
 *       {@link #markCosmos(Entity)}。（描画は KillShaderRenderer が担う）</li>
 * </ul>
 *
 * <h3>正直な限界（重要）</h3>
 * Java の Mixin / Forge イベント / Unsafe は JVM 上のオブジェクトを直接書き換えられる。
 * <b>本シールドは「このModが適用するMixin・本Modのイベント・通常API呼び出し」による干渉を遮断する</b>が、
 * <b>他のMODが raw {@code sun.misc.Unsafe} でメモリを直接書き換えたり、
 * Java Agent / ASM でバイトコードを実行時に再変換したり、
 * このシールドより後に適用される最高優先度のMixinを注入したりすることまでは、
 * JVMの仕様上、プロセス内から完全には防げない。</b>
 * 「何でもかんでも干渉をさせない」をコード上で最大限実現するが、
 * JVM外/OS外レベルの操作には原理的な限界がある。
 */
@Mod.EventBusSubscriber(modid = "forlaism")
public final class PlayDamageShield {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlayDamageShield.class);

    /** 干渉遮断されているエンティティUUID。 */
    private static final Set<UUID> PROTECTED = ConcurrentHashMap.newKeySet();

    /** 遊戯者の剣で倒され「宇宙」化したエンティティUUID。 */
    private static final Set<UUID> COSMOS = ConcurrentHashMap.newKeySet();

    /** 遊戯者の剣自身の実行中フラグ（自己遮断を防ぐ）。 */
    private static final ThreadLocal<Boolean> SELF = ThreadLocal.withInitial(() -> false);

    /**
     * NBTをゼロ化しても壊れないよう保全するキー。
     * （要件の「全NBTを0/false」に対する、存続に必須の最小限の例外）
     */
    private static final Set<String> SAFE_RESTORE_KEYS = Set.of(
            "id", "UUID", "UUIDMost", "UUIDLeast",
            "Pos", "Rotation", "Dimension",
            "Attributes", "Health", "Air", "MaxAir",
            "DeathTime", "Fire", "FallDistance", "OnGround",
            "Motion"
    );

    private PlayDamageShield() {}

    // =========================================================
    // 状態管理
    // =========================================================

    public static boolean isProtected(Entity entity) {
        if (entity == null) return false;
        return PROTECTED.contains(entity.getUUID());
    }

    public static boolean isProtected(UUID uuid) {
        return uuid != null && PROTECTED.contains(uuid);
    }

    public static void protect(Entity entity) {
        if (entity == null) return;
        PROTECTED.add(entity.getUUID());
    }

    public static void unprotect(Entity entity) {
        if (entity == null) return;
        PROTECTED.remove(entity.getUUID());
    }

    public static void clear(UUID uuid) {
        if (uuid == null) return;
        PROTECTED.remove(uuid);
        COSMOS.remove(uuid);
    }

    /** 現在、干渉遮断中のエンティティ数。 */
    public static int protectedCount() {
        return PROTECTED.size();
    }

    // =========================================================
    // 宇宙化
    // =========================================================

    public static boolean isCosmos(Entity entity) {
        if (entity == null) return false;
        return COSMOS.contains(entity.getUUID());
    }

    /** 遊戯者の剣で倒された敵を「宇宙」にする。 */
    public static void markCosmos(Entity entity) {
        if (entity == null) return;
        COSMOS.add(entity.getUUID());
        PROTECTED.add(entity.getUUID());
    }

    // =========================================================
    // 自己実行フラグ
    // =========================================================

    public static boolean isSelf() {
        return SELF.get();
    }

    /** このMod（遊戯者の剣）自身の処理として実行する。遮断を一時的に通す。 */
    public static void runAsSelf(Runnable action) {
        if (action == null) return;
        boolean prev = SELF.get();
        SELF.set(true);
        try {
            action.run();
        } finally {
            SELF.set(prev);
        }
    }

    /** 遮断すべき外部干渉か。 */
    public static boolean shouldBlock(Entity entity) {
        return !SELF.get() && isProtected(entity);
    }

    // =========================================================
    // NBT全消去
    // =========================================================

    /**
     * 対象の<b>全NBT</b>を 0 / false にし、Forge persistent data を空にする。
     *
     * <p>具体的には {@link Entity#saveWithoutId(CompoundTag)} で取得した全データを
     * 再帰的にゼロ化したうえで {@link Entity#load(CompoundTag)} で再読込する。
     * ただし、エンティティを破壊せず存続させるため {@link #SAFE_RESTORE_KEYS} のキーは保全し、
     * {@code Health} は呼び出し側で再適用できるよう保持値を返さない（安全側）。
     *
     * @return 適用に成功したか
     */
    public static boolean resetAllNbt(Entity entity) {
        if (entity == null) return false;

        // ---- 1. 元スナップショット ----
        CompoundTag snapshot = new CompoundTag();
        try {
            entity.saveWithoutId(snapshot);
        } catch (Throwable t) {
            LOGGER.debug("[PlayDamageShield] saveWithoutId failed", t);
        }

        // ---- 2. Forge persistent data を空に ----
        try {
            CompoundTag persistent = entity.getPersistentData();
            if (persistent != null) {
                for (String key : new ArrayList<>(persistent.getAllKeys())) {
                    persistent.remove(key);
                }
            }
        } catch (Throwable ignored) {}

        // ---- 3. 全キーを0/false化 ----
        CompoundTag zeroed = (CompoundTag) zeroFill(snapshot);

        // ---- 4. 生存・構造キーを保全 ----
        for (String key : SAFE_RESTORE_KEYS) {
            if (snapshot.contains(key)) {
                try {
                    Tag copy = snapshot.get(key);
                    if (copy != null) {
                        zeroed.put(key, copy.copy());
                    }
                } catch (Throwable ignored) {}
            }
        }
        // 動きは完全停止（0/false）
        zeroed.put("Motion", list3(0.0D, 0.0D, 0.0D));
        zeroed.putBoolean("FallFlying", false);
        zeroed.putBoolean("NoGravity", false);
        zeroed.putBoolean("NoAI", false);
        zeroed.putBoolean("Invulnerable", false);
        zeroed.putBoolean("Silent", false);
        zeroed.putBoolean("Glowing", false);
        zeroed.putInt("Fire", 0);
        zeroed.putInt("Air", restoreAir(snapshot));
        zeroed.putInt("HurtTime", 0);
        zeroed.putInt("DeathTime", 0);
        zeroed.putFloat("FallDistance", 0.0F);
        zeroed.putBoolean("OnGround", true);

        // ---- 5. 自己実行として再読込 ----
        final boolean[] ok = {false};
        runAsSelf(() -> {
            try {
                entity.load(zeroed);
                ok[0] = true;
            } catch (Throwable t) {
                LOGGER.debug("[PlayDamageShield] entity.load(zeroed) failed", t);
            }
            // 再度フラグを0/falseに（loadで戻された場合の保険）
            try {
                entity.setInvulnerable(false);
                entity.setNoGravity(false);
                entity.setSilent(false);
                entity.setGlowingTag(false);
                entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
                entity.clearFire();
                entity.fallDistance = 0.0F;
            } catch (Throwable ignored) {}
        });

        // ---- 6. persistent data を再度空に（loadで戻された場合の保険）----
        try {
            CompoundTag persistent = entity.getPersistentData();
            if (persistent != null) {
                for (String key : new ArrayList<>(persistent.getAllKeys())) {
                    persistent.remove(key);
                }
            }
        } catch (Throwable ignored) {}

        // ---- 7. 干渉遮断を付与 ----
        protect(entity);
        return ok[0];
    }

    private static int restoreAir(CompoundTag snapshot) {
        int air = 300;
        try {
            if (snapshot.contains("Air")) {
                air = snapshot.getShort("Air");
            }
        } catch (Throwable ignored) {}
        if (air <= 0) air = 300;
        return air;
    }

    private static ListTag list3(double x, double y, double z) {
        ListTag list = new ListTag();
        list.add(DoubleTag.valueOf(x));
        list.add(DoubleTag.valueOf(y));
        list.add(DoubleTag.valueOf(z));
        return list;
    }

    /** 任意のNBTを再帰的に0/false化する。 */
    public static Tag zeroFill(Tag tag) {
        if (tag == null) return EndTag.INSTANCE;

        if (tag instanceof CompoundTag compound) {
            CompoundTag out = new CompoundTag();
            for (String key : compound.getAllKeys()) {
                Tag child = compound.get(key);
                if (child != null) {
                    out.put(key, zeroFill(child));
                }
            }
            return out;
        }

        if (tag instanceof ListTag list) {
            // リストは空にする（=要素を全て消す）。要素型は保持。
            ListTag out = new ListTag();
            // NBTのListTagは同型必須。空なら型は問われない。
            return out;
        }

        if (tag instanceof StringTag) {
            return StringTag.valueOf("");
        }
        if (tag instanceof NumericTag) {
            // Byte/Short/Int/Long/Float/Double は全て0に
            if (tag instanceof FloatTag || tag instanceof DoubleTag) {
                return tag instanceof FloatTag ? FloatTag.valueOf(0.0F) : DoubleTag.valueOf(0.0D);
            }
            if (tag instanceof LongTag) return LongTag.valueOf(0L);
            if (tag instanceof ShortTag) return ShortTag.valueOf((short) 0);
            if (tag instanceof ByteTag) return ByteTag.valueOf((byte) 0);
            return IntTag.valueOf(0);
        }
        if (tag instanceof ByteArrayTag) {
            return new ByteArrayTag(new byte[0]);
        }
        if (tag instanceof IntArrayTag) {
            return new IntArrayTag(new int[0]);
        }
        if (tag instanceof LongArrayTag) {
            return new LongArrayTag(new long[0]);
        }
        // EndTag 等はそのまま
        return tag.copy();
    }

    // =========================================================
    // Forgeイベント層での干渉遮断
    // =========================================================

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHeal(LivingHealEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingKnockback(LivingKnockBackEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingEquipmentChange(LivingEquipmentChangeEvent event) {
        // 装備変更のみの通知イベントだが、念のため
        if (shouldBlock(event.getEntity())) {
            // 変更自体はMixin側で遮断。ここでは何もしない。
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingConversion(LivingConversionEvent.Pre event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityTeleport(EntityTeleportEvent event) {
        if (event.isCanceled()) return;
        if (shouldBlock(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        // 保護対象が攻撃されるのを防ぐ（攻撃者側の干渉は別途Mixinで遮断）
        if (event.isCanceled()) return;
        if (shouldBlock(event.getTarget())) event.setCanceled(true);
    }
}
