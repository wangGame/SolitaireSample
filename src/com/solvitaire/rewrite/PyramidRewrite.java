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

final class PyramidRewrite {
    private static final int POSITION_COUNT = 28;
    private static final int[] ROW_START = {0, 1, 3, 6, 10, 15, 21};
    private static final int[] ROW_OF = new int[POSITION_COUNT];
    private static final int[] COL_OF = new int[POSITION_COUNT];
    private static final int[] LEFT_CHILD = new int[POSITION_COUNT];
    private static final int[] RIGHT_CHILD = new int[POSITION_COUNT];
    private static final int ALL_REMOVED_MASK = (1 << POSITION_COUNT) - 1;

    static {
        Arrays.fill(LEFT_CHILD, -1);
        Arrays.fill(RIGHT_CHILD, -1);
        for (int row = 0; row < 7; row++) {
            for (int col = 0; col <= row; col++) {
                int index = ROW_START[row] + col;
                ROW_OF[index] = row;
                COL_OF[index] = col;
                if (row < 6) {
                    LEFT_CHILD[index] = ROW_START[row + 1] + col;
                    RIGHT_CHILD[index] = ROW_START[row + 1] + col + 1;
                }
            }
        }
    }

    private PyramidRewrite() {
    }

    static RewriteResult solve(Path inputPath) throws IOException {
        ParsedDeal deal = parse(inputPath);
        SolveOutcome outcome = search(deal);
        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(outputPath, "pyramid", outcome.solved, outcome.steps);
        return new RewriteResult(outcome.solved, "Pyramid", outcome.steps, outputPath);
    }

