package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;

/** Main-thread phase ledger. Native march and combat hooks consume the phases. */
public final class HourlyWarfare399s60 {
    private HourlyWarfare399s60() {}

    private static final int HOURS = 24;
    private static int lastSessionGen = -1;
    private static int lastTurnId = -1;
    private static int lastHour = -1;
    private static int actualCombatHours = 0;
    private static boolean inHourlyCombatTick = false;
    private static boolean marchActuallyExecuted = false;
    private static int hourMask;

    // Zero means unused. Store each signed key as an unsigned long plus one.
    private static long[] keys = new long[4096];
    private static double[] fractions = new double[keys.length];
    private static int size;

    public static void resetSession() {
        lastSessionGen = -1;
        beginTurn(-1);
        Arrays.fill(keys, 0L);
        Arrays.fill(fractions, 0.0);
        size = 0;
    }

    private static void beginTurn(int turnId) {
        lastTurnId = turnId;
        lastHour = -1;
        hourMask = actualCombatHours = 0;
        inHourlyCombatTick = false;
        marchActuallyExecuted = false;
    }

    private static void ensureSession() {
        int generation = Clock399s43.sessionGeneration();
        if (generation != lastSessionGen) {
            resetSession();
            lastSessionGen = generation;
        }
    }

    /** Clock callbacks are elapsed hours 1 through 24, including the closing tick. */
    public static void onHourTick(int turnId, int hour) {
        if (turnId < 0 || hour < 1 || hour > HOURS) return;
        try {
            ensureSession();
            if (turnId < lastTurnId) return;
            if (turnId != lastTurnId) beginTurn(turnId);
            int bit = 1 << (hour - 1);
            if (hour == lastHour || (hourMask & bit) != 0) return;
            hourMask |= bit;
            lastHour = hour;
            // Clock callbacks alone do not execute march or combat.
        } catch (RuntimeException | LinkageError failure) {
            resetSession();
        }
    }

    /** Only complete days of executed combat replace native settlement days. */
    public static int remainingCombatDays(int turnId) {
        ensureSession();
        return turnId == lastTurnId ? Math.max(0, 3 - actualCombatHours / HOURS) : 3;
    }

    public static double scaleCombatHit(double dailyScale) {
        ensureSession();
        return inHourlyCombatTick ? dailyScale / 24.0 : dailyScale;
    }

    public static boolean shouldSkipMidnightMarch(int turnId) {
        ensureSession();
        return turnId == lastTurnId && marchActuallyExecuted;
    }

    private static int slot(long id, long[] table) {
        int mask = table.length - 1;
        int hash = (int) id * 0x9e3779b9;
        int index = (hash ^ (hash >>> 16)) & mask;
        while (table[index] != 0L && table[index] != id) index = (index + 1) & mask;
        return index;
    }

    private static void grow() {
        long[] nextKeys = new long[keys.length * 2];
        double[] nextFractions = new double[nextKeys.length];
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] == 0L) continue;
            int index = slot(keys[i], nextKeys);
            nextKeys[index] = keys[i];
            nextFractions[index] = fractions[i];
        }
        keys = nextKeys;
        fractions = nextFractions;
    }

    public static int accumulateCasualty(int key, double exactLoss) {
        ensureSession();
        if (!(exactLoss > 0.0) || Double.isInfinite(exactLoss)) return 0;
        if (exactLoss >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        long id = (key & 0xffffffffL) + 1L;
        int index = slot(id, keys);
        if (keys[index] == 0L) {
            if (exactLoss == (int) exactLoss) return (int) exactLoss;
            if (size >= keys.length / 2) {
                grow();
                index = slot(id, keys);
            }
            keys[index] = id;
            size++;
        }
        int whole = (int) exactLoss;
        double fraction = fractions[index] + (exactLoss - whole);
        if (fraction >= 1.0) {
            whole++;
            fraction -= 1.0;
        }
        // Absorb division and addition roundoff at a 24-step integer boundary.
        if (1.0 - fraction <= HOURS * Math.ulp(Math.max(1.0, exactLoss))) {
            whole++;
            fraction = 0.0;
        }
        fractions[index] = fraction;
        return whole;
    }
}
