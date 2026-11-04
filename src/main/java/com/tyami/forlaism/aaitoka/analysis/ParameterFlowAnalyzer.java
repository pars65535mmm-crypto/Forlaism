package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parameter Flow Analyzer.
 *
 * メソッド呼び出し元の引数と、
 * 呼び出し先の引数slotを結び付ける。
 *
 * 対象:
 * - INVOKESTATIC
 * - INVOKEVIRTUAL
 * - INVOKEINTERFACE
 * - INVOKESPECIAL
 *
 * 現段階では呼び出し先の直接指定されたownerを解析する。
 */
public class ParameterFlowAnalyzer {

    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    private final ConcurrentHashMap<String, ClassNode> classCache =
            new ConcurrentHashMap<>();

    public ParameterFlowAnalyzer(
            BytecodeProvider bytecodeProvider
    ) {
        this.bytecodeProvider = bytecodeProvider;
    }

    /**
     * 指定クラス内のすべてのメソッド呼び出しを解析する。
     */
    public AnalysisResult analyze(String internalName) {

        List<ParameterFlow> flows = new ArrayList<>();
        List<ParameterUse> parameterUses = new ArrayList<>();
        List<ParameterReturn> parameterReturns = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        try {
            ClassNode classNode = loadClass(internalName);

            if (classNode == null) {
                return AnalysisResult.failure(
                        internalName,
                        "Class bytecode was not found."
                );
            }

            for (MethodNode method : classNode.methods) {

                if (method.instructions.size() == 0) {
                    continue;
                }

                try {
                    analyzeMethod(
                            classNode.name,
                            method,
                            flows,
                            parameterUses,
                            parameterReturns,
                            failures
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
                flows,
                parameterUses,
                parameterReturns,
                failures
        );
    }

    /**
     * メソッド単位の解析。
     */
    private void analyzeMethod(
            String owner,
            MethodNode method,
            List<ParameterFlow> flows,
            List<ParameterUse> parameterUses,
            List<ParameterReturn> parameterReturns,
            List<AnalysisFailure> failures
    ) throws AnalyzerException {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(owner, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        /*
         * 自メソッドの引数使用箇所を調べる。
         */
        List<ParameterInfo> parameters =
                createParameters(owner, method);

        analyzeParameterUses(
                owner,
                method,
                parameters,
                frames,
                instructions,
                parameterUses,
                parameterReturns
        );

        /*
         * メソッド呼び出しを調べる。
         */
        for (int i = 0; i < instructions.length; i++) {

            AbstractInsnNode instruction = instructions[i];

            if (!(instruction instanceof MethodInsnNode invocation)) {
                continue;
            }

            Frame<SourceValue> frame = frames[i];

            if (frame == null) {
                continue;
            }

            analyzeInvocation(
                    owner,
                    method,
                    invocation,
                    i,
                    frame,
                    flows
            );
        }
    }

    /**
     * メソッド引数のslot情報を生成する。
     */
    private List<ParameterInfo> createParameters(
            String owner,
            MethodNode method
    ) {

        List<ParameterInfo> result = new ArrayList<>();

        int slot = 0;

        boolean isStatic =
                (method.access & Opcodes.ACC_STATIC) != 0;

        if (!isStatic) {
            slot = 1;
        }

        Type[] argumentTypes =
                Type.getArgumentTypes(method.desc);

        for (int i = 0; i < argumentTypes.length; i++) {

            Type type = argumentTypes[i];

            result.add(new ParameterInfo(
                    owner,
                    method.name,
                    method.desc,
                    i,
                    slot,
                    type.getDescriptor(),
                    type.getSize()
            ));

            slot += type.getSize();
        }

        return result;
    }

    /**
     * メソッド呼び出しの引数を解析する。
     */
    private void analyzeInvocation(
            String callerOwner,
            MethodNode caller,
            MethodInsnNode invocation,
            int instructionIndex,
            Frame<SourceValue> frame,
            List<ParameterFlow> results
    ) {

        Type[] argumentTypes =
                Type.getArgumentTypes(invocation.desc);

        boolean isStatic =
                invocation.getOpcode() == Opcodes.INVOKESTATIC;

        int receiverCount = isStatic ? 0 : 1;

        int argumentStart =
                frame.getStackSize() - argumentTypes.length;

        if (argumentStart < receiverCount) {
            return;
        }

        /*
         * Receiverは引数より前に存在する。
         */
        SourceValue receiver = null;

        if (!isStatic) {
            receiver = frame.getStack(
                    argumentStart - 1
            );
        }

        /*
         * 呼び出し先の引数slotを計算する。
         */
        int targetSlot = isStatic ? 0 : 1;

        for (int argumentIndex = 0;
             argumentIndex < argumentTypes.length;
             argumentIndex++) {

            Type argumentType = argumentTypes[argumentIndex];

            SourceValue argumentValue =
                    frame.getStack(argumentStart + argumentIndex);

            List<InstructionOrigin> origins =
                    extractOrigins(argumentValue, caller);

            results.add(new ParameterFlow(
                    callerOwner,
                    caller.name,
                    caller.desc,
                    instructionIndex,

                    invocation.owner,
                    invocation.name,
                    invocation.desc,

                    argumentIndex,
                    targetSlot,
                    argumentType.getDescriptor(),
                    argumentType.getSize(),

                    origins,
                    receiver == null
                            ? List.of()
                            : extractOrigins(receiver, caller)
            ));

            targetSlot += argumentType.getSize();
        }
    }

    /**
     * メソッド引数がどこで使用されているか調べる。
     */
    private void analyzeParameterUses(
            String owner,
            MethodNode method,
            List<ParameterInfo> parameters,
            Frame<SourceValue>[] frames,
            AbstractInsnNode[] instructions,
            List<ParameterUse> uses,
            List<ParameterReturn> returns
    ) {

        for (ParameterInfo parameter : parameters) {

            for (int i = 0; i < instructions.length; i++) {

                AbstractInsnNode instruction = instructions[i];

                if (!(instruction instanceof VarInsnNode varInsn)) {
                    continue;
                }

                if (frames[i] == null) {
                    continue;
                }

                if (varInsn.var != parameter.localSlot()) {
                    continue;
                }

                if (!isLoadOpcode(instruction.getOpcode())) {
                    continue;
                }

                /*
                 * Frameは命令実行前の状態。
                 * local slotに残っている値を調べる。
                 */
                SourceValue value =
                        frames[i].getLocal(parameter.localSlot());

                boolean possibleParameterOrigin =
                        value != null
                                && (value.insns == null || value.insns.isEmpty());

                if (possibleParameterOrigin) {

                    uses.add(new ParameterUse(
                            owner,
                            method.name,
                            method.desc,
                            parameter.index(),
                            parameter.localSlot(),
                            i,
                            instruction.getOpcode(),
                            parameter.typeDescriptor()
                    ));
                }
            }

            /*
             * ARETURNなどで引数が直接返されるケースを調べる。
             */
            for (int i = 0; i < instructions.length; i++) {

                AbstractInsnNode instruction = instructions[i];

                if (instruction.getOpcode() != Opcodes.ARETURN
                        && instruction.getOpcode() != Opcodes.IRETURN
                        && instruction.getOpcode() != Opcodes.LRETURN
                        && instruction.getOpcode() != Opcodes.FRETURN
                        && instruction.getOpcode() != Opcodes.DRETURN) {
                    continue;
                }

                Frame<SourceValue> frame = frames[i];

                if (frame == null || frame.getStackSize() == 0) {
                    continue;
                }

                SourceValue returnValue =
                        frame.getStack(frame.getStackSize() - 1);

                if (containsDirectParameterLoad(
                        returnValue,
                        instructions,
                        parameter.localSlot()
                )) {

                    returns.add(new ParameterReturn(
                            owner,
                            method.name,
                            method.desc,
                            parameter.index(),
                            parameter.localSlot(),
                            i,
                            instruction.getOpcode(),
                            parameter.typeDescriptor()
                    ));
                }
            }
        }
    }

    /**
     * 戻り値の生成元に指定slotのALOADがあるか。
     */
    private boolean containsDirectParameterLoad(
            SourceValue value,
            AbstractInsnNode[] instructions,
            int slot
    ) {

        if (value == null || value.insns == null) {
            return false;
        }

        for (AbstractInsnNode origin : value.insns) {

            if (origin instanceof VarInsnNode varInsn
                    && origin.getOpcode() == Opcodes.ALOAD
                    && varInsn.var == slot) {

                return true;
            }
        }

        return false;
    }

    private boolean isLoadOpcode(int opcode) {

        return opcode >= Opcodes.ILOAD
                && opcode <= Opcodes.ALOAD;
    }

    /**
     * SourceValueの生成元命令を取得する。
     */
    private List<InstructionOrigin> extractOrigins(
            SourceValue value,
            MethodNode method
    ) {

        if (value == null || value.insns == null) {
            return List.of();
        }

        Set<InstructionOrigin> origins =
                new LinkedHashSet<>();

        for (AbstractInsnNode instruction : value.insns) {

            int index = method.instructions.indexOf(instruction);

            origins.add(new InstructionOrigin(
                    index,
                    instruction.getOpcode(),
                    instruction.getClass().getSimpleName()
            ));
        }

        return origins.stream()
                .sorted(Comparator.comparingInt(
                        InstructionOrigin::instructionIndex
                ))
                .toList();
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

    public void clearCache() {
        classCache.clear();
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    public record ParameterInfo(
            String owner,
            String methodName,
            String methodDescriptor,
            int index,
            int localSlot,
            String typeDescriptor,
            int size
    ) {
    }

    public record InstructionOrigin(
            int instructionIndex,
            int opcode,
            String instructionType
    ) {
    }

    public record ParameterFlow(
            String callerOwner,
            String callerMethod,
            String callerDescriptor,
            int invocationIndex,

            String calleeOwner,
            String calleeMethod,
            String calleeDescriptor,

            int argumentIndex,
            int targetLocalSlot,
            String argumentType,
            int argumentSize,

            List<InstructionOrigin> argumentOrigins,
            List<InstructionOrigin> receiverOrigins
    ) {
    }

    public record ParameterUse(
            String owner,
            String methodName,
            String methodDescriptor,
            int parameterIndex,
            int localSlot,
            int instructionIndex,
            int opcode,
            String typeDescriptor
    ) {
    }

    public record ParameterReturn(
            String owner,
            String methodName,
            String methodDescriptor,
            int parameterIndex,
            int localSlot,
            int instructionIndex,
            int opcode,
            String typeDescriptor
    ) {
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
            List<ParameterFlow> flows,
            List<ParameterUse> parameterUses,
            List<ParameterReturn> parameterReturns,
            List<AnalysisFailure> failures
    ) {

        public static AnalysisResult failure(
                String owner,
                String reason
        ) {

            return new AnalysisResult(
                    owner,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(new AnalysisFailure(
                            owner,
                            null,
                            null,
                            reason
                    ))
            );
        }

        /**
         * 指定された呼び出し先の引数フローを取得する。
         */
        public List<ParameterFlow> getFlowsTo(
                String owner,
                String method,
                String descriptor
        ) {

            return flows.stream()
                    .filter(flow ->
                            flow.calleeOwner().equals(owner)
                                    && flow.calleeMethod().equals(method)
                                    && flow.calleeDescriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * 指定メソッドの引数使用箇所を取得する。
         */
        public List<ParameterUse> getParameterUses(
                String owner,
                String method,
                String descriptor
        ) {

            return parameterUses.stream()
                    .filter(use ->
                            use.owner().equals(owner)
                                    && use.methodName().equals(method)
                                    && use.methodDescriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * 指定メソッドが引数を返している箇所を取得する。
         */
        public List<ParameterReturn> getParameterReturns(
                String owner,
                String method,
                String descriptor
        ) {

            return parameterReturns.stream()
                    .filter(result ->
                            result.owner().equals(owner)
                                    && result.methodName().equals(method)
                                    && result.methodDescriptor().equals(descriptor)
                    )
                    .toList();
        }

        /**
         * 指定メソッドから呼び出されたメソッドを取得する。
         */
        public List<ParameterFlow> getFlowsFrom(
                String owner,
                String method,
                String descriptor
        ) {

            return flows.stream()
                    .filter(flow ->
                            flow.callerOwner().equals(owner)
                                    && flow.callerMethod().equals(method)
                                    && flow.callerDescriptor().equals(descriptor)
                    )
                    .toList();
        }
    }
}