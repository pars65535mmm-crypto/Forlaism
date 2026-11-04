package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Field Access Analyzer.
 *
 * クラス内のフィールド読み書きを解析する。
 *
 * 対象:
 * GETFIELD
 * GETSTATIC
 * PUTFIELD
 * PUTSTATIC
 *
 * Receiverおよび値の生成元も記録する。
 */
public class FieldAccessAnalyzer {

    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    public FieldAccessAnalyzer(BytecodeProvider bytecodeProvider) {
        this.bytecodeProvider = bytecodeProvider;
    }

    /**
     * 指定したクラスを解析する。
     */
    public AnalysisResult analyze(String internalName) {

        try {
            byte[] bytes = bytecodeProvider.getClassBytes(internalName);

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

        List<FieldAccess> accesses = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        try {
            ClassNode classNode = new ClassNode();

            new ClassReader(classBytes).accept(
                    classNode,
                    ClassReader.SKIP_FRAMES
            );

            for (MethodNode method : classNode.methods) {

                if ((method.access & (Opcodes.ACC_ABSTRACT
                        | Opcodes.ACC_NATIVE)) != 0) {
                    continue;
                }

                analyzeMethod(
                        classNode.name,
                        method,
                        accesses,
                        failures
                );
            }

            accesses.sort(
                    Comparator.comparing(FieldAccess::methodName)
                            .thenComparingInt(FieldAccess::instructionIndex)
            );

            return new AnalysisResult(
                    classNode.name,
                    accesses,
                    failures
            );

        } catch (Exception e) {

            failures.add(new AnalysisFailure(
                    internalName,
                    null,
                    null,
                    -1,
                    e.toString()
            ));

            return new AnalysisResult(
                    internalName,
                    accesses,
                    failures
            );
        }
    }

    /**
     * メソッド単位の解析。
     */
    private void analyzeMethod(
            String owner,
            MethodNode method,
            List<FieldAccess> results,
            List<AnalysisFailure> failures
    ) {

        try {
            Analyzer<SourceValue> analyzer =
                    new Analyzer<>(new SourceInterpreter());

            Frame<SourceValue>[] frames =
                    analyzer.analyze(owner, method);

            for (int i = 0; i < method.instructions.size(); i++) {

                AbstractInsnNode instruction =
                        method.instructions.get(i);

                if (!(instruction instanceof FieldInsnNode fieldInsn)) {
                    continue;
                }

                int opcode = fieldInsn.getOpcode();

                if (!isFieldOpcode(opcode)) {
                    continue;
                }

                Frame<SourceValue> frame = frames[i];

                if (frame == null) {
                    continue;
                }

                SourceValue receiver = null;
                SourceValue value = null;

                int stackSize = frame.getStackSize();

                switch (opcode) {

                    case Opcodes.GETFIELD -> {
                        if (stackSize < 1) {
                            continue;
                        }

                        receiver = frame.getStack(stackSize - 1);
                    }

                    case Opcodes.GETSTATIC -> {
                        // Receiverなし
                    }

                    case Opcodes.PUTFIELD -> {
                        if (stackSize < 2) {
                            continue;
                        }

                        receiver = frame.getStack(stackSize - 2);
                        value = frame.getStack(stackSize - 1);
                    }

                    case Opcodes.PUTSTATIC -> {
                        if (stackSize < 1) {
                            continue;
                        }

                        value = frame.getStack(stackSize - 1);
                    }

                    default -> {
                        continue;
                    }
                }

                results.add(new FieldAccess(
                        owner,
                        method.name,
                        method.desc,
                        i,
                        opcode,
                        fieldInsn.owner,
                        fieldInsn.name,
                        fieldInsn.desc,
                        getAccessType(opcode),
                        toOrigins(receiver, method),
                        toOrigins(value, method)
                ));
            }

        } catch (AnalyzerException | RuntimeException e) {

            failures.add(new AnalysisFailure(
                    owner,
                    method.name,
                    method.desc,
                    -1,
                    e.toString()
            ));
        }
    }

    private boolean isFieldOpcode(int opcode) {
        return opcode == Opcodes.GETFIELD
                || opcode == Opcodes.GETSTATIC
                || opcode == Opcodes.PUTFIELD
                || opcode == Opcodes.PUTSTATIC;
    }

    private AccessType getAccessType(int opcode) {

        return switch (opcode) {
            case Opcodes.GETFIELD,
                 Opcodes.GETSTATIC -> AccessType.READ;

            case Opcodes.PUTFIELD,
                 Opcodes.PUTSTATIC -> AccessType.WRITE;

            default -> AccessType.UNKNOWN;
        };
    }

    /**
     * SourceValueから生成元命令を取り出す。
     */
    private List<InstructionOrigin> toOrigins(
            SourceValue value,
            MethodNode method
    ) {

        if (value == null || value.insns == null) {
            return List.of();
        }

        List<InstructionOrigin> origins = new ArrayList<>();

        for (AbstractInsnNode origin : value.insns) {

            int index = method.instructions.indexOf(origin);

            origins.add(new InstructionOrigin(
                    index,
                    origin.getOpcode(),
                    describeInstruction(origin)
            ));
        }

        origins.sort(
                Comparator.comparingInt(InstructionOrigin::instructionIndex)
        );

        return origins;
    }

    private String describeInstruction(AbstractInsnNode instruction) {

        int opcode = instruction.getOpcode();

        if (instruction instanceof FieldInsnNode field) {
            return "FIELD "
                    + field.owner + "."
                    + field.name
                    + " : "
                    + field.desc;
        }

        if (instruction instanceof org.objectweb.asm.tree.MethodInsnNode method) {
            return "METHOD "
                    + method.owner + "."
                    + method.name
                    + method.desc;
        }

        if (instruction instanceof org.objectweb.asm.tree.VarInsnNode var) {
            return "VAR "
                    + opcode
                    + " local="
                    + var.var;
        }

        if (instruction instanceof org.objectweb.asm.tree.TypeInsnNode type) {
            return "TYPE " + type.desc;
        }

        return "OPCODE " + opcode;
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public enum AccessType {
        READ,
        WRITE,
        UNKNOWN
    }

    public record InstructionOrigin(
            int instructionIndex,
            int opcode,
            String description
    ) {
    }

    public record FieldAccess(
            String callerOwner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,
            int opcode,

            String fieldOwner,
            String fieldName,
            String fieldDescriptor,

            AccessType accessType,

            List<InstructionOrigin> receiverOrigins,
            List<InstructionOrigin> valueOrigins
    ) {

        /**
         * フィールドの完全識別子。
         */
        public String getFieldKey() {
            return fieldOwner
                    + "."
                    + fieldName
                    + ":"
                    + fieldDescriptor;
        }

        public boolean isRead() {
            return accessType == AccessType.READ;
        }

        public boolean isWrite() {
            return accessType == AccessType.WRITE;
        }

        public boolean isStatic() {
            return opcode == Opcodes.GETSTATIC
                    || opcode == Opcodes.PUTSTATIC;
        }
    }

    public record AnalysisFailure(
            String owner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,
            String reason
    ) {
    }

    public record AnalysisResult(
            String owner,
            List<FieldAccess> accesses,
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
                            -1,
                            reason
                    ))
            );
        }

        /**
         * 指定フィールドへのアクセスを取得する。
         */
        public List<FieldAccess> getFieldAccesses(
                String fieldOwner,
                String fieldName,
                String fieldDescriptor
        ) {

            return accesses.stream()
                    .filter(access ->
                            access.fieldOwner().equals(fieldOwner)
                                    && access.fieldName().equals(fieldName)
                                    && access.fieldDescriptor().equals(fieldDescriptor)
                    )
                    .toList();
        }

        /**
         * 読み込みだけ取得する。
         */
        public List<FieldAccess> getReads() {
            return accesses.stream()
                    .filter(FieldAccess::isRead)
                    .toList();
        }

        /**
         * 書き込みだけ取得する。
         */
        public List<FieldAccess> getWrites() {
            return accesses.stream()
                    .filter(FieldAccess::isWrite)
                    .toList();
        }

        /**
         * 指定メソッド内のアクセスを取得する。
         */
        public List<FieldAccess> getAccessesFromMethod(
                String methodName,
                String descriptor
        ) {

            return accesses.stream()
                    .filter(access ->
                            access.methodName().equals(methodName)
                                    && access.methodDescriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * フィールド名からアクセスを検索する。
         *
         * 同名フィールドが複数存在する可能性があるため、
         * 完全な識別にはgetFieldAccessesを使用すること。
         */
        public List<FieldAccess> findByFieldName(String fieldName) {

            return accesses.stream()
                    .filter(access ->
                            access.fieldName().equals(fieldName)
                    )
                    .toList();
        }
    }
}