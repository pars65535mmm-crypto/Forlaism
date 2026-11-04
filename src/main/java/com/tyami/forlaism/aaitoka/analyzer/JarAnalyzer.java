package com.tyami.forlaism.aaitoka.analyzer;

import com.tyami.forlaism.aaitoka.graph.CallGraph;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class JarAnalyzer {

    private final CallGraph graph;
    private final ClassAnalyzer classAnalyzer;

    public JarAnalyzer(CallGraph graph) {
        this.graph = Objects.requireNonNull(graph);
        this.classAnalyzer = new ClassAnalyzer(graph);
    }

    /**
     * JARファイルを解析する。
     */
    public JarAnalysisResult analyze(Path jarPath) throws IOException {

        Objects.requireNonNull(jarPath);

        if (!java.nio.file.Files.isRegularFile(jarPath)) {
            throw new IOException(
                    "JAR file does not exist: " + jarPath
            );
        }

        int totalClasses = 0;
        int successfulClasses = 0;
        int failedClasses = 0;

        List<ClassAnalyzer.AnalysisResult> results =
                new ArrayList<>();

        List<ClassAnalysisFailure> failures =
                new ArrayList<>();

        try (JarFile jar = new JarFile(jarPath.toFile())) {

            Enumeration<JarEntry> entries = jar.entries();

            while (entries.hasMoreElements()) {

                JarEntry entry = entries.nextElement();

                if (entry.isDirectory()) {
                    continue;
                }

                String name = entry.getName();

                if (!isClassFile(name)) {
                    continue;
                }

                totalClasses++;

                try (InputStream input =
                             jar.getInputStream(entry)) {

                    ClassAnalyzer.AnalysisResult result =
                            classAnalyzer.analyze(input);

                    results.add(result);
                    successfulClasses++;

                } catch (Exception exception) {

                    failedClasses++;

                    failures.add(
                            new ClassAnalysisFailure(
                                    name,
                                    exception.getClass().getName(),
                                    exception.getMessage()
                            )
                    );
                }
            }
        }

        return new JarAnalysisResult(
                jarPath,
                totalClasses,
                successfulClasses,
                failedClasses,
                results,
                failures,
                graph.getMethodCount(),
                graph.getReferenceCount()
        );
    }

    /**
     * 解析対象のクラスファイルか判定する。
     */
    private boolean isClassFile(String name) {

        if (!name.endsWith(".class")) {
            return false;
        }

        // マルチリリースJARのバージョン別クラスは
        // 現段階では解析対象外。
        if (name.startsWith("META-INF/versions/")) {
            return false;
        }

        // パッケージ情報などの特殊なクラスは除外。
        if (name.equals("module-info.class")
                || name.endsWith("/module-info.class")
                || name.equals("package-info.class")
                || name.endsWith("/package-info.class")) {
            return false;
        }

        return true;
    }

    /**
     * JAR解析結果。
     */
    public record JarAnalysisResult(
            Path jarPath,
            int totalClasses,
            int successfulClasses,
            int failedClasses,
            List<ClassAnalyzer.AnalysisResult> classResults,
            List<ClassAnalysisFailure> failures,
            int totalMethods,
            int totalReferences
    ) {

        public JarAnalysisResult {
            classResults = List.copyOf(classResults);
            failures = List.copyOf(failures);
        }

        public boolean isSuccessful() {
            return failedClasses == 0;
        }

        public double getSuccessRate() {

            if (totalClasses == 0) {
                return 0.0;
            }

            return (double) successfulClasses
                    / totalClasses * 100.0;
        }
    }

    /**
     * クラス解析失敗情報。
     */
    public record ClassAnalysisFailure(
            String className,
            String exceptionType,
            String message
    ) {
    }
}