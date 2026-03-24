package com.solvitaire.rewrite;

/**
 * Readable shell for the original Spider search controller.
 *
 * <p>This type names the stateful fields that the old SpiderSolver kept as
 * globals. The runnable Spider-only extraction lives in
 * {@link SpiderOriginalSolver}; this controller remains as a compact field map.
 */
final class SpiderOriginalController {
    private final SpiderOriginalMutableState state;
    private final SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig;

    // Core runtime state mirrored from SpiderSolver / BaseSolver.
    private SpiderOriginalRuntimeState.SearchControl searchControl;
    private int recursionDepthLimit = 320;
    private int deepestVisitedDepth;
    private int duplicateBackoutCountdown = -1;

    SpiderOriginalController(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig
    ) {
        this.state = state;
        this.runtimeConfig = runtimeConfig;
        this.searchControl = SpiderOriginalRuntimeState.initialControl(runtimeConfig);
    }

    SpiderOriginalRuntimeState.SearchControl searchControl() {
        return this.searchControl;
    }

    long currentStateKey() {
        return this.state.stateKey();
    }

    int dealIndex() {
        return (50 - this.state.stockRemaining()) / SpiderOriginalMutableState.TABLEAU_COUNT;
    }

    boolean canDealRow() {
        return this.state.canDealRow();
    }

    boolean isSolved() {
        return this.state.completedRuns() == 8;
    }

    int recursionDepthLimit() {
        return this.recursionDepthLimit;
    }

    int deepestVisitedDepth() {
        return this.deepestVisitedDepth;
    }

    int duplicateBackoutCountdown() {
        return this.duplicateBackoutCountdown;
    }

    SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig() {
        return this.runtimeConfig;
    }

    void noteVisitedDepth(int depth) {
        if (depth > this.deepestVisitedDepth) {
            this.deepestVisitedDepth = depth;
        }
    }

    void setSearchControl(SpiderOriginalRuntimeState.SearchControl searchControl) {
        this.searchControl = searchControl;
    }

    void setDuplicateBackoutCountdown(int countdown) {
        this.duplicateBackoutCountdown = countdown;
    }

    void clearDuplicateBackoutCountdown() {
        this.duplicateBackoutCountdown = -1;
    }
}
