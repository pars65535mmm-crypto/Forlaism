package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.MethodNode;
import com.tyami.forlaism.aaitoka.runtime.TraceEventHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * CallGraphから解析候補となるメソッドを抽出し、
 * 関連性に基づいてスコアリングする。
 *
 * スコアは解析優先度であり、
 * メソッドが実際にEntityを消去できることを保証しない。
 */
public final class CandidateScorer {

    private CandidateScorer() {
    }

    /**
     * メソッド名に対するスコア。
     */
    private static final Map<String, Double> METHOD_WEIGHTS =
            Map.ofEntries(

                    Map.entry("remove", 15.0),
                    Map.entry("removeentity", 25.0),
                    Map.entry("discard", 25.0),
                    Map.entry("kill", 20.0),
                    Map.entry("setremoved", 25.0),
                    Map.entry("onremoved", 12.0),

                    Map.entry("unload", 12.0),
                    Map.entry("detach", 10.0),
                    Map.entry("clear", 5.0),
                    Map.entry("delete", 15.0),
                    Map.entry("destroy", 15.0),

                    Map.entry("die", 15.0),
                    Map.entry("death", 12.0),
                    Map.entry("hurt", 5.0),
                    Map.entry("damage", 5.0),

                    Map.entry("addentity", 8.0),
                    Map.entry("tick", 2.0),
                    Map.entry("save", 2.0)
            );

    /**
     * クラス名に対するスコア。
     */
    private static final Map<String, Double> CLASS_WEIGHTS =
            Map.ofEntries(

                    Map.entry("entity", 15.0),
                    Map.entry("level", 8.0),
                    Map.entry("serverlevel", 12.0),
                    Map.entry("entitylookup", 25.0),
                    Map.entry("entitysection", 25.0),
                    Map.entry("persistententitysectionmanager", 30.0),

                    Map.entry("chunk", 8.0),
                    Map.entry("world", 5.0),
                    Map.entry("server", 5.0),
                    Map.entry("tracker", 8.0)
            );

    /**
     * 統合CallGraphから候補を生成する。
     */
    public static ScoringResult score(
            CallGraphMerger.MergedCallGraph graph
    ) {

        Objects.requireNonNull(graph);

        Map<MethodNode, MutableCandidate> candidates =
                new LinkedHashMap<>();

        for (CallGraphMerger.MergedCall call :
                graph.getAllCalls()) {

            MethodNode caller = call.caller();
            MethodNode callee = call.callee();

            MutableCandidate callerCandidate =
                    candidates.computeIfAbsent(
                            caller,
                            MutableCandidate::new
                    );

            MutableCandidate calleeCandidate =
                    candidates.computeIfAbsent(
                            callee,
                            MutableCandidate::new
                    );

            // 呼び出し関係の情報を登録
            callerCandidate.outgoingCount++;
            calleeCandidate.incomingCount++;

            // 静的解析で発見された関係
            if (call.wasFoundStatically()) {
                callerCandidate.staticReferences++;
                calleeCandidate.staticReferences++;
            }

            // 実行時に観測された関係
            if (call.wasObserved()) {
                callerCandidate.runtimeReferences++;
                calleeCandidate.runtimeReferences++;
            }

            // イベントごとの観測回数
            for (TraceEventHandler.EventType eventType :
                    TraceEventHandler.EventType.values()) {

                long count = call.getEventCount(eventType);

                if (count > 0) {

                    callerCandidate.addEventCount(
                            eventType,
                            count
                    );

                    calleeCandidate.addEventCount(
                            eventType,
                            count
                    );
                }
            }
        }

        // --------------------------------
        // スコア計算
        // --------------------------------

        List<Candidate> results = new ArrayList<>();

        for (MutableCandidate mutable : candidates.values()) {

            Candidate candidate = calculate(mutable);

            results.add(candidate);
        }

        // スコアの高い順に並べる
        results.sort(
                Comparator.comparingDouble(Candidate::score)
                        .reversed()
        );

        return new ScoringResult(results);
    }

