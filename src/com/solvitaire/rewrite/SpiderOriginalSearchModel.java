package com.solvitaire.rewrite;

import java.util.ArrayList;
import java.util.List;

/**
 * Readable companion for the original Spider search controller.
 *
 * <p>This class is not part of the runtime solver path. It exists so the old
 * decompiled fields in SpiderSolver can be read in terms of search budgets,
 * stage gates, and move buckets.
 */
final class SpiderOriginalSearchModel {
    private static final int[] NORMAL_STAGE_BASE = new int[]{30, 60, 75, 75, 30, 30, 30};
    private static final int[] QUICK_STAGE_BASE = new int[]{30, 60, 30, 30, 30, 30, 30};
    private static final int[] STAGE_FLOOR = new int[]{30, 60, 30, 30, 30, 30, 30};
    private static final double[] STAGE_BASE_SLOPE = new double[]{0.0, 0.0, -3.0, -2.0, 0.0, 0.0, 0.0};
    private static final int[] STAGE_GATE_BASE = new int[]{100, 150, 400, 400, 180, 500, 500};
    private static final double[] STAGE_GATE_SLOPE = new double[]{-50.0, -50.0, -60.0, -40.0, -3.0, -27.0, -9.0};
    private static final int MIN_STAGE_GATE = 30;
    private static final int[] MATCHING_DELTA_BY_SUIT_PROFILE = new int[]{-15, -4, -5, -5, -15};
    private static final int[] SUIT_COMPLETION_DELTA = new int[]{-30, -10, -20, -20, -30};
    private static final int[] QUICK_SUIT_COMPLETION_DELTA = new int[]{-10, -10, -10, -10, -10};

    private SpiderOriginalSearchModel() {
    }

    static SearchTuning tuningFor(int maxMoves, int suitCount) {
        int suitProfile = suitProfileIndex(suitCount);
        boolean quickMode = maxMoves < 999;
        return new SearchTuning(
            quickMode,
            !quickMode,
            MATCHING_DELTA_BY_SUIT_PROFILE[suitProfile],
            quickMode ? scaledCost(7, maxMoves, 80) : 7,
            quickMode ? scaledCost(13, maxMoves, 80) : 13,
            -15,
            quickMode ? scaledCost(27, maxMoves, 50) : 27,
            quickMode ? scaledCost(37, maxMoves, 50) : 37,
            quickMode ? QUICK_STAGE_BASE : NORMAL_STAGE_BASE,
            STAGE_FLOOR,
            STAGE_BASE_SLOPE,
            STAGE_GATE_BASE,
            STAGE_GATE_SLOPE,
            MIN_STAGE_GATE,
            quickMode ? QUICK_SUIT_COMPLETION_DELTA[suitProfile] : SUIT_COMPLETION_DELTA[suitProfile]
        );
    }

    static ExposePrelude exposePrelude(int maxMoves, int currentDepth) {
        if (maxMoves < 999) {
            return new ExposePrelude(false, 0, currentDepth, "move-limited quick mode skips expose prelude");
        }
        return new ExposePrelude(
            true,
            -300,
            currentDepth + 5,
            "original solver enters a short expose-only solve before normal search"
        );
    }

    static List<BucketDecision> orderedBuckets(SearchFrame frame, SearchTuning tuning) {
        List<BucketDecision> decisions = new ArrayList<>(11);
        decisions.add(exposeBucket(LegacyBucket.EXPOSE_MATCH, "exposematch", frame));
        decisions.add(exposeBucket(LegacyBucket.EXPOSE_ANY, "exposeany", frame));
        decisions.add(costedBucket(LegacyBucket.MATCHING, "matching", frame, tuning.matchingDelta()));
        decisions.add(preDealMatchDiffBucket(frame, tuning));
        decisions.add(fromSpaceBucket(frame, tuning));
        decisions.add(toSpaceBucket(frame, tuning));
        decisions.add(kingToSpaceBucket(frame, tuning));
        decisions.add(shiftBucket(frame, tuning, LegacyBucket.SHIFT, "shift"));
        decisions.add(dealBucket(frame));
        decisions.add(postDealMatchDiffBucket(frame, tuning));
        decisions.add(shiftBucket(frame, tuning, LegacyBucket.SHIFT_FOR_DEAL, "shiftfordeal"));
        return decisions;
    }

