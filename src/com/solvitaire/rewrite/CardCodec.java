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

    static int suitIndex(int cardId) {
        return suit(cardId) - 1;
    }

    static boolean isRed(int cardId) {
        int suit = suit(cardId);
        return suit == 2 || suit == 3;
    }

    static boolean sameColor(int left, int right) {
        return isRed(left) == isRed(right);
    }

    static boolean sameSuit(int left, int right) {
        return suit(left) == suit(right);
    }

    static boolean descendingByOne(int upperCard, int lowerCard) {
        return upperCard > 0 && lowerCard > 0 && rank(upperCard) == rank(lowerCard) + 1;
    }

    static boolean canBuildKlondike(int movingCard, int destinationCard) {
        return movingCard > 0
            && destinationCard > 0
            && descendingByOne(destinationCard, movingCard)
            && !sameColor(movingCard, destinationCard);
    }

    static boolean canBuildSpider(int movingCard, int destinationCard) {
        return movingCard > 0
            && destinationCard > 0
            && descendingByOne(destinationCard, movingCard);
    }

    static boolean sameSuitDescending(int upperCard, int lowerCard) {
        return upperCard > 0
            && lowerCard > 0
            && sameSuit(upperCard, lowerCard)
            && descendingByOne(upperCard, lowerCard);
    }

    static boolean adjacentForTriPeaks(int left, int right) {
        int leftRank = rank(left) - 1;
        int rightRank = rank(right) - 1;
        return leftRank == (rightRank + 1) % 13 || rightRank == (leftRank + 1) % 13;
    }

    static String foundationLabel(int suitIndex) {
        return switch (suitIndex) {
            case 0 -> "S";
            case 1 -> "H";
            case 2 -> "D";
            case 3 -> "C";
            default -> throw new IllegalArgumentException("Invalid suit index: " + suitIndex);
        };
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
