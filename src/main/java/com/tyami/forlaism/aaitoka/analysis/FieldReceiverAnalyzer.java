package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Field Receiver Analyzer.
 *
 * フィールドアクセス時のReceiverの由来を解析する。
 *
 * 対象:
 * - this
 * - ローカル変数
 * - フィールドから取得した値
 * - メソッドの戻り値
 * - newによって生成されたオブジェクト
 * - その他の不明な値
 *
 * 注意:
 * このクラスはFieldAccessAnalyzerが記録した命令情報を利用する。
 * オブジェクト同一性を確定する解析ではない。
 */
public class FieldReceiverAnalyzer {

    /**
     * 複数のフィールドアクセスを解析する。
     */
    public AnalysisResult analyze(
            FieldAccessAnalyzer.AnalysisResult source
    ) {

        if (source == null) {
            return new AnalysisResult(
                    List.of(),
                    List.of(new AnalysisFailure(
                            "Source analysis is null."
                    ))
            );
        }

        List<ReceiverAnalysis> results = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (FieldAccessAnalyzer.FieldAccess access
                : source.accesses()) {

            try {
                ReceiverAnalysis analysis = analyzeAccess(access);

                if (analysis != null) {
                    results.add(analysis);
                }

            } catch (RuntimeException e) {

                failures.add(new AnalysisFailure(
                        access.callerOwner(),
                        access.methodName(),
                        access.methodDescriptor(),
                        access.instructionIndex(),
                        e.toString()
                ));
            }
        }

        return new AnalysisResult(
                results,
                failures
        );
    }

    /**
     * 複数クラスの解析結果をまとめて解析する。
     */
    public AnalysisResult analyzeAll(
            Collection<FieldAccessAnalyzer.AnalysisResult> sources
    ) {

        if (sources == null) {
            return new AnalysisResult(
                    List.of(),
                    List.of(new AnalysisFailure(
                            "Source collection is null."
                    ))
            );
        }

        List<ReceiverAnalysis> results = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (FieldAccessAnalyzer.AnalysisResult source : sources) {

            AnalysisResult result = analyze(source);

            results.addAll(result.receivers());
            failures.addAll(result.failures());
        }

        return new AnalysisResult(
                results,
                failures
        );
    }

    /**
     * 単一フィールドアクセスのReceiverを解析する。
     */
    private ReceiverAnalysis analyzeAccess(
            FieldAccessAnalyzer.FieldAccess access
    ) {

        if (access.isStatic()) {

            return new ReceiverAnalysis(
                    access,
                    ReceiverType.STATIC,
                    Confidence.HIGH,
                    -1,
                    List.of(),
                    "Static field access has no receiver."
            );
        }

        List<FieldAccessAnalyzer.InstructionOrigin> origins =
                access.receiverOrigins();

        if (origins == null || origins.isEmpty()) {

            return new ReceiverAnalysis(
                    access,
                    ReceiverType.UNKNOWN,
                    Confidence.LOW,
                    -1,
                    List.of(),
                    "Receiver origin was not found."
            );
        }

        List<OriginClassification> classifications =
                new ArrayList<>();

        for (FieldAccessAnalyzer.InstructionOrigin origin : origins) {

            classifications.add(classifyOrigin(origin));
        }

        classifications.sort(
                Comparator.comparingInt(
                        OriginClassification::instructionIndex
                )
        );

        /*
         * Receiverの分類。
         *
         * SourceInterpreterのoriginは複数になる場合がある。
         * 複数の由来がある場合は単一のReceiverとして断定しない。
         */

        if (classifications.size() != 1) {

            return new ReceiverAnalysis(
                    access,
                    ReceiverType.MULTIPLE,
                    Confidence.LOW,
                    -1,
                    classifications,
                    "Multiple possible receiver origins were found."
            );
        }

        OriginClassification classification =
                classifications.get(0);

        return new ReceiverAnalysis(
                access,
                classification.type(),
                classification.confidence(),
                classification.localSlot(),
                classifications,
                classification.description()
        );
    }

