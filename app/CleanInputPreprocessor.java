package com.solvitaire.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class CleanInputPreprocessor {
    CleanSanitizedInput prepare(Path originalInput) {
        try {
            List<String> rawLines = Files.readAllLines(originalInput, StandardCharsets.UTF_8);
            List<String> cleanedLines = new ArrayList<>(rawLines.size());
            for (String line : rawLines) {
                String normalized = normalizeLine(line).trim();
                if (normalized.isEmpty() || normalized.startsWith("#")) {
                    continue;
                }
                cleanedLines.add(normalizeLine(line));
            }

            if (cleanedLines.isEmpty()) {
                throw new IllegalArgumentException("Input file is empty after removing comments: " + originalInput);
            }

            CleanVariant variant = CleanVariant.detect(cleanedLines.get(0));
            Path cleanupDir = Files.createTempDirectory("solvitaire-clean-");
            Path solverInput = cleanupDir.resolve(originalInput.getFileName().toString());
            Files.write(solverInput, cleanedLines, StandardCharsets.UTF_8);
            return new CleanSanitizedInput(originalInput.toAbsolutePath(), solverInput, cleanupDir, variant);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to prepare input file " + originalInput, exception);
        }
    }

    void cleanup(CleanSanitizedInput input) {
        if (input == null || input.cleanupDir() == null) {
            return;
        }

        try {
            Files.walk(input.cleanupDir())
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                    }
                });
        } catch (IOException ignored) {
        }
    }

    private static String normalizeLine(String line) {
        if (line != null && !line.isEmpty() && line.charAt(0) == '\ufeff') {
            return line.substring(1);
        }
        return line == null ? "" : line;
    }
}