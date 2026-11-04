package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Reaching Definitions Analysis.
 *
 * 各命令の実行時点で、どの変数定義が到達可能なのかを解析する。
 *
 * CFGを利用するため、分岐・ループを考慮できる。
 */
public class ReachingDefinitionsAnalyzer {

    /**
     * クラスバイトコード取得インターフェース。
     */
    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    public ReachingDefinitionsAnalyzer(BytecodeProvider bytecodeProvider) {
        this.bytecodeProvider = bytecodeProvider;
    }

    /**
     * 指定されたクラス・メソッドを解析する。
     */
    public AnalysisResult analyze(
            String owner,
            String methodName,
            String descriptor
    ) {
        List<AnalysisFailure> failures = new ArrayList<>();

        try {
            byte[] bytes = bytecodeProvider.getClassBytes(owner);

            if (bytes == null) {
                return new AnalysisResult(
                        owner,
                        methodName,
                        descriptor,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(new AnalysisFailure(
                                owner,
                                methodName,
                                descriptor,
                                "Class bytecode was not found."
                        ))
                );
            }

            ClassNode classNode = new ClassNode();

            new org.objectweb.asm.ClassReader(bytes).accept(
                    classNode,
                    org.objectweb.asm.ClassReader.SKIP_FRAMES
            );

            MethodNode target = null;

            for (MethodNode method : classNode.methods) {
                if (method.name.equals(methodName)
                        && method.desc.equals(descriptor)) {
                    target = method;
                    break;
                }
            }

            if (target == null) {
                return new AnalysisResult(
                        owner,
                        methodName,
                        descriptor,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(new AnalysisFailure(
                                owner,
                                methodName,
                                descriptor,
                                "Method was not found."
                        ))
                );
            }

            return analyzeMethod(classNode.name, target);

        } catch (Exception e) {
            failures.add(new AnalysisFailure(
                    owner,
                    methodName,
                    descriptor,
                    e.toString()
            ));

            return new AnalysisResult(
                    owner,
                    methodName,
                    descriptor,
                    List.of(),
                    List.of(),
                    List.of(),
                    failures
            );
        }
    }

