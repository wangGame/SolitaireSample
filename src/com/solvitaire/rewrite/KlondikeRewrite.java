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

final class KlondikeRewrite {
    private static final int TABLEAU_COUNT = 7;
    private static final int FOUNDATION_COUNT = 4;
    private static final int MAX_SEARCH_DEPTH = 220;
    private static final int BEAM_WIDTH = 1200;

    private KlondikeRewrite() {
    }

    static RewriteResult solve(Path inputPath) throws IOException {
        ParsedDeal deal = parse(inputPath);
        SolveOutcome outcome = search(deal);
        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(outputPath, "klondike", outcome.solved, outcome.steps);
        return new RewriteResult(outcome.solved, "Klondike", outcome.steps, outputPath);
    }

    private static ParsedDeal parse(Path inputPath) throws IOException {
        List<String> lines = normalize(inputPath);
        if (lines.size() != 9) {
            throw new IllegalArgumentException("Klondike input must contain header, 7 tableau rows and stock row: " + inputPath);
        }

        int drawCount = parseDrawCount(lines.get(0));
        List<Integer>[] columns = new ArrayList[TABLEAU_COUNT];
        for (int index = 0; index < TABLEAU_COUNT; index++) {
            columns[index] = new ArrayList<>(index + 1);
        }

        for (int row = 0; row < TABLEAU_COUNT; row++) {
            String[] tokens = splitCards(lines.get(row + 1));
            if (tokens.length != TABLEAU_COUNT - row) {
                throw new IllegalArgumentException("Invalid tableau row " + row + " in " + inputPath);
            }
            for (int index = 0; index < tokens.length; index++) {
                columns[row + index].add(CardCodec.parse(tokens[index]));
            }
        }

        String[] stockTokens = splitCards(lines.get(8));
        if (stockTokens.length != 24) {
            throw new IllegalArgumentException("Klondike stock must contain 24 cards: " + inputPath);
        }

        int[][] hidden = new int[TABLEAU_COUNT][];
        int[][] faceUp = new int[TABLEAU_COUNT][];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            List<Integer> cards = columns[column];
            hidden[column] = new int[Math.max(0, cards.size() - 1)];
            for (int index = 0; index < cards.size() - 1; index++) {
                hidden[column][index] = cards.get(index);
            }
            faceUp[column] = new int[]{cards.get(cards.size() - 1)};
        }

        int[] stock = new int[24];
        for (int index = 0; index < stockTokens.length; index++) {
            stock[index] = CardCodec.parse(stockTokens[index]);
        }

