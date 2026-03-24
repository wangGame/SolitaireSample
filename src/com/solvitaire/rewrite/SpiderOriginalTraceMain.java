package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class SpiderOriginalTraceMain {
    private SpiderOriginalTraceMain() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: java com.solvitaire.rewrite.SpiderOriginalTraceMain <spider-cards-file> <original-solution-file>");
            System.exit(1);
        }

        List<String> lines = SpiderOriginalSolver.traceOriginalPath(
            Path.of(args[0]).toAbsolutePath(),
            Path.of(args[1]).toAbsolutePath()
        );
        for (String line : lines) {
            System.out.println(line);
        }
    }
}
