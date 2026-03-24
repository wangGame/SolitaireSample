package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class SpiderOriginalDealParser {
    private static final int TABLEAU_COUNT = 10;

    private SpiderOriginalDealParser() {
    }

    static SpiderOriginalParsedDeal parse(Path inputPath) throws IOException {
        List<String> lines = normalize(inputPath);
        if (lines.size() != 8) {
            throw new IllegalArgumentException("Spider input must contain header, 6 tableau rows and stock row: " + inputPath);
        }
        if (!stripBom(lines.get(0)).trim().equalsIgnoreCase("spider")) {
            throw new IllegalArgumentException("Expected spider header: " + inputPath);
        }

        List<Integer>[] columns = new ArrayList[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            columns[column] = new ArrayList<>(column < 4 ? 6 : 5);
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

        String[] shortRow = splitCards(lines.get(6));
        if (shortRow.length != 4) {
            throw new IllegalArgumentException("Spider short row must contain 4 cards: " + inputPath);
        }
        for (int column = 0; column < shortRow.length; column++) {
            columns[column].add(CardCodec.parse(shortRow[column]));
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

        validateDeck(hidden, faceUp, stock);
        return new SpiderOriginalParsedDeal(hidden, faceUp, stock);
    }

    private static List<String> normalize(Path inputPath) throws IOException {
        List<String> rawLines = Files.readAllLines(inputPath, StandardCharsets.UTF_8);
        List<String> lines = new ArrayList<>(rawLines.size());
        for (String rawLine : rawLines) {
            String line = stripBom(rawLine).trim();
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static String[] splitCards(String line) {
        String normalized = line == null ? "" : line.replace(',', ' ').trim();
        String[] rawTokens = normalized.split("\\s+");
        List<String> tokens = new ArrayList<>(rawTokens.length);
        for (String rawToken : rawTokens) {
            String token = rawToken.trim();
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens.toArray(String[]::new);
    }

    private static void validateDeck(int[][] hidden, int[][] faceUp, int[] stock) {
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

        int usedSuitCount = 0;
        int copiesPerRankPerSuit = -1;
        for (int suit = 1; suit <= 4; suit++) {
            int suitCopies = 0;
            for (int rank = 1; rank <= 13; rank++) {
                int count = counts[suit * 100 + rank];
                if (rank == 1) {
                    suitCopies = count;
                } else if (count != suitCopies) {
                    throw new IllegalArgumentException("Invalid Spider deck composition");
                }
            }
            if (suitCopies == 0) {
                continue;
            }
            usedSuitCount++;
            if (copiesPerRankPerSuit < 0) {
                copiesPerRankPerSuit = suitCopies;
            } else if (copiesPerRankPerSuit != suitCopies) {
                throw new IllegalArgumentException("Invalid Spider deck composition");
            }
        }

        if (usedSuitCount != 1 && usedSuitCount != 2 && usedSuitCount != 4) {
            throw new IllegalArgumentException("Invalid Spider deck composition");
        }
        if (copiesPerRankPerSuit * usedSuitCount != 8) {
            throw new IllegalArgumentException("Invalid Spider deck composition");
        }

        for (int rank = 1; rank <= 13; rank++) {
            int rankTotal = 0;
            for (int suit = 1; suit <= 4; suit++) {
                rankTotal += counts[suit * 100 + rank];
            }
            if (rankTotal != 8) {
                throw new IllegalArgumentException("Invalid Spider deck composition");
            }
        }
    }

    private static String stripBom(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\ufeff') {
            return line.substring(1);
        }
        return line == null ? "" : line;
    }
}
