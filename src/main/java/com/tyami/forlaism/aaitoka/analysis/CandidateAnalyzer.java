package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.MethodNode;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 候補メソッドの内部バイトコードを解析する。
 *
 * CandidateScorerで選ばれたメソッドを対象に、
 * 命令・メソッド呼び出し・フィールドアクセスなどを調査する。
 */
public final class CandidateAnalyzer {

    private final ClassBytecodeProvider bytecodeProvider;

    public CandidateAnalyzer(
            ClassBytecodeProvider bytecodeProvider
    ) {
        this.bytecodeProvider =
                Objects.requireNonNull(bytecodeProvider);
    }

    /**
     * 候補一覧を解析する。
     *
     * 同じクラスに属する候補は、クラスファイルを一度だけ読み込む。
     */
    public AnalysisResult analyze(
            Collection<CandidateScorer.Candidate> candidates
    ) {

        Objects.requireNonNull(candidates);

        Map<String, List<CandidateScorer.Candidate>> grouped =
                new HashMap<>();

        for (CandidateScorer.Candidate candidate : candidates) {

            String className =
                    candidate.method().owner();

            grouped.computeIfAbsent(
                    className,
                    ignored -> new ArrayList<>()
            ).add(candidate);
        }

        List<MethodAnalysis> results = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (Map.Entry<String, List<CandidateScorer.Candidate>> entry :
                grouped.entrySet()) {

            String className = entry.getKey();

            try {

                byte[] bytecode =
                        bytecodeProvider.getClassBytes(className);

                if (bytecode == null) {

                    failures.add(new AnalysisFailure(
                            className,
                            "Class bytecode not found"
                    ));

                    continue;
                }

                Map<MethodKey, CandidateScorer.Candidate> targets =
                        new HashMap<>();

                for (CandidateScorer.Candidate candidate :
                        entry.getValue()) {

                    MethodNode method = candidate.method();

                    targets.put(
                            new MethodKey(
                                    method.name(),
                                    method.descriptor()
                            ),
                            candidate
                    );
                }

                ClassAnalysisCollector collector =
                        new ClassAnalysisCollector(
                                className,
                                targets
                        );

                ClassReader reader =
                        new ClassReader(bytecode);

                reader.accept(
                        collector,
                        ClassReader.SKIP_FRAMES
                );

                results.addAll(collector.getResults());

                for (CandidateScorer.Candidate candidate :
                        entry.getValue()) {

                    MethodKey key = new MethodKey(
                            candidate.method().name(),
                            candidate.method().descriptor()
                    );

                    if (!collector.wasFound(key)) {

                        failures.add(new AnalysisFailure(
                                candidate.getId(),
                                "Method not found in class bytecode"
                        ));
                    }
                }

            } catch (Exception exception) {

                failures.add(new AnalysisFailure(
                        className,
                        exception.getClass().getSimpleName()
                                + ": "
                                + exception.getMessage()
                ));
            }
        }

        results.sort(
                Comparator.comparingDouble(
                        MethodAnalysis::candidateScore
                ).reversed()
        );

        return new AnalysisResult(
                results,
                failures
        );
    }

    /**
     * クラスファイルを取得するためのインターフェース。
     *
     * JAR・LazyClassLoader・独自キャッシュなど、
     * バイトコードの取得元を交換できる。
     */
    @FunctionalInterface
    public interface ClassBytecodeProvider {

        byte[] getClassBytes(
                String internalClassName
        ) throws IOException;
    }

    /**
     * メソッドの識別キー。
     */
    private record MethodKey(
            String name,
            String descriptor
    ) {
    }

