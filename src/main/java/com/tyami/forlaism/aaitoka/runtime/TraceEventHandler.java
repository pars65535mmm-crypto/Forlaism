package com.tyami.forlaism.aaitoka.runtime;

import net.minecraft.world.entity.LivingEntity;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * ForgeイベントとStackTraceAnalyzerを接続する。
 *
 * Entityに関係するイベントが発生した際、
 * 実際に実行されているメソッドの呼び出し経路を取得する。
 */
public final class TraceEventHandler {

    private static final int MAX_HISTORY = 256;

    private final List<EventTrace> history =
            new CopyOnWriteArrayList<>();

    private final Consumer<EventTrace> traceListener;

    private boolean enabled = true;

    public TraceEventHandler() {
        this(null);
    }

    public TraceEventHandler(
            Consumer<EventTrace> traceListener
    ) {
        this.traceListener = traceListener;
    }

    /**
     * Forgeイベントバスに登録する。
     */
    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    /**
     * Forgeイベントバスから登録解除する。
     */
    public void unregister() {
        MinecraftForge.EVENT_BUS.unregister(this);
    }

    /**
     * 解析の有効・無効を切り替える。
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 攻撃を受けた瞬間。
     */
    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {

        capture(
                event.getEntity(),
                EventType.ATTACK,
                event.getSource().getMsgId(),
                event.getAmount()
        );
    }

    /**
     * ダメージ処理が発生した瞬間。
     */
    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {

        capture(
                event.getEntity(),
                EventType.HURT,
                event.getSource().getMsgId(),
                event.getAmount()
        );
    }

    /**
     * 軽減処理後のダメージが適用される直前。
     */
    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent event) {

        capture(
                event.getEntity(),
                EventType.DAMAGE,
                event.getSource().getMsgId(),
                event.getAmount()
        );
    }

    /**
     * 死亡処理が発生した瞬間。
     */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {

        capture(
                event.getEntity(),
                EventType.DEATH,
                event.getSource().getMsgId(),
                0.0F
        );
    }

    /**
     * StackTraceを取得して保存する。
     */
    private void capture(
            LivingEntity entity,
            EventType eventType,
            String damageType,
            float amount
    ) {

        if (!enabled) {
            return;
        }

        StackTraceAnalyzer.TraceSnapshot snapshot =
                StackTraceAnalyzer.capture(256);

        EventTrace trace = new EventTrace(
                eventType,
                entity.getUUID(),
                entity.getType().toString(),
                entity.getName().getString(),
                entity.level().dimension().location().toString(),
                damageType,
                amount,
                entity.getHealth(),
                entity.getMaxHealth(),
                snapshot
        );

        addHistory(trace);

        if (traceListener != null) {
            traceListener.accept(trace);
        }
    }

    /**
     * 履歴を追加する。
     */
    private void addHistory(EventTrace trace) {

        history.add(trace);

        while (history.size() > MAX_HISTORY) {
            history.remove(0);
        }
    }

    /**
     * 履歴を取得する。
     */
    public List<EventTrace> getHistory() {
        return List.copyOf(history);
    }

    /**
     * 履歴を消去する。
     */
    public void clearHistory() {
        history.clear();
    }

    /**
     * イベント種別。
     */
    public enum EventType {
        ATTACK,
        HURT,
        DAMAGE,
        DEATH
    }

    /**
     * イベント発生時の解析結果。
     */
    public record EventTrace(
            EventType eventType,
            UUID entityUUID,
            String entityType,
            String entityName,
            String dimension,
            String damageType,
            float amount,
            float health,
            float maxHealth,
            StackTraceAnalyzer.TraceSnapshot stackTrace
    ) {
    }
}