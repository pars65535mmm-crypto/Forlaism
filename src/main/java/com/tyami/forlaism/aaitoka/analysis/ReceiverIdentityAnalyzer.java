package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Receiver Identity Analyzer.
 *
 * フィールドアクセスやメソッド呼び出しのReceiverについて、
 * 値の生成元を再帰的に追跡する。
 *
 * 対象:
 * - this
 * - メソッド引数
 * - ローカル変数
 * - フィールド読み込み
 * - メソッド戻り値
 * - NEWによるオブジェクト生成
 * - その他の値
 *
 * 注意:
 * オブジェクト同一性を証明する解析ではない。
 */
public class ReceiverIdentityAnalyzer {

    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    private final int maxDepth;

    public ReceiverIdentityAnalyzer(
            BytecodeProvider bytecodeProvider
    ) {
        this(bytecodeProvider, 32);
    }

    public ReceiverIdentityAnalyzer(
            BytecodeProvider bytecodeProvider,
            int maxDepth
    ) {
        if (maxDepth < 1) {
            throw new IllegalArgumentException(
                    "maxDepth must be greater than zero."
            );
        }

        this.bytecodeProvider = bytecodeProvider;
        this.maxDepth = maxDepth;
    }

    /**
     * 指定クラスを解析する。
     */
    public AnalysisResult analyze(String internalName) {

        try {
            byte[] bytes =
                    bytecodeProvider.getClassBytes(internalName);

            if (bytes == null) {
                return AnalysisResult.failure(
                        internalName,
                        "Class bytecode was not found."
                );
            }

            return analyze(internalName, bytes);

        } catch (Exception e) {
            return AnalysisResult.failure(
                    internalName,
                    e.toString()
            );
        }
    }

    /**
     * バイトコードから直接解析する。
     */
    public AnalysisResult analyze(
            String internalName,
            byte[] classBytes
    ) {

        List<ReceiverIdentity> identities =
                new ArrayList<>();

        List<AnalysisFailure> failures =
                new ArrayList<>();

        try {
            ClassNode classNode = new ClassNode();

            new ClassReader(classBytes).accept(
                    classNode,
                    ClassReader.SKIP_FRAMES
            );

            for (MethodNode method : classNode.methods) {

                if ((method.access & (
                        Opcodes.ACC_ABSTRACT
                                | Opcodes.ACC_NATIVE
                )) != 0) {
                    continue;
                }

                try {
                    analyzeMethod(
                            classNode.name,
                            method,
                            identities
                    );

                } catch (Exception e) {

                    failures.add(new AnalysisFailure(
                            classNode.name,
                            method.name,
                            method.desc,
                            e.toString()
                    ));
                }
            }

        } catch (Exception e) {

            failures.add(new AnalysisFailure(
                    internalName,
                    null,
                    null,
                    e.toString()
            ));
        }

        return new AnalysisResult(
                internalName,
                identities,
                failures
        );
    }

