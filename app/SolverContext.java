package com.solvitaire.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class SolverContext {
   static final String n = System.lineSeparator();
   static final String[] bc = new String[]{"", "PLAY", "MSFT", "FILE", "PLAYBACK", "CAPTURE", "ALL_CARDS"};
   static final String[] m = new String[]{"NORMAL", "ALL_CARDS", "FROM_FILE", "CAPTURE", "PLAYBACK", "UNUSED", "UNUSED2"};
   static final String[] i = new String[]{"", "Klondike", "Spider", "FreeCell", "Pyramid", "TriPeaks"};

   int d = 9;
   int h = 3;
   int l = 3;
   int bb = 0;
   int bg = 0;
   int bf = 0;
   int bk = 0;
   int R = 0;
   int Q = 0;
   int W = 0;
   int V = 0;
   int U = 0;
   int X = 0;
   long N = 0L;
   boolean T = false;
   boolean ba = false;
   boolean t = true;
   boolean ad = false;
   boolean aN = false;
   boolean ae = false;
   boolean e = false;
   boolean af = false;
   boolean ag = false;
   boolean ah = false;
   boolean ai = false;
   boolean Y = false;
   boolean aX = false;
   boolean aL = false;
   boolean aI = false;
   boolean aG = false;
   boolean az = false;
   boolean x = false;
   boolean S = false;
   String workspaceRoot = "";
   String aq = "";
   long aF = 0L;
   int aO = 0;

   BaseSolver solver;
   BaseSolver ak;
   SolverBridge bridge;
   SolverBridge al;
   GameState initialState;
   GameState aS;
   GameState searchState;
   GameState aT;
   GameState bestSolutionState = new GameState();
   GameState aY = this.bestSolutionState;
   GameState playbackState = new GameState();
   GameState aZ = this.playbackState;
   SolverFileSet files;
   SolverFileSet k;
   UiStub ui = new UiStub();
   UiStub am = this.ui;
   StatsStub stats = new StatsStub();
   BoardStub board = new BoardStub();
   BpStub fontStats = new BpStub();
   BpStub bp = this.fontStats;
   ActionStub an = new ActionStub();
   TableStub E = new TableStub();

   void log(String message) {
      System.out.println(message);
   }

   void fail(String message) {
      throw new IllegalStateException(message.replace("<br>", System.lineSeparator()));
   }

   void invalidInput(String message, boolean ignored) {
      throw new IllegalArgumentException(message);
   }

   void f(String message) {
      this.log(message);
   }

   void h(String message) {
      this.fail(message);
   }

   void a(String message, boolean ignored) {
      this.invalidInput(message, ignored);
   }

   void syncLegacyAliases() {
      this.aq = this.workspaceRoot;
      this.ak = this.solver;
      this.al = this.bridge;
      this.aS = this.initialState;
      this.aT = this.searchState;
      this.aY = this.bestSolutionState;
      this.aZ = this.playbackState;
      this.k = this.files;
      this.am = this.ui;
      this.bp = this.fontStats;
   }

   void sleepBriefly(long millis) {
      this.sleepBriefly(millis, "");
   }

   void sleepBriefly(long millis, String reason) {
      if (millis <= 0L) {
         return;
      }

      try {
         Thread.sleep(Math.min(millis, 5L));
      } catch (InterruptedException interruptedException) {
         Thread.currentThread().interrupt();
      }
   }

   void a(int code, boolean enabled) {
   }

   void b(int code) {
   }

   int b(String cardCode) {
      return this.parseCardCode(cardCode);
   }

   void b(int code, int delay) {
   }

   void b(String reason, boolean force) {
   }

   void b(boolean enabled) {
   }

   void h() {
   }

   void updateStatus(String status) {
   }

   void k() {
   }

   void n() {
   }

   void a() {
   }

   void writeTextFile(String path, String contents, boolean append) {
      try {
         Path target = Paths.get(path);
         Path parent = target.getParent();
         if (parent != null) {
            Files.createDirectories(parent);
         }

         if (append && Files.exists(target)) {
            Files.writeString(target, contents, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
         } else {
            Files.writeString(target, contents, StandardCharsets.UTF_8);
         }
      } catch (IOException iOException) {
         throw new IllegalStateException("Failed to write " + path, iOException);
      }
   }

   String[] readAllLines(String path) {
      try {
         return Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8).toArray(new String[0]);
      } catch (IOException iOException) {
         throw new IllegalStateException("Failed to read " + path, iOException);
      }
   }

   String readTextFile(String path) {
      try {
         return Files.readString(Paths.get(path), StandardCharsets.UTF_8);
      } catch (IOException iOException) {
         throw new IllegalStateException("Failed to read " + path, iOException);
      }
   }

   static void ensureDirectory(String path) {
      try {
         Files.createDirectories(Paths.get(path));
      } catch (IOException iOException) {
         throw new IllegalStateException("Failed to create directory " + path, iOException);
      }
   }

   final int parseCardCode(String string) {
      if (this.x) {
         return 0;
      }

      string = string.trim().toLowerCase();
      if (string.isEmpty()) {
         return 0;
      }

      int n2 = string.length();
      if (n2 != 2 && (n2 != 3 || string.charAt(0) != '1' || string.charAt(1) != '0')) {
         this.invalidInput("Invalid card " + string + " in input file", false);
      }

      int suit = 0;
      char rankChar = string.charAt(0);
      char suitChar = string.charAt(1);
      if (rankChar == '1') {
         if (suitChar != '0') {
            this.invalidInput("Invalid card " + string + " in input file", false);
            return 0;
         }
         suitChar = string.charAt(2);
      }

      switch (suitChar) {
         case 's':
            suit = 100;
            break;
         case 'h':
            suit = 200;
            break;
         case 'd':
            suit = 300;
            break;
         case 'c':
            suit = 400;
            break;
         case '?':
            suit = 0;
            break;
         default:
            this.invalidInput("Invalid card " + string + " in input file", false);
      }

      switch (rankChar) {
         case 'a':
            return suit + 1;
         case 'j':
            return suit + 11;
         case 'q':
            return suit + 12;
         case 'k':
            return suit + 13;
         case '1':
            return suit + 10;
         case '2':
         case '3':
         case '4':
         case '5':
         case '6':
         case '7':
         case '8':
         case '9':
            return suit + rankChar - '0';
         case '?':
            return suit;
         default:
            this.invalidInput("Invalid card " + string + " in input file", false);
            return 0;
      }
   }

   static String describeThrowable(Throwable throwable) {
      return throwable.toString();
   }

    static String describe(Object object) {
      return String.valueOf(object);
   }

   static final class BoardStub {
      final RepaintStub ae = new RepaintStub();

      void repaintBoard() {
      }

      void clickBackground() {
      }
   }

   static final class RepaintStub {
      void repaint() {
      }

      void repaint(int x, int y, int width, int height) {
      }
   }

   static final class BpStub {
      final FontStub c = new FontStub();
      int e = 0;
      int f = 0;

      void a() {
      }

      void reset() {
      }
   }

   static final class FontStub {
      String b = "solver";
   }

   static final class TableStub {
      final RectStub a = new RectStub();
      int b = Card.b;
      int c = Card.c;
      int h = 1;
      boolean r = false;

      void p() {
      }

      void a(boolean skipDialogs, boolean showAds) {
      }

      void a(StringBuffer stringBuffer, StackGroup ot_02) {
      }
   }

   static final class ActionStub {
      void h() {
      }
   }

   static final class RectStub {
      double a() {
         return 0.0;
      }

      double b() {
         return 0.0;
      }
   }
}



