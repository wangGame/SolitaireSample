package com.solvitaire.rewrite;

import java.nio.file.Path;
import java.util.List;

public final class SpiderOriginalDebugMain {
    private SpiderOriginalDebugMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: java com.solvitaire.rewrite.SpiderOriginalDebugMain <cards-file>");
            System.exit(1);
        }
        List<String> lines = SpiderOriginalSolver.debugRootMoves(Path.of(args[0]));
        for (String line : lines) {
            System.out.println(line);
        }
    }
}
