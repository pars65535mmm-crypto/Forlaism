package com.tyami.forlaism.aaitoka.mkr;

import com.tyami.forlaism.annihilation.TrialHaloEngine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * MKR（適応即死エンジン）の中枢。
 * 敵の解析、AIによる即興即死コード生成、コンパイル、適応（ガコン…！）、執行、
 * そして【蘇生監視＆自動再適応ループ】を統合管理する。
 */
public final class MkrEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger(MkrEngine.class);

    private static final ScheduledExecutorService REBIRTH_WATCHER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "MKR-Rebirth-Watcher");
                t.setDaemon(true);
                return t;
            });

    /**
     * クラスごとの適応キャッシュ。一度適応した敵クラスには即座に即死を撃ち込める。
     */
    private static final Map<Class<?>, MkrDynamicAnnihilator> ADAPTATION_CACHE = new ConcurrentHashMap<>();

    private MkrEngine() {
    }

    /**
     * キャッシュをクリアする。
     */
    public static void clearCache() {
        ADAPTATION_CACHE.clear();
    }

    /**
     * 初回適応のエントリポイント。
     */
    public static void adaptAndAnnihilate(ServerLevel level, Entity target, Player caster) {
        adaptAndAnnihilate(level, target, caster, 1, null);
    }

    /**
     * 段階的適応（多段適応・蘇生ループ）を伴う即死執行。
     *
     * @param level        ワールド
     * @param target       対象Entity
     * @param caster       発動者
     * @param stage        適応段階（1, 2, 3...）
     * @param previousCode 前回の適応コード（蘇生時にAIへ渡すフィードバック）
     */
    public static void adaptAndAnnihilate(
            ServerLevel level,
            Entity target,
            Player caster,
            int stage,
            String previousCode
    ) {
        if (target == null || (!target.isAlive() && target.isRemoved())) {
            return;
        }

        Class<?> targetClass = target.getClass();

        // 初回でかつ既に適応済みコードがある場合 -> 即座に執行
        if (stage == 1) {
            MkrDynamicAnnihilator cachedAnnihilator = ADAPTATION_CACHE.get(targetClass);
            if (cachedAnnihilator != null) {
                caster.sendSystemMessage(Component.literal("§6§l[MKR] §f既に適応済みの理を発動！ (§e" + targetClass.getSimpleName() + "§f)"));
                caster.displayClientMessage(Component.literal("§6§l『適応済み』 §f即座に即死を執行！"), true);
                playAdaptationEffects(level, target);
                executeAnnihilator(level, target, caster, cachedAnnihilator);
                scheduleRebirthCheck(level, target, caster, stage, null);
                return;
            }
        }

        // 未適応または蘇生後の更なる適応
        if (stage > 1) {
            caster.sendSystemMessage(Component.literal("§c§l[MKR] 『ガコン……！』 対象の蘇生・耐久を確認。更なる適応（第" + stage + "段階）を開始！"));
            caster.displayClientMessage(Component.literal("§c⚡ §6§l[MKR ADAPTING STAGE " + stage + "] §f蘇生ギミックを解剖中... §e_"), true);
        } else {
            caster.sendSystemMessage(Component.literal("§e[MKR] 対象の不死身ロジックを解剖中... (§f" + targetClass.getSimpleName() + "§e)"));
            caster.displayClientMessage(Component.literal("§e⚡ §6§l[MKR THINKING] §f接続・思考準備中... §e_"), true);
        }

        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.5F, 0.8F);

        // 電光掲示板用バッファ
        StringBuilder outputBuffer = new StringBuilder();

        Consumer<String> onChunk = chunk -> {
            outputBuffer.append(chunk);
            String sanitized = outputBuffer.toString().replace('\n', ' ').replace('\r', ' ');
            String displayOverlay = sanitized;
            if (displayOverlay.length() > 35) {
                displayOverlay = displayOverlay.substring(displayOverlay.length() - 35);
            }

            final String finalText = "§e⚡ §6§l[MKR STAGE " + stage + "] §f" + displayOverlay + " §e_";
            level.getServer().execute(() -> {
                if (caster.isAlive()) {
                    caster.displayClientMessage(Component.literal(finalText), true);
                }
            });
        };

        // 非同期で解剖＆AI生成
        CompletableFuture.supplyAsync(() -> {
            String report = MkrTargetInspector.inspect(target);
            LOGGER.info("[MKR Stage {}] Generated Target Diagnosis:\n{}", stage, report);
            return report;
        }).thenCompose(report -> MkrOllamaClient.requestAnnihilationCode(report, stage, previousCode, onChunk))
                .thenApply(javaCode -> {
                    LOGGER.info("[MKR Stage {}] AI Generated Code:\n{}", stage, javaCode);

                    level.getServer().execute(() -> {
                        if (caster.isAlive()) {
                            caster.displayClientMessage(Component.literal("§b⚙ §l[MKR COMPILING] §f第" + stage + "段階の即死コードをコンパイル中..."), true);
                        }
                    });

                    try {
                        MkrDynamicAnnihilator compiled = MkrInMemoryCompiler.compile(
                                "com.tyami.forlaism.aaitoka.mkr.generated.DynamicMkrExecution",
                                javaCode
                        );
                        return new ExecutionPayload(compiled, javaCode);
                    } catch (Exception e) {
                        LOGGER.error("[MKR Stage {}] Compilation failed", stage, e);
                        MkrDynamicAnnihilator fallback = (lvl, tgt, plr) -> TrialHaloEngine.erase(lvl, tgt);
                        return new ExecutionPayload(fallback, javaCode);
                    }
                }).thenAccept(payload -> {
                    level.getServer().execute(() -> {
                        ADAPTATION_CACHE.put(targetClass, payload.annihilator);

                        playAdaptationEffects(level, target);
                        caster.sendSystemMessage(Component.literal("§6§l[MKR] 『ガコン……！』 第" + stage + "段階の適応を完了した。即興即死コードを執行！"));
                        caster.displayClientMessage(Component.literal("§6§l『ガコン……！』 §c第" + stage + "段階適応完了・即死執行！"), true);

                        executeAnnihilator(level, target, caster, payload.annihilator);

                        // 💥【蘇生監視タイマー開始】
                        // 倒したあと少し待って、もし蘇ったら自動で再送する！
                        scheduleRebirthCheck(level, target, caster, stage, payload.rawCode);
                    });
                }).exceptionally(ex -> {
                    level.getServer().execute(() -> {
                        caster.sendSystemMessage(Component.literal("§c[MKR] 適応エラー発生のため物理強制パージ執行: " + ex.getMessage()));
                        LOGGER.error("[MKR] Adaptation error", ex);
                        TrialHaloEngine.erase(level, target);
                    });
                    return null;
                });
    }

    /**
     * 倒したあと2.0秒待って、対象が蘇生・生存しているかを監視する。
     */
    private static void scheduleRebirthCheck(
            ServerLevel level,
            Entity target,
            Player caster,
            int currentStage,
            String lastCode
    ) {
        REBIRTH_WATCHER.schedule(() -> {
            level.getServer().execute(() -> {
                // 生存・蘇生判定
                boolean stillAlive = target.isAlive() || !target.isRemoved();
                if (target instanceof LivingEntity living && living.getHealth() > 0.0F) {
                    stillAlive = true;
                }

                if (stillAlive) {
                    // 蘇生を検知！ キャッシュを破棄して更なる適応へ
                    ADAPTATION_CACHE.remove(target.getClass());

                    if (currentStage < 5) {
                        caster.sendSystemMessage(Component.literal("§c§l[MKR] ⚠ 対象の蘇生を検知！ 息の根を止めるため、第" + (currentStage + 1) + "段階の適応へ移行する！"));
                        adaptAndAnnihilate(level, target, caster, currentStage + 1, lastCode);
                    } else {
                        // 5回目以上の場合は最終奥義パージ
                        caster.sendSystemMessage(Component.literal("§4§l[MKR] 限界突破適応：対象の完全抹消深層パージを執行！"));
                        TrialHaloEngine.erase(level, target);
                    }
                } else {
                    // 完全に消滅していることを確認！
                    caster.sendSystemMessage(Component.literal("§a§l[MKR] 対象の完全消滅を確認。適応完了！"));
                    caster.displayClientMessage(Component.literal("§a§l[MKR] 完全消滅確認（適応完了）"), true);
                }
            });
        }, 2000, TimeUnit.MILLISECONDS);
    }

    private static void executeAnnihilator(ServerLevel level, Entity target, Player caster, MkrDynamicAnnihilator annihilator) {
        try {
            annihilator.execute(level, target, caster);
        } catch (Throwable t) {
            LOGGER.error("[MKR] Exception in dynamic annihilator execution", t);
        }

        if (target.isAlive() || !target.isRemoved()) {
            try {
                if (target instanceof LivingEntity living) {
                    living.setHealth(0.0F);
                }
                TrialHaloEngine.erase(level, target);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void playAdaptationEffects(ServerLevel level, Entity target) {
        double x = target.getX();
        double y = target.getY() + target.getBbHeight() / 2.0;
        double z = target.getZ();

        level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.5F);
        level.playSound(null, x, y, z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, x, y, z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 1.2F, 1.8F);

        level.sendParticles(ParticleTypes.SONIC_BOOM, x, y, z, 3, 0.1, 0.1, 0.1, 0.0);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 50, 0.8, 0.8, 0.8, 0.1);
        level.sendParticles(ParticleTypes.PORTAL, x, y, z, 100, 1.0, 1.0, 1.0, 0.5);
    }

    private record ExecutionPayload(MkrDynamicAnnihilator annihilator, String rawCode) {
    }
}
