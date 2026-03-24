package com.solvitaire.rewrite;

import java.util.Arrays;
import java.util.Random;

final class SpiderOriginalMutableState {
    static final int TABLEAU_COUNT = 10;
    static final int COMPLETE_RUN_LENGTH = 13;
    private static final int COLUMN_CAPACITY = 104;
    private static final int[] HASH_CARD_PRIMES = new int[414];
    private static final long[] HASH_STACK_RANDOMS = new long[150];
    private static final int HASH_EMPTY_STACK;
    private static final int HASH_UNKNOWN_EXPOSED;

    static {
        Random random = new Random(314159265358979323L);
        for (int index = 0; index < HASH_STACK_RANDOMS.length; index++) {
            random.nextLong();
        }
        for (int index = 0; index < HASH_STACK_RANDOMS.length; index++) {
            HASH_STACK_RANDOMS[index] = 1L + Math.floorMod(random.nextLong(), 1_000_000_000_000L - 1L);
        }

        boolean[] primes = sievePrimes(500);
        int nextPrime = 3;
        for (int suit = 1; suit < 5; suit++) {
            for (int rank = 1; rank < 14; rank++) {
                while (!primes[nextPrime]) {
                    nextPrime++;
                }
                HASH_CARD_PRIMES[suit * 100 + rank] = nextPrime++;
            }
        }
        while (!primes[nextPrime]) {
            nextPrime++;
        }
        int hashEndOfStack = nextPrime++;
        while (!primes[nextPrime]) {
            nextPrime++;
        }
        HASH_EMPTY_STACK = nextPrime++;
        while (!primes[nextPrime]) {
            nextPrime++;
        }
        HASH_UNKNOWN_EXPOSED = nextPrime;
    }

    private final int[][] hiddenCards;
    private final int[][] faceUpCards;
    private final int[][] visibleRunStarts;
    private final int[][] visibleRunLengths;
    private final boolean[][] visibleRunFlags;
    private final int[] hiddenLengths;
    private final int[] faceUpLengths;
    private final int[] visibleRunCounts;
    private final int[] pendingRevealCards;
    private final int[] stockCards;
    private final long[] columnHashes;
    private int stockOffset;
    private int completedRuns;
    private int progressIndex;
    private long boardHash;

    SpiderOriginalMutableState(SpiderOriginalParsedDeal deal) {
        this.hiddenCards = new int[TABLEAU_COUNT][COLUMN_CAPACITY];
        this.faceUpCards = new int[TABLEAU_COUNT][COLUMN_CAPACITY];
        this.visibleRunStarts = new int[TABLEAU_COUNT][COLUMN_CAPACITY];
        this.visibleRunLengths = new int[TABLEAU_COUNT][COLUMN_CAPACITY];
        this.visibleRunFlags = new boolean[TABLEAU_COUNT][COLUMN_CAPACITY];
        this.hiddenLengths = new int[TABLEAU_COUNT];
        this.faceUpLengths = new int[TABLEAU_COUNT];
        this.visibleRunCounts = new int[TABLEAU_COUNT];
        this.pendingRevealCards = new int[TABLEAU_COUNT];
        this.columnHashes = new long[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            this.hiddenLengths[column] = deal.hidden()[column].length;
            this.faceUpLengths[column] = deal.faceUp()[column].length;
            System.arraycopy(deal.hidden()[column], 0, this.hiddenCards[column], 0, deal.hidden()[column].length);
            System.arraycopy(deal.faceUp()[column], 0, this.faceUpCards[column], 0, deal.faceUp()[column].length);
            rebuildVisibleRuns(column);
            this.columnHashes[column] = computeColumnHash(column);
            this.boardHash += this.columnHashes[column];
        }
        this.stockCards = Arrays.copyOf(deal.stock(), deal.stock().length);
        this.stockOffset = 0;
        this.completedRuns = 0;
        this.progressIndex = 0;
    }

