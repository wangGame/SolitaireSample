package com.solvitaire.rewrite;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class RewriteOutputs {
    private RewriteOutputs() {
    }

    public static Path outputPathFor(Path inputPath) {
        String fileName = inputPath.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        String baseName = dotIndex >= 0 ? fileName.substring(0, dotIndex) : fileName;
        String extension = dotIndex >= 0 ? fileName.substring(dotIndex) : ".txt";
        return inputPath.resolveSibling(baseName + "_rewrite_solution" + extension);
    }

    public static void write(Path outputPath, String variantSlug, boolean solved, List<String> steps) throws IOException {
        write(outputPath, variantSlug, solved, steps, List.of());
    }

    public static void write(
        Path outputPath,
        String variantSlug,
        boolean solved,
        List<String> steps,
        List<String> trailerLines
    ) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("variant=" + variantSlug);
        lines.add("solved=" + solved);
        lines.add("moves=" + steps.size());
        lines.add("");
        if (steps.isEmpty()) {
            lines.add("No solution found.");
        } else {
            lines.addAll(steps);
        }
        if (!trailerLines.isEmpty()) {
            lines.add("");
            lines.addAll(trailerLines);
        }
        Files.write(outputPath, lines, StandardCharsets.UTF_8);
    }
}
