package age.of.civilizations2.jakowski.lukasz;

/** Single game-thread entry point for complete simulation hours. */
public final class Hoi4Engine500 {
    private static int lastSessionGen = Hoi4TickEngine400.sessionGeneration();
    private static int lastTurnId = -1;
    private static int lastHour = -1;
    private static long totalHoursProcessed;
    private static int hourMask;
    private static boolean processing;

    private Hoi4Engine500() {}

    public static void resetSession() {
        Hoi4TickEngine400.resetSession();
        resetCursors(Hoi4TickEngine400.sessionGeneration());
    }

    private static void resetCursors(int generation) {
        Hoi4CombatTick500.resetSession();
        lastSessionGen = generation;
        lastTurnId = -1;
        lastHour = -1;
        totalHoursProcessed = 0L;
        hourMask = 0;
    }

    public static boolean isCivDueThisHour(int civId, int hour) {
        return civId >= 0 && hour >= 0 && hour < 24 && civId % 24 == hour;
    }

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
            // The s57 scheduler exposes no recovery onHourTick hook.
            HourlyWarfare399s60.onHourTick(turnId, hour);
            if (generation != Hoi4TickEngine400.sessionGeneration()) return;
            Hoi4CombatTick500.onHour(turnId, hour);

            lastTurnId = turnId;
            lastHour = hour;
            totalHoursProcessed++;
            hourMask = mask | bit;
        } finally {
            processing = false;
        }
    }
}
