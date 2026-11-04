package com.tyami.forlaism.aaitoka.graph;

import java.util.Objects;

public record MethodNode(
        String owner,
        String name,
        String descriptor
) {
    public MethodNode {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(name);
        Objects.requireNonNull(descriptor);

        if (owner.isBlank() || name.isBlank() || descriptor.isBlank()) {
            throw new IllegalArgumentException("Method information cannot be blank.");
        }
    }

    /**
     * メソッドの一意な識別子を取得する。
     */
    public String getId() {
        return owner + "#" + name + descriptor;
    }

    /**
     * クラス名を取得する。
     */
    public String getClassName() {
        return owner.replace('/', '.');
    }

    @Override
    public String toString() {
        return getId();
    }
}