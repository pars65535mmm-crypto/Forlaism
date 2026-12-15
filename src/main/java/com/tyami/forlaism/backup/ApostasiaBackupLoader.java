package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.MagusEvokerManager;

import java.lang.reflect.Method;

/**
 * 外部の program.backup.jar から読み込まれる復元エントリ。
 * このクラスは別クラスローダーでロードされ、JAR側の MagusEvokerManager を
 * 使って狀態を復元し、そのクラスを呼び出し元へ返す。
 */
public final class ApostasiaBackupLoader {

    private ApostasiaBackupLoader() {}

    public static Class<?> restore(String stateJson) throws Exception {
        Method m = MagusEvokerManager.class.getMethod("restoreFromExternal", String.class);
        m.invoke(null, stateJson);
        return MagusEvokerManager.class;
    }
}
