package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.MagusEvokerManager;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;

/**
 * 外部の program.backup.jar から読み込まれる復元エントリ。
 * このクラスは別クラスローダーでロードされ、JAR側の MagusEvokerManager を
 * 使って狀態を復元し、そのクラスを呼び出し元へ返す。
 *
 * また、バックアップ側の classloader でロードされたコピーは
 * Forge EVENT_BUS に直接登録される予備tickリスナーとしても働く
 * （通常のtick経路が何らかの理由で切断されてもこちらから駆動できる）。
 */
public final class ApostasiaBackupLoader {

    private ApostasiaBackupLoader() {}

    public static Class<?> restore(String stateJson) throws Exception {
        Method m = MagusEvokerManager.class.getMethod("restoreFromExternal", String.class);
        m.invoke(null, stateJson);
        return MagusEvokerManager.class;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        // マネージャー側に二重駆動ガード（同Tick判定）があるので、通常経路と重なっても安全
        MagusEvokerManager.onServerTick(event.getServer());
    }
}