    private static ParsedDeal parse(Path inputPath) throws IOException {
        List<String> normalized = normalize(inputPath);
        if (normalized.size() != 9) {
            throw new IllegalArgumentException("Pyramid input must have 8 data rows after the header: " + inputPath);
        }

        int[] pyramidCards = new int[POSITION_COUNT];
        for (int row = 0; row < 7; row++) {
            String[] tokens = normalized.get(row + 1).split(",", -1);
            for (int col = 0; col <= row; col++) {
                pyramidCards[ROW_START[row] + col] = CardCodec.parse(tokens[col]);
            }
        }

        String[] deckTokens = normalized.get(8).split(",", -1);
        List<Integer> deck = new ArrayList<>(24);
        for (String token : deckTokens) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                deck.add(CardCodec.parse(trimmed));
            }
        }
        if (deck.size() != 24) {
            throw new IllegalArgumentException("Pyramid deck must contain 24 cards: " + inputPath);
        }

        validateUniqueCards(pyramidCards, deck);
        return new ParsedDeal(pyramidCards, toIntArray(deck));
    }

    private static SolveOutcome search(ParsedDeal deal) {
        State initialState = State.initial(deal.deckCards());
        PriorityQueue<Node> frontier = new PriorityQueue<>((left, right) -> {
            int byPriority = Integer.compare(right.priority, left.priority);
            if (byPriority != 0) {
                return byPriority;
            }
            return Integer.compare(left.depth, right.depth);
        });
        Map<String, Integer> bestDepthByKey = new HashMap<>();

        Node root = new Node(initialState, null, null, 0, score(initialState, deal.pyramidCards(), 0));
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

            List<Move> moves = generateMoves(deal.pyramidCards(), node.state);
            for (Move move : moves) {
                State nextState = applyMove(node.state, move);
                int nextDepth = node.depth + 1;
                String nextKey = nextState.key();
                Integer bestDepth = bestDepthByKey.get(nextKey);
                if (bestDepth != null && bestDepth <= nextDepth) {
                    continue;
                }
                bestDepthByKey.put(nextKey, nextDepth);
                frontier.add(new Node(nextState, node, move, nextDepth, score(nextState, deal.pyramidCards(), nextDepth)));
            }
        }

        return new SolveOutcome(false, List.of("No solution found."));
    }

    private static List<Move> generateMoves(int[] pyramidCards, State state) {
        List<ScoredMove> scored = new ArrayList<>();
        List<Integer> exposed = exposedPositions(state.removedMask);

        for (int position : exposed) {
            int card = pyramidCards[position];
            if (CardCodec.rank(card) == 13) {
                scored.add(new ScoredMove(new Move(Kind.REMOVE_KING, Slot.pyramid(position), null, card, 0), 200));
            }
        }

        int stockTop = state.stockTop();
        if (stockTop > 0 && CardCodec.rank(stockTop) == 13) {
            scored.add(new ScoredMove(new Move(Kind.REMOVE_KING, Slot.stock(), null, stockTop, 0), 180));
        }
        int wasteTop = state.wasteTop();
        if (wasteTop > 0 && CardCodec.rank(wasteTop) == 13) {
            scored.add(new ScoredMove(new Move(Kind.REMOVE_KING, Slot.waste(), null, wasteTop, 0), 175));
        }

        for (int left = 0; left < exposed.size(); left++) {
            for (int right = left + 1; right < exposed.size(); right++) {
                int firstPos = exposed.get(left);
                int secondPos = exposed.get(right);
                int firstCard = pyramidCards[firstPos];
                int secondCard = pyramidCards[secondPos];
                if (CardCodec.rank(firstCard) + CardCodec.rank(secondCard) == 13) {
                    scored.add(new ScoredMove(
                        new Move(Kind.REMOVE_PAIR, Slot.pyramid(firstPos), Slot.pyramid(secondPos), firstCard, secondCard),
                        210
                    ));
                }
            }
        }

        for (int position : exposed) {
            int card = pyramidCards[position];
            if (stockTop > 0 && CardCodec.rank(card) + CardCodec.rank(stockTop) == 13) {
                scored.add(new ScoredMove(new Move(Kind.REMOVE_PAIR, Slot.pyramid(position), Slot.stock(), card, stockTop), 205));
            }
            if (wasteTop > 0 && CardCodec.rank(card) + CardCodec.rank(wasteTop) == 13) {
                scored.add(new ScoredMove(new Move(Kind.REMOVE_PAIR, Slot.pyramid(position), Slot.waste(), card, wasteTop), 203));
            }
        }

        if (stockTop > 0 && wasteTop > 0 && CardCodec.rank(stockTop) + CardCodec.rank(wasteTop) == 13) {
            scored.add(new ScoredMove(new Move(Kind.REMOVE_PAIR, Slot.stock(), Slot.waste(), stockTop, wasteTop), 190));
        }

        if (stockTop > 0) {
            scored.add(new ScoredMove(new Move(Kind.DRAW, Slot.stock(), Slot.waste(), stockTop, 0), 30));
        } else if (state.wasteSize > 0 && state.redealsUsed < 2) {
            scored.add(new ScoredMove(new Move(Kind.REDEAL, Slot.waste(), Slot.stock(), 0, 0), 15));
        }

        scored.sort((left, right) -> Integer.compare(right.score, left.score));
        List<Move> moves = new ArrayList<>(scored.size());
        for (ScoredMove move : scored) {
            moves.add(move.move);
        }
        return moves;
    }

    private static State applyMove(State state, Move move) {
        int[] stock = Arrays.copyOf(state.stock, state.stock.length);
        int[] waste = Arrays.copyOf(state.waste, state.waste.length);
        int stockSize = state.stockSize;
        int wasteSize = state.wasteSize;
        int removedMask = state.removedMask;
        int redealsUsed = state.redealsUsed;

        switch (move.kind) {
            case REMOVE_KING -> {
                switch (move.first.type) {
                    case PYRAMID -> removedMask |= 1 << move.first.index;
                    case STOCK -> stockSize--;
                    case WASTE -> wasteSize--;
                }
            }
            case REMOVE_PAIR -> {
                PairState pairState = removeSlot(move.first, stockSize, wasteSize, removedMask);
                stockSize = pairState.stockSize;
                wasteSize = pairState.wasteSize;
                removedMask = pairState.removedMask;
                pairState = removeSlot(move.second, stockSize, wasteSize, removedMask);
                stockSize = pairState.stockSize;
                wasteSize = pairState.wasteSize;
                removedMask = pairState.removedMask;
            }
            case DRAW -> {
                int drawnCard = stock[stockSize - 1];
                stockSize--;
                waste[wasteSize++] = drawnCard;
            }
            case REDEAL -> {
                int newSize = wasteSize;
                for (int index = 0; index < newSize; index++) {
                    stock[index] = waste[newSize - 1 - index];
                }
                stockSize = newSize;
                wasteSize = 0;
                redealsUsed++;
            }
        }

        return new State(removedMask, stock, stockSize, waste, wasteSize, redealsUsed);
    }

    private static PairState removeSlot(Slot slot, int stockSize, int wasteSize, int removedMask) {
        return switch (slot.type) {
            case PYRAMID -> new PairState(stockSize, wasteSize, removedMask | (1 << slot.index));
            case STOCK -> new PairState(stockSize - 1, wasteSize, removedMask);
            case WASTE -> new PairState(stockSize, wasteSize - 1, removedMask);
        };
    }

    private static int score(State state, int[] pyramidCards, int depth) {
        int removed = Integer.bitCount(state.removedMask);
        int exposed = exposedPositions(state.removedMask).size();
        int kingTargets = 0;
        for (int position : exposedPositions(state.removedMask)) {
            if (CardCodec.rank(pyramidCards[position]) == 13) {
                kingTargets++;
            }
        }
        return removed * 120 + exposed * 12 + kingTargets * 20 - state.stockSize * 2 - state.wasteSize * 3 - state.redealsUsed * 25 - depth;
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
        List<Integer> positions = new ArrayList<>(7);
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

    private static void validateUniqueCards(int[] pyramidCards, List<Integer> deck) {
        boolean[] seen = new boolean[500];
        int total = 0;
        for (int card : pyramidCards) {
            if (card <= 0 || seen[card]) {
                throw new IllegalArgumentException("Invalid pyramid card set");
            }
            seen[card] = true;
            total++;
        }
        for (int card : deck) {
            if (card <= 0 || seen[card]) {
                throw new IllegalArgumentException("Invalid pyramid deck set");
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
        REMOVE_KING,
        REMOVE_PAIR,
        DRAW,
        REDEAL
    }

    private enum SlotType {
        PYRAMID,
        STOCK,
        WASTE
    }

    private static final class Slot {
        final SlotType type;
        final int index;

        private Slot(SlotType type, int index) {
            this.type = type;
            this.index = index;
        }

        static Slot pyramid(int index) {
            return new Slot(SlotType.PYRAMID, index);
        }

        static Slot stock() {
            return new Slot(SlotType.STOCK, -1);
        }

        static Slot waste() {
            return new Slot(SlotType.WASTE, -1);
        }

        String label() {
            return switch (this.type) {
                case PYRAMID -> "Row " + ROW_OF[this.index] + "[" + COL_OF[this.index] + "]";
                case STOCK -> "Stock";
                case WASTE -> "Waste";
            };
        }
    }

    private static final class Move {
        final Kind kind;
        final Slot first;
        final Slot second;
        final int firstCard;
        final int secondCard;

        Move(Kind kind, Slot first, Slot second, int firstCard, int secondCard) {
            this.kind = kind;
            this.first = first;
            this.second = second;
            this.firstCard = firstCard;
            this.secondCard = secondCard;
        }

        String describe() {
            return switch (this.kind) {
                case REMOVE_KING -> "remove " + CardCodec.format(this.firstCard) + " from " + this.first.label();
                case REMOVE_PAIR -> "remove " + CardCodec.format(this.firstCard) + " from " + this.first.label()
                    + " and " + CardCodec.format(this.secondCard) + " from " + this.second.label();
                case DRAW -> "draw " + CardCodec.format(this.firstCard) + ": Stock -> Waste";
                case REDEAL -> "recycle Waste back to Stock";
            };
        }
    }

    private static final class State {
        final int removedMask;
        final int[] stock;
        final int stockSize;
        final int[] waste;
        final int wasteSize;
        final int redealsUsed;

        State(int removedMask, int[] stock, int stockSize, int[] waste, int wasteSize, int redealsUsed) {
            this.removedMask = removedMask;
            this.stock = stock;
            this.stockSize = stockSize;
            this.waste = waste;
            this.wasteSize = wasteSize;
            this.redealsUsed = redealsUsed;
        }

        static State initial(int[] deckCards) {
            int[] stock = new int[24];
            for (int index = 0; index < deckCards.length; index++) {
                stock[deckCards.length - 1 - index] = deckCards[index];
            }
            return new State(0, stock, deckCards.length, new int[24], 0, 0);
        }

        int stockTop() {
            return this.stockSize == 0 ? 0 : this.stock[this.stockSize - 1];
        }

        int wasteTop() {
            return this.wasteSize == 0 ? 0 : this.waste[this.wasteSize - 1];
        }

        String key() {
            StringBuilder builder = new StringBuilder(160);
            builder.append(this.removedMask).append('|').append(this.redealsUsed).append('|').append(this.stockSize).append('|');
            for (int index = 0; index < this.stockSize; index++) {
                builder.append(this.stock[index]).append(',');
            }
            builder.append('|').append(this.wasteSize).append('|');
            for (int index = 0; index < this.wasteSize; index++) {
                builder.append(this.waste[index]).append(',');
            }
            return builder.toString();
        }
    }

    private record ParsedDeal(int[] pyramidCards, int[] deckCards) {
    }

    private record PairState(int stockSize, int wasteSize, int removedMask) {
    }

    private record ScoredMove(Move move, int score) {
    }

    private record Node(State state, Node parent, Move move, int depth, int priority) {
    }

    private record SolveOutcome(boolean solved, List<String> steps) {
    }
}
