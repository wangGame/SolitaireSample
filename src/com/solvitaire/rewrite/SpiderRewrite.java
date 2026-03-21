package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

final class SpiderRewrite {
    private static final int TABLEAU_COUNT = 10;
    private static final int COMPLETE_RUN_LENGTH = 13;
    private static final int MAX_SEARCH_DEPTH = 320;
    private static final int MAX_QUEUED_STATES = 2_000_000;
    private static final int MAX_GENERATED_MOVES = 64;
    private static final int[] BEAM_WIDTHS = new int[]{2048};
    private static final int MAX_STAGE_DEPTH = 72;
    private static final int UNKNOWN_CARD = 0;
    private static final int STAGE_FALLBACK_TAIL = 24;
    private static final int FAST_DFS_PRE_DEAL_BRANCH_LIMIT = 12;
    private static final int FAST_DFS_STOCKLESS_BRANCH_LIMIT = 18;
    private static final int FAST_DFS_MAX_VISITS = 300_000;
    private static final long FAST_DFS_TIME_BUDGET_NANOS = 1_500_000_000L;
    private static final StageSearchConfig[] STAGE_SEARCH_CONFIGS = new StageSearchConfig[]{
        new StageSearchConfig(192, 48, 2048),
        new StageSearchConfig(384, 96, 4096)
    };
    private static final StageSearchConfig FULL_STAGE_SEARCH_CONFIG =
        STAGE_SEARCH_CONFIGS[STAGE_SEARCH_CONFIGS.length - 1];
    private static final boolean ENABLE_LEGACY_MODE_PIPELINE = false;

    private SpiderRewrite() {
    }

    static RewriteResult solve(Path inputPath) throws IOException {
        ParsedDeal deal = parse(inputPath);
        SolveOutcome outcome = search(deal);
        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(outputPath, "spider", outcome.solved, outcome.steps);
        return new RewriteResult(outcome.solved, "Spider", outcome.steps, outputPath);
    }

    private static ParsedDeal parse(Path inputPath) throws IOException {
        List<String> lines = normalize(inputPath);
        if (lines.size() != 8) {
            throw new IllegalArgumentException("Spider input must contain header, 6 tableau rows and stock row: " + inputPath);
        }

        if (!stripBom(lines.get(0)).trim().equalsIgnoreCase("spider")) {
            throw new IllegalArgumentException("Expected spider header: " + inputPath);
        }

        List<Integer>[] columns = new ArrayList[TABLEAU_COUNT];
        for (int index = 0; index < TABLEAU_COUNT; index++) {
            columns[index] = new ArrayList<>(index < 4 ? 6 : 5);
        }

        for (int row = 0; row < 5; row++) {
            String[] tokens = splitCards(lines.get(row + 1));
            if (tokens.length != TABLEAU_COUNT) {
                throw new IllegalArgumentException("Spider tableau row must contain 10 cards: " + inputPath);
            }
            for (int column = 0; column < TABLEAU_COUNT; column++) {
                columns[column].add(CardCodec.parse(tokens[column]));
            }
        }

        String[] finalRow = splitCards(lines.get(6));
        if (finalRow.length != 4) {
            throw new IllegalArgumentException("Spider short row must contain 4 cards: " + inputPath);
        }
        for (int column = 0; column < finalRow.length; column++) {
            columns[column].add(CardCodec.parse(finalRow[column]));
        }

        String[] stockTokens = splitCards(lines.get(7));
        if (stockTokens.length != 50) {
            throw new IllegalArgumentException("Spider stock must contain 50 cards: " + inputPath);
        }

        int[][] hidden = new int[TABLEAU_COUNT][];
        int[][] faceUp = new int[TABLEAU_COUNT][];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            List<Integer> cards = columns[column];
            hidden[column] = new int[cards.size() - 1];
            for (int index = 0; index < cards.size() - 1; index++) {
                hidden[column][index] = cards.get(index);
            }
            faceUp[column] = new int[]{cards.get(cards.size() - 1)};
        }

        int[] stock = new int[50];
        for (int index = 0; index < stockTokens.length; index++) {
            stock[index] = CardCodec.parse(stockTokens[index]);
        }

