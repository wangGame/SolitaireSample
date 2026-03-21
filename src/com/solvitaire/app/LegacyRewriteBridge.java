package com.solvitaire.app;

import com.solvitaire.rewrite.RewriteOutputs;
import com.solvitaire.rewrite.RewriteResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class LegacyRewriteBridge {
    private LegacyRewriteBridge() {
    }

    public static RewriteResult solve(Path inputPath) throws IOException {
        CleanSolveResult result = new CleanLegacySolverRunner().solve(inputPath);
        List<String> steps = new ArrayList<>(result.steps());
        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(outputPath, result.variant().slug(), result.solved(), steps);
        Files.deleteIfExists(result.outputFile());
        return new RewriteResult(result.solved(), result.variant().displayName(), steps, outputPath);
    }
}
