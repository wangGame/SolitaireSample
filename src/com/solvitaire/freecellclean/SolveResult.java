package com.solvitaire.freecellclean;

import java.util.List;

record SolveResult(
    boolean solved,
    List<SolutionMove> moves,
    int expandedStates,
    int queuedStates,
    String message
) {
}
