package com.solvitaire.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class SolvableDealBatchMain {
   private final BatchConfig config;

   public SolvableDealBatchMain() {
      this(BatchConfig.defaultSpiderConfig());
   }

   public SolvableDealBatchMain(BatchConfig config) {
      this.config = config;
   }

   public static void main(String[] args) throws IOException {
      if (args.length == 0) {
         new SolvableDealBatchMain().run();
         return;
      }
      new SolvableDealBatchMain(BatchConfig.fromArgs(args)).run();
   }

   public void run() throws IOException {
      this.config.validate();

      Path outputRoot = this.config.outputRoot.toAbsolutePath();
      Path workRoot = outputRoot.resolve("_work");
      Path solvedRoot = outputRoot.resolve("solved");
      Path solvedVariantDir = solvedRoot.resolve(this.config.variant.directoryName(this.config.parameter));

      Files.createDirectories(workRoot);
      Files.createDirectories(solvedVariantDir);

      List<ValidatedDeal> acceptedDeals = new ArrayList<>();
      long seed = this.config.firstSeed;
      int attempts = 0;

      while (acceptedDeals.size() < this.config.desiredSolvedDeals && attempts < this.config.maxAttempts) {
         attempts++;
         ValidationResult result = this.generateAndValidate(seed, workRoot, solvedVariantDir);
         if (result.acceptedDeal != null) {
            acceptedDeals.add(result.acceptedDeal);
            System.out.println(String.format("accepted seed=%d moves=%d saved=%s", result.acceptedDeal.seed, result.acceptedDeal.moveCount, result.acceptedDeal.cardsFile));
         } else {
            System.out.println(String.format("rejected seed=%d reason=%s", seed, result.reason));
         }
         seed++;
      }

      this.writeSummary(solvedVariantDir, acceptedDeals, attempts);
      System.out.println(String.format("run complete: accepted=%d attempts=%d output=%s", acceptedDeals.size(), attempts, solvedVariantDir));
   }

   private ValidationResult generateAndValidate(long seed, Path workRoot, Path solvedVariantDir) {
      Path candidateCardsFile = null;
      Path candidateSolutionFile = null;
      Path candidateReadableSolutionFile = null;
      try {
         candidateCardsFile = DealFileIO.writeGameStyleDeal(workRoot, this.config.variant, this.config.parameter, seed);
         SolveOutcome outcome = this.solve(candidateCardsFile);
         candidateSolutionFile = outcome.solutionFile;
         candidateReadableSolutionFile = outcome.readableSolutionFile;

         if (!outcome.solved) {
            this.deleteIfExists(candidateSolutionFile);
            this.deleteIfExists(candidateReadableSolutionFile);
            this.deleteIfExists(candidateCardsFile);
            return ValidationResult.rejected("solver found no solution");
         }

         Path finalCardsFile = solvedVariantDir.resolve(candidateCardsFile.getFileName().toString());
         Path finalSolutionFile = solvedVariantDir.resolve(candidateSolutionFile.getFileName().toString());
         Path finalReadableSolutionFile = solvedVariantDir.resolve(candidateReadableSolutionFile.getFileName().toString());
         Files.copy(candidateCardsFile, finalCardsFile, StandardCopyOption.REPLACE_EXISTING);
         Files.copy(candidateSolutionFile, finalSolutionFile, StandardCopyOption.REPLACE_EXISTING);
         Files.copy(candidateReadableSolutionFile, finalReadableSolutionFile, StandardCopyOption.REPLACE_EXISTING);
         Files.writeString(solvedVariantDir.resolve("chkpt.txt"), Long.toString(seed), StandardCharsets.US_ASCII);

         this.deleteIfExists(candidateSolutionFile);
         this.deleteIfExists(candidateReadableSolutionFile);
         this.deleteIfExists(candidateCardsFile);
         return ValidationResult.accepted(new ValidatedDeal(seed, outcome.moveCount, finalCardsFile, finalSolutionFile, finalReadableSolutionFile));
      } catch (Throwable throwable) {
         this.deleteIfExists(candidateSolutionFile);
         this.deleteIfExists(candidateReadableSolutionFile);
         this.deleteIfExists(candidateCardsFile);
         return ValidationResult.rejected(SolverContext.describeThrowable(throwable));
      }
   }

   private SolveOutcome solve(Path cardsFile) throws IOException {
      SolverContext context = new SolverContext();
      context.d = 99;
      context.h = variantId(this.config.variant);
      context.files = new SolverFileSet(cardsFile);
      context.files.b = 1;
      context.files.variantSlug = this.config.variant.slug();
      context.initialState = allocateState(context, this.config.variant);
      context.bestSolutionState = new GameState();
      context.playbackState = new GameState();
      context.initialState.syncLegacyAliases();
      context.bestSolutionState.syncLegacyAliases();
      context.playbackState.syncLegacyAliases();
      context.syncLegacyAliases();

      BaseSolver solver = createSolver(context, this.config.variant);
      solver.C = false;
      context.bridge = new SolverBridge(solver) {
      };
      context.syncLegacyAliases();
      configureReader(context.bridge, this.config.variant);

      Path solutionFile = cardsFile.resolveSibling("solution_" + cardsFile.getFileName());
      Path readableSolutionFile = readableSolutionFileFor(solutionFile);
      Files.deleteIfExists(solutionFile);
      Files.deleteIfExists(readableSolutionFile);

      solver.solve();

      int[] moves = readMoves(solutionFile);
      if (moves.length > 0) {
         writeReadableSolution(context, moves, readableSolutionFile);
      }
      return new SolveOutcome(moves.length > 0, moves.length, solutionFile, readableSolutionFile);
   }

   private static int variantId(DealVariant variant) {
      switch (variant) {
         case KLONDIKE:
            return 1;
         case SPIDER:
            return 2;
         case FREECELL:
            return 3;
         case PYRAMID:
            return 4;
         case TRIPEAKS:
            return 5;
         default:
            throw new IllegalArgumentException("Unsupported batch variant: " + variant.slug());
      }
   }

   private static BaseSolver createSolver(SolverContext context, DealVariant variant) {
      switch (variant) {
         case KLONDIKE:
            return new KlondikeSolver(context);
         case SPIDER:
            return new SpiderSolver(context);
         case FREECELL:
            return new FreeCellSolver(context);
         case PYRAMID:
            return new PyramidSolver(context);
         case TRIPEAKS:
            return new TriPeaksSolver(context);
         default:
            throw new IllegalArgumentException("No solver available for variant " + variant.slug());
      }
   }

   private static void configureReader(SolverBridge reader, DealVariant variant) {
      if (variant == DealVariant.KLONDIKE) {
         reader.h = 1;
         reader.i = 2;
      } else if (variant == DealVariant.SPIDER) {
         reader.h = 1;
      } else if (variant == DealVariant.PYRAMID || variant == DealVariant.TRIPEAKS) {
         reader.h = 7;
         reader.i = 8;
      }
   }

   private static GameState allocateState(SolverContext context, DealVariant variant) {
      switch (variant) {
         case KLONDIKE:
            return allocateKlondikeState(context);
         case SPIDER:
            return allocateSpiderState(context);
         case FREECELL:
            return allocateFreeCellState(context);
         case PYRAMID:
            return allocatePyramidState(context);
         case TRIPEAKS:
            return allocateTriPeaksState(context);
         default:
            throw new IllegalArgumentException("No state allocator for variant " + variant.slug());
      }
   }

   private static GameState allocateKlondikeState(SolverContext context) {
      GameState state = new GameState();
      state.stackGroups[0] = new StackGroup(context, "Stack", 0, 7, 1, 9);
      state.stackGroups[1] = new StackGroup(context, "Feed", 1, 1, 1, 258);
      state.stackGroups[2] = new StackGroup(context, "Pile", 2, 1, 1, 18);
      state.stackGroups[3] = new StackGroup(context, "Aces", 3, 4, 1, 2);
      for (int index = 0; index < 4; ++index) {
         state.stackGroups[3].stacks[index].foundationSuit = -1;
      }
      return state;
   }

   private static GameState allocateSpiderState(SolverContext context) {
      GameState state = new GameState();
      state.stackGroups[0] = new StackGroup(context, "Stack", 0, 10, 7, 1);
      state.stackGroups[1] = new StackGroup(context, "Feed", 1, 1, 1, 2);
      state.stackGroups[2] = new StackGroup(context, "Suits", 2, 8, 0, 66);
      return state;
   }

   private static GameState allocateFreeCellState(SolverContext context) {
      GameState state = new GameState();
      state.stackGroups[0] = new StackGroup(context, "Stack", 0, 8, 7, 9);
      state.stackGroups[1] = new StackGroup(context, "WorkArea", 1, 4, 1, 2);
      state.stackGroups[2] = new StackGroup(context, "Aces", 2, 4, 1, 2);
      state.stackGroups[2].stacks[0].foundationSuit = 2;
      state.stackGroups[2].stacks[1].foundationSuit = 4;
      state.stackGroups[2].stacks[2].foundationSuit = 3;
      state.stackGroups[2].stacks[3].foundationSuit = 1;
      return state;
   }

   private static GameState allocatePyramidState(SolverContext context) {
      GameState state = new GameState();
      state.stackGroups[0] = new StackGroup(context, "Row 0", 0, 1, 1, 34);
      state.stackGroups[1] = new StackGroup(context, "Row 1", 1, 2, 1, 34);
      state.stackGroups[2] = new StackGroup(context, "Row 2", 2, 3, 1, 34);
      state.stackGroups[3] = new StackGroup(context, "Row 3", 3, 4, 1, 34);
      state.stackGroups[4] = new StackGroup(context, "Row 4", 4, 5, 1, 34);
      state.stackGroups[5] = new StackGroup(context, "Row 5", 5, 6, 1, 34);
      state.stackGroups[6] = new StackGroup(context, "Row 6", 6, 7, 1, 34);
      state.stackGroups[7] = new StackGroup(context, "Deck feed", 7, 2, 1, 2);
      state.stackGroups[8] = new StackGroup(context, "Deck pile", 8, 2, 1, 2);
      state.stackGroups[7].stacks[1].lockKnownState();
      state.stackGroups[8].stacks[1].lockKnownState();
      return state;
   }

   private static GameState allocateTriPeaksState(SolverContext context) {
      GameState state = new GameState();
      state.stackGroups[0] = new StackGroup(context, "Row 0", 0, 7, 1, 34);
      state.stackGroups[1] = new StackGroup(context, "Row 1", 1, 8, 1, 34);
      state.stackGroups[2] = new StackGroup(context, "Row 2", 2, 9, 1, 34);
      state.stackGroups[3] = new StackGroup(context, "Row 3", 3, 10, 1, 34);
      state.stackGroups[7] = new StackGroup(context, "Feed", 7, 1, 1, 2);
      state.stackGroups[8] = new StackGroup(context, "Pile", 8, 1, 1, 2);
      state.stackGroups[0].stacks[1].lockKnownState();
      state.stackGroups[0].stacks[2].lockKnownState();
      state.stackGroups[0].stacks[4].lockKnownState();
      state.stackGroups[0].stacks[5].lockKnownState();
      state.stackGroups[1].stacks[2].lockKnownState();
      state.stackGroups[1].stacks[5].lockKnownState();
      return state;
   }

   private static int[] readMoves(Path solutionFile) throws IOException {
      if (!Files.exists(solutionFile)) {
         return new int[0];
      }

      String content = Files.readString(solutionFile, StandardCharsets.UTF_8).trim();
      if (content.isEmpty()) {
         return new int[0];
      }

      String[] parts = content.split(",");
      List<Integer> moves = new ArrayList<>(parts.length);
      for (String part : parts) {
         String trimmed = part.trim();
         if (trimmed.isEmpty()) {
            continue;
         }
         moves.add(Move.b(Integer.parseInt(trimmed)));
      }

      int[] values = new int[moves.size()];
      for (int index = 0; index < moves.size(); ++index) {
         values[index] = moves.get(index);
      }
      return values;
   }

   private static Path readableSolutionFileFor(Path solutionFile) {
      String fileName = solutionFile.getFileName().toString();
      int dotIndex = fileName.lastIndexOf('.');
      String readableName = dotIndex >= 0
         ? fileName.substring(0, dotIndex) + "_readable" + fileName.substring(dotIndex)
         : fileName + "_readable.txt";
      return solutionFile.resolveSibling(readableName);
   }

   private static void writeReadableSolution(SolverContext context, int[] moves, Path readableSolutionFile) throws IOException {
      String[] lines = Move.a(context.bridge, moves, 0, moves.length, false);
      StringBuilder builder = new StringBuilder();
      builder.append("variant=").append(context.files.variantSlug).append(System.lineSeparator());
      builder.append("moves=").append(moves.length).append(System.lineSeparator());
      builder.append(System.lineSeparator());
      for (String line : lines) {
         if (line != null && !line.isEmpty()) {
            builder.append(stripRawMoveCode(line)).append(System.lineSeparator());
         }
      }
      Files.writeString(readableSolutionFile, builder.toString(), StandardCharsets.UTF_8);
   }

   private static String stripRawMoveCode(String line) {
      int marker = line.lastIndexOf(" [");
      if (marker < 0 || !line.endsWith("]")) {
         return line;
      }
      return line.substring(0, marker);
   }

   private void writeSummary(Path solvedVariantDir, List<ValidatedDeal> acceptedDeals, int attempts) throws IOException {
      StringBuilder builder = new StringBuilder();
      builder.append("variant=").append(this.config.variant.slug()).append(System.lineSeparator());
      builder.append("parameter=").append(this.config.parameter).append(System.lineSeparator());
      builder.append("requestedSolvedDeals=").append(this.config.desiredSolvedDeals).append(System.lineSeparator());
      builder.append("acceptedSolvedDeals=").append(acceptedDeals.size()).append(System.lineSeparator());
      builder.append("attempts=").append(attempts).append(System.lineSeparator());
      builder.append("firstSeed=").append(this.config.firstSeed).append(System.lineSeparator());
      builder.append(System.lineSeparator());

      for (ValidatedDeal deal : acceptedDeals) {
         builder.append("seed=").append(deal.seed)
            .append(",moves=").append(deal.moveCount)
            .append(",cards=").append(deal.cardsFile.getFileName())
            .append(",solution=").append(deal.solutionFile.getFileName())
            .append(",readableSolution=").append(deal.readableSolutionFile.getFileName())
            .append(System.lineSeparator());
      }

      Files.writeString(solvedVariantDir.resolve("summary.txt"), builder.toString(), StandardCharsets.UTF_8);
   }

   private void deleteIfExists(Path path) {
      if (path == null) {
         return;
      }
      try {
         Files.deleteIfExists(path);
      } catch (IOException ignored) {
      }
   }

   public static final class BatchConfig {
      final DealVariant variant;
      final int parameter;
      final long firstSeed;
      final int desiredSolvedDeals;
      final int maxAttempts;
      final Path outputRoot;

      BatchConfig(DealVariant variant, int parameter, long firstSeed, int desiredSolvedDeals, int maxAttempts, Path outputRoot) {
         this.variant = variant;
         this.parameter = parameter;
         this.firstSeed = firstSeed;
         this.desiredSolvedDeals = desiredSolvedDeals;
         this.maxAttempts = maxAttempts;
         this.outputRoot = outputRoot;
      }

      static BatchConfig defaultSpiderConfig() {
         return new BatchConfig(
            DealVariant.SPIDER,
            1,
            1L,
            2,
            20,
            Path.of("batch_output")
         );
      }

      static BatchConfig fromArgs(String[] args) {
         if (args.length != 6) {
            throw new IllegalArgumentException(
               "Usage: java com.solvitaire.app.SolvableDealBatchMain <variant> <parameter> <first-seed> <desired-solved-deals> <max-attempts> <output-root>");
         }

         return new BatchConfig(
            DealVariant.fromSlug(args[0]),
            Integer.parseInt(args[1]),
            Long.parseLong(args[2]),
            Integer.parseInt(args[3]),
            Integer.parseInt(args[4]),
            Path.of(args[5]).toAbsolutePath()
         );
      }

      void validate() {
         this.variant.validateParameter(this.parameter);
         if (this.desiredSolvedDeals <= 0) {
            throw new IllegalArgumentException("desiredSolvedDeals must be > 0");
         }
         if (this.maxAttempts < this.desiredSolvedDeals) {
            throw new IllegalArgumentException("maxAttempts must be >= desiredSolvedDeals");
         }
      }
   }

   private static final class SolveOutcome {
      final boolean solved;
      final int moveCount;
      final Path solutionFile;
      final Path readableSolutionFile;

      SolveOutcome(boolean solved, int moveCount, Path solutionFile, Path readableSolutionFile) {
         this.solved = solved;
         this.moveCount = moveCount;
         this.solutionFile = solutionFile;
         this.readableSolutionFile = readableSolutionFile;
      }
   }

   private static final class ValidatedDeal {
      final long seed;
      final int moveCount;
      final Path cardsFile;
      final Path solutionFile;
      final Path readableSolutionFile;

      ValidatedDeal(long seed, int moveCount, Path cardsFile, Path solutionFile, Path readableSolutionFile) {
         this.seed = seed;
         this.moveCount = moveCount;
         this.cardsFile = cardsFile;
         this.solutionFile = solutionFile;
         this.readableSolutionFile = readableSolutionFile;
      }
   }

   private static final class ValidationResult {
      final ValidatedDeal acceptedDeal;
      final String reason;

      private ValidationResult(ValidatedDeal acceptedDeal, String reason) {
         this.acceptedDeal = acceptedDeal;
         this.reason = reason;
      }

      static ValidationResult accepted(ValidatedDeal acceptedDeal) {
         return new ValidationResult(acceptedDeal, null);
      }

      static ValidationResult rejected(String reason) {
         return new ValidationResult(null, reason);
      }
   }
}
