package age.of.civilizations2.jakowski.lukasz;

/** Single game-thread entry point for complete simulation hours. */
public final class Hoi4Engine500 {
    private static int lastSessionGen = Hoi4TickEngine400.sessionGeneration();
    private static int lastTurnId = -1;
    private static int lastHour = -1;
    private static int hourMask;
    private static long totalHoursProcessed;
    private static boolean processing;

    private Hoi4Engine500() {}

    public static void resetSession() {
        Hoi4TickEngine400.resetSession();
        resetCursors(Hoi4TickEngine400.sessionGeneration());
    }

    private static void resetCursors(int generation) {
        Hoi4CombatTick500.resetSession();
        try {
            Hoi4State539.resetSession();
        } catch (Throwable ignored) {}
        try {
            Hoi4Waypoint539.resetSession();
        } catch (Throwable ignored) {}
        lastSessionGen = generation;
        lastTurnId = -1;
        lastHour = -1;
        hourMask = 0;
        totalHoursProcessed = 0L;
    }

    public static boolean isCivDueThisHour(int civId, int hour) {
        return civId >= 0 && hour >= 0 && hour < 24 && civId % 24 == hour;
    }

    /** frameBudgetNanos is reserved for callers. Each hour runs to completion. */
    public static void onHour(int turnId, int hour, int frameBudgetNanos) {
        if (processing || hour < 0 || hour >= 24) return;
        int generation = Hoi4TickEngine400.sessionGeneration();
        if (generation != lastSessionGen) resetCursors(generation);
        if (hourMask != 0 && turnId < lastTurnId) return;
        int mask = turnId == lastTurnId ? hourMask : 0;
        int bit = 1 << hour;
        if ((mask & bit) != 0) return;

        processing = true;
        try {
            HourlyWarfare399s60.onHourTick(turnId, hour);
            if (generation != Hoi4TickEngine400.sessionGeneration()) return;
            Hoi4CombatTick500.onHour(turnId, hour);
            try {
                Hoi4State539.syncIncrementalFromGame(CFG.game);
            } catch (Throwable ignored) {}
            try {
                Hoi4Waypoint539.advanceHourly();
            } catch (Throwable ignored) {}

            lastTurnId = turnId;
            lastHour = hour;
            hourMask = mask | bit;
            totalHoursProcessed++;
        } finally {
            processing = false;
        }
    }
}
