/*
 * Decompiled with CFR 0.152.
 */
package com.solvitaire.app;

import com.solvitaire.app.Card;
import com.solvitaire.app.SolverContext;
import com.solvitaire.app.CardStack;
import java.util.Arrays;

/*
 * Renamed from com.solvitaire.app.ok
 */
final class CardRun {
    public int a = 0;
    boolean b;
    Card[] c = new Card[13];
    CardStack d;

    CardRun() {
        this.a = 0;
    }

    CardRun(Card nT2) {
        this.c[0] = nT2;
        this.a = 1;
    }

    CardRun(CardRun ok_02) {
        this.a = ok_02.a;
        this.b = ok_02.b;
        this.c = Arrays.copyOf(ok_02.c, 13);
    }

    final void a(int n2) {
        if (this.a != 1 || n2 <= 0 || this.c[0].g != 0 && this.c[0].g != n2) {
            String string = "setCardValue called on run existing length " + this.a + " existing card " + this.c[0].g + " new value " + n2;
            SolverContext context = this.d.context;
            context.invalidInput(string, false);
        }
        this.c[0].a(n2);
    }

    static boolean a(Card nT2, Card nT3) {
        return CardRun.a(nT2) ^ CardRun.a(nT3);
    }

    private static boolean a(Card nT2) {
        return nT2.e == 1 || nT2.e == 4;
    }

    final int a(Card nT2, Card nT3, int n2, boolean bl) {
        int n3;
        if (!bl) {
            if (!this.d.alternatingColors && nT2.e == nT3.e) {
                return -1;
            }
            n3 = nT2.f - nT3.f;
        } else {
            n3 = nT2.g - nT3.g;
        }
        if (n3 <= 0 || n3 > n2) {
            n3 = -1;
        }
        return n3;
    }

    final int a(CardRun ok_02, int n2) {
        int n3 = 0;
        while (n3 < n2) {
            this.c[this.a + n3] = ok_02.c[ok_02.a - n2 + n3];
            ++n3;
        }
        this.a += n2;
        if (n2 < ok_02.a) {
            n2 += 20;
        }
        return n2;
    }

    final CardRun b(int n2) {
        CardRun ok_02 = new CardRun();
        ok_02.a(this, n2);
        this.a -= n2;
        return ok_02;
    }

    public final String toString() {
        StringBuffer stringBuffer = new StringBuffer("Run:");
        boolean bl = true;
        Card[] nTArray = this.c;
        int n2 = this.c.length;
        int n3 = 0;
        while (n3 < n2) {
            Card nT2 = nTArray[n3];
            if (nT2 == null) break;
            if (!bl) {
                stringBuffer.append(",");
            }
            bl = false;
            stringBuffer.append(nT2.g);
            ++n3;
        }
        return stringBuffer.toString();
    }
}




