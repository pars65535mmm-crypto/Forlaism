package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * メソッド内部の制御フローを解析する。
 *
 * ASM Analyzerを使用して、
 * 通常の分岐と例外処理を含む制御フローグラフを生成する。
 */
public final class ControlFlowAnalyzer {

    private final CandidateAnalyzer.ClassBytecodeProvider bytecodeProvider;

    public ControlFlowAnalyzer(
            CandidateAnalyzer.ClassBytecodeProvider bytecodeProvider
    ) {
        this.bytecodeProvider =
                Objects.requireNonNull(bytecodeProvider);
    }

    /**
     * 候補メソッドを解析する。
     */
    public AnalysisResult analyze(
            Collection<CandidateScorer.Candidate> candidates
    ) {

        Objects.requireNonNull(candidates);

        List<ControlFlowGraph> graphs = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (CandidateScorer.Candidate candidate : candidates) {

            String owner = candidate.method().owner();

            try {

                byte[] bytecode =
                        bytecodeProvider.getClassBytes(owner);

                if (bytecode == null) {

                    failures.add(new AnalysisFailure(
                            candidate.getId(),
                            "Class bytecode not found"
                    ));

                    continue;
                }

                ClassNode classNode = new ClassNode(Opcodes.ASM9);

                ClassReader reader = new ClassReader(bytecode);

                reader.accept(
                        classNode,
                        ClassReader.SKIP_FRAMES
                );

                MethodNode target = null;

                for (MethodNode method : classNode.methods) {

                    if (method.name.equals(
                            candidate.method().name()
                    ) && method.desc.equals(
                            candidate.method().descriptor()
                    )) {

                        target = method;
                        break;
                    }
                }

                if (target == null) {

                    failures.add(new AnalysisFailure(
                            candidate.getId(),
                            "Method not found"
                    ));

                    continue;
                }

                // abstract / nativeには通常の命令列がない
                if ((target.access & (
                        Opcodes.ACC_ABSTRACT
                                | Opcodes.ACC_NATIVE
                )) != 0) {

                    failures.add(new AnalysisFailure(
                            candidate.getId(),
                            "Method has no bytecode"
                    ));

                    continue;
                }

                ControlFlowGraph graph = analyzeMethod(
                        owner,
                        target,
                        candidate.score()
                );

                graphs.add(graph);

            } catch (Exception exception) {

                failures.add(new AnalysisFailure(
                        candidate.getId(),
                        exception.getClass().getSimpleName()
                                + ": "
                                + exception.getMessage()
                ));
            }
        }

        graphs.sort(
                Comparator.comparingDouble(
                        ControlFlowGraph::candidateScore
                ).reversed()
        );

        return new AnalysisResult(graphs, failures);
    }

    /**
     * 1つのメソッドの制御フローを解析する。
     */
    private ControlFlowGraph analyzeMethod(
            String owner,
            MethodNode method,
            double candidateScore
    ) throws AnalyzerException {

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        FlowAnalyzer analyzer = new FlowAnalyzer();

        Frame<BasicValue>[] frames =
                analyzer.analyze(owner, method);

        List<InstructionNode> nodes = new ArrayList<>();

        // --------------------------------
        // 命令ノードを生成
        // --------------------------------

        for (int i = 0; i < instructions.length; i++) {

            AbstractInsnNode instruction = instructions[i];

            int opcode = instruction.getOpcode();

            boolean reachable =
                    i < frames.length && frames[i] != null;

            nodes.add(new InstructionNode(
                    i,
                    opcode,
                    getInstructionType(instruction),
                    reachable,
                    getOpcodeName(opcode)
            ));
        }

        // --------------------------------
        // 辺を取得
        // --------------------------------

        List<ControlFlowEdge> edges = new ArrayList<>();

        for (FlowEdge edge : analyzer.getEdges()) {

            if (edge.from() < 0
                    || edge.to() < 0
                    || edge.from() >= instructions.length
                    || edge.to() >= instructions.length) {

                continue;
            }

            edges.add(new ControlFlowEdge(
                    edge.from(),
                    edge.to(),
                    edge.type()
            ));
        }

        // --------------------------------
        // 終了地点を調べる
        // --------------------------------

        List<Integer> exitNodes = new ArrayList<>();

        for (int i = 0; i < instructions.length; i++) {

            if (frames[i] == null) {
                continue;
            }

            int opcode = instructions[i].getOpcode();

            if (isExitInstruction(opcode)) {
                exitNodes.add(i);
            }
        }

        return new ControlFlowGraph(
                owner,
                method.name,
                method.desc,
                candidateScore,
                nodes,
                edges,
                exitNodes
        );
    }

