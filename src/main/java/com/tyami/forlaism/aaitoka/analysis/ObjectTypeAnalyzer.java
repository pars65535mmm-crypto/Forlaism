package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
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
 * Object Type Analyzer.
 *
 * オブジェクトの生成元、宣言型、キャスト先、
 * 実行時型候補を解析する。
 *
 * 注意:
 * 静的解析による型候補であり、
 * 実行時のオブジェクト型を完全に保証するものではない。
 */
public class ObjectTypeAnalyzer {

    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;

    private final Set<String> indexedClasses;

    private final ConcurrentHashMap<String, ClassNode> classCache =
            new ConcurrentHashMap<>();

    public ObjectTypeAnalyzer(
            BytecodeProvider bytecodeProvider,
            Collection<String> classNames
    ) {
        this.bytecodeProvider = bytecodeProvider;

        Set<String> names = new LinkedHashSet<>();

        for (String name : classNames) {
            if (name != null && !name.isBlank()) {
                names.add(name);
            }
        }

        this.indexedClasses = Set.copyOf(names);
    }

    /**
     * クラス名から解析する。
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

        List<ObjectType> types = new ArrayList<>();

        List<AnalysisFailure> failures = new ArrayList<>();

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
                            classNode,
                            method,
                            types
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
                types,
                failures
        );
    }

    // =========================================================
    // Method Analysis
    // =========================================================

    private void analyzeMethod(
            ClassNode classNode,
            MethodNode method,
            List<ObjectType> results
    ) throws AnalyzerException {

        Analyzer<SourceValue> analyzer =
                new Analyzer<>(new SourceInterpreter());

        Frame<SourceValue>[] frames =
                analyzer.analyze(classNode.name, method);

        AbstractInsnNode[] instructions =
                method.instructions.toArray();

        for (int i = 0; i < instructions.length; i++) {

            AbstractInsnNode instruction = instructions[i];

            Frame<SourceValue> frame = frames[i];

            if (frame == null) {
                continue;
            }

            int opcode = instruction.getOpcode();

            TypeInfo info = null;

            SourceValue source = null;

            // -------------------------------------------------
            // NEW
            // -------------------------------------------------

            if (instruction instanceof TypeInsnNode typeInsn
                    && opcode == Opcodes.NEW) {

                info = createTypeInfo(
                        typeInsn.desc,
                        TypeOrigin.ALLOCATION,
                        i
                );
            }

            // -------------------------------------------------
            // ANEWARRAY
            // -------------------------------------------------

            else if (instruction instanceof TypeInsnNode typeInsn
                    && opcode == Opcodes.ANEWARRAY) {

                String descriptor = typeInsn.desc.startsWith("[")
                        ? "[" + typeInsn.desc
                        : "[L" + typeInsn.desc + ";";

                info = createTypeInfo(
                        descriptor,
                        TypeOrigin.ARRAY_ALLOCATION,
                        i
                );
            }

            // -------------------------------------------------
            // NEWARRAY
            // -------------------------------------------------

            else if (opcode == Opcodes.NEWARRAY) {

                info = createTypeInfo(
                        getPrimitiveArrayDescriptor(instruction),
                        TypeOrigin.ARRAY_ALLOCATION,
                        i
                );
            }

            // -------------------------------------------------
            // MULTIANEWARRAY
            // -------------------------------------------------

            else if (instruction instanceof MultiANewArrayInsnNode array) {

                info = createTypeInfo(
                        array.desc,
                        TypeOrigin.ARRAY_ALLOCATION,
                        i
                );
            }

            // -------------------------------------------------
            // CHECKCAST
            // -------------------------------------------------

            else if (instruction instanceof TypeInsnNode typeInsn
                    && opcode == Opcodes.CHECKCAST) {

                if (frame.getStackSize() > 0) {

                    source = frame.getStack(
                            frame.getStackSize() - 1
                    );
                }

                String descriptor = typeInsn.desc.startsWith("[")
                        ? typeInsn.desc
                        : "L" + typeInsn.desc + ";";

                info = createTypeInfo(
                        descriptor,
                        TypeOrigin.CAST,
                        i
                );
            }

            // -------------------------------------------------
            // GETFIELD / GETSTATIC
            // -------------------------------------------------

            else if (instruction instanceof FieldInsnNode field
                    && (opcode == Opcodes.GETFIELD
                    || opcode == Opcodes.GETSTATIC)) {

                info = createTypeInfo(
                        field.desc,
                        TypeOrigin.FIELD,
                        i
                );
            }

            // -------------------------------------------------
            // Method Return
            // -------------------------------------------------

            else if (instruction instanceof MethodInsnNode call) {

                Type returnType =
                        Type.getReturnType(call.desc);

                if (isReferenceType(returnType)) {

                    info = createTypeInfo(
                            returnType.getDescriptor(),
                            TypeOrigin.METHOD_RETURN,
                            i
                    );
                }
            }

            // -------------------------------------------------
            // InvokeDynamic Return
            // -------------------------------------------------

            else if (instruction instanceof InvokeDynamicInsnNode call) {

                Type returnType =
                        Type.getReturnType(call.desc);

                if (isReferenceType(returnType)) {

                    info = createTypeInfo(
                            returnType.getDescriptor(),
                            TypeOrigin.METHOD_RETURN,
                            i
                    );
                }
            }

            // -------------------------------------------------
            // LDC Class
            // -------------------------------------------------

            else if (instruction instanceof LdcInsnNode ldc
                    && ldc.cst instanceof Type type) {

                if (type.getSort() == Type.OBJECT
                        || type.getSort() == Type.ARRAY) {

                    info = createTypeInfo(
                            type.getDescriptor(),
                            TypeOrigin.CLASS_LITERAL,
                            i
                    );
                }
            }

            // -------------------------------------------------
            // ALOAD
            // -------------------------------------------------

            else if (instruction instanceof VarInsnNode varInsn
                    && opcode == Opcodes.ALOAD) {

                String descriptor = getLocalDescriptor(
                        method,
                        varInsn.var
                );

                if (descriptor != null) {

                    info = createTypeInfo(
                            descriptor,
                            TypeOrigin.LOCAL_VARIABLE,
                            i
                    );
                }
            }

            if (info == null) {
                continue;
            }

            List<SourceOrigin> origins = new ArrayList<>();

            if (source != null) {

                origins.addAll(
                        collectOrigins(
                                source,
                                method,
                                instructions
                        )
                );

            } else {

                origins.add(new SourceOrigin(
                        i,
                        opcode,
                        describeInstruction(instruction)
                ));
            }

            List<String> runtimeCandidates =
                    findRuntimeCandidates(info.internalName());

            results.add(new ObjectType(
                    classNode.name,
                    method.name,
                    method.desc,
                    i,
                    info,
                    origins,
                    runtimeCandidates
            ));
        }
    }

    // =========================================================
    // Type Information
    // =========================================================

    private TypeInfo createTypeInfo(
            String descriptor,
            TypeOrigin origin,
            int instructionIndex
    ) {

        Type type;

        try {
            type = descriptor.startsWith("[")
                    || descriptor.startsWith("L")
                    ? Type.getType(descriptor)
                    : Type.getObjectType(descriptor);

        } catch (IllegalArgumentException e) {

            return new TypeInfo(
                    descriptor,
                    null,
                    TypeCategory.UNKNOWN,
                    origin,
                    instructionIndex
            );
        }

        TypeCategory category;

        String internalName = null;

        switch (type.getSort()) {

            case Type.OBJECT -> {

                internalName = type.getInternalName();

                category = TypeCategory.CLASS;
            }

            case Type.ARRAY -> {

                category = TypeCategory.ARRAY;
            }

            default -> {

                category = TypeCategory.PRIMITIVE;
            }
        }

        return new TypeInfo(
                descriptor,
                internalName,
                category,
                origin,
                instructionIndex
        );
    }

    private boolean isReferenceType(Type type) {

        return type.getSort() == Type.OBJECT
                || type.getSort() == Type.ARRAY;
    }

    // =========================================================
    // Local Variable Type
    // =========================================================

    private String getLocalDescriptor(
            MethodNode method,
            int slot
    ) {

        if (method.localVariables == null) {
            return null;
        }

        for (var local : method.localVariables) {

            if (local.index == slot
                    && local.desc != null) {

                try {

                    Type type = Type.getType(local.desc);

                    if (isReferenceType(type)) {
                        return local.desc;
                    }

                } catch (IllegalArgumentException ignored) {
                    // 不正なdescriptorは無視する。
                }
            }
        }

        return null;
    }

    // =========================================================
    // Array Type
    // =========================================================

    private String getPrimitiveArrayDescriptor(
            AbstractInsnNode instruction
    ) {

        if (!(instruction instanceof org.objectweb.asm.tree.IntInsnNode array)) {
            return "[?";
        }

        return switch (array.operand) {

            case Opcodes.T_BOOLEAN -> "[Z";

            case Opcodes.T_CHAR -> "[C";

            case Opcodes.T_FLOAT -> "[F";

            case Opcodes.T_DOUBLE -> "[D";

            case Opcodes.T_BYTE -> "[B";

            case Opcodes.T_SHORT -> "[S";

            case Opcodes.T_INT -> "[I";

            case Opcodes.T_LONG -> "[J";

            default -> "[?";
        };
    }

    // =========================================================
    // Source Tracking
    // =========================================================

    private List<SourceOrigin> collectOrigins(
            SourceValue value,
            MethodNode method,
            AbstractInsnNode[] instructions
    ) {

        if (value == null || value.insns == null) {
            return List.of();
        }

        List<SourceOrigin> results = new ArrayList<>();

        for (AbstractInsnNode source : value.insns) {

            int index = method.instructions.indexOf(source);

            if (index < 0) {
                continue;
            }

            results.add(new SourceOrigin(
                    index,
                    source.getOpcode(),
                    describeInstruction(source)
            ));
        }

        return results.stream()
                .distinct()
                .sorted(Comparator.comparingInt(
                        SourceOrigin::instructionIndex
                ))
                .toList();
    }

    // =========================================================
    // Runtime Type Candidates
    // =========================================================

    private List<String> findRuntimeCandidates(
            String targetName
    ) {

        if (targetName == null) {
            return List.of();
        }

        List<String> results = new ArrayList<>();

        for (String candidateName : indexedClasses) {

            try {

                ClassNode candidate = loadClass(candidateName);

                if (candidate == null) {
                    continue;
                }

                if ((candidate.access & (
                        Opcodes.ACC_INTERFACE
                                | Opcodes.ACC_ABSTRACT
                )) != 0) {
                    continue;
                }

                if (isAssignableTo(candidateName, targetName)) {

                    results.add(candidateName);
                }

            } catch (Exception ignored) {
                /*
                 * 読み込みに失敗した候補は除外する。
                 * 失敗の詳細は別途解析結果で扱う。
                 */
            }
        }

        return results.stream()
                .distinct()
                .sorted()
                .toList();
    }

    // =========================================================
    // Class Hierarchy
    // =========================================================

    public boolean isAssignableTo(
            String sourceName,
            String targetName
    ) throws Exception {

        return isAssignableTo(
                sourceName,
                targetName,
                new HashSet<>()
        );
    }

    private boolean isAssignableTo(
            String sourceName,
            String targetName,
            Set<String> visited
    ) throws Exception {

        if (sourceName.equals(targetName)) {
            return true;
        }

        if (!visited.add(sourceName)) {
            return false;
        }

        ClassNode source = loadClass(sourceName);

        if (source == null) {
            return false;
        }

        if (source.superName != null
                && isAssignableTo(
                        source.superName,
                        targetName,
                        visited
                )) {

            return true;
        }

        for (String interfaceName : source.interfaces) {

            if (isAssignableTo(
                    interfaceName,
                    targetName,
                    visited
            )) {

                return true;
            }
        }

        return false;
    }

    // =========================================================
    // Class Loading
    // =========================================================

    private ClassNode loadClass(
            String internalName
    ) throws Exception {

        if (internalName == null) {
            return null;
        }

        ClassNode cached = classCache.get(internalName);

        if (cached != null) {
            return cached;
        }

        byte[] bytes =
                bytecodeProvider.getClassBytes(internalName);

        if (bytes == null) {
            return null;
        }

        ClassNode node = new ClassNode();

        new ClassReader(bytes).accept(
                node,
                ClassReader.SKIP_CODE
                        | ClassReader.SKIP_DEBUG
                        | ClassReader.SKIP_FRAMES
        );

        ClassNode previous =
                classCache.putIfAbsent(internalName, node);

        return previous != null ? previous : node;
    }

    // =========================================================
    // Instruction Description
    // =========================================================

    private String describeInstruction(
            AbstractInsnNode instruction
    ) {

        if (instruction instanceof TypeInsnNode type) {

            return "TYPE "
                    + instruction.getOpcode()
                    + " "
                    + type.desc;
        }

        if (instruction instanceof FieldInsnNode field) {

            return "FIELD "
                    + field.owner
                    + "#"
                    + field.name
                    + ":"
                    + field.desc;
        }

        if (instruction instanceof MethodInsnNode method) {

            return "METHOD "
                    + method.owner
                    + "#"
                    + method.name
                    + method.desc;
        }

        if (instruction instanceof VarInsnNode var) {

            return "VAR "
                    + instruction.getOpcode()
                    + " local="
                    + var.var;
        }

        return "OPCODE " + instruction.getOpcode();
    }

    public void clearCache() {
        classCache.clear();
    }

    // =========================================================
    // Result Types
    // =========================================================

    public enum TypeCategory {

        CLASS,

        ARRAY,

        PRIMITIVE,

        UNKNOWN
    }

    public enum TypeOrigin {

        ALLOCATION,

        ARRAY_ALLOCATION,

        CAST,

        FIELD,

        METHOD_RETURN,

        CLASS_LITERAL,

        LOCAL_VARIABLE
    }

    public record TypeInfo(
            String descriptor,
            String internalName,
            TypeCategory category,
            TypeOrigin origin,
            int instructionIndex
    ) {
    }

    public record SourceOrigin(
            int instructionIndex,
            int opcode,
            String description
    ) {
    }

    public record ObjectType(
            String callerOwner,
            String methodName,
            String methodDescriptor,
            int instructionIndex,
            TypeInfo typeInfo,
            List<SourceOrigin> origins,
            List<String> runtimeCandidates
    ) {

        public ObjectType {
            origins = List.copyOf(origins);
            runtimeCandidates = List.copyOf(runtimeCandidates);
        }

        public boolean isAllocation() {

            return typeInfo.origin() == TypeOrigin.ALLOCATION;
        }

        public boolean isCast() {

            return typeInfo.origin() == TypeOrigin.CAST;
        }

        public boolean hasRuntimeCandidates() {

            return !runtimeCandidates.isEmpty();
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
            List<ObjectType> types,
            List<AnalysisFailure> failures
    ) {

        public AnalysisResult {
            types = List.copyOf(types);
            failures = List.copyOf(failures);
        }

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

        public List<ObjectType> getAllocations() {

            return types.stream()
                    .filter(ObjectType::isAllocation)
                    .toList();
        }

        public List<ObjectType> getCasts() {

            return types.stream()
                    .filter(ObjectType::isCast)
                    .toList();
        }

        public List<ObjectType> getByDeclaredType(
                String descriptor
        ) {

            return types.stream()
                    .filter(type ->
                            type.typeInfo().descriptor().equals(descriptor)
                    )
                    .toList();
        }

        public List<ObjectType> getByClass(
                String internalName
        ) {

            return types.stream()
                    .filter(type ->
                            internalName.equals(
                                    type.typeInfo().internalName()
                            )
                    )
                    .toList();
        }

        public int getTypeCount() {
            return types.size();
        }

        public int getFailureCount() {
            return failures.size();
        }
    }
}