package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.MethodNode;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class EnhancedDataFlowAnalyzer {

    private final CandidateAnalyzer.ClassBytecodeProvider bytecodeProvider;

    public EnhancedDataFlowAnalyzer(
            CandidateAnalyzer.ClassBytecodeProvider bytecodeProvider
    ) {
        this.bytecodeProvider = bytecodeProvider;
    }

    // =========================================================
    // Public API
    // =========================================================

    public AnalysisResult analyze(
            Collection<CandidateScorer.Candidate> candidates
    ) {
        Map<String, List<CandidateScorer.Candidate>> grouped =
                new LinkedHashMap<>();

        for (CandidateScorer.Candidate candidate : candidates) {
            MethodNode method = candidate.method();

            grouped.computeIfAbsent(
                    method.owner(),
                    key -> new ArrayList<>()
            ).add(candidate);
        }

        List<MethodAnalysis> results = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (Map.Entry<String, List<CandidateScorer.Candidate>> entry
                : grouped.entrySet()) {

            String owner = entry.getKey();

            byte[] bytes;

            try {
                bytes = bytecodeProvider.getClassBytes(owner);
            } catch (IOException | RuntimeException e) {
                failures.add(new AnalysisFailure(
                        owner,
                        null,
                        null,
                        e.getMessage()
                ));
                continue;
            }

            if (bytes == null) {
                failures.add(new AnalysisFailure(
                        owner,
                        null,
                        null,
                        "Class bytecode not found."
                ));
                continue;
            }

            ClassNode classNode = new ClassNode();

            try {
                new ClassReader(bytes).accept(
                        classNode,
                        ClassReader.SKIP_FRAMES
                );
            } catch (RuntimeException e) {
                failures.add(new AnalysisFailure(
                        owner,
                        null,
                        null,
                        "Class parsing failed: " + e.getMessage()
                ));
                continue;
            }

            for (CandidateScorer.Candidate candidate : entry.getValue()) {

                MethodNode target = candidate.method();

                org.objectweb.asm.tree.MethodNode method =
                        findMethod(
                                classNode,
                                target.name(),
                                target.descriptor()
                        );

                if (method == null) {
                    failures.add(new AnalysisFailure(
                            owner,
                            target.name(),
                            target.descriptor(),
                            "Method not found."
                    ));
                    continue;
                }

                try {
                    results.add(analyzeMethod(
                            classNode.name,
                            method,
                            candidate.score()
                    ));
                } catch (AnalyzerException | RuntimeException e) {
                    failures.add(new AnalysisFailure(
                            owner,
                            target.name(),
                            target.descriptor(),
                            "Analysis failed: " + e.getMessage()
                    ));
                }
            }
        }

        return new AnalysisResult(results, failures);
    }

    // =========================================================
    // Method analysis
    // =========================================================

    private MethodAnalysis analyzeMethod(
            String owner,
            org.objectweb.asm.tree.MethodNode method,
            double score
    ) throws AnalyzerException {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(owner, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        Map<AbstractInsnNode, Integer> indexes =
                new IdentityHashMap<>();

        for (int i = 0; i < instructions.length; i++) {
            indexes.put(instructions[i], i);
        }

        List<LocalVariableAccess> localAccesses =
                new ArrayList<>();

        List<FieldAccess> fieldAccesses =
                new ArrayList<>();

        List<Invocation> invocations =
                new ArrayList<>();

        List<ReturnValue> returnValues =
                new ArrayList<>();

        for (int i = 0; i < instructions.length; i++) {

            AbstractInsnNode instruction = instructions[i];

            Frame<SourceValue> frame = frames[i];

            if (frame == null) {
                continue;
            }

            // Local variable access
            if (instruction instanceof VarInsnNode var) {

                localAccesses.add(analyzeLocal(
                        i,
                        var,
                        frame,
                        indexes
                ));
            }

            // Field access
            if (instruction instanceof FieldInsnNode field) {

                fieldAccesses.add(analyzeField(
                        i,
                        field,
                        frame,
                        indexes
                ));
            }

            // Method invocation
            if (instruction instanceof MethodInsnNode call) {

                invocations.add(analyzeInvocation(
                        i,
                        call,
                        frame,
                        instructions,
                        frames,
                        indexes
                ));
            }

            // Return value
            if (isReturnOpcode(instruction.getOpcode())) {

                if (instruction.getOpcode() == Opcodes.RETURN) {
                    continue;
                }

                if (frame.getStackSize() > 0) {

                    SourceValue value =
                            frame.getStack(frame.getStackSize() - 1);

                    returnValues.add(new ReturnValue(
                            i,
                            instruction.getOpcode(),
                            resolveOrigins(
                                    value,
                                    instructions,
                                    frames,
                                    indexes
                            )
                    ));
                }
            }
        }

        return new MethodAnalysis(
                owner,
                method.name,
                method.desc,
                score,
                localAccesses,
                fieldAccesses,
                invocations,
                returnValues,
                instructions.length
        );
    }

    // =========================================================
    // Local variable analysis
    // =========================================================

    private LocalVariableAccess analyzeLocal(
            int instructionIndex,
            VarInsnNode instruction,
            Frame<SourceValue> frame,
            Map<AbstractInsnNode, Integer> indexes
    ) {

        int opcode = instruction.getOpcode();

        boolean load =
                opcode >= Opcodes.ILOAD
                        && opcode <= Opcodes.ALOAD;

        boolean store =
                opcode >= Opcodes.ISTORE
                        && opcode <= Opcodes.ASTORE;

        List<InstructionOrigin> origins = new ArrayList<>();

        if (load) {

            if (instruction.var < frame.getLocals()) {

                SourceValue value =
                        frame.getLocal(instruction.var);

                origins.addAll(resolveOrigins(
                        value,
                        null,
                        null,
                        indexes
                ));
            }

        } else if (store) {

            if (frame.getStackSize() > 0) {

                SourceValue value =
                        frame.getStack(
                                frame.getStackSize() - 1
                        );

                origins.addAll(resolveOrigins(
                        value,
                        null,
                        null,
                        indexes
                ));
            }
        }

        return new LocalVariableAccess(
                instructionIndex,
                instruction.var,
                opcode,
                load,
                store,
                origins
        );
    }

    // =========================================================
    // Field analysis
    // =========================================================

    private FieldAccess analyzeField(
            int instructionIndex,
            FieldInsnNode field,
            Frame<SourceValue> frame,
            Map<AbstractInsnNode, Integer> indexes
    ) {

        int opcode = field.getOpcode();

        boolean read =
                opcode == Opcodes.GETFIELD
                        || opcode == Opcodes.GETSTATIC;

        boolean write =
                opcode == Opcodes.PUTFIELD
                        || opcode == Opcodes.PUTSTATIC;

        List<InstructionOrigin> valueOrigins =
                new ArrayList<>();

        List<InstructionOrigin> receiverOrigins =
                new ArrayList<>();

        if (read) {

            if (opcode == Opcodes.GETFIELD
                    && frame.getStackSize() > 0) {

                receiverOrigins.addAll(resolveOrigins(
                        frame.getStack(
                                frame.getStackSize() - 1
                        ),
                        null,
                        null,
                        indexes
                ));
            }

        } else if (write) {

            int stackSize = frame.getStackSize();

            if (stackSize > 0) {

                valueOrigins.addAll(resolveOrigins(
                        frame.getStack(stackSize - 1),
                        null,
                        null,
                        indexes
                ));
            }

            if (opcode == Opcodes.PUTFIELD
                    && stackSize >= 2) {

                receiverOrigins.addAll(resolveOrigins(
                        frame.getStack(stackSize - 2),
                        null,
                        null,
                        indexes
                ));
            }
        }

        return new FieldAccess(
                instructionIndex,
                field.owner,
                field.name,
                field.desc,
                opcode,
                read,
                write,
                receiverOrigins,
                valueOrigins
        );
    }

    // =========================================================
    // Invocation analysis
    // =========================================================

    private Invocation analyzeInvocation(
            int instructionIndex,
            MethodInsnNode call,
            Frame<SourceValue> frame,
            AbstractInsnNode[] instructions,
            Frame<SourceValue>[] frames,
            Map<AbstractInsnNode, Integer> indexes
    ) {

        Type[] argumentTypes =
                Type.getArgumentTypes(call.desc);

        boolean isStatic =
                call.getOpcode() == Opcodes.INVOKESTATIC;

        int receiverCount = isStatic ? 0 : 1;

        int requiredValues =
                argumentTypes.length + receiverCount;

        int startIndex =
                frame.getStackSize() - requiredValues;

        if (startIndex < 0) {
            return new Invocation(
                    instructionIndex,
                    call.owner,
                    call.name,
                    call.desc,
                    call.getOpcode(),
                    List.of(),
                    List.of(),
                    true
            );
        }

        List<InstructionOrigin> receiverOrigins =
                new ArrayList<>();

        if (!isStatic) {

            receiverOrigins.addAll(resolveOrigins(
                    frame.getStack(startIndex),
                    instructions,
                    frames,
                    indexes
            ));
        }

        List<Argument> arguments = new ArrayList<>();

        for (int i = 0; i < argumentTypes.length; i++) {

            SourceValue value = frame.getStack(
                    startIndex + receiverCount + i
            );

            arguments.add(new Argument(
                    i,
                    argumentTypes[i].getDescriptor(),
                    resolveOrigins(
                            value,
                            instructions,
                            frames,
                            indexes
                    )
            ));
        }

        return new Invocation(
                instructionIndex,
                call.owner,
                call.name,
                call.desc,
                call.getOpcode(),
                receiverOrigins,
                arguments,
                false
        );
    }

    // =========================================================
    // Origin resolution
    // =========================================================

    /**
     * SourceValueの生成元を取得する。
     *
     * ALOADの場合は、その命令の直前に存在する
     * ローカル変数の値も参照する。
     */
    private List<InstructionOrigin> resolveOrigins(
            SourceValue value,
            AbstractInsnNode[] instructions,
            Frame<SourceValue>[] frames,
            Map<AbstractInsnNode, Integer> indexes
    ) {

        if (value == null) {
            return List.of();
        }

        Map<Integer, InstructionOrigin> results =
                new LinkedHashMap<>();

        for (AbstractInsnNode source : value.insns) {

            Integer index = indexes.get(source);

            if (index == null) {
                continue;
            }

            results.put(index, new InstructionOrigin(
                    index,
                    source.getOpcode(),
                    describe(source)
            ));

            /*
             * ALOADの場合:
             *
             * ALOAD 2
             *
             * の直前にあるローカル変数2の値を取得する。
             */
            if (source instanceof VarInsnNode var
                    && source.getOpcode() == Opcodes.ALOAD
                    && instructions != null
                    && frames != null
                    && index < frames.length) {

                Frame<SourceValue> frame = frames[index];

                if (frame != null
                        && var.var < frame.getLocals()) {

                    SourceValue localValue =
                            frame.getLocal(var.var);

                    if (localValue != null) {

                        for (AbstractInsnNode localSource
                                : localValue.insns) {

                            Integer localIndex =
                                    indexes.get(localSource);

                            if (localIndex == null) {
                                continue;
                            }

                            results.put(
                                    localIndex,
                                    new InstructionOrigin(
                                            localIndex,
                                            localSource.getOpcode(),
                                            describe(localSource)
                                    )
                            );
                        }
                    }
                }
            }
        }

        return List.copyOf(results.values());
    }

    // =========================================================
    // Instruction utilities
    // =========================================================

    private boolean isReturnOpcode(int opcode) {

        return opcode == Opcodes.IRETURN
                || opcode == Opcodes.LRETURN
                || opcode == Opcodes.FRETURN
                || opcode == Opcodes.DRETURN
                || opcode == Opcodes.ARETURN
                || opcode == Opcodes.RETURN;
    }

    private String describe(AbstractInsnNode instruction) {

        if (instruction instanceof MethodInsnNode method) {
            return "METHOD "
                    + method.owner
                    + "#"
                    + method.name
                    + method.desc;
        }

        if (instruction instanceof FieldInsnNode field) {
            return "FIELD "
                    + field.owner
                    + "#"
                    + field.name
                    + " "
                    + field.desc;
        }

        if (instruction instanceof VarInsnNode var) {
            return "VAR "
                    + instruction.getOpcode()
                    + " local="
                    + var.var;
        }

        return "OPCODE " + instruction.getOpcode();
    }

    private org.objectweb.asm.tree.MethodNode findMethod(
            ClassNode classNode,
            String name,
            String descriptor
    ) {

        for (org.objectweb.asm.tree.MethodNode method
                : classNode.methods) {

            if (method.name.equals(name)
                    && method.desc.equals(descriptor)) {
                return method;
            }
        }

        return null;
    }

    // =========================================================
    // Result records
    // =========================================================

    public record AnalysisResult(
            List<MethodAnalysis> methods,
            List<AnalysisFailure> failures
    ) {
        public AnalysisResult {
            methods = List.copyOf(methods);
            failures = List.copyOf(failures);
        }

        public int getAnalyzedMethodCount() {
            return methods.size();
        }

        public int getFailureCount() {
            return failures.size();
        }

        public List<FieldAccess> findFieldAccesses(
                String owner,
                String fieldName
        ) {
            return methods.stream()
                    .flatMap(m -> m.fieldAccesses().stream())
                    .filter(f -> f.owner().equals(owner))
                    .filter(f -> f.name().equals(fieldName))
                    .toList();
        }

        public List<Invocation> findInvocations(
                String owner,
                String methodName
        ) {
            return methods.stream()
                    .flatMap(m -> m.invocations().stream())
                    .filter(i -> i.owner().equals(owner))
                    .filter(i -> i.name().equals(methodName))
                    .toList();
        }
    }

    public record MethodAnalysis(
            String owner,
            String name,
            String descriptor,
            double candidateScore,
            List<LocalVariableAccess> localAccesses,
            List<FieldAccess> fieldAccesses,
            List<Invocation> invocations,
            List<ReturnValue> returnValues,
            int instructionCount
    ) {
        public MethodAnalysis {
            localAccesses = List.copyOf(localAccesses);
            fieldAccesses = List.copyOf(fieldAccesses);
            invocations = List.copyOf(invocations);
            returnValues = List.copyOf(returnValues);
        }
    }

    public record LocalVariableAccess(
            int instructionIndex,
            int localSlot,
            int opcode,
            boolean load,
            boolean store,
            List<InstructionOrigin> origins
    ) {
        public LocalVariableAccess {
            origins = List.copyOf(origins);
        }
    }

    public record FieldAccess(
            int instructionIndex,
            String owner,
            String name,
            String descriptor,
            int opcode,
            boolean read,
            boolean write,
            List<InstructionOrigin> receiverOrigins,
            List<InstructionOrigin> valueOrigins
    ) {
        public FieldAccess {
            receiverOrigins = List.copyOf(receiverOrigins);
            valueOrigins = List.copyOf(valueOrigins);
        }
    }

    public record Invocation(
            int instructionIndex,
            String owner,
            String name,
            String descriptor,
            int opcode,
            List<InstructionOrigin> receiverOrigins,
            List<Argument> arguments,
            boolean invalidStack
    ) {
        public Invocation {
            receiverOrigins = List.copyOf(receiverOrigins);
            arguments = List.copyOf(arguments);
        }
    }

    public record Argument(
            int argumentIndex,
            String descriptor,
            List<InstructionOrigin> origins
    ) {
        public Argument {
            origins = List.copyOf(origins);
        }
    }

    public record ReturnValue(
            int instructionIndex,
            int opcode,
            List<InstructionOrigin> origins
    ) {
        public ReturnValue {
            origins = List.copyOf(origins);
        }
    }

    public record InstructionOrigin(
            int instructionIndex,
            int opcode,
            String description
    ) {
    }

    public record AnalysisFailure(
            String owner,
            String methodName,
            String descriptor,
            String reason
    ) {
    }
}