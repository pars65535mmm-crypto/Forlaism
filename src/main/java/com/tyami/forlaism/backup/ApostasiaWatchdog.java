package com.tyami.forlaism.backup;

import com.tyami.forlaism.magusevoker.ApostasiaRuntime;
import com.tyami.forlaism.magusevoker.MagusEvokerManager;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * 番人。やることは pulse() に集約されていて、3つの場所から呼ばれる：
 *   - 番人スレッド自身（2秒ごと）
 *   - サーバーティックの中（tickPulse、2秒スロットル）
 *   - クライアントティック（蘇生だけ）
 * 監視プログラムの仕事を MinecraftServer の tick の中にも置くことで、
 * 番人を止める側はマイクラ自体のtickを止めるしかなくなる（＝ゲームを壊すしかない）。
 *
 * pulse() の内容：
 *   - スタンドダウン判定（正規撃破・未召喚なら金庫を空にしてロックを外し、自分も止まる）
 *   - heal()（退避領域の修復＋予備リスナーの維持）
 *   - tick経路の死活検知（サーバーティックは進んでるのにボスのハートビートが止まってる）
 *     → 死んでいると判断したらサーバースレッドへ直接駆動を依頼する最終手段に切り替える
 *   - 復元（フラグONなのにボスが動いてない → 外部バックアップから戻す）
 *
 * ループ全体を Throwable で包むので、割り込みでも強制停止（ThreadDeath）でも死なない。
 * 止まるのは stop() で明示されたとき（正規撃破時）だけ。
 */
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ApostasiaWatchdog {

    private static final long CHECK_INTERVAL_MS = 2000L;
    private static final long RESTORE_COOLDOWN_MS = 15000L;
    /** 起動直後はワールドがまだ回ってないので、誤復元を防ぐため少し待つ。 */
    private static final long STARTUP_GRACE_MS = 30000L;
    private static final long TICK_PULSE_INTERVAL_MS = 2000L;

    private static Thread thread;
    private static volatile long startedMs;
    private static volatile long lastRestoreMs;
    private static volatile long lastTickPulseMs = 0L;
    private static volatile boolean everStarted = false;
    private static volatile boolean stopped = false;
    /** onSummon() で武装されたかどうか（起動直後のスタンドダウン判定用）。 */
    private static volatile boolean armed = false;

    // 改ざん検知用
    private static volatile int attacksSurvived = 0;
    private static volatile int lastSeenServerTick = -1;
    private static volatile long lastSeenHeartbeat = -1L;
    private static volatile int tickDeadCycles = 0;

    private ApostasiaWatchdog() {}

    public static void start() {
        if (stopped) return;
        if (thread != null && thread.isAlive()) return;
        ApostasiaExternalStore.ensureDir();
        if (!everStarted) {
            everStarted = true;
            startedMs = System.currentTimeMillis();
        }
        // スレッド名は付けない（名前で狙われないように。デフォルトの Thread-N のまま）
        thread = new Thread(ApostasiaWatchdog::run);
        thread.setDaemon(true);
        thread.start();
        ApostasiaExternalStore.log("watchdog started");
    }

    /** 召喚時に再稼働させる。 */
    public static void arm() {
        armed = true;
        stopped = false;
        start();
    }

    /** 撃破時に止める。以後は ensureRunning() でも蘇生しない。 */
    public static void stop() {
        stopped = true;
        Thread t = thread;
        if (t != null) {
            t.interrupt();
        }
    }

    /** ティック側から呼ばれる。番人が落とされていたら蘇生する（止められていたらしない）。 */
    public static void ensureRunning() {
        if (stopped) return;
        if (thread == null || !thread.isAlive()) {
            start();
        }
    }

    /**
     * サーバーティックの中から呼ばれる番人の仕事。
     * 番人スレッドが死んでいても、この経路（MinecraftServer 自身のtick）で復旧できる。
     */
    public static void tickPulse() {
        if (stopped) return;
        ensureRunning();
        long now = System.currentTimeMillis();
        if (now - lastTickPulseMs < TICK_PULSE_INTERVAL_MS) return;
        lastTickPulseMs = now;
        try {
            pulse();
        } catch (Throwable ignored) {
        }
    }

    /** クライアント側からの蘇生経路（サーバー側の経路が切られてもこちらは残る）。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ensureRunning();
    }

    private static synchronized void pulse() {
        if (stopped) return;

        int flag = ApostasiaExternalStore.flagState();
        if (ApostasiaExternalStore.isLegitDefeat()
                || (!armed && (ApostasiaExternalStore.bootFlagState() == 0
                        || (ApostasiaExternalStore.bootFlagState() < 0
                                && ApostasiaExternalStore.getStateJson() == null)))) {
            // 守るものが無い（撃破済み・未召喚）。金庫を空にしてロックを外し、自分も止まる。
            // ※メモリ上のフラグが0になっただけ（書き消し）では止まらない。
            //   起動時の記録と撃破ラッチで判定する。
            ApostasiaExternalStore.standDown();
            stopped = true;
            return;
        }

        // 退避領域の自己修復（削除・改変されたら金庫から戻す）
        ApostasiaExternalStore.heal();

        detectTickDeathAndDrive();

        long now = System.currentTimeMillis();
        if (everStarted && now - startedMs >= STARTUP_GRACE_MS) {
            if (ApostasiaExternalStore.getStateJson() == null) {
                // 召喚されたことがないのでやることはない
            } else if (ApostasiaExternalStore.isFlagOn()
                    && !ApostasiaExternalStore.isBossRunning()
                    && now - lastRestoreMs >= RESTORE_COOLDOWN_MS) {
                lastRestoreMs = System.currentTimeMillis();
                try {
                    ApostasiaExternalStore.restoreFromBackup();
                    ApostasiaExternalStore.log("watchdog: restore triggered from external backup");
                } catch (Throwable t) {
                    ApostasiaExternalStore.log("watchdog: restore failed: " + t);
                }
            }
        }
    }

    /**
     * tick経路が死んでいる（サーバーティックは進んでいるのにボスのハートビートが止まっている）
     * ことを検知したら、サーバースレッドへ直接駆動を依頼する。
     * 通常経路が復活すればマネージャー側の二重駆動ガードが効いて何も起きない。
     */
    private static void detectTickDeathAndDrive() {
        try {
            if (!ApostasiaExternalStore.isFlagOn()) {
                tickDeadCycles = 0;
                lastSeenServerTick = -1;
                lastSeenHeartbeat = -1L;
                return;
            }
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) return;

            int tc = server.getTickCount();
            long hb = ApostasiaExternalStore.getHeartbeatMs();
            long now = System.currentTimeMillis();
            boolean advanced = lastSeenServerTick >= 0 && tc > lastSeenServerTick;
            boolean sameHb = hb == lastSeenHeartbeat;
            lastSeenServerTick = tc;
            lastSeenHeartbeat = hb;

            if (advanced && sameHb && hb > 0L && now - hb > 6000L) {
                tickDeadCycles++;
                if (tickDeadCycles == 2) {
                    ApostasiaExternalStore.log("tamper suspected: TICK_ROUTE_DEAD (server tick advancing, heartbeat stale)");
                }
                if (tickDeadCycles >= 2) {
                    driveViaServerExecute(server);
                }
            } else {
                tickDeadCycles = 0;
            }
        } catch (Throwable ignored) {
        }
    }

    private static void driveViaServerExecute(MinecraftServer server) {
        Class<?> bm = ApostasiaRuntime.backupManagerClass();
        server.execute(() -> {
            try {
                if (bm != null) {
                    bm.getMethod("onServerTick", MinecraftServer.class).invoke(null, server);
                } else {
                    MagusEvokerManager.onServerTick(server);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    private static void run() {
        while (true) {
            try {
                if (stopped) return;
                pulse();
                Thread.sleep(CHECK_INTERVAL_MS);
            } catch (Throwable t) {
                // 割り込み・強制停止（ThreadDeath含む）でも死なない。止まるのは stop() のときだけ。
                if (stopped) return;
                int n = ++attacksSurvived;
                if (n == 1 || n % 20 == 0) {
                    try {
                        ApostasiaExternalStore.log("tamper: thread attack survived x" + n + ": " + t.getClass().getSimpleName());
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }
}
