/*
 * Decompiled with CFR 0.152.
 */
package com.solvitaire.app;

import com.solvitaire.app.Move;
import com.solvitaire.app.Card;
import com.solvitaire.app.GameState;
import com.solvitaire.app.CardRun;
import com.solvitaire.app.SolverContext;
import com.solvitaire.app.BaseSolver;
import com.solvitaire.app.SpiderBridge;
import com.solvitaire.app.CardStack;
import com.solvitaire.app.StackGroup;
import java.io.File;
import java.util.HashMap;
import java.util.Set;

/*
 * Renamed from com.solvitaire.app.oq
 */
final class SpiderSolver
extends BaseSolver {
    private int[] b;
    private int[] c = new int[]{30, 60, 30, 30, 30, 30, 30};
    private int[] H = new int[]{30, 60, 75, 75, 30, 30, 30};
    private int[] I = this.c;
    private double[] J = new double[]{0.0, 0.0, -3.0, -2.0, 0.0, 0.0, 0.0};
    private int[] K = new int[]{100, 150, 400, 400, 180, 500, 500};
    private double[] L = new double[]{-50.0, -50.0, -60.0, -40.0, -3.0, -27.0, -9.0};
    private int M = 7;
    private int N = 30;
    private int[] O = new int[]{-15, -4, -5, -5, -15};
    private int P;
    private int Q;
    private int R;
    private int S;
    private int T;
    private int U;
    private int[] V;
    private int[] W = new int[]{-30, -10, -20, -20, -30};
    private int[] X = new int[]{-10, -10, -10, -10, -10};
    private int[][] Y;
    private int Z = 0;
    private int aa = 0;
    private int ab = 0;
    private int ac = 0;
    private int ad = 0;
    private int ae = 0;
    private int af = 0;
    private int ag = 0;
    private boolean ah;
    private boolean ai = false;
    private int aj;
    int[] a = new int[8];
    private int maxDealRows;
    static private int[] suitCompletionMasks;

    static {
        int[] nArray = new int[5];
        nArray[1] = 1;
        nArray[2] = 16;
        nArray[3] = 256;
        nArray[4] = 4096;
        suitCompletionMasks = new int[]{1, 2, 4, 8, 16, 32, 1024, 2048, 256, 512};
    }

    SpiderSolver(SolverContext om_02) {
        super(om_02, 2000);
        this.f = 10;
        this.n = 2;
        this.o = 104;
        this.v = 5;
        this.q = true;
    }

    @Override
    final String getSolverName() {
        return "Spider";
    }

    @Override
    final boolean initializeSolver() {
        this.g = new int[50][this.f];
        this.h = new int[this.f];
        this.i = new int[this.f];
        this.r = new int[this.f][10];
        this.y = new int[5][this.f];
        this.a = new int[8];
        this.maxDealRows = this.M;
        this.j = this.K;
        this.k = this.L;
        this.l = this.N;
        this.Y = new int[this.maxDealRows][10];
        this.initializeBaseState();
        this.e = String.valueOf(this.d.workspaceRoot) + "spider" + File.separator;
        if (this.C) {
            if (this.d.d <= 4) {
                this.d.log("Running Spider");
            }
            this.d.bridge = new SpiderBridge(this);
            this.d.syncLegacyAliases();
            if (this.d.d <= 3) {
                this.d.log("Auto constructed");
            }
            this.d.bridge.d();
        }
        this.p = 0;
        if (!this.d.bridge.e()) {
            return false;
        }
        this.d.searchState = new GameState(this.d.initialState, true);
        this.d.searchState.syncLegacyAliases();
        this.d.syncLegacyAliases();
        if (this.d.d <= 4) {
            this.d.log("Max club " + this.d.fontStats.e + " min spade " + this.d.fontStats.f);
        }
        this.a((CardStack)null);
        this.ah = false;
        this.F = 0;
        this.G = 0;
        this.aj = this.d.files.l;
        this.ai = false;
        return true;
    }

    @Override
    final void search(int n2, int n3) {
        this.a(n2, n3, false);
    }

    private void a(int n2, int n3, boolean bl) {
        int n4;
        int n5;
        if (this.d.ai) {
            this.d.ai = false;
            this.P = this.O[this.p];
            this.Q = 7;
            this.R = 13;
            this.S = -15;
            this.T = 27;
            this.U = 37;
            this.V = this.W;
            this.b = this.H;
            if (this.d.files.maxMoves < 999) {
                this.ah = false;
                this.ai = true;
                this.Q = this.Q * 200 / (this.d.files.maxMoves + 80);
                this.R = this.R * 200 / (this.d.files.maxMoves + 80);
                this.T = this.T * 200 / (this.d.files.maxMoves + 50);
                this.U = this.U * 200 / (this.d.files.maxMoves + 50);
                this.V = this.X;
                this.b = this.I;
            } else {
                this.ah = true;
                this.d.Q += -300;
                n5 = this.d.searchState.depth + 5;
                if (this.d.d < 3) {
                    this.d.log("Expose triggered, complexity to " + this.d.Q + " target depth now " + n5 + " do expose solve");
                }
                this.a(n2, n5, false);
                this.d.Q -= -300;
                if (this.d.d < 5) {
                    this.d.log("Back from expose solve, expose state " + this.ah + " depth " + n3 + " complexity " + this.d.Q);
                }
                if (this.B) {
                    if (this.d.d <= 5) {
                        this.d.log("Solved in expose!");
                    }
                    this.D = 999;
                    this.ah = false;
                    return;
                }
            }
        }
        if (this.ah) {
            if (n3 == 0) {
                if (this.d.d < 5) {
                    this.d.log("Just exited expose state at recursion " + this.d.searchState.depth + ", complexity now " + this.d.Q);
                }
                this.ah = false;
            } else if (this.d.searchState.depth >= n3) {
                return;
            }
        }
        this.l();
        if (this.d.searchState.depth > this.w) {
            if (this.d.d <= 2) {
                this.d.log("Exiting solve due to recursion limit");
            }
            return;
        }
        if (this.d.d <= 3) {
            this.d.log("into solve level " + this.d.searchState.depth);
        }
        if (this.d.N++ % 100000L == 0L) {
            this.b(4);
            this.a(4);
            this.b(4, this.d.searchState.stackGroups[0]);
        }
        if (!this.B) {
            SpiderSolver oq_02 = this;
            int n6 = n2;
            GameState nY2 = oq_02.d.searchState;
            SpiderSolver oq_03 = oq_02;
            n4 = oq_02.a(nY2, n6, false);
            if (n4 == 2) {
                this.D = 999;
            } else if (n4 == 1) {
                return;
            }
        }
        if (this.d.Q > 0) {
            return;
        }
        if (this.D < 0 && this.ah && !bl) {
            this.a(8, "exposematch", n2, n3);
        }
        if (this.D < 0 && this.ah && !bl) {
            this.a(9, "exposeany", n2, n3);
        }
        if (this.D < 0 && !bl) {
            SpiderSolver oq_04 = this;
            n4 = oq_04.j(oq_04.P);
            if (n4 < 999999) {
                ++this.Z;
                this.a(1, "matching", n2, n3);
                --this.Z;
                this.d.Q = n4;
            }
        }
        if (this.D < 0 && !bl && !this.ai) {
            SpiderSolver oq_05 = this;
            n4 = oq_05.j(oq_05.T);
            if (n4 < 999999) {
                ++this.aa;
                this.a(5, "matchdiff", n2, n3);
                --this.aa;
                this.d.Q = n4;
            }
        }
        StackGroup ot_02 = this.d.searchState.stackGroups[0];
        int n7 = ot_02.emptyStackCount;
        if (this.D < 0 && !bl && n7 == 0) {
            SpiderSolver oq_06 = this;
            n5 = oq_06.j(oq_06.Q);
            if (n5 < 999999) {
                ++this.ab;
                this.a(4, "fromspace", n2, n3);
                --this.ab;
                this.d.Q = n5;
            }
        }
        if (this.D < 0 && !bl && n7 > 0) {
            if (n7 > 1 && !this.ai) {
                n5 = this.j(0);
            } else {
                SpiderSolver oq_07 = this;
                n5 = oq_07.j(oq_07.R);
            }
            if (n5 < 999999) {
                ++this.ac;
                this.a(2, "tospace", n2, n3);
                --this.ac;
                this.d.Q = n5;
            }
        }
        if (this.D < 0 && !bl && n7 > 0) {
            if (n7 > 1) {
                SpiderSolver oq_08 = this;
                n5 = oq_08.j(oq_08.S);
            } else {
                SpiderSolver oq_09 = this;
                n5 = oq_09.j(oq_09.R);
            }
            if (n5 < 999999) {
                ++this.ad;
                this.a(3, "kingtospace", n2, n3);
                --this.ad;
                this.d.Q = n5;
            }
        }
        if (this.D < 0 && !bl && this.d.searchState.dealIndex < this.v) {
            SpiderSolver oq_010 = this;
            n5 = oq_010.j(oq_010.U);
            if (n5 < 999999) {
                ++this.ae;
                this.a(6, "shift", n2, n3);
                --this.ae;
                this.d.Q = n5;
            }
        }
        if (this.D < 0 && this.d.searchState.progressIndex < this.maxDealRows) {
            if (this.d.d <= 2) {
                this.d.log("At level " + this.d.searchState.depth + " try a deal");
            }
            this.c(n2, n3);
        }
        if (this.D < 0 && !bl && this.ai) {
            SpiderSolver oq_011 = this;
            n5 = oq_011.j(oq_011.T);
            if (n5 < 999999) {
                ++this.aa;
                this.a(5, "matchdiff", n2, n3);
                --this.aa;
                this.d.Q = n5;
            }
        }
        if (this.D < 0 && !bl) {
            SpiderSolver oq_012 = this;
            n5 = oq_012.j(oq_012.U);
            if (n5 < 999999) {
                ++this.ae;
                this.a(7, "shiftfordeal", n2, n3);
                --this.ae;
                this.d.Q = n5;
            }
        }
        if (this.D >= 0) {
            --this.D;
            if (this.d.d <= 1) {
                this.d.log("Backout now " + this.D);
            }
        }
        if (this.d.d < 3) {
            this.d.log("All done at level " + this.d.searchState.depth + " complexity " + this.d.Q + " backout " + this.D);
        }
    }

    @Override
    final long computeStateHash() {
        long l2 = 0L;
        CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
        int n2 = this.d.searchState.stackGroups[0].stacks.length;
        int n3 = 0;
        while (n3 < n2) {
            CardStack os_02 = os_0Array[n3];
            l2 += this.a(os_02, l2, true, false);
            ++n3;
        }
        return l2;
    }

    @Override
    final int[] d() {
        HashMap hashMap = new HashMap(104);
        this.b(hashMap);
        return this.b(hashMap, 2);
    }

    private int b(HashMap hashMap) {
        StackGroup ot_02 = this.d.initialState.stackGroups[0];
        StackGroup ot_03 = this.d.initialState.stackGroups[2];
        int n2 = this.d.initialState.dealIndex;
        int n3 = 8;
        if (this.p > 0) {
            n3 = 8 / this.p;
        }
        if (this.d.d <= 4) {
            this.d.log("numSuits is " + this.p + " so maxCards is " + n3);
        }
        int n4 = this.a(hashMap, ot_02, n3);
        if (this.d.d <= 3) {
            this.d.log("Totals numcards after stacks is " + n4);
        }
        n4 += this.a(hashMap, ot_03, n3);
        if (this.d.d <= 3) {
            this.d.log("Total numcards after removed suits is " + n4);
        }
        int n5 = n2;
        while (n5 < 5) {
            if (this.y[n5][0] == 0) break;
            n2 = 0;
            while (n2 < this.f) {
                int n6;
                if (this.d.d <= 1) {
                    this.d.log("Testing deal " + n5 + " stack " + n2 + " card " + this.y[n5][n2]);
                }
                if ((n6 = this.a(hashMap, this.y[n5][n2])) > n3) {
                    this.d.fontStats.reset();
                    this.d.fail("ERROR - Too many " + SpiderSolver.f(this.y[n5][n2]) + " of " + SpiderSolver.d(this.y[n5][n2]) + "s in the deck");
                }
                ++n4;
                ++n2;
            }
            ++n5;
        }
        if (this.p == 0) {
            this.p = 1;
            Set set = hashMap.keySet();
            for (Object object : set) {
                Integer n7 = (Integer)object;
                if (n7 / 100 > 2) {
                    if (this.d.d <= 4) {
                        this.d.log("Key of " + n7 + " triggers numSuits of 4");
                    }
                    this.p = 4;
                    break;
                }
                if (n7 / 100 <= 1) continue;
                if (this.d.d <= 4) {
                    this.d.log("Key of " + n7 + " triggers numSuits of 2");
                }
                this.p = 2;
            }
        }
        if (this.d.d <= 4) {
            this.d.log("Count of known cards is now " + n4);
        }
        return n4;
    }

    final void l(int n2) {
        StackGroup ot_02 = this.d.initialState.stackGroups[2];
        int n3 = 0;
        while (n3 < ot_02.stacks.length) {
            if (ot_02.stacks[n3].topRun == null) break;
            ++n3;
        }
        CardRun ok_02 = new CardRun();
        int n4 = 13;
        while (n4 > 0) {
            CardStack os_02 = ot_02.stacks[n3];
            ok_02.c[ok_02.a++] = this.b(os_02, n2 * 100 + n4);
            --n4;
        }
        ot_02.addCompletedSuitRun(ok_02);
    }

    @Override
    final int a(CardStack os_02) {
        StackGroup ot_02 = this.d.initialState.stackGroups[0];
        HashMap hashMap = new HashMap();
        int n2 = this.b(hashMap);
        if (this.d.d <= 4) {
            this.d.log("numCards is now " + n2);
        }
        if (n2 == 103 && this.d.searchState != null) {
            int n3 = 8 / this.p;
            if (this.d.d <= 5) {
                this.d.log("Found 103 cards");
            }
            int n4 = 1;
            while (n4 < 14) {
                int n5 = 1;
                while (n5 < this.p + 1) {
                    int n6 = n5 * 100 + n4;
                    Integer integer = (Integer)hashMap.get(n6);
                    if (integer != null && integer == n3 - 1) {
                        CardStack[] os_0Array = ot_02.stacks;
                        int n7 = ot_02.stacks.length;
                        int n8 = 0;
                        while (n8 < n7) {
                            CardStack os_03 = os_0Array[n8];
                            if (os_03.runs.size() > 0) {
                                CardRun ok_02 = (CardRun)os_03.runs.getFirst();
                                if (ok_02.a > 0 && ok_02.c[0].g == 0) {
                                    if (this.d.d <= 5) {
                                        this.d.log("***Final card (on stack " + os_03.stackIndex + ") must be " + n6);
                                    }
                                    this.g[0][os_03.stackIndex] = n6;
                                    ok_02.a(n6);
                                    if (this.d.searchState != null) {
                                        CardRun ok_03 = (CardRun)this.d.searchState.stackGroups[0].stacks[os_03.stackIndex].runs.getFirst();
                                        ok_03.a(n6);
                                    }
                                }
                            }
                            ++n8;
                        }
                    }
                    ++n5;
                }
                ++n4;
            }
        }
        return n2;
    }

    private void m(int n2) {
        if (n2 / 100 > 2) {
            this.p = 4;
            return;
        }
        if (n2 / 100 > 1) {
            this.p = 2;
        }
    }

    @Override
    final int a(HashMap hashMap) {
        int n2;
        this.p = 1;
        StackGroup ot_02 = this.d.initialState.stackGroups[0];
        int n3 = 0;
        int n4 = 0;
        while (n4 < this.f) {
            n2 = 0;
            while (n2 < 6) {
                if (n4 < 4 || n2 < 5) {
                    ++n3;
                    this.a(hashMap, this.g[n2][n4], "stack");
                    SpiderSolver oq_02 = this;
                    oq_02.m(oq_02.g[n2][n4]);
                }
                ++n2;
            }
            ++n4;
        }
        n4 = this.d.initialState.dealIndex;
        while (n4 < this.v) {
            if (this.y[n4][0] == 0) break;
            n2 = 0;
            while (n2 < ot_02.stacks.length) {
                this.a(hashMap, this.y[n4][n2], "deal ");
                ++n3;
                SpiderSolver oq_03 = this;
                oq_03.m(oq_03.y[n4][n2]);
                ++n2;
            }
            ++n4;
        }
        return n3;
    }

    private void a(int n2, String string, int n3, int n4) {
        if (this.d.d <= 3) {
            this.d.log(String.format("Entered dojoins mode %s complexity %d lastmove %08x backout %d", string, this.d.Q, n3, this.D));
        }
        CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
        int n5 = os_0Array.length;
        for (int i = 0; i < n5; ++i) {
            CardStack os_02 = os_0Array[i];
            if (os_02.topRun == null) continue;
            int n6 = os_02.runs.size();
            if ((n2 == 8 || n2 == 2 || n2 == 3 || n2 == 11 || n2 == 10 || n2 == 9) && n6 < 2) continue;
            if (this.D > 0) break;
            if (n2 != 1 && n2 != 8 && n2 != 2 && n2 != 3 && n2 != 10 && n2 != 11) {
                for (CardStack os_03 : this.d.searchState.stackGroups[0].stacks) {
                    if (this.D > 0) break;
                    if (os_03 == os_02) continue;
                    byte by;
                    switch (n2) {
                        case 4: {
                            by = 3;
                            break;
                        }
                        case 5: {
                            by = 4;
                            break;
                        }
                        case 9: {
                            if (((CardRun)os_02.runs.get(n6 - 2)).c[0].g != 0) continue;
                            by = 4;
                            break;
                        }
                        default: {
                            by = 5;
                        }
                    }
                    int n7 = os_03.a(os_02, by, false);
                    if (n7 < 0) continue;
                    this.a(n2, string, by, n4, os_02, os_03, n7, os_02.topRun.a, n3);
                    if ((n6 = os_02.runs.size()) >= 2) continue;
                    break;
                }
                continue;
            }
            CardStack os_04 = null;
            int n8 = -1;
            int n9 = -1;
            byte by = 1;
            for (CardStack os_05 : this.d.searchState.stackGroups[0].stacks) {
                if (this.D > 0) break;
                if (os_05 == os_02) continue;
                switch (n2) {
                    case 1: {
                        by = 1;
                        break;
                    }
                    case 2: {
                        if (os_05.topRun != null || os_02.topRun.c[0].f == 13) continue;
                        by = 2;
                        break;
                    }
                    case 3: {
                        if (os_05.topRun != null || os_02.topRun.c[0].f != 13) continue;
                        by = 2;
                        break;
                    }
                    case 8: {
                        if (((CardRun)os_02.runs.get(n6 - 2)).c[0].g != 0) continue;
                        by = 1;
                        break;
                    }
                    case 10: {
                        if (os_05.topRun != null) continue;
                        by = 6;
                        break;
                    }
                    case 11: {
                        if (os_05.topRun != null) continue;
                        by = 2;
                    }
                }
                int n10 = os_05.a(os_02, by, false);
                if (n10 >= 0 && os_05.topRun != null && os_02.topRun.c[os_02.topRun.a - 1].f == 1) {
                    int n11 = os_05.topRun.a + os_02.topRun.a;
                    CardRun ok_02 = os_05.getPreviousRun();
                    if (os_05.runs.size() + n11 >= 12 && ok_02 != null && !ok_02.b && ok_02.c[ok_02.a - 1].g == 0) {
                        this.d.log("Disallow join of " + os_02 + " to " + os_05 + " due to possible suit completion");
                        n10 = -1;
                    }
                }
                if (n10 < 0) continue;
                if (n2 != 1 && n2 != 8) {
                    n8 = n10;
                    os_04 = os_05;
                    break;
                }
                int n12 = os_05.topRun.a + os_02.topRun.a;
                if (n12 <= n9) continue;
                n9 = n12;
                n8 = n10;
                os_04 = os_05;
            }
            if (n8 < 0) continue;
            this.a(n2, string, by, n4, os_02, os_04, n8, os_02.topRun.a, n3);
        }
        if (this.d.d <= 3) {
            this.d.log("Exited dojoins for mode " + string);
        }
    }

    private void a(int n2, String string, int n3, int n4, CardStack os_02, CardStack os_03, int n5, int n6, int n7) {
        int n8;
        int n9;
        int n10;
        boolean bl = false;
        if (n5 == 0 && n7 > 0) {
            n10 = n7;
            n9 = n10 & 0xFF;
            n10 = n7;
            n8 = n10 >> 8 & 0xFF;
            n10 = n7;
            int n11 = (n10 & 0xF0000) >> 16;
            if (os_02.stackIndex == n9 && n6 == n11) {
                if (os_03.stackIndex != n8) {
                    n5 = -1;
                }
            } else if (n2 == 6 || n2 == 5) {
                if (n2 == 6) {
                    if (os_03.stackIndex == n8 || os_02.stackIndex == n9) {
                        n5 = -1;
                    } else if (os_02.stackIndex != n8 && os_03.stackIndex != n9) {
                        n5 = -1;
                    }
                }
                if (n5 >= 0 && this.c(os_02)) {
                    n5 = -1;
                }
            } else if (n2 == 7 || n2 == 10 || n2 == 11) {
                bl = true;
            }
        } else if (n5 > 0) {
            if (n2 == 2) {
                if (this.c(os_02)) {
                    n5 = -1;
                }
            } else if (n2 == 10 || n2 == 11) {
                bl = true;
            }
        }
        if (n5 >= 0) {
            n5 = os_03.a(os_02, n5, this.d.searchState.stackGroups[2]);
            n9 = n3 == 1 ? 1 : 0;
            this.d.searchState.moves[this.d.searchState.depth] = n8 = Move.a(n5, n6, os_02, os_03, n9 != 0);
            ++this.d.searchState.depth;
            long l2 = this.computeStateHash();
            if (!this.b(os_03, os_02)) {
                if (this.D < 0) {
                    this.D = this.b(l2);
                    if (this.D < 0) {
                        int n12;
                        if (!this.ah) {
                            this.a(l2);
                        }
                        n3 = this.d.Q;
                        n9 = this.af;
                        int n13 = this.aj;
                        if ((n2 == 1 || n2 == 8 || n2 == 4) && (n2 = ((n10 = n8) & 0x70000000) >> 28) != 0) {
                            if (this.d.d < 3) {
                                this.d.log("Completed a suit");
                            }
                            n12 = this.V[this.p];
                            this.d.Q += this.a(n12, 0, 0, 0.0);
                            ++this.af;
                            this.aj += 100;
                        }
                        if (this.d.d <= 2) {
                            this.d.log("Entering level " + this.d.searchState.depth + " for mode " + string + " complexity " + this.d.Q);
                        }
                        boolean bl2 = false;
                        boolean bl3 = false;
                        if (os_02.topRun != null) {
                            bl2 = os_02.topRun.b;
                            os_02.topRun.b = false;
                            if (os_02.topRun.a == 1 && os_02.topRun.c[0].g == 0) {
                                if (this.d.d <= 3) {
                                    this.d.log("Exposed a card, try reading it");
                                }
                                if (!this.a(os_02, n7)) {
                                    if (this.d.d <= 5) {
                                        this.d.log("checkReadCard failed, backing out 1");
                                    }
                                    this.D = 0;
                                } else {
                                    CardRun ok_02;
                                    Card nT2 = os_02.getTopCard();
                                    if (this.d.d <= 2) {
                                        this.d.log("Just read card " + nT2.g);
                                    }
                                    if (nT2 != null && (ok_02 = os_03.topRun) != null && ok_02.a >= n6) {
                                        Card nT3 = ok_02.c[ok_02.a - n6];
                                        if (nT2.g == nT3.g + 1 && !bl2) {
                                            this.d.searchState.moves[this.d.searchState.depth - 1] = n8 |= 0x1000000;
                                            this.d.initialState.moves[this.d.searchState.depth - 1] = n8;
                                            this.d.bridge.l[this.d.bridge.m].a = n8;
                                            if (n5 < 20) {
                                                n5 += 20;
                                            }
                                            if (this.d.d <= 5) {
                                                this.d.log(String.format("Added missing split flag on move giving %08x at level %d, split %d", n8, this.d.searchState.depth - 1, n5));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (!this.B && this.D < 0 && os_03.topRun != null) {
                            bl3 = os_03.topRun.b;
                            os_03.topRun.b = false;
                            if (os_03.topRun.a == 1 && os_03.topRun.c[0].g == 0 && !this.a(os_03, n7)) {
                                if (this.d.d <= 5) {
                                    this.d.log("checkReadCard failed on suit completion, backing out 1");
                                }
                                this.D = 0;
                            }
                        }
                        if (!this.B && this.D < 0) {
                            int n14;
                            if (this.aj > 0 && ((n14 = n8) & 0x70000000) >> 28 == 0) {
                                --this.aj;
                            }
                            this.a(n8, n4, bl);
                        }
                        if (os_02.topRun != null) {
                            os_02.topRun.b = bl2;
                        }
                        if (os_03.topRun != null) {
                            os_03.topRun.b = bl3;
                        }
                        if (this.d.d <= 2) {
                            this.d.log("Exited level " + this.d.searchState.depth + " for mode " + string);
                        }
                        this.d.Q = n3;
                        this.af = n9;
                        this.aj = n13;
                    }
                }
                if (this.D >= 0) {
                    --this.D;
                }
            }
            --this.d.searchState.depth;
            os_03.b(os_02, n5, this.d.searchState.stackGroups[2]);
        }
    }

    private boolean c(CardStack os_02) {
        Card nT2 = os_02.topRun.c[0];
        if (nT2.f == 13) {
            return false;
        }
        int n2 = nT2.g + 1;
        boolean bl = false;
        CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
        int n3 = this.d.searchState.stackGroups[0].stacks.length;
        int n4 = 0;
        while (n4 < n3) {
            block7: {
                block8: {
                    CardStack os_03 = os_0Array[n4];
                    if (os_03 == os_02) break block7;
                    int n5 = os_03.runs.size();
                    if (n5 <= 1) break block8;
                    if (os_03.topRun.c[0].f != nT2.f) break block7;
                    Object object = (CardRun)os_03.runs.get(n5 - 2);
                    object = ((CardRun)object).c[((CardRun)object).a - 1];
                    if (((Card)object).g == 0) break block7;
                    if (((Card)object).g == n2) {
                        nT2 = os_03.topRun.c[0];
                        n2 = nT2.g + 1;
                        int n6 = os_02.runs.size();
                        Object object2 = (CardRun)os_02.runs.get(n6 - 2);
                        object2 = ((CardRun)object2).c[((CardRun)object2).a - 1];
                        if (((Card)object2).g != n2 || os_02.stackIndex > os_03.stackIndex) {
                            bl = true;
                        }
                    }
                }
                if (bl) break;
            }
            ++n4;
        }
        return bl;
    }

    @Override
    final boolean a(CardStack os_02, CardStack os_03) {
        if (os_02.topRun == null) {
            return false;
        }
        if (this.d.searchState.dealIndex == 5 && this.d.searchState.depth > 2) {
            int n2 = this.d.searchState.moves[this.d.searchState.depth - 3];
            int n3 = (n2 & 0xF0000) >> 16;
            n2 = this.d.searchState.moves[this.d.searchState.depth - 3];
            int n4 = n2 & 0xFF;
            n2 = this.d.searchState.moves[this.d.searchState.depth - 3];
            int n5 = n2 >> 8 & 0xFF;
            n2 = this.d.searchState.moves[this.d.searchState.depth - 2];
            int n6 = (n2 & 0xF0000) >> 16;
            n2 = this.d.searchState.moves[this.d.searchState.depth - 2];
            int n7 = n2 & 0xFF;
            n2 = this.d.searchState.moves[this.d.searchState.depth - 2];
            n2 = n2 >> 8 & 0xFF;
            int n8 = os_02.topRun.a;
            int n9 = os_02.stackIndex;
            int n10 = os_03.stackIndex;
            if (n3 == n8 && n6 == n8 && n4 == n10 && n5 == n2 && n7 == n9) {
                CardStack os_04 = this.d.searchState.stackGroups[0].stacks[n5];
                n9 = 1;
                CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
                n5 = this.d.searchState.stackGroups[0].stacks.length;
                n4 = 0;
                while (n4 < n5) {
                    int n11;
                    CardStack os_05 = os_0Array[n4];
                    if (os_04 != os_05 && (n11 = os_04.a(os_05, 1, false)) >= 0) {
                        n9 = 0;
                        break;
                    }
                    ++n4;
                }
                if (n9 != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    final void dumpState(int n2, boolean bl) {
        if (this.d.d <= n2) {
            this.b(n2);
            this.a(n2, this.d.searchState.stackGroups[0]);
        }
    }

    private int n(int n2) {
        SpiderSolver oq_02 = this;
        int n3 = oq_02.a(oq_02.b[this.d.searchState.progressIndex - 1], this.c[this.d.searchState.progressIndex - 1], this.Z - this.aa / 2, this.J[this.d.searchState.progressIndex - 1]);
        if (this.d.searchState.progressIndex < 5) {
            if (n2 > 0) {
                if (this.d.d < 3) {
                    this.d.log("Completed a suit");
                }
                n2 = this.V[this.p];
                n3 += this.a(n2, 0, 0, 0.0);
                ++this.af;
            }
            CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
            int n4 = this.d.searchState.stackGroups[0].stacks.length;
            int n5 = 0;
            while (n5 < n4) {
                CardStack os_02 = os_0Array[n5];
                int n6 = os_02.runs.size();
                SpiderSolver oq_03 = this;
                int n7 = oq_03.a(oq_03.O[this.p], 0, 0, 0.0);
                if (n6 == 1) {
                    n3 += n7;
                    ++this.Z;
                } else if (os_02.topRun != null && os_02.topRun.a > 1) {
                    n3 += n7;
                    ++this.Z;
                }
                ++n5;
            }
        }
        return n3;
    }

    private void c(int n2, int n3) {
        int n4;
        int n5;
        int n6 = 1;
        CardStack[] os_0Array = this.d.searchState.stackGroups[0].stacks;
        int n7 = this.d.searchState.stackGroups[0].stacks.length;
        int n8 = 0;
        while (n8 < n7) {
            CardStack os_02 = os_0Array[n8];
            if (os_02.topRun == null) {
                n6 = 0;
                n5 = 0;
                CardStack[] os_0Array2 = this.d.searchState.stackGroups[0].stacks;
                int n9 = this.d.searchState.stackGroups[0].stacks.length;
                n4 = 0;
                while (n4 < n9) {
                    CardStack os_03 = os_0Array2[n4];
                    if (os_03 != os_02 && os_03.runs != null && os_03.runs.size() > 1) {
                        this.a(11, "tospacefordeal", n2, n3);
                        n5 = 1;
                        break;
                    }
                    ++n4;
                }
                if (n5 == 0 && this.d.searchState.dealIndex < this.v) {
                    this.a(10, "tospacesingle", n2, n3);
                }
            }
            ++n8;
        }
        if (n6 != 0) {
            int n10;
            if (this.d.searchState.dealIndex < this.v) {
                if (this.v < 5) {
                    ++this.v;
                    if (this.d.d <= 4) {
                        this.d.log("In deal() incremented dealMaxIndex to " + this.v);
                    }
                }
                SpiderSolver oq_02 = this;
                n10 = oq_02.a(oq_02.d.searchState.stackGroups[0], this.d.searchState.stackGroups[1].stacks[0], this.d.searchState.stackGroups[2]);
                ++this.d.searchState.dealIndex;
                ++this.d.searchState.progressIndex;
                if (this.d.d < 3) {
                    this.d.log("Done a deal, dealIndex now " + this.d.searchState.dealIndex + " progress " + this.d.searchState.progressIndex);
                }
            } else if (this.d.searchState.dealIndex >= 5 && this.d.searchState.progressIndex < this.maxDealRows) {
                ++this.d.searchState.progressIndex;
                n10 = 0;
                if (this.d.d < 3) {
                    this.d.log("Progress pseudo-deal, index now " + this.d.searchState.progressIndex);
                }
            } else {
                if (this.d.d < 3) {
                    this.d.log("No more deals to do right now");
                }
                n10 = -1;
            }
            if (n10 >= 0) {
                n7 = this.af;
                int n11 = this.Z;
                n5 = this.aj;
                if (n10 > 0) {
                    int n12 = 0;
                    n4 = 0;
                    while (n4 < 10) {
                        if ((n10 & 1 << n4) != 0) {
                            ++n12;
                        }
                        ++n4;
                    }
                    this.aj += n12 * 101;
                }
                n8 = this.d.searchState.progressIndex <= 5 ? Move.a(8, 0, n10 >> 8, n10 & 0xFF) : Move.a(4, 0, 0, 0);
                int n13 = this.n(n10);
                this.d.Q += n13;
                SpiderSolver oq_03 = this;
                n6 = oq_03.Z - this.aa / 2;
                SpiderSolver oq_04 = oq_03;
                if ((n6 = (int)((double)oq_03.j[oq_04.d.searchState.progressIndex - 1] + (double)n6 * oq_04.k[oq_04.d.searchState.progressIndex - 1])) < oq_04.l) {
                    n6 = oq_04.l;
                }
                if (this.d.Q <= -(n4 = n6)) {
                    this.Y[this.d.searchState.progressIndex - 1][0] = this.d.Q;
                    this.Y[this.d.searchState.progressIndex - 1][2] = n13;
                    this.Y[this.d.searchState.progressIndex - 1][1] = -n4;
                    this.Y[this.d.searchState.progressIndex - 1][3] = this.Z;
                    this.Y[this.d.searchState.progressIndex - 1][4] = this.ab;
                    this.Y[this.d.searchState.progressIndex - 1][5] = this.ac;
                    this.Y[this.d.searchState.progressIndex - 1][6] = this.ad;
                    this.Y[this.d.searchState.progressIndex - 1][7] = this.aa;
                    this.Y[this.d.searchState.progressIndex - 1][8] = this.ae;
                    this.Y[this.d.searchState.progressIndex - 1][9] = this.af;
                    this.d.searchState.moves[this.d.searchState.depth] = n8;
                    ++this.d.searchState.depth;
                    if (this.d.d <= 2) {
                        this.d.log("Entering new progress/deal " + this.d.searchState.dealIndex + "/" + this.d.searchState.progressIndex + " at depth " + this.d.searchState.depth);
                    }
                    ++this.ag;
                    boolean[] blArray = null;
                    boolean bl = true;
                    if (n10 > 0) {
                        int n14 = this.d.searchState.stackGroups[0].stacks.length;
                        blArray = new boolean[n14];
                        n6 = 0;
                        while (n6 < n14) {
                            CardStack os_04 = this.d.searchState.stackGroups[0].stacks[n6];
                            if (os_04.topRun != null) {
                                blArray[n6] = os_04.topRun.b;
                                if (os_04.topRun.a == 1 && os_04.topRun.c[0].g == 0) {
                                    os_04.topRun.b = false;
                                    bl = this.a(os_04, n8);
                                }
                            }
                            ++n6;
                        }
                    }
                    if (this.aj > 0) {
                        --this.aj;
                    }
                    if (bl) {
                        this.a(-1, n3, false);
                    }
                    if (blArray != null) {
                        int n15 = 0;
                        while (n15 < this.d.searchState.stackGroups[0].stacks.length) {
                            CardStack os_05 = this.d.searchState.stackGroups[0].stacks[n15];
                            if (os_05.topRun != null) {
                                os_05.topRun.b = blArray[n15];
                            }
                            ++n15;
                        }
                    }
                    --this.ag;
                    if (this.d.d <= 2) {
                        this.d.log("Exiting progress/deal " + this.d.searchState.dealIndex + "/" + this.d.searchState.progressIndex + " from depth " + this.d.searchState.depth);
                    }
                    --this.d.searchState.depth;
                }
                if (this.d.searchState.progressIndex > 5) {
                    --this.d.searchState.progressIndex;
                } else {
                    --this.d.searchState.progressIndex;
                    --this.d.searchState.dealIndex;
                    this.a(n8, this.d.searchState.stackGroups[0], this.d.searchState.stackGroups[1].stacks[0], this.d.searchState.stackGroups[2]);
                }
                this.b(2, this.d.searchState.stackGroups[0]);
                this.d.Q -= n13;
                this.af = n7;
                this.Z = n11;
                this.aj = n5;
            }
        }
    }

    final int a(StackGroup ot_02, CardStack os_02, StackGroup ot_03) {
        int n2 = 0;
        int n3 = 0;
        while (n3 < ot_02.stacks.length) {
            CardRun ok_02 = os_02.popTopRun();
            CardStack os_03 = ot_02.stacks[n3];
            if (os_03.topRun == null) {
                this.d.fail("Spider dealing to empty stack??");
                os_03.a(ok_02);
            } else {
                CardStack os_04 = os_03;
                int n4 = os_04.a(os_04.topRun, ok_02, false, false);
                if (n4 < 0) {
                    os_03.a(ok_02);
                    ok_02.b = false;
                } else {
                    os_03.topRun.a(ok_02, n4);
                    if (n4 > 0 && os_03.topRun.a == 13) {
                        if (this.d.d <= 3) {
                            this.d.log("Deal completed a suit!!");
                        }
                        ok_02 = os_03.popTopRun();
                        ot_03.addCompletedSuitRun(ok_02);
                        os_03.a(false);
                        int n5 = os_03.stackIndex;
                        n2 |= suitCompletionMasks[n5];
                    }
                }
            }
            ++n3;
        }
        return n2;
    }

    final void a(int n2, StackGroup ot_02, CardStack os_02, StackGroup ot_03) {
        int n3 = ot_02.stacks.length - 1;
        while (n3 >= 0) {
            Object object;
            int n4 = n2;
            int n5 = ot_02.stacks[n3].stackIndex;
            n4 = (n4 & suitCompletionMasks[n5]) != 0 ? 1 : 0;
            if (n4 != 0) {
                CardRun ok_02 = ot_03.removeCompletedSuitRun();
                ot_02.stacks[n3].a(ok_02);
            }
            if (ot_02.stacks[n3].topRun.a > 1) {
                object = ot_02.stacks[n3].topRun.c[ot_02.stacks[n3].topRun.a - 1];
                --ot_02.stacks[n3].topRun.a;
                object = new CardRun((Card)object);
            } else {
                object = (CardRun)ot_02.stacks[n3].runs.getLast();
                ot_02.stacks[n3].b((CardRun)object);
            }
            ((CardRun)object).b = true;
            os_02.a((CardRun)object);
            --n3;
        }
    }

    @Override
    final StringBuffer createStateHeader(String string, int n2) {
        return new StringBuffer(String.format("%s[%03d:%02d,%02d,%02d,%02d,%02d,%02d,%02d,%02d]: ", string, n2, this.Z, this.ag, this.ab, this.ac, this.aa, this.ae, this.ad, this.af));
    }

    @Override
    final boolean loadStateFromLines(String string, String[] stringArray, int n2) {
        CardRun ok_02;
        Object object;
        int n3;
        int n4;
        StackGroup ot_02 = this.d.initialState.stackGroups[0];
        this.d.initialState.dealIndex = 0;
        int[] nArray = new int[]{6, 6, 6, 6, 5, 5, 5, 5, 5, 5};
        int[] nArray2 = new int[]{5, 5, 5, 5, 4, 4, 4, 4, 4, 4};
        int n5 = 6;
        boolean bl = false;
        if (string != null && !string.equals("60")) {
            bl = true;
            n5 = 0;
            String[] stringArray3 = string.split(":");
            try {
                int n6 = Integer.parseInt(stringArray3[0]);
                this.d.initialState.progressIndex = this.d.initialState.dealIndex = (50 - n6) / 10;
                n6 = 0;
                while (n6 < 10) {
                    n4 = Integer.parseInt(stringArray3[n6 + 1]);
                    int n7 = n4 % 100;
                    n3 = n4 / 100;
                    nArray[n6] = n7;
                    nArray2[n6] = n3;
                    if (n7 > n5) {
                        n5 = n7;
                    }
                    ++n6;
                }
            }
            catch (NumberFormatException numberFormatException) {
                this.d.fail("Error parsing Spider options for partially completed deck");
            }
        }
        int n8 = 0;
        while (n8 < n5) {
            String[] stringArray3 = stringArray[n8 + 1].split(",");
            n4 = 0;
            while (n4 < stringArray3.length) {
                if (nArray[n4] > n8) {
                    int n9;
                    CardStack os_02 = ot_02.stacks[n4];
                    object = stringArray3[n4];
                    this.g[n8][n4] = n9 = this.d.parseCardCode((String)object);
                    if (this.d.d <= 2) {
                        this.d.log("Loading card " + n9 + " into stack " + n4 + " level " + n8);
                    }
                    if (nArray2[n4] > n8) {
                        ok_02 = new CardRun(this.b(os_02, n9));
                        os_02.a(ok_02);
                        ok_02.b = true;
                    } else {
                        ok_02 = os_02.topRun;
                        CardRun ok_03 = new CardRun(this.b(os_02, n9));
                        if (ok_02 != null && !ok_02.b) {
                            int n10 = os_02.a(ok_02, ok_03, false, false);
                            if (n10 > 0) {
                                ok_02.a(ok_03, n10);
                            } else {
                                os_02.a(ok_03);
                            }
                        } else {
                            os_02.a(ok_03);
                        }
                    }
                }
                ++n4;
            }
            ++n8;
        }
        String[] stringArray4 = stringArray[n5 + 1].split(",");
        try {
            int n11 = this.d.initialState.dealIndex;
            while (n11 < 5) {
                n4 = 0;
                while (n4 < 10) {
                    String string2 = stringArray4[n11 * 10 + n4];
                    this.y[n11][n4] = n3 = this.d.parseCardCode(string2);
                    object = this.d.initialState.stackGroups[1].stacks[0];
                    ok_02 = new CardRun(this.b((CardStack)object, n3));
                    ok_02.b = true;
                    ((CardStack)object).c(ok_02);
                    if (this.d.d <= 2) {
                        this.d.log("Loading card " + n3 + " into deck level " + n11 + " stack " + n4);
                    }
                    ++n4;
                }
                ++n11;
            }
        }
        catch (ArrayIndexOutOfBoundsException arrayIndexOutOfBoundsException) {
            this.d.fail("Insufficient cards in the deal pile");
        }
        catch (Exception exception) {
            this.d.fail("Problem reading the cards in the deal pile: " + exception);
        }
        if (bl) {
            stringArray4 = stringArray[n5 + 2].split(",");
            int n12 = 0;
            while (n12 < 8) {
                String string3 = stringArray4[n12];
                int n13 = this.d.parseCardCode(string3);
                if (n13 > 0) {
                    this.a[n12] = n13;
                    this.l(n13 / 100);
                    if (this.d.d <= 2) {
                        this.d.log("Loaded suit card " + n13);
                    }
                }
                ++n12;
            }
        }
        this.a((CardStack)null);
        if (this.d.l == 1) {
            int n14 = 0;
            while (n14 < 104) {
                if (this.z[n14].g <= 0) {
                    this.d.log("For ALLCARDS the input file must have all 104 cards");
                    return false;
                }
                ++n14;
            }
        }
        this.d.bridge.g();
        return true;
    }

    @Override
    final void appendBoardState(StringBuffer stringBuffer) {
        int n2;
        stringBuffer.append(SolverContext.i[this.d.h]);
        int n3 = 0;
        boolean bl = false;
        int n4 = 0;
        while (n4 < 4) {
            if (this.h[n4] > n3) {
                n3 = this.h[n4];
            }
            if (this.h[n4] != 6) {
                bl = true;
            }
            ++n4;
        }
        n4 = 4;
        while (n4 < 10) {
            if (this.h[n4] > n3) {
                n3 = this.h[n4];
            }
            if (this.h[n4] != 5) {
                bl = true;
            }
            ++n4;
        }
        if (bl || this.s != 50) {
            bl = true;
            stringBuffer.append(",");
            stringBuffer.append(this.s);
            n4 = 0;
            while (n4 < 10) {
                stringBuffer.append(":" + (this.i[n4] * 100 + this.h[n4]));
                ++n4;
            }
        }
        stringBuffer.append("\n# Stacks:\n");
        n4 = 0;
        while (n4 < n3) {
            int n5;
            n2 = this.f;
            if (n4 == n3 - 1) {
                n5 = this.f - 1;
                while (n5 >= 0) {
                    if (this.g[n4][n5] != 0) {
                        n2 = n5 + 1;
                        break;
                    }
                    --n5;
                }
            }
            n5 = 0;
            while (n5 < n2) {
                stringBuffer.append(SpiderSolver.i(this.g[n4][n5]));
                stringBuffer.append(",");
                ++n5;
            }
            stringBuffer.append("\n");
            ++n4;
        }
        stringBuffer.append("# Deck:\n");
        n4 = 0;
        while (n4 < 5) {
            n2 = 0;
            while (n2 < this.f) {
                stringBuffer.append(SpiderSolver.i(this.y[n4][n2]));
                stringBuffer.append(",");
                ++n2;
            }
            ++n4;
        }
        if (bl) {
            stringBuffer.append("\n# Suits:\n");
            n4 = 0;
            while (n4 < 8) {
                stringBuffer.append(SpiderSolver.i(this.a[n4]));
                stringBuffer.append(",");
                ++n4;
            }
        }
    }

    @Override
    final void a(int n2) {
        if (this.d.d <= 4) {
            n2 = 0;
            while (n2 < this.d.searchState.progressIndex) {
                this.d.log(String.format("Deal%1d penalty stats %4d/%4d(%3d) %3d,%3d,%3d,%3d,%3d,%3d,%3d", n2, this.Y[n2][0], this.Y[n2][1], this.Y[n2][2], this.Y[n2][3], this.Y[n2][4], this.Y[n2][5], this.Y[n2][6], this.Y[n2][7], this.Y[n2][8], this.Y[n2][9]));
                ++n2;
            }
            this.d.log(String.format("Tip   penalty stats %4d           %3d,%3d,%3d,%3d,%3d,%3d,%3d", this.d.Q, this.Z, this.ab, this.ac, this.ad, this.aa, this.ae, this.af));
        }
    }

    @Override
    final boolean a(GameState nY2, int n2) {
        if (nY2 == null) {
            return false;
        }
        if (nY2.stackGroups[0] == null) {
            return false;
        }
        CardStack[] os_0Array = nY2.stackGroups[0].stacks;
        int n3 = os_0Array.length;
        n2 = 0;
        while (n2 < n3) {
            CardStack os_02 = os_0Array[n2];
            if (os_02.topRun != null) {
                return false;
            }
            ++n2;
        }
        return true;
    }

    @Override
    final int b(GameState nY2, boolean bl) {
        if (bl) {
            return 0;
        }
        if (nY2 == null) {
            return 0;
        }
        if (nY2.stackGroups[2] == null) {
            return 0;
        }
        int n2 = 0;
        CardStack[] os_0Array = nY2.stackGroups[2].stacks;
        int n3 = os_0Array.length;
        int n4 = 0;
        while (n4 < n3) {
            CardStack os_02 = os_0Array[n4];
            if (os_02.topRun == null) break;
            ++n2;
            ++n4;
        }
        return n2;
    }

    @Override
    final int a(GameState nY2, boolean bl) {
        if (bl) {
            return 0;
        }
        return this.aj;
    }

    @Override
    final int a(GameState nY2) {
        int n2;
        int n3;
        if (nY2 == null) {
            return 999;
        }
        if (nY2.stackGroups[0] == null) {
            return 999;
        }
        int n4 = 0;
        while (n4 < nY2.stackGroups[2].stacks.length) {
            if (nY2.stackGroups[2].stacks[n4].topRun == null) break;
            ++n4;
        }
        if (this.d.files.b == 1 || this.d.files.b == 2) {
            int n5 = 8 - n4;
            int n6 = this.p << 1;
            if (n6 < 8) {
                n6 += 2;
            }
            n4 = (5 - this.d.searchState.dealIndex) * n6;
            CardStack[] os_0Array = nY2.stackGroups[0].stacks;
            int n7 = nY2.stackGroups[0].stacks.length;
            int n8 = 0;
            while (n8 < n7) {
                CardStack os_02 = os_0Array[n8];
                n4 += os_02.runs.size();
                ++n8;
            }
            return nY2.depth + (n4 -= n5);
        }
        if (this.d.files.b == 5) {
            n3 = this.d.files.i - n4;
        } else {
            n2 = (this.d.files.g - this.d.files.f + 99) / 100 + 1;
            n3 = n2 - n4;
        }
        n2 = 0;
        CardStack[] os_0Array = nY2.stackGroups[0].stacks;
        int n9 = nY2.stackGroups[0].stacks.length;
        int n10 = 0;
        while (n10 < n9) {
            CardStack os_03 = os_0Array[n10];
            if (os_03.topRun != null && os_03.topRun.c[0].f == 13) {
                ++n2;
                --n3;
            }
            if (n3 == 0) break;
            ++n10;
        }
        int n11 = 0;
        while (n11 < n3) {
            n2 += 2;
            ++n11;
        }
        return nY2.depth + n2;
    }

    @Override
    final int a(CardStack os_02, CardStack os_03, int n2) {
        int n3 = this.a(os_02, os_03, n2, 3);
        if (n3 <= 0) {
            n3 = this.a(os_02, os_03, n2, 0);
        }
        if (n3 <= 0) {
            n3 = this.a(os_02, os_03, n2, 1);
        }
        return n3;
    }

    private int a(CardStack os_02, CardStack os_03, int n2, int n3) {
        int n4;
        int n5;
        int n6 = -1;
        int n7 = os_02.topRun.a;
        int n8 = 1;
        switch (n3) {
            case 3: 
            case 6: {
                n8 = 1;
                break;
            }
            case 0: 
            case 4: {
                n8 = 4;
                break;
            }
            case 1: 
            case 5: {
                n8 = 2;
            }
        }
        int n9 = os_03.a(os_02, n8, true);
        if (n3 == 4 && n9 > 0) {
            n9 = -1;
        } else if (n3 == 5 && n9 != os_02.topRun.a) {
            n9 = -1;
        }
        int n10 = n5 = n9 == 0 ? n7 : n9;
        if (n9 >= 0 && n3 == 6 && (n4 = n5 + os_03.topRun.a) < 13) {
            n9 = -1;
        }
        if (n9 >= 0) {
            if (n2 > 0 && n2 != n5) {
                if (n3 == 1) {
                    n5 = n2;
                } else {
                    return -1;
                }
            }
            if (this.d.d <= 5) {
                this.d.log("User move will be permitted " + n9);
            }
            n4 = n8 == 1 ? 2 : 0;
            n4 = n4 | (n5 < n7 ? 1 : 0);
            if (os_03.topRun != null && os_03.topRun.a + n5 == 13 && os_03.topRun.c[0].e == os_02.topRun.c[0].e) {
                n4 |= os_03.topRun.c[0].e << 4;
            }
            n6 = Move.a(n4, n5, os_02, os_03);
            this.k(n6);
        }
        return n6;
    }

    @Override
    final int a(Card nT2) {
        CardStack os_02 = nT2.n;
        if (os_02.group.groupIndex == this.d.bridge.h) {
            if (this.d.d <= 5) {
                this.d.log("Got double click on feed stack");
            }
            int n2 = -1;
            CardStack[] os_0Array = this.d.initialState.stackGroups[0].stacks;
            int n3 = os_0Array.length;
            int n4 = 0;
            while (n4 < n3) {
                if (os_0Array[n4].topRun == null) {
                    return -1;
                }
                ++n4;
            }
            if (this.d.initialState.dealIndex < this.v) {
                int n5 = this.a(this.d.initialState.stackGroups[0], this.d.initialState.stackGroups[1].stacks[0], this.d.initialState.stackGroups[2]);
                if (this.d.d <= 4) {
                    this.d.log("Done a deal, dealIndex now " + (this.d.initialState.dealIndex + 1));
                }
                if (n5 >= 0) {
                    n2 = Move.a(8, 0, n5 >> 8, n5 & 0xFF);
                    this.a(n2, this.d.initialState.stackGroups[0], this.d.initialState.stackGroups[1].stacks[0], this.d.initialState.stackGroups[2]);
                    this.k(n2);
                }
            } else if (this.d.d <= 4) {
                this.d.log("No more deals to do right now");
            }
            return n2;
        }
        return this.a(os_02, nT2);
    }

    private int a(CardStack os_02, Card nT2) {
        int n2 = -1;
        int n3 = -1;
        if (nT2 != os_02.getTopCard()) {
            n3 = os_02.topRun.a - nT2.p;
        }
        CardStack[] os_0Array = this.d.initialState.stackGroups[0].stacks;
        int n4 = this.d.initialState.stackGroups[0].stacks.length;
        CardStack os_03;
        for (int i = 0; i < n4 && ((os_03 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_03, n3, 6)) <= 0); ++i) {
        }
        if (n2 <= 0) {
            os_0Array = this.d.initialState.stackGroups[0].stacks;
            n4 = this.d.initialState.stackGroups[0].stacks.length;
            CardStack os_04;
            for (int i = 0; i < n4 && ((os_04 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_04, n3, 3)) <= 0); ++i) {
            }
        }
        if (n2 <= 0) {
            os_0Array = this.d.initialState.stackGroups[0].stacks;
            n4 = this.d.initialState.stackGroups[0].stacks.length;
            CardStack os_05;
            for (int i = 0; i < n4 && ((os_05 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_05, n3, 4)) <= 0); ++i) {
            }
        }
        if (n2 <= 0) {
            os_0Array = this.d.initialState.stackGroups[0].stacks;
            n4 = this.d.initialState.stackGroups[0].stacks.length;
            CardStack os_06;
            for (int i = 0; i < n4 && ((os_06 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_06, n3, 5)) <= 0); ++i) {
            }
        }
        if (n2 <= 0) {
            os_0Array = this.d.initialState.stackGroups[0].stacks;
            n4 = this.d.initialState.stackGroups[0].stacks.length;
            CardStack os_07;
            for (int i = 0; i < n4 && ((os_07 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_07, n3, 0)) <= 0); ++i) {
            }
        }
        if (n2 <= 0) {
            os_0Array = this.d.initialState.stackGroups[0].stacks;
            n4 = this.d.initialState.stackGroups[0].stacks.length;
            CardStack os_08;
            for (int i = 0; i < n4 && ((os_08 = os_0Array[i]) == os_02 || (n2 = this.a(os_02, os_08, n3, 1)) <= 0); ++i) {
            }
        }
        return n2;
    }
}



