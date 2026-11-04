package com.tyami.forlaism.aaitoka.mkr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.tools.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import java.util.*;

/**
 * AIが即興で生成したJavaソースコードをメモリ上で即座にコンパイルし、
 * クラスとしてロードして {@link MkrDynamicAnnihilator} のインスタンスを生成するインメモリコンパイラ。
 */
public final class MkrInMemoryCompiler {

    private static final Logger LOGGER = LoggerFactory.getLogger(MkrInMemoryCompiler.class);

    private MkrInMemoryCompiler() {
    }

    /**
     * ソースコードをコンパイルして {@link MkrDynamicAnnihilator} を生成する。
     *
     * @param fullClassName 完全修飾クラス名（例: "com.tyami.forlaism.aaitoka.mkr.generated.DynamicMkrExecution"）
     * @param sourceCode    Javaソースコード文字列
     * @return ロード・インスタンス化された即死ロジック
     * @throws Exception コンパイルやロードに失敗した場合
     */
    public static MkrDynamicAnnihilator compile(String fullClassName, String sourceCode) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new UnsupportedOperationException(
                    "System JavaCompiler not found. Please ensure you are running with a JDK (not a JRE)."
            );
        }

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StandardJavaFileManager stdFileManager = compiler.getStandardFileManager(diagnostics, null, null);

        Map<String, ByteArrayOutputStream> classBytesMap = new HashMap<>();

        JavaFileManager inMemoryFileManager = new ForwardingJavaFileManager<JavaFileManager>(stdFileManager) {
            @Override
            public JavaFileObject getJavaFileForOutput(
                    Location location,
                    String className,
                    JavaFileObject.Kind kind,
                    FileObject sibling
            ) {
                return new SimpleJavaFileObject(
                        URI.create("bytes:///" + className.replace('.', '/') + kind.extension),
                        kind
                ) {
                    @Override
                    public OutputStream openOutputStream() {
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        classBytesMap.put(className, baos);
                        return baos;
                    }
                };
            }
        };

        JavaFileObject sourceFile = new SimpleJavaFileObject(
                URI.create("string:///" + fullClassName.replace('.', '/') + JavaFileObject.Kind.SOURCE.extension),
                JavaFileObject.Kind.SOURCE
        ) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return sourceCode;
            }
        };

        List<String> options = new ArrayList<>();
        options.add("-proc:none"); // アノテーションプロセッサを無効化して高速化

        JavaCompiler.CompilationTask task = compiler.getTask(
                null,
                inMemoryFileManager,
                diagnostics,
                options,
                null,
                List.of(sourceFile)
        );

        boolean success = task.call();
        if (!success) {
            StringBuilder errorMsg = new StringBuilder("Dynamic compilation failed:\n");
            for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
                errorMsg.append("  Line ").append(d.getLineNumber())
                        .append(": ").append(d.getMessage(Locale.ROOT)).append("\n");
            }
            errorMsg.append("\nSource Code:\n").append(sourceCode);
            LOGGER.error(errorMsg.toString());
            throw new RuntimeException(errorMsg.toString());
        }

        // 独自クラスローダーでロード
        ClassLoader parentClassLoader = MkrInMemoryCompiler.class.getClassLoader();
        ClassLoader memoryClassLoader = new ClassLoader(parentClassLoader) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                ByteArrayOutputStream baos = classBytesMap.get(name);
                if (baos != null) {
                    byte[] bytes = baos.toByteArray();
                    return defineClass(name, bytes, 0, bytes.length);
                }
                return super.findClass(name);
            }
        };

        Class<?> loadedClass = memoryClassLoader.loadClass(fullClassName);
        Object instance = loadedClass.getDeclaredConstructor().newInstance();

        if (instance instanceof MkrDynamicAnnihilator annihilator) {
            return annihilator;
        } else {
            throw new ClassCastException("Compiled class does not implement MkrDynamicAnnihilator: " + loadedClass.getName());
        }
    }
}
