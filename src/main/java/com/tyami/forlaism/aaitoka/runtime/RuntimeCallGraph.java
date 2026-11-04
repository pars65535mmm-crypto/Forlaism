package com.tyami.forlaism.aaitoka.runtime;

import com.tyami.forlaism.aaitoka.graph.MethodNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 実行時に観測されたメソッド呼び出し関係を蓄積する。
 *
 * 静的解析によるCallGraphとは独立して管理する。
 */
public final class RuntimeCallGraph {

    /**
     * 呼び出し関係の保存先。
     */
    private final Map<CallKey, CallStatistics> calls =
            new LinkedHashMap<>();

    private long totalObservations;

    /**
     * StackTraceの解析結果を登録する。
     */
    public synchronized void record(
            TraceEventHandler.EventTrace event
    ) {

        Objects.requireNonNull(event);

        record(
                event.stackTrace(),
                event.eventType()
        );
    }

    /**
     * StackTraceを登録する。
     */
    public synchronized void record(
            StackTraceAnalyzer.TraceSnapshot snapshot,
            TraceEventHandler.EventType eventType
    ) {

        Objects.requireNonNull(snapshot);
        Objects.requireNonNull(eventType);

        List<StackTraceAnalyzer.ObservedCall> observedCalls =
                snapshot.getObservedCalls();

        for (StackTraceAnalyzer.ObservedCall observed : observedCalls) {

            CallKey key = new CallKey(
                    observed.caller(),
                    observed.callee()
            );

            CallStatistics statistics = calls.computeIfAbsent(
                    key,
                    ignored -> new CallStatistics(
                            observed.caller(),
                            observed.callee()
                    )
            );

            statistics.record(eventType, snapshot.timestamp());

            totalObservations++;
        }
    }

    /**
     * 呼び出し関係をすべて取得する。
     */
    public synchronized List<RuntimeCall> getAllCalls() {

        List<RuntimeCall> result = new ArrayList<>();

        for (CallStatistics statistics : calls.values()) {
            result.add(statistics.toRuntimeCall());
        }

        return List.copyOf(result);
    }

    /**
     * 指定したメソッドから呼び出されたメソッドを取得する。
     */
    public synchronized List<RuntimeCall> getCallees(
            MethodNode caller
    ) {

        Objects.requireNonNull(caller);

        List<RuntimeCall> result = new ArrayList<>();

        for (CallStatistics statistics : calls.values()) {

            if (statistics.caller.equals(caller)) {
                result.add(statistics.toRuntimeCall());
            }
        }

        return List.copyOf(result);
    }

    /**
     * 指定したメソッドを呼び出したメソッドを取得する。
     */
    public synchronized List<RuntimeCall> getCallers(
            MethodNode callee
    ) {

        Objects.requireNonNull(callee);

        List<RuntimeCall> result = new ArrayList<>();

        for (CallStatistics statistics : calls.values()) {

            if (statistics.callee.equals(callee)) {
                result.add(statistics.toRuntimeCall());
            }
        }

        return List.copyOf(result);
    }

    /**
     * 特定の呼び出し関係を取得する。
     */
    public synchronized RuntimeCall getCall(
            MethodNode caller,
            MethodNode callee
    ) {

        CallStatistics statistics = calls.get(
                new CallKey(caller, callee)
        );

        return statistics == null
                ? null
                : statistics.toRuntimeCall();
    }

    /**
     * 観測された呼び出し関係の数。
     */
    public synchronized int getUniqueCallCount() {
        return calls.size();
    }

    /**
     * 観測された呼び出し回数の合計。
     */
    public synchronized long getTotalObservations() {
        return totalObservations;
    }

    /**
     * 蓄積したデータをすべて消去する。
     */
    public synchronized void clear() {
        calls.clear();
        totalObservations = 0;
    }

    /**
     * 呼び出し関係を識別するキー。
     */
    private record CallKey(
            MethodNode caller,
            MethodNode callee
    ) {
    }

    /**
     * 呼び出し関係ごとの統計情報。
     */
    private static final class CallStatistics {

        private final MethodNode caller;
        private final MethodNode callee;

        private final EnumMap<
                TraceEventHandler.EventType,
                Long
        > eventCounts = new EnumMap<>(
                TraceEventHandler.EventType.class
        );

        private long count;

        private Instant firstObserved;
        private Instant lastObserved;

        private CallStatistics(
                MethodNode caller,
                MethodNode callee
        ) {
            this.caller = caller;
            this.callee = callee;
        }

        private void record(
                TraceEventHandler.EventType eventType,
                Instant timestamp
        ) {

            count++;

            eventCounts.merge(
                    eventType,
                    1L,
                    Long::sum
            );

            if (firstObserved == null
                    || timestamp.isBefore(firstObserved)) {

                firstObserved = timestamp;
            }

            if (lastObserved == null
                    || timestamp.isAfter(lastObserved)) {

                lastObserved = timestamp;
            }
        }

        private RuntimeCall toRuntimeCall() {

            return new RuntimeCall(
                    caller,
                    callee,
                    count,
                    eventCounts,
                    firstObserved,
                    lastObserved
            );
        }
    }

    /**
     * 外部に公開する呼び出し統計。
     */
    public record RuntimeCall(
            MethodNode caller,
            MethodNode callee,
            long observationCount,
            Map<TraceEventHandler.EventType, Long> eventCounts,
            Instant firstObserved,
            Instant lastObserved
    ) {

        public RuntimeCall {

            Objects.requireNonNull(caller);
            Objects.requireNonNull(callee);

            EnumMap<
                    TraceEventHandler.EventType,
                    Long
            > copy = new EnumMap<>(
                    TraceEventHandler.EventType.class
            );

            copy.putAll(eventCounts);

            eventCounts = Collections.unmodifiableMap(copy);
        }

        /**
         * 特定イベントで観測された回数。
         */
        public long getEventCount(
                TraceEventHandler.EventType eventType
        ) {

            return eventCounts.getOrDefault(
                    eventType,
                    0L
            );
        }

        /**
         * 呼び出し関係の識別文字列。
         */
        public String getId() {

            return caller.getId()
                    + " -> "
                    + callee.getId();
        }
    }
}