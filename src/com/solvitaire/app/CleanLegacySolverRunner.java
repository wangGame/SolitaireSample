package com.solvitaire.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class CleanLegacySolverRunner {
    private final CleanInputPreprocessor inputPreprocessor = new CleanInputPreprocessor();
    private final CleanMoveFormatter moveFormatter = new CleanMoveFormatter();

    CleanSolveResult solve(Path inputFile) {
        CleanSanitizedInput preparedInput = inputPreprocessor.prepare(inputFile.toAbsolutePath());
        Path solverOutputFile = solutionFileFor(preparedInput.solverInput());
        try {
            SolverContext context = createContext(preparedInput);
            BaseSolver solver = preparedInput.variant().createSolver(context);
            solver.C = false;
            context.bridge = new SolverBridge(solver) {
            };
            context.syncLegacyAliases();
            preparedInput.variant().configureBridge(context.bridge);

            Files.deleteIfExists(solverOutputFile);
            solver.solve();

            int[] moves = readMoves(solverOutputFile);
            List<String> steps = moveFormatter.formatSteps(context, moves);
            boolean solved = moves.length > 0;
            Path cleanOutputFile = cleanSolutionFileFor(preparedInput.originalInput());
            writeReadableSolution(cleanOutputFile, preparedInput.variant(), solved, steps);
            return new CleanSolveResult(preparedInput.variant(), solved, steps.size(), steps, cleanOutputFile);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to execute solver for " + inputFile, exception);
        } finally {
            inputPreprocessor.cleanup(preparedInput);
        }
    }

    private SolverContext createContext(CleanSanitizedInput preparedInput) {
        SolverContext context = new SolverContext();
        context.d = 99;
        context.h = preparedInput.variant().solverId();
        context.workspaceRoot = preparedInput.solverInput().getParent().toString() + java.io.File.separator;
        context.files = new SolverFileSet(preparedInput.solverInput());
        context.files.b = 1;
        context.files.variantSlug = preparedInput.variant().slug();
        context.initialState = preparedInput.variant().allocateState(context);
        context.bestSolutionState = new GameState();
        context.playbackState = new GameState();
        context.initialState.syncLegacyAliases();
        context.bestSolutionState.syncLegacyAliases();
        context.playbackState.syncLegacyAliases();
        context.syncLegacyAliases();
        return context;
    }

    private void writeReadableSolution(Path outputFile, CleanVariant variant, boolean solved, List<String> steps) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("variant=" + variant.slug());
        lines.add("solved=" + solved);
        lines.add("moves=" + steps.size());
        lines.add("");
        if (steps.isEmpty()) {
            lines.add("No solution found.");
        } else {
            lines.addAll(steps);
        }
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
    }

    private static Path solutionFileFor(Path inputFile) {
        return inputFile.resolveSibling("solution_" + inputFile.getFileName());
    }

    private static Path cleanSolutionFileFor(Path inputFile) {
        String fileName = inputFile.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        String baseName = dotIndex >= 0 ? fileName.substring(0, dotIndex) : fileName;
        String extension = dotIndex >= 0 ? fileName.substring(dotIndex) : ".txt";
        return inputFile.resolveSibling(baseName + "_clean_solution" + extension);
    }

    private static int[] readMoves(Path solutionFile) {
        try {
            if (!Files.exists(solutionFile)) {
                return new int[0];
            }

            String content = Files.readString(solutionFile, StandardCharsets.UTF_8).trim();
            if (content.isEmpty()) {
                return new int[0];
            }

            String[] parts = content.split(",");
            List<Integer> moves = new ArrayList<>(parts.length);
            for (String part : parts) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    moves.add(Move.b(Integer.parseInt(trimmed)));
                }
            }

            int[] values = new int[moves.size()];
            for (int index = 0; index < moves.size(); index++) {
                values[index] = moves.get(index);
            }
            return values;
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read solution file " + solutionFile, exception);
        }
    }
}