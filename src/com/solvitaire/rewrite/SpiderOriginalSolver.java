package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

final class SpiderOriginalSolver {
    private static final int TABLEAU_COUNT = 10;
    private static final int MAX_SEARCH_DEPTH = 320;
    private static final int MAX_VISITS = intSetting("spider.original.maxVisits", 20_000_000);
    private static final long TIME_BUDGET_NANOS = secondsSetting("spider.original.timeBudgetSeconds", 20L);
    private static final int SEARCH_CREDIT_LIMIT = 2000;
    private static final int SEARCH_CREDIT_STEP = 30;
    private static final int HASH_BUCKET_COUNT = 10;
    private static final int HASH_BUCKET_DEPTH_DIVISOR = 200;
    private static final int HASH_COMPLEXITY_TOLERANCE = 50;
    private static final int HASH_BUCKET_LIMIT = computeHashBucketLimit();
    private static final int UNKNOWN_CARD = 0;

    private SpiderOriginalSolver() {
    }

    private static int intSetting(String key, int fallback) {
        String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long secondsSetting(String key, long fallbackSeconds) {
        String raw = System.getProperty(key);
        if (raw == null || raw.isBlank()) {
            return fallbackSeconds * 1_000_000_000L;
        }
        try {
            return Long.parseLong(raw.trim()) * 1_000_000_000L;
        } catch (NumberFormatException ignored) {
            return fallbackSeconds * 1_000_000_000L;
        }
    }

    private static int computeHashBucketLimit() {
        long maxHeap = Runtime.getRuntime().maxMemory();
        if (maxHeap > 8_000_000_000L) {
            return 0x200000;
        }
        if (maxHeap > 4_000_000_000L) {
            return 0x180000;
        }
        if (maxHeap > 2_000_000_000L) {
            return 786_432;
        }
        if (maxHeap > 1_000_000_000L) {
            return 393_216;
        }
        if (maxHeap > 500_000_000L) {
            return 196_608;
        }
        if (maxHeap > 250_000_000L) {
            return 98_304;
        }
        return 65_536;
    }

    static RewriteResult solve(Path inputPath) throws IOException {
        SpiderOriginalParsedDeal deal = SpiderOriginalDealParser.parse(inputPath);
        SearchResult result = search(deal);
        Path outputPath = outputPathFor(inputPath);
        RewriteOutputs.write(
            outputPath,
            "spider-original",
            result.solved(),
            result.steps(),
            List.of("search_path=legacy-ordered-dfs")
        );
        return new RewriteResult(result.solved(), "SpiderOriginal", result.steps(), outputPath);
    }

    static List<String> traceOriginalPath(Path inputPath, Path solutionPath) throws IOException {
        SpiderOriginalParsedDeal deal = SpiderOriginalDealParser.parse(inputPath);
        SpiderOriginalMutableState state = new SpiderOriginalMutableState(deal);
        List<String> rawTokens = readSolutionTokens(solutionPath);
        List<String> lines = new ArrayList<>();
        for (int stepIndex = 0; stepIndex < rawTokens.size(); stepIndex++) {
            OriginalMove expected = parseOriginalMove(rawTokens.get(stepIndex));
            List<Move> legalMoves = orderedMovesForTrace(state);
            Move matched = findMatchingMove(legalMoves, expected);
            if (matched == null) {
                lines.add("Mismatch at step " + stepIndex + ": expected " + expected.describe());
                lines.add("State: stock=" + state.stockRemaining()
                    + " completed=" + state.completedRuns()
                    + " dealIndex=" + dealIndex(state)
                    + " progressIndex=" + state.progressIndex());
                lines.addAll(describeState(state));
                lines.addAll(describeExpectedMoveDiagnostics(state, expected));
                lines.add("Legal moves:");
                for (Move legalMove : legalMoves) {
                    lines.add("  " + legalMove.mode() + " -> " + legalMove.describe());
                }
                return lines;
            }

            lines.add(String.format("%3d ok  %s  via %s", stepIndex, expected.describe(), matched.mode()));
            applyOriginalMoveForTrace(state, matched);
        }
        lines.add("Matched all " + rawTokens.size() + " original moves.");
        return lines;
    }

    static RewriteResult solveFromOriginalPrefix(Path inputPath, Path solutionPath, int prefixSteps) throws IOException {
        SpiderOriginalParsedDeal deal = SpiderOriginalDealParser.parse(inputPath);
        SpiderOriginalMutableState state = new SpiderOriginalMutableState(deal);
        int suitCount = inferSuitCount(deal);
        List<String> rawTokens = readSolutionTokens(solutionPath);
        List<SolutionStep> prefixPath = new ArrayList<>();
        int stepsToApply = Math.min(prefixSteps, rawTokens.size());
        for (int stepIndex = 0; stepIndex < stepsToApply; stepIndex++) {
            OriginalMove expected = parseOriginalMove(rawTokens.get(stepIndex));
            List<Move> legalMoves = orderedMovesForTrace(state);
            Move matched = findMatchingMove(legalMoves, expected);
            if (matched == null) {
                throw new IllegalArgumentException("Prefix diverged at step " + stepIndex + ": " + expected.describe());
            }
            int completedRunsBefore = state.completedRuns();
            prefixPath.add(new SolutionStep(matched, false));
            applyOriginalMoveForTrace(state, matched);
            for (int runIndex = completedRunsBefore; runIndex < state.completedRuns(); runIndex++) {
                prefixPath.add(new SolutionStep(Move.removeCompleted(runIndex), true));
            }
        }

        SearchResult result = searchFromPrefix(deal, state, stepsToApply, suitCount, prefixPath);
        return new RewriteResult(result.solved(), "SpiderOriginalPrefix", result.steps(), null);
    }

    static List<String> debugMovesFromOriginalPrefix(Path inputPath, Path solutionPath, int prefixSteps) throws IOException {
        SpiderOriginalParsedDeal deal = SpiderOriginalDealParser.parse(inputPath);
        SpiderOriginalMutableState state = new SpiderOriginalMutableState(deal);
        int suitCount = inferSuitCount(deal);
        List<String> rawTokens = readSolutionTokens(solutionPath);
        List<SolutionStep> prefixPath = new ArrayList<>();
        int stepsToApply = Math.min(prefixSteps, rawTokens.size());
        for (int stepIndex = 0; stepIndex < stepsToApply; stepIndex++) {
            OriginalMove expected = parseOriginalMove(rawTokens.get(stepIndex));
            List<Move> legalMoves = orderedMovesForTrace(state);
            Move matched = findMatchingMove(legalMoves, expected);
            if (matched == null) {
                throw new IllegalArgumentException("Prefix diverged at step " + stepIndex + ": " + expected.describe());
            }
            int completedRunsBefore = state.completedRuns();
            prefixPath.add(new SolutionStep(matched, false));
            applyOriginalMoveForTrace(state, matched);
            for (int runIndex = completedRunsBefore; runIndex < state.completedRuns(); runIndex++) {
                prefixPath.add(new SolutionStep(Move.removeCompleted(runIndex), true));
            }
        }
        List<String> lines = new ArrayList<>();
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig =
            SpiderOriginalRuntimeState.unlimitedSearchConfig(suitCount);
        SpiderOriginalRuntimeState.SearchControl baseControl =
            SpiderOriginalRuntimeState.initialControl(runtimeConfig);
        ReplayResult replayResult =
            replayPrefixControl(deal, prefixPath, baseControl, runtimeConfig);
        if (replayResult.control() != null) {
            lines.add(describeControl(replayResult.control()));
            lines.addAll(describeBucketDecisions(state, replayResult.control(), runtimeConfig));
        } else {
            lines.add("CONTROL replay_failed_at=" + replayResult.failedStepIndex()
                + " move=" + replayResult.failedMoveDescription());
        }
        lines.addAll(debugMoves(state));
        return lines;
    }

    private static Path outputPathFor(Path inputPath) {
        String fileName = inputPath.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        String baseName = dotIndex >= 0 ? fileName.substring(0, dotIndex) : fileName;
        String extension = dotIndex >= 0 ? fileName.substring(dotIndex) : ".txt";
        return inputPath.resolveSibling(baseName + "_spider_original_solution" + extension);
    }

    private static List<String> readSolutionTokens(Path solutionPath) throws IOException {
        String content = Files.readString(solutionPath, StandardCharsets.UTF_8).trim();
        List<String> tokens = new ArrayList<>();
        if (content.isEmpty()) {
            return tokens;
        }
        for (String part : content.split(",")) {
            String token = part.trim();
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static SearchResult search(SpiderOriginalParsedDeal deal) {
        return search(new SpiderOriginalMutableState(deal), 0, inferSuitCount(deal), List.of());
    }

    private static SearchResult searchFromPrefix(
        SpiderOriginalParsedDeal deal,
        SpiderOriginalMutableState state,
        int initialDepth,
        int suitCount,
        List<SolutionStep> prefixPath
    ) {
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig =
            SpiderOriginalRuntimeState.unlimitedSearchConfig(suitCount);
        SearchBudget budget = new SearchBudget(System.nanoTime() + TIME_BUDGET_NANOS, MAX_VISITS);
        SearchTracker tracker = new SearchTracker();
        List<SolutionStep> lastPath = new ArrayList<>(prefixPath);

        for (int searchCredit = 0; searchCredit > -SEARCH_CREDIT_LIMIT && !budget.outOfTime(); searchCredit -= SEARCH_CREDIT_STEP) {
            SearchDeduper deduper = new SearchDeduper();
            SearchSession session = new SearchSession();
            List<SolutionStep> path = new ArrayList<>(prefixPath);
            lastPath = path;
            SpiderOriginalRuntimeState.SearchControl baseControl =
                SpiderOriginalRuntimeState.initialControl(runtimeConfig).withComplexity(searchCredit);
            ReplayResult replayResult =
                replayPrefixControl(deal, prefixPath, baseControl, runtimeConfig);
            SpiderOriginalRuntimeState.SearchControl initialControl = replayResult.control();
            if (initialControl == null) {
                continue;
            }

            boolean stopped = search(
                state,
                initialControl,
                runtimeConfig,
                deduper,
                tracker,
                path,
                initialDepth,
                MAX_SEARCH_DEPTH,
                budget,
                session
            );
            if (stopped) {
                break;
            }
        }

        return tracker.hasBest()
            ? new SearchResult(true, render(tracker.bestSteps()))
            : new SearchResult(false, render(lastPath));
    }

    private static SearchResult search(
        SpiderOriginalMutableState state,
        int initialDepth,
        int suitCount,
        List<SolutionStep> prefixPath
    ) {
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig =
            SpiderOriginalRuntimeState.unlimitedSearchConfig(suitCount);
        SearchBudget budget = new SearchBudget(System.nanoTime() + TIME_BUDGET_NANOS, MAX_VISITS);
        SearchTracker tracker = new SearchTracker();
        List<SolutionStep> lastPath = new ArrayList<>(prefixPath);

        for (int searchCredit = 0; searchCredit > -SEARCH_CREDIT_LIMIT && !budget.outOfTime(); searchCredit -= SEARCH_CREDIT_STEP) {
            SearchDeduper deduper = new SearchDeduper();
            SearchSession session = new SearchSession();
            List<SolutionStep> path = new ArrayList<>(prefixPath);
            lastPath = path;
            SpiderOriginalRuntimeState.SearchControl initialControl =
                SpiderOriginalRuntimeState.initialControl(runtimeConfig).withComplexity(searchCredit);

            SpiderOriginalSearchModel.ExposePrelude exposePrelude =
                SpiderOriginalSearchModel.exposePrelude(999, 0);
            if (exposePrelude.enabled()) {
                SpiderOriginalRuntimeState.SearchControl exposeControl =
                    initialControl
                        .withComplexity(searchCredit + exposePrelude.complexityAdjustment())
                        .withExposeActive(true);
                if (search(
                    state,
                    exposeControl,
                    runtimeConfig,
                    deduper,
                    tracker,
                    path,
                    initialDepth,
                    initialDepth + exposePrelude.targetDepth(),
                    budget,
                    session
                )) {
                    break;
                }
            }

            boolean stopped = search(
                state,
                initialControl,
                runtimeConfig,
                deduper,
                tracker,
                path,
                initialDepth,
                MAX_SEARCH_DEPTH,
                budget,
                session
            );
            if (stopped) {
                break;
            }
        }

        return tracker.hasBest()
            ? new SearchResult(true, render(tracker.bestSteps()))
            : new SearchResult(false, render(lastPath));
    }

    private static ReplayResult replayPrefixControl(
        SpiderOriginalParsedDeal deal,
        List<SolutionStep> prefixPath,
        SpiderOriginalRuntimeState.SearchControl baseControl,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig
    ) {
        SpiderOriginalMutableState replayState = new SpiderOriginalMutableState(deal);
        SpiderOriginalRuntimeState.SearchControl control = baseControl;
        int depth = 0;
        int stepIndex = 0;
        for (SolutionStep step : prefixPath) {
            if (step.auto()) {
                stepIndex++;
                continue;
            }
            Move move = step.move();
            int emptyColumnsBefore = replayState.emptyColumnCount();
            int completedRunsBefore = replayState.completedRuns();
            applyMove(replayState, move);
            control = advanceControl(
                replayState,
                control,
                runtimeConfig,
                move,
                depth,
                depth + 1,
                emptyColumnsBefore,
                completedRunsBefore
            );
            if (control == null) {
                return new ReplayResult(null, stepIndex, move.describe());
            }
            int completedRunsAfter = replayState.completedRuns();
            if (move.mode() != null
                && (move.mode() == MoveMode.MATCHING || move.mode() == MoveMode.FROM_SPACE)
                && completedRunsAfter > completedRunsBefore) {
                control = SpiderOriginalRuntimeState.applySuitCompletionReward(control, runtimeConfig);
            }
            if (replayState.hasPendingReveal()) {
                replayState.resolvePendingReveals();
            }
            depth++;
            stepIndex++;
        }
        return new ReplayResult(control, -1, "");
    }

    static List<String> debugRootMoves(Path inputPath) throws IOException {
        SpiderOriginalParsedDeal deal = SpiderOriginalDealParser.parse(inputPath);
        SpiderOriginalMutableState state = new SpiderOriginalMutableState(deal);
        return debugMoves(state);
    }

    private static List<String> debugMoves(SpiderOriginalMutableState state) {
        List<String> lines = new ArrayList<>();
        lines.addAll(describeColumnRuns(state));
        ColumnProfile[] profiles = buildProfiles(state);
        for (MoveMode mode : new MoveMode[]{
            MoveMode.MATCHING,
            MoveMode.MATCH_DIFF,
            MoveMode.FROM_SPACE,
            MoveMode.TO_SPACE,
            MoveMode.KING_TO_SPACE,
            MoveMode.SHIFT,
            MoveMode.TO_SPACE_FOR_DEAL,
            MoveMode.TO_SPACE_SINGLE,
            MoveMode.SHIFT_FOR_DEAL
        }) {
            List<Move> moves = generateMoves(profiles, mode);
            if (moves.isEmpty()) {
                continue;
            }
            lines.add(mode.name());
            for (Move move : moves) {
                lines.add("  " + move.describe() + " preserve=" + move.preserveRun());
            }
        }
        if (state.canDealRow()) {
            lines.add(MoveMode.DEAL_ROW.name());
            lines.add("  " + Move.dealRow().describe());
        }
        return lines;
    }

    private static String describeControl(SpiderOriginalRuntimeState.SearchControl control) {
        return "CONTROL"
            + " complexity=" + control.complexity()
            + " backout=" + control.backoutCountdown()
            + " maxDeal=" + control.maxDealIndex()
            + " expose=" + control.exposeActive()
            + " dealPrep=" + control.resolvingDealPreparation()
            + " stable=" + control.stableColumnCount()
            + " matchDiff=" + control.matchDiffMoveCount()
            + " fromSpace=" + control.fromSpaceMoveCount()
            + " toSpace=" + control.toSpaceMoveCount()
            + " kingToSpace=" + control.kingToSpaceMoveCount()
            + " shift=" + control.shiftMoveCount()
            + " completed=" + control.completedSuitCount()
            + " readCredit=" + control.readCardCredit();
    }

    private static List<String> describeBucketDecisions(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig
    ) {
        List<String> lines = new ArrayList<>();
        SpiderOriginalSearchModel.SearchFrame frame = new SpiderOriginalSearchModel.SearchFrame(
            control.complexity(),
            control.backoutCountdown(),
            0,
            dealIndex(state),
            state.progressIndex(),
            control.maxDealIndex(),
            runtimeConfig.maxProgressRows(),
            state.emptyColumnCount(),
            runtimeConfig.suitCount(),
            control.exposeActive(),
            control.resolvingDealPreparation(),
            control.stableColumnCount(),
            control.matchDiffMoveCount()
        );
        for (SpiderOriginalSearchModel.BucketDecision decision
            : SpiderOriginalSearchModel.orderedBuckets(frame, runtimeConfig.tuning())) {
            lines.add("BUCKET " + decision.originalName()
                + " enabled=" + decision.enabled()
                + " entered=" + decision.enteredComplexity()
                + " reason=" + decision.reason());
        }
        return lines;
    }

    private static List<String> describeColumnRuns(SpiderOriginalMutableState state) {
        List<String> lines = new ArrayList<>();
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            StringBuilder line = new StringBuilder();
            line.append("COL ").append(column)
                .append(" hidden=").append(state.hiddenLength(column))
                .append(" visible=").append(state.visibleLength(column))
                .append(" runs=");
            for (int runIndex = 0; runIndex < state.visibleRunCount(column); runIndex++) {
                if (runIndex > 0) {
                    line.append("|");
                }
                int start = state.visibleRunStart(column, runIndex);
                int length = state.visibleRunLength(column, runIndex);
                boolean flagged = state.visibleRunFlag(column, runIndex);
                line.append(length).append(flagged ? "f" : "n").append(":");
                for (int index = 0; index < length; index++) {
                    if (index > 0) {
                        line.append("+");
                    }
                    line.append(CardCodec.format(state.cardAt(column, start + index)));
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private static boolean search(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        SearchSession session
    ) {
        if (budget.exhausted()) {
            return true;
        }
        if (depth >= maxDepth) {
            return false;
        }
        if (tracker.hasBest() && depth >= tracker.bestLength()) {
            return false;
        }
        if (state.completedRuns() == 8) {
            tracker.remember(path, depth);
            return false;
        }

        int emptyColumns = state.emptyColumnCount();
        int dealIndex = dealIndex(state);
        int progressIndex = state.progressIndex();
        boolean preparingForDeal = state.stockRemaining() >= TABLEAU_COUNT;
        ColumnProfile[] profiles = buildProfiles(state);
        SpiderOriginalRuntimeState.SearchControl effectiveControl =
            control.withBackoutCountdown(session.backoutCountdown());
        int estimatedSolutionLength = estimatedSolutionLength(state, profiles, depth);
        if (estimatedSolutionLength > maxDepth) {
            return false;
        }
        if (tracker.hasBest() && estimatedSolutionLength >= tracker.bestLength()) {
            return false;
        }

        if (effectiveControl.exposeActive()) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.EXPOSE_MATCH, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
            boolean stopped = tryMovesForMode(
                state,
                effectiveControl,
                runtimeConfig,
                deduper,
                tracker,
                path,
                depth,
                maxDepth,
                budget,
                profiles,
                MoveMode.EXPOSE_ANY,
                session
            );
            if (backoutTriggered(session)) {
                session.stepBackout();
            }
            return stopped;
        }

        if (!effectiveControl.resolvingDealPreparation()
            && bucketWouldBeAllowed(effectiveControl, MoveMode.MATCHING, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.MATCHING, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation()
            && !runtimeConfig.tuning().quickMode()
            && bucketWouldBeAllowed(effectiveControl, MoveMode.MATCH_DIFF, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.MATCH_DIFF, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation()
            && emptyColumns == 0
            && bucketWouldBeAllowed(effectiveControl, MoveMode.FROM_SPACE, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.FROM_SPACE, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation() && emptyColumns > 0) {
            if (bucketWouldBeAllowed(effectiveControl, MoveMode.TO_SPACE, emptyColumns, runtimeConfig)
                && tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.TO_SPACE, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
            if (bucketWouldBeAllowed(effectiveControl, MoveMode.KING_TO_SPACE, emptyColumns, runtimeConfig)
                && tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.KING_TO_SPACE, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation()
            && dealIndex < effectiveControl.maxDealIndex()
            && bucketWouldBeAllowed(effectiveControl, MoveMode.SHIFT, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.SHIFT, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (progressIndex < runtimeConfig.maxProgressRows()) {
            if (tryDealPreparationOrDeal(
                state,
                effectiveControl,
                runtimeConfig,
                deduper,
                tracker,
                path,
                depth,
                maxDepth,
                budget,
                profiles,
                preparingForDeal,
                session
            )) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation()
            && runtimeConfig.tuning().quickMode()
            && bucketWouldBeAllowed(effectiveControl, MoveMode.MATCH_DIFF, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.MATCH_DIFF, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (!effectiveControl.resolvingDealPreparation()
            && bucketWouldBeAllowed(effectiveControl, MoveMode.SHIFT_FOR_DEAL, emptyColumns, runtimeConfig)) {
            if (tryMovesForMode(state, effectiveControl, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, MoveMode.SHIFT_FOR_DEAL, session)) {
                return true;
            }
            if (backoutTriggered(session)) {
                session.stepBackout();
                return false;
            }
        }

        if (session.backoutCountdown() >= 0) {
            session.stepBackout();
        }
        return false;
    }

    private static boolean backoutTriggered(SearchSession session) {
        return session.backoutCountdown() >= 0;
    }

    private static List<Move> orderedMovesForTrace(SpiderOriginalMutableState state) {
        ColumnProfile[] profiles = buildProfiles(state);
        List<Move> ordered = new ArrayList<>();
        ordered.addAll(generateMoves(profiles, MoveMode.MATCHING));
        ordered.addAll(generateMoves(profiles, MoveMode.MATCH_DIFF));
        ordered.addAll(generateMoves(profiles, MoveMode.FROM_SPACE));
        ordered.addAll(generateMoves(profiles, MoveMode.TO_SPACE));
        ordered.addAll(generateMoves(profiles, MoveMode.KING_TO_SPACE));
        ordered.addAll(generateMoves(profiles, MoveMode.SHIFT));
        int emptyColumns = state.emptyColumnCount();
        boolean preparingForDeal = state.stockRemaining() >= TABLEAU_COUNT;
        if (emptyColumns > 0) {
            if (hasSplitSource(profiles)) {
                ordered.addAll(generateMoves(profiles, MoveMode.TO_SPACE_FOR_DEAL));
            }
            if (preparingForDeal) {
                ordered.addAll(generateMoves(profiles, MoveMode.TO_SPACE_SINGLE));
            }
        }
        if (preparingForDeal && emptyColumns == 0) {
            ordered.add(Move.dealRow());
        }
        if (!preparingForDeal && dealIndex(state) >= 5) {
            ordered.add(Move.progressDeal());
        }
        ordered.addAll(generateMoves(profiles, MoveMode.SHIFT_FOR_DEAL));
        return ordered;
    }

    private static Move findMatchingMove(List<Move> legalMoves, OriginalMove expected) {
        for (Move legalMove : legalMoves) {
            if (expected.matches(legalMove)) {
                return legalMove;
            }
        }
        return null;
    }

    private static void applyOriginalMoveForTrace(SpiderOriginalMutableState state, Move move) {
        applyMove(state, move);
        if (state.hasPendingReveal()) {
            state.resolvePendingReveals();
        }
    }

    private static List<String> describeState(SpiderOriginalMutableState state) {
        List<String> lines = new ArrayList<>();
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            StringBuilder line = new StringBuilder();
            line.append("  Col ").append(column)
                .append(": hidden=").append(state.hiddenLength(column))
                .append(" visible=[");
            for (int index = 0; index < state.visibleLength(column); index++) {
                if (index > 0) {
                    line.append(", ");
                }
                line.append(CardCodec.format(state.cardAt(column, index)));
            }
            line.append("]");
            lines.add(line.toString());
        }
        return lines;
    }

    private static List<String> describeExpectedMoveDiagnostics(SpiderOriginalMutableState state, OriginalMove expected) {
        List<String> lines = new ArrayList<>();
        if (expected.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
            return lines;
        }
        ColumnProfile[] profiles = buildProfiles(state);
        ColumnProfile source = profiles[expected.source()];
        ColumnProfile destination = profiles[expected.destination()];
        lines.add("Expected diagnostics:");
        lines.add("  source topRunLength=" + source.topRunLength() + " totalRuns=" + source.totalRunCount()
            + " firstTop=" + CardCodec.format(source.hasTopRun() ? source.firstCardOfTopRun() : 0)
            + " top=" + CardCodec.format(source.hasTopRun() ? source.topCard() : 0)
            + " previousTop=" + CardCodec.format(source.previousRunTopCard()));
        lines.add("  destination topRunLength=" + destination.topRunLength() + " totalRuns=" + destination.totalRunCount()
            + " top=" + CardCodec.format(destination.hasTopRun() ? destination.topCard() : 0));
        for (JoinMode mode : JoinMode.values()) {
            lines.add("  " + mode + " join=" + evaluateJoinFrom(destination, source, mode, false));
        }
        return lines;
    }

    private static OriginalMove parseOriginalMove(String token) {
        int value = Integer.parseInt(token);
        int prefix = value / 1_000_000;
        int countField = value / 10_000 % 100;
        int source = value / 100 % 100;
        int destination = value % 100;
        if ((prefix & 8) != 0) {
            return new OriginalMove(MoveKind.DEAL_ROW, -1, -1, TABLEAU_COUNT);
        }
        if ((prefix & 4) != 0 && countField == 0 && source == 0 && destination == 0) {
            return new OriginalMove(MoveKind.PROGRESS_DEAL, -1, -1, 0);
        }
        int count = countField > 13 ? countField % 20 : countField;
        return new OriginalMove(MoveKind.TABLEAU_TO_TABLEAU, source % 10, destination % 10, count);
    }

    private static boolean tryMovesForMode(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        ColumnProfile[] profiles,
        MoveMode mode,
        SearchSession session
    ) {
        return switch (mode) {
            case MATCHING, EXPOSE_MATCH, TO_SPACE, KING_TO_SPACE, TO_SPACE_FOR_DEAL, TO_SPACE_SINGLE ->
                trySingleDestinationMode(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, mode, session);
            case FROM_SPACE, MATCH_DIFF, EXPOSE_ANY, SHIFT, SHIFT_FOR_DEAL ->
                tryImmediateDestinationMode(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, profiles, mode, session);
            case DEAL_ROW -> tryMove(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, Move.dealRow(), session);
        };
    }

    private static boolean trySingleDestinationMode(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        ColumnProfile[] profiles,
        MoveMode mode,
        SearchSession session
    ) {
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, mode, profiles)) {
                continue;
            }
            Move move = bestMoveForSource(profiles, source, mode);
            if (move == null) {
                continue;
            }
            if (tryMove(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, move, session)) {
                return true;
            }
            if (session.backoutCountdown() > 0) {
                return false;
            }
        }
        return false;
    }

    private static boolean tryImmediateDestinationMode(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        ColumnProfile[] profiles,
        MoveMode mode,
        SearchSession session
    ) {
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, mode, profiles)) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column() == source.column() || destination.isEmpty()) {
                    continue;
                }
                Move move = immediateMoveForPair(source, destination, mode);
                if (move == null) {
                    continue;
                }
                if (tryMove(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, move, session)) {
                    return true;
                }
                if (session.backoutCountdown() > 0) {
                    return false;
                }
            }
        }
        return false;
    }

    private static boolean tryDealPreparationOrDeal(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        ColumnProfile[] profiles,
        boolean preparingForDeal,
        SearchSession session
    ) {
        int emptyColumns = state.emptyColumnCount();
        if (emptyColumns > 0) {
            if (hasSplitSource(profiles) && tryMovesForMode(
                state,
                control,
                runtimeConfig,
                deduper,
                tracker,
                path,
                depth,
                maxDepth,
                budget,
                profiles,
                MoveMode.TO_SPACE_FOR_DEAL,
                session
            )) {
                return true;
            }
            if (preparingForDeal) {
                return tryMovesForMode(
                    state,
                    control,
                    runtimeConfig,
                    deduper,
                    tracker,
                    path,
                    depth,
                    maxDepth,
                    budget,
                    profiles,
                    MoveMode.TO_SPACE_SINGLE,
                    session
                );
            }
            return false;
        }

        if (preparingForDeal) {
            return tryMove(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, Move.dealRow(), session);
        }

        if (dealIndex(state) >= 5 && state.progressIndex() < runtimeConfig.maxProgressRows()) {
            return tryMove(state, control, runtimeConfig, deduper, tracker, path, depth, maxDepth, budget, Move.progressDeal(), session);
        }

        return false;
    }

    private static boolean hasSplitSource(ColumnProfile[] profiles) {
        for (ColumnProfile profile : profiles) {
            if (profile.totalRunCount() > 1) {
                return true;
            }
        }
        return false;
    }

    private static boolean bucketWouldBeAllowed(
        SpiderOriginalRuntimeState.SearchControl control,
        MoveMode mode,
        int emptyColumns,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig
    ) {
        if (mode == MoveMode.EXPOSE_MATCH || mode == MoveMode.EXPOSE_ANY || mode == MoveMode.DEAL_ROW) {
            return true;
        }
        SpiderOriginalSearchModel.LegacyBucket bucket = legacyBucket(mode);
        return SpiderOriginalRuntimeState.applyBucket(control, bucket, emptyColumns, runtimeConfig) != null;
    }

    private static boolean tryMove(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        SearchDeduper deduper,
        SearchTracker tracker,
        List<SolutionStep> path,
        int depth,
        int maxDepth,
        SearchBudget budget,
        Move move,
        SearchSession session
    ) {
        SpiderOriginalMutableState.StateCheckpoint checkpoint = checkpointForMove(state, move);
        int emptyColumnsBefore = state.emptyColumnCount();
        int completedRunsBefore = state.completedRuns();
        int sourceTopRunLengthBefore = topRunLengthBeforeMove(state, move);
        boolean sourceTopRunFlagBefore = topRunFlagBeforeMove(state, move);

        applyMove(state, move);

        SpiderOriginalRuntimeState.SearchControl nextControl = advanceControl(
            state,
            control,
            runtimeConfig,
            move,
            depth,
            depth + 1,
            emptyColumnsBefore,
            completedRunsBefore
        );
        if (nextControl == null) {
            state.restore(checkpoint);
            return false;
        }

        boolean applyHashDedupe = move.kind() == MoveKind.TABLEAU_TO_TABLEAU;
        if (isReversalAfterApply(state, path, move)) {
            state.restore(checkpoint);
            return false;
        }

        if (applyHashDedupe) {
            long stateKey = state.stateKey();
            if (deduper.isDuplicate(stateKey, nextControl.complexity(), depth + 1)) {
                session.activateBackout(0);
                session.stepBackout();
                state.restore(checkpoint);
                return false;
            }
            if (!nextControl.exposeActive()) {
                deduper.remember(stateKey, nextControl.complexity(), depth + 1);
            }
        }

        SpiderOriginalRuntimeState.SearchControl recursionControl = nextControl;
        int completedRunsAfter = state.completedRuns();
        if (move.mode() != null
            && (move.mode() == MoveMode.MATCHING || move.mode() == MoveMode.FROM_SPACE)
            && completedRunsAfter > completedRunsBefore) {
            recursionControl = SpiderOriginalRuntimeState.applySuitCompletionReward(nextControl, runtimeConfig);
        }

        Move pathMove = move;
        if (state.hasPendingReveal()) {
            state.resolvePendingReveals();
            pathMove = applyMissingSplitFlag(state, move, sourceTopRunLengthBefore, sourceTopRunFlagBefore);
        }

        path.add(new SolutionStep(pathMove, false));
        for (int runIndex = completedRunsBefore; runIndex < completedRunsAfter; runIndex++) {
            path.add(new SolutionStep(Move.removeCompleted(runIndex), true));
        }

        boolean shouldStop = search(state, recursionControl, runtimeConfig, deduper, tracker, path, depth + 1, maxDepth, budget, session);

        while (!path.isEmpty() && path.get(path.size() - 1).auto()) {
            path.remove(path.size() - 1);
        }
        path.remove(path.size() - 1);
        if (session.backoutCountdown() >= 0) {
            session.stepBackout();
        }
        state.restore(checkpoint);
        return shouldStop;
    }

    private static int topRunLengthBeforeMove(SpiderOriginalMutableState state, Move move) {
        if (move.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
            return 0;
        }
        int visibleRunCount = state.visibleRunCount(move.source());
        if (visibleRunCount <= 0) {
            return 0;
        }
        return state.visibleRunLength(move.source(), visibleRunCount - 1);
    }

    private static boolean topRunFlagBeforeMove(SpiderOriginalMutableState state, Move move) {
        if (move.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
            return false;
        }
        int visibleRunCount = state.visibleRunCount(move.source());
        if (visibleRunCount <= 0) {
            return false;
        }
        return state.visibleRunFlag(move.source(), visibleRunCount - 1);
    }

    private static Move applyMissingSplitFlag(
        SpiderOriginalMutableState state,
        Move move,
        int sourceTopRunLengthBefore,
        boolean sourceTopRunFlagBefore
    ) {
        if (move.kind() != MoveKind.TABLEAU_TO_TABLEAU || sourceTopRunFlagBefore || sourceTopRunLengthBefore <= 0) {
            return move;
        }
        if (state.visibleLength(move.source()) == 0 || state.visibleLength(move.destination()) < sourceTopRunLengthBefore) {
            return move;
        }

        int revealedCard = state.topCard(move.source());
        if (revealedCard <= 0) {
            return move;
        }
        int destinationAnchorIndex = state.visibleLength(move.destination()) - sourceTopRunLengthBefore;
        int anchorCard = state.cardAt(move.destination(), destinationAnchorIndex);
        if (anchorCard <= 0) {
            return move;
        }
        if (CardCodec.rank(revealedCard) != CardCodec.rank(anchorCard) + 1) {
            return move;
        }
        return move.withPreserveRun(true);
    }

    private static SpiderOriginalMutableState.StateCheckpoint checkpointForMove(
        SpiderOriginalMutableState state,
        Move move
    ) {
        return switch (move.kind()) {
            case TABLEAU_TO_TABLEAU -> state.checkpointForColumns(move.source(), move.destination());
            case PROGRESS_DEAL -> state.checkpointForColumns();
            case DEAL_ROW, REMOVE_COMPLETED -> state.checkpoint();
        };
    }

    private static boolean isReversalAfterApply(
        SpiderOriginalMutableState state,
        List<SolutionStep> path,
        Move currentMove
    ) {
        if (currentMove.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
            return false;
        }
        if (dealIndex(state) != 5) {
            return false;
        }

        Move olderMove = nthPreviousManualMove(path, 2);
        Move newerMove = nthPreviousManualMove(path, 1);
        if (olderMove == null || newerMove == null
            || olderMove.kind() != MoveKind.TABLEAU_TO_TABLEAU
            || newerMove.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
            return false;
        }

        ColumnProfile[] profiles = buildProfiles(state);
        ColumnProfile destination = profiles[currentMove.destination()];
        if (!destination.hasTopRun()) {
            return false;
        }

        int currentTopRunLength = destination.topRunLength();
        if (olderMove.count() != currentTopRunLength
            || newerMove.count() != currentTopRunLength
            || olderMove.source() != currentMove.source()
            || newerMove.source() != currentMove.destination()
            || olderMove.destination() != newerMove.destination()) {
            return false;
        }

        ColumnProfile pivot = profiles[olderMove.destination()];
        for (ColumnProfile source : profiles) {
            if (source.column() == pivot.column()) {
                continue;
            }
            if (evaluateJoinFrom(pivot, source, JoinMode.DIRECT_MATCH, false) >= 0) {
                return false;
            }
        }
        return true;
    }

    private static Move nthPreviousManualMove(List<SolutionStep> path, int n) {
        int remaining = n;
        for (int index = path.size() - 1; index >= 0; index--) {
            SolutionStep step = path.get(index);
            if (step.auto()) {
                continue;
            }
            remaining--;
            if (remaining == 0) {
                return step.move();
            }
        }
        return null;
    }

    private static boolean pathTouchesColumn(List<SolutionStep> path, int startIndex, int column) {
        for (int index = startIndex; index < path.size(); index++) {
            SolutionStep step = path.get(index);
            if (step.auto()) {
                continue;
            }
            Move move = step.move();
            if (move.kind() != MoveKind.TABLEAU_TO_TABLEAU) {
                continue;
            }
            if (move.source() == column || move.destination() == column) {
                return true;
            }
        }
        return false;
    }

    private static SpiderOriginalRuntimeState.SearchControl advanceControl(
        SpiderOriginalMutableState state,
        SpiderOriginalRuntimeState.SearchControl control,
        SpiderOriginalRuntimeState.RuntimeConfig runtimeConfig,
        Move move,
        int depth,
        int nextDepth,
        int emptyColumnsBefore,
        int completedRunsBefore
    ) {
        SpiderOriginalRuntimeState.SearchControl nextControl = control;
        if (move.mode() != null) {
            if (move.mode() != MoveMode.EXPOSE_MATCH && move.mode() != MoveMode.EXPOSE_ANY) {
                nextControl = SpiderOriginalRuntimeState.applyBucket(
                    nextControl,
                    legacyBucket(move.mode()),
                    emptyColumnsBefore,
                    runtimeConfig
                );
                if (nextControl == null) {
                    return null;
                }
                nextControl = setResolvingDealPreparation(nextControl, shouldResolveDealPreparation(move, depth));
            }
        }

        if (move.kind() == MoveKind.DEAL_ROW || move.kind() == MoveKind.PROGRESS_DEAL) {
            int progressIndex = state.progressIndex();
            nextControl = SpiderOriginalRuntimeState.applyDealStage(
                nextControl,
                nextDepth,
                dealIndex(state),
                progressIndex,
                state.emptyColumnCount(),
                move.kind() == MoveKind.DEAL_ROW ? countDealRewardColumns(state) : 0,
                move.kind() == MoveKind.DEAL_ROW && state.completedRuns() > completedRunsBefore,
                runtimeConfig
            );
            if (nextControl == null) {
                return null;
            }
        }

        return nextControl;
    }

    private static SpiderOriginalRuntimeState.SearchControl setResolvingDealPreparation(
        SpiderOriginalRuntimeState.SearchControl control,
        boolean resolvingDealPreparation
    ) {
        return new SpiderOriginalRuntimeState.SearchControl(
            control.complexity(),
            control.backoutCountdown(),
            control.maxDealIndex(),
            control.exposeActive(),
            resolvingDealPreparation,
            control.stableColumnCount(),
            control.matchDiffMoveCount(),
            control.fromSpaceMoveCount(),
            control.toSpaceMoveCount(),
            control.kingToSpaceMoveCount(),
            control.shiftMoveCount(),
            control.completedSuitCount(),
            control.readCardCredit()
        );
    }

    private static boolean shouldResolveDealPreparation(Move move, int depth) {
        if (move.mode() == null) {
            return false;
        }
        return switch (move.mode()) {
            case TO_SPACE_FOR_DEAL, TO_SPACE_SINGLE -> true;
            case SHIFT_FOR_DEAL -> depth > 0 && move.preserveRun();
            default -> false;
        };
    }

    private static SpiderOriginalSearchModel.LegacyBucket legacyBucket(MoveMode mode) {
        return switch (mode) {
            case EXPOSE_MATCH -> SpiderOriginalSearchModel.LegacyBucket.EXPOSE_MATCH;
            case EXPOSE_ANY -> SpiderOriginalSearchModel.LegacyBucket.EXPOSE_ANY;
            case MATCHING -> SpiderOriginalSearchModel.LegacyBucket.MATCHING;
            case MATCH_DIFF -> SpiderOriginalSearchModel.LegacyBucket.MATCH_DIFF;
            case FROM_SPACE -> SpiderOriginalSearchModel.LegacyBucket.FROM_SPACE;
            case TO_SPACE -> SpiderOriginalSearchModel.LegacyBucket.TO_SPACE;
            case KING_TO_SPACE -> SpiderOriginalSearchModel.LegacyBucket.KING_TO_SPACE;
            case SHIFT -> SpiderOriginalSearchModel.LegacyBucket.SHIFT;
            case TO_SPACE_FOR_DEAL, TO_SPACE_SINGLE, DEAL_ROW -> SpiderOriginalSearchModel.LegacyBucket.DEAL;
            case SHIFT_FOR_DEAL -> SpiderOriginalSearchModel.LegacyBucket.SHIFT_FOR_DEAL;
        };
    }

    private static void applyMove(SpiderOriginalMutableState state, Move move) {
        switch (move.kind()) {
            case TABLEAU_TO_TABLEAU -> state.moveVisibleTail(move.source(), move.destination(), move.count(), move.preserveRun());
            case DEAL_ROW -> state.dealRow();
            case PROGRESS_DEAL -> state.advancePseudoDeal();
            case REMOVE_COMPLETED -> {
            }
        }
    }

    private static List<Move> generateMoves(ColumnProfile[] profiles, MoveMode mode) {
        return switch (mode) {
            case MATCHING -> matchingMoves(profiles);
            case FROM_SPACE -> fromSpaceMoves(profiles);
            case MATCH_DIFF, SHIFT, SHIFT_FOR_DEAL -> splitJoinMoves(profiles, mode);
            case TO_SPACE, KING_TO_SPACE, TO_SPACE_FOR_DEAL, TO_SPACE_SINGLE -> emptySpaceMoves(profiles, mode);
            case EXPOSE_MATCH -> exposeMatchMoves(profiles);
            case EXPOSE_ANY -> exposeAnyMoves(profiles);
            case DEAL_ROW -> List.of(Move.dealRow());
        };
    }

    private static boolean isSourceEligibleForMode(ColumnProfile source, MoveMode mode, ColumnProfile[] profiles) {
        if (!source.hasTopRun()) {
            return false;
        }
        return switch (mode) {
            case EXPOSE_MATCH, EXPOSE_ANY -> source.previousRunUnknown();
            case TO_SPACE -> source.totalRunCount() >= 2
                && CardCodec.rank(source.firstCardOfTopRun()) != 13
                && !blocksPreferredSuitBridge(source, profiles);
            case KING_TO_SPACE -> source.totalRunCount() >= 2
                && CardCodec.rank(source.firstCardOfTopRun()) == 13;
            case TO_SPACE_FOR_DEAL -> source.totalRunCount() >= 2;
            case TO_SPACE_SINGLE -> source.totalRunCount() >= 2;
            case MATCH_DIFF -> !blocksPreferredSuitBridge(source, profiles);
            case SHIFT -> !blocksPreferredSuitBridge(source, profiles);
            default -> true;
        };
    }

    private static Move bestMoveForSource(ColumnProfile[] profiles, ColumnProfile source, MoveMode mode) {
        return switch (mode) {
            case MATCHING, EXPOSE_MATCH -> bestMatchingMoveForSource(profiles, source, mode);
            case TO_SPACE, KING_TO_SPACE, TO_SPACE_FOR_DEAL, TO_SPACE_SINGLE -> bestEmptySpaceMoveForSource(profiles, source, mode);
            default -> null;
        };
    }

    private static Move bestMatchingMoveForSource(ColumnProfile[] profiles, ColumnProfile source, MoveMode mode) {
        ColumnProfile bestDestination = null;
        int bestJoinCount = -1;
        int bestCombinedRun = -1;
        for (ColumnProfile destination : profiles) {
            if (destination.column() == source.column() || destination.isEmpty()) {
                continue;
            }
            int joinCount = evaluateJoinFrom(destination, source, JoinMode.DIRECT_MATCH, false);
            if (joinCount <= 0 || wouldBlockSuitCompletion(destination, source)) {
                continue;
            }
            int combinedRun = destination.topRunLength() + source.topRunLength();
            if (combinedRun > bestCombinedRun) {
                bestCombinedRun = combinedRun;
                bestDestination = destination;
                bestJoinCount = joinCount;
            }
        }
        return bestDestination == null ? null : buildMove(source, bestDestination, bestJoinCount, mode);
    }

    private static Move bestEmptySpaceMoveForSource(ColumnProfile[] profiles, ColumnProfile source, MoveMode mode) {
        ColumnProfile destination = firstEmptyDestination(profiles, source.column());
        if (destination == null) {
            return null;
        }
        JoinMode joinMode = mode == MoveMode.TO_SPACE_SINGLE ? JoinMode.EMPTY_SINGLE_CARD : JoinMode.EMPTY_FULL_RUN;
        int joinCount = evaluateJoinFrom(destination, source, joinMode, false);
        if (joinCount < 0 || wouldBlockSuitCompletion(destination, source)) {
            return null;
        }
        return buildMove(source, destination, joinCount, mode);
    }

    private static Move immediateMoveForPair(ColumnProfile source, ColumnProfile destination, MoveMode mode) {
        JoinMode joinMode = switch (mode) {
            case FROM_SPACE -> JoinMode.FROM_SPACE;
            case MATCH_DIFF, EXPOSE_ANY -> JoinMode.SPLIT_MATCH_DIFF;
            case SHIFT, SHIFT_FOR_DEAL -> JoinMode.SPLIT_SHIFT;
            default -> null;
        };
        if (joinMode == null) {
            return null;
        }
        int joinCount = evaluateJoinFrom(destination, source, joinMode, false);
        if (joinCount < 0) {
            return null;
        }
        return buildMove(source, destination, joinCount, mode);
    }

    private static List<Move> exposeMatchMoves(ColumnProfile[] profiles) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, MoveMode.EXPOSE_MATCH, profiles)) {
                continue;
            }
            Move move = bestMoveForSource(profiles, source, MoveMode.EXPOSE_MATCH);
            if (move != null) {
                moves.add(move);
            }
        }
        return moves;
    }

    private static List<Move> exposeAnyMoves(ColumnProfile[] profiles) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, MoveMode.EXPOSE_ANY, profiles)) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column() == source.column() || destination.isEmpty()) {
                    continue;
                }
                Move move = immediateMoveForPair(source, destination, MoveMode.EXPOSE_ANY);
                if (move != null) {
                    moves.add(move);
                }
            }
        }
        return moves;
    }

    private static List<Move> matchingMoves(ColumnProfile[] profiles) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, MoveMode.MATCHING, profiles)) {
                continue;
            }
            Move move = bestMoveForSource(profiles, source, MoveMode.MATCHING);
            if (move != null) {
                moves.add(move);
            }
        }
        return moves;
    }

    private static List<Move> fromSpaceMoves(ColumnProfile[] profiles) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, MoveMode.FROM_SPACE, profiles)) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column() == source.column() || destination.isEmpty()) {
                    continue;
                }
                Move move = immediateMoveForPair(source, destination, MoveMode.FROM_SPACE);
                if (move != null) {
                    moves.add(move);
                }
            }
        }
        return moves;
    }

    private static List<Move> splitJoinMoves(ColumnProfile[] profiles, MoveMode mode) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, mode, profiles)) {
                continue;
            }
            for (ColumnProfile destination : profiles) {
                if (destination.column() == source.column() || destination.isEmpty()) {
                    continue;
                }
                Move move = immediateMoveForPair(source, destination, mode);
                if (move != null) {
                    moves.add(move);
                }
            }
        }
        return moves;
    }

    private static List<Move> emptySpaceMoves(ColumnProfile[] profiles, MoveMode mode) {
        List<Move> moves = new ArrayList<>();
        for (ColumnProfile source : profiles) {
            if (!isSourceEligibleForMode(source, mode, profiles)) {
                continue;
            }
            Move move = bestMoveForSource(profiles, source, mode);
            if (move != null) {
                moves.add(move);
            }
        }
        return moves;
    }

    private static Move buildMove(ColumnProfile source, ColumnProfile destination, int legacyJoinCount, MoveMode mode) {
        int moveCount = legacyJoinCount == 0 ? source.topRunLength() : legacyJoinCount;
        return new Move(
            MoveKind.TABLEAU_TO_TABLEAU,
            source.column(),
            destination.column(),
            moveCount,
            mode,
            -1,
            legacyJoinCount == 0
        );
    }

    private static ColumnProfile firstEmptyDestination(ColumnProfile[] profiles, int sourceColumn) {
        for (ColumnProfile profile : profiles) {
            if (profile.column() != sourceColumn && profile.isEmpty()) {
                return profile;
            }
        }
        return null;
    }

    private static int evaluateJoinFrom(
        ColumnProfile destination,
        ColumnProfile source,
        JoinMode joinMode,
        boolean exactMatchOnly
    ) {
        if (!source.hasTopRun()) {
            return -1;
        }

        return switch (joinMode) {
            case EMPTY_FULL_RUN -> destination.isEmpty() ? source.topRunLength() : -1;
            case EMPTY_SINGLE_CARD -> {
                if (!destination.isEmpty()) {
                    yield -1;
                }
                yield source.topRunLength() == 1 ? 0 : 1;
            }
            case DIRECT_MATCH -> {
                int joinCount = evaluateJoin(destination, source, false, exactMatchOnly);
                yield joinCount > 0 ? joinCount : -1;
            }
            case FROM_SPACE -> {
                if (source.totalRunCount() != 1) {
                    yield -1;
                }
                int directJoinCount = evaluateJoin(destination, source, false, exactMatchOnly);
                if (directJoinCount > 0) {
                    yield directJoinCount;
                }
                yield evaluateJoin(destination, source, true, exactMatchOnly) == 0 ? 0 : -1;
            }
            case SPLIT_MATCH_DIFF, SPLIT_SHIFT -> {
                int splitJoinCount = evaluateJoin(destination, source, true, exactMatchOnly);
                if (exactMatchOnly) {
                    yield splitJoinCount;
                }
                if (splitJoinCount < 0 || splitJoinCount > 0 || source.totalRunCount() < 2) {
                    yield -1;
                }
                int previousRunTop = source.previousRunTopCard();
                int firstSourceCard = source.firstCardOfTopRun();
                boolean bridgesPreviousRun = previousRunTop > 0
                    && CardCodec.rank(previousRunTop) == CardCodec.rank(firstSourceCard) + 1;
                if ((bridgesPreviousRun && joinMode == JoinMode.SPLIT_MATCH_DIFF)
                    || (!bridgesPreviousRun && joinMode == JoinMode.SPLIT_SHIFT)) {
                    yield -1;
                }
                yield 0;
            }
        };
    }

    private static int evaluateJoin(
        ColumnProfile destination,
        ColumnProfile source,
        boolean allowSplit,
        boolean allowPartialJoin
    ) {
        if (destination.isEmpty()) {
            return -1;
        }

        int destinationTop = destination.topCard();
        int sourceTop = source.topCard();
        int joinCount;
        if (!allowSplit) {
            if (!CardCodec.sameSuit(destinationTop, sourceTop)) {
                return -1;
            }
            joinCount = CardCodec.rank(destinationTop) - CardCodec.rank(sourceTop);
            if (joinCount <= 0 || joinCount > source.topRunLength()) {
                return -1;
            }
            if (!allowPartialJoin && joinCount + destination.topRunLength() <= source.topRunLength()) {
                return -1;
            }
            return joinCount;
        }

        if (CardCodec.sameSuit(destinationTop, sourceTop)) {
            return -1;
        }
        joinCount = CardCodec.rank(destinationTop) - CardCodec.rank(sourceTop);
        if (joinCount <= 0 || joinCount > source.topRunLength()) {
            return -1;
        }
        if (joinCount != source.topRunLength()) {
            return allowPartialJoin ? joinCount : -1;
        }
        return 0;
    }

    private static boolean blocksPreferredSuitBridge(ColumnProfile source, ColumnProfile[] profiles) {
        if (!source.hasTopRun()) {
            return false;
        }
        int sourceFirst = source.firstCardOfTopRun();
        if (CardCodec.rank(sourceFirst) == 13) {
            return false;
        }

        int neededCard = sourceFirst + 1;
        for (ColumnProfile other : profiles) {
            if (other.column() == source.column() || other.totalRunCount() <= 1 || !other.hasTopRun()) {
                continue;
            }
            if (CardCodec.rank(other.firstCardOfTopRun()) != CardCodec.rank(sourceFirst)) {
                continue;
            }

            int previousTop = other.previousRunTopCard();
            if (previousTop <= 0 || previousTop != neededCard) {
                continue;
            }

            int sourcePreviousTop = source.previousRunTopCard();
            int nextNeeded = other.firstCardOfTopRun() + 1;
            if (sourcePreviousTop != nextNeeded || source.column() > other.column()) {
                return true;
            }
        }
        return false;
    }

    private static boolean wouldBlockSuitCompletion(ColumnProfile destination, ColumnProfile source) {
        if (destination.isEmpty() || !source.hasTopRun() || CardCodec.rank(source.topCard()) != 1) {
            return false;
        }
        int combinedRun = destination.topRunLength() + source.topRunLength();
        if (destination.totalRunCount() + combinedRun < 12) {
            return false;
        }
        VisibleRun previousRun = destination.previousRun();
        return previousRun != null
            && !previousRun.flagged()
            && destination.faceUp[previousRun.topIndex()] == UNKNOWN_CARD;
    }

    private static ColumnProfile[] buildProfiles(SpiderOriginalMutableState state) {
        ColumnProfile[] profiles = new ColumnProfile[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            int visibleLength = state.visibleLength(column);
            int[] faceUp = new int[visibleLength];
            for (int index = 0; index < visibleLength; index++) {
                faceUp[index] = state.cardAt(column, index);
            }

            List<VisibleRun> visibleRuns = new ArrayList<>();
            for (int runIndex = 0; runIndex < state.visibleRunCount(column); runIndex++) {
                visibleRuns.add(new VisibleRun(
                    state.visibleRunStart(column, runIndex),
                    state.visibleRunLength(column, runIndex),
                    state.visibleRunFlag(column, runIndex)
                ));
            }
            profiles[column] = new ColumnProfile(
                column,
                state.hiddenLength(column),
                state.hiddenTopCard(column),
                faceUp,
                visibleRuns
            );
        }
        return profiles;
    }

    private static int countDealRewardColumns(SpiderOriginalMutableState state) {
        int total = 0;
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            int visibleRunCount = state.visibleRunCount(column);
            if (visibleRunCount == 0) {
                continue;
            }
            if (visibleRunCount == 1) {
                total++;
                continue;
            }
            if (state.visibleRunLength(column, visibleRunCount - 1) > 1) {
                total++;
            }
        }
        return total;
    }

    private static int estimatedSolutionLength(SpiderOriginalMutableState state, ColumnProfile[] profiles, int depth) {
        int remainingCompletedRuns = 8 - state.completedRuns();
        int optimisticMoves = 0;
        for (ColumnProfile profile : profiles) {
            if (remainingCompletedRuns == 0) {
                break;
            }
            if (profile.hasTopRun() && CardCodec.rank(profile.firstCardOfTopRun()) == 13) {
                optimisticMoves++;
                remainingCompletedRuns--;
            }
        }
        optimisticMoves += remainingCompletedRuns * 2;
        return depth + optimisticMoves;
    }

    private static int dealIndex(SpiderOriginalMutableState state) {
        return (50 - state.stockRemaining()) / TABLEAU_COUNT;
    }

    private static int inferSuitCount(SpiderOriginalParsedDeal deal) {
        boolean[] seen = new boolean[5];
        int count = 0;
        for (int[] column : deal.hidden()) {
            for (int card : column) {
                count += markSuitSeen(seen, card);
            }
        }
        for (int[] column : deal.faceUp()) {
            for (int card : column) {
                count += markSuitSeen(seen, card);
            }
        }
        for (int card : deal.stock()) {
            count += markSuitSeen(seen, card);
        }
        return Math.max(count, 1);
    }

    private static int markSuitSeen(boolean[] seen, int card) {
        if (card <= 0) {
            return 0;
        }
        int suit = CardCodec.suit(card);
        if (seen[suit]) {
            return 0;
        }
        seen[suit] = true;
        return 1;
    }

    private static List<String> render(List<SolutionStep> steps) {
        List<String> lines = new ArrayList<>(steps.size());
        for (int index = 0; index < steps.size(); index++) {
            SolutionStep step = steps.get(index);
            lines.add(String.format("%3d.\t %s%s", index, step.move().describe(), step.auto() ? " (auto)" : ""));
        }
        return lines;
    }

    private enum JoinMode {
        DIRECT_MATCH,
        EMPTY_FULL_RUN,
        FROM_SPACE,
        SPLIT_MATCH_DIFF,
        SPLIT_SHIFT,
        EMPTY_SINGLE_CARD
    }

    private enum MoveKind {
        TABLEAU_TO_TABLEAU,
        DEAL_ROW,
        PROGRESS_DEAL,
        REMOVE_COMPLETED
    }

    private enum MoveMode {
        EXPOSE_MATCH,
        EXPOSE_ANY,
        MATCHING,
        MATCH_DIFF,
        FROM_SPACE,
        TO_SPACE,
        KING_TO_SPACE,
        SHIFT,
        TO_SPACE_FOR_DEAL,
        TO_SPACE_SINGLE,
        SHIFT_FOR_DEAL,
        DEAL_ROW
    }

    private record VisibleRun(int startIndex, int length, boolean flagged) {
        int topIndex() {
            return this.startIndex + this.length - 1;
        }
    }

    private record ColumnProfile(int column, int hiddenCount, int hiddenTopCard, int[] faceUp, List<VisibleRun> visibleRuns) {
        boolean hasTopRun() {
            return !this.visibleRuns.isEmpty();
        }

        boolean isEmpty() {
            return this.hiddenCount == 0 && this.faceUp.length == 0;
        }

        int topRunLength() {
            return this.hasTopRun() ? this.visibleRuns.get(this.visibleRuns.size() - 1).length() : 0;
        }

        int totalRunCount() {
            return this.visibleRuns.size() + this.hiddenCount;
        }

        int firstCardOfTopRun() {
            VisibleRun topRun = this.visibleRuns.get(this.visibleRuns.size() - 1);
            return this.faceUp[topRun.startIndex()];
        }

        int topCard() {
            return this.faceUp[this.faceUp.length - 1];
        }

        int previousRunTopCard() {
            if (this.visibleRuns.size() >= 2) {
                VisibleRun previousRun = this.visibleRuns.get(this.visibleRuns.size() - 2);
                return this.faceUp[previousRun.topIndex()];
            }
            return this.hiddenCount > 0 ? this.hiddenTopCard : -1;
        }

        VisibleRun previousRun() {
            if (this.visibleRuns.size() < 2) {
                return null;
            }
            return this.visibleRuns.get(this.visibleRuns.size() - 2);
        }

        boolean previousRunUnknown() {
            if (this.visibleRuns.size() < 2) {
                return false;
            }
            VisibleRun previousRun = this.visibleRuns.get(this.visibleRuns.size() - 2);
            return previousRun.length() == 1
                && previousRun.flagged()
                && this.faceUp[previousRun.startIndex()] == UNKNOWN_CARD;
        }
    }

    private record Move(MoveKind kind, int source, int destination, int count, MoveMode mode, int autoIndex, boolean preserveRun) {
        static Move tableauToTableau(int source, int destination, int count, MoveMode mode) {
            return new Move(MoveKind.TABLEAU_TO_TABLEAU, source, destination, count, mode, -1, false);
        }

        static Move dealRow() {
            return new Move(MoveKind.DEAL_ROW, -1, -1, TABLEAU_COUNT, MoveMode.DEAL_ROW, -1, false);
        }

        static Move progressDeal() {
            return new Move(MoveKind.PROGRESS_DEAL, -1, -1, 0, MoveMode.DEAL_ROW, -1, false);
        }

        static Move removeCompleted(int autoIndex) {
            return new Move(MoveKind.REMOVE_COMPLETED, -1, -1, 13, null, autoIndex, false);
        }

        Move withPreserveRun(boolean preserveRun) {
            if (this.preserveRun == preserveRun) {
                return this;
            }
            return new Move(this.kind, this.source, this.destination, this.count, this.mode, this.autoIndex, preserveRun);
        }

        String describe() {
            return switch (this.kind) {
                case TABLEAU_TO_TABLEAU -> "move " + this.count + " card" + (this.count == 1 ? "" : "s")
                    + ": Tableau[" + this.source + "] -> Tableau[" + this.destination + "]";
                case DEAL_ROW -> "deal a new row from Stock to all tableau columns";
                case PROGRESS_DEAL -> "advance Spider progress stage";
                case REMOVE_COMPLETED -> "remove completed suit run";
            };
        }
    }

    private record SolutionStep(Move move, boolean auto) {
    }

    private record SearchResult(boolean solved, List<String> steps) {
    }

    private record ReplayResult(
        SpiderOriginalRuntimeState.SearchControl control,
        int failedStepIndex,
        String failedMoveDescription
    ) {
    }

    private record OriginalMove(MoveKind kind, int source, int destination, int count) {
        boolean matches(Move move) {
            return this.kind == move.kind()
                && this.source == move.source()
                && this.destination == move.destination()
                && this.count == move.count();
        }

        String describe() {
            return switch (this.kind) {
                case TABLEAU_TO_TABLEAU -> "move " + this.count + ": Tableau[" + this.source + "] -> Tableau[" + this.destination + "]";
                case DEAL_ROW -> "deal row";
                case PROGRESS_DEAL -> "progress deal";
                case REMOVE_COMPLETED -> "remove completed";
            };
        }
    }

    private static final class SearchDeduper {
        private static final int MISSING = Integer.MIN_VALUE;
        private final LongIntHashMap[] currentBuckets;
        private final LongIntHashMap[] previousBuckets;

        SearchDeduper() {
            this.currentBuckets = new LongIntHashMap[HASH_BUCKET_COUNT];
            this.previousBuckets = new LongIntHashMap[HASH_BUCKET_COUNT];
            for (int index = 0; index < HASH_BUCKET_COUNT; index++) {
                int initialCapacity = initialBucketCapacity(index);
                this.currentBuckets[index] = new LongIntHashMap(initialCapacity);
                this.previousBuckets[index] = new LongIntHashMap(initialCapacity);
            }
        }

        boolean isDuplicate(long stateKey, int complexity, int depth) {
            int bucket = bucketIndex(depth);
            int current = this.currentBuckets[bucket].get(stateKey);
            if (matchesDuplicate(current, complexity, depth)) {
                return true;
            }
            int previous = this.previousBuckets[bucket].get(stateKey);
            return matchesDuplicate(previous, complexity, depth);
        }

        void remember(long stateKey, int complexity, int depth) {
            int bucket = bucketIndex(depth);
            if (this.currentBuckets[bucket].size() > HASH_BUCKET_LIMIT) {
                this.previousBuckets[bucket] = this.currentBuckets[bucket];
                this.currentBuckets[bucket] = new LongIntHashMap(initialBucketCapacity(bucket));
            }
            this.currentBuckets[bucket].put(stateKey, pack(complexity, depth));
        }

        private static boolean matchesDuplicate(int packed, int complexity, int depth) {
            if (packed == MISSING) {
                return false;
            }
            int storedComplexity = packed >> 16;
            return complexity >= storedComplexity - HASH_COMPLEXITY_TOLERANCE;
        }

        private static int bucketIndex(int depth) {
            int bucket = depth * HASH_BUCKET_COUNT / HASH_BUCKET_DEPTH_DIVISOR;
            return Math.min(bucket, HASH_BUCKET_COUNT - 1);
        }

        private static int pack(int complexity, int depth) {
            return complexity << 16 | (depth & 0xFFFF);
        }

        private static int initialBucketCapacity(int bucket) {
            return switch (bucket) {
                case 0 -> HASH_BUCKET_LIMIT / 64;
                case 1 -> HASH_BUCKET_LIMIT / 8;
                case 2 -> HASH_BUCKET_LIMIT / 2;
                default -> HASH_BUCKET_LIMIT;
            };
        }
    }

    private static final class LongIntHashMap {
        private static final float LOAD_FACTOR = 0.7f;
        private long[] keys;
        private int[] values;
        private boolean[] used;
        private int size;
        private int resizeThreshold;

        LongIntHashMap(int expectedCapacity) {
            int capacity = 1;
            int minimum = Math.max(16, (int) (expectedCapacity / LOAD_FACTOR) + 1);
            while (capacity < minimum) {
                capacity <<= 1;
            }
            this.keys = new long[capacity];
            this.values = new int[capacity];
            this.used = new boolean[capacity];
            this.resizeThreshold = Math.max(1, (int) (capacity * LOAD_FACTOR));
            this.size = 0;
        }

        int size() {
            return this.size;
        }

        int get(long key) {
            int slot = findSlot(key);
            return this.used[slot] ? this.values[slot] : SearchDeduper.MISSING;
        }

        void put(long key, int value) {
            if (this.size >= this.resizeThreshold) {
                rehash(this.keys.length << 1);
            }
            int slot = findSlot(key);
            if (!this.used[slot]) {
                this.used[slot] = true;
                this.keys[slot] = key;
                this.size++;
            }
            this.values[slot] = value;
        }

        private int findSlot(long key) {
            int mask = this.keys.length - 1;
            int slot = mix(key) & mask;
            while (this.used[slot] && this.keys[slot] != key) {
                slot = (slot + 1) & mask;
            }
            return slot;
        }

        private void rehash(int newCapacity) {
            long[] oldKeys = this.keys;
            int[] oldValues = this.values;
            boolean[] oldUsed = this.used;
            this.keys = new long[newCapacity];
            this.values = new int[newCapacity];
            this.used = new boolean[newCapacity];
            this.resizeThreshold = Math.max(1, (int) (newCapacity * LOAD_FACTOR));
            this.size = 0;
            for (int index = 0; index < oldKeys.length; index++) {
                if (!oldUsed[index]) {
                    continue;
                }
                put(oldKeys[index], oldValues[index]);
            }
        }

        private static int mix(long key) {
            long mixed = key ^ (key >>> 33);
            mixed *= 0xff51afd7ed558ccdL;
            mixed ^= mixed >>> 33;
            mixed *= 0xc4ceb9fe1a85ec53L;
            mixed ^= mixed >>> 33;
            return (int) mixed;
        }
    }

    private static final class SearchBudget {
        private final long deadlineNanos;
        private int remainingVisits;

        SearchBudget(long deadlineNanos, int remainingVisits) {
            this.deadlineNanos = deadlineNanos;
            this.remainingVisits = remainingVisits;
        }

        boolean exhausted() {
            if (this.remainingVisits-- <= 0) {
                return true;
            }
            return System.nanoTime() >= this.deadlineNanos;
        }

        boolean outOfTime() {
            return System.nanoTime() >= this.deadlineNanos || this.remainingVisits <= 0;
        }
    }

    private static final class SearchSession {
        private int backoutCountdown = -1;

        int backoutCountdown() {
            return this.backoutCountdown;
        }

        void activateBackout(int countdown) {
            this.backoutCountdown = countdown;
        }

        void stepBackout() {
            if (this.backoutCountdown >= 0) {
                this.backoutCountdown--;
            }
        }
    }

    private static final class SearchTracker {
        private List<SolutionStep> bestSteps = List.of();
        private int bestManualLength = Integer.MAX_VALUE;

        boolean hasBest() {
            return !this.bestSteps.isEmpty();
        }

        int bestLength() {
            return this.bestManualLength;
        }

        List<SolutionStep> bestSteps() {
            return this.bestSteps;
        }

        void remember(List<SolutionStep> path, int manualLength) {
            if (this.bestSteps.isEmpty() || manualLength < this.bestManualLength) {
                this.bestSteps = List.copyOf(path);
                this.bestManualLength = manualLength;
            }
        }
    }
}
