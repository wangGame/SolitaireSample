package com.solvitaire.freecellclean;

import java.util.List;

/**
 *
 * @param solved 是否解决
 * @param moves 移动
 * @param expandedStates 探索状态
 * @param queuedStates
 * @param message
 */
record SolveResult(
    boolean solved,
    List<SolutionMove> moves,
    int expandedStates,
    int queuedStates,
    String message
) {
}
