package com.tyami.forlaism.aaitoka.analysis;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Method Dispatch Analyzer.
 *
 * invokevirtual / invokeinterface の呼び出し先候補を
 * クラス階層とインターフェース実装関係から解決する。
 *
 * 注意:
 * 静的に確認できるクラス集合を対象とした候補解析であり、
 * 実行時の実際のReceiver型を完全に確定するものではない。
 */
public class MethodDispatchAnalyzer {

    public interface BytecodeProvider {
        byte[] getClassBytes(String internalName) throws Exception;
    }

    /**
     * 解析対象となる全クラス名を提供する。
     *
     * JAR内の全クラスを探索する場合は、
     * JarAnalyzer等からクラス名一覧を渡す。
     */
    public interface ClassIndexProvider {
        Collection<String> getAllClassNames() throws Exception;
    }

    private final BytecodeProvider bytecodeProvider;
    private final ClassIndexProvider classIndexProvider;

    private final ConcurrentHashMap<String, ClassNode> classCache =
            new ConcurrentHashMap<>();

    private volatile Set<String> indexedClasses;

    public MethodDispatchAnalyzer(
            BytecodeProvider bytecodeProvider,
            ClassIndexProvider classIndexProvider
    ) {
        this.bytecodeProvider = bytecodeProvider;
        this.classIndexProvider = classIndexProvider;
    }

    /**
     * 指定された呼び出し命令の実装候補を解析する。
     */
    public DispatchResult analyze(
            String owner,
            String methodName,
            String methodDescriptor,
            int opcode
    ) {

        List<DispatchTarget> targets = new ArrayList<>();
        List<AnalysisFailure> failures = new ArrayList<>();

        try {

            ClassNode ownerClass = loadClass(owner);

            if (ownerClass == null) {
                return DispatchResult.failure(
                        owner,
                        methodName,
                        methodDescriptor,
                        "Owner class was not found."
                );
            }

            if (opcode == Opcodes.INVOKESTATIC
                    || opcode == Opcodes.INVOKESPECIAL) {

                Resolution resolution = resolveSpecial(
                        ownerClass,
                        methodName,
                        methodDescriptor,
                        opcode
                );

                if (resolution != null) {
                    targets.add(new DispatchTarget(
                            resolution.owner(),
                            resolution.method().name,
                            resolution.method().desc,
                            ResolutionType.EXACT,
                            resolution.owner(),
                            resolution.method().access
                    ));
                }

            } else if (opcode == Opcodes.INVOKEVIRTUAL
                    || opcode == Opcodes.INVOKEINTERFACE) {

                targets.addAll(resolveVirtual(
                        ownerClass,
                        methodName,
                        methodDescriptor,
                        opcode,
                        failures
                ));

            } else {

                failures.add(new AnalysisFailure(
                        owner,
                        methodName,
                        methodDescriptor,
                        "Unsupported invocation opcode: " + opcode
                ));
            }

        } catch (Exception e) {

            failures.add(new AnalysisFailure(
                    owner,
                    methodName,
                    methodDescriptor,
                    e.toString()
            ));
        }

        return new DispatchResult(
                owner,
                methodName,
                methodDescriptor,
                opcode,
                targets,
                failures
        );
    }

    /**
     * 仮想呼び出しの候補を解析する。
     */
    private List<DispatchTarget> resolveVirtual(
            ClassNode ownerClass,
            String methodName,
            String descriptor,
            int opcode,
            List<AnalysisFailure> failures
    ) throws Exception {

        List<DispatchTarget> results = new ArrayList<>();

        Set<String> candidates = getIndexedClasses();

        for (String candidateName : candidates) {

            try {

                ClassNode candidate = loadClass(candidateName);

                if (candidate == null) {
                    continue;
                }

                /*
                 * インターフェースや抽象クラス自体は
                 * 実行時インスタンス候補から除外する。
                 */
                if ((candidate.access & Opcodes.ACC_INTERFACE) != 0
                        || (candidate.access & Opcodes.ACC_ABSTRACT) != 0) {
                    continue;
                }

                if (!isAssignableTo(candidateName, ownerClass.name)) {
                    continue;
                }

                Resolution resolution = resolveVirtualMethod(
                        candidate,
                        methodName,
                        descriptor
                );

                if (resolution == null) {
                    continue;
                }

                if ((resolution.method().access & Opcodes.ACC_STATIC) != 0) {
                    continue;
                }

                if ((resolution.method().access & Opcodes.ACC_ABSTRACT) != 0) {
                    continue;
                }

                results.add(new DispatchTarget(
                        resolution.owner(),
                        resolution.method().name,
                        resolution.method().desc,
                        ResolutionType.RUNTIME_CANDIDATE,
                        candidateName,
                        resolution.method().access
                ));

            } catch (Exception e) {

                failures.add(new AnalysisFailure(
                        candidateName,
                        methodName,
                        descriptor,
                        e.toString()
                ));
            }
        }

        /*
         * 候補が見つからない場合も、
         * 宣言元のメソッドをシンボリック候補として残す。
         */
        if (results.isEmpty()) {

            Resolution symbolic = resolveVirtualMethod(
                    ownerClass,
                    methodName,
                    descriptor
            );

            if (symbolic != null) {

                results.add(new DispatchTarget(
                        symbolic.owner(),
                        symbolic.method().name,
                        symbolic.method().desc,
                        ResolutionType.SYMBOLIC_ONLY,
                        ownerClass.name,
                        symbolic.method().access
                ));
            }
        }

        return results.stream()
                .distinct()
                .sorted(Comparator.comparing(
                        DispatchTarget::runtimeClass
                ))
                .toList();
    }

