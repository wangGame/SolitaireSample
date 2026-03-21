package com.solvitaire.app;

import java.awt.Point;
import java.awt.Rectangle;

public final class Card {
   static int b = 80;
   static int c = 110;

   SolverContext d;
   int e;
   int f;
   int g;
   Point h = new Point();
   Object i;
   Object j;
   boolean k;
   boolean l;
   boolean m;
   CardStack n;
   CardRun o;
   int p;
   private Rectangle x;
   private boolean y;
   private boolean z;

   Card(SolverContext om_02) {
      this.d = om_02;
   }

   final void a(boolean bl) {
      this.y = bl;
   }

   final boolean a() {
      return this.y;
   }

   final void b(boolean bl) {
      this.z = bl;
   }

   final boolean isMarked() {
      return this.z;
   }

   final void a(int n2) {
      this.g = n2;
      this.f = n2 % 100;
      this.e = n2 / 100;
   }

   final void setLocation(int n2, int n3) {
      this.h.setLocation(n2, n3);
      this.x = new Rectangle(n2, n3, b, c);
   }

   final void c(boolean bl) {
      this.k = bl;
   }

   final void a(int n2, int n3, int n4, int n5, int n6, int n7) {
      this.m = n7 == 1;
      this.setLocation(n4, n5);
   }

   final void c() {
   }

   final boolean b(int n2, int n3) {
      return this.x != null && this.x.contains(n2, n3);
   }

   public String toString() {
      return Integer.toString(this.g);
   }
}



