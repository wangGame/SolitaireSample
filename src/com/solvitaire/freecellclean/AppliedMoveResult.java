package com.solvitaire.freecellclean;

import java.util.List;

/**
 * 移动结果
 */
record AppliedMoveResult(FreeCellState state, List<FreeCellMove> autoMoves) {
}
