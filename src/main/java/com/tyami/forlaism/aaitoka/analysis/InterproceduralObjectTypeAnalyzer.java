package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;

import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * メソッド間のオブジェクト型情報を解析する。
 *
 * ObjectTypeAnalyzer が取得した型情報を利用し、
 * メソッド呼び出しをまたいだ引数・戻り値の伝播を追跡する。
 *
 * 注意:
 * - SourceInterpreter は命令の値の生成元を追跡するものであり、
 *   実行時オブジェクトの同一性を証明するものではない。
 * - 仮想メソッドの実装先は、このクラス単体では完全には解決しない。
 */
public class InterproceduralObjectTypeAnalyzer implements Opcodes {

    private final BytecodeProvider bytecodeProvider;

    private final ObjectTypeAnalyzer objectTypeAnalyzer;

    private final Collection<String> classNames;

    public InterproceduralObjectTypeAnalyzer(
            BytecodeProvider bytecodeProvider,
            ObjectTypeAnalyzer objectTypeAnalyzer,
            Collection<String> classNames
    ) {
        this.bytecodeProvider = bytecodeProvider;
        this.objectTypeAnalyzer = objectTypeAnalyzer;
        this.classNames = new ArrayList<>(classNames);
    }

    /**
     * 指定されたクラス群を解析する。
     */
    public AnalysisResult analyze() {

        List<ParameterFlow> parameterFlows = new ArrayList<>();

        List<ReturnFlow> returnFlows = new ArrayList<>();

        List<AnalysisFailure> failures = new ArrayList<>();

        Map<MethodKey, List<ObjectTypeAnalyzer.ObjectType>> observations =
                new LinkedHashMap<>();

        Map<String, ClassNode> classCache = new HashMap<>();

        /*
         * 各クラスのObjectTypeAnalyzerの結果を取得する。
         */
        for (String owner : classNames) {

            try {

                byte[] bytes = bytecodeProvider.getClassBytes(owner);

                if (bytes == null) {

                    failures.add(new AnalysisFailure(
                            owner,
                            "<class>",
                            "Class bytecode not found"
                    ));

                    continue;
                }

                ObjectTypeAnalyzer.AnalysisResult result =
                        objectTypeAnalyzer.analyze(owner, bytes);

                /*
                 * ObjectTypeをメソッド単位で分類する。
                 */
                for (ObjectTypeAnalyzer.ObjectType objectType
                        : result.types()) {

                    MethodKey key = new MethodKey(
                            objectType.callerOwner(),
                            objectType.methodName(),
                            objectType.methodDescriptor()
                    );

                    observations.computeIfAbsent(
                            key,
                            ignored -> new ArrayList<>()
                    ).add(objectType);
                }

                /*
                 * クラス構造を読み込む。
                 */
                ClassNode classNode = new ClassNode();

                new ClassReader(bytes).accept(
                        classNode,
                        ClassReader.SKIP_DEBUG
                );

                classCache.put(owner, classNode);

                /*
                 * ObjectTypeAnalyzer側で失敗した解析も引き継ぐ。
                 */
                for (ObjectTypeAnalyzer.AnalysisFailure failure
                        : result.failures()) {

                    failures.add(new AnalysisFailure(
                            failure.owner(),
                            failure.methodName(),
                            failure.reason()
                    ));
                }

            } catch (Exception exception) {

                failures.add(new AnalysisFailure(
                        owner,
                        "<class>",
                        exception.toString()
                ));
            }
        }

        /*
         * メソッド単位で呼び出し関係を解析する。
         */
        for (Map.Entry<String, ClassNode> classEntry
                : classCache.entrySet()) {

            String callerOwner = classEntry.getKey();

            ClassNode classNode = classEntry.getValue();

            for (MethodNode method : classNode.methods) {

                if (method.instructions == null
                        || method.instructions.size() == 0) {

                    continue;
                }

                if ((method.access & (
                        Opcodes.ACC_ABSTRACT
                                | Opcodes.ACC_NATIVE
                )) != 0) {

                    continue;
                }

                try {

                    analyzeMethod(
                            callerOwner,
                            method,
                            observations,
                            parameterFlows,
                            returnFlows
                    );

                } catch (Exception exception) {

                    failures.add(new AnalysisFailure(
                            callerOwner,
                            method.name + method.desc,
                            exception.toString()
                    ));
                }
            }
        }

        return new AnalysisResult(
                parameterFlows,
                returnFlows,
                failures
        );
    }