    /**
     * メソッド単位の解析。
     */
    private void analyzeMethod(
            String owner,
            MethodNode method,
            List<ReceiverIdentity> results
    ) throws AnalyzerException {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(owner, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        for (int i = 0; i < instructions.length; i++) {

            AbstractInsnNode instruction = instructions[i];

            int opcode = instruction.getOpcode();

            if (opcode != Opcodes.GETFIELD
                    && opcode != Opcodes.PUTFIELD) {
                continue;
            }

            Frame<SourceValue> frame = frames[i];

            if (frame == null) {
                continue;
            }

            int receiverIndex;

            if (opcode == Opcodes.GETFIELD) {
                receiverIndex = frame.getStackSize() - 1;
            } else {
                receiverIndex = frame.getStackSize() - 2;
            }

            if (receiverIndex < 0) {
                continue;
            }

            SourceValue receiver =
                    frame.getStack(receiverIndex);

            FieldInsnNode field =
                    (FieldInsnNode) instruction;

            List<Origin> origins = trace(
                    receiver,
                    owner,
                    method,
                    frames,
                    instructions,
                    new HashSet<>(),
                    0
            );

            results.add(new ReceiverIdentity(
                    owner,
                    method.name,
                    method.desc,
                    i,
                    field.owner,
                    field.name,
                    field.desc,
                    origins
            ));
        }
    }

    /**
     * SourceValueの生成元を再帰的に追跡する。
     */
    private List<Origin> trace(
            SourceValue value,
            String owner,
            MethodNode method,
            Frame<SourceValue>[] frames,
            AbstractInsnNode[] instructions,
            Set<Integer> visited,
            int depth
    ) {

        if (value == null) {
            return List.of();
        }

        if (depth >= maxDepth) {
            return List.of(new Origin(
                    OriginType.DEPTH_LIMIT,
                    -1,
                    -1,
                    null,
                    null,
                    null,
                    "Maximum trace depth reached."
            ));
        }

        if (value.insns == null || value.insns.isEmpty()) {

            return List.of(new Origin(
                    OriginType.PARAMETER_OR_UNKNOWN,
                    -1,
                    -1,
                    null,
                    null,
                    null,
                    "No source instruction was recorded."
            ));
        }

        List<Origin> results = new ArrayList<>();

        for (AbstractInsnNode source : value.insns) {

            int index = method.instructions.indexOf(source);

            if (index < 0) {
                continue;
            }

            if (!visited.add(index)) {

                results.add(new Origin(
                        OriginType.CYCLE,
                        index,
                        source.getOpcode(),
                        null,
                        null,
                        null,
                        "A cyclic origin was detected."
                ));

                continue;
            }

            try {
                results.addAll(traceInstruction(
                        source,
                        index,
                        owner,
                        method,
                        frames,
                        instructions,
                        visited,
                        depth
                ));

            } finally {
                visited.remove(index);
            }
        }

        return deduplicate(results);
    }

    /**
     * 生成元命令を解析する。
     */
    private List<Origin> traceInstruction(
            AbstractInsnNode instruction,
            int index,
            String owner,
            MethodNode method,
            Frame<SourceValue>[] frames,
            AbstractInsnNode[] instructions,
            Set<Integer> visited,
            int depth
    ) {

        int opcode = instruction.getOpcode();

        Frame<SourceValue> frame = frames[index];

        /*
         * ALOAD:
         * ローカル変数の現在の値を追跡する。
         */
        if (instruction instanceof VarInsnNode varInsn
                && opcode == Opcodes.ALOAD) {

            int slot = varInsn.var;

            if (slot == 0
                    && (method.access & Opcodes.ACC_STATIC) == 0) {

                return List.of(new Origin(
                        OriginType.THIS,
                        index,
                        opcode,
                        slot,
                        null,
                        null,
                        "Current instance."
                ));
            }

            if (frame == null || slot >= frame.getLocals()) {
                return unknown(index, opcode);
            }

            SourceValue localValue = frame.getLocal(slot);

            List<Origin> origins = trace(
                    localValue,
                    owner,
                    method,
                    frames,
                    instructions,
                    visited,
                    depth + 1
            );

            if (origins.isEmpty()) {

                return List.of(new Origin(
                        OriginType.PARAMETER_OR_UNKNOWN,
                        index,
                        opcode,
                        slot,
                        null,
                        null,
                        "Local variable has no recorded source."
                ));
            }

            return origins;
        }

        /*
         * ASTORE:
         * スタック上の値を追跡する。
         */
        if (instruction instanceof VarInsnNode varInsn
                && opcode == Opcodes.ASTORE) {

            if (frame == null || frame.getStackSize() < 1) {
                return unknown(index, opcode);
            }

            return trace(
                    frame.getStack(frame.getStackSize() - 1),
                    owner,
                    method,
                    frames,
                    instructions,
                    visited,
                    depth + 1
            );
        }

        /*
         * フィールド読み込み。
         */
        if (instruction instanceof FieldInsnNode field) {

            if (opcode == Opcodes.GETFIELD) {

                if (frame == null || frame.getStackSize() < 1) {
                    return unknown(index, opcode);
                }

                List<Origin> receiverOrigins = trace(
                        frame.getStack(frame.getStackSize() - 1),
                        owner,
                        method,
                        frames,
                        instructions,
                        visited,
                        depth + 1
                );

                List<Origin> result = new ArrayList<>();

                result.add(new Origin(
                        OriginType.FIELD_READ,
                        index,
                        opcode,
                        null,
                        field.owner,
                        field.name,
                        field.desc
                ));

                result.addAll(receiverOrigins);

                return result;

            }

            if (opcode == Opcodes.GETSTATIC) {

                return List.of(new Origin(
                        OriginType.STATIC_FIELD_READ,
                        index,
                        opcode,
                        null,
                        field.owner,
                        field.name,
                        field.desc
                ));
            }
        }

        /*
         * メソッド戻り値。
         */
        if (instruction instanceof MethodInsnNode methodInsn) {

            return List.of(new Origin(
                    OriginType.METHOD_RETURN,
                    index,
                    opcode,
                    null,
                    methodInsn.owner,
                    methodInsn.name,
                    methodInsn.desc
            ));
        }

        /*
         * オブジェクト生成。
         */
        if (instruction instanceof TypeInsnNode typeInsn
                && opcode == Opcodes.NEW) {

            return List.of(new Origin(
                    OriginType.ALLOCATION,
                    index,
                    opcode,
                    null,
                    typeInsn.desc,
                    null,
                    null
            ));
        }

        /*
         * CHECKCAST:
         * 元の値を追跡する。
         */
        if (opcode == Opcodes.CHECKCAST) {

            if (frame == null || frame.getStackSize() < 1) {
                return unknown(index, opcode);
            }

            return trace(
                    frame.getStack(frame.getStackSize() - 1),
                    owner,
                    method,
                    frames,
                    instructions,
                    visited,
                    depth + 1
            );
        }

        /*
         * その他の命令。
         */
        return List.of(new Origin(
                classifyOpcode(opcode),
                index,
                opcode,
                null,
                null,
                null,
                "Origin instruction."
        ));
    }

    private OriginType classifyOpcode(int opcode) {

        return switch (opcode) {

            case Opcodes.ACONST_NULL ->
                    OriginType.NULL_VALUE;

            case Opcodes.DUP,
                 Opcodes.DUP_X1,
                 Opcodes.DUP_X2,
                 Opcodes.DUP2,
                 Opcodes.DUP2_X1,
                 Opcodes.DUP2_X2,
                 Opcodes.SWAP ->
                    OriginType.STACK_OPERATION;

            default ->
                    OriginType.COMPUTED_VALUE;
        };
    }

    private List<Origin> unknown(
            int instructionIndex,
            int opcode
    ) {

        return List.of(new Origin(
                OriginType.UNKNOWN,
                instructionIndex,
                opcode,
                null,
                null,
                null,
                "Could not resolve origin."
        ));
    }

    private List<Origin> deduplicate(List<Origin> origins) {

        Set<Origin> unique = new LinkedHashSet<>(origins);

        return unique.stream()
                .sorted(
                        Comparator.comparingInt(
                                Origin::instructionIndex
                        )
                )
                .toList();
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public enum OriginType {

        THIS,

        PARAMETER_OR_UNKNOWN,

        FIELD_READ,

        STATIC_FIELD_READ,

        METHOD_RETURN,

        ALLOCATION,

        NULL_VALUE,

        STACK_OPERATION,

        COMPUTED_VALUE,

        DEPTH_LIMIT,

        CYCLE,

        UNKNOWN
    }

    public record Origin(
            OriginType type,
            int instructionIndex,
            int opcode,
            Integer localSlot,
            String owner,
            String name,
            String descriptor,
            String description
    ) {

        public Origin(
                OriginType type,
                int instructionIndex,
                int opcode,
                Integer localSlot,
                String owner,
                String name,
                String descriptor
        ) {
            this(
                    type,
                    instructionIndex,
                    opcode,
                    localSlot,
                    owner,
                    name,
                    descriptor,
                    null
            );
        }
    }

    public record ReceiverIdentity(
            String callerOwner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,

            String fieldOwner,
            String fieldName,
            String fieldDescriptor,

            List<Origin> origins
    ) {

        public String getFieldIdentifier() {
            return fieldOwner
                    + "."
                    + fieldName
                    + ":"
                    + fieldDescriptor;
        }

        public boolean hasOrigin(OriginType type) {
            return origins.stream()
                    .anyMatch(origin -> origin.type() == type);
        }

        public boolean hasThisOrigin() {
            return hasOrigin(OriginType.THIS);
        }

        public boolean hasAllocationOrigin() {
            return hasOrigin(OriginType.ALLOCATION);
        }

        public boolean hasMethodReturnOrigin() {
            return hasOrigin(OriginType.METHOD_RETURN);
        }
    }

    public record AnalysisFailure(
            String owner,
            String methodName,
            String descriptor,
            String reason
    ) {
    }

    public record AnalysisResult(
            String owner,
            List<ReceiverIdentity> identities,
            List<AnalysisFailure> failures
    ) {

        public static AnalysisResult failure(
                String owner,
                String reason
        ) {
            return new AnalysisResult(
                    owner,
                    List.of(),
                    List.of(new AnalysisFailure(
                            owner,
                            null,
                            null,
                            reason
                    ))
            );
        }

        public List<ReceiverIdentity> getByField(
                String fieldOwner,
                String fieldName,
                String fieldDescriptor
        ) {

            return identities.stream()
                    .filter(identity ->
                            identity.fieldOwner().equals(fieldOwner)
                                    && identity.fieldName().equals(fieldName)
                                    && identity.fieldDescriptor().equals(fieldDescriptor)
                    )
                    .toList();
        }

        public List<ReceiverIdentity> getByClass(String owner) {

            return identities.stream()
                    .filter(identity ->
                            identity.callerOwner().equals(owner)
                    )
                    .toList();
        }

        public List<ReceiverIdentity> getThisCandidates() {

            return identities.stream()
                    .filter(ReceiverIdentity::hasThisOrigin)
                    .toList();
        }

        public List<ReceiverIdentity> getAllocationCandidates() {

            return identities.stream()
                    .filter(ReceiverIdentity::hasAllocationOrigin)
                    .toList();
        }
    }
}