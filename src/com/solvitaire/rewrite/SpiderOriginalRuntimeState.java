package com.solvitaire.rewrite;

/**
 * Readable runtime model for the original Spider search controller.
 *
 * <p>This is the "named fields" counterpart to the old SpiderSolver globals:
 * {@code Q, D, v, Z, aa, ab, ac, ad, ae, af, aj}. The rewrite can carry this
 * state directly instead of passing anonymous ints around.
 */
final class SpiderOriginalRuntimeState {
    private static final int MAX_REAL_DEAL_ROWS = 5;
    private static final int MAX_PROGRESS_ROWS = 7;

    private SpiderOriginalRuntimeState() {
    }

    static RuntimeConfig unlimitedSearchConfig(int suitCount) {
        return new RuntimeConfig(
            SpiderOriginalSearchModel.tuningFor(999, suitCount),
            suitCount,
            MAX_REAL_DEAL_ROWS,
            MAX_PROGRESS_ROWS
        );
    }

    static SearchControl initialControl(RuntimeConfig config) {
        return new SearchControl(
            0,
            -1,
            config.maxDealIndex(),
            false,
            false,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0
        );
    }

    static SearchControl applyBucket(
        SearchControl control,
        SpiderOriginalSearchModel.LegacyBucket bucket,
        int emptyColumns,
        RuntimeConfig config
    ) {
        int enteredComplexity = SpiderOriginalSearchModel.enteredComplexityOrBlocked(
            control.complexity(),
            bucketDelta(bucket, emptyColumns, config.tuning())
        );
        if (enteredComplexity == Integer.MAX_VALUE) {
            return null;
        }

        int matchDiffMoveCount = control.matchDiffMoveCount();
        int fromSpaceMoveCount = control.fromSpaceMoveCount();
        int toSpaceMoveCount = control.toSpaceMoveCount();
        int kingToSpaceMoveCount = control.kingToSpaceMoveCount();
        int shiftMoveCount = control.shiftMoveCount();
        int matchingPressure = control.stableColumnCount();
        switch (bucket) {
            case MATCHING -> matchingPressure++;
            case MATCH_DIFF, MATCH_DIFF_AFTER_DEAL -> matchDiffMoveCount++;
            case FROM_SPACE -> fromSpaceMoveCount++;
            case TO_SPACE -> toSpaceMoveCount++;
            case KING_TO_SPACE -> kingToSpaceMoveCount++;
            case SHIFT, SHIFT_FOR_DEAL -> shiftMoveCount++;
            default -> {
            }
        }

        return new SearchControl(
            enteredComplexity,
            control.backoutCountdown(),
            control.maxDealIndex(),
            control.exposeActive(),
            isDealPreparationBucket(bucket),
            matchingPressure,
            matchDiffMoveCount,
            fromSpaceMoveCount,
            toSpaceMoveCount,
            kingToSpaceMoveCount,
            shiftMoveCount,
            control.completedSuitCount(),
            control.readCardCredit()
        );
    }

    static SearchControl applySuitCompletionReward(SearchControl control, RuntimeConfig config) {
        return new SearchControl(
            control.complexity() + config.tuning().suitCompletionDelta(),
            control.backoutCountdown(),
            control.maxDealIndex(),
            control.exposeActive(),
            control.resolvingDealPreparation(),
            control.stableColumnCount(),
            control.matchDiffMoveCount(),
            control.fromSpaceMoveCount(),
            control.toSpaceMoveCount(),
            control.kingToSpaceMoveCount(),
            control.shiftMoveCount(),
            control.completedSuitCount() + 1,
            control.readCardCredit() + 100
        );
    }

