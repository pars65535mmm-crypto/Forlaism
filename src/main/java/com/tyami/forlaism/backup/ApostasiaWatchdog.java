package com.tyami.forlaism.backup;

/**
 * mod内部で勝手に動く番人。JVM外のファイル（フラグ・ハートビート・バックアップ）だけを見て、
 * 「召喚フラグONなのにボスが動いてない」なら外部バックアップをロードする。
 *
 * 別プロセスやJMX設定は不要。modのJARを入れて起動するだけで動く。
 */
public final class ApostasiaWatchdog {

    private static final long CHECK_INTERVAL_MS = 2000L;
    private static final long RESTORE_COOLDOWN_MS = 15000L;
    /** 起動直後はワールドがまだ回ってないので、誤復元を防ぐため少し待つ。 */
    private static final long STARTUP_GRACE_MS = 30000L;

    private static Thread thread;
    private static volatile long startedMs;
    private static volatile long lastRestoreMs;

    private ApostasiaWatchdog() {}

    public static void start() {
        if (thread != null && thread.isAlive()) return;
        startedMs = System.currentTimeMillis();
        thread = new Thread(ApostasiaWatchdog::run, "forlaism-apostasia-watchdog");
        thread.setDaemon(true);
        thread.start();
        ApostasiaExternalStore.log("watchdog started");
    }

    private static void run() {
        while (true) {
            try {
                long now = System.currentTimeMillis();
                if (now - startedMs < STARTUP_GRACE_MS) continue;
                if (ApostasiaExternalStore.getStateJson() == null) continue;
                if (ApostasiaExternalStore.isFlagOn()
                        && !ApostasiaExternalStore.isBossRunning()
                        && now - lastRestoreMs >= RESTORE_COOLDOWN_MS) {
                    lastRestoreMs = System.currentTimeMillis();
                    ApostasiaExternalStore.restoreFromBackup();
                    ApostasiaExternalStore.log("watchdog: restore triggered from external backup");
                }
            } catch (Throwable t) {
                ApostasiaExternalStore.log("watchdog error: " + t);
            }
            try {
                Thread.sleep(CHECK_INTERVAL_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }
}
