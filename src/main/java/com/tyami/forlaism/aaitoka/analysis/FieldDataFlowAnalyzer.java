package com.tyami.forlaism.aaitoka.analysis;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Field Data Flow Analyzer.
 *
 * 複数クラスのFieldAccessAnalyzerの結果を統合し、
 * フィールドへの書き込みと読み込みの関係を解析する。
 *
 * 注意:
 * 同一フィールドへのアクセスを結び付ける解析であり、
 * オブジェクト同一性や実行時の値の一致を保証するものではない。
 */
public class FieldDataFlowAnalyzer {

    /**
     * フィールド識別子からアクセスをまとめる。
     */
    private final Map<FieldKey, FieldGroup> fieldGroups =
            new LinkedHashMap<>();

    /**
     * 解析結果を追加する。
     */
    public void addResult(
            FieldAccessAnalyzer.AnalysisResult result
    ) {

        if (result == null) {
            return;
        }

        for (FieldAccessAnalyzer.FieldAccess access
                : result.accesses()) {

            FieldKey key = new FieldKey(
                    access.fieldOwner(),
                    access.fieldName(),
                    access.fieldDescriptor()
            );

            FieldGroup group = fieldGroups.computeIfAbsent(
                    key,
                    FieldGroup::new
            );

            if (access.isRead()) {
                group.reads.add(access);
            } else if (access.isWrite()) {
                group.writes.add(access);
            }
        }
    }

    /**
     * 複数の解析結果をまとめて追加する。
     */
    public void addResults(
            Collection<FieldAccessAnalyzer.AnalysisResult> results
    ) {

        if (results == null) {
            return;
        }

        for (FieldAccessAnalyzer.AnalysisResult result : results) {
            addResult(result);
        }
    }

    /**
     * 全フィールドのデータフロー候補を解析する。
     */
    public AnalysisResult analyze() {

        List<FieldFlow> flows = new ArrayList<>();

        for (FieldGroup group : fieldGroups.values()) {

            for (FieldAccessAnalyzer.FieldAccess write
                    : group.writes) {

                for (FieldAccessAnalyzer.FieldAccess read
                        : group.reads) {

                    flows.add(createFlow(
                            group.key,
                            write,
                            read
                    ));
                }
            }
        }

        flows.sort(
                Comparator
                        .comparing((FieldFlow flow) ->
                                flow.field().owner())
                        .thenComparing(flow ->
                                flow.field().name())
                        .thenComparing(flow ->
                                flow.write().callerOwner())
                        .thenComparingInt(flow ->
                                flow.write().instructionIndex())
        );

        List<FieldSummary> summaries = new ArrayList<>();

        for (FieldGroup group : fieldGroups.values()) {

            summaries.add(new FieldSummary(
                    group.key,
                    group.reads.size(),
                    group.writes.size(),
                    group.key.isStaticField()
            ));
        }

        return new AnalysisResult(
                flows,
                summaries
        );
    }

    /**
     * フィールドの書き込みと読み込みを結び付ける。
     */
    private FieldFlow createFlow(
            FieldKey key,
            FieldAccessAnalyzer.FieldAccess write,
            FieldAccessAnalyzer.FieldAccess read
    ) {

        FlowConfidence confidence;
        FlowType type;

        if (key.isStaticField()) {

            /*
             * staticフィールドはReceiverが存在しない。
             * 同一フィールドへのアクセスという意味では
             * インスタンスフィールドより関係を絞りやすい。
             *
             * ただし、実行順序や値の上書きは未解析。
             */
            confidence = FlowConfidence.POSSIBLE;
            type = FlowType.STATIC_FIELD;

        } else {

            /*
             * インスタンスフィールドの場合、
             * 同一オブジェクトのフィールドかどうかを
             * Receiverの同一性から判断する必要がある。
             *
             * 現段階ではそこまで保証できない。
             */
            confidence = FlowConfidence.LOW;
            type = FlowType.INSTANCE_FIELD;
        }

        return new FieldFlow(
                key,
                write,
                read,
                type,
                confidence
        );
    }

