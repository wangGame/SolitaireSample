package com.solvitaire.rewrite;

import java.nio.file.Path;

public final class SpiderOriginalPrefixMain {
    private SpiderOriginalPrefixMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("Usage: SpiderOriginalPrefixMain <deal-file> <solution-file> <prefix-steps>");
            System.exit(1);
        }

        RewriteResult result = SpiderOriginalSolver.solveFromOriginalPrefix(
            Path.of(args[0]),
            Path.of(args[1]),
            Integer.parseInt(args[2])
        );
        System.out.println("Solved " + result.variant() + " in " + result.steps().size() + " moves");
        for (int index = 0; index < result.steps().size(); index++) {
            System.out.printf("%3d.\t %s%n", index, result.steps().get(index));
        }
    }
}