        validateSpiderDeck(hidden, faceUp, stock);
        return new ParsedDeal(hidden, faceUp, stock);
    }

    private static SolveOutcome search(ParsedDeal deal) {
        NormalizeResult normalized = normalize(
            null,
            copyColumns(deal.hidden()),
            copyColumns(deal.faceUp()),
            Arrays.copyOf(deal.stock(), deal.stock().length),
            0,
            (1 << TABLEAU_COUNT) - 1
        );
        SpiderState initialState = normalized.state();
        List<SolutionStep> initialSteps = asSolutionSteps(normalized.autoMoves(), true);
        if (initialState.isSolved()) {
            return new SolveOutcome(true, render(initialSteps));
        }

        SolveOutcome fastOrderedOutcome = fastOrderedDepthSearch(initialState, initialSteps);
        if (fastOrderedOutcome.solved) {
            return fastOrderedOutcome;
        }

        for (StageSearchConfig config : STAGE_SEARCH_CONFIGS) {
            SolveOutcome genericStagedOutcome = genericStagedDealSearch(initialState, initialSteps, config);
            if (genericStagedOutcome.solved) {
                return genericStagedOutcome;
            }
        }

        if (ENABLE_LEGACY_MODE_PIPELINE) {
            SolveOutcome legacyStagedOutcome = stagedDealSearch(initialState, initialSteps);
            if (legacyStagedOutcome.solved) {
                return legacyStagedOutcome;
            }
        }

        for (int beamWidth : BEAM_WIDTHS) {
            SolveOutcome beamOutcome = beamSearch(initialState, initialSteps, beamWidth);
            if (beamOutcome.solved) {
                return beamOutcome;
            }
        }

        return prioritySearch(initialState, initialSteps);
    }

    private static SolveOutcome fastOrderedDepthSearch(SpiderState initialState, List<SolutionStep> initialSteps) {
        DepthSearchBudget budget = new DepthSearchBudget(
            System.nanoTime() + FAST_DFS_TIME_BUDGET_NANOS,
            FAST_DFS_MAX_VISITS
        );
        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        Node root = new Node(initialState, null, null, List.of(), 0, initialState.score(0));
        bestDepthByKey.put(initialState.key(), 0);
        Node solved = fastOrderedDepthSearch(root, bestDepthByKey, budget);
        if (solved == null) {
            return new SolveOutcome(false, List.of());
        }
        return new SolveOutcome(true, reconstruct(initialSteps, solved));
    }

    private static Node fastOrderedDepthSearch(
        Node node,
        Map<StateKey, Integer> bestDepthByKey,
        DepthSearchBudget budget
    ) {
        if (budget.exhausted() || node.depth >= MAX_SEARCH_DEPTH) {
            return null;
        }
        if (node.state.isSolved()) {
            return node;
        }

        boolean preparingForDeal = node.state.stock.length >= TABLEAU_COUNT;
        int branchLimit = preparingForDeal ? FAST_DFS_PRE_DEAL_BRANCH_LIMIT : FAST_DFS_STOCKLESS_BRANCH_LIMIT;
        List<Node> candidates = new ArrayList<>(branchLimit);
        HashSet<StateKey> emitted = new HashSet<>();
        for (Move move : generateStageMoves(node.state, preparingForDeal)) {
            if (candidates.size() >= branchLimit) {
                break;
            }
            AppliedMove applied = applyMove(node.state, move);
            StateKey key = applied.state.key();
            if (!emitted.add(key)) {
                continue;
            }

            int nextDepth = node.depth + 1;
            Integer knownDepth = bestDepthByKey.get(key);
            if (knownDepth != null && knownDepth <= nextDepth) {
                continue;
            }
            bestDepthByKey.put(key, nextDepth);

            candidates.add(
                new Node(
                    applied.state,
                    node,
                    move,
                    applied.autoMoves,
                    nextDepth,
                    applied.state.score(nextDepth) + move.priorityBonus
                )
            );
        }

        candidates.sort((left, right) -> {
            int byPriority = Integer.compare(right.priority, left.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(left.depth, right.depth);
        });
        for (Node candidate : candidates) {
            Node solved = fastOrderedDepthSearch(candidate, bestDepthByKey, budget);
            if (solved != null) {
                return solved;
            }
        }
        return null;
    }

    private static SolveOutcome stagedDealSearch(SpiderState initialState, List<SolutionStep> initialSteps) {
        List<Node> beam = new ArrayList<>();
        beam.add(new Node(initialState, null, null, List.of(), 0, initialState.score(0)));
        int stockRows = initialState.stock.length / TABLEAU_COUNT;
        for (int stage = 0; stage < stockRows; stage++) {
            List<Node> nextBeam = advanceToNextDeal(beam);
            if (nextBeam.isEmpty()) {
                return new SolveOutcome(false, List.of());
            }
            beam = nextBeam;
            for (Node node : beam) {
                if (node.state.isSolved()) {
                    return new SolveOutcome(true, reconstruct(initialSteps, node));
                }
            }
        }
        return stocklessBeamSearch(beam, initialSteps, FULL_STAGE_SEARCH_CONFIG.stocklessBeamWidth());
    }

    private static SolveOutcome genericStagedDealSearch(
        SpiderState initialState,
        List<SolutionStep> initialSteps,
        StageSearchConfig config
    ) {
        List<Node> beam = new ArrayList<>();
        beam.add(new Node(initialState, null, null, List.of(), 0, initialState.score(0)));
        int stockRows = initialState.stock.length / TABLEAU_COUNT;
        for (int stage = 0; stage < stockRows; stage++) {
            List<Node> nextBeam = advanceToNextDealGeneric(beam, config);
            if (nextBeam.isEmpty()) {
                return new SolveOutcome(false, List.of());
            }
            beam = nextBeam;
            for (Node node : beam) {
                if (node.state.isSolved()) {
                    return new SolveOutcome(true, reconstruct(initialSteps, node));
                }
            }
        }
        return stocklessBeamSearchGeneric(beam, initialSteps, config.stocklessBeamWidth());
    }

    private static List<Node> advanceToNextDeal(List<Node> starts) {
        if (starts.isEmpty()) {
            return List.of();
        }

        int stageStockSize = starts.get(0).state.stock.length;
        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        List<Node> beam = new ArrayList<>(starts);
        for (Node start : starts) {
            bestDepthByKey.put(start.state.key(), start.depth);
        }

        PriorityQueue<Node> completedStage = new PriorityQueue<>((left, right) -> {
            int byPriority = Integer.compare(left.priority, right.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(right.depth, left.depth);
        });

        for (int stageDepth = 0; stageDepth < MAX_STAGE_DEPTH && !beam.isEmpty(); stageDepth++) {
            PriorityQueue<Node> nextBeam = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : beam) {
                HashSet<StateKey> emitted = new HashSet<>();
                for (Move move : generateStageMoves(node.state, true)) {
                    AppliedMove applied = applyMove(node.state, move);
                    StateKey key = applied.state.key();
                    if (!emitted.add(key)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(key);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(key, nextDepth);

                    Node nextNode = new Node(
                        applied.state,
                        node,
                        move,
                        applied.autoMoves,
                        nextDepth,
                        applied.state.score(nextDepth) + move.priorityBonus
                    );
                    if (applied.state.stock.length < stageStockSize) {
                        completedStage.add(nextNode);
                        if (completedStage.size() > FULL_STAGE_SEARCH_CONFIG.stagePostWidth()) {
                            completedStage.poll();
                        }
                        continue;
                    }

                    nextBeam.add(nextNode);
                    if (nextBeam.size() > FULL_STAGE_SEARCH_CONFIG.stagePreWidth()) {
                        nextBeam.poll();
                    }
                }
            }

            beam = drainDescending(nextBeam);
        }

        return drainDescending(completedStage);
    }

    private static List<Node> advanceToNextDealGeneric(List<Node> starts, StageSearchConfig config) {
        if (starts.isEmpty()) {
            return List.of();
        }

        int stageStockSize = starts.get(0).state.stock.length;
        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        List<Node> beam = new ArrayList<>(starts);
        for (Node start : starts) {
            bestDepthByKey.put(start.state.key(), start.depth);
        }

        PriorityQueue<Node> completedStage = new PriorityQueue<>((left, right) -> {
            int byPriority = Integer.compare(left.priority, right.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(right.depth, left.depth);
        });

        for (int stageDepth = 0; stageDepth < MAX_STAGE_DEPTH && !beam.isEmpty(); stageDepth++) {
            PriorityQueue<Node> nextBeam = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : beam) {
                HashSet<StateKey> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    StateKey key = applied.state.key();
                    if (!emitted.add(key)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(key);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(key, nextDepth);

                    Node nextNode = new Node(applied.state, node, move, applied.autoMoves, nextDepth, applied.state.score(nextDepth));
                    if (applied.state.stock.length < stageStockSize) {
                        completedStage.add(nextNode);
                        if (completedStage.size() > config.stagePostWidth()) {
                            completedStage.poll();
                        }
                        continue;
                    }

                    nextBeam.add(nextNode);
                    if (nextBeam.size() > config.stagePreWidth()) {
                        nextBeam.poll();
                    }
                }
            }

            beam = drainDescending(nextBeam);
        }

        return drainDescending(completedStage);
    }

    private static SolveOutcome stocklessBeamSearch(List<Node> starts, List<SolutionStep> initialSteps, int beamWidth) {
        if (starts.isEmpty()) {
            return new SolveOutcome(false, List.of());
        }

        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        List<Node> beam = new ArrayList<>(starts);
        for (Node node : starts) {
            bestDepthByKey.put(node.state.key(), node.depth);
            if (node.state.isSolved()) {
                return new SolveOutcome(true, reconstruct(initialSteps, node));
            }
        }

        while (!beam.isEmpty()) {
            PriorityQueue<Node> nextBeam = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : beam) {
                if (node.depth >= MAX_SEARCH_DEPTH) {
                    continue;
                }

                HashSet<StateKey> emitted = new HashSet<>();
                for (Move move : generateStageMoves(node.state, false)) {
                    AppliedMove applied = applyMove(node.state, move);
                    StateKey key = applied.state.key();
                    if (!emitted.add(key)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(key);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(key, nextDepth);

                    Node nextNode = new Node(
                        applied.state,
                        node,
                        move,
                        applied.autoMoves,
                        nextDepth,
                        applied.state.score(nextDepth) + move.priorityBonus
                    );
                    if (applied.state.isSolved()) {
                        return new SolveOutcome(true, reconstruct(initialSteps, nextNode));
                    }
                    nextBeam.add(nextNode);
                    if (nextBeam.size() > beamWidth) {
                        nextBeam.poll();
                    }
                }
            }

            beam = drainDescending(nextBeam);
        }

        return new SolveOutcome(false, List.of());
    }

    private static SolveOutcome stocklessBeamSearchGeneric(List<Node> starts, List<SolutionStep> initialSteps, int beamWidth) {
        if (starts.isEmpty()) {
            return new SolveOutcome(false, List.of());
        }

        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        List<Node> beam = new ArrayList<>(starts);
        for (Node node : starts) {
            bestDepthByKey.put(node.state.key(), node.depth);
            if (node.state.isSolved()) {
                return new SolveOutcome(true, reconstruct(initialSteps, node));
            }
        }

        while (!beam.isEmpty()) {
            PriorityQueue<Node> nextBeam = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : beam) {
                if (node.depth >= MAX_SEARCH_DEPTH) {
                    continue;
                }

                HashSet<StateKey> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    StateKey key = applied.state.key();
                    if (!emitted.add(key)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(key);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(key, nextDepth);

                    Node nextNode = new Node(applied.state, node, move, applied.autoMoves, nextDepth, applied.state.score(nextDepth));
                    if (applied.state.isSolved()) {
                        return new SolveOutcome(true, reconstruct(initialSteps, nextNode));
                    }
                    nextBeam.add(nextNode);
                    if (nextBeam.size() > beamWidth) {
                        nextBeam.poll();
                    }
                }
            }

            beam = drainDescending(nextBeam);
        }

        return new SolveOutcome(false, List.of());
    }

    private static SolveOutcome beamSearch(SpiderState initialState, List<SolutionStep> initialSteps, int beamWidth) {
        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        List<Node> beam = new ArrayList<>();
        Node root = new Node(initialState, null, null, List.of(), 0, initialState.score(0));
        beam.add(root);
        bestDepthByKey.put(initialState.key(), 0);

        for (int depth = 0; depth < MAX_SEARCH_DEPTH; depth++) {
            PriorityQueue<Node> nextBeam = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : beam) {
                HashSet<StateKey> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    StateKey key = applied.state.key();
                    if (!emitted.add(key)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(key);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(key, nextDepth);

                    Node nextNode = new Node(applied.state, node, move, applied.autoMoves, nextDepth, applied.state.score(nextDepth));
                    if (applied.state.isSolved()) {
                        return new SolveOutcome(true, reconstruct(initialSteps, nextNode));
                    }
                    nextBeam.add(nextNode);
                    if (nextBeam.size() > beamWidth) {
                        nextBeam.poll();
                    }
                }
            }

            if (nextBeam.isEmpty()) {
                break;
            }
            beam = drainDescending(nextBeam);
        }

        return new SolveOutcome(false, List.of());
    }

    private static SolveOutcome prioritySearch(SpiderState initialState, List<SolutionStep> initialSteps) {
        Map<StateKey, Integer> bestDepthByKey = new HashMap<>();
        PriorityQueue<Node> frontier = new PriorityQueue<>((left, right) -> {
            int byPriority = Integer.compare(right.priority, left.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(left.depth, right.depth);
        });
        Node root = new Node(initialState, null, null, List.of(), 0, initialState.score(0));
        frontier.add(root);
        bestDepthByKey.put(initialState.key(), 0);
        int queued = 1;
        while (!frontier.isEmpty()) {
            Node node = frontier.poll();
            Integer knownDepthForNode = bestDepthByKey.get(node.state.key());
            if (knownDepthForNode != null && knownDepthForNode < node.depth) {
                continue;
            }
            if (node.depth >= MAX_SEARCH_DEPTH) {
                continue;
            }

            HashSet<StateKey> emitted = new HashSet<>();
            for (Move move : generateMoves(node.state)) {
                AppliedMove applied = applyMove(node.state, move);
                StateKey key = applied.state.key();
                if (!emitted.add(key)) {
                    continue;
                }

                int nextDepth = node.depth + 1;
                Integer knownDepth = bestDepthByKey.get(key);
                if (knownDepth != null && knownDepth <= nextDepth) {
                    continue;
                }
                bestDepthByKey.put(key, nextDepth);

                Node nextNode = new Node(applied.state, node, move, applied.autoMoves, nextDepth, applied.state.score(nextDepth));
                if (applied.state.isSolved()) {
                    return new SolveOutcome(true, reconstruct(initialSteps, nextNode));
                }
                frontier.add(nextNode);
                queued++;
                if (queued >= MAX_QUEUED_STATES) {
                    return new SolveOutcome(false, List.of());
                }
            }
        }

        return new SolveOutcome(false, List.of());
    }

    private static List<Node> drainDescending(PriorityQueue<Node> queue) {
        List<Node> nodes = new ArrayList<>(queue.size());
        while (!queue.isEmpty()) {
            nodes.add(queue.poll());
        }
        nodes.sort((left, right) -> {
            int byPriority = Integer.compare(right.priority, left.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(left.depth, right.depth);
        });
        return nodes;
    }

    private static List<Move> generateStageMoves(SpiderState state, boolean preparingForDeal) {
        List<Move> ordered = generateLegacyOrderedMoves(state, preparingForDeal);
        HashSet<Long> seen = new HashSet<>();
        for (Move move : ordered) {
            seen.add(moveSignature(move));
        }
        int appended = 0;
        for (Move move : generateMoves(state)) {
            if (appended >= STAGE_FALLBACK_TAIL) {
                break;
            }
            long key = moveSignature(move);
            if (seen.add(key)) {
                ordered.add(move);
                appended++;
            }
        }
        return ordered;
    }

    // This is a readable translation of the old SpiderSolver move-mode pipeline.
    private static List<Move> generateLegacyOrderedMoves(SpiderState state, boolean preparingForDeal) {
        ColumnProfile[] profiles = buildProfiles(state);
        List<Move> moves = new ArrayList<>();
        HashSet<Long> seen = new HashSet<>();
        int emptyCount = countEmptyColumns(profiles);

        appendMatchingMoves(profiles, seen, moves);
        appendSplitJoinMoves(profiles, LegacyMoveMode.MATCH_DIFF, seen, moves);

        if (emptyCount == 0) {
            appendFromSpaceMoves(profiles, seen, moves);
        } else {
            appendEmptySpaceMoves(profiles, LegacyMoveMode.TO_SPACE, seen, moves);
            appendEmptySpaceMoves(profiles, LegacyMoveMode.KING_TO_SPACE, seen, moves);
        }

        appendSplitJoinMoves(profiles, preparingForDeal ? LegacyMoveMode.SHIFT_FOR_DEAL : LegacyMoveMode.SHIFT, seen, moves);

        if (preparingForDeal && state.stock.length >= TABLEAU_COUNT) {
            if (emptyCount > 0) {
                appendEmptySpaceMoves(profiles, LegacyMoveMode.TO_SPACE_FOR_DEAL, seen, moves);
                appendEmptySpaceMoves(profiles, LegacyMoveMode.TO_SPACE_SINGLE, seen, moves);
            } else {
                appendMoveIfNew(seen, moves, Move.dealRow());
            }
        }

        return moves;
    }

    private static void appendMatchingMoves(ColumnProfile[] profiles, HashSet<Long> seen, List<Move> moves) {
        for (ColumnProfile source : profiles) {
            if (!source.hasTopRun()) {
                continue;
            }

            ColumnProfile bestDestination = null;
            int bestJoinCount = -1;
            int bestCombinedRun = -1;
            for (ColumnProfile destination : profiles) {
                if (destination.column == source.column || destination.isEmpty()) {
                    continue;
                }

                int joinCount = evaluateJoinFrom(destination, source, JoinMode.DIRECT_MATCH, false);
                if (joinCount <= 0) {
                    continue;
                }
                if (wouldBlockSuitCompletion(destination, source)) {
                    continue;
                }

                int combinedRun = destination.topRunLength() + source.topRunLength();
                if (combinedRun > bestCombinedRun) {
                    bestCombinedRun = combinedRun;
                    bestDestination = destination;
                    bestJoinCount = joinCount;
                }
            }

            if (bestDestination != null) {
                appendMoveIfNew(
                    seen,
                    moves,
                    buildMove(source, bestDestination, bestJoinCount, LegacyMoveMode.MATCHING)
                );
            }
        }
    }

    private static void appendFromSpaceMoves(ColumnProfile[] profiles, HashSet<Long> seen, List<Move> moves) {
        for (ColumnProfile source : profiles) {
            if (!source.hasTopRun()) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column == source.column || destination.isEmpty()) {
                    continue;
                }
                int joinCount = evaluateJoinFrom(destination, source, JoinMode.FROM_SPACE, false);
                if (joinCount < 0) {
                    continue;
                }
                if (wouldBlockSuitCompletion(destination, source)) {
                    continue;
                }
                appendMoveIfNew(seen, moves, buildMove(source, destination, joinCount, LegacyMoveMode.FROM_SPACE));
            }
        }
    }

    private static void appendSplitJoinMoves(
        ColumnProfile[] profiles,
        LegacyMoveMode mode,
        HashSet<Long> seen,
        List<Move> moves
    ) {
        JoinMode joinMode = switch (mode) {
            case MATCH_DIFF -> JoinMode.SPLIT_MATCH_DIFF;
            case SHIFT, SHIFT_FOR_DEAL -> JoinMode.SPLIT_SHIFT;
            default -> throw new IllegalArgumentException("Unsupported split mode: " + mode);
        };

        for (ColumnProfile source : profiles) {
            if (!source.hasTopRun()) {
                continue;
            }
            if (mode == LegacyMoveMode.SHIFT && blocksPreferredSuitBridge(source, profiles)) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column == source.column || destination.isEmpty()) {
                    continue;
                }
                int joinCount = evaluateJoinFrom(destination, source, joinMode, false);
                if (joinCount < 0) {
                    continue;
                }
                if (wouldBlockSuitCompletion(destination, source)) {
                    continue;
                }
                appendMoveIfNew(seen, moves, buildMove(source, destination, joinCount, mode));
            }
        }
    }

    private static void appendEmptySpaceMoves(
        ColumnProfile[] profiles,
        LegacyMoveMode mode,
        HashSet<Long> seen,
        List<Move> moves
    ) {
        JoinMode joinMode = switch (mode) {
            case TO_SPACE, KING_TO_SPACE, TO_SPACE_FOR_DEAL -> JoinMode.EMPTY_FULL_RUN;
            case TO_SPACE_SINGLE -> JoinMode.EMPTY_SINGLE_CARD;
            default -> throw new IllegalArgumentException("Unsupported empty-space mode: " + mode);
        };

        for (ColumnProfile source : profiles) {
            if (!source.hasTopRun()) {
                continue;
            }
            if (mode == LegacyMoveMode.TO_SPACE && CardCodec.rank(source.firstCardOfTopRun()) == 13) {
                continue;
            }
            if (mode == LegacyMoveMode.KING_TO_SPACE && CardCodec.rank(source.firstCardOfTopRun()) != 13) {
                continue;
            }
            if ((mode == LegacyMoveMode.TO_SPACE_FOR_DEAL || mode == LegacyMoveMode.TO_SPACE_SINGLE) && source.totalRunCount() < 2) {
                continue;
            }

            ColumnProfile destination = firstEmptyDestination(profiles, source.column);
            if (destination == null) {
                return;
            }

            int joinCount = evaluateJoinFrom(destination, source, joinMode, false);
            if (joinCount < 0) {
                continue;
            }
            appendMoveIfNew(seen, moves, buildMove(source, destination, joinCount, mode));
        }
    }

    private static Move buildMove(ColumnProfile source, ColumnProfile destination, int legacyJoinCount, LegacyMoveMode mode) {
        int moveCount = legacyJoinCount == 0 ? source.topRunLength() : legacyJoinCount;
        int startIndex = source.faceUp.length - moveCount;
        return Move.tableauToTableau(source.column, destination.column, startIndex, moveCount, source.topCard(), mode.priorityBonus);
    }

    private static void appendMoveIfNew(HashSet<Long> seen, List<Move> moves, Move move) {
        long key = moveSignature(move);
        if (seen.add(key)) {
            moves.add(move);
        }
    }

    private static ColumnProfile[] buildProfiles(SpiderState state) {
        ColumnProfile[] profiles = new ColumnProfile[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            int[] faceUp = state.faceUp[column];
            List<VisibleRun> visibleRuns = new ArrayList<>();
            if (faceUp.length > 0) {
                int start = 0;
                for (int index = 1; index < faceUp.length; index++) {
                    if (!CardCodec.canBuildSpider(faceUp[index], faceUp[index - 1])) {
                        visibleRuns.add(new VisibleRun(start, index - start));
                        start = index;
                    }
                }
                visibleRuns.add(new VisibleRun(start, faceUp.length - start));
            }
            profiles[column] = new ColumnProfile(column, state.hidden[column].length, faceUp, visibleRuns);
        }
        return profiles;
    }

    private static int countEmptyColumns(ColumnProfile[] profiles) {
        int emptyCount = 0;
        for (ColumnProfile profile : profiles) {
            if (profile.isEmpty()) {
                emptyCount++;
            }
        }
        return emptyCount;
    }

    private static ColumnProfile firstEmptyDestination(ColumnProfile[] profiles, int sourceColumn) {
        for (ColumnProfile profile : profiles) {
            if (profile.column != sourceColumn && profile.isEmpty()) {
                return profile;
            }
        }
        return null;
    }

    private static int evaluateJoinFrom(
        ColumnProfile destination,
        ColumnProfile source,
        JoinMode joinMode,
        boolean exactMatchOnly
    ) {
        if (!source.hasTopRun()) {
            return -1;
        }

        return switch (joinMode) {
            case EMPTY_FULL_RUN -> {
                if (!destination.isEmpty()) {
                    yield -1;
                }
                yield source.topRunLength();
            }
            case EMPTY_SINGLE_CARD -> {
                if (!destination.isEmpty()) {
                    yield -1;
                }
                yield source.topRunLength() == 1 ? 0 : 1;
            }
            case DIRECT_MATCH -> {
                int joinCount = evaluateJoin(destination, source, false, exactMatchOnly);
                yield joinCount > 0 ? joinCount : -1;
            }
            case FROM_SPACE -> {
                if (source.totalRunCount() != 1) {
                    yield -1;
                }
                int directJoinCount = evaluateJoin(destination, source, false, exactMatchOnly);
                if (directJoinCount > 0) {
                    yield directJoinCount;
                }
                yield evaluateJoin(destination, source, true, exactMatchOnly) == 0 ? 0 : -1;
            }
            case SPLIT_MATCH_DIFF, SPLIT_SHIFT -> {
                int splitJoinCount = evaluateJoin(destination, source, true, exactMatchOnly);
                if (exactMatchOnly) {
                    yield splitJoinCount;
                }
                if (splitJoinCount < 0 || splitJoinCount > 0 || source.totalRunCount() < 2) {
                    yield -1;
                }
                int previousRunTop = source.previousRunTopCard();
                int firstSourceCard = source.firstCardOfTopRun();
                boolean bridgesPreviousRun = previousRunTop == firstSourceCard + 1;
                if ((bridgesPreviousRun && joinMode == JoinMode.SPLIT_MATCH_DIFF)
                    || (!bridgesPreviousRun && joinMode == JoinMode.SPLIT_SHIFT)) {
                    yield -1;
                }
                yield 0;
            }
        };
    }

    private static int evaluateJoin(
        ColumnProfile destination,
        ColumnProfile source,
        boolean allowSplit,
        boolean allowPartialJoin
    ) {
        if (destination.isEmpty()) {
            return -1;
        }

        int destinationTop = destination.topCard();
        int sourceTop = source.topCard();
        int joinCount;
        if (!allowSplit) {
            if (!CardCodec.sameSuit(destinationTop, sourceTop)) {
                return -1;
            }
            joinCount = CardCodec.rank(destinationTop) - CardCodec.rank(sourceTop);
            if (joinCount <= 0 || joinCount > source.topRunLength()) {
                return -1;
            }
            if (!allowPartialJoin && joinCount + destination.topRunLength() <= source.topRunLength()) {
                return -1;
            }
            return joinCount;
        }

        if (CardCodec.sameSuit(destinationTop, sourceTop)) {
            return -1;
        }
        joinCount = CardCodec.rank(destinationTop) - CardCodec.rank(sourceTop);
        if (joinCount <= 0 || joinCount > source.topRunLength()) {
            return -1;
        }
        if (joinCount != source.topRunLength()) {
            return allowPartialJoin ? joinCount : -1;
        }
        return 0;
    }

    private static boolean blocksPreferredSuitBridge(ColumnProfile source, ColumnProfile[] profiles) {
        if (!source.hasTopRun()) {
            return false;
        }
        int sourceFirst = source.firstCardOfTopRun();
        if (CardCodec.rank(sourceFirst) == 13) {
            return false;
        }

        int neededCard = sourceFirst + 1;
        for (ColumnProfile other : profiles) {
            if (other.column == source.column || other.totalRunCount() <= 1 || !other.hasTopRun()) {
                continue;
            }
            if (CardCodec.rank(other.firstCardOfTopRun()) != CardCodec.rank(sourceFirst)) {
                continue;
            }

            int previousTop = other.previousRunTopCard();
            if (previousTop <= 0 || previousTop != neededCard) {
                continue;
            }

            int sourcePreviousTop = source.previousRunTopCard();
            int nextNeeded = other.firstCardOfTopRun() + 1;
            if (sourcePreviousTop != nextNeeded || source.column > other.column) {
                return true;
            }
        }
        return false;
    }

    private static boolean wouldBlockSuitCompletion(ColumnProfile destination, ColumnProfile source) {
        if (destination.isEmpty() || !source.hasTopRun() || CardCodec.rank(source.topCard()) != 1) {
            return false;
        }
        int combinedLength = destination.topRunLength() + source.topRunLength();
        return destination.totalRunCount() + combinedLength >= 12 && destination.previousRunUnknown();
    }

    private static List<Move> generateMoves(SpiderState state) {
        List<ScoredMove> primary = new ArrayList<>();
        List<ScoredMove> fallback = new ArrayList<>();
        int[] destinationTopCards = new int[TABLEAU_COUNT];
        int[] destinationSameSuitRuns = new int[TABLEAU_COUNT];
        int[] destinationDescendingRuns = new int[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            int[] destinationFaceUp = state.faceUp[column];
            destinationTopCards[column] = top(destinationFaceUp);
            destinationSameSuitRuns[column] = sameSuitRunLength(destinationFaceUp);
            destinationDescendingRuns[column] = descendingRunLength(destinationFaceUp);
        }

        for (int source = 0; source < TABLEAU_COUNT; source++) {
            int[] sourceFaceUp = state.faceUp[source];
            if (sourceFaceUp.length == 0) {
                continue;
            }

            boolean[] movableStarts = new boolean[sourceFaceUp.length];
            movableStarts[sourceFaceUp.length - 1] = true;
            for (int start = sourceFaceUp.length - 2; start >= 0; start--) {
                movableStarts[start] = movableStarts[start + 1]
                    && CardCodec.canBuildSpider(sourceFaceUp[start + 1], sourceFaceUp[start]);
            }

            for (int start = sourceFaceUp.length - 1; start >= 0; start--) {
                if (!movableStarts[start]) {
                    continue;
                }

                int movingCard = sourceFaceUp[start];
                int count = sourceFaceUp.length - start;
                boolean revealsHidden = start == 0 && state.hidden[source].length > 0;
                for (int destination = 0; destination < TABLEAU_COUNT; destination++) {
                    if (destination == source) {
                        continue;
                    }

                    int destinationTop = destinationTopCards[destination];
                    if (destinationTop == 0) {
                        int score = 60 + count * 10 + (revealsHidden ? 220 : 0);
                        if (count == 1 && !revealsHidden) {
                            score -= 40;
                        }
                        fallback.add(new ScoredMove(Move.tableauToTableau(source, destination, start, count, movingCard), score));
                        continue;
                    }
                    if (!CardCodec.canBuildSpider(movingCard, destinationTop)) {
                        continue;
                    }

                    int score = 120 + count * 10 + (revealsHidden ? 220 : 0);
                    if (CardCodec.sameSuit(movingCard, destinationTop)) {
                        score += 100 + (count + destinationSameSuitRuns[destination]) * 8;
                        primary.add(new ScoredMove(Move.tableauToTableau(source, destination, start, count, movingCard), score));
                    } else {
                        score += (count + destinationDescendingRuns[destination]) * 4;
                        fallback.add(new ScoredMove(Move.tableauToTableau(source, destination, start, count, movingCard), score));
                    }
                }
            }
        }

        if (state.stock.length >= TABLEAU_COUNT && noEmptyColumns(state.faceUp)) {
            int drawScore = primary.isEmpty() ? 140 : 90;
            fallback.add(new ScoredMove(Move.dealRow(), drawScore));
        }

        List<ScoredMove> selected = new ArrayList<>(primary.size() + fallback.size());
        selected.addAll(primary);
        selected.addAll(fallback);
        selected.sort((left, right) -> Integer.compare(right.score, left.score));

        int moveCount = Math.min(selected.size(), MAX_GENERATED_MOVES);
        List<Move> moves = new ArrayList<>(moveCount);
        for (int index = 0; index < moveCount; index++) {
            ScoredMove scoredMove = selected.get(index);
            moves.add(scoredMove.move);
        }
        return moves;
    }

    private static AppliedMove applyMove(SpiderState state, Move move) {
        int[][] hidden = state.hidden.clone();
        int[][] faceUp = state.faceUp.clone();
        int[] stock = state.stock;
        int completedRuns = state.completedRuns;
        int touchedMask = 0;

        switch (move.kind) {
            case TABLEAU_TO_TABLEAU -> {
                int[] sourceColumn = faceUp[move.source];
                int[] destinationColumn = faceUp[move.destination];
                int[] moved = Arrays.copyOfRange(sourceColumn, move.startIndex, sourceColumn.length);
                faceUp[move.source] = Arrays.copyOf(sourceColumn, move.startIndex);
                faceUp[move.destination] = append(destinationColumn, moved);
                touchedMask |= 1 << move.source;
                touchedMask |= 1 << move.destination;
            }
            case DEAL_ROW -> {
                stock = Arrays.copyOfRange(stock, TABLEAU_COUNT, stock.length);
                for (int column = 0; column < TABLEAU_COUNT; column++) {
                    faceUp[column] = appendCard(faceUp[column], state.stock[column]);
                }
                touchedMask = (1 << TABLEAU_COUNT) - 1;
            }
            case REMOVE_COMPLETED -> {
                int[] column = faceUp[move.source];
                faceUp[move.source] = Arrays.copyOf(column, column.length - COMPLETE_RUN_LENGTH);
                completedRuns++;
                touchedMask |= 1 << move.source;
            }
        }

        NormalizeResult normalized = normalize(state, hidden, faceUp, stock, completedRuns, touchedMask);
        return new AppliedMove(normalized.state(), normalized.autoMoves());
    }

    private static NormalizeResult normalize(
        SpiderState previousState,
        int[][] hidden,
        int[][] faceUp,
        int[] stock,
        int completedRuns,
        int touchedMask
    ) {
        List<Move> autoMoves = new ArrayList<>();
        int pendingMask = touchedMask == 0 ? (1 << TABLEAU_COUNT) - 1 : touchedMask;
        int dirtyMask = pendingMask;
        boolean changed;
        do {
            changed = false;
            int revealMask = pendingMask;
            while (revealMask != 0) {
                int column = Integer.numberOfTrailingZeros(revealMask);
                revealMask &= revealMask - 1;
                if (faceUp[column].length == 0 && hidden[column].length > 0) {
                    int revealIndex = hidden[column].length - 1;
                    int revealed = hidden[column][revealIndex];
                    hidden[column] = Arrays.copyOf(hidden[column], revealIndex);
                    faceUp[column] = new int[]{revealed};
                    changed = true;
                    dirtyMask |= 1 << column;
                }
            }

            int checkMask = pendingMask;
            pendingMask = 0;
            while (checkMask != 0) {
                int column = Integer.numberOfTrailingZeros(checkMask);
                checkMask &= checkMask - 1;
                if (hasCompletedRun(faceUp[column])) {
                    faceUp[column] = Arrays.copyOf(faceUp[column], faceUp[column].length - COMPLETE_RUN_LENGTH);
                    completedRuns++;
                    autoMoves.add(Move.removeCompleted(column));
                    if (faceUp[column].length == 0 && hidden[column].length > 0) {
                        int revealIndex = hidden[column].length - 1;
                        int revealed = hidden[column][revealIndex];
                        hidden[column] = Arrays.copyOf(hidden[column], revealIndex);
                        faceUp[column] = new int[]{revealed};
                    }
                    changed = true;
                    dirtyMask |= 1 << column;
                    pendingMask |= 1 << column;
                    break;
                }
            }
        } while (changed);

        SpiderState nextState = previousState == null
            ? new SpiderState(hidden, faceUp, stock, completedRuns)
            : SpiderState.derive(previousState, hidden, faceUp, stock, completedRuns, dirtyMask);
        return new NormalizeResult(nextState, autoMoves);
    }

    private static boolean hasCompletedRun(int[] cards) {
        if (cards.length < COMPLETE_RUN_LENGTH) {
            return false;
        }
        int start = cards.length - COMPLETE_RUN_LENGTH;
        if (CardCodec.rank(cards[start]) != 13 || CardCodec.rank(cards[cards.length - 1]) != 1) {
            return false;
        }
        for (int index = start; index < cards.length - 1; index++) {
            if (!CardCodec.sameSuitDescending(cards[index], cards[index + 1])) {
                return false;
            }
        }
        return true;
    }

    private static boolean noEmptyColumns(int[][] faceUp) {
        for (int[] column : faceUp) {
            if (column.length == 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean isMovableSpiderRun(int[] cards, int startIndex) {
        for (int index = startIndex; index < cards.length - 1; index++) {
            if (!CardCodec.canBuildSpider(cards[index + 1], cards[index])) {
                return false;
            }
        }
        return true;
    }

    private static int sameSuitRunLength(int[] cards) {
        if (cards.length == 0) {
            return 0;
        }
        int length = 1;
        for (int index = cards.length - 2; index >= 0; index--) {
            if (!CardCodec.sameSuitDescending(cards[index], cards[index + 1])) {
                break;
            }
            length++;
        }
        return length;
    }

    private static int descendingRunLength(int[] cards) {
        if (cards.length == 0) {
            return 0;
        }
        int length = 1;
        for (int index = cards.length - 2; index >= 0; index--) {
            if (!CardCodec.canBuildSpider(cards[index + 1], cards[index])) {
                break;
            }
            length++;
        }
        return length;
    }

    private static int sameSuitRunLengthAfterAppend(int[] destination, int[] source, int startIndex) {
        int moving = source[startIndex];
        if (destination.length == 0) {
            return source.length - startIndex;
        }
        if (!CardCodec.sameSuit(moving, destination[destination.length - 1])) {
            return source.length - startIndex;
        }
        int length = source.length - startIndex;
        int previous = moving;
        for (int index = destination.length - 1; index >= 0; index--) {
            if (!CardCodec.sameSuitDescending(destination[index], previous)) {
                break;
            }
            previous = destination[index];
            length++;
        }
        return length;
    }

    private static int descendingRunLengthAfterAppend(int[] destination, int[] source, int startIndex) {
        int moving = source[startIndex];
        if (destination.length == 0) {
            return source.length - startIndex;
        }
        int length = source.length - startIndex;
        int previous = moving;
        for (int index = destination.length - 1; index >= 0; index--) {
            if (!CardCodec.canBuildSpider(previous, destination[index])) {
                break;
            }
            previous = destination[index];
            length++;
        }
        return length;
    }

    private static List<SolutionStep> asSolutionSteps(List<Move> moves, boolean auto) {
        List<SolutionStep> steps = new ArrayList<>(moves.size());
        for (Move move : moves) {
            steps.add(new SolutionStep(move, auto));
        }
        return steps;
    }

    private static List<String> reconstruct(List<SolutionStep> initialSteps, Node solvedNode) {
        List<Node> chain = new ArrayList<>();
        Node cursor = solvedNode;
        while (cursor.parent != null) {
            chain.add(cursor);
            cursor = cursor.parent;
        }

        List<SolutionStep> steps = new ArrayList<>(initialSteps);
        for (int index = chain.size() - 1; index >= 0; index--) {
            Node node = chain.get(index);
            steps.add(new SolutionStep(node.move, false));
            steps.addAll(asSolutionSteps(node.autoMoves, true));
        }
        return render(steps);
    }

    private static List<String> render(List<SolutionStep> steps) {
        List<String> lines = new ArrayList<>(steps.size());
        for (int index = 0; index < steps.size(); index++) {
            SolutionStep step = steps.get(index);
            lines.add(String.format("%3d.\t %s%s", index, step.move.describe(), step.auto ? " (auto)" : ""));
        }
        return lines;
    }

    private static int[][] splitSuffix(int[] cards, int startIndex) {
        return new int[][]{
            Arrays.copyOf(cards, startIndex),
            Arrays.copyOfRange(cards, startIndex, cards.length)
        };
    }

    private static int top(int[] cards) {
        return cards.length == 0 ? 0 : cards[cards.length - 1];
    }

    private static int[][] copyColumns(int[][] columns) {
        int[][] copy = new int[columns.length][];
        for (int index = 0; index < columns.length; index++) {
            copy[index] = Arrays.copyOf(columns[index], columns[index].length);
        }
        return copy;
    }

    private static int[] append(int[] left, int[] right) {
        int[] result = Arrays.copyOf(left, left.length + right.length);
        System.arraycopy(right, 0, result, left.length, right.length);
        return result;
    }

    private static int[] appendCard(int[] cards, int card) {
        int[] result = Arrays.copyOf(cards, cards.length + 1);
        result[cards.length] = card;
        return result;
    }

    private static List<String> normalize(Path inputPath) throws IOException {
        List<String> raw = Files.readAllLines(inputPath, StandardCharsets.UTF_8);
        List<String> normalized = new ArrayList<>();
        for (String line : raw) {
            String value = line == null ? "" : stripBom(line).trim();
            if (!value.isEmpty() && !value.startsWith("#")) {
                normalized.add(value);
            }
        }
        return normalized;
    }

    private static String[] splitCards(String line) {
        String[] rawTokens = line.split(",", -1);
        List<String> tokens = new ArrayList<>(rawTokens.length);
        for (String rawToken : rawTokens) {
            String token = rawToken.trim();
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens.toArray(String[]::new);
    }

    private static void validateSpiderDeck(int[][] hidden, int[][] faceUp, int[] stock) {
        int[] counts = new int[500];
        int total = 0;
        for (int[] column : hidden) {
            for (int card : column) {
                counts[card]++;
                total++;
            }
        }
        for (int[] column : faceUp) {
            for (int card : column) {
                counts[card]++;
                total++;
            }
        }
        for (int card : stock) {
            counts[card]++;
            total++;
        }
        if (total != 104) {
            throw new IllegalArgumentException("Expected 104 cards, found " + total);
        }
        for (int suit = 1; suit <= 4; suit++) {
            for (int rank = 1; rank <= 13; rank++) {
                if (counts[suit * 100 + rank] != 2) {
                    throw new IllegalArgumentException("Invalid Spider deck composition");
                }
            }
        }
    }

    private static String stripBom(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\ufeff') {
            return line.substring(1);
        }
        return line == null ? "" : line;
    }

    private static long mixHash(long current, long value) {
        long mixed = value + 0x9e3779b97f4a7c15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        mixed ^= mixed >>> 31;
        long next = current ^ mixed;
        return Long.rotateLeft(next, 27) * 5 + 0x52dce729;
    }

    private static long finishHash(long current) {
        long value = current;
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;
        return value;
    }

    private static long moveSignature(Move move) {
        long kind = move.kind.ordinal() & 0xFL;
        long source = (move.source + 1L) & 0x1FL;
        long destination = (move.destination + 1L) & 0x1FL;
        long startIndex = (move.startIndex + 1L) & 0x3FL;
        long count = (move.count + 1L) & 0x3FL;
        return kind
            | (source << 4)
            | (destination << 9)
            | (startIndex << 14)
            | (count << 20);
    }

    private static StateKey columnKey(int[] hidden, int[] faceUp) {
        long primary = 0x243f6a8885a308d3L;
        long secondary = 0x13198a2e03707344L;
        primary = mixHash(primary, hidden.length);
        secondary = mixHash(secondary, hidden.length * 31L + faceUp.length);
        for (int card : hidden) {
            primary = mixHash(primary, card);
            secondary = mixHash(secondary, card * 17L + 1L);
        }
        primary = mixHash(primary, -1L);
        secondary = mixHash(secondary, -1L);
        for (int card : faceUp) {
            primary = mixHash(primary, card);
            secondary = mixHash(secondary, card * 37L + 3L);
        }
        return new StateKey(finishHash(primary), finishHash(secondary));
    }

    private static StateKey stateKey(StateKey[] columnKeys, int stockLength, int completedRuns) {
        long primary = 0x6a09e667f3bcc909L;
        long secondary = 0xbb67ae8584caa73bL;
        primary = mixHash(primary, completedRuns);
        secondary = mixHash(secondary, completedRuns * 97L + stockLength);
        primary = mixHash(primary, stockLength);
        secondary = mixHash(secondary, stockLength * 41L + 5L);
        primary = mixHash(primary, -2L);
        secondary = mixHash(secondary, -2L);
        if (stockLength == 0) {
            StateKey[] columns = columnKeys.clone();
            Arrays.sort(columns, (left, right) -> {
                int byPrimary = Long.compare(left.primary(), right.primary());
                if (byPrimary != 0) {
                    return byPrimary;
                }
                return Long.compare(left.secondary(), right.secondary());
            });
            for (StateKey column : columns) {
                primary = mixHash(primary, column.primary());
                primary = mixHash(primary, column.secondary());
                secondary = mixHash(secondary, column.secondary());
                secondary = mixHash(secondary, column.primary());
            }
        } else {
            for (StateKey column : columnKeys) {
                primary = mixHash(primary, column.primary());
                primary = mixHash(primary, column.secondary());
                secondary = mixHash(secondary, column.secondary());
                secondary = mixHash(secondary, column.primary());
            }
        }
        return new StateKey(finishHash(primary), finishHash(secondary));
    }

    private static int heuristicBase(
        int stockLength,
        int completedRuns,
        int hiddenCards,
        int emptyColumns,
        int sameSuitRuns,
        int descendingRuns
    ) {
        int emptyColumnValue = stockLength == 0 ? 120 : 25;
        return completedRuns * 1200
            - hiddenCards * 130
            + emptyColumns * emptyColumnValue
            + sameSuitRuns * 18
            + descendingRuns * 6
            - stockLength * 5;
    }

    private static boolean isEmptyColumn(int[] hidden, int[] faceUp) {
        return hidden.length == 0 && faceUp.length == 0;
    }

    private static int heuristicBase(int[][] hidden, int[][] faceUp, int[] stock, int completedRuns) {
        int hiddenCards = 0;
        int emptyColumns = 0;
        int sameSuitRuns = 0;
        int descendingRuns = 0;
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            hiddenCards += hidden[column].length;
            if (hidden[column].length == 0 && faceUp[column].length == 0) {
                emptyColumns++;
            }
            sameSuitRuns += sameSuitRunLength(faceUp[column]);
            descendingRuns += descendingRunLength(faceUp[column]);
        }
        return heuristicBase(stock.length, completedRuns, hiddenCards, emptyColumns, sameSuitRuns, descendingRuns);
    }

    private static StateKey[] buildColumnKeys(int[][] hidden, int[][] faceUp) {
        StateKey[] columnKeys = new StateKey[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            columnKeys[column] = columnKey(hidden[column], faceUp[column]);
        }
        return columnKeys;
    }

    private static int countHiddenCards(int[][] hidden) {
        int total = 0;
        for (int[] column : hidden) {
            total += column.length;
        }
        return total;
    }

    private static int countEmptyColumns(int[][] hidden, int[][] faceUp) {
        int total = 0;
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            if (isEmptyColumn(hidden[column], faceUp[column])) {
                total++;
            }
        }
        return total;
    }

    private static int sumSameSuitRuns(int[][] faceUp) {
        int total = 0;
        for (int[] column : faceUp) {
            total += sameSuitRunLength(column);
        }
        return total;
    }

    private static int sumDescendingRuns(int[][] faceUp) {
        int total = 0;
        for (int[] column : faceUp) {
            total += descendingRunLength(column);
        }
        return total;
    }

    private record ParsedDeal(int[][] hidden, int[][] faceUp, int[] stock) {
    }

    private record StateKey(long primary, long secondary) {
    }

    private record Node(SpiderState state, Node parent, Move move, List<Move> autoMoves, int depth, int priority) {
    }

    private record SolutionStep(Move move, boolean auto) {
    }

    private record ScoredMove(Move move, int score) {
    }

    private record AppliedMove(SpiderState state, List<Move> autoMoves) {
    }

    private record NormalizeResult(SpiderState state, List<Move> autoMoves) {
    }

    private record SolveOutcome(boolean solved, List<String> steps) {
    }

    private record StageSearchConfig(int stagePreWidth, int stagePostWidth, int stocklessBeamWidth) {
    }

    private static final class DepthSearchBudget {
        private final long deadlineNanos;
        private int remainingVisits;

        DepthSearchBudget(long deadlineNanos, int remainingVisits) {
            this.deadlineNanos = deadlineNanos;
            this.remainingVisits = remainingVisits;
        }

        boolean exhausted() {
            if (this.remainingVisits-- <= 0) {
                return true;
            }
            return System.nanoTime() >= this.deadlineNanos;
        }
    }

    private enum JoinMode {
        DIRECT_MATCH,
        EMPTY_FULL_RUN,
        FROM_SPACE,
        SPLIT_MATCH_DIFF,
        SPLIT_SHIFT,
        EMPTY_SINGLE_CARD
    }

    // These names mirror the original SpiderSolver search buckets.
    private enum LegacyMoveMode {
        MATCHING(900),
        MATCH_DIFF(700),
        FROM_SPACE(520),
        TO_SPACE(430),
        KING_TO_SPACE(410),
        SHIFT(280),
        TO_SPACE_FOR_DEAL(220),
        TO_SPACE_SINGLE(200),
        SHIFT_FOR_DEAL(120);

        final int priorityBonus;

        LegacyMoveMode(int priorityBonus) {
            this.priorityBonus = priorityBonus;
        }
    }

    private record VisibleRun(int startIndex, int length) {
        int topIndex() {
            return this.startIndex + this.length - 1;
        }
    }

    private record ColumnProfile(int column, int hiddenCount, int[] faceUp, List<VisibleRun> visibleRuns) {
        boolean hasTopRun() {
            return !this.visibleRuns.isEmpty();
        }

        boolean isEmpty() {
            return this.hiddenCount == 0 && this.faceUp.length == 0;
        }

        int topRunLength() {
            return this.hasTopRun() ? this.visibleRuns.get(this.visibleRuns.size() - 1).length : 0;
        }

        int totalRunCount() {
            return this.visibleRuns.size() + (this.hiddenCount > 0 ? 1 : 0);
        }

        int firstCardOfTopRun() {
            VisibleRun topRun = this.visibleRuns.get(this.visibleRuns.size() - 1);
            return this.faceUp[topRun.startIndex];
        }

        int topCard() {
            return this.faceUp[this.faceUp.length - 1];
        }

        int previousRunTopCard() {
            if (this.visibleRuns.size() >= 2) {
                VisibleRun previousRun = this.visibleRuns.get(this.visibleRuns.size() - 2);
                return this.faceUp[previousRun.topIndex()];
            }
            return this.hiddenCount > 0 ? UNKNOWN_CARD : -1;
        }

        boolean previousRunUnknown() {
            return this.visibleRuns.size() < 2 && this.hiddenCount > 0;
        }
    }

    private static final class SpiderState {
        final int[][] hidden;
        final int[][] faceUp;
        final int[] stock;
        final int completedRuns;
        final StateKey[] columnKeys;
        final int hiddenCards;
        final int emptyColumns;
        final int sameSuitRuns;
        final int descendingRuns;
        final int heuristicBase;
        final StateKey stateKey;

        SpiderState(int[][] hidden, int[][] faceUp, int[] stock, int completedRuns) {
            this(
                hidden,
                faceUp,
                stock,
                completedRuns,
                buildColumnKeys(hidden, faceUp),
                countHiddenCards(hidden),
                countEmptyColumns(hidden, faceUp),
                sumSameSuitRuns(faceUp),
                sumDescendingRuns(faceUp)
            );
        }

        private SpiderState(
            int[][] hidden,
            int[][] faceUp,
            int[] stock,
            int completedRuns,
            StateKey[] columnKeys,
            int hiddenCards,
            int emptyColumns,
            int sameSuitRuns,
            int descendingRuns
        ) {
            this.hidden = hidden;
            this.faceUp = faceUp;
            this.stock = stock;
            this.completedRuns = completedRuns;
            this.columnKeys = columnKeys;
            this.hiddenCards = hiddenCards;
            this.emptyColumns = emptyColumns;
            this.sameSuitRuns = sameSuitRuns;
            this.descendingRuns = descendingRuns;
            this.heuristicBase = heuristicBase(stock.length, completedRuns, hiddenCards, emptyColumns, sameSuitRuns, descendingRuns);
            this.stateKey = stateKey(columnKeys, stock.length, completedRuns);
        }

        static SpiderState derive(
            SpiderState previous,
            int[][] hidden,
            int[][] faceUp,
            int[] stock,
            int completedRuns,
            int dirtyMask
        ) {
            StateKey[] columnKeys = previous.columnKeys.clone();
            int hiddenCards = previous.hiddenCards;
            int emptyColumns = previous.emptyColumns;
            int sameSuitRuns = previous.sameSuitRuns;
            int descendingRuns = previous.descendingRuns;

            int mask = dirtyMask;
            while (mask != 0) {
                int column = Integer.numberOfTrailingZeros(mask);
                mask &= mask - 1;

                hiddenCards -= previous.hidden[column].length;
                if (isEmptyColumn(previous.hidden[column], previous.faceUp[column])) {
                    emptyColumns--;
                }
                sameSuitRuns -= sameSuitRunLength(previous.faceUp[column]);
                descendingRuns -= descendingRunLength(previous.faceUp[column]);

                hiddenCards += hidden[column].length;
                if (isEmptyColumn(hidden[column], faceUp[column])) {
                    emptyColumns++;
                }
                sameSuitRuns += sameSuitRunLength(faceUp[column]);
                descendingRuns += descendingRunLength(faceUp[column]);
                columnKeys[column] = columnKey(hidden[column], faceUp[column]);
            }

            return new SpiderState(
                hidden,
                faceUp,
                stock,
                completedRuns,
                columnKeys,
                hiddenCards,
                emptyColumns,
                sameSuitRuns,
                descendingRuns
            );
        }

        boolean isSolved() {
            return this.completedRuns == 8;
        }

        int score(int depth) {
            return this.heuristicBase - depth;
        }

        StateKey key() {
            return this.stateKey;
        }
    }

    private enum MoveKind {
        TABLEAU_TO_TABLEAU,
        DEAL_ROW,
        REMOVE_COMPLETED
    }

    private static final class Move {
        final MoveKind kind;
        final int source;
        final int destination;
        final int startIndex;
        final int count;
        final int card;
        final int priorityBonus;

        private Move(MoveKind kind, int source, int destination, int startIndex, int count, int card, int priorityBonus) {
            this.kind = kind;
            this.source = source;
            this.destination = destination;
            this.startIndex = startIndex;
            this.count = count;
            this.card = card;
            this.priorityBonus = priorityBonus;
        }

        static Move tableauToTableau(int source, int destination, int startIndex, int count, int card) {
            return tableauToTableau(source, destination, startIndex, count, card, 0);
        }

        static Move tableauToTableau(int source, int destination, int startIndex, int count, int card, int priorityBonus) {
            return new Move(MoveKind.TABLEAU_TO_TABLEAU, source, destination, startIndex, count, card, priorityBonus);
        }

        static Move dealRow() {
            return new Move(MoveKind.DEAL_ROW, -1, -1, -1, TABLEAU_COUNT, 0, 160);
        }

        static Move removeCompleted(int source) {
            return new Move(MoveKind.REMOVE_COMPLETED, source, -1, -1, COMPLETE_RUN_LENGTH, 0, 0);
        }

        String describe() {
            return switch (kind) {
                case TABLEAU_TO_TABLEAU -> "move " + count + " card" + (count == 1 ? "" : "s")
                    + ": Tableau[" + source + "] -> Tableau[" + destination + "]";
                case DEAL_ROW -> "deal a new row from Stock to all tableau columns";
                case REMOVE_COMPLETED -> "remove completed suit run from Tableau[" + source + "]";
            };
        }
    }
}
