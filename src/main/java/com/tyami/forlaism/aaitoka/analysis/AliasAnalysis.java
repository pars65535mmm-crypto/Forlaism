package com.tyami.forlaism.aaitoka.analysis;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AliasAnalysis {

    private final EnhancedDataFlowAnalyzer.AnalysisResult analysis;

    public AliasAnalysis(
            EnhancedDataFlowAnalyzer.AnalysisResult analysis
    ) {
        this.analysis = analysis;
    }

    // =========================================================
    // Public API
    // =========================================================

    public AnalysisResult analyze() {

        List<AliasRelation> relations = new ArrayList<>();

        List<AnalysisFailure> failures = new ArrayList<>();

        for (EnhancedDataFlowAnalyzer.MethodAnalysis method
                : analysis.methods()) {

            try {
                relations.addAll(analyzeMethod(method));

            } catch (RuntimeException e) {

                failures.add(new AnalysisFailure(
                        method.owner(),
                        method.name(),
                        method.descriptor(),
                        e.getMessage()
                ));
            }
        }

        return new AnalysisResult(
                relations,
                failures
        );
    }

    // =========================================================
    // Method analysis
    // =========================================================

    private List<AliasRelation> analyzeMethod(
            EnhancedDataFlowAnalyzer.MethodAnalysis method
    ) {

        List<AliasRelation> relations = new ArrayList<>();

        for (EnhancedDataFlowAnalyzer.LocalVariableAccess access
                : method.localAccesses()) {

            if (!access.store()) {
                continue;
            }

            if (access.opcode()
                    != org.objectweb.asm.Opcodes.ASTORE) {
                continue;
            }

            for (EnhancedDataFlowAnalyzer.InstructionOrigin origin
                    : access.origins()) {

                if (origin.opcode()
                        != org.objectweb.asm.Opcodes.ALOAD) {
                    continue;
                }

                int sourceSlot =
                        extractLocalSlot(origin.description());

                if (sourceSlot < 0) {
                    continue;
                }

                int targetSlot = access.localSlot();

                if (sourceSlot == targetSlot) {
                    continue;
                }

                relations.add(new AliasRelation(
                        method.owner(),
                        method.name(),
                        method.descriptor(),
                        sourceSlot,
                        targetSlot,
                        access.instructionIndex(),
                        AliasType.LOCAL_COPY,
                        Confidence.POSSIBLE
                ));
            }
        }

        return relations;
    }

    // =========================================================
    // Local slot extraction
    // =========================================================

    private int extractLocalSlot(
            String description
    ) {

        if (description == null) {
            return -1;
        }

        String marker = "local=";

        int index = description.indexOf(marker);

        if (index < 0) {
            return -1;
        }

        String value = description.substring(
                index + marker.length()
        ).trim();

        try {
            return Integer.parseInt(value);

        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // =========================================================
    // Alias relation
    // =========================================================

    public record AliasRelation(
            String owner,
            String methodName,
            String descriptor,
            int sourceSlot,
            int targetSlot,
            int instructionIndex,
            AliasType type,
            Confidence confidence
    ) {

        public String getSourceId() {
            return owner + "#" + methodName
                    + descriptor + ":local=" + sourceSlot;
        }

        public String getTargetId() {
            return owner + "#" + methodName
                    + descriptor + ":local=" + targetSlot;
        }
    }

    // =========================================================
    // Alias types
    // =========================================================

    public enum AliasType {

        LOCAL_COPY,

        FIELD_COPY,

        METHOD_ARGUMENT,

        RETURN_VALUE,

        UNKNOWN
    }

    // =========================================================
    // Confidence
    // =========================================================

    public enum Confidence {

        /**
         * 参照関係を示す直接的な解析証拠がある。
         */
        HIGH,

        /**
         * 同一参照である可能性を示す証拠がある。
         */
        POSSIBLE,

        /**
         * 間接的な情報から推測した関係。
         */
        LOW
    }

    // =========================================================
    // Analysis result
    // =========================================================

    public record AnalysisResult(
            List<AliasRelation> relations,
            List<AnalysisFailure> failures
    ) {

        public AnalysisResult {
            relations = List.copyOf(relations);
            failures = List.copyOf(failures);
        }

        public int getRelationCount() {
            return relations.size();
        }

        public int getFailureCount() {
            return failures.size();
        }

        /**
         * 指定したローカル変数に関連する関係を取得する。
         */
        public List<AliasRelation> findAliases(
                String owner,
                String methodName,
                int localSlot
        ) {

            return relations.stream()
                    .filter(r -> r.owner().equals(owner))
                    .filter(r -> r.methodName().equals(methodName))
                    .filter(r ->
                            r.sourceSlot() == localSlot
                                    || r.targetSlot() == localSlot
                    )
                    .toList();
        }

        /**
         * 指定した変数から到達可能な別名候補を探索する。
         *
         * 関係を双方向にたどるため、
         * source → target
         * target → source
         * の両方を探索する。
         */
        public Set<Integer> getAliasSlots(
                String owner,
                String methodName,
                String descriptor,
                int initialSlot
        ) {

            Map<Integer, Set<Integer>> graph =
                    new LinkedHashMap<>();

            for (AliasRelation relation : relations) {

                if (!relation.owner().equals(owner)
                        || !relation.methodName().equals(methodName)
                        || !relation.descriptor().equals(descriptor)) {
                    continue;
                }

                graph.computeIfAbsent(
                        relation.sourceSlot(),
                        key -> new LinkedHashSet<>()
                ).add(relation.targetSlot());

                graph.computeIfAbsent(
                        relation.targetSlot(),
                        key -> new LinkedHashSet<>()
                ).add(relation.sourceSlot());
            }

            Set<Integer> visited = new LinkedHashSet<>();

            Deque<Integer> queue = new ArrayDeque<>();

            queue.add(initialSlot);

            visited.add(initialSlot);

            while (!queue.isEmpty()) {

                int current = queue.poll();

                for (int next : graph.getOrDefault(
                        current,
                        Collections.emptySet()
                )) {

                    if (visited.add(next)) {
                        queue.add(next);
                    }
                }
            }

            visited.remove(initialSlot);

            return Collections.unmodifiableSet(visited);
        }

        /**
         * 同じローカル変数間の直接的な関係を取得する。
         */
        public boolean hasDirectAlias(
                String owner,
                String methodName,
                String descriptor,
                int sourceSlot,
                int targetSlot
        ) {

            return relations.stream().anyMatch(r ->

                    r.owner().equals(owner)
                            && r.methodName().equals(methodName)
                            && r.descriptor().equals(descriptor)
                            && (
                            r.sourceSlot() == sourceSlot
                                    && r.targetSlot() == targetSlot

                                    || r.sourceSlot() == targetSlot
                                    && r.targetSlot() == sourceSlot
                    )
            );
        }
    }

    // =========================================================
    // Failure
    // =========================================================

    public record AnalysisFailure(
            String owner,
            String methodName,
            String descriptor,
            String reason
    ) {
    }
}