    static SearchControl applyDealStage(
        SearchControl control,
        int depth,
        int dealIndex,
        int progressIndex,
        int emptyColumns,
        int dealRewardColumns,
        boolean completedSuitDuringDeal,
        RuntimeConfig config
    ) {
        SpiderOriginalSearchModel.SearchFrame frame = new SpiderOriginalSearchModel.SearchFrame(
            control.complexity(),
            control.backoutCountdown(),
            depth,
            dealIndex,
            progressIndex,
            control.maxDealIndex(),
            config.maxProgressRows(),
            emptyColumns,
            config.suitCount(),
            control.exposeActive(),
            control.resolvingDealPreparation(),
            control.stableColumnCount(),
            control.matchDiffMoveCount()
        );
        SpiderOriginalSearchModel.StageWindow stageWindow = SpiderOriginalSearchModel.stageWindow(
            frame,
            config.tuning(),
            completedSuitDuringDeal,
            dealRewardColumns
        );
        if (!stageWindow.allowed()) {
            return null;
        }

        return new SearchControl(
            stageWindow.enteredComplexity(),
            control.backoutCountdown(),
            control.maxDealIndex(),
            false,
            false,
            control.stableColumnCount() + dealRewardColumns,
            control.matchDiffMoveCount(),
            control.fromSpaceMoveCount(),
            control.toSpaceMoveCount(),
            control.kingToSpaceMoveCount(),
            control.shiftMoveCount(),
            control.completedSuitCount() + (completedSuitDuringDeal ? 1 : 0),
            control.readCardCredit()
        );
    }

    private static int bucketDelta(
        SpiderOriginalSearchModel.LegacyBucket bucket,
        int emptyColumns,
        SpiderOriginalSearchModel.SearchTuning tuning
    ) {
        return switch (bucket) {
            case MATCHING -> tuning.matchingDelta();
            case MATCH_DIFF, MATCH_DIFF_AFTER_DEAL -> tuning.matchDiffDelta();
            case FROM_SPACE -> tuning.fromSpaceDelta();
            case TO_SPACE -> emptyColumns > 1 && !tuning.quickMode() ? 0 : tuning.toSpaceDelta();
            case KING_TO_SPACE -> emptyColumns > 1 ? tuning.kingToSpaceDelta() : tuning.toSpaceDelta();
            case SHIFT, SHIFT_FOR_DEAL -> tuning.shiftDelta();
            case EXPOSE_MATCH, EXPOSE_ANY, DEAL -> 0;
        };
    }

    private static boolean isDealPreparationBucket(SpiderOriginalSearchModel.LegacyBucket bucket) {
        return bucket == SpiderOriginalSearchModel.LegacyBucket.DEAL;
    }

    record RuntimeConfig(
        SpiderOriginalSearchModel.SearchTuning tuning,
        int suitCount,
        int maxDealIndex,
        int maxProgressRows
    ) {
    }

    record SearchControl(
        int complexity,
        int backoutCountdown,
        int maxDealIndex,
        boolean exposeActive,
        boolean resolvingDealPreparation,
        int stableColumnCount,
        int matchDiffMoveCount,
        int fromSpaceMoveCount,
        int toSpaceMoveCount,
        int kingToSpaceMoveCount,
        int shiftMoveCount,
        int completedSuitCount,
        int readCardCredit
    ) {
        SearchControl withComplexity(int complexity) {
            return new SearchControl(
                complexity,
                this.backoutCountdown,
                this.maxDealIndex,
                this.exposeActive,
                this.resolvingDealPreparation,
                this.stableColumnCount,
                this.matchDiffMoveCount,
                this.fromSpaceMoveCount,
                this.toSpaceMoveCount,
                this.kingToSpaceMoveCount,
                this.shiftMoveCount,
                this.completedSuitCount,
                this.readCardCredit
            );
        }

        SearchControl withExposeActive(boolean exposeActive) {
            return new SearchControl(
                this.complexity,
                this.backoutCountdown,
                this.maxDealIndex,
                exposeActive,
                this.resolvingDealPreparation,
                this.stableColumnCount,
                this.matchDiffMoveCount,
                this.fromSpaceMoveCount,
                this.toSpaceMoveCount,
                this.kingToSpaceMoveCount,
                this.shiftMoveCount,
                this.completedSuitCount,
                this.readCardCredit
            );
        }

        SearchControl withBackoutCountdown(int backoutCountdown) {
            return new SearchControl(
                this.complexity,
                backoutCountdown,
                this.maxDealIndex,
                this.exposeActive,
                this.resolvingDealPreparation,
                this.stableColumnCount,
                this.matchDiffMoveCount,
                this.fromSpaceMoveCount,
                this.toSpaceMoveCount,
                this.kingToSpaceMoveCount,
                this.shiftMoveCount,
                this.completedSuitCount,
                this.readCardCredit
            );
        }
    }
}