    static StageWindow stageWindow(
        SearchFrame frame,
        SearchTuning tuning,
        boolean completedSuitDuringDeal,
        int rewardedColumnsAfterDeal
    ) {
        int stageIndex = frame.progressIndex() - 1;
        if (stageIndex < 0 || stageIndex >= tuning.stageBase().length) {
            return new StageWindow(0, 0, frame.complexity(), false, "progress index is outside original stage tables");
        }

        int pressure = frame.sameSuitPressure();
        int delta = adjustLinear(
            tuning.stageBase()[stageIndex],
            tuning.stageFloor()[stageIndex],
            pressure,
            tuning.stageBaseSlope()[stageIndex]
        );
        if (frame.progressIndex() < 5) {
            if (completedSuitDuringDeal) {
                delta += tuning.suitCompletionDelta();
            }
            delta += rewardedColumnsAfterDeal * MATCHING_DELTA_BY_SUIT_PROFILE[suitProfileIndex(frame.suitCount())];
        }

        int enteredComplexity = frame.complexity() + delta;
        int gate = stageGate(frame, tuning, pressure + rewardedColumnsAfterDeal);
        boolean allowed = enteredComplexity <= -gate;
        return new StageWindow(delta, gate, enteredComplexity, allowed, allowed ? "stage gate passes" : "stage gate blocks recursion");
    }

    static int stageGate(SearchFrame frame, SearchTuning tuning, int pressure) {
        int stageIndex = frame.progressIndex() - 1;
        if (stageIndex < 0 || stageIndex >= tuning.stageGateBase().length) {
            return tuning.minStageGate();
        }
        int gate = (int) (tuning.stageGateBase()[stageIndex] + pressure * tuning.stageGateSlope()[stageIndex]);
        return Math.max(gate, tuning.minStageGate());
    }

    static int enteredComplexityOrBlocked(int currentComplexity, int delta) {
        int entered = currentComplexity + delta;
        return entered <= 0 ? entered : Integer.MAX_VALUE;
    }

    private static BucketDecision exposeBucket(LegacyBucket bucket, String originalName, SearchFrame frame) {
        if (frame.backout() >= 0) {
            return disabled(bucket, originalName, frame, "backout countdown is active");
        }
        if (frame.resolvingDealPreparation()) {
            return disabled(bucket, originalName, frame, "deal-prep recursion suppresses expose buckets");
        }
        if (!frame.exposeActive()) {
            return disabled(bucket, originalName, frame, "not inside expose-only branch");
        }
        return new BucketDecision(bucket, originalName, true, frame.complexity(), "enabled");
    }

    private static BucketDecision preDealMatchDiffBucket(SearchFrame frame, SearchTuning tuning) {
        if (tuning.quickMode()) {
            return disabled(LegacyBucket.MATCH_DIFF, "matchdiff", frame, "quick mode defers matchdiff until after deal");
        }
        return costedBucket(LegacyBucket.MATCH_DIFF, "matchdiff", frame, tuning.matchDiffDelta());
    }

    private static BucketDecision postDealMatchDiffBucket(SearchFrame frame, SearchTuning tuning) {
        if (!tuning.quickMode()) {
            return disabled(LegacyBucket.MATCH_DIFF_AFTER_DEAL, "matchdiff", frame, "normal mode already tried matchdiff before deal");
        }
        return costedBucket(LegacyBucket.MATCH_DIFF_AFTER_DEAL, "matchdiff", frame, tuning.matchDiffDelta());
    }

    private static BucketDecision fromSpaceBucket(SearchFrame frame, SearchTuning tuning) {
        if (frame.emptyColumns() > 0) {
            return disabled(LegacyBucket.FROM_SPACE, "fromspace", frame, "only used when there are no empty columns");
        }
        return costedBucket(LegacyBucket.FROM_SPACE, "fromspace", frame, tuning.fromSpaceDelta());
    }

    private static BucketDecision toSpaceBucket(SearchFrame frame, SearchTuning tuning) {
        if (frame.emptyColumns() == 0) {
            return disabled(LegacyBucket.TO_SPACE, "tospace", frame, "requires at least one empty column");
        }
        int delta = frame.emptyColumns() > 1 && !tuning.quickMode() ? 0 : tuning.toSpaceDelta();
        return costedBucket(LegacyBucket.TO_SPACE, "tospace", frame, delta);
    }

    private static BucketDecision kingToSpaceBucket(SearchFrame frame, SearchTuning tuning) {
        if (frame.emptyColumns() == 0) {
            return disabled(LegacyBucket.KING_TO_SPACE, "kingtospace", frame, "requires at least one empty column");
        }
        int delta = frame.emptyColumns() > 1 ? tuning.kingToSpaceDelta() : tuning.toSpaceDelta();
        return costedBucket(LegacyBucket.KING_TO_SPACE, "kingtospace", frame, delta);
    }

