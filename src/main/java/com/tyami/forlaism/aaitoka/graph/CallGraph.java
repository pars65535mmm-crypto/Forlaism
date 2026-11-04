package com.tyami.forlaism.aaitoka.graph;

import java.util.*;

public class CallGraph {

    // 呼び出し元 → 呼び出し先
    private final Map<MethodNode, Set<MethodNode>> outgoing = new LinkedHashMap<>();

    // 呼び出し先 ← 呼び出し元
    private final Map<MethodNode, Set<MethodNode>> incoming = new LinkedHashMap<>();

    // 呼び出し情報
    private final Set<MethodReference> references = new LinkedHashSet<>();

    /**
     * メソッドをグラフに登録する。
     */
    public void addNode(MethodNode node) {
        Objects.requireNonNull(node);

        outgoing.computeIfAbsent(node, k -> new LinkedHashSet<>());
        incoming.computeIfAbsent(node, k -> new LinkedHashSet<>());
    }

    /**
     * メソッド間の呼び出し関係を登録する。
     */
    public void addReference(MethodReference reference) {
        Objects.requireNonNull(reference);

        MethodNode caller = reference.caller();
        MethodNode callee = reference.callee();

        addNode(caller);
        addNode(callee);

        outgoing.get(caller).add(callee);
        incoming.get(callee).add(caller);

        references.add(reference);
    }

    /**
     * 呼び出し先を取得する。
     */
    public Set<MethodNode> getCallees(MethodNode node) {
        return getSnapshot(outgoing.get(node));
    }

    /**
     * 呼び出し元を逆引きする。
     */
    public Set<MethodNode> getCallers(MethodNode node) {
        return getSnapshot(incoming.get(node));
    }

    /**
     * 特定メソッドから発生する呼び出し情報を取得する。
     */
    public Set<MethodReference> getReferencesFrom(MethodNode node) {
        Set<MethodReference> result = new LinkedHashSet<>();

        for (MethodReference reference : references) {
            if (reference.caller().equals(node)) {
                result.add(reference);
            }
        }

        return Collections.unmodifiableSet(result);
    }

    /**
     * 特定メソッドへの呼び出し情報を取得する。
     */
    public Set<MethodReference> getReferencesTo(MethodNode node) {
        Set<MethodReference> result = new LinkedHashSet<>();

        for (MethodReference reference : references) {
            if (reference.callee().equals(node)) {
                result.add(reference);
            }
        }

        return Collections.unmodifiableSet(result);
    }

    /**
     * 登録済みメソッドをすべて取得する。
     */
    public Set<MethodNode> getAllMethods() {
        return Collections.unmodifiableSet(
                new LinkedHashSet<>(outgoing.keySet())
        );
    }

    /**
     * 登録済み呼び出し関係をすべて取得する。
     */
    public Set<MethodReference> getAllReferences() {
        return Collections.unmodifiableSet(
                new LinkedHashSet<>(references)
        );
    }

    /**
     * メソッドが登録されているか確認する。
     */
    public boolean containsMethod(MethodNode node) {
        return outgoing.containsKey(node);
    }

    /**
     * 登録済みメソッド数。
     */
    public int getMethodCount() {
        return outgoing.size();
    }

    /**
     * 登録済み呼び出し関係数。
     */
    public int getReferenceCount() {
        return references.size();
    }

    /**
     * 内部Setの変更を防ぎつつスナップショットを返す。
     */
    private Set<MethodNode> getSnapshot(Set<MethodNode> source) {
        if (source == null) {
            return Collections.emptySet();
        }

        return Collections.unmodifiableSet(
                new LinkedHashSet<>(source)
        );
    }
}