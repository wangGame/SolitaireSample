package com.solvitaire.freecellclean;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

final class FreeCellSolverEngine {
    private static final int MAX_QUEUED_STATES = 2_000_000;

    /**
     *将当前牌局  变为一个类
     * @param rawInitialState
     * @return
     */
    SolveResult solve(FreeCellState rawInitialState) {
        AppliedMoveResult initialNormalization = rawInitialState.normalize();
        FreeCellState initialState = initialNormalization.state();
        List<SolutionMove> initialMoves = asSolutionMoves(initialNormalization.autoMoves(), true);
        if (initialState.isSolved()) {
            return new SolveResult(true, initialMoves, 0, 1, "Already solved");
        }

        PriorityQueue<SearchNode> frontier = new PriorityQueue<>(
            (left, right) -> {
                int byPriority = Integer.compare(right.priority(), left.priority());
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(left.depth(), right.depth());
            }
        );
        Map<String, Integer> bestDepthByKey = new HashMap<>();

        SearchNode root = new SearchNode(initialState, null, null, List.of(), 0, initialState.evaluate(0));
        frontier.add(root);
        bestDepthByKey.put(initialState.canonicalKey(), 0);

        int expanded = 0;
        int queued = 1;

        while (!frontier.isEmpty()) {
            SearchNode node = frontier.poll();
            String currentKey = node.state().canonicalKey();
            Integer bestDepth = bestDepthByKey.get(currentKey);
            //当前状态的深度
            if (bestDepth != null && node.depth() > bestDepth) {
                continue;
            }

            expanded++;
            List<FreeCellMove> moves = node.state().generateMoves();
            HashSet<String> emittedKeys = new HashSet<>();
            for (FreeCellMove move : moves) {
                AppliedMoveResult applied = node.state().applyMove(move);
                FreeCellState nextState = applied.state();
                String nextKey = nextState.canonicalKey();
                if (!emittedKeys.add(nextKey)) {
                    continue;
                }

                int nextDepth = node.depth() + 1;
                Integer knownDepth = bestDepthByKey.get(nextKey);
                if (knownDepth != null && knownDepth <= nextDepth) {
                    continue;
                }

                bestDepthByKey.put(nextKey, nextDepth);
                SearchNode nextNode = new SearchNode(
                    nextState,
                    node,
                    move,
                    applied.autoMoves(),
                    nextDepth,
                    nextState.evaluate(nextDepth)
                );

                if (nextState.isSolved()) {
                    return new SolveResult(true, reconstruct(initialMoves, nextNode), expanded, queued, "Solved");
                }

                frontier.add(nextNode);
                queued++;
                if (queued >= MAX_QUEUED_STATES) {
                    return new SolveResult(
                        false,
                        List.of(),
                        expanded,
                        queued,
                        "Stopped after reaching the queued-state limit (" + MAX_QUEUED_STATES + ")"
                    );
                }
            }
        }

        return new SolveResult(false, List.of(), expanded, queued, "No solution found");
    }

    private List<SolutionMove> reconstruct(List<SolutionMove> initialMoves, SearchNode solvedNode) {
        List<SearchNode> chain = new ArrayList<>();
        SearchNode cursor = solvedNode;
        while (cursor.parent() != null) {
            chain.add(cursor);
            cursor = cursor.parent();
        }

        List<SolutionMove> solution = new ArrayList<>(initialMoves);
        for (int index = chain.size() - 1; index >= 0; index--) {
            SearchNode node = chain.get(index);
            solution.add(new SolutionMove(node.move(), false));
            solution.addAll(asSolutionMoves(node.autoMoves(), true));
        }
        return solution;
    }

    private List<SolutionMove> asSolutionMoves(List<FreeCellMove> moves, boolean auto) {
        List<SolutionMove> solutionMoves = new ArrayList<>(moves.size());
        for (FreeCellMove move : moves) {
            solutionMoves.add(new SolutionMove(move, auto));
        }
        return solutionMoves;
    }

    private record SearchNode(
        FreeCellState state,
        SearchNode parent,
        FreeCellMove move,
        List<FreeCellMove> autoMoves,
        int depth,
        int priority
    ) {
    }
}
