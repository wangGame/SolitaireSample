package com.solvitaire.freecellclean;

/**
 * @param move 当前移动
 * @param auto 是否自动移动
 */
record SolutionMove(FreeCellMove move, boolean auto) {
    String describe(int index) {
        return String.format("%3d.\t %s%s", index, move.describe(), auto ? " (auto)" : "");
    }
}
