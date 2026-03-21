package com.solvitaire.app;

import java.awt.Rectangle;

final class StackSnapshot {
   Rectangle a = new Rectangle();
   PixelSample[] b;
   boolean c = true;

   StackSnapshot(CardStack ignoredStack) {
      this.b = new PixelSample[0];
   }
}



