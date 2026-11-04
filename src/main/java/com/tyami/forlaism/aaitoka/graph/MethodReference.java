package com.tyami.forlaism.aaitoka.graph;

import java.util.Objects;

public record MethodReference(
        MethodNode caller,
        MethodNode callee,
        int opcode,
        boolean interfaceCall
) {
    public MethodReference {
        Objects.requireNonNull(caller);
        Objects.requireNonNull(callee);
    }

    /**
     * 呼び出し元を取得する。
     */
    public MethodNode getCaller() {
        return caller;
    }

    /**
     * 呼び出し先を取得する。
     */
    public MethodNode getCallee() {
        return callee;
    }
}