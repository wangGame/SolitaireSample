package com.solvitaire.rewrite;

import java.util.Locale;

final class CardCodec {
    private CardCodec() {
    }

    static int parse(String token) {
        String value = normalize(token);
        if (value.isEmpty() || value.equals("0") || value.equals("--") || value.equals("?") || value.equals("??")) {
            return 0;
        }
        if (value.length() != 2 && value.length() != 3) {
            throw new IllegalArgumentException("Invalid card token: " + token);
        }

        String rankToken = value.substring(0, value.length() - 1);
        char suitToken = value.charAt(value.length() - 1);
        return suitBase(suitToken) + rankValue(rankToken);
    }

    static String format(int cardId) {
        if (cardId <= 0) {
            return "--";
        }
        return rankText(rank(cardId)) + suitText(suit(cardId));
    }

    static int rank(int cardId) {
        return cardId % 100;
    }

    static int suit(int cardId) {
        return cardId / 100;
    }

    static boolean adjacentForTriPeaks(int left, int right) {
        int leftRank = rank(left) - 1;
        int rightRank = rank(right) - 1;
        return leftRank == (rightRank + 1) % 13 || rightRank == (leftRank + 1) % 13;
    }

    private static String normalize(String token) {
        String trimmed = token == null ? "" : token.trim();
        if (!trimmed.isEmpty() && trimmed.charAt(0) == '\ufeff') {
            trimmed = trimmed.substring(1);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private static int rankValue(String token) {
        return switch (token) {
            case "a" -> 1;
            case "j" -> 11;
            case "q" -> 12;
            case "k" -> 13;
            case "10" -> 10;
            default -> {
                if (token.length() == 1 && token.charAt(0) >= '2' && token.charAt(0) <= '9') {
                    yield token.charAt(0) - '0';
                }
                throw new IllegalArgumentException("Invalid rank token: " + token);
            }
        };
    }

    private static int suitBase(char suitToken) {
        return switch (suitToken) {
            case 's' -> 100;
            case 'h' -> 200;
            case 'd' -> 300;
            case 'c' -> 400;
            default -> throw new IllegalArgumentException("Invalid suit token: " + suitToken);
        };
    }

    private static String rankText(int rank) {
        return switch (rank) {
            case 1 -> "A";
            case 11 -> "J";
            case 12 -> "Q";
            case 13 -> "K";
            default -> Integer.toString(rank);
        };
    }

    private static String suitText(int suit) {
        return switch (suit) {
            case 1 -> "s";
            case 2 -> "h";
            case 3 -> "d";
            case 4 -> "c";
            default -> throw new IllegalArgumentException("Invalid suit: " + suit);
        };
    }
}