package com.solvitaire.app;

import java.nio.file.Path;
import java.util.List;

record CleanSolveResult(CleanVariant variant, boolean solved, int moveCount, List<String> steps, Path outputFile) {
}