    /**
     * 指定フィールドのグループを取得する。
     */
    public FieldGroupView getField(
            String owner,
            String name,
            String descriptor
    ) {

        FieldKey key = new FieldKey(
                owner,
                name,
                descriptor
        );

        FieldGroup group = fieldGroups.get(key);

        if (group == null) {
            return null;
        }

        return new FieldGroupView(
                key,
                List.copyOf(group.reads),
                List.copyOf(group.writes)
        );
    }

    /**
     * 解析状態をリセットする。
     */
    public void clear() {
        fieldGroups.clear();
    }

    /*
     * =========================================================
     * Internal Types
     * =========================================================
     */

    private static class FieldGroup {

        private final FieldKey key;

        private final List<FieldAccessAnalyzer.FieldAccess> reads =
                new ArrayList<>();

        private final List<FieldAccessAnalyzer.FieldAccess> writes =
                new ArrayList<>();

        private FieldGroup(FieldKey key) {
            this.key = key;
        }
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public record FieldKey(
            String owner,
            String name,
            String descriptor
    ) {

        public boolean isStaticField() {
            return false;
        }

        public String getIdentifier() {
            return owner + "." + name + ":" + descriptor;
        }
    }

    public record FieldGroupView(
            FieldKey field,
            List<FieldAccessAnalyzer.FieldAccess> reads,
            List<FieldAccessAnalyzer.FieldAccess> writes
    ) {
    }

    public record FieldSummary(
            FieldKey field,
            int readCount,
            int writeCount,
            boolean staticField
    ) {
    }

    public record FieldFlow(
            FieldKey field,

            FieldAccessAnalyzer.FieldAccess write,
            FieldAccessAnalyzer.FieldAccess read,

            FlowType type,
            FlowConfidence confidence
    ) {
    }

    public enum FlowType {

        /**
         * staticフィールドを経由する候補。
         */
        STATIC_FIELD,

        /**
         * インスタンスフィールドを経由する候補。
         */
        INSTANCE_FIELD
    }

    public enum FlowConfidence {

        /**
         * 現段階では使わない。
         * 将来的に実行時情報などで確認できた場合に使用する。
         */
        HIGH,

        /**
         * 同一フィールドへのアクセスであることは確認できるが、
         * 値の受け渡しは未確認。
         */
        POSSIBLE,

        /**
         * インスタンス同一性などの追加解析が必要。
         */
        LOW
    }

    public record AnalysisResult(
            List<FieldFlow> flows,
            List<FieldSummary> summaries
    ) {

        /**
         * 指定フィールドのフローを取得する。
         */
        public List<FieldFlow> getFlows(
                String owner,
                String name,
                String descriptor
        ) {

            return flows.stream()
                    .filter(flow ->
                            flow.field().owner().equals(owner)
                                    && flow.field().name().equals(name)
                                    && flow.field().descriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * 指定クラスが書き込んだフィールドのフローを取得する。
         */
        public List<FieldFlow> getFlowsFromClass(String owner) {

            return flows.stream()
                    .filter(flow ->
                            flow.write().callerOwner().equals(owner)
                    )
                    .toList();
        }

        /**
         * 指定クラスが読み込んだフィールドのフローを取得する。
         */
        public List<FieldFlow> getFlowsToClass(String owner) {

            return flows.stream()
                    .filter(flow ->
                            flow.read().callerOwner().equals(owner)
                    )
                    .toList();
        }

        /**
         * 指定メソッドから読み込まれるフィールドのフロー。
         */
        public List<FieldFlow> getFlowsToMethod(
                String owner,
                String methodName,
                String descriptor
        ) {

            return flows.stream()
                    .filter(flow ->
                            flow.read().callerOwner().equals(owner)
                                    && flow.read().methodName().equals(methodName)
                                    && flow.read().methodDescriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * 指定メソッドが書き込んだフィールドのフロー。
         */
        public List<FieldFlow> getFlowsFromMethod(
                String owner,
                String methodName,
                String descriptor
        ) {

            return flows.stream()
                    .filter(flow ->
                            flow.write().callerOwner().equals(owner)
                                    && flow.write().methodName().equals(methodName)
                                    && flow.write().methodDescriptor().equals(descriptor)
                    )
                    .toList();
        }
    }
}