package com.solvitaire.rewrite;

import java.nio.file.Path;
import java.util.List;

public final class SpiderOriginalPrefixDebugMain {
    private SpiderOriginalPrefixDebugMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.err.println("Usage: SpiderOriginalPrefixDebugMain <deal-file> <solution-file> <prefix-steps>");
            System.exit(1);
        }

        List<String> lines = SpiderOriginalSolver.debugMovesFromOriginalPrefix(
            Path.of(args[0]),
            Path.of(args[1]),
            Integer.parseInt(args[2])
        );
        for (String line : lines) {
            System.out.println(line);
        }
    }
}
