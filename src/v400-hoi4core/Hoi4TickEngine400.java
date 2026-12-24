package age.of.civilizations2.jakowski.lukasz;

/** Single-threaded game clock and current-turn hour ledger. */
public final class Hoi4TickEngine400 {
    private static final long UNITS_PER_HOUR = 1_000_000_000L;
    private static int sessionGen = 1;
    private static long carryNanos = 0L;
    private static int lastTurnId = -1;
    private static int hourMask = 0;

    private Hoi4TickEngine400() {}

    public static int sessionGeneration() {
        return sessionGen;
    }

    public static void resetSession() {
        sessionGen++;
        carryNanos = 0L;
        hourMask = 0;
        lastTurnId = 0;
    }

    public static int advanceHours(long deltaNanos, int speed, boolean paused) {
        if (paused || deltaNanos <= 0L) {
            return 0;
        }
        // Match Hoi4Defines400.SPEED_HOURS_PER_SEC for levels 1 through 5.
        int rate;
        switch (speed) {
            case 1: rate = 1; break;
            case 2: rate = 2; break;
            case 3: rate = 4; break;
            case 4: rate = 8; break;
            case 5: rate = 20; break;
            default: return 0;
        }
        // Scale before accumulating so fractions survive speed and turn changes.
        carryNanos += Math.min(deltaNanos, 100_000_000L) * rate;
        int hours = (int) Math.min(4L, carryNanos / UNITS_PER_HOUR);
        carryNanos -= hours * UNITS_PER_HOUR;
        return hours;
    }

    public static boolean claimHour(int turnId, int hour) {
        if (hour < 0 || hour >= 24) {
            return false;
        }
        if (turnId < lastTurnId) return false;
        if (turnId > lastTurnId) {
            lastTurnId = turnId;
            hourMask = 0;
        }
        int bit = 1 << hour;
        if ((hourMask & bit) != 0) {
            return false;
        }
        hourMask |= bit;
        return true;
    }

    public static boolean isHourClaimed(int turnId, int hour) {
        return turnId == lastTurnId && hour >= 0 && hour < 24
                && (hourMask & (1 << hour)) != 0;
    }

    public static int claimedHourCount(int turnId) {
        return turnId == lastTurnId ? Integer.bitCount(hourMask) : 0;
    }

    public static boolean withinFrameBudget(long startNanos) {
        return System.nanoTime() - startNanos < 4_000_000L;
    }
}