    /**
     * 命令の生成元を分類する。
     */
    private OriginClassification classifyOrigin(
            FieldAccessAnalyzer.InstructionOrigin origin
    ) {

        int opcode = origin.opcode();

        String description = origin.description();

        /*
         * ALOAD / ASTOREなどのローカル変数操作。
         */
        if (description.startsWith("VAR ")) {

            int slot = extractLocalSlot(description);

            if (opcode == Opcodes.ALOAD) {

                if (slot == 0) {

                    return new OriginClassification(
                            origin.instructionIndex(),
                            ReceiverType.THIS,
                            Confidence.POSSIBLE,
                            slot,
                            "ALOAD 0: possibly the current instance."
                    );
                }

                return new OriginClassification(
                        origin.instructionIndex(),
                        ReceiverType.LOCAL_VARIABLE,
                        Confidence.POSSIBLE,
                        slot,
                        "Receiver originated from local variable."
                );
            }
        }

        /*
         * GETFIELD / GETSTATIC。
         */
        if (description.startsWith("FIELD ")) {

            return new OriginClassification(
                    origin.instructionIndex(),
                    ReceiverType.FIELD_VALUE,
                    Confidence.POSSIBLE,
                    -1,
                    "Receiver originated from a field access."
            );
        }

        /*
         * メソッド呼び出し。
         */
        if (description.startsWith("METHOD ")) {

            return new OriginClassification(
                    origin.instructionIndex(),
                    ReceiverType.METHOD_RETURN,
                    Confidence.POSSIBLE,
                    -1,
                    "Receiver originated from a method invocation."
            );
        }

        /*
         * NEW / ANEWARRAYなど。
         */
        if (opcode == Opcodes.NEW
                || opcode == Opcodes.ANEWARRAY) {

            return new OriginClassification(
                    origin.instructionIndex(),
                    ReceiverType.NEW_INSTANCE,
                    Confidence.POSSIBLE,
                    -1,
                    "Receiver originated from an allocation instruction."
            );
        }

        /*
         * CHECKCAST。
         */
        if (opcode == Opcodes.CHECKCAST) {

            return new OriginClassification(
                    origin.instructionIndex(),
                    ReceiverType.CAST,
                    Confidence.LOW,
                    -1,
                    "Receiver passed through CHECKCAST."
            );
        }

        return new OriginClassification(
                origin.instructionIndex(),
                ReceiverType.UNKNOWN,
                Confidence.LOW,
                -1,
                "Receiver origin could not be classified."
        );
    }

    /**
     * VAR命令の説明からlocal slotを取得する。
     *
     * 例:
     * VAR 25 local=3
     */
    private int extractLocalSlot(String description) {

        int index = description.lastIndexOf("local=");

        if (index < 0) {
            return -1;
        }

        String value = description.substring(index + 6).trim();

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public enum ReceiverType {

        /**
         * staticフィールド。
         */
        STATIC,

        /**
         * 現在のインスタンスである可能性がある。
         */
        THIS,

        /**
         * ローカル変数由来。
         */
        LOCAL_VARIABLE,

        /**
         * 別のフィールドから取得した値。
         */
        FIELD_VALUE,

        /**
         * メソッドの戻り値。
         */
        METHOD_RETURN,

        /**
         * NEWなどによるオブジェクト生成。
         */
        NEW_INSTANCE,

        /**
         * CHECKCASTを経由した値。
         */
        CAST,

        /**
         * 複数の生成元が存在する。
         */
        MULTIPLE,

        /**
         * 判定不能。
         */
        UNKNOWN
    }

    public enum Confidence {

        HIGH,
        POSSIBLE,
        LOW
    }

    public record OriginClassification(
            int instructionIndex,
            ReceiverType type,
            Confidence confidence,
            int localSlot,
            String description
    ) {
    }

    public record ReceiverAnalysis(
            FieldAccessAnalyzer.FieldAccess access,
            ReceiverType receiverType,
            Confidence confidence,
            int localSlot,
            List<OriginClassification> origins,
            String description
    ) {

        public String getFieldIdentifier() {

            return access.fieldOwner()
                    + "."
                    + access.fieldName()
                    + ":"
                    + access.fieldDescriptor();
        }

        public boolean isCurrentInstanceCandidate() {
            return receiverType == ReceiverType.THIS;
        }

        public boolean isLocalVariableCandidate() {
            return receiverType == ReceiverType.LOCAL_VARIABLE;
        }
    }

    public record AnalysisFailure(
            String owner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,
            String reason
    ) {

        public AnalysisFailure(String reason) {
            this(null, null, null, -1, reason);
        }
    }

    public record AnalysisResult(
            List<ReceiverAnalysis> receivers,
            List<AnalysisFailure> failures
    ) {

        /**
         * 指定フィールドのReceiver解析を取得する。
         */
        public List<ReceiverAnalysis> getByField(
                String owner,
                String name,
                String descriptor
        ) {

            return receivers.stream()
                    .filter(result -> {

                        FieldAccessAnalyzer.FieldAccess access =
                                result.access();

                        return access.fieldOwner().equals(owner)
                                && access.fieldName().equals(name)
                                && access.fieldDescriptor().equals(descriptor);
                    })
                    .toList();
        }

        /**
         * this由来のReceiverを取得する。
         */
        public List<ReceiverAnalysis> getThisCandidates() {

            return receivers.stream()
                    .filter(ReceiverAnalysis::isCurrentInstanceCandidate)
                    .toList();
        }

        /**
         * ローカル変数由来のReceiverを取得する。
         */
        public List<ReceiverAnalysis> getLocalVariableCandidates() {

            return receivers.stream()
                    .filter(ReceiverAnalysis::isLocalVariableCandidate)
                    .toList();
        }

        /**
         * 指定クラス内のReceiverを取得する。
         */
        public List<ReceiverAnalysis> getByClass(String owner) {

            return receivers.stream()
                    .filter(result ->
                            result.access().callerOwner().equals(owner)
                    )
                    .toList();
        }
    }
}