    /**
     * 個別メソッドのスコアを計算する。
     */
    private static Candidate calculate(
            MutableCandidate candidate
    ) {

        double score = 0.0;

        List<String> reasons = new ArrayList<>();

        String methodName =
                candidate.method.name().toLowerCase();

        String className =
                candidate.method.getClassName().toLowerCase();

        // --------------------------------
        // メソッド名
        // --------------------------------

        for (Map.Entry<String, Double> entry :
                METHOD_WEIGHTS.entrySet()) {

            String keyword = entry.getKey();

            if (methodName.equals(keyword)) {

                score += entry.getValue();

                reasons.add(
                        "Method name: " + keyword
                );

            } else if (
                    methodName.contains(keyword)
            ) {

                // 部分一致は完全一致より弱く評価
                double value = entry.getValue() * 0.5;

                score += value;

                reasons.add(
                        "Method name contains: " + keyword
                );
            }
        }

        // --------------------------------
        // クラス名
        // --------------------------------

        for (Map.Entry<String, Double> entry :
                CLASS_WEIGHTS.entrySet()) {

            String keyword = entry.getKey();

            if (className.contains(keyword)) {

                score += entry.getValue();

                reasons.add(
                        "Class name contains: " + keyword
                );
            }
        }

        // --------------------------------
        // 静的解析の証拠
        // --------------------------------

        if (candidate.staticReferences > 0) {

            score += Math.min(
                    candidate.staticReferences * 0.5,
                    5.0
            );

            reasons.add("Found in static CallGraph");
        }

        // --------------------------------
        // 動的解析の証拠
        // --------------------------------

        if (candidate.runtimeReferences > 0) {

            score += Math.min(
                    candidate.runtimeReferences * 1.0,
                    10.0
            );

            reasons.add("Observed at runtime");
        }

        // --------------------------------
        // 死亡イベント
        // --------------------------------

        long deathCount = candidate.getEventCount(
                TraceEventHandler.EventType.DEATH
        );

        if (deathCount > 0) {

            score += Math.min(
                    deathCount * 2.0,
                    10.0
            );

            reasons.add(
                    "Observed during death events"
            );
        }

        // --------------------------------
        // ダメージイベント
        // --------------------------------

        long damageCount = candidate.getEventCount(
                TraceEventHandler.EventType.DAMAGE
        );

        if (damageCount > 0) {

            score += Math.min(
                    damageCount * 0.5,
                    5.0
            );

            reasons.add(
                    "Observed during damage events"
            );
        }

        // --------------------------------
        // 呼び出し関係
        // --------------------------------

        if (candidate.incomingCount > 0) {

            score += Math.min(
                    candidate.incomingCount * 0.25,
                    5.0
            );

            reasons.add("Has incoming calls");
        }

        if (candidate.outgoingCount > 0) {

            score += Math.min(
                    candidate.outgoingCount * 0.25,
                    5.0
            );

            reasons.add("Has outgoing calls");
        }

        return new Candidate(
                candidate.method,
                score,
                reasons,
                candidate.incomingCount,
                candidate.outgoingCount,
                candidate.staticReferences,
                candidate.runtimeReferences,
                candidate.eventCounts
        );
    }

    /**
     * 計算途中の候補情報。
     */
    private static final class MutableCandidate {

        private final MethodNode method;

        private int incomingCount;
        private int outgoingCount;

        private int staticReferences;
        private int runtimeReferences;

        private final EnumMap<
                TraceEventHandler.EventType,
                Long
        > eventCounts = new EnumMap<>(
                TraceEventHandler.EventType.class
        );

        private MutableCandidate(MethodNode method) {
            this.method = method;
        }

        private void addEventCount(
                TraceEventHandler.EventType type,
                long count
        ) {

            eventCounts.merge(
                    type,
                    count,
                    Long::sum
            );
        }

        private long getEventCount(
                TraceEventHandler.EventType type
        ) {

            return eventCounts.getOrDefault(type, 0L);
        }
    }

    /**
     * スコアリング済み候補。
     */
    public record Candidate(
            MethodNode method,
            double score,
            List<String> reasons,
            int incomingCount,
            int outgoingCount,
            int staticReferences,
            int runtimeReferences,
            Map<TraceEventHandler.EventType, Long> eventCounts
    ) {

        public Candidate {

            Objects.requireNonNull(method);

            reasons = List.copyOf(reasons);

            EnumMap<
                    TraceEventHandler.EventType,
                    Long
            > copy = new EnumMap<>(
                    TraceEventHandler.EventType.class
            );

            copy.putAll(eventCounts);

            eventCounts = Map.copyOf(copy);
        }

        /**
         * 死亡イベントの観測回数。
         */
        public long getDeathCount() {

            return eventCounts.getOrDefault(
                    TraceEventHandler.EventType.DEATH,
                    0L
            );
        }

        /**
         * ダメージイベントの観測回数。
         */
        public long getDamageCount() {

            return eventCounts.getOrDefault(
                    TraceEventHandler.EventType.DAMAGE,
                    0L
            );
        }

        /**
         * 候補の識別文字列。
         */
        public String getId() {
            return method.getId();
        }
    }

    /**
     * スコアリング結果。
     */
    public static final class ScoringResult {

        private final List<Candidate> candidates;

        private ScoringResult(List<Candidate> candidates) {
            this.candidates = List.copyOf(candidates);
        }

        /**
         * 全候補をスコア順で取得。
         */
        public List<Candidate> getAll() {
            return candidates;
        }

        /**
         * 上位N件を取得。
         */
        public List<Candidate> getTop(int count) {

            if (count < 0) {
                throw new IllegalArgumentException(
                        "count must not be negative"
                );
            }

            return candidates.subList(
                    0,
                    Math.min(count, candidates.size())
            );
        }

        /**
         * 指定スコア以上の候補を取得。
         */
        public List<Candidate> getAbove(double minimumScore) {

            return candidates.stream()
                    .filter(candidate ->
                            candidate.score() >= minimumScore
                    )
                    .toList();
        }

        /**
         * 候補数。
         */
        public int size() {
            return candidates.size();
        }

        /**
         * 最上位の候補。
         */
        public Candidate getBest() {

            return candidates.isEmpty()
                    ? null
                    : candidates.get(0);
        }
    }
}