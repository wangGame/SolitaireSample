package com.solvitaire.app;

abstract class SolverBridge {
   int a = 0;
   int b = 0;
   long d = 0L;
   int h = -1;
   int i = -1;
   BridgeSlotState[] l = new BridgeSlotState[20];
   int m = 0;
   protected final BaseSolver v;
   protected final SolverContext f;

   SolverBridge(BaseSolver solver) {
      this.v = solver;
      this.f = solver.d;
      for(int n = 0; n < this.l.length; ++n) {
         this.l[n] = new BridgeSlotState();
      }
   }

   void d() {
   }

   boolean loadInitialState() {
      return this.v.loadCheckpointState();
   }

   boolean e() {
      return this.loadInitialState();
   }

   int a(GameState state, CardStack stack, boolean playback, boolean allowAuto, boolean interactive) {
      return 0;
   }

   int a(int[] moves) {
      return moves == null ? 0 : moves.length;
   }

   void c(CardStack stack) {
   }

   void a(CardStack stack, int value) {
   }

   void g() {
   }

   String a(int move, int flags) {
      Move decodedMove = new Move(this.f, move, flags);
      String rawMove = Move.a(move);
      if ((flags & 8) != 0) {
         return this.describeSpecialMove(decodedMove, rawMove);
      }

      StringBuilder description = new StringBuilder();
      description.append("move ")
         .append(decodedMove.i)
         .append(decodedMove.i == 1 ? " card: " : " cards: ")
         .append(this.describeStack(decodedMove.g))
         .append(" -> ")
         .append(this.describeStack(decodedMove.e));
      if (decodedMove.p) {
         description.append(" (split)");
      }
      if (decodedMove.o) {
         description.append(" (auto)");
      }
      description.append(" [").append(rawMove).append("]");
      return description.toString();
   }

   private String describeSpecialMove(Move decodedMove, String rawMove) {
      StringBuilder description = new StringBuilder();
      switch (this.f.h) {
         case 1:
            if (decodedMove.i == 1) {
               description.append("recycle Pile back to Feed, then deal ")
                  .append(decodedMove.m)
                  .append(decodedMove.m == 1 ? " card" : " cards");
            } else {
               description.append("deal ")
                  .append(decodedMove.m)
                  .append(decodedMove.m == 1 ? " card from Feed" : " cards from Feed");
            }
            break;
         case 2:
            description.append("deal a new row from Feed to all stacks");
            break;
         default:
            description.append("special move");
            break;
      }
      if (decodedMove.o) {
         description.append(" (auto)");
      }
      description.append(" [").append(rawMove).append("]");
      return description.toString();
   }

   private String describeStack(CardStack stack) {
      if (stack == null) {
         return "none";
      }

      String groupName = stack.group.name;
      if (stack.group.stackCount <= 1) {
         return groupName;
      }
      return groupName + "[" + stack.stackIndex + "]";
   }

   static int a(int[] sourceMoves, int[] targetMoves, int depth) {
      if (sourceMoves == null || targetMoves == null) {
         return 0;
      }

      int count = Math.min(depth, Math.min(sourceMoves.length, targetMoves.length));
      if (count > 0) {
         System.arraycopy(sourceMoves, 0, targetMoves, 0, count);
      }
      return count;
   }
}



