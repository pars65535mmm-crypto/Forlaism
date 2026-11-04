package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.analysis.CandidateScorer;
import com.tyami.forlaism.aaitoka.graph.MethodNode;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;


import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DataFlowAnalyzer {

    private final CandidateAnalyzer.ClassBytecodeProvider bytecodeProvider;

    public DataFlowAnalyzer(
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
                        "Failed to load class: " + e.getMessage()
                ));
                continue;
            }

            if (bytes == null) {
                failures.add(new AnalysisFailure(
                        owner,
                        null,
                        null,
                        "Class bytecode was not found."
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
                        "Failed to parse class: " + e.getMessage()
                ));
                continue;
            }

            for (CandidateScorer.Candidate candidate : entry.getValue()) {
                MethodNode target = candidate.method();

                org.objectweb.asm.tree.MethodNode asmMethod =
                        findMethod(
                                classNode,
                                target.name(),
                                target.descriptor()
                        );

                if (asmMethod == null) {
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
                            asmMethod,
                            candidate
                    ));
                } catch (AnalyzerException | RuntimeException e) {
                    failures.add(new AnalysisFailure(
                            owner,
                            target.name(),
                            target.descriptor(),
                            "Data flow analysis failed: " + e.getMessage()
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
            CandidateScorer.Candidate candidate
    ) throws AnalyzerException {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(owner, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        Map<AbstractInsnNode, Integer> instructionIndexes =
                new IdentityHashMap<>();

        for (int i = 0; i < instructions.length; i++) {
            instructionIndexes.put(instructions[i], i);
        }

        List<InvocationAnalysis> invocations =
                new ArrayList<>();

        for (int i = 0; i < instructions.length; i++) {
            AbstractInsnNode instruction = instructions[i];

            if (!(instruction instanceof MethodInsnNode call)) {
                continue;
            }

            Frame<SourceValue> frame = frames[i];

            if (frame == null) {
                continue;
            }

            invocations.add(analyzeInvocation(
                    i,
                    call,
                    frame,
                    instructionIndexes
            ));
        }

        return new MethodAnalysis(
                owner,
                method.name,
                method.desc,
                candidate.score(),
                invocations,
                instructions.length
        );
    }

    // =========================================================
    // Invocation analysis
    // =========================================================

    private InvocationAnalysis analyzeInvocation(
            int instructionIndex,
            MethodInsnNode call,
            Frame<SourceValue> frame,
            Map<AbstractInsnNode, Integer> instructionIndexes
    ) {
        Type[] argumentTypes =
                Type.getArgumentTypes(call.desc);

        boolean isStatic =
                call.getOpcode() == Opcodes.INVOKESTATIC;

        int receiverCount = isStatic ? 0 : 1;

        int requiredValues =
                argumentTypes.length + receiverCount;

        int stackSize = frame.getStackSize();

        int startIndex =
                stackSize - requiredValues;

        if (startIndex < 0) {
            return new InvocationAnalysis(
                    instructionIndex,
                    call.owner,
                    call.name,
                    call.desc,
                    call.getOpcode(),
                    null,
                    List.of(),
                    true
            );
        }

        ValueOrigin receiver = null;

        if (!isStatic) {
            receiver = createOrigin(
                    frame.getStack(startIndex),
                    instructionIndexes
            );
        }

        List<ArgumentAnalysis> arguments =
                new ArrayList<>();

        for (int i = 0; i < argumentTypes.length; i++) {
            SourceValue value =
                    frame.getStack(startIndex + receiverCount + i);

            arguments.add(new ArgumentAnalysis(
                    i,
                    argumentTypes[i].getDescriptor(),
                    createOrigin(value, instructionIndexes)
            ));
        }

        return new InvocationAnalysis(
                instructionIndex,
                call.owner,
                call.name,
                call.desc,
                call.getOpcode(),
                receiver,
                arguments,
                false
        );
    }

    // =========================================================
    // Source extraction
    // =========================================================

    private ValueOrigin createOrigin(
            SourceValue value,
            Map<AbstractInsnNode, Integer> instructionIndexes
    ) {
        if (value == null) {
            return new ValueOrigin(
                    0,
                    List.of()
            );
        }

        List<InstructionOrigin> origins =
                new ArrayList<>();

        for (AbstractInsnNode instruction : value.insns) {
            Integer index =
                    instructionIndexes.get(instruction);

            if (index == null) {
                continue;
            }

            origins.add(new InstructionOrigin(
                    index,
                    instruction.getOpcode(),
                    describeInstruction(instruction)
            ));
        }

        origins.sort(
                (a, b) -> Integer.compare(
                        a.instructionIndex(),
                        b.instructionIndex()
                )
        );

        return new ValueOrigin(
                value.getSize(),
                origins
        );
    }

    // =========================================================
    // Instruction description
    // =========================================================

    private String describeInstruction(
            AbstractInsnNode instruction
    ) {
        int opcode = instruction.getOpcode();

        if (instruction instanceof MethodInsnNode method) {
            return "METHOD "
                    + method.owner
                    + "#"
                    + method.name
                    + method.desc;
        }

        if (instruction instanceof org.objectweb.asm.tree.FieldInsnNode field) {
            return "FIELD "
                    + field.owner
                    + "#"
                    + field.name
                    + " "
                    + field.desc;
        }

        if (instruction instanceof org.objectweb.asm.tree.VarInsnNode var) {
            return "VAR "
                    + opcode
                    + " local="
                    + var.var;
        }

        if (instruction instanceof org.objectweb.asm.tree.TypeInsnNode type) {
            return "TYPE "
                    + opcode
                    + " "
                    + type.desc;
        }

        if (instruction instanceof org.objectweb.asm.tree.LdcInsnNode ldc) {
            return "LDC " + String.valueOf(ldc.cst);
        }

        if (instruction instanceof org.objectweb.asm.tree.IntInsnNode integer) {
            return "INT "
                    + opcode
                    + " operand="
                    + integer.operand;
        }

        if (instruction instanceof org.objectweb.asm.tree.IincInsnNode iinc) {
            return "IINC local="
                    + iinc.var
                    + " increment="
                    + iinc.incr;
        }

        return "OPCODE " + opcode;
    }

    // =========================================================
    // Utilities
    // =========================================================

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

        public List<InvocationAnalysis> getAllInvocations() {
            return methods.stream()
                    .flatMap(m -> m.invocations().stream())
                    .toList();
        }

        public List<InvocationAnalysis> findInvocations(
                String owner,
                String methodName
        ) {
            return getAllInvocations().stream()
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
            List<InvocationAnalysis> invocations,
            int instructionCount
    ) {
        public MethodAnalysis {
            invocations = List.copyOf(invocations);
        }

        public List<InvocationAnalysis> findCalls(String name) {
            return invocations.stream()
                    .filter(i -> i.name().equals(name))
                    .toList();
        }

        public List<InvocationAnalysis> findCallsToClass(
                String internalClassName
        ) {
            return invocations.stream()
                    .filter(i -> i.owner().equals(internalClassName))
                    .toList();
        }
    }

    public record InvocationAnalysis(
            int instructionIndex,
            String owner,
            String name,
            String descriptor,
            int opcode,
            ValueOrigin receiver,
            List<ArgumentAnalysis> arguments,
            boolean invalidStack
    ) {
        public InvocationAnalysis {
            arguments = List.copyOf(arguments);
        }

        public boolean isStaticCall() {
            return opcode == Opcodes.INVOKESTATIC;
        }

        public boolean hasReceiver() {
            return receiver != null;
        }
    }

    public record ArgumentAnalysis(
            int argumentIndex,
            String descriptor,
            ValueOrigin origin
    ) {
    }

    public record ValueOrigin(
            int sizeWords,
            List<InstructionOrigin> instructions
    ) {
        public ValueOrigin {
            instructions = List.copyOf(instructions);
        }

        public boolean hasKnownOrigin() {
            return !instructions.isEmpty();
        }

        public boolean originatesFromOpcode(int opcode) {
            return instructions.stream()
                    .anyMatch(i -> i.opcode() == opcode);
        }

        public boolean referencesField(
                String owner,
                String fieldName
        ) {
            return instructions.stream()
                    .anyMatch(i ->
                            i.description().startsWith("FIELD ")
                                    && i.description().contains(
                                            owner + "#" + fieldName
                                    )
                    );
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