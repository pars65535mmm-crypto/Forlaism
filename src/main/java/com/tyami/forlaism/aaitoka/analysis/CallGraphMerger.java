package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.CallGraph;
import com.tyami.forlaism.aaitoka.graph.MethodNode;
import com.tyami.forlaism.aaitoka.graph.MethodReference;
import com.tyami.forlaism.aaitoka.runtime.RuntimeCallGraph;
import com.tyami.forlaism.aaitoka.runtime.TraceEventHandler;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 静的CallGraphとRuntimeCallGraphを統合する。
 *
 * 静的解析で発見された呼び出し関係と、
 * 実行時に観測された呼び出し関係を照合する。
 */
public final class CallGraphMerger {

    private CallGraphMerger() {
    }

    /**
     * 2種類のCallGraphを統合する。
     */
    public static MergedCallGraph merge(
            CallGraph staticGraph,
            RuntimeCallGraph runtimeGraph
    ) {

        Objects.requireNonNull(staticGraph);
        Objects.requireNonNull(runtimeGraph);

        Map<CallKey, MutableCall> merged =
                new LinkedHashMap<>();

        // --------------------------------
        // 静的解析結果を登録
        // --------------------------------

        for (MethodReference reference :
                staticGraph.getAllReferences()) {

            CallKey key = new CallKey(
                    reference.caller(),
                    reference.callee()
            );

            MutableCall call = merged.computeIfAbsent(
                    key,
                    ignored -> new MutableCall(
                            reference.caller(),
                            reference.callee()
                    )
            );

            call.staticReference = true;
            call.opcodes.add(reference.opcode());
        }

        // --------------------------------
        // 動的解析結果を登録
        // --------------------------------

        for (RuntimeCallGraph.RuntimeCall runtimeCall :
                runtimeGraph.getAllCalls()) {

            CallKey key = new CallKey(
                    runtimeCall.caller(),
                    runtimeCall.callee()
            );

            MutableCall call = merged.computeIfAbsent(
                    key,
                    ignored -> new MutableCall(
                            runtimeCall.caller(),
                            runtimeCall.callee()
                    )
            );

            call.runtimeObserved = true;

            call.observationCount =
                    runtimeCall.observationCount();

            call.eventCounts.putAll(
                    runtimeCall.eventCounts()
            );

            call.firstObserved =
                    runtimeCall.firstObserved();

            call.lastObserved =
                    runtimeCall.lastObserved();
        }

        // --------------------------------
        // 統合結果を生成
        // --------------------------------

        List<MergedCall> result = new ArrayList<>();

        for (MutableCall call : merged.values()) {

            result.add(call.toMergedCall());
        }

        return new MergedCallGraph(result);
    }

    /**
     * 呼び出し関係の識別キー。
     */
    private record CallKey(
            MethodNode caller,
            MethodNode callee
    ) {
    }

    /**
     * 統合処理中に使用する一時データ。
     */
    private static final class MutableCall {

        private final MethodNode caller;
        private final MethodNode callee;

        private boolean staticReference;
        private boolean runtimeObserved;

        private long observationCount;

        private final List<Integer> opcodes =
                new ArrayList<>();

        private final EnumMap<
                TraceEventHandler.EventType,
                Long
        > eventCounts = new EnumMap<>(
                TraceEventHandler.EventType.class
        );

        private Instant firstObserved;
        private Instant lastObserved;

        private MutableCall(
                MethodNode caller,
                MethodNode callee
        ) {
            this.caller = caller;
            this.callee = callee;
        }

        private MergedCall toMergedCall() {

            Evidence evidence;

            if (staticReference && runtimeObserved) {
                evidence = Evidence.BOTH;
            } else if (staticReference) {
                evidence = Evidence.STATIC_ONLY;
            } else {
                evidence = Evidence.RUNTIME_ONLY;
            }

            return new MergedCall(
                    caller,
                    callee,
                    evidence,
                    observationCount,
                    opcodes,
                    eventCounts,
                    firstObserved,
                    lastObserved
            );
        }
    }

