package com.tyami.forlaism.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tyami.forlaism.Forlaism;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 段階5の最終演出。
 * 1秒間だけ世界を白と黒にして、その後CPU・メモリ・GPUへ負荷をかけて溶かす。
 * 最後は自分で落ちず、子プロセスに外から殺してもらう
 * （Unixは SIGSEGV、Windowsは TerminateProcess で終了コード 0xC0000005 = -1073741819）。
 * 子プロセスを生めなかったときだけ Unsafe 経由のフォールバックに切り替える。
 * 自前のログは一切出さない。
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(
        modid = "forlaism",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public final class ClientDoomHandler {

    private static PostChain chain;
    private static boolean active = false;
    private static boolean overloaded = false;
    private static boolean calm = false;
    private static boolean done = false;
    private static long startedAtMillis = 0L;
    private static long overloadStartMillis = 0L;
    private static long lastFxMillis = 0L;
    private static long lastHurtSec = -1L;
    private static int fxCount = 0;
    private static int chatStep = 0;

    /** 負荷スレッドが回っている間だけ true。スレッド名は付けない（デフォルト名のまま）。 */
    private static volatile boolean running = false;

    /** メモリ確保側が限界に達したときに立てる。 */
    private static volatile boolean memFail = false;

    /** 確保したメモリを保持し続けるための受け皿（GCされないように）。 */
    private static final List<byte[]> MEMORY_SINK = Collections.synchronizedList(new ArrayList<>());

    /** コードが最適化されて消えないように結果を溜める場所。 */
    private static volatile double sinkDouble = 0.0;

    private static final Random RANDOM = new Random();

    private ClientDoomHandler() {
    }

    public static void start() {
        if (active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        try {
            chain = new PostChain(
                    mc.getTextureManager(),
                    mc.getResourceManager(),
                    mc.getMainRenderTarget(),
                    new ResourceLocation(Forlaism.MOD_ID, "shaders/post/doom_monochrome.json")
            );
            chain.resize(mc.getWindow().getWidth(), mc.getWindow().getHeight());
        } catch (Throwable ignored) {
            chain = null;
        }
        active = true;
        overloaded = false;
        calm = false;
        done = false;
        startedAtMillis = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!active || chain == null) {
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        try {
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            if (overloaded && !calm) {
                long el = System.currentTimeMillis() - overloadStartMillis;
                int times = 15 + (int) Math.min(65, el / 50);
                for (int i = 0; i < times; i++) {
                    chain.process(event.getPartialTick());
                }
            } else {
                chain.process(event.getPartialTick());
            }
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!active || done) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!overloaded) {
            if (now - startedAtMillis >= 1000L) {
                beginOverload(now);
            }
            return;
        }
        if (calm) {
            return;
        }
        long el = now - overloadStartMillis;
        applyEffects(el, now);
        if (memFail || el >= 3600L) {
            finalSequence();
        }
    }

    private static void beginOverload(long now) {
        overloaded = true;
        overloadStartMillis = now;
        memFail = false;
        running = true;

        // --- CPU負荷: 全コアを忙しく回す（名前はデフォルトのまま） ---
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors()) * 2;
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                double x = 1.0;
                long counter = 0;
                while (running) {
                    x += Math.sqrt(Math.abs(x) + 1.0) * Math.sin(x);
                    x *= 1.0000001;
                    if (x > 1.0E9 || x < -1.0E9) {
                        x = 1.0;
                    }
                    if ((++counter & 0x3FFFFL) == 0) {
                        sinkDouble = x;
                    }
                }
            }).start();
        }

        // --- メモリ負荷: 掴んで離してを繰り返し、ヒープを圧迫する ---
        new Thread(() -> {
            try {
                while (running) {
                    byte[] chunk = new byte[32 * 1024 * 1024];
                    Arrays.fill(chunk, (byte) 0xFF);
                    synchronized (MEMORY_SINK) {
                        MEMORY_SINK.add(chunk);
                        // 上限まで掴んだら古いのを捨てて churn を続ける（枯渇手前で圧迫し続ける）
                        while (MEMORY_SINK.size() > 90) {
                            MEMORY_SINK.remove(0);
                        }
                    }
                    Thread.sleep(2L);
                }
            } catch (OutOfMemoryError oom) {
                memFail = true;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }).start();

        // --- 保険: 子プロセスの暗殺が失敗した場合のフォールバック（10秒後に落とす） ---
        new Thread(() -> {
            try {
                Thread.sleep(10000L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
            if (active && !done) {
                segfaultFallback();
                Runtime.getRuntime().halt(-1073741819);
            }
        }).start();
    }

    /** 溶けていく過程の演出。失敗しても最後の処理には進むように握りつぶす。 */
    private static void applyEffects(long el, long now) {
        try {
            if (now - lastFxMillis < 100L) {
                return;
            }
            lastFxMillis = now;
            fxCount++;

            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.player == null || mc.level == null) {
                return;
            }

            // チャット警告（段階的に切羽詰まっていく）
            if (chatStep == 0 && el > 700L) {
                chatStep = 1;
                mc.player.displayClientMessage(Component.literal("§c[警告] レンダラーが不安定になっています…"), false);
            } else if (chatStep == 1 && el > 1700L) {
                chatStep = 2;
                mc.player.displayClientMessage(Component.literal("§c[警告] メモリ不足が発生しました。ゲームを終了します…"), false);
            } else if (chatStep == 2 && el > 2700L) {
                chatStep = 3;
                mc.player.displayClientMessage(Component.literal("§4[緊急] 強制終了します"), false);
            }

            // 爆発と火花のパーティクルシャワー
            ParticleOptions[] opts = new ParticleOptions[]{
                    ParticleTypes.EXPLOSION, ParticleTypes.FLAME, ParticleTypes.LARGE_SMOKE,
                    ParticleTypes.ELECTRIC_SPARK, ParticleTypes.CRIT, ParticleTypes.PORTAL
            };
            int n = 6 + (int) Math.min(30, el / 120);
            double px = mc.player.getX();
            double py = mc.player.getY() + 1.0;
            double pz = mc.player.getZ();
            for (int i = 0; i < n; i++) {
                mc.level.addParticle(opts[RANDOM.nextInt(opts.length)],
                        px + (RANDOM.nextDouble() - 0.5) * 6.0,
                        py + RANDOM.nextDouble() * 3.0,
                        pz + (RANDOM.nextDouble() - 0.5) * 6.0,
                        (RANDOM.nextDouble() - 0.5) * 0.3,
                        RANDOM.nextDouble() * 0.2,
                        (RANDOM.nextDouble() - 0.5) * 0.3);
            }

            // カメラシェイク（だんだん激しく）
            double amp = Math.min(3.0, 0.5 + el / 1200.0);
            mc.player.setYRot(mc.player.getYRot() + (RANDOM.nextFloat() - 0.5F) * (float) amp);
            float newPitch = mc.player.getXRot() + (RANDOM.nextFloat() - 0.5F) * (float) amp;
            mc.player.setXRot(Math.max(-89.0F, Math.min(89.0F, newPitch)));

            // 被ダメージフラッシュ（赤い縁）
            long sec = now / 1000L;
            if (sec != lastHurtSec) {
                lastHurtSec = sec;
                mc.player.hurtTime = 12;
            }

            // 音もだんだん酷くなる
            if (fxCount % 3 == 0) {
                SoundEvent[] sounds = new SoundEvent[]{
                        SoundEvents.GENERIC_EXPLODE, SoundEvents.GHAST_SCREAM, SoundEvents.ENDERMAN_SCREAM,
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundEvents.WITHER_SPAWN, SoundEvents.PLAYER_LEVELUP
                };
                SoundEvent s = sounds[RANDOM.nextInt(sounds.length)];
                mc.getSoundManager().play(SimpleSoundInstance.forUI(s, 0.6F + RANDOM.nextFloat() * 0.8F));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 負荷を止めて色を戻し（直ったように見える）、子プロセスに暗殺を頼む。
     * 子プロセスが起動できなければ Unsafe 経由のフォールバックに切り替える。
     */
    private static void finalSequence() {
        calm = true;
        running = false;
        synchronized (MEMORY_SINK) {
            MEMORY_SINK.clear();
        }
        chain = null;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                mc.player.displayClientMessage(Component.literal("§4[緊急] プロセスを終了しています…"), false);
            }
        } catch (Throwable ignored) {
        }
        if (!spawnAssassin()) {
            segfaultFallback();
            Runtime.getRuntime().halt(-1073741819);
        }
    }

    /** 別プロセスからこのJVMを殺す。成功したら true（あとはそいつがやってくるのを待つだけ）。 */
    private static boolean spawnAssassin() {
        try {
            long pid = ProcessHandle.current().pid();
            String os = System.getProperty("os.name", "").toLowerCase();
            ProcessBuilder pb;
            if (os.contains("win")) {
                String script = "Start-Sleep -Milliseconds 800; "
                        + "Add-Type -Name K -Namespace N -MemberDefinition '[DllImport(\"kernel32.dll\")] public static extern bool TerminateProcess(System.IntPtr hProcess, uint uExitCode);'; "
                        + "$p = [System.Diagnostics.Process]::GetProcessById(" + pid + "); "
                        + "[N.K]::TerminateProcess($p.Handle, 3221225477)";
                pb = new ProcessBuilder("powershell", "-NoProfile", "-Command", script);
            } else {
                pb = new ProcessBuilder("/bin/sh", "-c", "sleep 1; kill -11 " + pid);
            }
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
            pb.start();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** フォールバック用。本物のSIGSEGVを起こす。Windowsでは終了コード 0xC0000005 (-1073741819) になる。 */
    private static void segfaultFallback() {
        try {
            Class<?> uc = Class.forName("sun.misc.Unsafe");
            Field fld = uc.getDeclaredField("theUnsafe");
            fld.setAccessible(true);
            Object u = fld.get(null);
            Method m = uc.getMethod("putLong", long.class, long.class);
            m.invoke(u, 0L, 0L);
        } catch (Throwable ignored) {
        }
    }
}