    private static BucketDecision shiftBucket(
        SearchFrame frame,
        SearchTuning tuning,
        LegacyBucket bucket,
        String originalName
    ) {
        if (bucket == LegacyBucket.SHIFT && frame.dealIndex() >= frame.maxDealIndex()) {
            return disabled(bucket, originalName, frame, "shift bucket is skipped once dealIndex reaches the current deal limit");
        }
        return costedBucket(bucket, originalName, frame, tuning.shiftDelta());
    }

    private static BucketDecision dealBucket(SearchFrame frame) {
        if (frame.backout() >= 0) {
            return disabled(LegacyBucket.DEAL, "deal", frame, "backout countdown is active");
        }
        if (frame.progressIndex() >= frame.maxProgressRows()) {
            return disabled(LegacyBucket.DEAL, "deal", frame, "all original progress rows were already explored");
        }
        return new BucketDecision(LegacyBucket.DEAL, "deal", true, frame.complexity(), "enabled");
    }

    private static BucketDecision costedBucket(
        LegacyBucket bucket,
        String originalName,
        SearchFrame frame,
        int delta
    ) {
        if (frame.backout() >= 0) {
            return disabled(bucket, originalName, frame, "backout countdown is active");
        }
        if (frame.resolvingDealPreparation()) {
            return disabled(bucket, originalName, frame, "deal-prep recursion suppresses this bucket");
        }
        int enteredComplexity = enteredComplexityOrBlocked(frame.complexity(), delta);
        if (enteredComplexity == Integer.MAX_VALUE) {
            return disabled(bucket, originalName, frame, "complexity gate blocks this bucket");
        }
        return new BucketDecision(bucket, originalName, true, enteredComplexity, "enabled");
    }

    private static BucketDecision disabled(
        LegacyBucket bucket,
        String originalName,
        SearchFrame frame,
        String reason
    ) {
        return new BucketDecision(bucket, originalName, false, frame.complexity(), reason);
    }

    private static int adjustLinear(int base, int limit, int count, double slope) {
        int adjusted = (int) (base + slope * count);
        if (slope > 0.0) {
            return Math.min(adjusted, limit);
        }
        if (slope < 0.0) {
            return Math.max(adjusted, limit);
        }
        return adjusted;
    }

    private static int scaledCost(int cost, int maxMoves, int denominatorPadding) {
        return cost * 200 / (maxMoves + denominatorPadding);
    }

    private static int suitProfileIndex(int suitCount) {
        if (suitCount <= 1) {
            return 1;
        }
        if (suitCount <= 2) {
            return 2;
        }
        return 4;
    }

    enum LegacyBucket {
        EXPOSE_MATCH,
        EXPOSE_ANY,
        MATCHING,
        MATCH_DIFF,
        FROM_SPACE,
        TO_SPACE,
        KING_TO_SPACE,
        SHIFT,
        DEAL,
        MATCH_DIFF_AFTER_DEAL,
        SHIFT_FOR_DEAL
    }

    record SearchTuning(
        boolean quickMode,
        boolean exposePreludeEnabled,
        int matchingDelta,
        int fromSpaceDelta,
        int toSpaceDelta,
        int kingToSpaceDelta,
        int matchDiffDelta,
        int shiftDelta,
        int[] stageBase,
        int[] stageFloor,
        double[] stageBaseSlope,
        int[] stageGateBase,
        double[] stageGateSlope,
        int minStageGate,
        int suitCompletionDelta
    ) {
    }

    record SearchFrame(
        int complexity,
        int backout,
        int depth,
        int dealIndex,
        int progressIndex,
        int maxDealIndex,
        int maxProgressRows,
        int emptyColumns,
        int suitCount,
        boolean exposeActive,
        boolean resolvingDealPreparation,
        int sameSuitStacks,
        int matchDiffCount
    ) {
        int sameSuitPressure() {
            return this.sameSuitStacks - this.matchDiffCount / 2;
        }
    }

    record BucketDecision(
        LegacyBucket bucket,
        String originalName,
        boolean enabled,
        int enteredComplexity,
        String reason
    ) {
    }

    record StageWindow(
        int complexityDelta,
        int gateThreshold,
        int enteredComplexity,
        boolean allowed,
        String reason
    ) {
    }

    record ExposePrelude(
        boolean enabled,
        int complexityAdjustment,
        int targetDepth,
        String reason
    ) {
    }
}