        validateSingleDeck(hidden, faceUp, stock);
        return new ParsedDeal(drawCount, hidden, faceUp, stock);
    }

    private static SolveOutcome search(ParsedDeal deal) {
        NormalizeResult initialNormalization = normalize(
            copyColumns(deal.hidden()),
            copyColumns(deal.faceUp()),
            Arrays.copyOf(deal.stock(), deal.stock().length),
            new int[0],
            new int[FOUNDATION_COUNT]
        );
        KlondikeState initialState = initialNormalization.state();
        List<SolutionStep> initialSteps = asSolutionSteps(initialNormalization.autoMoves(), true);
        if (initialState.isSolved()) {
            return new SolveOutcome(true, render(initialSteps));
        }
        return beamSearch(initialSteps, initialState, deal.drawCount());
    }

    private static SolveOutcome beamSearch(List<SolutionStep> initialSteps, KlondikeState initialState, int drawCount) {
        Map<String, Integer> bestDepthByKey = new HashMap<>();
        List<Node> frontier = new ArrayList<>();
        Node root = new Node(initialState, null, null, List.of(), 0, initialState.score(0));
        frontier.add(root);
        bestDepthByKey.put(initialState.key(), 0);

        for (int depth = 0; depth < MAX_SEARCH_DEPTH; depth++) {
            PriorityQueue<Node> nextFrontier = new PriorityQueue<>((left, right) -> {
                int byPriority = Integer.compare(left.priority, right.priority);
                if (byPriority != 0) {
                    return byPriority;
                }
                return Integer.compare(right.depth, left.depth);
            });

            for (Node node : frontier) {
                HashSet<String> emitted = new HashSet<>();
                for (Move move : generateMoves(node.state, drawCount)) {
                    AppliedMove applied = applyMove(node.state, move, drawCount);
                    String nextKey = applied.state.key();
                    if (!emitted.add(nextKey)) {
                        continue;
                    }

                    int nextDepth = node.depth + 1;
                    Integer knownDepth = bestDepthByKey.get(nextKey);
                    if (knownDepth != null && knownDepth <= nextDepth) {
                        continue;
                    }
                    bestDepthByKey.put(nextKey, nextDepth);

                    Node nextNode = new Node(applied.state, node, move, applied.autoMoves, nextDepth, applied.state.score(nextDepth));
                    if (applied.state.isSolved()) {
                        return new SolveOutcome(true, reconstruct(initialSteps, nextNode));
                    }
                    offer(nextFrontier, nextNode);
                }
            }

            if (nextFrontier.isEmpty()) {
                break;
            }

            frontier = new ArrayList<>(nextFrontier.size());
            while (!nextFrontier.isEmpty()) {
                frontier.add(nextFrontier.poll());
            }
            frontier.sort((left, right) -> Integer.compare(right.priority, left.priority));
        }
        return new SolveOutcome(false, List.of());
    }

    private static void offer(PriorityQueue<Node> queue, Node node) {
        if (queue.size() < BEAM_WIDTH) {
            queue.add(node);
            return;
        }
        Node worst = queue.peek();
        if (worst != null && node.priority > worst.priority) {
            queue.poll();
            queue.add(node);
        }
    }

    private static List<Move> generateMoves(KlondikeState state, int drawCount) {
        List<ScoredMove> primary = new ArrayList<>();
        List<ScoredMove> fallback = new ArrayList<>();

        int wasteTop = top(state.waste);
        if (wasteTop > 0) {
            int suitIndex = CardCodec.suitIndex(wasteTop);
            if (CardCodec.rank(wasteTop) == state.foundations[suitIndex] + 1) {
                primary.add(new ScoredMove(Move.wasteToFoundation(wasteTop), 160));
            }
            for (int destination = 0; destination < TABLEAU_COUNT; destination++) {
                int destinationTop = top(state.faceUp[destination]);
                if (destinationTop == 0) {
                    if (CardCodec.rank(wasteTop) == 13) {
                        primary.add(new ScoredMove(Move.wasteToTableau(wasteTop, destination), 150));
                    }
                } else if (CardCodec.canBuildKlondike(wasteTop, destinationTop)) {
                    int score = 170 + orderedRunLength(state.faceUp[destination]) * 8;
                    primary.add(new ScoredMove(Move.wasteToTableau(wasteTop, destination), score));
                }
            }
        }

        for (int column = 0; column < TABLEAU_COUNT; column++) {
            int[] faceUp = state.faceUp[column];
            if (faceUp.length == 0) {
                continue;
            }

            int topCard = faceUp[faceUp.length - 1];
            int suitIndex = CardCodec.suitIndex(topCard);
            if (CardCodec.rank(topCard) == state.foundations[suitIndex] + 1) {
                int score = 180 + (state.hidden[column].length > 0 ? 80 : 0);
                primary.add(new ScoredMove(Move.tableauToFoundation(column, topCard), score));
            }

            for (int start = 0; start < faceUp.length; start++) {
                if (!isValidKlondikeRun(faceUp, start)) {
                    continue;
                }
                int movingCard = faceUp[start];
                int count = faceUp.length - start;
                boolean revealsHidden = start == 0 && state.hidden[column].length > 0;
                for (int destination = 0; destination < TABLEAU_COUNT; destination++) {
                    if (destination == column) {
                        continue;
                    }
                    int destinationTop = top(state.faceUp[destination]);
                    if (destinationTop == 0) {
                        if (CardCodec.rank(movingCard) != 13) {
                            continue;
                        }
                    } else if (!CardCodec.canBuildKlondike(movingCard, destinationTop)) {
                        continue;
                    }

                    int score = 140 + count * 10 + (revealsHidden ? 90 : 0);
                    if (destinationTop == 0) {
                        score += 20;
                    } else {
                        score += orderedRunLengthAfterAppend(state.faceUp[destination], faceUp, start) * 6;
                    }
                    Move move = Move.tableauToTableau(column, destination, start, count, movingCard);
                    if (revealsHidden || destinationTop == 0 || count > 1 || start > 0) {
                        primary.add(new ScoredMove(move, score));
                    } else {
                        fallback.add(new ScoredMove(move, score));
                    }
                }
            }
        }

        if (state.stock.length > 0 || state.waste.length > 0) {
            int drawScore = state.stock.length > 0 ? 30 : 15;
            if (primary.isEmpty()) {
                primary.add(new ScoredMove(Move.draw(drawCount, state.stock.length == 0), drawScore));
            } else {
                fallback.add(new ScoredMove(Move.draw(drawCount, state.stock.length == 0), drawScore));
            }
        }

        primary.sort((left, right) -> Integer.compare(right.score, left.score));
        fallback.sort((left, right) -> Integer.compare(right.score, left.score));

        List<ScoredMove> selected = new ArrayList<>();
        if (primary.isEmpty()) {
            selected.addAll(fallback);
        } else {
            selected.addAll(primary);
            int fallbackCount = Math.min(3, fallback.size());
            for (int index = 0; index < fallbackCount; index++) {
                selected.add(fallback.get(index));
            }
        }

        List<Move> moves = new ArrayList<>(selected.size());
        for (ScoredMove move : selected) {
            moves.add(move.move);
        }
        return moves;
    }

    private static AppliedMove applyMove(KlondikeState state, Move move, int drawCount) {
        int[][] hidden = copyColumns(state.hidden);
        int[][] faceUp = copyColumns(state.faceUp);
        int[] stock = Arrays.copyOf(state.stock, state.stock.length);
        int[] waste = Arrays.copyOf(state.waste, state.waste.length);
        int[] foundations = Arrays.copyOf(state.foundations, state.foundations.length);

        switch (move.kind) {
            case TABLEAU_TO_TABLEAU -> {
                int[][] removed = splitSuffix(faceUp[move.source], move.startIndex);
                faceUp[move.source] = removed[0];
                faceUp[move.destination] = append(faceUp[move.destination], removed[1]);
                flipIfNeeded(hidden, faceUp, move.source);
            }
            case WASTE_TO_TABLEAU -> {
                int card = waste[waste.length - 1];
                waste = Arrays.copyOf(waste, waste.length - 1);
                faceUp[move.destination] = append(faceUp[move.destination], new int[]{card});
            }
            case TABLEAU_TO_FOUNDATION -> {
                int[] column = faceUp[move.source];
                int card = column[column.length - 1];
                faceUp[move.source] = Arrays.copyOf(column, column.length - 1);
                foundations[CardCodec.suitIndex(card)] = CardCodec.rank(card);
                flipIfNeeded(hidden, faceUp, move.source);
            }
            case WASTE_TO_FOUNDATION -> {
                int card = waste[waste.length - 1];
                waste = Arrays.copyOf(waste, waste.length - 1);
                foundations[CardCodec.suitIndex(card)] = CardCodec.rank(card);
            }
            case FOUNDATION_TO_TABLEAU -> {
                foundations[move.foundationSuit]--;
                faceUp[move.destination] = append(faceUp[move.destination], new int[]{move.card});
            }
            case DRAW -> {
                if (stock.length == 0) {
                    stock = Arrays.copyOf(waste, waste.length);
                    waste = new int[0];
                }
                int count = Math.min(drawCount, stock.length);
                int[] drawn = Arrays.copyOf(stock, count);
                stock = Arrays.copyOfRange(stock, count, stock.length);
                waste = append(waste, drawn);
            }
        }

        NormalizeResult normalized = normalize(hidden, faceUp, stock, waste, foundations);
        return new AppliedMove(normalized.state(), normalized.autoMoves());
    }

    private static NormalizeResult normalize(int[][] hidden, int[][] faceUp, int[] stock, int[] waste, int[] foundations) {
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
        } while (changed);

        return new NormalizeResult(new KlondikeState(hidden, faceUp, stock, waste, foundations), autoMoves);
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

    private static void flipIfNeeded(int[][] hidden, int[][] faceUp, int column) {
        if (faceUp[column].length == 0 && hidden[column].length > 0) {
            int revealIndex = hidden[column].length - 1;
            int revealed = hidden[column][revealIndex];
            hidden[column] = Arrays.copyOf(hidden[column], revealIndex);
            faceUp[column] = new int[]{revealed};
        }
    }

    private static boolean isValidKlondikeRun(int[] cards, int startIndex) {
        for (int index = startIndex; index < cards.length - 1; index++) {
            if (!CardCodec.canBuildKlondike(cards[index + 1], cards[index])) {
                return false;
            }
        }
        return true;
    }

    private static int orderedRunLength(int[] faceUp) {
        if (faceUp.length == 0) {
            return 0;
        }
        int length = 1;
        for (int index = faceUp.length - 1; index > 0; index--) {
            if (!CardCodec.canBuildKlondike(faceUp[index], faceUp[index - 1])) {
                break;
            }
            length++;
        }
        return length;
    }

    private static int orderedRunLengthAfterAppend(int[] destination, int[] source, int startIndex) {
        int moving = source[startIndex];
        if (destination.length == 0) {
            return source.length - startIndex;
        }
        if (!CardCodec.canBuildKlondike(moving, destination[destination.length - 1])) {
            return source.length - startIndex;
        }
        int length = source.length - startIndex;
        int previous = moving;
        for (int index = destination.length - 1; index >= 0; index--) {
            if (!CardCodec.canBuildKlondike(previous, destination[index])) {
                break;
            }
            previous = destination[index];
            length++;
        }
        return length;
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

    private static int parseDrawCount(String header) {
        String normalized = stripBom(header).trim().toLowerCase();
        if (!normalized.startsWith("klondike")) {
            throw new IllegalArgumentException("Expected Klondike header, got " + header);
        }
        String[] parts = normalized.split(",", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Klondike header must be 'klondike,1' or 'klondike,3'");
        }
        int drawCount = Integer.parseInt(parts[1].trim());
        if (drawCount != 1 && drawCount != 3) {
            throw new IllegalArgumentException("Unsupported Klondike draw count: " + drawCount);
        }
        return drawCount;
    }

    private static void validateSingleDeck(int[][] hidden, int[][] faceUp, int[] stock) {
        boolean[] seen = new boolean[500];
        int total = 0;
        for (int[] column : hidden) {
            for (int card : column) {
                validateAndMark(card, seen);
                total++;
            }
        }
        for (int[] column : faceUp) {
            for (int card : column) {
                validateAndMark(card, seen);
                total++;
            }
        }
        for (int card : stock) {
            validateAndMark(card, seen);
            total++;
        }
        if (total != 52) {
            throw new IllegalArgumentException("Expected 52 cards, found " + total);
        }
    }

    private static void validateAndMark(int card, boolean[] seen) {
        if (card <= 0 || seen[card]) {
            throw new IllegalArgumentException("Invalid card set");
        }
        seen[card] = true;
    }

    private static String stripBom(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\ufeff') {
            return line.substring(1);
        }
        return line == null ? "" : line;
    }

    private record ParsedDeal(int drawCount, int[][] hidden, int[][] faceUp, int[] stock) {
    }

    private record Node(KlondikeState state, Node parent, Move move, List<Move> autoMoves, int depth, int priority) {
    }

    private record SolutionStep(Move move, boolean auto) {
    }

    private record ScoredMove(Move move, int score) {
    }

    private record AppliedMove(KlondikeState state, List<Move> autoMoves) {
    }

    private record NormalizeResult(KlondikeState state, List<Move> autoMoves) {
    }

    private record SolveOutcome(boolean solved, List<String> steps) {
    }

    private static final class KlondikeState {
        final int[][] hidden;
        final int[][] faceUp;
        final int[] stock;
        final int[] waste;
        final int[] foundations;

        KlondikeState(int[][] hidden, int[][] faceUp, int[] stock, int[] waste, int[] foundations) {
            this.hidden = hidden;
            this.faceUp = faceUp;
            this.stock = stock;
            this.waste = waste;
            this.foundations = foundations;
        }

        boolean isSolved() {
            int total = 0;
            for (int rank : foundations) {
                total += rank;
            }
            return total == 52;
        }

        int score(int depth) {
            int foundationCards = 0;
            for (int rank : foundations) {
                foundationCards += rank;
            }
            int hiddenCards = 0;
            int emptyColumns = 0;
            int orderedRuns = 0;
            for (int column = 0; column < TABLEAU_COUNT; column++) {
                hiddenCards += hidden[column].length;
                if (hidden[column].length == 0 && faceUp[column].length == 0) {
                    emptyColumns++;
                }
                orderedRuns += orderedRunLength(faceUp[column]);
            }
            return foundationCards * 240
                - hiddenCards * 45
                + emptyColumns * 70
                + orderedRuns * 8
                - stock.length * 3
                - waste.length * 2
                - depth;
        }

        String key() {
            String[] columns = new String[TABLEAU_COUNT];
            for (int index = 0; index < TABLEAU_COUNT; index++) {
                StringBuilder builder = new StringBuilder();
                for (int card : hidden[index]) {
                    builder.append(card).append(',');
                }
                builder.append('>');
                for (int card : faceUp[index]) {
                    builder.append(card).append(',');
                }
                columns[index] = builder.toString();
            }
            Arrays.sort(columns);

            StringBuilder builder = new StringBuilder(512);
            for (int foundation : foundations) {
                builder.append(foundation).append(',');
            }
            builder.append('|');
            for (int card : stock) {
                builder.append(card).append(',');
            }
            builder.append('|');
            for (int card : waste) {
                builder.append(card).append(',');
            }
            builder.append('|');
            for (String column : columns) {
                builder.append(column).append('|');
            }
            return builder.toString();
        }
    }

    private enum MoveKind {
        TABLEAU_TO_TABLEAU,
        WASTE_TO_TABLEAU,
        TABLEAU_TO_FOUNDATION,
        WASTE_TO_FOUNDATION,
        FOUNDATION_TO_TABLEAU,
        DRAW
    }

    private static final class Move {
        final MoveKind kind;
        final int source;
        final int destination;
        final int startIndex;
        final int count;
        final int card;
        final int foundationSuit;
        final boolean recycled;

        private Move(MoveKind kind, int source, int destination, int startIndex, int count, int card, int foundationSuit, boolean recycled) {
            this.kind = kind;
            this.source = source;
            this.destination = destination;
            this.startIndex = startIndex;
            this.count = count;
            this.card = card;
            this.foundationSuit = foundationSuit;
            this.recycled = recycled;
        }

        static Move tableauToTableau(int source, int destination, int startIndex, int count, int card) {
            return new Move(MoveKind.TABLEAU_TO_TABLEAU, source, destination, startIndex, count, card, -1, false);
        }

        static Move wasteToTableau(int card, int destination) {
            return new Move(MoveKind.WASTE_TO_TABLEAU, -1, destination, -1, 1, card, -1, false);
        }

        static Move tableauToFoundation(int source, int card) {
            return new Move(MoveKind.TABLEAU_TO_FOUNDATION, source, -1, -1, 1, card, CardCodec.suitIndex(card), false);
        }

        static Move wasteToFoundation(int card) {
            return new Move(MoveKind.WASTE_TO_FOUNDATION, -1, -1, -1, 1, card, CardCodec.suitIndex(card), false);
        }

        static Move foundationToTableau(int foundationSuit, int destination, int card) {
            return new Move(MoveKind.FOUNDATION_TO_TABLEAU, -1, destination, -1, 1, card, foundationSuit, false);
        }

        static Move draw(int count, boolean recycled) {
            return new Move(MoveKind.DRAW, -1, -1, -1, count, 0, -1, recycled);
        }

        String describe() {
            return switch (kind) {
                case TABLEAU_TO_TABLEAU -> "move " + count + " card" + (count == 1 ? "" : "s")
                    + ": Tableau[" + source + "] -> Tableau[" + destination + "]";
                case WASTE_TO_TABLEAU -> "move 1 card: Waste -> Tableau[" + destination + "]";
                case TABLEAU_TO_FOUNDATION -> "move 1 card: Tableau[" + source + "] -> Foundation[" + CardCodec.foundationLabel(foundationSuit) + "]";
                case WASTE_TO_FOUNDATION -> "move 1 card: Waste -> Foundation[" + CardCodec.foundationLabel(foundationSuit) + "]";
                case FOUNDATION_TO_TABLEAU -> "move 1 card: Foundation[" + CardCodec.foundationLabel(foundationSuit) + "] -> Tableau[" + destination + "]";
                case DRAW -> recycled
                    ? "recycle Waste back to Stock, then deal " + count + " card" + (count == 1 ? "" : "s")
                    : "deal next " + count + " card" + (count == 1 ? "" : "s") + " from Stock";
            };
        }
    }
}