    /**
     * クラスから実際に使用される仮想メソッドを検索する。
     *
     * まずクラス階層を検索し、
     * 見つからなければインターフェースのdefault methodを検索する。
     */
    private Resolution resolveVirtualMethod(
            ClassNode runtimeClass,
            String methodName,
            String descriptor
    ) throws Exception {

        ClassNode current = runtimeClass;

        Set<String> visited = new HashSet<>();

        while (current != null && visited.add(current.name)) {

            MethodNode method = findDeclaredMethod(
                    current,
                    methodName,
                    descriptor
            );

            if (method != null) {

                if ((method.access & Opcodes.ACC_PRIVATE) != 0) {
                    return null;
                }

                return new Resolution(current.name, method);
            }

            if (current.superName == null) {
                break;
            }

            current = loadClass(current.superName);
        }

        /*
         * クラス階層に実装がなければ、
         * インターフェースのdefault methodを探索する。
         */
        List<Resolution> defaults = new ArrayList<>();

        collectDefaultMethods(
                runtimeClass,
                methodName,
                descriptor,
                new HashSet<>(),
                defaults
        );

        /*
         * 同じメソッドを複数のインターフェースが持つ場合、
         * より具体的なインターフェースを優先する。
         */
// 元の候補を保存（走査中の変更を防ぐ）
var allDefaults = new java.util.ArrayList<>(defaults);

// 削除対象を判定
var iterator = defaults.iterator();

while (iterator.hasNext()) {
    var a = iterator.next();
    boolean shadowed = false;

    for (var b : allDefaults) {
        if (!a.owner().equals(b.owner())
                && isAssignableTo(b.owner(), a.owner())) {
            shadowed = true;
            break;
        }
    }

    if (shadowed) {
        iterator.remove();
    }
}

        if (defaults.size() == 1) {
            return defaults.get(0);
        }

        /*
         * 複数の無関係なdefault methodが残る場合は、
         * 一意に決定できないためnull。
         */
        return null;
    }

    /**
     * インターフェースのdefault methodを再帰的に収集する。
     */
    private void collectDefaultMethods(
            ClassNode node,
            String methodName,
            String descriptor,
            Set<String> visited,
            List<Resolution> results
    ) throws Exception {

        if (node == null || !visited.add(node.name)) {
            return;
        }

        for (String interfaceName : node.interfaces) {

            ClassNode interfaceNode = loadClass(interfaceName);

            if (interfaceNode == null) {
                continue;
            }

            MethodNode method = findDeclaredMethod(
                    interfaceNode,
                    methodName,
                    descriptor
            );

            if (method != null
                    && (method.access & Opcodes.ACC_ABSTRACT) == 0
                    && (method.access & Opcodes.ACC_STATIC) == 0
                    && (method.access & Opcodes.ACC_PRIVATE) == 0) {

                results.add(new Resolution(
                        interfaceNode.name,
                        method
                ));
            }

            collectDefaultMethods(
                    interfaceNode,
                    methodName,
                    descriptor,
                    visited,
                    results
            );
        }

        if (node.superName != null) {

            ClassNode superClass = loadClass(node.superName);

            if (superClass != null) {

                collectDefaultMethods(
                        superClass,
                        methodName,
                        descriptor,
                        visited,
                        results
                );
            }
        }
    }