    /**
     * クラス解析を担当するASM Visitor。
     */
    private static final class ClassAnalysisCollector
            extends ClassVisitor {

        private final String expectedClassName;

        private final Map<MethodKey, CandidateScorer.Candidate> targets;

        private final Set<MethodKey> foundMethods =
                new LinkedHashSet<>();

        private final List<MethodAnalysis> results =
                new ArrayList<>();

        private String className;
        private String superName;

        private ClassAnalysisCollector(
                String expectedClassName,
                Map<MethodKey, CandidateScorer.Candidate> targets
        ) {

            super(Opcodes.ASM9);

            this.expectedClassName = expectedClassName;
            this.targets = targets;
        }

        @Override
        public void visit(
                int version,
                int access,
                String name,
                String signature,
                String superName,
                String[] interfaces
        ) {

            this.className = name;
            this.superName = superName;
        }

        @Override
        public MethodVisitor visitMethod(
                int access,
                String name,
                String descriptor,
                String signature,
                String[] exceptions
        ) {

            MethodKey key = new MethodKey(
                    name,
                    descriptor
            );

            CandidateScorer.Candidate candidate =
                    targets.get(key);

            if (candidate == null) {
                return null;
            }

            foundMethods.add(key);

            MethodData data = new MethodData(
                    className,
                    name,
                    descriptor,
                    access,
                    superName,
                    candidate.score()
            );

            return new MethodVisitor(Opcodes.ASM9) {

                @Override
                public void visitInsn(int opcode) {

                    data.addInstruction(opcode);

                    if (opcode >= Opcodes.IRETURN
                            && opcode <= Opcodes.RETURN) {

                        data.returnInstructions++;
                    }

                    if (opcode == Opcodes.ATHROW) {
                        data.throwInstructions++;
                    }

                    if (opcode == Opcodes.MONITORENTER
                            || opcode == Opcodes.MONITOREXIT) {

                        data.monitorInstructions++;
                    }
                }

                @Override
                public void visitIntInsn(
                        int opcode,
                        int operand
                ) {

                    data.addInstruction(opcode);
                }

                @Override
                public void visitVarInsn(
                        int opcode,
                        int varIndex
                ) {

                    data.addInstruction(opcode);
                }

                @Override
                public void visitTypeInsn(
                        int opcode,
                        String type
                ) {

                    data.addInstruction(opcode);

                    data.classReferences.add(type);

                    if (opcode == Opcodes.NEW) {
                        data.objectCreations++;
                    }

                    if (opcode == Opcodes.CHECKCAST) {
                        data.castOperations++;
                    }

                    if (opcode == Opcodes.INSTANCEOF) {
                        data.instanceOfOperations++;
                    }
                }

                @Override
                public void visitFieldInsn(
                        int opcode,
                        String owner,
                        String fieldName,
                        String fieldDescriptor
                ) {

                    data.addInstruction(opcode);

                    data.fieldAccesses.add(
                            new FieldAccess(
                                    owner,
                                    fieldName,
                                    fieldDescriptor,
                                    opcode,
                                    opcode == Opcodes.GETFIELD
                                            || opcode == Opcodes.GETSTATIC
                            )
                    );

                    data.classReferences.add(owner);

                    data.addDescriptorType(fieldDescriptor);
                }

                @Override
                public void visitMethodInsn(
                        int opcode,
                        String owner,
                        String methodName,
                        String methodDescriptor,
                        boolean isInterface
                ) {

                    data.addInstruction(opcode);

                    data.methodCalls.add(
                            new MethodCall(
                                    owner,
                                    methodName,
                                    methodDescriptor,
                                    opcode,
                                    isInterface
                            )
                    );

                    data.classReferences.add(owner);

                    data.addDescriptorType(methodDescriptor);
                }

                @Override
                public void visitInvokeDynamicInsn(
                        String name,
                        String descriptor,
                        Handle bootstrapMethodHandle,
                        Object... bootstrapMethodArguments
                ) {

                    data.addInstruction(Opcodes.INVOKEDYNAMIC);

                    data.dynamicCalls++;

                    data.addHandle(bootstrapMethodHandle);

                    for (Object argument :
                            bootstrapMethodArguments) {

                        if (argument instanceof Handle handle) {
                            data.addHandle(handle);
                        }

                        if (argument instanceof Type type) {
                            data.addType(type);
                        }
                    }

                    data.addDescriptorType(descriptor);
                }

                @Override
                public void visitLdcInsn(Object value) {

                    if (value instanceof Type type) {
                        data.addType(type);
                    }

                    if (value instanceof Handle handle) {
                        data.addHandle(handle);
                    }

                    data.constants.add(
                            String.valueOf(value)
                    );
                }

                @Override
                public void visitMultiANewArrayInsn(
                        String descriptor,
                        int dimensions
                ) {

                    data.addInstruction(
                            Opcodes.MULTIANEWARRAY
                    );

                    data.multiArrayCreations++;

                    data.addDescriptorType(descriptor);
                }

                @Override
                public void visitJumpInsn(
                        int opcode,
                        org.objectweb.asm.Label label
                ) {

                    data.addInstruction(opcode);
                    data.jumpInstructions++;
                }

                @Override
                public void visitTryCatchBlock(
                        org.objectweb.asm.Label start,
                        org.objectweb.asm.Label end,
                        org.objectweb.asm.Label handler,
                        String type
                ) {

                    data.exceptionHandlers++;

                    if (type != null) {
                        data.classReferences.add(type);
                    }
                }

                @Override
                public void visitEnd() {

                    results.add(data.toResult());
                }
            };
        }

        private boolean wasFound(MethodKey key) {
            return foundMethods.contains(key);
        }

        private List<MethodAnalysis> getResults() {
            return List.copyOf(results);
        }
    }

