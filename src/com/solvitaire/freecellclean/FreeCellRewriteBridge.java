package com.solvitaire.freecellclean;

import com.solvitaire.rewrite.RewriteOutputs;
import com.solvitaire.rewrite.RewriteResult;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class FreeCellRewriteBridge {
    private FreeCellRewriteBridge() {
    }

    public static RewriteResult solve(Path inputPath) throws IOException {
        ParsedFreeCellDeal deal = new FreeCellInputParser().parse(inputPath);
        SolveResult result = new FreeCellSolverEngine().solve(deal.state());

        List<String> steps = new ArrayList<>(result.moves().size());
        for (int index = 0; index < result.moves().size(); index++) {
            steps.add(result.moves().get(index).describe(index));
        }

        Path outputPath = RewriteOutputs.outputPathFor(inputPath);
        RewriteOutputs.write(
            outputPath,
            "freecell",
            result.solved(),
            steps,
            List.of(
                "expandedStates=" + result.expandedStates(),
                "queuedStates=" + result.queuedStates(),
                "message=" + result.message()
            )
        );
        return new RewriteResult(result.solved(), "FreeCell", steps, outputPath);
    }
}
