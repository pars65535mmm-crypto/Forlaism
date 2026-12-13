package com.tyami.forlaism.aaitoka.mkr;

import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;

/**
 * 【概念解体エンジン (Concept Breaker)】
 *
 * Entityを持たずJVMヒープやCoremodとして潜伏する「Non-Entity」の本体メモリを強制破棄し、
 * ハイジャックされた EventBus を純正状態へ奪還・復元（Purify）する。
 */
public final class MkrConceptBreaker {

    private static final Logger LOGGER = LoggerFactory.getLogger(MkrConceptBreaker.class);

    private MkrConceptBreaker() {
    }

    /**
     * アンカー（Connector Entity）から本体のNon-Entityコアを逆探知し、
     * 本体メモリの破棄とアンカーの完全消滅を一斉執行する。
     *
     * @param level  ワールド
     * @param anchor コネクターEntity
     * @return 解体したNon-Entityコアの数
     */
    public static int breakFromAnchor(ServerLevel level, Entity anchor) {
        if (anchor == null) return 0;

        // 1. まず EventBus の健全性をチェック・奪還
        purifyEventBus();

        // 2. コネクターから本体コアを逆探知
        List<MkrConnectorTracer.NonEntityCore> cores = MkrConnectorTracer.trace(anchor);
        int brokenCount = 0;

        for (MkrConnectorTracer.NonEntityCore core : cores) {
            try {
                breakCore(core);
                brokenCount++;
                LOGGER.info("[MKR Breaker] Non-Entityコアを完全解体: {}", core.coreClass().getName());
            } catch (Throwable t) {
                LOGGER.error("[MKR Breaker] コア解体中にエラー: " + core.coreClass().getName(), t);
            }
        }

        // 3. 最後にアンカーEntity自身を完全消滅
        try {
            TrialHaloEngine.erase(level, anchor);
        } catch (Throwable ignored) {
        }

        return brokenCount;
    }

    /**
     * 単体の Non-Entity コアオブジェクトをメモリ上で完全に無力化・破壊する。
     */
    public static void breakCore(MkrConnectorTracer.NonEntityCore core) {
        if (core == null || core.coreClass() == null) return;

        Class<?> clazz = core.coreClass();
        Object instance = core.instance();

        // 1. スレッドキラー：このクラスに関連する全スレッドを停止
        MkrSystemPurge.killThreads(clazz.getSimpleName());
        MkrSystemPurge.killThreads(clazz.getPackageName());

        // 2. 窒息トラップに登録（もし内部で再生成メソッドを持っていた場合も封殺）
        MkrSystemPurge.setTrap(clazz.getName(), true);
        MkrTargetRegistry.lockTarget(clazz);

        // 3. インスタンスフィールドの全破棄（メモリ初期化）
        if (instance != null) {
            wipeFields(clazz, instance);
        }

        // 4. 静的フィールド（シングルトンやマネージャー参照）の全破棄
        wipeFields(clazz, null);
    }

    /**
     * Forge の EVENT_BUS が外部MODによってハイジャック（乗っ取り・置換）されていないか検証し、
     * 正常な状態へと修復・復元を試みる。
     */
    public static boolean purifyEventBus() {
        try {
            Field busField = MinecraftForge.class.getDeclaredField("EVENT_BUS");
            busField.setAccessible(true);
            Object currentBus = busField.get(null);

            if (currentBus != null) {
                Class<?> busClass = currentBus.getClass();
                String busClassName = busClass.getName();

                // 正規のForge EventBusクラスであるかチェック
                // （正常値は net.minecraftforge.eventbus.EventBus または EventBusImpl）
                if (!busClassName.startsWith("net.minecraftforge.eventbus.")) {
                    LOGGER.warn("[MKR Breaker] ⚠ EVENT_BUS の乗っ取りを検知: {}", busClassName);

                    // 乗っ取られたEventBusから正規の親や内部バスを救出、または初期化
                    for (Field innerField : busClass.getDeclaredFields()) {
                        innerField.setAccessible(true);
                        Object innerVal = innerField.get(currentBus);
                        if (innerVal != null && innerVal.getClass().getName().startsWith("net.minecraftforge.eventbus.")) {
                            busField.set(null, innerVal);
                            LOGGER.info("[MKR Breaker] 純正 EVENT_BUS を奪還・復元しました！");
                            return true;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.error("[MKR Breaker] EVENT_BUS 検査・修復中にエラー", t);
        }
        return false;
    }

    private static void wipeFields(Class<?> clazz, Object target) {
        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (target == null && !Modifier.isStatic(f.getModifiers())) continue;
                if (target != null && Modifier.isStatic(f.getModifiers())) continue;

                try {
                    f.setAccessible(true);
                    Class<?> type = f.getType();

                    if (!type.isPrimitive()) {
                        f.set(target, null);
                    } else if (type == boolean.class) {
                        f.setBoolean(target, false);
                    } else if (type == int.class) {
                        f.setInt(target, 0);
                    } else if (type == float.class) {
                        f.setFloat(target, 0.0F);
                    } else if (type == double.class) {
                        f.setDouble(target, 0.0D);
                    } else if (type == long.class) {
                        f.setLong(target, 0L);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