    StateCheckpoint checkpoint() {
        int[] columns = new int[TABLEAU_COUNT];
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            columns[column] = column;
        }
        return checkpointForColumns(true, columns);
    }

    StateCheckpoint checkpointForColumns(int... columns) {
        return checkpointForColumns(false, columns);
    }

    StateCheckpoint checkpointForColumns(boolean includeStock, int... columns) {
        boolean[] included = new boolean[TABLEAU_COUNT];
        int uniqueCount = 0;
        for (int column : columns) {
            if (column < 0 || column >= TABLEAU_COUNT || included[column]) {
                continue;
            }
            included[column] = true;
            uniqueCount++;
        }

        int[][] hiddenCopy = new int[TABLEAU_COUNT][];
        int[][] faceUpCopy = new int[TABLEAU_COUNT][];
        int[][] visibleRunStartsCopy = new int[TABLEAU_COUNT][];
        int[][] visibleRunLengthsCopy = new int[TABLEAU_COUNT][];
        boolean[][] visibleRunFlagsCopy = new boolean[TABLEAU_COUNT][];
        int[] touchedColumns = new int[uniqueCount];
        int touchedIndex = 0;
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            if (!included[column]) {
                continue;
            }
            touchedColumns[touchedIndex++] = column;
            hiddenCopy[column] = Arrays.copyOf(this.hiddenCards[column], this.hiddenLengths[column]);
            faceUpCopy[column] = Arrays.copyOf(this.faceUpCards[column], this.faceUpLengths[column]);
            visibleRunStartsCopy[column] = Arrays.copyOf(this.visibleRunStarts[column], this.visibleRunCounts[column]);
            visibleRunLengthsCopy[column] = Arrays.copyOf(this.visibleRunLengths[column], this.visibleRunCounts[column]);
            visibleRunFlagsCopy[column] = Arrays.copyOf(this.visibleRunFlags[column], this.visibleRunCounts[column]);
        }
        int[] stockRemaining = includeStock
            ? Arrays.copyOfRange(this.stockCards, this.stockOffset, this.stockCards.length)
            : null;
        return new StateCheckpoint(
            touchedColumns,
            hiddenCopy,
            faceUpCopy,
            visibleRunStartsCopy,
            visibleRunLengthsCopy,
            visibleRunFlagsCopy,
            Arrays.copyOf(this.pendingRevealCards, TABLEAU_COUNT),
            stockRemaining,
            Arrays.copyOf(this.columnHashes, TABLEAU_COUNT),
            this.boardHash,
            this.completedRuns,
            this.progressIndex
        );
    }

    void restore(StateCheckpoint checkpoint) {
        for (int column : checkpoint.touchedColumns()) {
            this.hiddenLengths[column] = checkpoint.hidden()[column].length;
            this.faceUpLengths[column] = checkpoint.faceUp()[column].length;
            this.visibleRunCounts[column] = checkpoint.visibleRunStarts()[column].length;
            this.pendingRevealCards[column] = checkpoint.pendingRevealCards()[column];
            Arrays.fill(this.hiddenCards[column], 0);
            Arrays.fill(this.faceUpCards[column], 0);
            Arrays.fill(this.visibleRunStarts[column], 0);
            Arrays.fill(this.visibleRunLengths[column], 0);
            Arrays.fill(this.visibleRunFlags[column], false);
            System.arraycopy(checkpoint.hidden()[column], 0, this.hiddenCards[column], 0, checkpoint.hidden()[column].length);
            System.arraycopy(checkpoint.faceUp()[column], 0, this.faceUpCards[column], 0, checkpoint.faceUp()[column].length);
            System.arraycopy(checkpoint.visibleRunStarts()[column], 0, this.visibleRunStarts[column], 0, checkpoint.visibleRunStarts()[column].length);
            System.arraycopy(checkpoint.visibleRunLengths()[column], 0, this.visibleRunLengths[column], 0, checkpoint.visibleRunLengths()[column].length);
            System.arraycopy(checkpoint.visibleRunFlags()[column], 0, this.visibleRunFlags[column], 0, checkpoint.visibleRunFlags()[column].length);
        }
        if (checkpoint.stock() != null) {
            Arrays.fill(this.stockCards, 0);
            System.arraycopy(checkpoint.stock(), 0, this.stockCards, 0, checkpoint.stock().length);
            this.stockOffset = 0;
        }
        System.arraycopy(checkpoint.columnHashes(), 0, this.columnHashes, 0, TABLEAU_COUNT);
        this.boardHash = checkpoint.boardHash();
        this.completedRuns = checkpoint.completedRuns();
        this.progressIndex = checkpoint.progressIndex();
    }

    int emptyColumnCount() {
        int empty = 0;
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            if (this.hiddenLengths[column] == 0 && this.faceUpLengths[column] == 0) {
                empty++;
            }
        }
        return empty;
    }

    int completedRuns() {
        return this.completedRuns;
    }

    int stockRemaining() {
        return this.stockCards.length - this.stockOffset;
    }

    int progressIndex() {
        return this.progressIndex;
    }

    boolean canDealRow() {
        if (stockRemaining() < TABLEAU_COUNT) {
            return false;
        }
        return emptyColumnCount() == 0;
    }

    int visibleLength(int column) {
        return this.faceUpLengths[column];
    }

    int hiddenLength(int column) {
        return this.hiddenLengths[column];
    }

    int hiddenTopCard(int column) {
        int hidden = this.hiddenLengths[column];
        return hidden == 0 ? 0 : this.hiddenCards[column][hidden - 1];
    }

    int visibleRunCount(int column) {
        return this.visibleRunCounts[column];
    }

    int visibleRunStart(int column, int runIndex) {
        return this.visibleRunStarts[column][runIndex];
    }

    int visibleRunLength(int column, int runIndex) {
        return this.visibleRunLengths[column][runIndex];
    }

    boolean visibleRunFlag(int column, int runIndex) {
        return this.visibleRunFlags[column][runIndex];
    }

    int topCard(int column) {
        int visible = this.faceUpLengths[column];
        return visible == 0 ? 0 : this.faceUpCards[column][visible - 1];
    }

    int cardAt(int column, int index) {
        if (index < 0 || index >= this.faceUpLengths[column]) {
            throw new IllegalArgumentException("Visible index out of range");
        }
        return this.faceUpCards[column][index];
    }

    boolean hasPendingReveal() {
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            if (this.pendingRevealCards[column] != 0) {
                return true;
            }
        }
        return false;
    }

    void resolvePendingReveals() {
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            if (this.pendingRevealCards[column] == 0 || this.faceUpLengths[column] == 0) {
                continue;
            }
            this.faceUpCards[column][this.faceUpLengths[column] - 1] = this.pendingRevealCards[column];
            this.pendingRevealCards[column] = 0;
            int topRun = topRunIndex(column);
            if (topRun >= 0) {
                this.visibleRunFlags[column][topRun] = false;
            }
            refreshColumnHash(column);
        }
    }

    void moveVisibleTail(int source, int destination, int moveCount, boolean preserveRun) {
        if (moveCount <= 0 || moveCount > this.faceUpLengths[source]) {
            throw new IllegalArgumentException("Invalid Spider tail move length");
        }
        int sourceTopRun = topRunIndex(source);
        if (sourceTopRun < 0 || moveCount > this.visibleRunLengths[source][sourceTopRun]) {
            throw new IllegalArgumentException("Spider move must come from the top visible run");
        }

        int sourceTopRunLength = this.visibleRunLengths[source][sourceTopRun];
        boolean sourceTopRunFlag = this.visibleRunFlags[source][sourceTopRun];
        int sourceStart = this.faceUpLengths[source] - moveCount;
        int destinationStart = this.faceUpLengths[destination];
        System.arraycopy(
            this.faceUpCards[source],
            sourceStart,
            this.faceUpCards[destination],
            destinationStart,
            moveCount
        );
        this.faceUpLengths[destination] += moveCount;
        this.faceUpLengths[source] -= moveCount;

        if (moveCount == sourceTopRunLength) {
            this.visibleRunCounts[source]--;
        } else {
            this.visibleRunLengths[source][sourceTopRun] -= moveCount;
        }

        if (destinationStart == 0 || preserveRun) {
            appendVisibleRun(destination, destinationStart, moveCount, preserveRun && moveCount == sourceTopRunLength && sourceTopRunFlag);
        } else {
            int destinationTopRun = topRunIndex(destination);
            this.visibleRunLengths[destination][destinationTopRun] += moveCount;
        }

        normalizeColumnAfterMove(source, true);
        normalizeColumnAfterMove(destination, true);
    }

    void dealRow() {
        if (!canDealRow()) {
            throw new IllegalStateException("Spider cannot deal with an empty tableau column or insufficient stock");
        }
        for (int column = 0; column < TABLEAU_COUNT; column++) {
            this.faceUpCards[column][this.faceUpLengths[column]++] = this.stockCards[this.stockOffset++];
            int topRun = topRunIndex(column);
            if (topRun >= 0
                && CardCodec.sameSuitDescending(this.faceUpCards[column][this.faceUpLengths[column] - 2], this.faceUpCards[column][this.faceUpLengths[column] - 1])) {
                this.visibleRunLengths[column][topRun]++;
            } else {
                appendVisibleRun(column, this.faceUpLengths[column] - 1, 1, false);
            }
            normalizeColumnAfterMove(column, true);
        }
        this.progressIndex++;
    }

    void advancePseudoDeal() {
        this.progressIndex++;
    }

    long stateKey() {
        return this.boardHash;
    }

    private void normalizeColumnAfterMove(int column, boolean exposeHiddenWhenEmpty) {
        boolean changed;
        do {
            changed = false;
            if (exposeHiddenWhenEmpty && this.faceUpLengths[column] == 0 && this.hiddenLengths[column] > 0) {
                exposeHiddenCard(column);
                changed = true;
            }
            if (hasCompletedRun(column)) {
                this.faceUpLengths[column] -= COMPLETE_RUN_LENGTH;
                this.visibleRunCounts[column]--;
                this.completedRuns++;
                if (exposeHiddenWhenEmpty && this.faceUpLengths[column] == 0 && this.hiddenLengths[column] > 0) {
                    exposeHiddenCard(column);
                }
                changed = true;
            }
        } while (changed);
        refreshColumnHash(column);
    }

    private void exposeHiddenCard(int column) {
        int revealed = this.hiddenCards[column][--this.hiddenLengths[column]];
        this.pendingRevealCards[column] = revealed;
        this.faceUpCards[column][0] = 0;
        this.faceUpLengths[column] = 1;
        this.visibleRunCounts[column] = 1;
        this.visibleRunStarts[column][0] = 0;
        this.visibleRunLengths[column][0] = 1;
        this.visibleRunFlags[column][0] = true;
    }

    private boolean hasCompletedRun(int column) {
        int topRun = topRunIndex(column);
        if (topRun < 0 || this.visibleRunLengths[column][topRun] != COMPLETE_RUN_LENGTH) {
            return false;
        }
        int start = this.visibleRunStarts[column][topRun];
        int visible = this.faceUpLengths[column];
        int first = this.faceUpCards[column][start];
        int last = this.faceUpCards[column][visible - 1];
        if (CardCodec.rank(first) != 13 || CardCodec.rank(last) != 1) {
            return false;
        }
        for (int index = start; index < visible - 1; index++) {
            if (!CardCodec.sameSuitDescending(this.faceUpCards[column][index], this.faceUpCards[column][index + 1])) {
                return false;
            }
        }
        return true;
    }

    private long computeColumnHash(int column) {
        int hashPosition = 0;
        long hash = 0L;
        boolean hasCards = false;

        for (int index = 0; index < this.hiddenLengths[column]; index++) {
            hash += hashCard(this.hiddenCards[column][index], hash, hashPosition++, true);
            hasCards = true;
        }
        for (int runIndex = 0; runIndex < this.visibleRunCounts[column]; runIndex++) {
            boolean flagged = this.visibleRunFlags[column][runIndex];
            int start = this.visibleRunStarts[column][runIndex];
            int end = start + this.visibleRunLengths[column][runIndex];
            for (int index = start; index < end; index++) {
                hash += hashCard(this.faceUpCards[column][index], hash, hashPosition++, flagged);
                hasCards = true;
            }
        }

        return hasCards ? hash : HASH_EMPTY_STACK;
    }

    private void refreshColumnHash(int column) {
        this.boardHash -= this.columnHashes[column];
        this.columnHashes[column] = computeColumnHash(column);
        this.boardHash += this.columnHashes[column];
    }

    private void rebuildVisibleRuns(int column) {
        this.visibleRunCounts[column] = 0;
        for (int index = 0; index < this.faceUpLengths[column]; index++) {
            int runCount = this.visibleRunCounts[column];
            if (runCount > 0) {
                int previousRun = runCount - 1;
                int previousTopIndex = this.visibleRunStarts[column][previousRun] + this.visibleRunLengths[column][previousRun] - 1;
                if (!this.visibleRunFlags[column][previousRun]
                    && CardCodec.sameSuitDescending(this.faceUpCards[column][previousTopIndex], this.faceUpCards[column][index])) {
                    this.visibleRunLengths[column][previousRun]++;
                    continue;
                }
            }
            appendVisibleRun(column, index, 1, false);
        }
    }

    private int topRunIndex(int column) {
        return this.visibleRunCounts[column] - 1;
    }

    private void appendVisibleRun(int column, int start, int length, boolean flagged) {
        int runIndex = this.visibleRunCounts[column]++;
        this.visibleRunStarts[column][runIndex] = start;
        this.visibleRunLengths[column][runIndex] = length;
        this.visibleRunFlags[column][runIndex] = flagged;
    }

    private static long hashCard(int card, long currentHash, int position, boolean flagged) {
        int value = card == 0 ? HASH_UNKNOWN_EXPOSED : HASH_CARD_PRIMES[card];
        long next = (long) value * (HASH_STACK_RANDOMS[position] + (currentHash & Integer.MAX_VALUE));
        if (flagged) {
            next <<= 1;
        }
        return next;
    }

    private static boolean[] sievePrimes(int limit) {
        boolean[] primes = new boolean[limit + 1];
        Arrays.fill(primes, true);
        if (limit >= 0) {
            primes[0] = false;
        }
        if (limit >= 1) {
            primes[1] = false;
        }
        for (int candidate = 2; candidate * candidate <= limit; candidate++) {
            if (!primes[candidate]) {
                continue;
            }
            for (int composite = candidate << 1; composite <= limit; composite += candidate) {
                primes[composite] = false;
            }
        }
        return primes;
    }

    record StateCheckpoint(
        int[] touchedColumns,
        int[][] hidden,
        int[][] faceUp,
        int[][] visibleRunStarts,
        int[][] visibleRunLengths,
        boolean[][] visibleRunFlags,
        int[] pendingRevealCards,
        int[] stock,
        long[] columnHashes,
        long boardHash,
        int completedRuns,
        int progressIndex
    ) {
    }
}
