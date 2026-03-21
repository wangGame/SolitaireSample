package com.solvitaire.app;

import java.nio.file.Path;

record CleanSanitizedInput(Path originalInput, Path solverInput, Path cleanupDir, CleanVariant variant) {
}