package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

final class TriPeaksRewrite {
    private static final int POSITION_COUNT = 28;
    private static final int[] ROW_OF = new int[POSITION_COUNT];
    private static final int[] DISPLAY_COL = new int[POSITION_COUNT];
    private static final int[] LEFT_CHILD = new int[POSITION_COUNT];
    private static final int[] RIGHT_CHILD = new int[POSITION_COUNT];
    private static final int ALL_REMOVED_MASK = (1 << POSITION_COUNT) - 1;

    static {
        Arrays.fill(LEFT_CHILD, -1);
        Arrays.fill(RIGHT_CHILD, -1);
        int[][] rowColumns = {
            {0, 3, 6},
            {0, 1, 3, 4, 6, 7},
            {0, 1, 2, 3, 4, 5, 6, 7, 8},
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9}
        };
        int[][] indexByRowCol = new int[4][10];
        for (int[] row : indexByRowCol) {
            Arrays.fill(row, -1);
        }
        int index = 0;
        for (int row = 0; row < rowColumns.length; row++) {
            for (int column : rowColumns[row]) {
                ROW_OF[index] = row;
                DISPLAY_COL[index] = column;
                indexByRowCol[row][column] = index;
                index++;
            }
        }
        for (int position = 0; position < POSITION_COUNT; position++) {
            int row = ROW_OF[position];
            int column = DISPLAY_COL[position];
            if (row < 3) {
                LEFT_CHILD[position] = indexByRowCol[row + 1][column];
                RIGHT_CHILD[position] = indexByRowCol[row + 1][column + 1];
            }
        }
    }

    private TriPeaksRewrite() {
    }

    static RewriteResult solve(Path inputPath) throws IOException {
        ParsedDeal deal = parse(inputPath);
        SolveOutcome outcome = search(deal);
        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(outputPath, "tripeaks", outcome.solved, outcome.steps);
        return new RewriteResult(outcome.solved, "TriPeaks", outcome.steps, outputPath);
    }

    private static ParsedDeal parse(Path inputPath) throws IOException {
        List<String> normalized = normalize(inputPath);
        if (normalized.size() != 6) {
            throw new IllegalArgumentException("TriPeaks input must have 5 data rows after the header: " + inputPath);
        }

        int[] board = new int[POSITION_COUNT];
        int index = 0;
        int[] rowWidths = {3, 6, 9, 10};
        for (int row = 0; row < rowWidths.length; row++) {
            String[] tokens = normalized.get(row + 1).split(",", -1);
            for (int item = 0; item < rowWidths[row]; item++) {
                board[index++] = CardCodec.parse(tokens[item].trim());
            }
        }

        List<Integer> deck = new ArrayList<>(24);
        for (String token : normalized.get(5).split(",", -1)) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                deck.add(CardCodec.parse(trimmed));
            }
        }
        if (deck.size() != 24) {
            throw new IllegalArgumentException("TriPeaks deck must contain 24 cards: " + inputPath);
        }

        validateUniqueCards(board, deck);
        return new ParsedDeal(board, toIntArray(deck));
    }

    private static SolveOutcome search(ParsedDeal deal) {
        State initialState = new State(0, 1, deal.deckCards()[0]);
        PriorityQueue<Node> frontier = new PriorityQueue<>((left, right) -> {
            int byPriority = Integer.compare(right.priority, left.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(left.depth, right.depth);
        });
        Map<String, Integer> bestDepthByKey = new HashMap<>();

        Node root = new Node(initialState, null, null, 0, score(initialState, 24));
        frontier.add(root);
        bestDepthByKey.put(initialState.key(), 0);

        while (!frontier.isEmpty()) {
            Node node = frontier.poll();
            Integer knownDepth = bestDepthByKey.get(node.state.key());
            if (knownDepth != null && node.depth > knownDepth) {
                continue;
            }
            if (node.state.removedMask == ALL_REMOVED_MASK) {
                return new SolveOutcome(true, reconstruct(node));
            }

            for (Move move : generateMoves(deal.boardCards(), deal.deckCards(), node.state)) {
                State nextState = applyMove(deal.deckCards(), node.state, move);
                int nextDepth = node.depth + 1;
                String nextKey = nextState.key();
                Integer bestDepth = bestDepthByKey.get(nextKey);
                if (bestDepth != null && bestDepth <= nextDepth) {
                    continue;
                }
                bestDepthByKey.put(nextKey, nextDepth);
                frontier.add(new Node(nextState, node, move, nextDepth, score(nextState, deal.deckCards().length)));
            }
        }

        return new SolveOutcome(false, List.of("No solution found."));
    }

    private static List<Move> generateMoves(int[] boardCards, int[] deckCards, State state) {
        List<ScoredMove> scored = new ArrayList<>();
        for (int position : exposedPositions(state.removedMask)) {
            int card = boardCards[position];
            if (CardCodec.adjacentForTriPeaks(card, state.wasteTop)) {
                scored.add(new ScoredMove(new Move(Kind.TAKE, position, card), 200));
            }
        }
        if (state.stockIndex < deckCards.length) {
            scored.add(new ScoredMove(new Move(Kind.DRAW, -1, deckCards[state.stockIndex]), 30));
        }
        scored.sort((left, right) -> Integer.compare(right.score, left.score));
        List<Move> moves = new ArrayList<>(scored.size());
        for (ScoredMove move : scored) {
            moves.add(move.move);
        }
        return moves;
    }

    private static State applyMove(int[] deckCards, State state, Move move) {
        return switch (move.kind) {
            case TAKE -> new State(state.removedMask | (1 << move.position), state.stockIndex, move.card);
            case DRAW -> new State(state.removedMask, state.stockIndex + 1, deckCards[state.stockIndex]);
        };
    }

    private static int score(State state, int deckLength) {
        int removed = Integer.bitCount(state.removedMask);
        int exposed = exposedPositions(state.removedMask).size();
        int remainingStock = deckLength - state.stockIndex;
        return removed * 120 + exposed * 15 - remainingStock * 5;
    }

    private static List<String> reconstruct(Node node) {
        List<Move> reverse = new ArrayList<>();
        Node cursor = node;
        while (cursor.parent != null) {
            reverse.add(cursor.move);
            cursor = cursor.parent;
        }
        List<String> steps = new ArrayList<>(reverse.size());
        for (int index = reverse.size() - 1; index >= 0; index--) {
            steps.add(String.format("%3d.\t %s", reverse.size() - 1 - index, reverse.get(index).describe()));
        }
        return steps;
    }

    private static List<Integer> exposedPositions(int removedMask) {
        List<Integer> positions = new ArrayList<>(10);
        for (int position = 0; position < POSITION_COUNT; position++) {
            if ((removedMask & (1 << position)) != 0) {
                continue;
            }
            int leftChild = LEFT_CHILD[position];
            int rightChild = RIGHT_CHILD[position];
            boolean covered = (leftChild >= 0 && (removedMask & (1 << leftChild)) == 0)
                || (rightChild >= 0 && (removedMask & (1 << rightChild)) == 0);
            if (!covered) {
                positions.add(position);
            }
        }
        return positions;
    }

    private static List<String> normalize(Path inputPath) throws IOException {
        List<String> raw = Files.readAllLines(inputPath, StandardCharsets.UTF_8);
        List<String> normalized = new ArrayList<>();
        for (String line : raw) {
            String value = line == null ? "" : line.trim();
            if (!value.isEmpty() && !value.startsWith("#")) {
                if (value.charAt(0) == '\ufeff') {
                    value = value.substring(1);
                }
                normalized.add(value);
            }
        }
        return normalized;
    }

    private static void validateUniqueCards(int[] boardCards, List<Integer> deck) {
        boolean[] seen = new boolean[500];
        int total = 0;
        for (int card : boardCards) {
            if (card <= 0 || seen[card]) {
                throw new IllegalArgumentException("Invalid TriPeaks board set");
            }
            seen[card] = true;
            total++;
        }
        for (int card : deck) {
            if (card <= 0 || seen[card]) {
                throw new IllegalArgumentException("Invalid TriPeaks deck set");
            }
            seen[card] = true;
            total++;
        }
        if (total != 52) {
            throw new IllegalArgumentException("Expected 52 cards, found " + total);
        }
    }

    private static int[] toIntArray(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int index = 0; index < values.size(); index++) {
            result[index] = values.get(index);
        }
        return result;
    }

    private enum Kind {
        TAKE,
        DRAW
    }

    private static final class Move {
        final Kind kind;
        final int position;
        final int card;

        Move(Kind kind, int position, int card) {
            this.kind = kind;
            this.position = position;
            this.card = card;
        }

        String describe() {
            return switch (this.kind) {
                case TAKE -> "move " + CardCodec.format(this.card) + " from Row " + ROW_OF[this.position] + "[" + DISPLAY_COL[this.position] + "] -> Waste";
                case DRAW -> "draw " + CardCodec.format(this.card) + ": Stock -> Waste";
            };
        }
    }

    private record State(int removedMask, int stockIndex, int wasteTop) {
        String key() {
            return this.removedMask + "|" + this.stockIndex + "|" + this.wasteTop;
        }
    }

    private record ParsedDeal(int[] boardCards, int[] deckCards) {
    }

    private record ScoredMove(Move move, int score) {
    }

    private record Node(State state, Node parent, Move move, int depth, int priority) {
    }

    private record SolveOutcome(boolean solved, List<String> steps) {
    }
}
