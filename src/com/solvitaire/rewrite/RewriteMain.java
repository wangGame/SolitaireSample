package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class RewriteMain {
    private RewriteMain() {
    }

    public static void main(String[] args) throws IOException {
//        if (args.length != 1) {
//            System.err.println("Usage: java com.solvitaire.rewrite.RewriteMain <cards-file>");
//            System.exit(1);
//        }

        Path inputPath = Path.of("sample/spider4/cards88.txt").toAbsolutePath();
        RewriteVariant variant = detectVariant(inputPath);
        switch (variant) {
            case FREECELL -> printResult(com.solvitaire.freecellclean.FreeCellRewriteBridge.solve(inputPath));
            case KLONDIKE -> printResult(KlondikeRewrite.solve(inputPath));
            case SPIDER -> printResult(SpiderRewrite.solve(inputPath));
            case PYRAMID -> printResult(PyramidRewrite.solve(inputPath));
            case TRIPEAKS -> printResult(TriPeaksRewrite.solve(inputPath));
        }
    }

    private static RewriteVariant detectVariant(Path inputPath) throws IOException {
        List<String> lines = Files.readAllLines(inputPath, StandardCharsets.UTF_8);
        for (String rawLine : lines) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (!line.isEmpty() && !line.startsWith("#")) {
                return RewriteVariant.detect(line);
            }
        }
        throw new IllegalArgumentException("Input file is empty: " + inputPath);
    }

    private static void printResult(RewriteResult result) {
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
