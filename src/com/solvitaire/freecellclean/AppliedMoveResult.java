package com.solvitaire.freecellclean;

import java.util.List;

record AppliedMoveResult(FreeCellState state, List<FreeCellMove> autoMoves) {
}
