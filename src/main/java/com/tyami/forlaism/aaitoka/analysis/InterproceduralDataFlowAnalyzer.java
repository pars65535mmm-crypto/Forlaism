package com.tyami.forlaism.aaitoka.analysis;

import com.tyami.forlaism.aaitoka.graph.CallGraph;
import com.tyami.forlaism.aaitoka.graph.MethodNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class InterproceduralDataFlowAnalyzer {

    private final CallGraph callGraph;

    private final int maxDepth;

    public InterproceduralDataFlowAnalyzer(
            CallGraph callGraph
    ) {
        this(callGraph, 32);
    }

    public InterproceduralDataFlowAnalyzer(
            CallGraph callGraph,
            int maxDepth
    ) {
        this.callGraph = Objects.requireNonNull(callGraph);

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

    public AnalysisResult analyze(
            DataFlowAnalyzer.AnalysisResult dataFlowResult
    ) {
        Objects.requireNonNull(dataFlowResult);

        Map<String, DataFlowAnalyzer.MethodAnalysis> methods =
                new LinkedHashMap<>();

        for (DataFlowAnalyzer.MethodAnalysis method
                : dataFlowResult.methods()) {

            methods.put(
                    createMethodId(
                            method.owner(),
                            method.name(),
                            method.descriptor()
                    ),
                    method
            );
        }

        List<CallFlow> callFlows = new ArrayList<>();

        List<AnalysisFailure> failures =
                new ArrayList<>();

        for (MethodNode method : callGraph.getAllMethods()) {

            DataFlowAnalyzer.MethodAnalysis analysis =
                    methods.get(createMethodId(method));

            if (analysis == null) {
                continue;
            }

            for (DataFlowAnalyzer.InvocationAnalysis invocation
                    : analysis.invocations()) {

                Set<MethodNode> callees =
                        callGraph.getCallees(method);

                for (MethodNode callee : callees) {

                    if (!matches(invocation, callee)) {
                        continue;
                    }

                    try {
                        callFlows.add(createCallFlow(
                                method,
                                callee,
                                invocation
                        ));
                    } catch (RuntimeException e) {
                        failures.add(new AnalysisFailure(
                                createMethodId(method),
                                createMethodId(callee),
                                e.getMessage()
                        ));
                    }
                }
            }
        }

        Map<MethodNode, List<CallFlow>> outgoing =
                buildOutgoingMap(callFlows);

        List<CallPath> paths = new ArrayList<>();

        for (MethodNode method : callGraph.getAllMethods()) {

            if (!methods.containsKey(createMethodId(method))) {
                continue;
            }

            explore(
                    method,
                    outgoing,
                    new ArrayList<>(),
                    new LinkedHashSet<>(),
                    paths
            );
        }

        return new AnalysisResult(
                callFlows,
                paths,
                failures,
                dataFlowResult
        );
    }

    // =========================================================
    // Call matching
    // =========================================================

    private boolean matches(
            DataFlowAnalyzer.InvocationAnalysis invocation,
            MethodNode callee
    ) {
        return invocation.owner().equals(callee.owner())
                && invocation.name().equals(callee.name())
                && invocation.descriptor().equals(callee.descriptor());
    }

    // =========================================================
    // Call flow creation
    // =========================================================

    private CallFlow createCallFlow(
            MethodNode caller,
            MethodNode callee,
            DataFlowAnalyzer.InvocationAnalysis invocation
    ) {
        List<ArgumentFlow> argumentFlows =
                new ArrayList<>();

        for (DataFlowAnalyzer.ArgumentAnalysis argument
                : invocation.arguments()) {

            argumentFlows.add(new ArgumentFlow(
                    argument.argumentIndex(),
                    argument.descriptor(),
                    argument.origin()
            ));
        }

        return new CallFlow(
                caller,
                callee,
                invocation.instructionIndex(),
                invocation.opcode(),
                invocation.receiver(),
                argumentFlows
        );
    }

    // =========================================================
    // Outgoing map
    // =========================================================

    private Map<MethodNode, List<CallFlow>> buildOutgoingMap(
            Collection<CallFlow> flows
    ) {
        Map<MethodNode, List<CallFlow>> outgoing =
                new LinkedHashMap<>();

        for (CallFlow flow : flows) {
            outgoing.computeIfAbsent(
                    flow.caller(),
                    key -> new ArrayList<>()
            ).add(flow);
        }

        return outgoing;
    }

    // =========================================================
    // Recursive exploration
    // =========================================================

    private void explore(
            MethodNode current,
            Map<MethodNode, List<CallFlow>> outgoing,
            List<CallFlow> currentPath,
            Set<MethodNode> visited,
            List<CallPath> results
    ) {
        if (currentPath.size() >= maxDepth) {
            return;
        }

        if (!visited.add(current)) {
            return;
        }

        List<CallFlow> nextFlows =
                outgoing.getOrDefault(
                        current,
                        Collections.emptyList()
                );

        for (CallFlow flow : nextFlows) {

            if (visited.contains(flow.callee())) {
                continue;
            }

            currentPath.add(flow);

            results.add(new CallPath(
                    currentPath,
                    currentPath.size()
            ));

            explore(
                    flow.callee(),
                    outgoing,
                    currentPath,
                    visited,
                    results
            );

            currentPath.remove(currentPath.size() - 1);
        }

        visited.remove(current);
    }

    // =========================================================
    // Method identification
    // =========================================================

    private String createMethodId(
            MethodNode method
    ) {
        return createMethodId(
                method.owner(),
                method.name(),
                method.descriptor()
        );
    }

    private String createMethodId(
            String owner,
            String name,
            String descriptor
    ) {
        return owner + "#" + name + descriptor;
    }

    // =========================================================
    // Result records
    // =========================================================

    public record AnalysisResult(
            List<CallFlow> callFlows,
            List<CallPath> paths,
            List<AnalysisFailure> failures,
            DataFlowAnalyzer.AnalysisResult sourceAnalysis
    ) {
        public AnalysisResult {
            callFlows = List.copyOf(callFlows);
            paths = List.copyOf(paths);
            failures = List.copyOf(failures);
        }

        public int getCallCount() {
            return callFlows.size();
        }

        public int getPathCount() {
            return paths.size();
        }

        public int getFailureCount() {
            return failures.size();
        }

        public List<CallFlow> findCallsTo(
                String owner,
                String name
        ) {
            return callFlows.stream()
                    .filter(flow ->
                            flow.callee().owner().equals(owner)
                    )
                    .filter(flow ->
                            flow.callee().name().equals(name)
                    )
                    .toList();
        }

        public List<CallFlow> findCallsFrom(
                String owner,
                String name
        ) {
            return callFlows.stream()
                    .filter(flow ->
                            flow.caller().owner().equals(owner)
                    )
                    .filter(flow ->
                            flow.caller().name().equals(name)
                    )
                    .toList();
        }

        public List<CallPath> findPathsContaining(
                String owner,
                String name
        ) {
            return paths.stream()
                    .filter(path ->
                            path.contains(owner, name)
                    )
                    .toList();
        }
    }

    // =========================================================
    // Call flow
    // =========================================================

    public record CallFlow(
            MethodNode caller,
            MethodNode callee,
            int instructionIndex,
            int opcode,
            DataFlowAnalyzer.ValueOrigin receiver,
            List<ArgumentFlow> arguments
    ) {
        public CallFlow {
            arguments = List.copyOf(arguments);
        }

        public boolean hasReceiver() {
            return receiver != null;
        }

        public ArgumentFlow getArgument(int index) {
            return arguments.stream()
                    .filter(argument ->
                            argument.argumentIndex() == index
                    )
                    .findFirst()
                    .orElse(null);
        }
    }

    // =========================================================
    // Argument flow
    // =========================================================

    public record ArgumentFlow(
            int argumentIndex,
            String descriptor,
            DataFlowAnalyzer.ValueOrigin origin
    ) {
        public boolean hasKnownOrigin() {
            return origin != null
                    && origin.hasKnownOrigin();
        }
    }

    // =========================================================
    // Call path
    // =========================================================

    public record CallPath(
            List<CallFlow> flows,
            int depth
    ) {
        public CallPath {
            flows = List.copyOf(flows);
        }

        public MethodNode getStart() {
            if (flows.isEmpty()) {
                return null;
            }

            return flows.get(0).caller();
        }

        public MethodNode getEnd() {
            if (flows.isEmpty()) {
                return null;
            }

            return flows.get(flows.size() - 1).callee();
        }

        public boolean contains(
                String owner,
                String name
        ) {
            return flows.stream().anyMatch(flow ->
                    matchesMethod(flow.caller(), owner, name)
                            || matchesMethod(flow.callee(), owner, name)
            );
        }

        private static boolean matchesMethod(
                MethodNode method,
                String owner,
                String name
        ) {
            return method.owner().equals(owner)
                    && method.name().equals(name);
        }
    }

    // =========================================================
    // Failures
    // =========================================================

    public record AnalysisFailure(
            String caller,
            String callee,
            String reason
    ) {
    }
}