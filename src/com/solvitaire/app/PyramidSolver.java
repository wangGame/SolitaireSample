/*
 * Decompiled with CFR 0.152.
 */
package com.solvitaire.app;

import java.io.File;
import java.util.HashMap;

/*
 * Renamed from com.solvitaire.app.of
 */
final class PyramidSolver
extends BaseSolver {
    private int a;

    PyramidSolver(SolverContext SolverContext2) {
        super(SolverContext2, 330);
        this.f = 7;
        this.q = false;
        this.n = 1;
        this.o = 52;
    }

    @Override
    final String getSolverName() {
        return "Pyramid";
    }

    @Override
    final boolean initializeSolver() {
        this.initializeBaseState();
        this.e = String.valueOf(this.d.workspaceRoot) + "pyramid" + File.separator;
        this.g = new int[this.f][this.f];
        this.r = new int[this.f][this.f];
        this.y = new int[24][1];
        if (this.C) {
            if (this.d.d <= 4) {
                this.d.log("Running Pyramid");
            }
            this.d.bridge = new PyramidBridge(this);
            this.d.syncLegacyAliases();
            if (this.d.d <= 3) {
                this.d.log("Auto constructed");
            }
            this.d.bridge.d();
        }
        if (!this.d.bridge.e()) {
            return false;
        }
        this.d.searchState = new GameState(this.d.initialState, true);
        this.d.searchState.syncLegacyAliases();
        this.d.syncLegacyAliases();
        this.F = 0;
        this.G = 0;
        this.a = this.d.files.l;
        if (this.d.d <= 5 && this.a > 0) {
            this.d.log("Current score is now " + this.a);
        }
        return true;
    }

    @Override
    final void search(int n2, int n3) {
        this.a(n2, n3, 7);
    }

    private void a(int n2, int n3, int n4) {
        int n5;
        this.l();
        if (this.d.searchState.depth > this.w) {
            return;
        }
        if (this.d.N++ % 100000L == 0L) {
            this.b(4);
        }
        if (!this.B) {
            if (this.d.R < 0) {
                PyramidSolver PyramidSolver2 = this;
                n5 = PyramidSolver2.a(PyramidSolver2.d.aT, n2, true);
                if (!this.E && this.d.t && this.d.l != 1 && this.d.l != 3) {
                    n5 = 0;
                }
                if (!(this.d.files.a || this.E || this.d.t)) {
                    if (n5 != 2) {
                        if (this.d.files.b == 3) {
                            this.d.files.m += this.G;
                        } else if (this.d.files.b == 6) {
                            this.d.files.l = this.F;
                            if (this.d.d <= 5) {
                                this.d.log("Using best score as accumulated score giving " + this.d.files.l);
                            }
                        } else if (this.d.files.b != 4) {
                            String string = "Could not find a solution";
                            SolverContext SolverContext2 = this.d;
                            SolverContext2.a(string, false);
                            return;
                        }
                    }
                    this.d.log("*** ALLOWING BOARD NOT COMPLETED");
                    this.d.bridge.a(this.d.bestSolutionState, null, false, true, false);
                    CardStack CardStack2 = this.d.initialState.a[7].f[0];
                    CardStack CardStack3 = this.d.initialState.a[8].f[0];
                    if (CardStack2.d == null && CardStack3.d == null) {
                        if (this.d.d <= 5) {
                            this.d.log("Feed and pile both null so redeal immediately");
                        }
                    } else {
                        PyramidSolver PyramidSolver3 = this;
                        int n6 = PyramidSolver3.a(PyramidSolver3.d.aY.d, this.d.bestSolutionState.depth);
                        if (this.d.d <= 5) {
                            this.d.log("There are " + n6 + " flips in bestMoves");
                        }
                        n6 = 3 - n6;
                        int n7 = 0;
                        while (n6 > 0) {
                            n5 = this.a(CardStack2, CardStack3, false);
                            if (this.d.d <= 5) {
                                this.d.log(String.format("Dealt %08x to get to re-deal icon", n5));
                            }
                            this.d.bestSolutionState.d[this.d.bestSolutionState.depth] = n5;
                            if (this.d.bestSolutionState.depth > 0) {
                                this.d.bestSolutionState.g[this.d.bestSolutionState.depth] = this.d.bestSolutionState.g[this.d.bestSolutionState.depth - 1];
                            }
                            ++this.d.bestSolutionState.depth;
                            if ((n5 >> 16 & 0xFF) > 0) {
                                --n6;
                            }
                            ++n7;
                        }
                        n5 = 0;
                        while (n5 < n7) {
                            PyramidSolver PyramidSolver4 = this;
                            PyramidSolver4.a(PyramidSolver4.d.aY.d[this.d.bestSolutionState.depth - n5 - 1], CardStack2, CardStack3, false);
                            ++n5;
                        }
                        int n8 = this.d.bestSolutionState.depth - 1;
                        this.d.bestSolutionState.d[n8] = this.d.bestSolutionState.d[n8] & 0xFF00FFFF;
                    }
                    this.d.bestSolutionState.d[this.d.bestSolutionState.depth] = Move.a(24, 0, null, null);
                    ++this.d.bestSolutionState.depth;
                    this.b(false);
                    if (this.d.d <= 5) {
                        this.d.log("Issuing play to invoke new deal");
                    }
                    this.d.solver.a(5, this.d.bestSolutionState, "Best moves(board incomplete)");
                    this.d.bridge.a(this.d.bestSolutionState, null, true, true, false);
                    if (this.d.d <= 5) {
                        this.d.log("Flagging SOLVED to exit and process new deal");
                    }
                    n5 = 2;
                    this.B = true;
                }
            } else {
                PyramidSolver PyramidSolver5 = this;
                int n9 = n2;
                GameState GameState2 = PyramidSolver5.d.aT;
                PyramidSolver PyramidSolver6 = PyramidSolver5;
                n5 = PyramidSolver5.a(GameState2, n9, false);
            }
            if (n5 == 2) {
                if (this.d.d <= 5) {
                    this.d.log("***testSolved says solved, initialCredit was " + this.d.R);
                }
                this.D = 999;
            } else if (n5 == 1) {
                return;
            }
        }
        if (this.D < 0 && !this.l(n4)) {
            if (this.D < 0 && (n4 & 1) != 0) {
                if (this.d.d <= 2) {
                    this.d.log("Depth " + this.d.searchState.depth + " try pyramid join");
                }
                this.c(1, n2);
            }
            if (this.D < 0 && (n4 & 4) != 0) {
                if (this.d.d <= 2) {
                    this.d.log("Depth " + this.d.searchState.depth + " try from pile");
                }
                this.c(3, n2);
            }
            if (this.D < 0 && (n4 & 2) != 0) {
                if (this.d.d <= 2) {
                    this.d.log("Depth " + this.d.searchState.depth + " try from feed");
                }
                this.c(2, n2);
            }
            if (this.D < 0 && (n4 & 2) != 0) {
                if (this.d.d <= 2) {
                    this.d.log("Depth " + this.d.searchState.depth + " try from pile to feed");
                }
                this.c(4, n2);
            }
            if (this.D < 0) {
                if (this.d.d <= 3) {
                    this.d.log("At level " + this.d.searchState.depth + " dealindex " + this.d.searchState.dealIndex + " try a deal");
                }
                PyramidSolver PyramidSolver7 = this;
                n5 = PyramidSolver7.a(PyramidSolver7.d.aT.a[7].f[0], this.d.searchState.a[8].f[0], true);
                if (n5 > 0) {
                    this.d.searchState.d[this.d.searchState.depth] = n5;
                    ++this.d.searchState.depth;
                    if (this.d.d <= 3) {
                        this.d.log("Recursing after deal move:" + Move.a(n5));
                    }
                    this.a(-1, n3, 2);
                    if (this.d.d <= 3) {
                        this.d.log("Returned after trying deal move:" + Move.a(n5) + " with index " + this.d.searchState.dealIndex + " backout " + this.D);
                    }
                    --this.d.searchState.depth;
                    this.a(n5, this.d.searchState.a[7].f[0], this.d.searchState.a[8].f[0], true);
                }
            }
        }
        if (this.D >= 0) {
            --this.D;
            if (this.d.d <= 1) {
                this.d.log("Backout now " + this.D);
            }
        }
    }

    private boolean b(CardStack CardStack2, boolean bl) {
        CardStack CardStack3 = this.a(true);
        while (CardStack3 != null) {
            if (CardStack2.c == CardStack3.c && CardStack2.b.a == CardStack3.b.a) break;
            CardStack3 = this.a(CardStack3, true);
        }
        return CardStack3 != null;
    }

    final CardStack a(boolean bl) {
        CardStack CardStack2 = bl ? this.d.initialState.a[this.f - 1].f[0] : this.d.searchState.a[this.f - 1].f[0];
        if (!CardStack2.h()) {
            CardStack2 = this.a(CardStack2, bl);
        }
        return CardStack2;
    }

    @Override
    final long computeStateHash() {
        long l2 = 0L;
        for (Object object : this.d.searchState.a[7].f[0].e) {
            int n2 = 0;
            while (n2 < 24) {
                if (((CardRun)object).c[0].g == this.y[n2][0]) {
                    l2 |= 1L << n2;
                    break;
                }
                ++n2;
            }
            if (n2 != 24) continue;
            String string = "Logic error processing deck";
            object = this.d;
            ((SolverContext)object).a(string, false);
        }
        for (Object object : this.d.searchState.a[8].f[0].e) {
            int n3 = 0;
            while (n3 < 24) {
                if (((CardRun)object).c[0].g == this.y[n3][0]) {
                    l2 |= 1L << n3;
                    break;
                }
                ++n3;
            }
            if (n3 != 24) continue;
            String string = "Logic error processing deck";
            object = this.d;
            ((SolverContext)object).a(string, false);
        }
        l2 <<= 2;
        l2 |= (long)this.d.searchState.dealIndex;
        l2 <<= 5;
        l2 |= (long)this.d.searchState.a[8].f[0].e.size();
        l2 <<= 28;
        long l3 = 1L;
        int n4 = 0;
        while (n4 < 7) {
            int n5 = 0;
            while (n5 <= n4) {
                if (this.d.searchState.a[n4].f[n5].h()) {
                    l2 |= l3;
                }
                l3 <<= 1;
                ++n5;
            }
            ++n4;
        }
        return l2;
    }

    private CardStack f(CardStack CardStack2) {
        return this.a(CardStack2, false);
    }

    final CardStack a(CardStack CardStack2, boolean bl) {
        CardStack CardStack3 = null;
        StackGroup[] StackGroupArray = bl ? this.d.initialState.a : this.d.searchState.a;
        int n2 = CardStack2.b.a;
        while (n2 >= 0) {
            int n3 = 0;
            while (n3 < StackGroupArray[n2].f.length) {
                if (!(n2 == CardStack2.b.a && n3 <= CardStack2.c || !StackGroupArray[n2].f[n3].h() || n2 != this.f - 1 && (StackGroupArray[n2 + 1].f[n3].h() || StackGroupArray[n2 + 1].f[n3 + 1].h()))) {
                    CardStack3 = StackGroupArray[n2].f[n3];
                    break;
                }
                ++n3;
            }
            if (CardStack3 != null) break;
            --n2;
        }
        return CardStack3;
    }

    static void c(CardStack CardStack2) {
        int n2 = CardStack2.b.a;
        if (n2 == 7 || n2 == 8) {
            CardStack2.b.f[1].a(CardStack2.e());
            return;
        }
        CardStack2.j();
    }

    static void d(CardStack CardStack2) {
        int n2 = CardStack2.b.a;
        if (n2 == 7 || n2 == 8) {
            CardStack CardStack3 = CardStack2;
            CardStack3.a(CardStack3.b.f[1].e());
            return;
        }
        CardStack2.i();
    }

    private boolean c(CardStack CardStack2, int n2) {
        boolean bl = false;
        int n3 = CardStack2.c();
        if (n3 == 13) {
            bl = true;
            int n4 = Move.a(CardStack2);
            PyramidSolver.c(CardStack2);
            if (this.d.d <= 2) {
                this.d.log("King " + n3 + " on " + CardStack2.c + " hidden");
            }
            this.d.searchState.d[this.d.searchState.depth] = n4;
            ++this.d.searchState.depth;
            this.a += 5;
            this.a(n4, 0, n2);
            this.a -= 5;
            --this.d.searchState.depth;
            PyramidSolver.d(CardStack2);
            if (this.d.d <= 2) {
                this.d.log("King " + n3 + " on " + CardStack2.c + " made visible again");
            }
        }
        if (this.D >= 0) {
            --this.D;
            if (this.d.d <= 1) {
                this.d.log("Backout now " + this.D);
            }
        }
        return bl;
    }

    private boolean l(int n2) {
        PyramidSolver PyramidSolver2 = this;
        boolean bl = PyramidSolver2.c(PyramidSolver2.d.aT.a[7].f[0], n2);
        if (!bl && (n2 & 1) != 0) {
            CardStack CardStack2 = this.a(false);
            while (CardStack2 != null) {
                if (this.D > 0 || (bl = this.c(CardStack2, 7))) {
                    break;
                }
                CardStack2 = this.a(CardStack2, false);
            }
        }
        return bl;
    }

    private void c(int n2, int n3) {
        block12: {
            if (this.d.d <= 3) {
                this.d.log("Entered dojoins for mode " + n2);
            }
            if (n2 == 1) {
                CardStack CardStack2 = this.a(false);
                while (CardStack2 != null) {
                    if (this.D <= 0) {
                        CardStack CardStack3 = this.f(CardStack2);
                        while (CardStack3 != null) {
                            if (this.D > 0) break;
                            this.a(CardStack3, CardStack2, n2, 7);
                            CardStack3 = this.f(CardStack3);
                        }
                        CardStack2 = this.f(CardStack2);
                        continue;
                    }
                    break block12;
                }
                return;
            }
            if (n2 == 3) {
                CardStack CardStack4 = this.a(false);
                while (CardStack4 != null) {
                    if (this.D <= 0) {
                        this.a(CardStack4, this.d.searchState.a[8].f[0], n2, 7);
                        CardStack4 = this.f(CardStack4);
                        continue;
                    }
                    break block12;
                }
                return;
            }
            if (n2 == 2) {
                CardStack CardStack5 = this.a(false);
                while (CardStack5 != null) {
                    if (this.D <= 0) {
                        this.a(CardStack5, this.d.searchState.a[7].f[0], n2, 7);
                        CardStack5 = this.f(CardStack5);
                        continue;
                    }
                    break block12;
                }
                return;
            }
            if (n2 == 4) {
                PyramidSolver PyramidSolver2 = this;
                PyramidSolver2.a(PyramidSolver2.d.aT.a[8].f[0], this.d.searchState.a[7].f[0], n2, 6);
                return;
            }
            String string = "Invalid mode " + n2;
            SolverContext SolverContext2 = this.d;
            SolverContext2.a(string, false);
        }
    }

    private void a(CardStack CardStack2, CardStack CardStack3, int n2, int n3) {
        if (CardStack2 == CardStack3) {
            return;
        }
        if (CardStack3.d == null) {
            return;
        }
        int n4 = CardStack3.d.a;
        if (CardStack2.c() + CardStack3.c() == 13) {
            if (this.d.d <= 3) {
                this.d.log("Paired " + CardStack2 + ":" + CardStack2.b() + " and " + CardStack3 + ":" + CardStack3.b());
            }
            PyramidSolver.c(CardStack3);
            PyramidSolver.c(CardStack2);
            this.d.searchState.d[this.d.searchState.depth] = n4 = Move.a(n4, CardStack3, CardStack2);
            ++this.d.searchState.depth;
            long l2 = this.computeStateHash();
            if (this.b(l2) < 0) {
                this.a(l2);
                if (this.d.d <= 3) {
                    this.d.log("Join mode " + n2 + " productive for src " + CardStack3 + " and dest " + CardStack2);
                }
                this.a += 5;
                this.a(n4, 0, n3);
                this.a -= 5;
            }
            --this.d.searchState.depth;
            if (this.d.d <= 3) {
                this.d.log("Restored " + CardStack2 + ":" + CardStack2.b() + " and " + CardStack3 + ":" + CardStack3.b() + " backout " + this.D);
            }
            PyramidSolver.d(CardStack2);
            PyramidSolver.d(CardStack3);
        }
    }

    @Override
    final void dumpState(int n2, boolean bl) {
        if (this.d.d <= n2) {
            this.b(n2);
            this.a(n2, this.d.searchState.a[7]);
            this.a(n2, this.d.searchState.a[8]);
            n2 = 0;
            while (n2 < this.f) {
                StringBuffer stringBuffer = new StringBuffer();
                int n3 = 0;
                while (n3 < 7 - n2) {
                    stringBuffer.append("  ");
                    ++n3;
                }
                n3 = 0;
                while (n3 <= n2) {
                    if (this.d.searchState.a[n2].f[n3].h() && this.d.searchState.a[n2].f[n3].d != null) {
                        stringBuffer.append(this.d.searchState.a[n2].f[n3].d.c[0]);
                    } else {
                        stringBuffer.append("   ");
                    }
                    stringBuffer.append(" ");
                    ++n3;
                }
                this.d.log(stringBuffer.toString());
                ++n2;
            }
        }
    }

    @Override
    final int a(CardStack CardStack2) {
        return 0;
    }

    @Override
    final boolean a(CardStack CardStack2, CardStack CardStack3) {
        return false;
    }

    @Override
    final int a(GameState GameState2, boolean bl, int n2, int n3) {
        if (bl) {
            return 0;
        }
        if (GameState2 == null) {
            return 0;
        }
        if (GameState2.a == null) {
            return 0;
        }
        int remainingMatches = n2 > 0 ? 1 : 4;
        int n5 = 6;
        while (n5 >= 0) {
            int n6 = 0;
            while (n6 < 7) {
                if (n6 > n5) break;
                CardStack CardStack2 = GameState2.a[n5].f[n6];
                if (CardStack2.h() && PyramidSolver.a(CardStack2.d.c[0], n2, n3) && --remainingMatches == 0) {
                    return 0;
                }
                ++n6;
            }
            --n5;
        }
        for (CardRun CardRun2 : GameState2.a[7].f[0].e) {
            if (PyramidSolver.a(CardRun2.c[0], n2, n3) && --remainingMatches == 0) {
                return 0;
            }
        }
        for (CardRun CardRun3 : GameState2.a[8].f[0].e) {
            if (PyramidSolver.a(CardRun3.c[0], n2, n3) && --remainingMatches == 0) {
                return 0;
            }
        }
        return remainingMatches;
    }

    @Override
    final boolean f() {
        return true;
    }

    @Override
    final int a(GameState GameState2, boolean bl) {
        if (bl) {
            return 0;
        }
        if (GameState2 == null) {
            return 0;
        }
        if (GameState2.a == null) {
            return 0;
        }
        int scoreBonus = 0;
        int[] nArray = new int[]{500, 250, 150, 100, 75, 50, 25};
        int n2 = 6;
        while (n2 >= 0) {
            int n3 = 0;
            while (n3 < 7) {
                if (n3 > n2 || GameState2 == null || GameState2.a[n2].f[n3].h()) break;
                ++n3;
            }
            if (n3 <= n2) break;
            scoreBonus += nArray[n2];
            --n2;
        }
        int n4 = this.a + scoreBonus;
        if (this.d.d <= 3) {
            this.b(9);
            this.d.log("Current score is " + n4);
        }
        return n4;
    }

    @Override
    final boolean a(GameState GameState2, int n2) {
        if (GameState2 == null) {
            return false;
        }
        if (GameState2.a == null) {
            return false;
        }
        boolean bl = !GameState2.a[0].f[0].h();
        return bl;
    }

    @Override
    final boolean loadStateFromLines(String object, String[] stringArray, int n2) {
        Object object2;
        int n3;
        if (n2 != 9) {
            String string = "Pyramid input file must have 8 rows of cards";
            this.d.invalidInput(string, false);
        }
        int n4 = 0;
        while (n4 < 7) {
            String[] stringArray2 = stringArray[n4 + 1].split(",");
            int n5 = 0;
            while (n5 < 7) {
                n3 = 0;
                if (n5 <= n4) {
                    object2 = stringArray2[n5];
                    n3 = this.d.b((String)object2);
                    if (this.d.d <= 2) {
                        this.d.log("Loading card " + n3 + " into pyramid " + (n4 * 10 + n5));
                    }
                    object2 = this.d.initialState.a[n4].f[n5];
                    ((CardStack)object2).a(new CardRun(this.b((CardStack)object2, n3)));
                }
                this.g[n4][n5] = n3;
                ++n5;
            }
            ++n4;
        }
        try {
            String[] stringArray3 = stringArray[8].split(",");
            n2 = 0;
            while (n2 < 24) {
                String string = stringArray3[n2];
                this.y[n2][0] = n3 = this.d.b(string);
                if (this.d.d <= 2) {
                    this.d.log("Loading card " + n3 + " into deck level " + n2);
                }
                object2 = this.d.initialState.a[7].f[0];
                ((CardStack)object2).c(new CardRun(this.b((CardStack)object2, n3)));
                ++n2;
            }
        }
        catch (ArrayIndexOutOfBoundsException arrayIndexOutOfBoundsException) {
            String string = "Less than 24 cards in the deal pile";
            SolverContext SolverContext2 = this.d;
            SolverContext2.a(string, false);
        }
        return this.b(1, true);
    }

    @Override
    final void a(HashMap hashMap, int n2, String string) {
        int n3;
        Integer n4 = n2;
        Integer n5 = (Integer)hashMap.get(n4);
        if (n5 == null) {
            n3 = 1;
        } else {
            n3 = n5;
            ++n3;
        }
        if (this.d.d <= 2) {
            this.d.log("Adding " + string + " card " + n2 + " giving " + n3);
        }
        hashMap.put(n4, n3);
    }

    @Override
    final void appendBoardState(StringBuffer stringBuffer) {
        stringBuffer.append(String.valueOf(SolverContext.i[this.d.h]) + "\n# Stacks:\n");
        int n2 = 0;
        while (n2 < this.f) {
            int n3 = this.f - n2 - 1;
            while (n3 > 0) {
                stringBuffer.append("   ");
                --n3;
            }
            n3 = 0;
            while (n3 < 7) {
                if (this.g[n2][n3] == 0) break;
                stringBuffer.append(PyramidSolver.i(this.g[n2][n3]));
                stringBuffer.append(", ");
                ++n3;
            }
            stringBuffer.append("\n");
            ++n2;
        }
        stringBuffer.append("# Deck:\n");
        n2 = 0;
        while (n2 < 24) {
            stringBuffer.append(PyramidSolver.i(this.y[n2][0]));
            stringBuffer.append(",");
            ++n2;
        }
    }

    @Override
    final StringBuffer createStateHeader(String string, int n2) {
        return new StringBuffer(String.valueOf(string) + "[" + n2 + "]: ");
    }

    @Override
    final void a(int n2) {
    }

    private int c(CardStack CardStack2, CardStack CardStack3) {
        int n2 = 0;
        if (CardStack2.d != null) {
            String string = "Cannot restore feed to non-empty feedstack";
            Object object = this.d;
            ((SolverContext)object).a(string, false);
        }
        for (Object object : CardStack3.e) {
            ++n2;
            CardStack2.c((CardRun)object);
        }
        CardStack3.f();
        return n2;
    }

    private void d(CardStack CardStack2, CardStack CardStack3) {
        if (CardStack3.d != null) {
            String string = "Cannot unrestore feed to non-empty pilestack";
            Object object = this.d;
            ((SolverContext)object).a(string, false);
        }
        for (Object object : CardStack2.e) {
            CardStack3.c((CardRun)object);
        }
        CardStack2.f();
    }

    final int a(CardStack CardStack2, CardStack CardStack3, boolean bl) {
        int n2;
        int n3 = bl ? (this.d.searchState.dealIndex == 2 ? 1 : 0) : (this.d.initialState.dealIndex == 2 ? 1 : 0);
        if (bl && n3 != 0 && CardStack2.e.size() < 2) {
            if (this.d.d <= 3) {
                this.d.log("End of deal tries");
            }
            return -1;
        }
        n2 = 0;
        int n4 = 0;
        int n5 = 0;
        CardRun CardRun2 = CardStack2.e();
        if (CardRun2 != null) {
            CardStack3.a(CardRun2);
            n2 = CardRun2.c[0].f;
            if (this.d.d <= 3) {
                this.d.log("Moving " + CardRun2.c[0] + " to pile");
            }
        } else {
            ++n4;
        }
        if (CardStack2.d == null) {
            if (CardStack3.d == null) {
                if (this.d.d <= 3) {
                    this.d.log(" Pilestack empty? " + (CardStack3.d == null) + " = retracing");
                }
                return -1;
            }
            if (bl) {
                ++this.d.searchState.dealIndex;
            } else {
                ++this.d.initialState.dealIndex;
            }
            n5 = this.c(CardStack2, CardStack3);
            if (this.d.d <= 3) {
                this.d.log("Deal index now work:" + this.d.searchState.dealIndex + " auto:" + this.d.initialState.dealIndex + " flipping pile remaining of " + n5 + " cards");
            }
            ++n4;
        }
        return Move.a(8, n4, n5, n2);
    }

    final void a(int n2, CardStack CardStack2, CardStack CardStack3, boolean bl) {
        if ((n2 = n2 >> 16 & 0xFF) != 0) {
            this.d(CardStack2, CardStack3);
            if (bl) {
                --this.d.searchState.dealIndex;
            } else {
                --this.d.initialState.dealIndex;
            }
        }
        if (n2 < 2) {
            CardRun CardRun2 = CardStack3.e();
            if (this.d.d <= 3) {
                this.d.log("Undeal card " + CardRun2.c[0]);
            }
            CardStack2.a(CardRun2);
        }
    }

    @Override
    final int a(HashMap hashMap) {
        int n2 = 0;
        int n3 = 0;
        while (n3 < this.f) {
            int n4 = 0;
            while (n4 < this.f) {
                if (n4 <= n3) {
                    ++n2;
                    this.a(hashMap, this.d.initialState.a[n3].f[n4].b(), "pyramid");
                }
                ++n4;
            }
            ++n3;
        }
        n3 = 0;
        while (n3 < 24) {
            if (this.y[n3][0] == 0) break;
            this.a(hashMap, this.y[n3][0], "deal ");
            ++n2;
            ++n3;
        }
        return n2;
    }

    @Override
    final void g() {
        int n2 = 0;
        while (n2 < 7) {
            if (this.d.initialState.a[n2] == null) {
                return;
            }
            int n3 = 0;
            while (n3 < this.d.initialState.a[n2].f.length) {
                Object object = this.d.initialState.a[n2].f[n3];
                if (((CardStack)object).h()) {
                    object = ((CardStack)object).d;
                    if (object != null && ((CardRun)object).a > 0) {
                        this.r[n3][n2] = ((CardRun)object).c[0].g == 0 ? (!this.B && n3 == this.d.bridge.a && n2 == this.d.bridge.b ? 3 : 2) : 4;
                    }
                } else {
                    this.r[n3][n2] = 0;
                }
                ++n3;
            }
            ++n2;
        }
    }

    @Override
    final int[] d() {
        String string = "Pyramid does not support unknown cards";
        SolverContext SolverContext2 = this.d;
        SolverContext2.a(string, false);
        return null;
    }

    @Override
    final int a(CardStack CardStack2, CardStack CardStack3, int n2) {
        if (CardStack2.h() && CardStack3.h()) {
            if (CardStack2.b.a < 7 && !this.b(CardStack2, true)) {
                return -1;
            }
            if (CardStack3.b.a < 7 && !this.b(CardStack3, true)) {
                return -1;
            }
            if (CardStack2.c() + CardStack3.c() == 13) {
                int n3 = Move.a(1, CardStack2, CardStack3);
                this.k(n3);
                return n3;
            }
            if (CardStack2.b.a == 7 && CardStack3.b.a == 8 || CardStack2.b.a == 8 && CardStack3.b.a == 7) {
                int n4;
                int n5 = n4 = this.h();
                if ((n4 >> 16 & 0xFF) > 0) {
                    this.d.an.h();
                }
                return n4;
            }
        }
        return -1;
    }

    @Override
    final int b(CardStack CardStack2) {
        int n2 = -1;
        if (CardStack2.h()) {
            if (CardStack2.b.a < 7 && !this.b(CardStack2, true)) {
                return -1;
            }
            if (CardStack2.d != null && CardStack2.d.c[0].f == 13) {
                n2 = Move.a(CardStack2);
                this.k(n2);
            }
        } else {
            n2 = this.h();
        }
        return n2;
    }

    private int a(int[] nArray, int n2) {
        int n3 = 0;
        --n2;
        while (n2 >= 0) {
            int n4 = nArray[n2];
            int n5 = n4;
            n5 = n4;
            if ((n4 >> 24 & 8) != 0 && ((n5 = this.d.initialState.d[n2]) >> 16 & 0xFF) > 0) {
                ++n3;
            }
            --n2;
        }
        return n3;
    }

    private int n() {
        if (this.d.ag) {
            PyramidSolver PyramidSolver2 = this;
            return PyramidSolver2.a(PyramidSolver2.d.aS.d, this.d.W);
        }
        PyramidSolver PyramidSolver3 = this;
        return PyramidSolver3.a(PyramidSolver3.d.aZ.d, this.d.playbackState.depth);
    }

    @Override
    final int h() {
        if (this.d.d <= 4) {
            this.d.log("Pyramid try deal");
        }
        CardStack CardStack2 = this.d.initialState.a[7].f[0];
        CardStack CardStack3 = this.d.initialState.a[8].f[0];
        int n2 = 0;
        int n3 = 0;
        int n4 = 0;
        int n5 = CardStack2.e.size();
        int n6 = CardStack3.e.size();
        if (n5 > 0) {
            n2 = CardStack2.d.c[0].f;
            if (n5 == 1) {
                n3 = 1;
                n4 = n6 + 1;
                if (this.n() > 1) {
                    if (this.d.d <= 4) {
                        this.d.log("Pyramid flip count " + this.n() + " so returning");
                    }
                    return -1;
                }
            }
        } else {
            n3 = 2;
            if (n6 == 0) {
                if (this.d.d <= 4) {
                    this.d.log("Deal stacks both empty, deal not possible");
                }
                return -1;
            }
            n4 = n6;
            if (this.n() > 1) {
                if (this.d.d <= 4) {
                    this.d.log("Pyramid flip count " + this.n() + " so returning");
                }
                return -1;
            }
        }
        int n7 = Move.a(8, n3, n4, n2);
        this.k(n7);
        return n7;
    }

    @Override
    final boolean b(int n2, int n3) {
        if (n2 == n3) {
            return true;
        }
        n3 = n2 & 0xFF;
        int n4 = n2 & 0xFF00;
        int n5 = n2 & 0xFF;
        return n4 == n5 && n3 == (n2 &= 0xFF00);
    }
}


