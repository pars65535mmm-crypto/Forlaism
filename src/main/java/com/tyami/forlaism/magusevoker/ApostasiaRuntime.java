package com.tyami.forlaism.magusevoker;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * アポスタシアの処理を呼び出す共通の入口。
 * 普段はJVM内の MagusEvokerManager を呼ぶが、外部バックアップが読み込まれると
 * そちら（別クラスローダーの同名クラス）へ切り替わる。
 *
 * バックアップ側で何か壊れても、即座に通常側へ戻してゲームを落とさない。
 */
public final class ApostasiaRuntime {

    private static volatile Class<?> backupManager;

    private ApostasiaRuntime() {}

    public static boolean usingBackup() {
        return backupManager != null;
    }

    public static Class<?> backupManagerClass() {
        return backupManager;
    }

    public static void activateBackup(Class<?> managerClass) {
        backupManager = managerClass;
    }

    public static void deactivateBackup() {
        backupManager = null;
    }

    public static void onServerLevelTick(ServerLevel level) {
        // 番人の仕事をサーバーティックの中でも行う（番人スレッドが死んでもこちらで復旧できる）
        com.tyami.forlaism.backup.ApostasiaWatchdog.tickPulse();
        if (backupManager != null) {
            try {
                invokeFor("onServerLevelTick", level);
                return;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        MagusEvokerManager.onServerLevelTick(level);
    }

    public static void onServerTick(MinecraftServer server) {
        // 番人の仕事をサーバーティックの中でも行う（番人スレッドが死んでもこちらで復旧できる）
        com.tyami.forlaism.backup.ApostasiaWatchdog.tickPulse();
        if (backupManager != null) {
            try {
                invokeFor("onServerTick", server);
                return;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        MagusEvokerManager.onServerTick(server);
    }

    public static UUID spawn(ServerLevel level, double x, double y, double z, float yaw) {
        if (backupManager != null) {
            try {
                Object state = invokeFor("spawn", level, x, y, z, yaw);
                Field idField = state.getClass().getField("id");
                return (UUID) idField.get(state);
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        return MagusEvokerManager.spawn(level, x, y, z, yaw).id;
    }

    public static void handlePlayerAttack(ServerPlayer player, UUID bossId) {
        if (backupManager != null) {
            try {
                invokeFor("handlePlayerAttack", player, bossId);
                return;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        MagusEvokerManager.handlePlayerAttack(player, bossId);
    }

    public static int clearAll(MinecraftServer server) {
        if (backupManager != null) {
            try {
                Object result = invokeFor("clearAll", server);
                return result instanceof Integer i ? i : 0;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        return MagusEvokerManager.clearAll(server);
    }

    public static void syncDimension(ServerLevel level) {
        if (backupManager != null) {
            try {
                invokeFor("syncDimension", level);
                return;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        MagusEvokerManager.syncDimension(level);
    }

    public static int getActiveBossCount() {
        if (backupManager != null) {
            try {
                Object result = invokeFor("getActiveBossCount");
                return result instanceof Integer i ? i : 0;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        return MagusEvokerManager.getActiveBossCount();
    }

    public static void writeExternalBackup() {
        if (backupManager != null) {
            try {
                invokeFor("writeExternalBackup");
                return;
            } catch (Throwable t) {
                handleEngineFailure(t);
            }
        }
        MagusEvokerManager.writeExternalBackup();
    }

    private static void handleEngineFailure(Throwable t) {
        deactivateBackup();
        System.err.println("[Forlaism] Apostasia backup engine failed, falling back to default: " + t);
        try {
            com.tyami.forlaism.backup.ApostasiaExternalStore.log("engine failure: " + t);
        } catch (Throwable ignored) {}
    }

    private static Object invokeFor(String name, Object... args) {
        Class<?> engine = backupManager;
        for (Method m : engine.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            if (!matches(m.getParameterTypes(), args)) continue;
            try {
                return m.invoke(null, args);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Backup engine call failed: " + name, e);
            }
        }
        throw new IllegalStateException("Backup engine method not found: " + name);
    }

    private static boolean matches(Class<?>[] params, Object[] args) {
        for (int i = 0; i < params.length; i++) {
            Class<?> p = params[i];
            Object a = args[i];
            if (p.isPrimitive()) {
                if (p == double.class && !(a instanceof Double)) return false;
                if (p == float.class && !(a instanceof Float)) return false;
                if (p == int.class && !(a instanceof Integer)) return false;
                if (p == boolean.class && !(a instanceof Boolean)) return false;
                if (p == long.class && !(a instanceof Long)) return false;
            } else if (a != null && !p.isInstance(a)) {
                return false;
            }
        }
        return true;
    }
}
