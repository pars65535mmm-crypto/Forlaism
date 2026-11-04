package com.tyami.forlaism.aaitoka.analyzer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class LazyClassLoader implements AutoCloseable {

    /**
     * クラスの格納場所。
     */
    private record ClassLocation(
            Path jarPath,
            String entryName
    ) {}

    /**
     * JAR内のクラスインデックス。
     *
     * クラス名 → クラスの格納場所
     */
    private final Map<String, ClassLocation> classIndex =
            new LinkedHashMap<>();

    /**
     * 重複しているクラス。
     */
    private final Map<String, List<ClassLocation>> duplicates =
            new LinkedHashMap<>();

    /**
     * 解析済みクラスのキャッシュ。
     */
    private final Map<String, ClassAnalyzer.AnalysisResult> cache =
            new HashMap<>();

    /**
     * 登録済みJAR。
     */
    private final Set<Path> registeredJars =
            new LinkedHashSet<>();

    private final ClassAnalyzer analyzer;

    private boolean closed = false;

    public LazyClassLoader(ClassAnalyzer analyzer) {
        this.analyzer = Objects.requireNonNull(analyzer);
    }

    /**
     * JARを登録する。
     *
     * この段階ではバイトコードを解析しない。
     * クラス名と格納場所だけをインデックス化する。
     */
    public synchronized int registerJar(Path jarPath)
            throws IOException {

        ensureOpen();

        Objects.requireNonNull(jarPath);

        Path normalized = jarPath
                .toAbsolutePath()
                .normalize();

        if (!Files.isRegularFile(normalized)) {
            throw new IOException(
                    "JAR file not found: " + normalized
            );
        }

        if (registeredJars.contains(normalized)) {
            return 0;
        }

        Map<String, String> discovered =
                new LinkedHashMap<>();

        // まずJAR内のエントリを列挙する。
        // バイトコード自体は読み込まない。
        try (JarFile jar = new JarFile(normalized.toFile())) {

            Enumeration<JarEntry> entries = jar.entries();

            while (entries.hasMoreElements()) {

                JarEntry entry = entries.nextElement();

                if (entry.isDirectory()) {
                    continue;
                }

                String entryName = entry.getName();

                if (!isClassFile(entryName)) {
                    continue;
                }

                String className = entryName.substring(
                        0,
                        entryName.length() - ".class".length()
                );

                discovered.putIfAbsent(
                        className,
                        entryName
                );
            }
        }

        // インデックスへ登録。
        int registered = 0;

        for (Map.Entry<String, String> entry
                : discovered.entrySet()) {

            String className = entry.getKey();

            ClassLocation location = new ClassLocation(
                    normalized,
                    entry.getValue()
            );

            ClassLocation previous = classIndex.putIfAbsent(
                    className,
                    location
            );

            if (previous == null) {
                registered++;
            } else {
                duplicates.computeIfAbsent(
                        className,
                        key -> new ArrayList<>()
                ).add(location);
            }
        }

        registeredJars.add(normalized);

        return registered;
    }

    /**
     * 指定されたクラスを必要になった時点で解析する。
     *
     * 一度解析したクラスはキャッシュから返す。
     */
    public synchronized Optional<ClassAnalyzer.AnalysisResult>
    analyzeClass(String className) throws IOException {

        ensureOpen();

        String normalizedName = normalizeClassName(className);

        // キャッシュ確認。
        ClassAnalyzer.AnalysisResult cached =
                cache.get(normalizedName);

        if (cached != null) {
            return Optional.of(cached);
        }

        // クラスの格納場所を検索。
        ClassLocation location =
                classIndex.get(normalizedName);

        if (location == null) {
            return Optional.empty();
        }

        // 必要になった時点で初めてバイトコードを読む。
        try (JarFile jar = new JarFile(
                location.jarPath().toFile()
        )) {

            JarEntry entry = jar.getJarEntry(
                    location.entryName()
            );

            if (entry == null) {
                throw new IOException(
                        "Class entry disappeared: "
                                + location.entryName()
                );
            }

            try (InputStream input = jar.getInputStream(entry)) {

                ClassAnalyzer.AnalysisResult result =
                        analyzer.analyze(input);

                cache.put(normalizedName, result);

                return Optional.of(result);
            }
        }
    }

    /**
     * 複数クラスを順番に解析する。
     */
    public synchronized Map<String,
            ClassAnalyzer.AnalysisResult> analyzeClasses(
            Collection<String> classNames
    ) throws IOException {

        ensureOpen();

        Map<String, ClassAnalyzer.AnalysisResult> results =
                new LinkedHashMap<>();

        for (String className : classNames) {

            Optional<ClassAnalyzer.AnalysisResult> result =
                    analyzeClass(className);

            result.ifPresent(value ->
                    results.put(normalizeClassName(className), value)
            );
        }

        return Collections.unmodifiableMap(results);
    }

    /**
     * クラスがインデックスに存在するか確認する。
     */
    public synchronized boolean containsClass(String className) {

        ensureOpen();

        return classIndex.containsKey(
                normalizeClassName(className)
        );
    }

    /**
     * クラスが解析済みか確認する。
     */
    public synchronized boolean isAnalyzed(String className) {

        ensureOpen();

        return cache.containsKey(
                normalizeClassName(className)
        );
    }

    /**
     * インデックスに登録されているクラス数。
     */
    public synchronized int getIndexedClassCount() {
        ensureOpen();
        return classIndex.size();
    }

    /**
     * 実際に解析したクラス数。
     */
    public synchronized int getAnalyzedClassCount() {
        ensureOpen();
        return cache.size();
    }

    /**
     * 登録されているJAR数。
     */
    public synchronized int getRegisteredJarCount() {
        ensureOpen();
        return registeredJars.size();
    }

    /**
     * 重複クラスの一覧を取得する。
     */
    public synchronized Map<String, List<Path>>
    getDuplicateClasses() {

        ensureOpen();

        Map<String, List<Path>> result =
                new LinkedHashMap<>();

        duplicates.forEach((name, locations) -> {

            List<Path> paths = new ArrayList<>();

            ClassLocation original = classIndex.get(name);

            if (original != null) {
                paths.add(original.jarPath());
            }

            for (ClassLocation location : locations) {
                paths.add(location.jarPath());
            }

            result.put(
                    name,
                    List.copyOf(paths)
            );
        });

        return Collections.unmodifiableMap(result);
    }

    /**
     * キャッシュを消去する。
     *
     * CallGraphの登録内容は削除しない。
     */
    public synchronized void clearCache() {
        ensureOpen();
        cache.clear();
    }

    /**
     * クラス名を内部形式に統一する。
     *
     * example.Entity
     * example/Entity
     * example/Entity.class
     *
     * すべて example/Entity に変換する。
     */
    private String normalizeClassName(String className) {

        Objects.requireNonNull(className);

        String normalized = className
                .trim()
                .replace('.', '/');

        if (normalized.endsWith(".class")) {
            normalized = normalized.substring(
                    0,
                    normalized.length() - 6
            );
        }

        if (normalized.isBlank()
                || normalized.startsWith("/")
                || normalized.contains("..")
                || normalized.contains("\\")) {

            throw new IllegalArgumentException(
                    "Invalid class name: " + className
            );
        }

        return normalized;
    }

    /**
     * 解析対象のクラスファイルか確認する。
     */
    private boolean isClassFile(String name) {

        if (!name.endsWith(".class")) {
            return false;
        }

        if (name.startsWith("META-INF/")) {
            return false;
        }

        if (name.equals("module-info.class")
                || name.endsWith("/module-info.class")
                || name.equals("package-info.class")
                || name.endsWith("/package-info.class")) {

            return false;
        }

        return true;
    }

    /**
     * 閉じられていないか確認する。
     */
    private void ensureOpen() {

        if (closed) {
            throw new IllegalStateException(
                    "LazyClassLoader is already closed."
            );
        }
    }

    /**
     * リソースを解放する。
     */
    @Override
    public synchronized void close() {

        if (closed) {
            return;
        }

        cache.clear();
        classIndex.clear();
        duplicates.clear();
        registeredJars.clear();

        closed = true;
    }
}