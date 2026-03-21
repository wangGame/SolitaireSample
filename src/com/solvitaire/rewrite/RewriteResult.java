package com.solvitaire.rewrite;

import java.nio.file.Path;
import java.util.List;

public record RewriteResult(boolean solved, String variant, List<String> steps, Path outputFile) {
}
