package age.of.civilizations2.jakowski.lukasz;

/** Split ordinary organization recovery between live hours and native settlement. */
public final class HourlyRecovery399s57 {
    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private HourlyRecovery399s57() {}

    private static final int NONE = Integer.MIN_VALUE;
    private static Object sessionGame;
    private static int sessionTurn = NONE;
    private static int lastProcessedHour = -1;
    private static boolean zeroBased;
    private static int closingTurn = NONE;
    private static int closingHoursLeft = 24;

    public static void reset() {
        resetSession();
    }

    public static void resetSession() {
        sessionGame = null;
        sessionTurn = NONE;
        lastProcessedHour = -1;
        zeroBased = false;
        closingTurn = NONE;
        closingHoursLeft = 24;
    }

    public static void freezeClosingTurn(int turn) {
        if (sessionGame != CFG.game) resetSession();
        if (closingTurn == turn) return;
        sessionGame = CFG.game;
        closingTurn = turn;
        closingHoursLeft = Math.max(0, Math.min(24, Clock399s43.remainingRecoveryHours(turn)));
    }

    public static void onHour(int turn, int elapsedHours) {
        if (CFG.game == null || !DivisionRuntime.running()) return;
        if (elapsedHours < 0 || elapsedHours > 24) return;
        if (CFG.game != sessionGame) resetSession();
        if (turn == closingTurn) return;
        if (turn != sessionTurn) {
            sessionGame = CFG.game;
            sessionTurn = turn;
            lastProcessedHour = -1;
            // Clock399s43 sends 1..24. A turn starting at 0 ends at 23.
            zeroBased = elapsedHours == 0;
        }
        if (elapsedHours <= lastProcessedHour || (zeroBased && elapsedHours == 24)) return;

        for (int civId = 1, n = CFG.game.getCivsSize(); civId < n; civId++) {
            DivisionModel$State st = DivisionRuntime.state(civId);
            if (st == null || st.divisions == null || st.divisions.isEmpty()) continue;
            for (int i = 0, count = st.divisions.size(); i < count; i++) {
                DivisionModel$Division d = (DivisionModel$Division) st.divisions.get(i);
                double gain = hourlyGainFor(d, null, 1.0, civId);
                if (gain > 0.0) d.stability = Math.min(d.cap(), d.stability + gain);
            }
        }
        lastProcessedHour = elapsedHours;
        Clock399s43.markRecoveryHour(turn);
    }

    private static double hourlyGainFor(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        int country = resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).c : 0;
        return hourlyGainFor(d, resources, rate, country);
    }

    // Live ticks already know the country, so no World allocation is needed.
    private static double hourlyGainFor(DivisionModel$Division d, DivisionModel$Resources resources,
                                        double rate, int country) {
        if (d == null || d.men <= 0 || d.moving || d.supplyShortage > 0 || !isFinite(rate)) return 0.0;
        double cap = d.cap();
        if (!isFinite(cap) || cap <= 0.0 || !isFinite(d.stability)
                || d.stability >= cap || Land397l.pending(d)) return 0.0;
        if (country <= 0 && (resources == null || !resources.supplied(d.province))) return 0.0;
        double supply = country > 0 ? 1.0 - Logistics399s36.gap(d.province, country) / 100.0 : 1.0;
        if (!isFinite(supply)) return 0.0;
        supply = Math.max(0.0, Math.min(1.0, supply));
        if (supply == 0.0) return 0.0;
        double hourly = Hoi4CombatMath400.hourlyOrgRecovery(cap, d.stability, supply,
                Recovery43.threatened(country, d.province), false, false);
        if (!isFinite(hourly)) return 0.0;
        return Math.min(cap - d.stability, Math.max(0.10, hourly));
    }

    // Keep the legacy rate argument for the native hook. The core owns the hourly base.
    public static double dailyGain(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        if (resources == null || d == null) return 0.0;
        int hoursLeft = closingTurn == NONE || CFG.game != sessionGame ? 24 : closingHoursLeft;
        if (hoursLeft <= 0) return 0.0;
        double hourly = hourlyGainFor(d, resources, rate);
        if (hourly <= 0.0) return 0.0;
        // Only the headroom changes during catch-up. Apply the cap after each addition.
        double cap = d.cap();
        double cur = d.stability;
        for (int i = 0; i < hoursLeft && cur < cap; i++) {
            cur = Math.min(cap, cur + hourly);
        }
        return cur - d.stability;
    }
}