    /**
     * INVOKESTATIC / INVOKESPECIAL のシンボリック解決。
     */
    private Resolution resolveSpecial(
            ClassNode ownerClass,
            String methodName,
            String descriptor,
            int opcode
    ) throws Exception {

        /*
         * INVOKESTATICはクラス階層上の
         * static method解決を行う。
         */
        if (opcode == Opcodes.INVOKESTATIC) {

            ClassNode current = ownerClass;

            Set<String> visited = new HashSet<>();

            while (current != null && visited.add(current.name)) {

                MethodNode method = findDeclaredMethod(
                        current,
                        methodName,
                        descriptor
                );

                if (method != null) {

                    if ((method.access & Opcodes.ACC_STATIC) != 0) {
                        return new Resolution(current.name, method);
                    }

                    return null;
                }

                if (current.superName == null) {
                    break;
                }

                current = loadClass(current.superName);
            }

            return null;
        }

        /*
         * INVOKESPECIALは通常の仮想dispatchとは異なる。
         * constructorやsuper呼び出し等を含むため、
         * ここではownerの宣言を優先する。
         */
        MethodNode declared = findDeclaredMethod(
                ownerClass,
                methodName,
                descriptor
        );

        if (declared != null) {
            return new Resolution(ownerClass.name, declared);
        }

        /*
         * ownerに宣言がない場合は親クラスを検索する。
         */
        ClassNode current = ownerClass;

        Set<String> visited = new HashSet<>();

        while (current.superName != null
                && visited.add(current.name)) {

            current = loadClass(current.superName);

            if (current == null) {
                break;
            }

            MethodNode method = findDeclaredMethod(
                    current,
                    methodName,
                    descriptor
            );

            if (method != null) {
                return new Resolution(current.name, method);
            }
        }

        return null;
    }

    /**
     * クラスがtargetを継承・実装しているか確認する。
     */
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

    /**
     * クラス内で宣言されているメソッドを検索する。
     */
    private MethodNode findDeclaredMethod(
            ClassNode classNode,
            String name,
            String descriptor
    ) {

        for (MethodNode method : classNode.methods) {

            if (method.name.equals(name)
                    && method.desc.equals(descriptor)) {

                return method;
            }
        }

        return null;
    }

    /**
     * クラス情報をキャッシュ付きで読み込む。
     */
    private ClassNode loadClass(String internalName)
            throws Exception {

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

        ClassNode classNode = new ClassNode();

        new ClassReader(bytes).accept(
                classNode,
                ClassReader.SKIP_CODE
                        | ClassReader.SKIP_DEBUG
                        | ClassReader.SKIP_FRAMES
        );

        ClassNode previous =
                classCache.putIfAbsent(internalName, classNode);

        return previous != null ? previous : classNode;
    }

    private Set<String> getIndexedClasses()
            throws Exception {

        Set<String> cached = indexedClasses;

        if (cached != null) {
            return cached;
        }

        synchronized (this) {

            if (indexedClasses != null) {
                return indexedClasses;
            }

            Collection<String> names =
                    classIndexProvider.getAllClassNames();

            Set<String> result = new LinkedHashSet<>();

            for (String name : names) {

                if (name != null && !name.isBlank()) {
                    result.add(name);
                }
            }

            indexedClasses = Set.copyOf(result);

            return indexedClasses;
        }
    }

    public void clearCache() {

        classCache.clear();

        synchronized (this) {
            indexedClasses = null;
        }
    }

    /*
     * =========================================================
     * Result Types
     * =========================================================
     */

    private record Resolution(
            String owner,
            MethodNode method
    ) {
    }

    public enum ResolutionType {

        /**
         * 呼び出し先が直接解決された。
         */
        EXACT,

        /**
         * 実行時クラス候補から解決された。
         */
        RUNTIME_CANDIDATE,

        /**
         * 実装先候補が見つからず、
         * 宣言元だけを記録した。
         */
        SYMBOLIC_ONLY
    }

    public record DispatchTarget(
            String implementationOwner,
            String methodName,
            String methodDescriptor,
            ResolutionType resolutionType,
            String runtimeClass,
            int access
    ) {
    }

    public record AnalysisFailure(
            String owner,
            String methodName,
            String descriptor,
            String reason
    ) {
    }

    public record DispatchResult(
            String owner,
            String methodName,
            String methodDescriptor,
            int opcode,
            List<DispatchTarget> targets,
            List<AnalysisFailure> failures
    ) {

        public static DispatchResult failure(
                String owner,
                String methodName,
                String descriptor,
                String reason
        ) {

            return new DispatchResult(
                    owner,
                    methodName,
                    descriptor,
                    -1,
                    List.of(),
                    List.of(new AnalysisFailure(
                            owner,
                            methodName,
                            descriptor,
                            reason
                    ))
            );
        }

        public boolean hasTargets() {
            return !targets.isEmpty();
        }

        public boolean hasRuntimeCandidates() {

            return targets.stream().anyMatch(target ->
                    target.resolutionType()
                            == ResolutionType.RUNTIME_CANDIDATE
            );
        }

        public List<DispatchTarget> getImplementations() {

            return targets.stream()
                    .filter(target ->
                            target.resolutionType()
                                    != ResolutionType.SYMBOLIC_ONLY
                    )
                    .toList();
        }
    }
}