    /**
     * 呼び出し関係の証拠。
     */
    public enum Evidence {

        /**
         * 静的解析でのみ発見。
         */
        STATIC_ONLY,

        /**
         * 実行時にのみ観測。
         */
        RUNTIME_ONLY,

        /**
         * 両方で発見。
         */
        BOTH
    }

    /**
     * 統合された1つの呼び出し関係。
     */
    public record MergedCall(
            MethodNode caller,
            MethodNode callee,
            Evidence evidence,
            long observationCount,
            List<Integer> opcodes,
            Map<TraceEventHandler.EventType, Long> eventCounts,
            Instant firstObserved,
            Instant lastObserved
    ) {

        public MergedCall {

            Objects.requireNonNull(caller);
            Objects.requireNonNull(callee);
            Objects.requireNonNull(evidence);

            opcodes = List.copyOf(opcodes);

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
         * 指定されたイベントで観測された回数。
         */
        public long getEventCount(
                TraceEventHandler.EventType type
        ) {

            return eventCounts.getOrDefault(type, 0L);
        }

        /**
         * 呼び出し関係の識別文字列。
         */
        public String getId() {

            return caller.getId()
                    + " -> "
                    + callee.getId();
        }

        /**
         * 実行時に観測されたか。
         */
        public boolean wasObserved() {
            return observationCount > 0;
        }

        /**
         * 静的解析で発見されたか。
         */
        public boolean wasFoundStatically() {

            return evidence == Evidence.STATIC_ONLY
                    || evidence == Evidence.BOTH;
        }
    }

    /**
     * 統合済みCallGraph。
     */
    public static final class MergedCallGraph {

        private final List<MergedCall> calls;

        private MergedCallGraph(List<MergedCall> calls) {
            this.calls = List.copyOf(calls);
        }

        /**
         * すべての呼び出し関係を取得。
         */
        public List<MergedCall> getAllCalls() {
            return calls;
        }

        /**
         * 指定したメソッドの呼び出し先を取得。
         */
        public List<MergedCall> getCallees(
                MethodNode caller
        ) {

            List<MergedCall> result = new ArrayList<>();

            for (MergedCall call : calls) {

                if (call.caller().equals(caller)) {
                    result.add(call);
                }
            }

            return List.copyOf(result);
        }

        /**
         * 指定したメソッドの呼び出し元を取得。
         */
        public List<MergedCall> getCallers(
                MethodNode callee
        ) {

            List<MergedCall> result = new ArrayList<>();

            for (MergedCall call : calls) {

                if (call.callee().equals(callee)) {
                    result.add(call);
                }
            }

            return List.copyOf(result);
        }

        /**
         * 指定した証拠種別だけを取得。
         */
        public List<MergedCall> getByEvidence(
                Evidence evidence
        ) {

            return calls.stream()
                    .filter(call ->
                            call.evidence() == evidence
                    )
                    .toList();
        }

        /**
         * 特定イベントで観測された呼び出しを取得。
         */
        public List<MergedCall> getObservedByEvent(
                TraceEventHandler.EventType eventType
        ) {

            return calls.stream()
                    .filter(call ->
                            call.getEventCount(eventType) > 0
                    )
                    .toList();
        }

        /**
         * 呼び出し関係の総数。
         */
        public int size() {
            return calls.size();
        }

        /**
         * 静的・動的両方で発見された数。
         */
        public long getBothCount() {

            return count(Evidence.BOTH);
        }

        /**
         * 静的解析だけで発見された数。
         */
        public long getStaticOnlyCount() {

            return count(Evidence.STATIC_ONLY);
        }

        /**
         * 動的解析だけで発見された数。
         */
        public long getRuntimeOnlyCount() {

            return count(Evidence.RUNTIME_ONLY);
        }

        private long count(Evidence evidence) {

            return calls.stream()
                    .filter(call ->
                            call.evidence() == evidence
                    )
                    .count();
        }
    }
}