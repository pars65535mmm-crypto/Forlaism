package com.tyami.forlaism.aaitoka.analyzer;

import com.tyami.forlaism.aaitoka.graph.CallGraph;
import com.tyami.forlaism.aaitoka.graph.MethodNode;
import com.tyami.forlaism.aaitoka.graph.MethodReference;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ClassAnalyzer {

    private final CallGraph graph;

    public ClassAnalyzer(CallGraph graph) {
        this.graph = Objects.requireNonNull(graph);
    }

    /**
     * クラスファイルを解析する。
     */
    public AnalysisResult analyze(InputStream input) throws IOException {
        Objects.requireNonNull(input);

        ClassReader reader = new ClassReader(input);

        return analyze(reader);
    }

    /**
     * byte配列からクラスを解析する。
     */
    public AnalysisResult analyze(byte[] classBytes) {
        Objects.requireNonNull(classBytes);

        ClassReader reader = new ClassReader(classBytes);

        return analyze(reader);
    }

    /**
     * ASM ClassReaderを解析する。
     */
    private AnalysisResult analyze(ClassReader reader) {

        List<MethodNode> methods = new ArrayList<>();
        List<MethodReference> references = new ArrayList<>();
        List<DynamicCall> dynamicCalls = new ArrayList<>();

        reader.accept(new ClassVisitor(Opcodes.ASM9) {

            private String className;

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
                        className,
                        name,
                        descriptor
                );

                methods.add(caller);
                graph.addNode(caller);

                return new MethodVisitor(Opcodes.ASM9) {

                    /**
                     * 通常のメソッド呼び出し。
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

                        references.add(reference);
                        graph.addReference(reference);
                    }

                    /**
                     * invokedynamic命令。
                     *
                     * ラムダ式や動的呼び出しなどで使用される。
                     */
                    @Override
                    public void visitInvokeDynamicInsn(
                            String name,
                            String descriptor,
                            Handle bootstrapMethodHandle,
                            Object... bootstrapMethodArguments
                    ) {

                        dynamicCalls.add(new DynamicCall(
                                caller,
                                name,
                                descriptor,
                                bootstrapMethodHandle
                        ));

                        // Bootstrap引数内のHandleも調べる。
                        for (Object argument : bootstrapMethodArguments) {

                            if (argument instanceof Handle handle) {
                                addHandleReference(
                                        caller,
                                        handle,
                                        references
                                );
                            }
                        }

                        // Bootstrap Method自体も記録する。
                        addHandleReference(
                                caller,
                                bootstrapMethodHandle,
                                references
                        );
                    }
                };
            }

        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

        return new AnalysisResult(
                reader.getClassName(),
                methods,
                references,
                dynamicCalls
        );
    }

    /**
     * Handleからメソッド参照を作成する。
     */
    private void addHandleReference(
            MethodNode caller,
            Handle handle,
            List<MethodReference> references
    ) {

        if (handle == null) {
            return;
        }

        // フィールドHandleは対象外。
        if (handle.getTag() < Opcodes.H_INVOKEVIRTUAL
                || handle.getTag() > Opcodes.H_INVOKEINTERFACE) {
            return;
        }

        MethodNode callee = new MethodNode(
                handle.getOwner(),
                handle.getName(),
                handle.getDesc()
        );

        MethodReference reference = new MethodReference(
                caller,
                callee,
                handle.getTag(),
                handle.isInterface()
        );

        references.add(reference);
        graph.addReference(reference);
    }

    /**
     * invokedynamicの解析情報。
     */
    public record DynamicCall(
            MethodNode caller,
            String name,
            String descriptor,
            Handle bootstrapMethod
    ) {
    }

    /**
     * クラス解析結果。
     */
    public record AnalysisResult(
            String className,
            List<MethodNode> methods,
            List<MethodReference> references,
            List<DynamicCall> dynamicCalls
    ) {

        public AnalysisResult {
            methods = List.copyOf(methods);
            references = List.copyOf(references);
            dynamicCalls = List.copyOf(dynamicCalls);
        }

        public int getMethodCount() {
            return methods.size();
        }

        public int getReferenceCount() {
            return references.size();
        }

        public int getDynamicCallCount() {
            return dynamicCalls.size();
        }
    }
}