    /**
     * 命令の種類を判定する。
     */
    private static String getInstructionType(
            AbstractInsnNode instruction
    ) {

        return switch (instruction.getType()) {

            case AbstractInsnNode.INSN -> "INSN";

            case AbstractInsnNode.INT_INSN -> "INT_INSN";

            case AbstractInsnNode.VAR_INSN -> "VAR_INSN";

            case AbstractInsnNode.TYPE_INSN -> "TYPE_INSN";

            case AbstractInsnNode.FIELD_INSN -> "FIELD_INSN";

            case AbstractInsnNode.METHOD_INSN -> "METHOD_INSN";

            case AbstractInsnNode.INVOKE_DYNAMIC_INSN ->
                    "INVOKE_DYNAMIC";

            case AbstractInsnNode.JUMP_INSN -> "JUMP_INSN";

            case AbstractInsnNode.LABEL -> "LABEL";

            case AbstractInsnNode.LDC_INSN -> "LDC_INSN";

            case AbstractInsnNode.IINC_INSN -> "IINC_INSN";

            case AbstractInsnNode.TABLESWITCH_INSN ->
                    "TABLESWITCH";

            case AbstractInsnNode.LOOKUPSWITCH_INSN ->
                    "LOOKUPSWITCH";

            case AbstractInsnNode.MULTIANEWARRAY_INSN ->
                    "MULTIANEWARRAY";

            case AbstractInsnNode.FRAME -> "FRAME";

            case AbstractInsnNode.LINE -> "LINE";

            default -> "UNKNOWN";
        };
    }

    /**
     * 命令番号から命令名を取得する。
     */
    private static String getOpcodeName(int opcode) {

        if (opcode < 0 || opcode >= OPCODE_NAMES.length) {
            return "NONE";
        }

        return OPCODE_NAMES[opcode];
    }

    /**
     * メソッドの終了命令かどうか。
     */
    private static boolean isExitInstruction(int opcode) {

        return opcode >= Opcodes.IRETURN
                && opcode <= Opcodes.RETURN
                || opcode == Opcodes.ATHROW;
    }

    /**
     * ASM命令名。
     */
    private static final String[] OPCODE_NAMES = {

            "NOP",
            "ACONST_NULL",

            "ICONST_M1",
            "ICONST_0",
            "ICONST_1",
            "ICONST_2",
            "ICONST_3",
            "ICONST_4",
            "ICONST_5",

            "LCONST_0",
            "LCONST_1",

            "FCONST_0",
            "FCONST_1",
            "FCONST_2",

            "DCONST_0",
            "DCONST_1",

            "BIPUSH",
            "SIPUSH",
            "LDC",

            "ILOAD",
            "LLOAD",
            "FLOAD",
            "DLOAD",
            "ALOAD",

            "IALOAD",
            "LALOAD",
            "FALOAD",
            "DALOAD",
            "AALOAD",
            "BALOAD",
            "CALOAD",
            "SALOAD",

            "ISTORE",
            "LSTORE",
            "FSTORE",
            "DSTORE",
            "ASTORE",

            "IASTORE",
            "LASTORE",
            "FASTORE",
            "DASTORE",
            "AASTORE",
            "BASTORE",
            "CASTORE",
            "SASTORE",

            "POP",
            "POP2",
            "DUP",
            "DUP_X1",
            "DUP_X2",
            "DUP2",
            "DUP2_X1",
            "DUP2_X2",
            "SWAP",

            "IADD",
            "LADD",
            "FADD",
            "DADD",
            "ISUB",
            "LSUB",
            "FSUB",
            "DSUB",
            "IMUL",
            "LMUL",
            "FMUL",
            "DMUL",
            "IDIV",
            "LDIV",
            "FDIV",
            "DDIV",
            "IREM",
            "LREM",
            "FREM",
            "DREM",

            "INEG",
            "LNEG",
            "FNEG",
            "DNEG",

            "ISHL",
            "LSHL",
            "ISHR",
            "LSHR",
            "IUSHR",
            "LUSHR",
            "IAND",
            "LAND",
            "IOR",
            "LOR",
            "IXOR",
            "LXOR",

            "IINC",

            "I2L",
            "I2F",
            "I2D",
            "L2I",
            "L2F",
            "L2D",
            "F2I",
            "F2L",
            "F2D",
            "D2I",
            "D2L",
            "D2F",
            "I2B",
            "I2C",
            "I2S",

            "LCMP",
            "FCMPL",
            "FCMPG",
            "DCMPL",
            "DCMPG",

            "IFEQ",
            "IFNE",
            "IFLT",
            "IFGE",
            "IFGT",
            "IFLE",

            "IF_ICMPEQ",
            "IF_ICMPNE",
            "IF_ICMPLT",
            "IF_ICMPGE",
            "IF_ICMPGT",
            "IF_ICMPLE",

            "IF_ACMPEQ",
            "IF_ACMPNE",

            "GOTO",
            "JSR",
            "RET",
            "TABLESWITCH",
            "LOOKUPSWITCH",

            "IRETURN",
            "LRETURN",
            "FRETURN",
            "DRETURN",
            "ARETURN",
            "RETURN",

            "GETSTATIC",
            "PUTSTATIC",
            "GETFIELD",
            "PUTFIELD",

            "INVOKEVIRTUAL",
            "INVOKESPECIAL",
            "INVOKESTATIC",
            "INVOKEINTERFACE",

            "INVOKEDYNAMIC",

            "NEW",
            "NEWARRAY",
            "ANEWARRAY",
            "ARRAYLENGTH",

            "ATHROW",
            "CHECKCAST",
            "INSTANCEOF",

            "MONITORENTER",
            "MONITOREXIT",

            "MULTIANEWARRAY",

            "IFNULL",
            "IFNONNULL"
    };

