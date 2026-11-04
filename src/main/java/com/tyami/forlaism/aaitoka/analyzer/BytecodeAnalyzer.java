package com.tyami.forlaism.aaitoka.analyzer;

import com.tyami.forlaism.aaitoka.graph.CallGraph;
import com.tyami.forlaism.aaitoka.graph.MethodNode;
import com.tyami.forlaism.aaitoka.graph.MethodReference;

import org.objectweb.asm.*;

import java.util.*;

public class BytecodeAnalyzer {

    private final CallGraph graph;

    public BytecodeAnalyzer(CallGraph graph) {
        this.graph = Objects.requireNonNull(graph);
    }

    /**
     * バイトコード解析。
     */
    public AnalysisResult analyze(byte[] bytecode) {

        Objects.requireNonNull(bytecode);

        AnalysisData data = new AnalysisData();

        ClassReader reader = new ClassReader(bytecode);

        reader.accept(new ClassVisitor(Opcodes.ASM9) {

            @Override
            public void visit(
                    int version,
                    int access,
                    String name,
                    String signature,
                    String superName,
                    String[] interfaces
            ) {

                data.className = name;
                data.access = access;
                data.superName = superName;

                if (superName != null) {
                    data.addClassReference(
                            superName,
                            ReferenceType.INHERITANCE
                    );
                }

                if (interfaces != null) {
                    for (String interfaceName : interfaces) {
                        data.addClassReference(
                                interfaceName,
                                ReferenceType.INTERFACE
                        );
                    }
                }

                if (signature != null) {
                    data.addSignatureReferences(signature);
                }
            }

            @Override
            public FieldVisitor visitField(
                    int access,
                    String name,
                    String descriptor,
                    String signature,
                    Object value
            ) {

                data.fields.add(
                        new FieldInfo(access, name, descriptor)
                );

                data.addDescriptorReferences(
                        descriptor,
                        ReferenceType.FIELD_TYPE
                );

                if (signature != null) {
                    data.addSignatureReferences(signature);
                }

                return null;
            }

            @Override
            public MethodVisitor visitMethod(
                    int access,
                    String name,
                    String descriptor,
                    String signature,
                    String[] exceptions
            ) {

                MethodNode caller = new MethodNode(
                        data.className,
                        name,
                        descriptor
                );

                data.methods.add(caller);
                graph.addNode(caller);

                data.addDescriptorReferences(
                        descriptor,
                        ReferenceType.METHOD_TYPE
                );

                if (signature != null) {
                    data.addSignatureReferences(signature);
                }

                if (exceptions != null) {
                    for (String exception : exceptions) {
                        data.addClassReference(
                                exception,
                                ReferenceType.EXCEPTION
                        );
                    }
                }

                return new MethodVisitor(Opcodes.ASM9) {

                    /**
                     * メソッド呼び出し。
                     */
                    @Override
                    public void visitMethodInsn(
                            int opcode,
                            String owner,
                            String methodName,
                            String methodDescriptor,
                            boolean isInterface
                    ) {

                        MethodNode callee = new MethodNode(
                                owner,
                                methodName,
                                methodDescriptor
                        );

                        MethodReference reference =
                                new MethodReference(
                                        caller,
                                        callee,
                                        opcode,
                                        isInterface
                                );

                        data.methodReferences.add(reference);
                        graph.addReference(reference);

                        data.addClassReference(
                                owner,
                                ReferenceType.METHOD_OWNER
                        );

                        data.addDescriptorReferences(
                                methodDescriptor,
                                ReferenceType.METHOD_TYPE
                        );
                    }

                    /**
                     * フィールドアクセス。
                     */
                    @Override
                    public void visitFieldInsn(
                            int opcode,
                            String owner,
                            String fieldName,
                            String descriptor
                    ) {

                        data.fieldAccesses.add(
                                new FieldAccess(
                                        caller,
                                        owner,
                                        fieldName,
                                        descriptor,
                                        opcode
                                )
                        );

                        data.addClassReference(
                                owner,
                                ReferenceType.FIELD_OWNER
                        );

                        data.addDescriptorReferences(
                                descriptor,
                                ReferenceType.FIELD_TYPE
                        );
                    }

                    /**
                     * NEW / CHECKCAST / INSTANCEOFなど。
                     */
                    @Override
                    public void visitTypeInsn(
                            int opcode,
                            String type
                    ) {

                        ReferenceType referenceType;

                        switch (opcode) {

                            case Opcodes.NEW ->
                                    referenceType = ReferenceType.ALLOCATION;

                            case Opcodes.ANEWARRAY ->
                                    referenceType = ReferenceType.ARRAY;

                            case Opcodes.CHECKCAST ->
                                    referenceType = ReferenceType.CAST;

                            case Opcodes.INSTANCEOF ->
                                    referenceType = ReferenceType.INSTANCEOF;

                            default ->
                                    referenceType = ReferenceType.OTHER;
                        }

                        data.addClassReference(
                                type,
                                referenceType
                        );
                    }

                    /**
                     * MULTIANEWARRAY。
                     */
                    @Override
                    public void visitMultiANewArrayInsn(
                            String descriptor,
                            int dimensions
                    ) {

                        data.addDescriptorReferences(
                                descriptor,
                                ReferenceType.ARRAY
                        );
                    }

                    /**
                     * INVOKEDYNAMIC。
                     */
                    @Override
                    public void visitInvokeDynamicInsn(
                            String name,
                            String descriptor,
                            Handle bootstrapMethodHandle,
                            Object... bootstrapMethodArguments
                    ) {

                        data.addDescriptorReferences(
                                descriptor,
                                ReferenceType.DYNAMIC_CALL
                        );

                        data.addHandle(
                                bootstrapMethodHandle
                        );

                        for (Object argument : bootstrapMethodArguments) {
                            data.addConstantReference(argument);
                        }
                    }

                    /**
                     * LDC命令。
                     */
                    @Override
                    public void visitLdcInsn(Object value) {
                        data.addConstantReference(value);
                    }

                    /**
                     * 例外処理ブロック。
                     */
                    @Override
                    public void visitTryCatchBlock(
                            Label start,
                            Label end,
                            Label handler,
                            String type
                    ) {

                        if (type != null) {
                            data.addClassReference(
                                    type,
                                    ReferenceType.EXCEPTION
                            );
                        }
                    }
                };
            }

        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

        return data.toResult();
    }

    /**
     * Handleを解析する。
     */
    private static void addHandle(
            AnalysisData data,
            Handle handle
    ) {

        if (handle == null) {
            return;
        }

        int tag = handle.getTag();

        if (tag >= Opcodes.H_GETFIELD
                && tag <= Opcodes.H_PUTSTATIC) {

            data.addClassReference(
                    handle.getOwner(),
                    ReferenceType.FIELD_OWNER
            );

            data.addDescriptorReferences(
                    handle.getDesc(),
                    ReferenceType.FIELD_TYPE
            );

        } else {

            MethodNode caller = data.currentMethod;

            // currentMethodは設定されていないため、
            // Handleの情報だけをクラス参照として保存する。
            data.addClassReference(
                    handle.getOwner(),
                    ReferenceType.METHOD_OWNER
            );

            data.addDescriptorReferences(
                    handle.getDesc(),
                    ReferenceType.METHOD_TYPE
            );
        }
    }

    /**
     * 定数プールなどに存在する参照を解析する。
     */
    private static void addConstantReference(
            AnalysisData data,
            Object value
    ) {

        if (value instanceof Type type) {

            data.addTypeReference(
                    type,
                    ReferenceType.CLASS_LITERAL
            );

        } else if (value instanceof Handle handle) {

            addHandle(data, handle);

        } else if (value instanceof ConstantDynamic dynamic) {

            data.addDescriptorReferences(
                    dynamic.getDescriptor(),
                    ReferenceType.DYNAMIC_CALL
            );

            addHandle(
                    data,
                    dynamic.getBootstrapMethod()
            );

            for (int i = 0;
                 i < dynamic.getBootstrapMethodArgumentCount();
                 i++) {

                addConstantReference(
                        data,
                        dynamic.getBootstrapMethodArgument(i)
                );
            }
        }
    }

    /**
     * ASM Typeからクラス参照を取得する。
     */
    private static void addType(
            AnalysisData data,
            Type type,
            ReferenceType referenceType
    ) {

        switch (type.getSort()) {

            case Type.OBJECT ->
                    data.addClassReference(
                            type.getInternalName(),
                            referenceType
                    );

            case Type.ARRAY ->
                    addType(
                            data,
                            type.getElementType(),
                            referenceType
                    );

            case Type.METHOD -> {

                for (Type argument : type.getArgumentTypes()) {
                    addType(data, argument, referenceType);
                }

                addType(
                        data,
                        type.getReturnType(),
                        referenceType
                );
            }

            default -> {
                // プリミティブ型は対象外。
            }
        }
    }

    /**
     * クラス参照の種類。
     */
    public enum ReferenceType {

        INHERITANCE,
        INTERFACE,
        FIELD_TYPE,
        FIELD_OWNER,
        METHOD_TYPE,
        METHOD_OWNER,
        ALLOCATION,
        ARRAY,
        CAST,
        INSTANCEOF,
        EXCEPTION,
        CLASS_LITERAL,
        DYNAMIC_CALL,
        OTHER
    }

    /**
     * フィールド情報。
     */
    public record FieldInfo(
            int access,
            String name,
            String descriptor
    ) {}

    /**
     * フィールドアクセス情報。
     */
    public record FieldAccess(
            MethodNode caller,
            String owner,
            String name,
            String descriptor,
            int opcode
    ) {}

    /**
     * クラス参照情報。
     */
    public record ClassReference(
            String owner,
            ReferenceType type
    ) {}

    /**
     * 解析結果。
     */
    public record AnalysisResult(
            String className,
            int access,
            String superName,
            List<FieldInfo> fields,
            List<MethodNode> methods,
            List<MethodReference> methodReferences,
            List<FieldAccess> fieldAccesses,
            Set<ClassReference> classReferences
    ) {

        public AnalysisResult {
            fields = List.copyOf(fields);
            methods = List.copyOf(methods);
            methodReferences = List.copyOf(methodReferences);
            fieldAccesses = List.copyOf(fieldAccesses);
            classReferences = Set.copyOf(classReferences);
        }

        public int getMethodCount() {
            return methods.size();
        }

        public int getFieldCount() {
            return fields.size();
        }

        public int getMethodReferenceCount() {
            return methodReferences.size();
        }

        public int getFieldAccessCount() {
            return fieldAccesses.size();
        }

        public int getClassReferenceCount() {
            return classReferences.size();
        }
    }

    /**
     * 解析中のデータ管理。
     */
    private static class AnalysisData {

        private String className;
        private int access;
        private String superName;

        private MethodNode currentMethod;

        private final List<FieldInfo> fields =
                new ArrayList<>();

        private final List<MethodNode> methods =
                new ArrayList<>();

        private final List<MethodReference> methodReferences =
                new ArrayList<>();

        private final List<FieldAccess> fieldAccesses =
                new ArrayList<>();

        private final Set<ClassReference> classReferences =
                new LinkedHashSet<>();

        private void addClassReference(
                String owner,
                ReferenceType type
        ) {

            if (owner == null || owner.isBlank()) {
                return;
            }

            classReferences.add(
                    new ClassReference(owner, type)
            );
        }

        private void addDescriptorReferences(
                String descriptor,
                ReferenceType type
        ) {

            if (descriptor == null) {
                return;
            }

            Type parsed = Type.getType(descriptor);

            addType(
                    this,
                    parsed,
                    type
            );
        }

        private void addSignatureReferences(String signature) {

            if (signature == null) {
                return;
            }

            // Generic Signature専用の解析は
            // 現段階では未実装。
            // SignatureReaderによる解析を後続で追加する。
        }

        private void addTypeReference(
                Type type,
                ReferenceType referenceType
        ) {

            addType(
                    this,
                    type,
                    referenceType
            );
        }

        private void addHandle(Handle handle) {
            BytecodeAnalyzer.addHandle(this, handle);
        }

        private void addConstantReference(Object value) {
            BytecodeAnalyzer.addConstantReference(this, value);
        }

        private AnalysisResult toResult() {

            return new AnalysisResult(
                    className,
                    access,
                    superName,
                    fields,
                    methods,
                    methodReferences,
                    fieldAccesses,
                    classReferences
            );
        }
    }
}