    /**
     * メソッド内の呼び出しを解析する。
     */
    private void analyzeMethod(
            String callerOwner,
            MethodNode method,
            Map<MethodKey, List<ObjectTypeAnalyzer.ObjectType>> observations,
            List<ParameterFlow> parameterFlows,
            List<ReturnFlow> returnFlows
    ) throws Exception {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(callerOwner, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        Map<AbstractInsnNode, Integer> instructionIndexes =
                new HashMap<>();

        for (int i = 0; i < instructions.length; i++) {

            instructionIndexes.put(instructions[i], i);
        }

        MethodKey callerKey = new MethodKey(
                callerOwner,
                method.name,
                method.desc
        );

        List<ObjectTypeAnalyzer.ObjectType> callerObservations =
                observations.getOrDefault(
                        callerKey,
                        Collections.emptyList()
                );

        for (int instructionIndex = 0;
             instructionIndex < instructions.length;
             instructionIndex++) {

            AbstractInsnNode instruction = instructions[instructionIndex];

            Frame<SourceValue> frame = frames[instructionIndex];

            if (frame == null) {
                continue;
            }

            if (instruction instanceof MethodInsnNode methodCall) {

                analyzeMethodCall(
                        callerKey,
                        methodCall,
                        instructionIndex,
                        frame,
                        instructionIndexes,
                        callerObservations,
                        observations,
                        parameterFlows,
                        returnFlows
                );
            }

            if (instruction instanceof InvokeDynamicInsnNode dynamicCall) {

                analyzeDynamicCall(
                        callerKey,
                        dynamicCall,
                        instructionIndex,
                        frame,
                        instructionIndexes,
                        callerObservations,
                        parameterFlows
                );
            }
        }
    }

    /**
     * 通常のメソッド呼び出しを解析する。
     */
    private void analyzeMethodCall(
            MethodKey caller,
            MethodInsnNode call,
            int instructionIndex,
            Frame<SourceValue> frame,
            Map<AbstractInsnNode, Integer> instructionIndexes,
            List<ObjectTypeAnalyzer.ObjectType> callerObservations,
            Map<MethodKey, List<ObjectTypeAnalyzer.ObjectType>> observations,
            List<ParameterFlow> parameterFlows,
            List<ReturnFlow> returnFlows
    ) {

        Type[] argumentTypes = Type.getArgumentTypes(call.desc);

        Type returnType = Type.getReturnType(call.desc);

        boolean isStatic = call.getOpcode() == INVOKESTATIC;

        int receiverCount = isStatic ? 0 : 1;

        int argumentStart =
                frame.getStackSize()
                        - argumentTypes.length
                        - receiverCount;

        if (argumentStart < 0) {
            return;
        }

        MethodKey callee = new MethodKey(
                call.owner,
                call.name,
                call.desc
        );

        /*
         * Receiverを解析する。
         */
        if (!isStatic) {

            SourceValue receiver =
                    frame.getStack(argumentStart);

            Set<Integer> sourceIndexes =
                    getSourceIndexes(
                            receiver,
                            instructionIndexes
                    );

            List<TypeSource> sources =
                    findTypeSources(
                            callerObservations,
                            sourceIndexes
                    );

            for (TypeSource source : sources) {

                ObjectTypeAnalyzer.ObjectType objectType =
                        source.objectType();

                parameterFlows.add(new ParameterFlow(
                        caller,
                        instructionIndex,
                        callee,
                        -1,
                        "RECEIVER",
                        objectType.typeInfo().descriptor(),
                        Set.copyOf(objectType.runtimeCandidates()),
                        source.sourceInstructionIndex()
                ));
            }
        }

        /*
         * 引数を解析する。
         */
        for (int argumentIndex = 0;
             argumentIndex < argumentTypes.length;
             argumentIndex++) {

            int stackIndex =
                    argumentStart
                            + receiverCount
                            + argumentIndex;

            SourceValue argument =
                    frame.getStack(stackIndex);

            Set<Integer> sourceIndexes =
                    getSourceIndexes(
                            argument,
                            instructionIndexes
                    );

            List<TypeSource> sources =
                    findTypeSources(
                            callerObservations,
                            sourceIndexes
                    );

            for (TypeSource source : sources) {

                ObjectTypeAnalyzer.ObjectType objectType =
                        source.objectType();

                parameterFlows.add(new ParameterFlow(
                        caller,
                        instructionIndex,
                        callee,
                        argumentIndex,
                        argumentTypes[argumentIndex].getClassName(),
                        objectType.typeInfo().descriptor(),
                        Set.copyOf(objectType.runtimeCandidates()),
                        source.sourceInstructionIndex()
                ));
            }
        }

        /*
         * 戻り値の型情報を記録する。
         */
        if (returnType.getSort() != Type.VOID) {

            List<ObjectTypeAnalyzer.ObjectType> calleeObservations =
                    observations.getOrDefault(
                            callee,
                            Collections.emptyList()
                    );

            for (ObjectTypeAnalyzer.ObjectType objectType
                    : calleeObservations) {

                ObjectTypeAnalyzer.TypeInfo typeInfo =
                        objectType.typeInfo();

                /*
                 * 現在のObjectTypeAnalyzerで存在する
                 * METHOD_RETURNだけを対象とする。
                 */
                if (typeInfo.origin()
                        != ObjectTypeAnalyzer.TypeOrigin.METHOD_RETURN) {

                    continue;
                }

                returnFlows.add(new ReturnFlow(
                        callee,
                        objectType.instructionIndex(),
                        caller,
                        instructionIndex,
                        returnType.getClassName(),
                        typeInfo.descriptor(),
                        Set.copyOf(objectType.runtimeCandidates())
                ));
            }
        }
    }

    /**
     * invokedynamicを解析する。
     */
    private void analyzeDynamicCall(
            MethodKey caller,
            InvokeDynamicInsnNode call,
            int instructionIndex,
            Frame<SourceValue> frame,
            Map<AbstractInsnNode, Integer> instructionIndexes,
            List<ObjectTypeAnalyzer.ObjectType> callerObservations,
            List<ParameterFlow> parameterFlows
    ) {

        Type[] argumentTypes = Type.getArgumentTypes(call.desc);

        int argumentStart =
                frame.getStackSize() - argumentTypes.length;

        if (argumentStart < 0) {
            return;
        }

        for (int i = 0; i < argumentTypes.length; i++) {

            SourceValue argument =
                    frame.getStack(argumentStart + i);

            Set<Integer> sourceIndexes =
                    getSourceIndexes(
                            argument,
                            instructionIndexes
                    );

            List<TypeSource> sources =
                    findTypeSources(
                            callerObservations,
                            sourceIndexes
                    );

            for (TypeSource source : sources) {

                ObjectTypeAnalyzer.ObjectType objectType =
                        source.objectType();

                parameterFlows.add(new ParameterFlow(
                        caller,
                        instructionIndex,
                        null,
                        i,
                        argumentTypes[i].getClassName(),
                        objectType.typeInfo().descriptor(),
                        Set.copyOf(objectType.runtimeCandidates()),
                        source.sourceInstructionIndex()
                ));
            }
        }
    }

    /**
     * SourceValueから生成元命令のインデックスを取得する。
     */
    private Set<Integer> getSourceIndexes(
            SourceValue value,
            Map<AbstractInsnNode, Integer> instructionIndexes
    ) {

        Set<Integer> indexes = new LinkedHashSet<>();

        if (value == null || value.insns == null) {
            return indexes;
        }

        for (AbstractInsnNode instruction : value.insns) {

            Integer index = instructionIndexes.get(instruction);

            if (index != null) {
                indexes.add(index);
            }
        }

        return indexes;
    }

    /**
     * ObjectTypeAnalyzerの観測結果と生成元命令を照合する。
     */
    private List<TypeSource> findTypeSources(
            List<ObjectTypeAnalyzer.ObjectType> observations,
            Set<Integer> sourceIndexes
    ) {

        List<TypeSource> result = new ArrayList<>();

        for (ObjectTypeAnalyzer.ObjectType objectType : observations) {

            /*
             * 観測命令そのものが生成元である場合。
             */
            if (sourceIndexes.contains(
                    objectType.instructionIndex()
            )) {

                result.add(new TypeSource(
                        objectType,
                        objectType.instructionIndex()
                ));

                continue;
            }

            /*
             * SourceOriginも確認する。
             */
            for (ObjectTypeAnalyzer.SourceOrigin origin
                    : objectType.origins()) {

                if (sourceIndexes.contains(
                        origin.instructionIndex()
                )) {

                    result.add(new TypeSource(
                            objectType,
                            origin.instructionIndex()
                    ));
                }
            }
        }

        return result;
    }

    // =========================================================
    // Public API
    // =========================================================

    public interface BytecodeProvider {

        byte[] getClassBytes(String internalName) throws Exception;
    }

    public record MethodKey(
            String owner,
            String name,
            String descriptor
    ) {

        public String displayName() {

            return owner + "." + name + descriptor;
        }
    }

    /**
     * 呼び出し元から呼び出し先へ渡る型情報。
     *
     * parameterIndex:
     * -1 = Receiver
     *  0以上 = 通常の引数
     */
    public record ParameterFlow(
            MethodKey caller,
            int callInstructionIndex,
            MethodKey callee,
            int parameterIndex,
            String parameterType,
            String sourceDeclaredType,
            Set<String> runtimeCandidates,
            int sourceInstructionIndex
    ) {

        public ParameterFlow {

            runtimeCandidates = Set.copyOf(runtimeCandidates);
        }
    }

    /**
     * 呼び出し先から呼び出し元へ返る型情報。
     */
    public record ReturnFlow(
            MethodKey callee,
            int returnInstructionIndex,
            MethodKey caller,
            int callInstructionIndex,
            String declaredReturnType,
            String sourceDeclaredType,
            Set<String> runtimeCandidates
    ) {

        public ReturnFlow {

            runtimeCandidates = Set.copyOf(runtimeCandidates);
        }
    }

    /**
     * 型情報の生成元。
     */
    public record TypeSource(
            ObjectTypeAnalyzer.ObjectType objectType,
            int sourceInstructionIndex
    ) {
    }

    public record AnalysisFailure(
            String owner,
            String method,
            String message
    ) {
    }

    public record AnalysisResult(
            List<ParameterFlow> parameterFlows,
            List<ReturnFlow> returnFlows,
            List<AnalysisFailure> failures
    ) {

        public AnalysisResult {

            parameterFlows = List.copyOf(parameterFlows);

            returnFlows = List.copyOf(returnFlows);

            failures = List.copyOf(failures);
        }

        public int getParameterFlowCount() {

            return parameterFlows.size();
        }

        public int getReturnFlowCount() {

            return returnFlows.size();
        }

        public boolean hasFailures() {

            return !failures.isEmpty();
        }
    }
}