package com.solvitaire.app;

enum CleanVariant {
    KLONDIKE(1, "klondike", "Klondike"),
    SPIDER(2, "spider", "Spider"),
    FREECELL(3, "freecell", "FreeCell"),
    PYRAMID(4, "pyramid", "Pyramid"),
    TRIPEAKS(5, "tripeaks", "TriPeaks");

    private final int solverId;
    private final String slug;
    private final String displayName;

    CleanVariant(int solverId, String slug, String displayName) {
        this.solverId = solverId;
        this.slug = slug;
        this.displayName = displayName;
    }

    int solverId() {
        return this.solverId;
    }

    String slug() {
        return this.slug;
    }

    String displayName() {
        return this.displayName;
    }

    static CleanVariant detect(String headerLine) {
        String normalized = normalizeHeader(headerLine);
        int commaIndex = normalized.indexOf(',');
        String slug = commaIndex >= 0 ? normalized.substring(0, commaIndex) : normalized;
        for (CleanVariant variant : values()) {
            if (variant.slug.equals(slug)) {
                return variant;
            }
        }
        throw new IllegalArgumentException("Unsupported solver variant in input file: " + headerLine);
    }

    BaseSolver createSolver(SolverContext context) {
        return switch (this) {
            case KLONDIKE -> new KlondikeSolver(context);
            case SPIDER -> new SpiderSolver(context);
            case FREECELL -> new FreeCellSolver(context);
            case PYRAMID -> new PyramidSolver(context);
            case TRIPEAKS -> new TriPeaksSolver(context);
        };
    }

    GameState allocateState(SolverContext context) {
        return switch (this) {
            case KLONDIKE -> allocateKlondikeState(context);
            case SPIDER -> allocateSpiderState(context);
            case FREECELL -> allocateFreeCellState(context);
            case PYRAMID -> allocatePyramidState(context);
            case TRIPEAKS -> allocateTriPeaksState(context);
        };
    }

    void configureBridge(SolverBridge bridge) {
        switch (this) {
            case KLONDIKE -> {
                bridge.h = 1;
                bridge.i = 2;
            }
            case SPIDER -> bridge.h = 1;
            case PYRAMID, TRIPEAKS -> {
                bridge.h = 7;
                bridge.i = 8;
            }
            case FREECELL -> {
            }
        }
    }

    private static String normalizeHeader(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\ufeff') {
            return line.substring(1).trim().toLowerCase();
        }
        return line == null ? "" : line.trim().toLowerCase();
    }

    private static GameState allocateKlondikeState(SolverContext context) {
        GameState state = new GameState();
        state.stackGroups[0] = new StackGroup(context, "Tableau", 0, 7, 1, 9);
        state.stackGroups[1] = new StackGroup(context, "Stock", 1, 1, 1, 258);
        state.stackGroups[2] = new StackGroup(context, "Waste", 2, 1, 1, 18);
        state.stackGroups[3] = new StackGroup(context, "Foundation", 3, 4, 1, 2);
        for (int index = 0; index < 4; index++) {
            state.stackGroups[3].stacks[index].foundationSuit = -1;
        }
        return state;
    }

    private static GameState allocateSpiderState(SolverContext context) {
        GameState state = new GameState();
        state.stackGroups[0] = new StackGroup(context, "Tableau", 0, 10, 7, 1);
        state.stackGroups[1] = new StackGroup(context, "Stock", 1, 1, 1, 2);
        state.stackGroups[2] = new StackGroup(context, "Completed", 2, 8, 0, 66);
        return state;
    }

    private static GameState allocateFreeCellState(SolverContext context) {
        GameState state = new GameState();
        state.stackGroups[0] = new StackGroup(context, "Tableau", 0, 8, 7, 9);
        state.stackGroups[1] = new StackGroup(context, "FreeCell", 1, 4, 1, 2);
        state.stackGroups[2] = new StackGroup(context, "Foundation", 2, 4, 1, 2);
        state.stackGroups[2].stacks[0].foundationSuit = 2;
        state.stackGroups[2].stacks[1].foundationSuit = 4;
        state.stackGroups[2].stacks[2].foundationSuit = 3;
        state.stackGroups[2].stacks[3].foundationSuit = 1;
        return state;
    }

    private static GameState allocatePyramidState(SolverContext context) {
        GameState state = new GameState();
        state.stackGroups[0] = new StackGroup(context, "Row 0", 0, 1, 1, 34);
        state.stackGroups[1] = new StackGroup(context, "Row 1", 1, 2, 1, 34);
        state.stackGroups[2] = new StackGroup(context, "Row 2", 2, 3, 1, 34);
        state.stackGroups[3] = new StackGroup(context, "Row 3", 3, 4, 1, 34);
        state.stackGroups[4] = new StackGroup(context, "Row 4", 4, 5, 1, 34);
        state.stackGroups[5] = new StackGroup(context, "Row 5", 5, 6, 1, 34);
        state.stackGroups[6] = new StackGroup(context, "Row 6", 6, 7, 1, 34);
        state.stackGroups[7] = new StackGroup(context, "Stock", 7, 2, 1, 2);
        state.stackGroups[8] = new StackGroup(context, "Waste", 8, 2, 1, 2);
        state.stackGroups[7].stacks[1].lockKnownState();
        state.stackGroups[8].stacks[1].lockKnownState();
        return state;
    }

    private static GameState allocateTriPeaksState(SolverContext context) {
        GameState state = new GameState();
        state.stackGroups[0] = new StackGroup(context, "Row 0", 0, 7, 1, 34);
        state.stackGroups[1] = new StackGroup(context, "Row 1", 1, 8, 1, 34);
        state.stackGroups[2] = new StackGroup(context, "Row 2", 2, 9, 1, 34);
        state.stackGroups[3] = new StackGroup(context, "Row 3", 3, 10, 1, 34);
        state.stackGroups[7] = new StackGroup(context, "Stock", 7, 1, 1, 2);
        state.stackGroups[8] = new StackGroup(context, "Waste", 8, 1, 1, 2);
        state.stackGroups[0].stacks[1].lockKnownState();
        state.stackGroups[0].stacks[2].lockKnownState();
        state.stackGroups[0].stacks[4].lockKnownState();
        state.stackGroups[0].stacks[5].lockKnownState();
        state.stackGroups[1].stacks[2].lockKnownState();
        state.stackGroups[1].stacks[5].lockKnownState();
        return state;
    }
}