    /**
     * メソッド解析中のデータ。
     */
    private static final class MethodData {

        private final String owner;
        private final String name;
        private final String descriptor;

        private final int access;
        private final String superName;

        private final double candidateScore;

        private int instructionCount;

        private int returnInstructions;
        private int throwInstructions;

        private int jumpInstructions;
        private int monitorInstructions;

        private int objectCreations;
        private int castOperations;
        private int instanceOfOperations;

        private int dynamicCalls;
        private int multiArrayCreations;

        private int exceptionHandlers;

        private final Map<Integer, Integer> opcodeCounts =
                new HashMap<>();

        private final List<MethodCall> methodCalls =
                new ArrayList<>();

        private final List<FieldAccess> fieldAccesses =
                new ArrayList<>();

        private final Set<String> classReferences =
                new LinkedHashSet<>();

        private final List<String> constants =
                new ArrayList<>();

        private MethodData(
                String owner,
                String name,
                String descriptor,
                int access,
                String superName,
                double candidateScore
        ) {

            this.owner = owner;
            this.name = name;
            this.descriptor = descriptor;
            this.access = access;
            this.superName = superName;
            this.candidateScore = candidateScore;
        }

        private void addInstruction(int opcode) {

            instructionCount++;

            opcodeCounts.merge(
                    opcode,
                    1,
                    Integer::sum
            );
        }

        private void addDescriptorType(String descriptor) {

            Type type = Type.getType(descriptor);

            addType(type);
        }

        private void addType(Type type) {

            switch (type.getSort()) {

                case Type.OBJECT -> classReferences.add(
                        type.getInternalName()
                );

                case Type.ARRAY -> addType(
                        type.getElementType()
                );

                case Type.METHOD -> {

                    for (Type argument :
                            type.getArgumentTypes()) {

                        addType(argument);
                    }

                    addType(type.getReturnType());
                }
            }
        }

        private void addHandle(Handle handle) {

            classReferences.add(handle.getOwner());

            if (handle.getDesc().startsWith("(")) {
                addDescriptorType(handle.getDesc());
            } else {
                addDescriptorType(handle.getDesc());
            }

            if (handle.getTag() >= Opcodes.H_GETFIELD
                    && handle.getTag() <= Opcodes.H_PUTSTATIC) {

                fieldAccesses.add(
                        new FieldAccess(
                                handle.getOwner(),
                                handle.getName(),
                                handle.getDesc(),
                                handle.getTag(),
                                handle.getTag() == Opcodes.H_GETFIELD
                                        || handle.getTag() == Opcodes.H_GETSTATIC
                        )
                );

            } else {

                methodCalls.add(
                        new MethodCall(
                                handle.getOwner(),
                                handle.getName(),
                                handle.getDesc(),
                                handle.getTag(),
                                handle.isInterface()
                        )
                );
            }
        }