    /**
     * メソッド単位の解析。
     */
    private AnalysisResult analyzeMethod(
            String owner,
            MethodNode method
    ) throws AnalyzerException {

        int instructionCount = method.instructions.size();

        if (instructionCount == 0) {
            return new AnalysisResult(
                    owner,
                    method.name,
                    method.desc,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
        }

        /*
         * 1. CFG構築
         */

        ControlFlowCollector collector =
                new ControlFlowCollector();

        collector.analyze(owner, method);

        List<Set<Integer>> successors =
                collector.getSuccessors(instructionCount);

        List<Set<Integer>> predecessors =
                collector.getPredecessors(instructionCount);

        List<Set<Integer>> exceptionPredecessors =
                collector.getExceptionPredecessors(instructionCount);

        /*
         * 2. 命令ごとの定義情報を生成
         */

        List<Definition> definitions = new ArrayList<>();

        List<Definition> definitionsAtInstruction =
                new ArrayList<>(
                        Collections.nCopies(instructionCount, null)
                );

        List<InstructionAccess> accesses = new ArrayList<>();

        for (int i = 0; i < instructionCount; i++) {
            AbstractInsnNode insn = method.instructions.get(i);

            int opcode = insn.getOpcode();

            if (insn instanceof VarInsnNode varInsn) {
                int slot = varInsn.var;

                if (isStoreOpcode(opcode)) {
                    Definition definition = new Definition(
                            owner,
                            method.name,
                            method.desc,
                            slot,
                            getLocalWidth(opcode),
                            i,
                            opcode,
                            false
                    );

                    definitions.add(definition);
                    definitionsAtInstruction.set(i, definition);

                    accesses.add(new InstructionAccess(
                            i,
                            opcode,
                            slot,
                            AccessType.STORE
                    ));

                } else if (isLoadOpcode(opcode)) {

                    accesses.add(new InstructionAccess(
                            i,
                            opcode,
                            slot,
                            AccessType.LOAD
                    ));
                }

            } else if (insn instanceof IincInsnNode iinc) {

                Definition definition = new Definition(
                        owner,
                        method.name,
                        method.desc,
                        iinc.var,
                        1,
                        i,
                        opcode,
                        false
                );

                definitions.add(definition);
                definitionsAtInstruction.set(i, definition);

                accesses.add(new InstructionAccess(
                        i,
                        opcode,
                        iinc.var,
                        AccessType.READ_WRITE
                ));
            }
        }

        /*
         * 3. メソッド引数を初期定義として登録
         */

        List<Definition> parameterDefinitions =
                createParameterDefinitions(owner, method);

        definitions.addAll(parameterDefinitions);

        /*
         * 4. Reaching Definitionsの固定点計算
         *
         * IN[n]  = OUT[normal predecessors]
         *        + IN[exception predecessors]
         *
         * OUT[n] = GEN[n] + (IN[n] - KILL[n])
         *
         * 例外経路では命令実行前のローカル変数状態を使う。
         */

        List<Set<Definition>> inSets =
                createEmptySets(instructionCount);

        List<Set<Definition>> outSets =
                createEmptySets(instructionCount);

        boolean changed;

        do {
            changed = false;

            for (int i = 0; i < instructionCount; i++) {

                /*
                 * IN集合
                 */

                Set<Definition> newIn = new LinkedHashSet<>();

                if (i == 0) {
                    newIn.addAll(parameterDefinitions);
                }

                // 通常の制御フロー
                for (int predecessor : predecessors.get(i)) {
                    newIn.addAll(outSets.get(predecessor));
                }

                // 例外制御フロー
                for (int predecessor : exceptionPredecessors.get(i)) {
                    newIn.addAll(inSets.get(predecessor));
                }

                /*
                 * OUT集合
                 */

                Set<Definition> newOut =
                        new LinkedHashSet<>(newIn);

                Definition generated =
                        definitionsAtInstruction.get(i);

                if (generated != null) {

                    newOut.removeIf(existing ->
                            overlaps(existing, generated)
                    );

                    newOut.add(generated);
                }

                if (!newIn.equals(inSets.get(i))) {
                    inSets.set(i, newIn);
                    changed = true;
                }

                if (!newOut.equals(outSets.get(i))) {
                    outSets.set(i, newOut);
                    changed = true;
                }
            }

        } while (changed);

        /*
         * 5. LOAD / IINCに到達する定義を取得
         */

        List<Use> uses = new ArrayList<>();

        for (InstructionAccess access : accesses) {

            if (access.type() == AccessType.STORE) {
                continue;
            }

            Set<Definition> reaching = new LinkedHashSet<>();

            for (Definition definition : inSets.get(
                    access.instructionIndex()
            )) {
                if (definition.slot() == access.localSlot()) {
                    reaching.add(definition);
                }
            }

            uses.add(new Use(
                    owner,
                    method.name,
                    method.desc,
                    access.instructionIndex(),
                    access.localSlot(),
                    access.opcode(),
                    access.type(),
                    new ArrayList<>(reaching)
            ));
        }

        /*
         * 6. CFG情報を整理
         */

        List<ControlFlowEdge> edges = new ArrayList<>();

        for (int from = 0; from < instructionCount; from++) {

            for (int to : successors.get(from)) {
                edges.add(new ControlFlowEdge(
                        from,
                        to,
                        false
                ));
            }

            for (int to : collector.exceptionSuccessors.get(from)) {
                edges.add(new ControlFlowEdge(
                        from,
                        to,
                        true
                ));
            }
        }

        return new AnalysisResult(
                owner,
                method.name,
                method.desc,
                definitions,
                uses,
                edges,
                List.of()
        );
    }

    /**
     * メソッド引数の初期定義を生成する。
     */
    private List<Definition> createParameterDefinitions(
            String owner,
            MethodNode method
    ) {

        List<Definition> result = new ArrayList<>();

        int slot = 0;

        if ((method.access & Opcodes.ACC_STATIC) == 0) {

            result.add(new Definition(
                    owner,
                    method.name,
                    method.desc,
                    slot,
                    1,
                    -1,
                    -1,
                    true
            ));

            slot++;
        }

        Type[] arguments = Type.getArgumentTypes(method.desc);

        for (int i = 0; i < arguments.length; i++) {

            Type argument = arguments[i];

            result.add(new Definition(
                    owner,
                    method.name,
                    method.desc,
                    slot,
                    argument.getSize(),
                    -1,
                    -1,
                    true
            ));

            slot += argument.getSize();
        }

        return result;
    }

    /**
     * 定義同士のローカル変数slot範囲が重複するか。
     */
    private boolean overlaps(
            Definition first,
            Definition second
    ) {

        int firstStart = first.slot();
        int firstEnd = firstStart + first.width();

        int secondStart = second.slot();
        int secondEnd = secondStart + second.width();

        return firstStart < secondEnd
                && secondStart < firstEnd;
    }

    private List<Set<Definition>> createEmptySets(int size) {

        List<Set<Definition>> result = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            result.add(new LinkedHashSet<>());
        }

        return result;
    }

