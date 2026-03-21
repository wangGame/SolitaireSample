package com.solvitaire.app;

import java.nio.file.Path;

public final class CleanSolverMain {
    private CleanSolverMain() {
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java com.solvitaire.app.CleanSolverMain <cards-file>");
            System.exit(1);
        }

        Path inputFile = Path.of(args[0]).toAbsolutePath();
        CleanSolveResult result = new CleanLegacySolverRunner().solve(inputFile);
        if (!result.solved()) {
            System.out.println("No solution found for " + result.variant().displayName() + ".");
            System.out.println("Wrote " + result.outputFile());
            System.exit(2);
        }

        System.out.println("Solved " + result.variant().displayName() + " in " + result.moveCount() + " moves");
        for (String step : result.steps()) {
            System.out.println(step);
        }
        System.out.println("Wrote " + result.outputFile());
    }
}