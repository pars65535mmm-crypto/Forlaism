package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.MethodNode;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class InterproceduralValueTracker {

    private final InterproceduralDataFlowAnalyzer.AnalysisResult analysis;

    private final int maxDepth;

    public InterproceduralValueTracker(
            InterproceduralDataFlowAnalyzer.AnalysisResult analysis
    ) {
        this(analysis, 32);
    }

    public InterproceduralValueTracker(
            InterproceduralDataFlowAnalyzer.AnalysisResult analysis,
            int maxDepth
    ) {
        this.analysis = Objects.requireNonNull(analysis);

        if (maxDepth < 1) {
            throw new IllegalArgumentException(
                    "maxDepth must be greater than 0."
            );
        }

        this.maxDepth = maxDepth;
    }

    // =========================================================
    // Public API
    // =========================================================

    /**
     * 指定した呼び出しの引数から追跡を開始する。
     */
    public TrackingResult traceArgument(
            InterproceduralDataFlowAnalyzer.CallFlow entry,
            int argumentIndex
    ) {
        Objects.requireNonNull(entry);

        if (argumentIndex < 0
                || argumentIndex >= entry.arguments().size()) {
            throw new IllegalArgumentException(
                    "Invalid argument index: " + argumentIndex
            );
        }

        InterproceduralDataFlowAnalyzer.ArgumentFlow argument =
                entry.arguments().get(argumentIndex);

        int localSlot = getArgumentLocalSlot(
                entry.callee(),
                entry.opcode(),
                argumentIndex
        );

        List<ValueFlowStep> results = new ArrayList<>();

        Set<ParameterKey> visited = new LinkedHashSet<>();

        ValueFlowStep initial = new ValueFlowStep(
                entry,
                argumentIndex,
                localSlot,
                0
        );

        results.add(initial);

        ParameterKey initialKey = new ParameterKey(
                entry.callee(),
                localSlot
        );

        visited.add(initialKey);

        explore(
                entry.callee(),
                localSlot,
                1,
                new ArrayList<>(),
                visited,
                results
        );

        return new TrackingResult(
                entry,
                argumentIndex,
                results
        );
    }

    /**
     * 複数の引数を個別に追跡する。
     */
    public List<TrackingResult> traceAllArguments(
            InterproceduralDataFlowAnalyzer.CallFlow entry
    ) {
        Objects.requireNonNull(entry);

        List<TrackingResult> results = new ArrayList<>();

        for (int i = 0; i < entry.arguments().size(); i++) {
            results.add(traceArgument(entry, i));
        }

        return List.copyOf(results);
    }

    // =========================================================
    // Recursive tracking
    // =========================================================

    private void explore(
            MethodNode currentMethod,
            int currentLocalSlot,
            int depth,
            List<ValueFlowStep> currentPath,
            Set<ParameterKey> visited,
            List<ValueFlowStep> results
    ) {
        if (depth > maxDepth) {
            return;
        }

        Collection<InterproceduralDataFlowAnalyzer.CallFlow> outgoing =
                findOutgoing(currentMethod);

        for (InterproceduralDataFlowAnalyzer.CallFlow flow
                : outgoing) {

            for (InterproceduralDataFlowAnalyzer.ArgumentFlow argument
                    : flow.arguments()) {

                if (!referencesLocalSlot(
                        argument.origin(),
                        currentLocalSlot
                )) {
                    continue;
                }

                int nextLocalSlot;

                try {
                    nextLocalSlot = getArgumentLocalSlot(
                            flow.callee(),
                            flow.opcode(),
                            argument.argumentIndex()
                    );
                } catch (RuntimeException e) {
                    continue;
                }

                ParameterKey nextKey = new ParameterKey(
                        flow.callee(),
                        nextLocalSlot
                );

                if (visited.contains(nextKey)) {
                    continue;
                }

                ValueFlowStep step = new ValueFlowStep(
                        flow,
                        argument.argumentIndex(),
                        nextLocalSlot,
                        depth
                );

                results.add(step);

                visited.add(nextKey);
                currentPath.add(step);

                explore(
                        flow.callee(),
                        nextLocalSlot,
                        depth + 1,
                        currentPath,
                        visited,
                        results
                );

                currentPath.remove(currentPath.size() - 1);
                visited.remove(nextKey);
            }
        }
    }

    // =========================================================
    // Outgoing calls
    // =========================================================

    private Collection<InterproceduralDataFlowAnalyzer.CallFlow>
    findOutgoing(MethodNode method) {

        List<InterproceduralDataFlowAnalyzer.CallFlow> results =
                new ArrayList<>();

        for (InterproceduralDataFlowAnalyzer.CallFlow flow
                : analysis.callFlows()) {

            if (flow.caller().equals(method)) {
                results.add(flow);
            }
        }

        return results;
    }

    // =========================================================
    // Local variable tracking
    // =========================================================

    /**
     * 引数が指定したローカル変数スロットを参照しているか調べる。
     */
    private boolean referencesLocalSlot(
            DataFlowAnalyzer.ValueOrigin origin,
            int localSlot
    ) {
        if (origin == null || !origin.hasKnownOrigin()) {
            return false;
        }

        for (DataFlowAnalyzer.InstructionOrigin instruction
                : origin.instructions()) {

            if (instruction.opcode() != Opcodes.ALOAD) {
                continue;
            }

            int referencedSlot =
                    extractLocalSlot(instruction.description());

            if (referencedSlot == localSlot) {
                return true;
            }
        }

        return false;
    }

    /**
     * VAR命令の説明からローカル変数番号を取得する。
     *
     * 例:
     * VAR 25 local=2
     */
    private int extractLocalSlot(String description) {

        if (description == null) {
            return -1;
        }

        String marker = "local=";

        int index = description.indexOf(marker);

        if (index < 0) {
            return -1;
        }

        String value = description.substring(
                index + marker.length()
        ).trim();

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // =========================================================
    // Method argument slots
    // =========================================================

    /**
     * メソッド引数に対応するJVMローカル変数スロットを取得する。
     *
     * インスタンスメソッド:
     * slot 0 = this
     * slot 1 = argument 0
     *
     * staticメソッド:
     * slot 0 = argument 0
     *
     * long / double は2スロット使用する。
     */
    private int getArgumentLocalSlot(
            MethodNode method,
            int invocationOpcode,
            int argumentIndex
    ) {
        Type[] arguments =
                Type.getArgumentTypes(method.descriptor());

        if (argumentIndex < 0
                || argumentIndex >= arguments.length) {
            throw new IllegalArgumentException(
                    "Invalid argument index."
            );
        }

        int slot =
                invocationOpcode == Opcodes.INVOKESTATIC
                        ? 0
                        : 1;

        for (int i = 0; i < argumentIndex; i++) {
            slot += arguments[i].getSize();
        }

        return slot;
    }

    // =========================================================
    // Result
    // =========================================================

    public record TrackingResult(
            InterproceduralDataFlowAnalyzer.CallFlow entry,
            int initialArgumentIndex,
            List<ValueFlowStep> steps
    ) {
        public TrackingResult {
            steps = List.copyOf(steps);
        }

        public int getStepCount() {
            return steps.size();
        }

        public List<ValueFlowStep> getStepsTo(
                String owner,
                String methodName
        ) {
            return steps.stream()
                    .filter(step ->
                            step.flow().callee().owner().equals(owner)
                    )
                    .filter(step ->
                            step.flow().callee().name().equals(methodName)
                    )
                    .toList();
        }

        public boolean reaches(
                String owner,
                String methodName
        ) {
            return !getStepsTo(owner, methodName).isEmpty();
        }

        public Set<MethodNode> getReachedMethods() {
            Set<MethodNode> methods = new LinkedHashSet<>();

            for (ValueFlowStep step : steps) {
                methods.add(step.flow().callee());
            }

            return Collections.unmodifiableSet(methods);
        }
    }

    // =========================================================
    // Tracking step
    // =========================================================

    public record ValueFlowStep(
            InterproceduralDataFlowAnalyzer.CallFlow flow,
            int argumentIndex,
            int targetLocalSlot,
            int depth
    ) {
        public MethodNode getCaller() {
            return flow.caller();
        }

        public MethodNode getCallee() {
            return flow.callee();
        }

        public String getDescription() {
            return flow.caller().owner()
                    + "#"
                    + flow.caller().name()
                    + " -> "
                    + flow.callee().owner()
                    + "#"
                    + flow.callee().name()
                    + " [argument="
                    + argumentIndex
                    + ", slot="
                    + targetLocalSlot
                    + "]";
        }
    }

    // =========================================================
    // Internal tracking key
    // =========================================================

    private record ParameterKey(
            MethodNode method,
            int localSlot
    ) {
    }
}