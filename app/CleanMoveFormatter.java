package com.solvitaire.app;

import java.util.ArrayList;
import java.util.List;

final class CleanMoveFormatter {
    List<String> formatSteps(SolverContext context, int[] moves) {
        List<String> steps = new ArrayList<>(moves.length);
        int stepIndex = 0;
        for (int move : moves) {
            int flags = move >> 24;
            if ((flags & 4) != 0) {
                continue;
            }
            steps.add(String.format("%3d.\t %s", stepIndex++, formatMove(context, move)));
        }
        return steps;
    }

    private String formatMove(SolverContext context, int move) {
        int flags = move >> 24;
        Move decodedMove = new Move(context, move, flags);
        if ((flags & 8) != 0) {
            return describeSpecialMove(context, decodedMove);
        }

        StringBuilder description = new StringBuilder();
        description.append("move ")
            .append(decodedMove.i)
            .append(decodedMove.i == 1 ? " card: " : " cards: ")
            .append(describeStack(decodedMove.g))
            .append(" -> ")
            .append(describeStack(decodedMove.e));
        if (decodedMove.p) {
            description.append(" (split)");
        }
        if (decodedMove.o) {
            description.append(" (auto)");
        }
        return description.toString();
    }

    private String describeSpecialMove(SolverContext context, Move decodedMove) {
        StringBuilder description = new StringBuilder();
        switch (context.h) {
            case 1 -> {
                if (decodedMove.i == 1) {
                    description.append("recycle Waste back to Stock, then deal ")
                        .append(decodedMove.m)
                        .append(decodedMove.m == 1 ? " card" : " cards");
                } else {
                    int dealCount = decodedMove.m <= 0 ? 1 : decodedMove.m;
                    if (dealCount == 1) {
                        description.append("deal next card from Stock");
                    } else {
                        description.append("deal ")
                            .append(dealCount)
                            .append(" cards from Stock");
                    }
                }
            }
            case 2 -> description.append("deal a new row from Stock to all tableau columns");
            case 4, 5 -> description.append("special move: ")
                .append(describeStack(decodedMove.g))
                .append(" -> ")
                .append(describeStack(decodedMove.e));
            default -> description.append("special move");
        }
        if (decodedMove.o) {
            description.append(" (auto)");
        }
        return description.toString();
    }

    private String describeStack(CardStack stack) {
        if (stack == null) {
            return "none";
        }
        if ("Foundation".equals(stack.group.name) && stack.foundationSuit > 0) {
            return "Foundation[" + suitLabel(stack.foundationSuit) + "]";
        }
        if (stack.group.stackCount <= 1) {
            return stack.group.name;
        }
        return stack.group.name + "[" + stack.stackIndex + "]";
    }

    private String suitLabel(int suitId) {
        return switch (suitId) {
            case 1 -> "S";
            case 2 -> "H";
            case 3 -> "D";
            case 4 -> "C";
            default -> Integer.toString(suitId);
        };
    }
}