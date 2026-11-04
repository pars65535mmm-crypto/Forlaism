package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Interprocedural Receiver Analyzer.
 *
 * メソッド呼び出しを横断してReceiverの生成元を追跡する。
 *
 * 主な機能:
 * - メソッド戻り値の追跡
 * - ARETURNの解析
 * - 戻り値が別メソッド呼び出しの場合の再帰解析
 * - フィールド読み込みの追跡
 * - this / 引数 / NEWの識別
 *
 * 注意:
 * この解析だけでオブジェクト同一性を証明することはできない。
 */
public class InterproceduralReceiverAnalyzer {

    public interface BytecodeProvider {

        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    private final int maxDepth;

    private final Map<String, ClassNode> classCache =
            new ConcurrentHashMap<>();

    public InterproceduralReceiverAnalyzer(
            BytecodeProvider bytecodeProvider
    ) {
        this(bytecodeProvider, 32);
    }

    public InterproceduralReceiverAnalyzer(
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
     * ReceiverIdentityAnalyzerの結果から解析を開始する。
     */
    public AnalysisResult analyze(
            ReceiverIdentityAnalyzer.AnalysisResult source
    ) {

        if (source == null) {
            return AnalysisResult.failure(
                    "Source analysis is null."
            );
        }

        List<ReceiverPath> paths = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (ReceiverIdentityAnalyzer.ReceiverIdentity identity
                : source.identities()) {

            try {
                MethodContext caller = loadMethod(
                        identity.callerOwner(),
                        identity.methodName(),
                        identity.methodDescriptor()
                );

                if (caller == null) {
                    failures.add(new AnalysisFailure(
                            identity.callerOwner(),
                            identity.methodName(),
                            identity.methodDescriptor(),
                            "Caller method was not found."
                    ));
                    continue;
                }

                for (ReceiverIdentityAnalyzer.Origin origin
                        : identity.origins()) {

                    if (origin.type()
                            != ReceiverIdentityAnalyzer.OriginType.METHOD_RETURN) {
                        continue;
                    }

                    AbstractInsnNode instruction =
                            caller.instructions[origin.instructionIndex()];

                    if (!(instruction instanceof MethodInsnNode invocation)) {
                        continue;
                    }

                    List<TraceNode> trace = new ArrayList<>();

                    Set<MethodKey> visited = new HashSet<>();

                    trace.add(new TraceNode(
                            TraceType.FIELD_RECEIVER,
                            caller.owner,
                            caller.method.name,
                            caller.method.desc,
                            origin.instructionIndex(),
                            null,
                            null,
                            "Receiver originates from a method return."
                    ));

                    traceMethodReturn(
                            invocation,
                            caller,
                            trace,
                            visited,
                            0,
                            failures
                    );

                    paths.add(new ReceiverPath(
                            identity,
                            List.copyOf(trace)
                    ));
                }

            } catch (Exception e) {

                failures.add(new AnalysisFailure(
                        identity.callerOwner(),
                        identity.methodName(),
                        identity.methodDescriptor(),
                        e.toString()
                ));
            }
        }

        return new AnalysisResult(
                paths,
                failures
        );
    }

    /**
     * 複数の解析結果を統合して解析する。
     */
    public AnalysisResult analyzeAll(
            Collection<ReceiverIdentityAnalyzer.AnalysisResult> sources
    ) {

        if (sources == null) {
            return AnalysisResult.failure(
                    "Source collection is null."
            );
        }

        List<ReceiverPath> paths = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        for (ReceiverIdentityAnalyzer.AnalysisResult source : sources) {

            AnalysisResult result = analyze(source);

            paths.addAll(result.paths());
            failures.addAll(result.failures());
        }

        return new AnalysisResult(
                paths,
                failures
        );
    }

    /**
     * メソッドの戻り値を再帰的に追跡する。
     */
    private void traceMethodReturn(
            MethodInsnNode invocation,
            MethodContext caller,
            List<TraceNode> trace,
            Set<MethodKey> visited,
            int depth,
            List<AnalysisFailure> failures
    ) {

        if (depth >= maxDepth) {

            trace.add(new TraceNode(
                    TraceType.DEPTH_LIMIT,
                    invocation.owner,
                    invocation.name,
                    invocation.desc,
                    -1,
                    null,
                    null,
                    "Maximum interprocedural depth reached."
            ));

            return;
        }

        MethodKey key = new MethodKey(
                invocation.owner,
                invocation.name,
                invocation.desc
        );

        if (!visited.add(key)) {

            trace.add(new TraceNode(
                    TraceType.CYCLE,
                    invocation.owner,
                    invocation.name,
                    invocation.desc,
                    -1,
                    null,
                    null,
                    "Recursive method call detected."
            ));

            return;
        }

        try {
            MethodContext target = loadMethod(
                    invocation.owner,
                    invocation.name,
                    invocation.desc
            );

            if (target == null) {

                trace.add(new TraceNode(
                        TraceType.UNRESOLVED_METHOD,
                        invocation.owner,
                        invocation.name,
                        invocation.desc,
                        -1,
                        null,
                        null,
                        "Target method was not found."
                ));

                return;
            }

            if ((target.method.access & (
                    Opcodes.ACC_ABSTRACT
                            | Opcodes.ACC_NATIVE
            )) != 0) {

                trace.add(new TraceNode(
                        TraceType.UNRESOLVED_METHOD,
                        target.owner,
                        target.method.name,
                        target.method.desc,
                        -1,
                        null,
                        null,
                        "Target method has no bytecode."
                ));

                return;
            }

            if (target.frames == null) {
                return;
            }

            int returnCount = 0;

            for (int i = 0; i < target.instructions.length; i++) {

                AbstractInsnNode instruction =
                        target.instructions[i];

                if (instruction.getOpcode() != Opcodes.ARETURN) {
                    continue;
                }

                Frame<SourceValue> frame = target.frames[i];

                if (frame == null || frame.getStackSize() < 1) {
                    continue;
                }

                returnCount++;

                SourceValue returnedValue =
                        frame.getStack(frame.getStackSize() - 1);

                trace.add(new TraceNode(
                        TraceType.METHOD_RETURN,
                        target.owner,
                        target.method.name,
                        target.method.desc,
                        i,
                        null,
                        null,
                        "ARETURN found."
                ));

                traceValue(
                        returnedValue,
                        target,
                        trace,
                        visited,
                        depth + 1,
                        failures
                );
            }

            if (returnCount == 0) {

                trace.add(new TraceNode(
                        TraceType.NO_RETURN,
                        target.owner,
                        target.method.name,
                        target.method.desc,
                        -1,
                        null,
                        null,
                        "No reachable ARETURN instruction found."
                ));
            }

        } catch (Exception e) {

            failures.add(new AnalysisFailure(
                    invocation.owner,
                    invocation.name,
                    invocation.desc,
                    e.toString()
            ));

        } finally {
            visited.remove(key);
        }
    }

    /**
     * SourceValueの生成元を追跡する。
     */
    private void traceValue(
            SourceValue value,
            MethodContext context,
            List<TraceNode> trace,
            Set<MethodKey> visited,
            int depth,
            List<AnalysisFailure> failures
    ) {

        if (value == null) {
            return;
        }

        if (depth >= maxDepth) {

            trace.add(new TraceNode(
                    TraceType.DEPTH_LIMIT,
                    context.owner,
                    context.method.name,
                    context.method.desc,
                    -1,
                    null,
                    null,
                    "Maximum value trace depth reached."
            ));

            return;
        }

        if (value.insns == null || value.insns.isEmpty()) {

            trace.add(new TraceNode(
                    TraceType.PARAMETER_OR_UNKNOWN,
                    context.owner,
                    context.method.name,
                    context.method.desc,
                    -1,
                    null,
                    null,
                    "Value has no recorded source instruction."
            ));

            return;
        }

        for (AbstractInsnNode source : value.insns) {

            int index = context.method.instructions.indexOf(source);

            if (index < 0) {
                continue;
            }

            int opcode = source.getOpcode();

            /*
             * ローカル変数
             */
            if (source instanceof VarInsnNode varInsn
                    && opcode == Opcodes.ALOAD) {

                int slot = varInsn.var;

                if (slot == 0
                        && (context.method.access
                        & Opcodes.ACC_STATIC) == 0) {

                    trace.add(new TraceNode(
                            TraceType.THIS,
                            context.owner,
                            context.method.name,
                            context.method.desc,
                            index,
                            slot,
                            null,
                            "Current instance."
                    ));

                    continue;
                }

                Frame<SourceValue> frame = context.frames[index];

                if (frame == null || slot >= frame.getLocals()) {
                    continue;
                }

                SourceValue local = frame.getLocal(slot);

                if (local.insns == null || local.insns.isEmpty()) {

                    trace.add(new TraceNode(
                            TraceType.PARAMETER_OR_UNKNOWN,
                            context.owner,
                            context.method.name,
                            context.method.desc,
                            index,
                            slot,
                            null,
                            "Possible method parameter or uninitialized local."
                    ));

                } else {

                    traceValue(
                            local,
                            context,
                            trace,
                            visited,
                            depth + 1,
                            failures
                    );
                }

                continue;
            }

            /*
             * ASTORE
             */
            if (source instanceof VarInsnNode
                    && opcode == Opcodes.ASTORE) {

                Frame<SourceValue> frame = context.frames[index];

                if (frame != null && frame.getStackSize() > 0) {

                    traceValue(
                            frame.getStack(frame.getStackSize() - 1),
                            context,
                            trace,
                            visited,
                            depth + 1,
                            failures
                    );
                }

                continue;
            }

            /*
             * フィールド読み込み
             */
            if (source instanceof FieldInsnNode field) {

                if (opcode == Opcodes.GETFIELD) {

                    trace.add(new TraceNode(
                            TraceType.FIELD_READ,
                            context.owner,
                            context.method.name,
                            context.method.desc,
                            index,
                            null,
                            field.owner + "." + field.name,
                            field.desc,
                            "Object obtained from instance field."
                    ));

                } else if (opcode == Opcodes.GETSTATIC) {

                    trace.add(new TraceNode(
                            TraceType.STATIC_FIELD_READ,
                            context.owner,
                            context.method.name,
                            context.method.desc,
                            index,
                            null,
                            field.owner + "." + field.name,
                            field.desc,
                            "Object obtained from static field."
                    ));
                }

                continue;
            }

            /*
             * メソッド呼び出し
             */
            if (source instanceof MethodInsnNode methodInsn) {

                trace.add(new TraceNode(
                        TraceType.METHOD_CALL,
                        context.owner,
                        context.method.name,
                        context.method.desc,
                        index,
                        null,
                        methodInsn.owner + "." + methodInsn.name,
                        methodInsn.desc,
                        "Returned value originates from another invocation."
                ));

                traceMethodReturn(
                        methodInsn,
                        context,
                        trace,
                        visited,
                        depth + 1,
                        failures
                );

                continue;
            }

            /*
             * NEW
             */
            if (source instanceof TypeInsnNode typeInsn
                    && opcode == Opcodes.NEW) {

                trace.add(new TraceNode(
                        TraceType.ALLOCATION,
                        context.owner,
                        context.method.name,
                        context.method.desc,
                        index,
                        null,
                        typeInsn.desc,
                        null,
                        "Object allocation."
                ));

                continue;
            }

            /*
             * CHECKCAST
             */
            if (opcode == Opcodes.CHECKCAST) {

                Frame<SourceValue> frame = context.frames[index];

                if (frame != null && frame.getStackSize() > 0) {

                    traceValue(
                            frame.getStack(frame.getStackSize() - 1),
                            context,
                            trace,
                            visited,
                            depth + 1,
                            failures
                    );
                }

                continue;
            }

            trace.add(new TraceNode(
                    TraceType.OTHER,
                    context.owner,
                    context.method.name,
                    context.method.desc,
                    index,
                    null,
                    null,
                    null,
                    "Unclassified source instruction: " + opcode
            ));
        }
    }

    /**
     * メソッド情報とFrameを読み込む。
     */
    private MethodContext loadMethod(
            String owner,
            String name,
            String descriptor
    ) throws Exception {

        ClassNode classNode = loadClass(owner);

        if (classNode == null) {
            return null;
        }

        for (MethodNode method : classNode.methods) {

            if (!method.name.equals(name)
                    || !method.desc.equals(descriptor)) {
                continue;
            }

            if ((method.access & (
                    Opcodes.ACC_ABSTRACT
                            | Opcodes.ACC_NATIVE
            )) != 0) {

                return new MethodContext(
                        owner,
                        method,
                        method.instructions.toArray(),
                        null
                );
            }

            Analyzer<SourceValue> analyzer =
                    new Analyzer<>(new SourceInterpreter());

            Frame<SourceValue>[] frames =
                    analyzer.analyze(owner, method);

            return new MethodContext(
                    owner,
                    method,
                    method.instructions.toArray(),
                    frames
            );
        }

        return null;
    }

    /**
     * クラスをキャッシュ付きで読み込む。
     */
    private ClassNode loadClass(String internalName)
            throws Exception {

        ClassNode cached = classCache.get(internalName);

        if (cached != null) {
            return cached;
        }

        byte[] bytes =
                bytecodeProvider.getClassBytes(internalName);

        if (bytes == null) {
            return null;
        }

        ClassNode classNode = new ClassNode();

        new ClassReader(bytes).accept(
                classNode,
                ClassReader.SKIP_FRAMES
        );

        ClassNode previous =
                classCache.putIfAbsent(internalName, classNode);

        return previous != null ? previous : classNode;
    }

    /**
     * キャッシュをクリアする。
     */
    public void clearCache() {
        classCache.clear();
    }

    /*
     * =========================================================
     * Internal Types
     * =========================================================
     */

    private record MethodKey(
            String owner,
            String name,
            String descriptor
    ) {
    }

    private record MethodContext(
            String owner,
            MethodNode method,
            AbstractInsnNode[] instructions,
            Frame<SourceValue>[] frames
    ) {
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public enum TraceType {

        FIELD_RECEIVER,

        METHOD_CALL,

        METHOD_RETURN,

        FIELD_READ,

        STATIC_FIELD_READ,

        THIS,

        PARAMETER_OR_UNKNOWN,

        ALLOCATION,

        NO_RETURN,

        UNRESOLVED_METHOD,

        DEPTH_LIMIT,

        CYCLE,

        OTHER
    }

    public record TraceNode(
            TraceType type,
            String owner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,
            Integer localSlot,
            String fieldOrMethod,
            String descriptor,
            String description
    ) {

        public TraceNode(
                TraceType type,
                String owner,
                String methodName,
                String methodDescriptor,
                int instructionIndex,
                Integer localSlot,
                String fieldOrMethod,
                String description
        ) {
            this(
                    type,
                    owner,
                    methodName,
                    methodDescriptor,
                    instructionIndex,
                    localSlot,
                    fieldOrMethod,
                    null,
                    description
            );
        }
    }

    public record ReceiverPath(
            ReceiverIdentityAnalyzer.ReceiverIdentity root,
            List<TraceNode> trace
    ) {

        public boolean contains(TraceType type) {
            return trace.stream()
                    .anyMatch(node -> node.type() == type);
        }

        public List<TraceNode> getNodes(TraceType type) {
            return trace.stream()
                    .filter(node -> node.type() == type)
                    .toList();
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
            List<ReceiverPath> paths,
            List<AnalysisFailure> failures
    ) {

        public static AnalysisResult failure(String reason) {
            return new AnalysisResult(
                    List.of(),
                    List.of(new AnalysisFailure(
                            null,
                            null,
                            null,
                            reason
                    ))
            );
        }

        public List<ReceiverPath> getPathsByField(
                String owner,
                String name,
                String descriptor
        ) {

            return paths.stream()
                    .filter(path -> {

                        ReceiverIdentityAnalyzer.ReceiverIdentity root =
                                path.root();

                        return root.fieldOwner().equals(owner)
                                && root.fieldName().equals(name)
                                && root.fieldDescriptor().equals(descriptor);
                    })
                    .toList();
        }

        public List<ReceiverPath> getPathsContaining(
                TraceType type
        ) {

            return paths.stream()
                    .filter(path -> path.contains(type))
                    .toList();
        }

        public List<ReceiverPath> getAllocationPaths() {
            return getPathsContaining(TraceType.ALLOCATION);
        }

        public List<ReceiverPath> getMethodReturnPaths() {
            return getPathsContaining(TraceType.METHOD_RETURN);
        }
    }
}