    /**
     * 制御フロー解析用Analyzer。
     */
    private static final class FlowAnalyzer
            extends Analyzer<BasicValue> {

        private final Set<FlowEdge> edges =
                new LinkedHashSet<>();

        private FlowAnalyzer() {
            super(new BasicInterpreter());
        }

        @Override
        protected void newControlFlowEdge(
                int instructionIndex,
                int successorIndex
        ) {

            edges.add(new FlowEdge(
                    instructionIndex,
                    successorIndex,
                    EdgeType.NORMAL
            ));
        }

        @Override
        protected boolean newControlFlowExceptionEdge(
                int instructionIndex,
                int successorIndex
        ) {

            edges.add(new FlowEdge(
                    instructionIndex,
                    successorIndex,
                    EdgeType.EXCEPTION
            ));

            return true;
        }

        private Set<FlowEdge> getEdges() {
            return Set.copyOf(edges);
        }
    }

    /**
     * 辺の種類。
     */
    public enum EdgeType {

        NORMAL,

        EXCEPTION
    }

    /**
     * 内部解析用の辺。
     */
    private record FlowEdge(
            int from,
            int to,
            EdgeType type
    ) {
    }

    /**
     * 外部公開用の制御フロー辺。
     */
    public record ControlFlowEdge(
            int from,
            int to,
            EdgeType type
    ) {
    }

    /**
     * 命令ノード。
     */
    public record InstructionNode(
            int index,
            int opcode,
            String instructionType,
            boolean reachable,
            String opcodeName
    ) {
    }

    /**
     * 1メソッドの制御フローグラフ。
     */
    public record ControlFlowGraph(
            String owner,
            String methodName,
            String descriptor,
            double candidateScore,
            List<InstructionNode> nodes,
            List<ControlFlowEdge> edges,
            List<Integer> exitNodes
    ) {

        public ControlFlowGraph {

            nodes = List.copyOf(nodes);

            edges = List.copyOf(edges);

            exitNodes = List.copyOf(exitNodes);
        }

        public String getId() {

            return owner
                    + "#"
                    + methodName
                    + descriptor;
        }

        /**
         * 指定命令から直接進める命令を取得する。
         */
        public List<ControlFlowEdge> getSuccessors(int index) {

            return edges.stream()
                    .filter(edge -> edge.from() == index)
                    .toList();
        }

        /**
         * 指定命令へ直接到達できる命令を取得する。
         */
        public List<ControlFlowEdge> getPredecessors(int index) {

            return edges.stream()
                    .filter(edge -> edge.to() == index)
                    .toList();
        }

        /**
         * 到達可能な命令数。
         */
        public long getReachableCount() {

            return nodes.stream()
                    .filter(InstructionNode::reachable)
                    .count();
        }

        /**
         * 到達不能な命令数。
         */
        public long getUnreachableCount() {

            return nodes.stream()
                    .filter(node -> !node.reachable())
                    .count();
        }

        /**
         * 例外経路の数。
         */
        public long getExceptionEdgeCount() {

            return edges.stream()
                    .filter(edge ->
                            edge.type() == EdgeType.EXCEPTION
                    )
                    .count();
        }

        /**
         * 通常経路の数。
         */
        public long getNormalEdgeCount() {

            return edges.stream()
                    .filter(edge ->
                            edge.type() == EdgeType.NORMAL
                    )
                    .count();
        }

        /**
         * 命令番号からノードを取得する。
         */
        public InstructionNode getNode(int index) {

            if (index < 0 || index >= nodes.size()) {
                return null;
            }

            return nodes.get(index);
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
            List<ControlFlowGraph> graphs,
            List<AnalysisFailure> failures
    ) {

        public AnalysisResult {

            graphs = List.copyOf(graphs);

            failures = List.copyOf(failures);
        }

        public int getAnalyzedCount() {
            return graphs.size();
        }

        public int getFailureCount() {
            return failures.size();
        }

        public ControlFlowGraph findMethod(String id) {

            return graphs.stream()
                    .filter(graph -> graph.getId().equals(id))
                    .findFirst()
                    .orElse(null);
        }
    }
}