/*
 * Decompiled with CFR 0.152.
 */
package com.solvitaire.app;

import java.io.File;
import java.util.HashMap;

final class TriPeaksSolver
extends BaseSolver {
    private int a;
    private int b;
    private StackGroup[] c;

    TriPeaksSolver(SolverContext SolverContext2) {
        super(SolverContext2, 500);
        this.f = 10;
        this.n = 1;
        this.o = 52;
        this.q = false;
    }

    @Override
    final String getSolverName() {
        return "TriPeaks";
    }

    @Override
    final boolean initializeSolver() {
        this.initializeBaseState();
        this.e = String.valueOf(this.d.workspaceRoot) + "tripeaks" + File.separator;
        if (this.d.d <= 5) {
            this.d.log("Checkpoint directory is " + this.e);
        }
        this.g = new int[4][this.f];
        this.i = new int[this.f];
        this.r = new int[this.f][4];
        this.y = new int[24][1];
        this.c = new StackGroup[4];
        if (this.C) {
            if (this.d.d <= 4) {
                this.d.log("Running TriPeaks");
            }
            this.d.bridge = new TriPeaksBridge(this);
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
        this.a = 0;
        this.b = this.d.files.l;
        return true;
    }

    @Override
    final void search(int n2, int n3) {
        int n4;
        this.l();
        if (this.d.searchState.depth > this.w) {
            return;
        }
        if (this.d.N++ % 100000L == 0L) {
            this.b(4);
        }
        this.a = n3;
        if (!this.B) {
            if (this.d.R <= -this.x + 30) {
                TriPeaksSolver TriPeaksSolver2 = this;
                n2 = TriPeaksSolver2.a(TriPeaksSolver2.d.aT, n2, true);
                if (!this.E && this.d.t && this.d.l != 1 && this.d.l != 3) {
                    n2 = 0;
                }
                if (!(this.d.files.a || this.E || this.d.t)) {
                    if (n2 != 2 && this.d.files.b != 3 && this.d.files.b != 6) {
                        this.d.fail("Could not find a solution");
                        return;
                    }
                    if (n2 != 2) {
                        if (this.d.files.b == 3) {
                            this.d.files.m += this.G;
                        } else {
                            this.d.files.l = this.F;
                            if (this.d.d <= 5) {
                                this.d.log("Using best score as accumulated score giving " + this.d.files.l);
                            }
                        }
                    }
                    this.d.log("*** ALLOWING BOARD NOT COMPLETED, play best solution");
                    this.d.bridge.a(this.d.bestSolutionState, null, false, true, false);
                    int n5 = 0;
                    n4 = 0;
                    CardStack CardStack2 = this.d.initialState.a[this.d.bridge.h].f[0];
                    CardStack CardStack3 = this.d.initialState.a[this.d.bridge.i].f[0];
                    while (n4 >= 0) {
                        n4 = this.a(CardStack2, CardStack3, false);
                        if (n4 >= 0) {
                            this.d.bestSolutionState.d[this.d.bestSolutionState.depth] = Move.a(8, 0, 0, n4);
                            if (this.d.bestSolutionState.depth > 0) {
                                this.d.bestSolutionState.g[this.d.bestSolutionState.depth] = this.d.bestSolutionState.g[this.d.bestSolutionState.depth - 1];
                            }
                            ++this.d.bestSolutionState.depth;
                            ++n5;
                            continue;
                        }
                        if (this.d.d > 5) continue;
                        this.d.log("Dealt another card to get to re-deal icon, count " + n5);
                    }
                    n4 = 0;
                    while (n4 < n5) {
                        this.c(CardStack2, CardStack3);
                        ++n4;
                    }
                    this.d.bestSolutionState.d[this.d.bestSolutionState.depth] = Move.a(24, 0, 0, 0);
                    ++this.d.bestSolutionState.depth;
                    this.b(false);
                    if (this.d.d <= 5) {
                        this.d.log("Flagging SOLVED to exit and process new deal");
                    }
                    n2 = 2;
                    this.B = true;
                }
            } else {
                TriPeaksSolver TriPeaksSolver3 = this;
                n4 = n2;
                GameState GameState2 = TriPeaksSolver3.d.aT;
                TriPeaksSolver TriPeaksSolver4 = TriPeaksSolver3;
                n2 = TriPeaksSolver3.a(GameState2, n4, false);
            }
            if (n2 == 2) {
                this.D = 999;
            } else if (n2 == 1) {
                return;
            }
        }
        if (this.d.d <= 3) {
            this.d.log("Entered depth " + this.d.searchState.depth);
        }
        if (this.D < 0) {
            if (this.d.d <= 2) {
                this.d.log("Depth " + this.d.searchState.depth + " try chaining");
            }
            n2 = this.d.Q;
            this.d.Q += -10 * (1 + n3 / 3);
            if (this.d.Q < 0) {
                if (this.d.d <= 3) {
                    this.d.log("Depth " + this.d.searchState.depth + " complexity " + this.d.Q + " try chaining");
                }
                this.l(n3);
            }
            this.d.Q = n2;
        }
        if (this.D < 0) {
            n2 = this.d.Q;
            this.d.Q += 20;
            if (this.d.Q < 0) {
                if (this.d.d <= 3) {
                    this.d.log("Depth " + this.d.searchState.depth + " complexity " + this.d.Q + " dealindex " + this.d.searchState.dealIndex + " try a deal");
                }
                TriPeaksSolver TriPeaksSolver5 = this;
                int n6 = TriPeaksSolver5.a(TriPeaksSolver5.d.aT.a[7].f[0], this.d.searchState.a[8].f[0], true);
                if (n6 >= 0) {
                    this.d.searchState.d[this.d.searchState.depth] = Move.a(8, 0, 0, n6);
                    ++this.d.searchState.depth;
                    if (this.d.d <= 3) {
                        this.d.log("Recursing after deal of " + n6);
                    }
                    int n7 = n3;
                    n4 = n7 * n7 * 100;
                    this.b += n4;
                    if (this.d.d <= 3) {
                        this.d.log("Dealing with chain of " + n3 + " score now " + this.b);
                    }
                    this.search(-1, 0);
                    this.b -= n4;
                    if (this.d.d <= 3) {
                        this.d.log("Undone deal with chain of " + n3 + " score back to " + this.b);
                    }
                    --this.d.searchState.depth;
                    TriPeaksSolver TriPeaksSolver6 = this;
                    TriPeaksSolver6.c(TriPeaksSolver6.d.aT.a[7].f[0], this.d.searchState.a[8].f[0]);
                }
            }
            this.d.Q = n2;
        }
        if (this.D >= 0) {
            --this.D;
            if (this.d.d <= 1) {
                this.d.log("Backout now " + this.D);
            }
        }
        if (this.d.d <= 3) {
            this.d.log("Leaving depth " + this.d.searchState.depth);
        }
    }

    @Override
    final long computeStateHash() {
        int n2 = 0;
        this.m = 0;
        int n3 = 0;
        while (n3 < 4) {
            int n4 = 0;
            while (n4 < this.d.searchState.a[n3].f.length) {
                if (this.d.searchState.a[n3].f[n4].h()) {
                    TriPeaksSolver TriPeaksSolver2 = this;
                    n2 = (int)((long)n2 + TriPeaksSolver2.a(TriPeaksSolver2.d.aT.a[n3].f[n4], (long)n2, false, false));
                }
                ++n4;
            }
            ++n3;
        }
        n3 = this.d.searchState.a[8].f[0].b();
        if (n3 != 0) {
            n2 = (int)((long)n2 + this.a(n3, this.d.searchState.a[8].f[0].c, (long)n2, false));
        }
        TriPeaksSolver TriPeaksSolver3 = this;
        n2 = (int)((long)n2 + TriPeaksSolver3.a(TriPeaksSolver3.d.aT.a[7].f[0], (long)n2, false, false));
        return n2;
    }

    final CardStack a(StackGroup[] StackGroupArray) {
        CardStack CardStack2 = StackGroupArray[3].f[0];
        if (CardStack2.h || !CardStack2.h()) {
            CardStack2 = TriPeaksSolver.a(StackGroupArray, CardStack2);
        } else if (this.d.d <= 3) {
            this.d.log("Pyramid at " + CardStack2.c + " is available for pairing");
        }
        return CardStack2;
    }

    static CardStack a(StackGroup[] StackGroupArray, CardStack CardStack2) {
        CardStack CardStack3 = null;
        int n2 = CardStack2.b.a;
        while (n2 >= 0) {
            int n3 = 0;
            while (n3 < StackGroupArray[n2].f.length) {
                if (!(n2 == CardStack2.b.a && n3 <= CardStack2.c || !StackGroupArray[n2].f[n3].h() || n2 != 3 && (StackGroupArray[n2 + 1].f[n3].h() || StackGroupArray[n2 + 1].f[n3 + 1].h()))) {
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

    private void l(int n2) {
        Card Card2 = this.d.searchState.a[8].f[0].a();
        int n3 = Card2.f - 1;
        TriPeaksSolver TriPeaksSolver2 = this;
        CardStack CardStack2 = TriPeaksSolver2.a(TriPeaksSolver2.d.aT.a);
        while (CardStack2 != null) {
            if (this.D > 0) break;
            Object object = CardStack2.a();
            int n4 = ((Card)object).f - 1;
            if (n4 == (n3 + 1) % 13 || (n4 + 1) % 13 == n3) {
                long l2;
                int n5;
                if (this.d.d <= 3) {
                    this.d.log("Paired " + Card2 + " with " + object);
                }
                object = CardStack2.d;
                CardStack CardStack3 = CardStack2;
                CardStack3.j();
                this.d.searchState.a[8].f[0].a((CardRun)object);
                this.d.searchState.d[this.d.searchState.depth] = n5 = Move.a(CardStack2);
                ++this.d.searchState.depth;
                int n6 = CardStack2.b.a;
                int n7 = CardStack2.c;
                boolean bl = false;
                if (n6 > 0) {
                    int n8;
                    CardStack CardStack4;
                    if (n7 > 0) {
                        CardStack4 = this.d.searchState.a[n6 - 1].f[n7 - 1];
                        if (!CardStack4.h && CardStack4.b() == 0 && !this.d.searchState.a[n6].f[n7 - 1].h()) {
                            if (this.d.d <= 4) {
                                this.d.log("Open stack " + CardStack4.c + " has a zero card triggering getNextCard");
                            }
                            this.a = n2 + 1;
                            n8 = this.e(CardStack4);
                            if (n8 <= 0) {
                                if (this.d.d <= 5) {
                                    this.d.log("Getnextcard failed, dialog up:" + this.d.E.r);
                                }
                                bl = true;
                            } else {
                                CardStack4.d.a(n8);
                                if (this.d.d < 5) {
                                    this.d.log("Read unknown card on stack" + CardStack4.c + " value " + n8);
                                }
                                this.a(CardStack4);
                            }
                        }
                    }
                    if (n7 < n6 + 6) {
                        CardStack4 = this.d.searchState.a[n6 - 1].f[n7];
                        if (!CardStack4.h && CardStack4.b() == 0 && !this.d.searchState.a[n6].f[n7 + 1].h()) {
                            if (this.d.d <= 4) {
                                this.d.log("Open stack " + CardStack4.c + " has a zero card triggering getNextCard");
                            }
                            this.a = n2 + 1;
                            n8 = this.e(CardStack4);
                            if (n8 <= 0) {
                                if (this.d.d <= 5) {
                                    this.d.log("Getnextcard failed, dialog up:" + this.d.E.r);
                                }
                                bl = true;
                            } else {
                                CardStack4.d.a(n8);
                                this.a(CardStack4);
                            }
                        }
                    }
                }
                if (!bl && this.b(l2 = this.computeStateHash()) < 0) {
                    this.a(l2);
                    if (this.d.d <= 3) {
                        this.d.log("Chaining productive for dest " + CardStack2);
                    }
                    if (this.d.d <= 3) {
                        this.d.log("Entering solve with chain length of " + (n2 + 1));
                    }
                    this.search(n5, n2 + 1);
                }
                --this.d.searchState.depth;
                if (this.d.d <= 3) {
                    this.d.log("Restored " + CardStack2 + ":" + CardStack2.a() + " backout " + this.D);
                }
                this.d.searchState.a[8].f[0].e();
                CardStack CardStack5 = CardStack2;
                CardStack5.i();
            }
            CardStack2 = TriPeaksSolver.a(this.d.searchState.a, CardStack2);
        }
    }

    @Override
    final void dumpState(int n2, boolean bl) {
        if (this.d.d <= n2) {
            this.b(n2);
            StackGroup[] StackGroupArray = bl ? this.d.initialState.a : this.d.searchState.a;
            this.a(n2, StackGroupArray[7]);
            this.a(n2, StackGroupArray[8]);
            n2 = 0;
            while (n2 < 4) {
                StringBuffer stringBuffer = new StringBuffer();
                int n3 = 0;
                while (n3 < 10 - StackGroupArray[n2].f.length) {
                    stringBuffer.append("  ");
                    ++n3;
                }
                n3 = 0;
                while (n3 < StackGroupArray[n2].f.length) {
                    if (StackGroupArray[n2].f[n3].h()) {
                        int n4 = StackGroupArray[n2].f[n3].d.c[0].g;
                        if (n4 != 0) {
                            stringBuffer.append(n4);
                        } else {
                            stringBuffer.append("???");
                        }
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
        HashMap hashMap = this.n();
        int n2 = hashMap.size();
        if (n2 == 51) {
            int[] remainingCards = this.b(hashMap, 1);
            int n3 = 0;
            int n4 = 0;
            while (n4 < 13) {
                int n5 = 0;
                while (n5 < 4) {
                    if (remainingCards[n5 * 13 + n4] != 0) {
                        n3 = (n5 + 1) * 100 + n4 + 1;
                        break;
                    }
                    ++n5;
                }
                ++n4;
            }
            if (this.d.d <= 5) {
                this.d.log("Final card value is " + n3);
            }
            Object object2 = null;
            if (!this.d.searchState.a[7].f[0].e.isEmpty()) {
                object2 = (CardRun)this.d.searchState.a[7].f[0].e.getFirst();
            }
            if (object2 != null && ((CardRun)object2).c[0].g == 0) {
                if (this.y[23][0] != 0) {
                    this.d.fail("Feed stack needs card, but deck already has " + this.y[23][0]);
                }
                this.y[23][0] = n3;
                ((CardRun)object2).a(n3);
            } else {
                Object object3 = null;
                int n6 = 0;
                while (n6 < 4) {
                    object2 = this.d.searchState.a[n6];
                    CardStack[] CardStackArray = ((StackGroup)object2).f;
                    int n7 = ((StackGroup)object2).f.length;
                    int n8 = 0;
                    while (n8 < n7) {
                        object2 = CardStackArray[n8];
                        if (((CardStack)object2).h() && ((CardStack)object2).d.c[0].g == 0) {
                            object3 = object2;
                            break;
                        }
                        ++n8;
                    }
                    if (object3 != null) break;
                    ++n6;
                }
                if (object3 != null) {
                    this.g[((CardStack)object3).b.a][((CardStack)object3).c] = n3;
                    ((CardStack)object3).d.a(n3);
                } else {
                    this.d.fail("51 cards remaining but no postion free for inferred card");
                }
            }
            ++n2;
        }
        return n2;
    }

    @Override
    final int[] d() {
        TriPeaksSolver TriPeaksSolver2 = this;
        return TriPeaksSolver2.b(TriPeaksSolver2.n(), 1);
    }

    private HashMap n() {
        HashMap hashMap = new HashMap(52);
        this.c[0] = this.d.searchState.a[0];
        this.c[1] = this.d.searchState.a[1];
        this.c[2] = this.d.searchState.a[2];
        this.c[3] = this.d.searchState.a[3];
        StackGroup[] StackGroupArray = this.c;
        int n2 = this.c.length;
        int n3 = 0;
        while (n3 < n2) {
            Object object = StackGroupArray[n3];
            CardStack[] CardStackArray = ((StackGroup)object).f;
            int n4 = ((StackGroup)object).f.length;
            int n5 = 0;
            while (n5 < n4) {
                object = CardStackArray[n5];
                if (((CardStack)object).h()) {
                    int n6;
                    object = ((CardStack)object).d;
                    if (((CardRun)object).c[0].g != 0 && (n6 = this.a(hashMap, ((CardRun)object).c[0].g)) > 1) {
                        this.d.fontStats.a();
                        Card Card2 = ((CardRun)object).c[0];
                        Card Card3 = Card2;
                        Card3 = ((CardRun)object).c[0];
                        this.d.fail("ERROR - Too many " + BaseSolver.f(Card2.g) + " of " + BaseSolver.d(Card3.g) + "s in the pyramids");
                    }
                }
                ++n5;
            }
            ++n3;
        }
        for (Object object : this.d.searchState.a[7].f[0].e) {
            if (((CardRun)object).c[0].g == 0 || (n2 = this.a(hashMap, ((CardRun)object).c[0].g)) <= 1) continue;
            this.d.fontStats.a();
            Card Card4 = ((CardRun)object).c[0];
            Card Card5 = Card4;
            Card5 = ((CardRun)object).c[0];
            this.d.fail("ERROR - Too many " + BaseSolver.f(Card4.g) + " of " + BaseSolver.d(Card5.g) + "s in the feed");
        }
        for (Object object : this.d.searchState.a[8].f[0].e) {
            n2 = this.a(hashMap, ((CardRun)object).c[0].g);
            if (n2 <= 1) continue;
            this.d.fontStats.a();
            Card Card6 = ((CardRun)object).c[0];
            Card Card7 = Card6;
            Card7 = ((CardRun)object).c[0];
            this.d.fail("ERROR - Too many " + BaseSolver.f(Card6.g) + " of " + BaseSolver.d(Card7.g) + "s in the pile");
        }
        return hashMap;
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
        int clearedMatches = 0;
        int n4 = 0;
        while (n4 < 4) {
            int n5 = 0;
            while (n5 < 10) {
                if (n5 > n4 + 6) break;
                CardStack CardStack2 = GameState2.a[n4].f[n5];
                if (!CardStack2.h && !CardStack2.h() && TriPeaksSolver.a(CardStack2.d.c[0], n2, n3)) {
                    ++clearedMatches;
                }
                ++n5;
            }
            ++n4;
        }
        return clearedMatches;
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
        int exposedTopStacks = 0;
        if (!GameState2.a[0].f[0].h()) {
            ++exposedTopStacks;
        }
        if (!GameState2.a[0].f[3].h()) {
            ++exposedTopStacks;
        }
        if (!GameState2.a[0].f[6].h()) {
            ++exposedTopStacks;
        }
        int n2 = 0;
        switch (exposedTopStacks) {
            case 1: {
                n2 = 500;
                break;
            }
            case 2: {
                n2 = 1500;
                break;
            }
            case 3: {
                n2 = 6500;
            }
        }
        n2 = this.b + this.a * this.a * 100 + n2;
        if (this.d.d <= 3) {
            this.b(9);
            this.d.log("Current score is " + n2);
        }
        return n2;
    }

    @Override
    final boolean a(GameState GameState2, int n2) {
        if (GameState2 == null) {
            return false;
        }
        if (GameState2.a == null) {
            return false;
        }
        boolean bl = !GameState2.a[0].f[0].h() && !GameState2.a[0].f[3].h() && !GameState2.a[0].f[6].h();
        return bl;
    }

    private void a(int n2, int n3, int n4) {
        if (this.d.d <= 4) {
            this.d.log("Loading card " + n4 + " into pyramid " + (n2 * 10 + n3));
        }
        CardStack CardStack2 = this.d.initialState.a[n2].f[n3];
        CardStack2.a(new CardRun(this.b(CardStack2, n4)));
        this.g[n2][n3] = n4;
    }

    @Override
    final boolean loadStateFromLines(String string, String[] object, int n2) {
        if (this.d.d <= 4) {
            this.d.log("Loading from checkpoint " + string);
        }
        if (n2 != 6) {
            this.d.fail("TriPeaks input file must have 5 rows of cards");
        }
        int n3 = 0;
        try {
            String[] stringArray = object[1].split(",");
            this.a(0, 0, this.d.b(stringArray[0]));
            this.a(0, 3, this.d.b(stringArray[1]));
            this.a(0, 6, this.d.b(stringArray[2]));
            ++n3;
            stringArray = object[2].split(",");
            this.a(1, 0, this.d.b(stringArray[0]));
            this.a(1, 1, this.d.b(stringArray[1]));
            this.a(1, 3, this.d.b(stringArray[2]));
            this.a(1, 4, this.d.b(stringArray[3]));
            this.a(1, 6, this.d.b(stringArray[4]));
            this.a(1, 7, this.d.b(stringArray[5]));
            ++n3;
            stringArray = object[3].split(",");
            int n4 = 0;
            while (n4 < 9) {
                this.a(2, n4, this.d.b(stringArray[n4]));
                ++n4;
            }
            ++n3;
            stringArray = ((String)object[4]).split(",");
            n4 = 0;
            while (n4 < 10) {
                this.a(3, n4, this.d.b(stringArray[n4]));
                ++n4;
            }
        }
        catch (ArrayIndexOutOfBoundsException arrayIndexOutOfBoundsException) {
            this.d.fail("Row " + n3 + " has too few cards");
        }
        try {
            String[] stringArray = object[5].split(",");
            String string2 = stringArray[0];
            this.y[0][0] = n3 = this.d.b(string2);
            CardStack pileStack = this.d.initialState.a[this.d.bridge.i].f[0];
            pileStack.c(new CardRun(this.b(pileStack, n3)));
            if (this.d.d <= 4) {
                this.d.log("Loading card " + n3 + " into deck level 0 and pile");
            }
            int n5 = 1;
            while (n5 < 24) {
                string2 = stringArray[n5];
                this.y[n5][0] = n3 = this.d.b(string2);
                CardStack feedStack = this.d.initialState.a[this.d.bridge.h].f[0];
                if (this.d.d <= 4) {
                    this.d.log("Loading card " + n3 + " into deck level " + n5);
                }
                feedStack.c(new CardRun(this.b(feedStack, n3)));
                ++n5;
            }
        }
        catch (ArrayIndexOutOfBoundsException arrayIndexOutOfBoundsException) {
            this.d.fail("Less than 24 cards in the deal pile");
        }
        if (this.d.bridge instanceof TriPeaksBridge) {
            ((TriPeaksBridge)this.d.bridge).j();
        }
        return this.b(1, false);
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
        if (this.d.d <= 5) {
            this.d.log("Adding " + string + " card " + n2 + " giving " + n3);
        }
        hashMap.put(n4, n3);
    }

    @Override
    final void appendBoardState(StringBuffer stringBuffer) {
        stringBuffer.append(String.valueOf(SolverContext.i[this.d.h]) + "\n# Stacks:\n");
        int n2 = 0;
        while (n2 < 4) {
            int n3 = 3 - n2;
            while (n3 > 0) {
                stringBuffer.append("   ");
                --n3;
            }
            n3 = 0;
            while (n3 < 10) {
                if (n3 > n2 + 6) break;
                if (this.d.initialState.a[n2].f[n3].h) {
                    stringBuffer.append("     ");
                } else {
                    stringBuffer.append(TriPeaksSolver.i(this.g[n2][n3]));
                    stringBuffer.append(", ");
                }
                ++n3;
            }
            stringBuffer.append("\n");
            ++n2;
        }
        stringBuffer.append("# Deck:\n");
        n2 = 0;
        while (n2 < 24) {
            stringBuffer.append(TriPeaksSolver.i(this.y[n2][0]));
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

    final int a(CardStack CardStack2, CardStack CardStack3, boolean bl) {
        if (CardStack2.e.size() == 0) {
            if (this.d.d <= 3) {
                this.d.log("End of deal tries");
            }
            return -1;
        }
        int n2 = 0;
        CardRun CardRun2 = CardStack2.e();
        if (CardRun2 != null) {
            CardStack3.a(CardRun2);
            if (bl && CardRun2.c[0].g == 0) {
                if (this.d.d <= 5) {
                    this.d.log("We are dealing the final unknown card - check if this is actually permitted");
                }
                if (this.d.bridge instanceof TriPeaksBridge && ((TriPeaksBridge)this.d.bridge).i()) {
                    if (this.d.d <= 5) {
                        this.d.log("Play is permitted so play up to the unknown card");
                    }
                    this.d.bridge.a(this.d.searchState, null, false, false, false);
                    this.d.searchState.d[this.d.searchState.depth++] = Move.a(8, 0, 0, 99);
                    this.d.bridge.a(this.d.searchState, null, false, false, false);
                    --this.d.searchState.depth;
                    if (this.y[23][0] != 0) {
                        CardRun2.c[0].a(this.y[23][0]);
                        this.a(CardStack3);
                    } else {
                        CardRun2.c[0].a(0);
                        if (this.d.d <= 5) {
                            this.d.log("Card not read, setting card to 0");
                        }
                    }
                }
                if (CardRun2.c[0].g == 0) {
                    if (this.d.d <= 5) {
                        this.d.log("Denying play of last card because no candidate or it triggered nomore");
                    }
                    CardStack3.e();
                    CardStack2.a(CardRun2);
                    return -1;
                }
            }
            n2 = CardRun2.c[0].f;
            if (this.d.d <= 3) {
                this.d.log("Moving " + CardRun2.c[0] + " to pile");
            }
        }
        return n2;
    }

    final void c(CardStack CardStack2, CardStack CardStack3) {
        CardRun object = CardStack3.e();
        if (this.d.d <= 3) {
            this.d.log("Undeal card " + object.c[0]);
        }
        CardStack2.a(object);
    }

    @Override
    final int a(HashMap hashMap) {
        int n2 = 0;
        int n3 = 0;
        while (n3 < 4) {
            int n4 = 0;
            while (n4 < this.d.initialState.a[n3].f.length) {
                CardStack CardStack2 = this.d.initialState.a[n3].f[n4];
                if (CardStack2.h()) {
                    ++n2;
                    this.a(hashMap, this.d.initialState.a[n3].f[n4].b(), "pyramid");
                }
                ++n4;
            }
            ++n3;
        }
        n3 = 0;
        while (n3 < 24) {
            this.a(hashMap, this.y[n3][0], "deal ");
            ++n2;
            ++n3;
        }
        return n2;
    }

    @Override
    final void g() {
        int n2 = 0;
        while (n2 < 4) {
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
    final int b(CardStack CardStack2) {
        int n2 = -1;
        if (CardStack2.b.a < 7) {
            Object object;
            if (CardStack2.h() && (object = CardStack2.d) != null && !((CardRun)object).b) {
                object = this.d.initialState.a[8].f[0];
                int n3 = ((CardStack)object).c() - 1;
                int n4 = CardStack2.c() - 1;
                if (n4 == (n3 + 1) % 13 || (n4 + 1) % 13 == n3) {
                    if (this.d.d <= 4) {
                        this.d.log("Paired " + n3 + " with " + n4);
                    }
                    n2 = Move.a(CardStack2);
                    this.k(n2);
                }
            }
        } else if (CardStack2.b.a == 7) {
            Object object = this.d.initialState.a[7].f[0];
            if ((object = ((CardStack)object).a()) != null) {
                n2 = Move.a(8, 0, 0, ((Card)object).f);
                this.k(n2);
            }
        }
        return n2;
    }
}


