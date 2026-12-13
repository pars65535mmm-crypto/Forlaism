package com.tyami.forlaism.aaitoka.mkr;

import net.minecraft.world.entity.Entity;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 別の即死（TrialHalo, GMBAnnihilation, 自作アイテム等）やMKRシステム全体に
 * 標的となる敵のクラス情報を共有・提供する中央レジストリ。
 */
public final class MkrTargetRegistry {

    private static final Set<String> LOCKED_CLASS_NAMES = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> LOCKED_CLASSES = ConcurrentHashMap.newKeySet();

    private MkrTargetRegistry() {
    }

    /**
     * クラスを標的としてロック（登録）する。
     */
    public static void lockTarget(Class<?> clazz) {
        if (clazz == null) return;
        LOCKED_CLASSES.add(clazz);
        LOCKED_CLASS_NAMES.add(clazz.getName());
    }

    /**
     * 完全修飾クラス名（FQCN）で標的をロックする。
     */
    public static void lockTarget(String className) {
        if (className == null || className.isBlank()) return;
        LOCKED_CLASS_NAMES.add(className.trim());
        try {
            Class<?> clazz = Class.forName(className.trim());
            LOCKED_CLASSES.add(clazz);
        } catch (ClassNotFoundException ignored) {
            // クラスローダー上に直接見つからない場合でも、名前マッチング用として保持
        }
    }

    /**
     * 標的ロックを解除する。
     */
    public static void unlockTarget(String className) {
        if (className == null) return;
        LOCKED_CLASS_NAMES.remove(className.trim());
        LOCKED_CLASSES.removeIf(c -> c.getName().equals(className.trim()));
    }

    /**
     * 全てのロックを解除する。
     */
    public static void clear() {
        LOCKED_CLASS_NAMES.clear();
        LOCKED_CLASSES.clear();
    }

    /**
     * 対象Entityがロック対象のクラスかどうか判定する。
     * 別の即死アイテムやTrialHalo等の判定内で呼び出すことで、特定敵に特化した即死を発動可能。
     */
    public static boolean isLocked(Entity entity) {
        if (entity == null) return false;
        return isLocked(entity.getClass());
    }

    /**
     * 指定クラスがロック対象（またはそのサブクラス/同名）かどうか判定する。
     */
    public static boolean isLocked(Class<?> clazz) {
        if (clazz == null) return false;

        String name = clazz.getName();
        if (LOCKED_CLASS_NAMES.contains(name)) {
            return true;
        }

        // 継承関係のチェック
        for (Class<?> locked : LOCKED_CLASSES) {
            if (locked.isAssignableFrom(clazz)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 現在ロックされているクラス名一覧を取得する（不変セット）。
     */
    public static Set<String> getLockedClassNames() {
        return Collections.unmodifiableSet(LOCKED_CLASS_NAMES);
    }
}
