package com.tyami.forlaism.aaitoka.graph;

import java.util.*;

public class BidirectionalBFS {

    /**
     * 探索結果
     *
     * path:
     * startからtargetまでの経路。
     *
     * expandedNodes:
     * 展開したノード数。
     *
     * limitReached:
     * 探索上限に到達したか。
     */
    public record SearchResult(
            List<MethodNode> path,
            int expandedNodes,
            boolean limitReached
    ) {
        public SearchResult {
            path = List.copyOf(path);
        }

        public boolean found() {
            return !path.isEmpty();
        }

        public int getPathLength() {
            return path.isEmpty() ? 0 : path.size() - 1;
        }
    }

    /**
     * 双方向BFS
     *
     * @param graph CallGraph
     * @param start 探索開始地点
     * @param target 探索終了地点
     * @param maxVisitedNodes 最大探索ノード数
     */
    public SearchResult search(
            CallGraph graph,
            MethodNode start,
            MethodNode target,
            int maxVisitedNodes
    ) {
        Objects.requireNonNull(graph);
        Objects.requireNonNull(start);
        Objects.requireNonNull(target);

        if (maxVisitedNodes < 1) {
            throw new IllegalArgumentException(
                    "maxVisitedNodes must be greater than zero."
            );
        }

        if (start.equals(target)) {
            return new SearchResult(
                    List.of(start),
                    0,
                    false
            );
        }

        if (!graph.containsMethod(start)
                || !graph.containsMethod(target)) {
            return new SearchResult(
                    List.of(),
                    0,
                    false
            );
        }

        // 順方向の探索情報
        Map<MethodNode, MethodNode> forwardParent =
                new HashMap<>();

        Map<MethodNode, Integer> forwardDistance =
                new HashMap<>();

        Set<MethodNode> forwardFrontier =
                new LinkedHashSet<>();

        // 逆方向の探索情報
        Map<MethodNode, MethodNode> backwardParent =
                new HashMap<>();

        Map<MethodNode, Integer> backwardDistance =
                new HashMap<>();

        Set<MethodNode> backwardFrontier =
                new LinkedHashSet<>();

        // 初期化
        forwardFrontier.add(start);
        forwardDistance.put(start, 0);

        backwardFrontier.add(target);
        backwardDistance.put(target, 0);

        int expandedNodes = 0;

        while (!forwardFrontier.isEmpty()
                && !backwardFrontier.isEmpty()) {

            // 順方向を1階層展開
            ExpansionResult forward = expandLayer(
                    graph,
                    forwardFrontier,
                    forwardParent,
                    forwardDistance,
                    true,
                    maxVisitedNodes,
                    expandedNodes
            );

            forwardFrontier = forward.nextFrontier();
            expandedNodes = forward.expandedNodes();

            if (forward.limitReached()) {
                return new SearchResult(
                        List.of(),
                        expandedNodes,
                        true
                );
            }

            // 逆方向を1階層展開
            ExpansionResult backward = expandLayer(
                    graph,
                    backwardFrontier,
                    backwardParent,
                    backwardDistance,
                    false,
                    maxVisitedNodes,
                    expandedNodes
            );

            backwardFrontier = backward.nextFrontier();
            expandedNodes = backward.expandedNodes();

            if (backward.limitReached()) {
                return new SearchResult(
                        List.of(),
                        expandedNodes,
                        true
                );
            }

            // 合流地点を探す
            MethodNode meetingPoint = findMeetingPoint(
                    forwardDistance,
                    backwardDistance
            );

            if (meetingPoint != null) {
                List<MethodNode> path = reconstructPath(
                        start,
                        target,
                        meetingPoint,
                        forwardParent,
                        backwardParent
                );

                return new SearchResult(
                        path,
                        expandedNodes,
                        false
                );
            }
        }

        return new SearchResult(
                List.of(),
                expandedNodes,
                false
        );
    }

    /**
     * 探索を1階層進める。
     *
     * forward = true:
     * 呼び出し先方向へ探索。
     *
     * forward = false:
     * 呼び出し元方向へ探索。
     */
    private ExpansionResult expandLayer(
            CallGraph graph,
            Set<MethodNode> frontier,
            Map<MethodNode, MethodNode> parent,
            Map<MethodNode, Integer> distance,
            boolean forward,
            int maxVisitedNodes,
            int expandedNodes
    ) {
        Set<MethodNode> nextFrontier =
                new LinkedHashSet<>();

        for (MethodNode current : frontier) {

            expandedNodes++;

            Set<MethodNode> neighbors = forward
                    ? graph.getCallees(current)
                    : graph.getCallers(current);

            for (MethodNode neighbor : neighbors) {

                if (distance.containsKey(neighbor)) {
                    continue;
                }

                // 探索上限確認
                if (distance.size() >= maxVisitedNodes) {
                    return new ExpansionResult(
                            nextFrontier,
                            expandedNodes,
                            true
                    );
                }

                distance.put(
                        neighbor,
                        distance.get(current) + 1
                );

                parent.put(neighbor, current);

                nextFrontier.add(neighbor);
            }
        }

        return new ExpansionResult(
                nextFrontier,
                expandedNodes,
                false
        );
    }

    /**
     * 双方向の探索済みノードから
     * 合流地点を検索する。
     */
    private MethodNode findMeetingPoint(
            Map<MethodNode, Integer> forwardDistance,
            Map<MethodNode, Integer> backwardDistance
    ) {
        MethodNode best = null;
        int bestDistance = Integer.MAX_VALUE;

        for (Map.Entry<MethodNode, Integer> entry
                : forwardDistance.entrySet()) {

            MethodNode node = entry.getKey();

            Integer backwardDepth =
                    backwardDistance.get(node);

            if (backwardDepth == null) {
                continue;
            }

            int totalDistance =
                    entry.getValue() + backwardDepth;

            if (totalDistance < bestDistance) {
                bestDistance = totalDistance;
                best = node;
            }
        }

        return best;
    }

    /**
     * start → meetingPoint → target
     * の経路を復元する。
     */
    private List<MethodNode> reconstructPath(
            MethodNode start,
            MethodNode target,
            MethodNode meetingPoint,
            Map<MethodNode, MethodNode> forwardParent,
            Map<MethodNode, MethodNode> backwardParent
    ) {
        List<MethodNode> path = new ArrayList<>();

        // startから合流地点まで
        MethodNode current = meetingPoint;

        while (current != null) {
            path.add(current);

            if (current.equals(start)) {
                break;
            }

            current = forwardParent.get(current);
        }

        Collections.reverse(path);

        // 合流地点からtargetまで
        current = backwardParent.get(meetingPoint);

        while (current != null) {
            path.add(current);

            if (current.equals(target)) {
                break;
            }

            current = backwardParent.get(current);
        }

        return path;
    }

    /**
     * 1階層分の探索結果。
     */
    private record ExpansionResult(
            Set<MethodNode> nextFrontier,
            int expandedNodes,
            boolean limitReached
    ) {
    }
}