        private MethodAnalysis toResult() {

            return new MethodAnalysis(
                    owner,
                    name,
                    descriptor,
                    access,
                    superName,
                    candidateScore,
                    instructionCount,
                    returnInstructions,
                    throwInstructions,
                    jumpInstructions,
                    monitorInstructions,
                    objectCreations,
                    castOperations,
                    instanceOfOperations,
                    dynamicCalls,
                    multiArrayCreations,
                    exceptionHandlers,
                    opcodeCounts,
                    methodCalls,
                    fieldAccesses,
                    classReferences,
                    constants
            );
        }
    }

    /**
     * メソッド呼び出し情報。
     */
    public record MethodCall(
            String owner,
            String name,
            String descriptor,
            int opcode,
            boolean interfaceCall
    ) {
    }

    /**
     * フィールドアクセス情報。
     */
    public record FieldAccess(
            String owner,
            String name,
            String descriptor,
            int opcode,
            boolean read
    ) {
    }

    /**
     * メソッドの解析結果。
     */
    public record MethodAnalysis(
            String owner,
            String name,
            String descriptor,
            int access,
            String superName,
            double candidateScore,

            int instructionCount,

            int returnInstructions,
            int throwInstructions,

            int jumpInstructions,
            int monitorInstructions,

            int objectCreations,
            int castOperations,
            int instanceOfOperations,

            int dynamicCalls,
            int multiArrayCreations,

            int exceptionHandlers,

            Map<Integer, Integer> opcodeCounts,

            List<MethodCall> methodCalls,
            List<FieldAccess> fieldAccesses,

            Set<String> classReferences,

            List<String> constants
    ) {

        public MethodAnalysis {

            opcodeCounts = Map.copyOf(opcodeCounts);

            methodCalls = List.copyOf(methodCalls);

            fieldAccesses = List.copyOf(fieldAccesses);

            classReferences = Set.copyOf(classReferences);

            constants = List.copyOf(constants);
        }

        public String getId() {

            return owner
                    + "#"
                    + name
                    + descriptor;
        }

        /**
         * 指定クラスを呼び出しているか。
         */
        public boolean referencesClass(String internalName) {

            return classReferences.contains(internalName);
        }

        /**
         * 指定メソッドを呼び出しているか。
         */
        public boolean callsMethod(
                String owner,
                String methodName
        ) {

            return methodCalls.stream().anyMatch(call ->
                    call.owner().equals(owner)
                            && call.name().equals(methodName)
            );
        }

        /**
         * 指定フィールドにアクセスしているか。
         */
        public boolean accessesField(
                String owner,
                String fieldName
        ) {

            return fieldAccesses.stream().anyMatch(field ->
                    field.owner().equals(owner)
                            && field.name().equals(fieldName)
            );
        }

        /**
         * 指定命令が使用されている回数。
         */
        public int getOpcodeCount(int opcode) {

            return opcodeCounts.getOrDefault(opcode, 0);
        }

        /**
         * フィールド書き込み回数。
         */
        public long getWriteCount() {

            return fieldAccesses.stream()
                    .filter(field -> !field.read())
                    .count();
        }

        /**
         * フィールド読み込み回数。
         */
        public long getReadCount() {

            return fieldAccesses.stream()
                    .filter(FieldAccess::read)
                    .count();
        }
    }

    /**
     * 解析失敗情報。
     */
    public record AnalysisFailure(
            String target,
            String reason
    ) {
    }

    /**
     * 全体の解析結果。
     */
    public record AnalysisResult(
            List<MethodAnalysis> methods,
            List<AnalysisFailure> failures
    ) {

        public AnalysisResult {

            methods = List.copyOf(methods);

            failures = List.copyOf(failures);
        }

        public int getAnalyzedCount() {
            return methods.size();
        }

        public int getFailureCount() {
            return failures.size();
        }

        public MethodAnalysis findMethod(String id) {

            return methods.stream()
                    .filter(method ->
                            method.getId().equals(id)
                    )
                    .findFirst()
                    .orElse(null);
        }
    }
}