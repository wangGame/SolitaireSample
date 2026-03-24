package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.file.Path;

public final class SpiderOriginalMain {
    private SpiderOriginalMain() {
    }

    public static void main(String[] args) throws IOException {
//        if (args.length != 1) {
//            System.err.println("Usage: java com.solvitaire.rewrite.SpiderOriginalMain <spider-cards-file>");
//            System.exit(1);
//        }

        Path inputPath = Path.of("SPIDER/cards88.txt").toAbsolutePath();
        RewriteResult result = SpiderOriginalSolver.solve(inputPath);
        if (!result.solved()) {
            System.out.println("No solution found for " + result.variant() + ".");
            System.out.println("Wrote " + result.outputFile());
            System.exit(2);
        }

        System.out.println("Solved " + result.variant() + " in " + result.steps().size() + " moves");
        for (String step : result.steps()) {
            System.out.println(step);
        }
        System.out.println("Wrote " + result.outputFile());
    }
}
