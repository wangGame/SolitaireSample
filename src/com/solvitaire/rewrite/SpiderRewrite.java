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
    private static final int[] BEAM_WIDTHS = new int[]{2048};
    private static final int STAGE_PRE_WIDTH = 384;
    private static final int STAGE_POST_WIDTH = 96;
    private static final int MAX_STAGE_DEPTH = 72;
    private static final int FINAL_STOCKLESS_BEAM_WIDTH = 4096;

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
            copyColumns(deal.hidden()),
            copyColumns(deal.faceUp()),
            Arrays.copyOf(deal.stock(), deal.stock().length),
            0
        );
        SpiderState initialState = normalized.state();
        List<SolutionStep> initialSteps = asSolutionSteps(normalized.autoMoves(), true);
        if (initialState.isSolved()) {
            return new SolveOutcome(true, render(initialSteps));
        }

        SolveOutcome stagedOutcome = stagedDealSearch(initialState, initialSteps);
        if (stagedOutcome.solved) {
            return stagedOutcome;
        }

        for (int beamWidth : BEAM_WIDTHS) {
            SolveOutcome beamOutcome = beamSearch(initialState, initialSteps, beamWidth);
            if (beamOutcome.solved) {
                return beamOutcome;
            }
        }

        return prioritySearch(initialState, initialSteps);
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
        return stocklessBeamSearch(beam, initialSteps, FINAL_STOCKLESS_BEAM_WIDTH);
    }

    private static List<Node> advanceToNextDeal(List<Node> starts) {
        if (starts.isEmpty()) {
            return List.of();
        }

        int stageStockSize = starts.get(0).state.stock.length;
        Map<String, Integer> bestDepthByKey = new HashMap<>();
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
                HashSet<String> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    String key = applied.state.key();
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
                        if (completedStage.size() > STAGE_POST_WIDTH) {
                            completedStage.poll();
                        }
                        continue;
                    }

                    nextBeam.add(nextNode);
                    if (nextBeam.size() > STAGE_PRE_WIDTH) {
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

        Map<String, Integer> bestDepthByKey = new HashMap<>();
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

                HashSet<String> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    String key = applied.state.key();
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
        Map<String, Integer> bestDepthByKey = new HashMap<>();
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
                HashSet<String> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state)) {
                    AppliedMove applied = applyMove(node.state, move);
                    String key = applied.state.key();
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
        Map<String, Integer> bestDepthByKey = new HashMap<>();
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

            HashSet<String> emitted = new HashSet<>();
            for (Move move : generateMoves(node.state)) {
                AppliedMove applied = applyMove(node.state, move);
                String key = applied.state.key();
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

    private static List<Move> generateMoves(SpiderState state) {
        List<ScoredMove> primary = new ArrayList<>();
        List<ScoredMove> fallback = new ArrayList<>();

        for (int source = 0; source < TABLEAU_COUNT; source++) {
            int[] sourceFaceUp = state.faceUp[source];
            if (sourceFaceUp.length == 0) {
                continue;
            }

            for (int start = sourceFaceUp.length - 1; start >= 0; start--) {
                if (!isMovableSpiderRun(sourceFaceUp, start)) {
                    continue;
                }

                int movingCard = sourceFaceUp[start];
                int count = sourceFaceUp.length - start;
                boolean revealsHidden = start == 0 && state.hidden[source].length > 0;
                for (int destination = 0; destination < TABLEAU_COUNT; destination++) {
                    if (destination == source) {
                        continue;
                    }

                    int destinationTop = top(state.faceUp[destination]);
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
                        score += 100 + sameSuitRunLengthAfterAppend(state.faceUp[destination], sourceFaceUp, start) * 8;
                        primary.add(new ScoredMove(Move.tableauToTableau(source, destination, start, count, movingCard), score));
                    } else {
                        score += descendingRunLengthAfterAppend(state.faceUp[destination], sourceFaceUp, start) * 4;
                        fallback.add(new ScoredMove(Move.tableauToTableau(source, destination, start, count, movingCard), score));
                    }
                }
            }
        }

        if (state.stock.length >= TABLEAU_COUNT && noEmptyColumns(state.faceUp)) {
            int drawScore = primary.isEmpty() ? 140 : 90;
            fallback.add(new ScoredMove(Move.dealRow(), drawScore));
        }

        primary.sort((left, right) -> Integer.compare(right.score, left.score));
        fallback.sort((left, right) -> Integer.compare(right.score, left.score));

        List<ScoredMove> selected = new ArrayList<>(primary.size() + fallback.size());
        selected.addAll(primary);
        selected.addAll(fallback);
        selected.sort((left, right) -> Integer.compare(right.score, left.score));

        List<Move> moves = new ArrayList<>(selected.size());
        for (ScoredMove scoredMove : selected) {
            moves.add(scoredMove.move);
        }
        return moves;
    }

    private static AppliedMove applyMove(SpiderState state, Move move) {
        int[][] hidden = copyColumns(state.hidden);
        int[][] faceUp = copyColumns(state.faceUp);
        int[] stock = Arrays.copyOf(state.stock, state.stock.length);
        int completedRuns = state.completedRuns;

        switch (move.kind) {
            case TABLEAU_TO_TABLEAU -> {
                int[][] removed = splitSuffix(faceUp[move.source], move.startIndex);
                faceUp[move.source] = removed[0];
                faceUp[move.destination] = append(faceUp[move.destination], removed[1]);
            }
            case DEAL_ROW -> {
                int[] drawn = Arrays.copyOf(stock, TABLEAU_COUNT);
                stock = Arrays.copyOfRange(stock, TABLEAU_COUNT, stock.length);
                for (int column = 0; column < TABLEAU_COUNT; column++) {
                    faceUp[column] = append(faceUp[column], new int[]{drawn[column]});
                }
            }
            case REMOVE_COMPLETED -> {
                int[] column = faceUp[move.source];
                faceUp[move.source] = Arrays.copyOf(column, column.length - COMPLETE_RUN_LENGTH);
                completedRuns++;
            }
        }

        NormalizeResult normalized = normalize(hidden, faceUp, stock, completedRuns);
        return new AppliedMove(normalized.state(), normalized.autoMoves());
    }

    private static NormalizeResult normalize(int[][] hidden, int[][] faceUp, int[] stock, int completedRuns) {
        List<Move> autoMoves = new ArrayList<>();
        boolean changed;
        do {
            changed = false;
            for (int column = 0; column < TABLEAU_COUNT; column++) {
                if (faceUp[column].length == 0 && hidden[column].length > 0) {
                    int revealIndex = hidden[column].length - 1;
                    int revealed = hidden[column][revealIndex];
                    hidden[column] = Arrays.copyOf(hidden[column], revealIndex);
                    faceUp[column] = new int[]{revealed};
                    changed = true;
                }
            }

            for (int column = 0; column < TABLEAU_COUNT; column++) {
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
                    break;
                }
            }
        } while (changed);

        return new NormalizeResult(new SpiderState(hidden, faceUp, stock, completedRuns), autoMoves);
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

    private record ParsedDeal(int[][] hidden, int[][] faceUp, int[] stock) {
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

    private static final class SpiderState {
        final int[][] hidden;
        final int[][] faceUp;
        final int[] stock;
        final int completedRuns;

        SpiderState(int[][] hidden, int[][] faceUp, int[] stock, int completedRuns) {
            this.hidden = hidden;
            this.faceUp = faceUp;
            this.stock = stock;
            this.completedRuns = completedRuns;
        }

        boolean isSolved() {
            return this.completedRuns == 8;
        }

        int score(int depth) {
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
            int emptyColumnValue = stock.length == 0 ? 120 : 25;
            return completedRuns * 1200
                - hiddenCards * 130
                + emptyColumns * emptyColumnValue
                + sameSuitRuns * 18
                + descendingRuns * 6
                - stock.length * 5
                - depth;
        }

        String key() {
            StringBuilder builder = new StringBuilder(1024);
            builder.append(completedRuns).append('|');
            for (int card : stock) {
                builder.append(card).append(',');
            }
            builder.append('|');
            if (stock.length == 0) {
                String[] columns = new String[TABLEAU_COUNT];
                for (int index = 0; index < TABLEAU_COUNT; index++) {
                    StringBuilder column = new StringBuilder();
                    for (int card : hidden[index]) {
                        column.append(card).append(',');
                    }
                    column.append('>');
                    for (int card : faceUp[index]) {
                        column.append(card).append(',');
                    }
                    columns[index] = column.toString();
                }
                Arrays.sort(columns);
                for (String column : columns) {
                    builder.append(column).append('|');
                }
            } else {
                for (int index = 0; index < TABLEAU_COUNT; index++) {
                    for (int card : hidden[index]) {
                        builder.append(card).append(',');
                    }
                    builder.append('>');
                    for (int card : faceUp[index]) {
                        builder.append(card).append(',');
                    }
                    builder.append('|');
                }
            }
            return builder.toString();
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

        private Move(MoveKind kind, int source, int destination, int startIndex, int count, int card) {
            this.kind = kind;
            this.source = source;
            this.destination = destination;
            this.startIndex = startIndex;
            this.count = count;
            this.card = card;
        }

        static Move tableauToTableau(int source, int destination, int startIndex, int count, int card) {
            return new Move(MoveKind.TABLEAU_TO_TABLEAU, source, destination, startIndex, count, card);
        }

        static Move dealRow() {
            return new Move(MoveKind.DEAL_ROW, -1, -1, -1, TABLEAU_COUNT, 0);
        }

        static Move removeCompleted(int source) {
            return new Move(MoveKind.REMOVE_COMPLETED, source, -1, -1, COMPLETE_RUN_LENGTH, 0);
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