    private boolean isLoadOpcode(int opcode) {
        return opcode >= Opcodes.ILOAD
                && opcode <= Opcodes.ALOAD;
    }

    private boolean isStoreOpcode(int opcode) {
        return opcode >= Opcodes.ISTORE
                && opcode <= Opcodes.ASTORE;
    }

    private int getLocalWidth(int opcode) {

        return switch (opcode) {
            case Opcodes.LSTORE, Opcodes.DSTORE -> 2;
            default -> 1;
        };
    }

    /*
     * =========================================================
     * CFG Collector
     * =========================================================
     */

    private static class ControlFlowCollector
            extends Analyzer<BasicValue> {

        private final List<Set<Integer>> normalSuccessors =
                new ArrayList<>();

        private final List<Set<Integer>> exceptionSuccessors =
                new ArrayList<>();

        private final List<Set<Integer>> predecessors =
                new ArrayList<>();

        private final List<Set<Integer>> exceptionPredecessors =
                new ArrayList<>();

        ControlFlowCollector() {
            super(new BasicInterpreter());
        }

        @Override
        protected void init(String owner, MethodNode method)
                throws AnalyzerException {

            int size = method.instructions.size();

            normalSuccessors.clear();
            exceptionSuccessors.clear();
            predecessors.clear();
            exceptionPredecessors.clear();

            for (int i = 0; i < size; i++) {
                normalSuccessors.add(new LinkedHashSet<>());
                exceptionSuccessors.add(new LinkedHashSet<>());
                predecessors.add(new LinkedHashSet<>());
                exceptionPredecessors.add(new LinkedHashSet<>());
            }
        }

        @Override
        protected void newControlFlowEdge(
                int instructionIndex,
                int successorIndex
        ) {

            normalSuccessors.get(instructionIndex)
                    .add(successorIndex);

            predecessors.get(successorIndex)
                    .add(instructionIndex);
        }

        @Override
        protected boolean newControlFlowExceptionEdge(
                int instructionIndex,
                int successorIndex
        ) {

            exceptionSuccessors.get(instructionIndex)
                    .add(successorIndex);

            exceptionPredecessors.get(successorIndex)
                    .add(instructionIndex);

            return true;
        }

        List<Set<Integer>> getSuccessors(int size) {
            return normalSuccessors;
        }

        List<Set<Integer>> getPredecessors(int size) {
            return predecessors;
        }

        List<Set<Integer>> getExceptionPredecessors(int size) {
            return exceptionPredecessors;
        }
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public record Definition(
            String owner,
            String methodName,
            String descriptor,
            int slot,
            int width,
            int instructionIndex,
            int opcode,
            boolean parameter
    ) {
    }

    public record Use(
            String owner,
            String methodName,
            String descriptor,
            int instructionIndex,
            int localSlot,
            int opcode,
            AccessType accessType,
            List<Definition> reachingDefinitions
    ) {
    }

    public record InstructionAccess(
            int instructionIndex,
            int opcode,
            int localSlot,
            AccessType type
    ) {
    }

    public record ControlFlowEdge(
            int from,
            int to,
            boolean exceptionEdge
    ) {
    }

    public enum AccessType {
        LOAD,
        STORE,
        READ_WRITE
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
            String methodName,
            String descriptor,
            List<Definition> definitions,
            List<Use> uses,
            List<ControlFlowEdge> edges,
            List<AnalysisFailure> failures
    ) {

        /**
         * 指定命令に到達する定義を取得する。
         */
        public List<Definition> getReachingDefinitions(
                int instructionIndex
        ) {

            return uses.stream()
                    .filter(use ->
                            use.instructionIndex() == instructionIndex
                    )
                    .flatMap(use ->
                            use.reachingDefinitions().stream()
                    )
                    .distinct()
                    .toList();
        }

        /**
         * 指定slotの定義を取得する。
         */
        public List<Definition> getDefinitionsForSlot(int slot) {

            return definitions.stream()
                    .filter(definition ->
                            definition.slot() == slot
                    )
                    .toList();
        }

        /**
         * 指定slotの使用箇所を取得する。
         */
        public List<Use> getUsesForSlot(int slot) {

            return uses.stream()
                    .filter(use ->
                            use.localSlot() == slot
                    )
                    .toList();
        }
    }
}