/*
 * Decompiled with CFR 0.152.
 */
package com.solvitaire.app;

import com.solvitaire.app.SolverBridge;
import com.solvitaire.app.SolverContext;
import com.solvitaire.app.CardStack;
import com.solvitaire.app.StackGroup;
import java.util.Vector;

public final class Move {
    int a;
    int b;
    StackGroup c;
    StackGroup d;
    CardStack e;
    int f;
    CardStack g;
    int h;
    int i;
    int j;
    int k;
    int l;
    int m;
    boolean n;
    boolean o;
    boolean p;
    int q;
    int r;

    Move(SolverContext om_02, int n2, int n3) {
        this.j = n3;
        this.a = n2;
        int n4 = n2;
        this.b = n4 >> 24;
        this.n = (this.b & 8) != 0;
        this.o = (this.b & 0x10) != 0;
        n3 = Move.e(n2);
        int n5 = Move.c(n2);
        this.f = Move.f(n2);
        this.h = Move.d(n2);
        n4 = n2;
        this.i = (n4 & 0xF0000) >> 16;
        if (this.n) {
            n4 = n2;
            this.k = n4 & 0xFF;
            n4 = n2;
            this.l = n4 >> 8 & 0xFF;
            n4 = n2;
            this.m = n4 >> 16 & 0xFF;
            if (om_02.bridge.i >= 0) {
                this.c = om_02.initialState.stackGroups[om_02.bridge.i];
                this.e = this.c.stacks[0];
            }
            if (om_02.bridge.h >= 0) {
                this.d = om_02.initialState.stackGroups[om_02.bridge.h];
                this.g = this.d.stacks[0];
                return;
            }
        } else {
            this.c = om_02.initialState.stackGroups[n3];
            this.d = om_02.initialState.stackGroups[n5];
            this.e = this.c == null ? null : this.c.stacks[this.f];
            this.g = this.d == null ? null : this.d.stacks[this.h];
            this.p = (this.b & 1) != 0;
        }
    }

    public final String toString() {
        return this.i + " cards, source " + this.g + " dest " + this.e + " auto:" + this.o + " split:" + this.p;
    }

    static String a(int n2) {
        int n3 = n2;
        if ((n3 >>= 24) == 0) {
            Object[] objectArray = new Object[3];
            n3 = n2;
            objectArray[0] = (n3 & 0xF0000) >> 16;
            n3 = n2;
            objectArray[1] = n3 >> 8 & 0xFF;
            n3 = n2;
            objectArray[2] = n3 & 0xFF;
            return String.format("%d%02d%02d", objectArray);
        }
        Object[] objectArray = new Object[4];
        n3 = n2;
        objectArray[0] = n3 >> 24;
        n3 = n2;
        objectArray[1] = (n3 & 0xF0000) >> 16;
        n3 = n2;
        objectArray[2] = n3 >> 8 & 0xFF;
        n3 = n2;
        objectArray[3] = n3 & 0xFF;
        return String.format("%d%02d%02d%02d", objectArray);
    }

    static int b(int n2) {
        int n3 = n2 / 1000000;
        int n4 = n2 / 10000 % 100;
        int n5 = n2 / 100 % 100;
        n2 %= 100;
        if (n4 > 13) {
            n3 |= 1;
            n4 %= 20;
        }
        return n3 << 24 | n4 << 16 | n5 << 8 | n2;
    }

    static int c(int n2) {
        return (n2 >> 8 & 0xFF) / 10;
    }

    static int d(int n2) {
        return (n2 >> 8 & 0xFF) % 10;
    }

    static int e(int n2) {
        return (n2 & 0xFF) / 10;
    }

    static int f(int n2) {
        return (n2 & 0xFF) % 10;
    }

    static int a(int n2, int n3, CardStack os_02, CardStack os_03, boolean bl) {
        int n4 = 0;
        if (bl) {
            n4 = 2;
        }
        if (n2 > 0) {
            if (n2 > 100) {
                n4 |= n2 / 100 << 4;
            }
            if (n2 % 100 > 20) {
                n4 |= 1;
            }
            n3 = n2 % 20;
        }
        n2 = os_02 == null ? 0 : os_02.group.groupIndex * 10 + os_02.stackIndex;
        int n5 = os_03 == null ? 0 : os_03.group.groupIndex * 10 + os_03.stackIndex;
        return n4 << 24 | n3 << 16 | n2 << 8 | n5;
    }

    static int a(int n2, CardStack os_02, CardStack os_03) {
        int n3 = os_02 == null ? 0 : os_02.group.groupIndex * 10 + os_02.stackIndex;
        int n4 = os_03 == null ? 0 : os_03.group.groupIndex * 10 + os_03.stackIndex;
        return n2 << 16 | n3 << 8 | n4;
    }

    static int a(CardStack os_02) {
        int n2 = os_02.group.groupIndex * 10 + os_02.stackIndex;
        return 0x16300 | n2;
    }

    static int a(int n2, int n3, CardStack os_02, CardStack os_03) {
        if (n3 > 13) {
            n2 |= 1;
            n3 %= 20;
        }
        int n4 = os_02 == null ? 0 : os_02.group.groupIndex * 10 + os_02.stackIndex;
        int n5 = os_03 == null ? 0 : os_03.group.groupIndex * 10 + os_03.stackIndex;
        return n2 << 24 | n3 << 16 | n4 << 8 | n5;
    }

    static int a(int n2, int n3, int n4, int n5) {
        return n2 << 24 | n3 << 16 | n4 << 8 | n5;
    }

    static boolean a(int n2, int n3) {
        return ((n2 ^ n3) & 0xFFFFFF) == 0 && (n2 &= 0x8000000) == (n3 &= 0x8000000);
    }

    static String[] a(SolverBridge e_02, int[] nArray, int n2, int n3, boolean bl) {
        Vector<String> vector = new Vector<String>();
        if (bl) {
            --n2;
            while (n2 >= n3) {
                int n4;
                int n5 = n4 = nArray[n2];
                n5 = n4 >> 24;
                if ((n5 & 4) == 0) {
                    vector.add(String.format(" %3d.\t Undo %s", n2, e_02.a(n4, n5)));
                }
                --n2;
            }
        } else {
            n2 = 0;
            while (n2 < n3) {
                int n6;
                int n7 = n6 = nArray[n2];
                n7 = n6 >> 24;
                if ((n7 & 4) == 0) {
                    vector.add(String.format(" %3d.\t %s", n2, e_02.a(n6, n7)));
                }
                ++n2;
            }
        }
        return vector.toArray(new String[1]);
    }

    static int[] a(int[] nArray, int n2, int n3, boolean bl) {
        int[] nArray2;
        if (bl) {
            int n4 = 0;
            int n5 = 0;
            nArray2 = new int[n2 - n3];
            --n2;
            while (n2 >= n3) {
                int n6 = nArray[n2];
                int n7 = n6;
                n7 = n6;
                n7 = n6 >> 24;
                nArray2[n4++] = n5++;
                if ((n7 & 4) == 0) {
                    // empty if block
                }
                --n2;
            }
        } else {
            int n8 = 0;
            int n9 = 0;
            nArray2 = new int[n3];
            n2 = 0;
            while (n2 < n3) {
                int n10 = nArray[n2];
                int n11 = n10;
                n11 = n10;
                n11 = n10 >> 24;
                nArray2[n8++] = n9++;
                if ((n11 & 4) == 0) {
                    // empty if block
                }
                ++n2;
            }
        }
        return nArray2;
    }
}




