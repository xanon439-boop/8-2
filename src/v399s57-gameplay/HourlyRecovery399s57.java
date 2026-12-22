package age.of.civilizations2.jakowski.lukasz;

import java.util.IdentityHashMap;

/** Split ordinary organization recovery between live hours and native settlement. */
public final class HourlyRecovery399s57 {
    private static boolean finite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private HourlyRecovery399s57() {}

    private static final int NONE = Integer.MIN_VALUE;
    private static Object sessionGame;
    private static int sessionGeneration = NONE;
    private static int sessionTurn = NONE;
    private static int lastRecoveredHour;
    private static boolean zeroBased;
    private static int closingTurn = NONE;
    private static int closingHoursLeft = 24;
    // Native settlement calls dailyGain separately for each division.
    private static int lastConsumedTurn = NONE;
    private static final IdentityHashMap<DivisionModel$Division, Boolean> consumed =
            new IdentityHashMap<DivisionModel$Division, Boolean>();

    public static void reset() {
        resetSession();
    }

    public static void resetSession() {
        sessionGame = null;
        sessionGeneration = NONE;
        sessionTurn = NONE;
        lastRecoveredHour = 0;
        lastConsumedTurn = NONE;
        consumed.clear();
        zeroBased = false;
        closingTurn = NONE;
        closingHoursLeft = 24;
    }

    static void ensureSession() {
        int generation = Clock399s43.sessionGeneration();
        Object game = CFG.game;
        if (sessionGame == game && sessionGeneration == generation) return;
        resetSession();
        sessionGame = game;
        sessionGeneration = generation;
    }

    public static void freezeClosingTurn(int turn) {
        ensureSession();
        if (closingTurn == turn) return;
        closingTurn = turn;
        closingHoursLeft = Math.max(0, Math.min(24, Clock399s43.remainingRecoveryHours(turn)));
    }

    public static void onHour(int turn, int elapsedHours) {
        ensureSession();
        if (CFG.game == null || !DivisionRuntime.running()) return;
        if (elapsedHours < 0 || elapsedHours > 24) return;
        if (turn == closingTurn) return;
        if (turn != sessionTurn) {
            sessionTurn = turn;
            lastRecoveredHour = 0;
            // Clock399s43 sends 1..24. A turn starting at 0 ends at 23.
            zeroBased = elapsedHours == 0;
        }
        int hour = zeroBased ? elapsedHours + 1 : elapsedHours;
        if (hour <= lastRecoveredHour || hour > 24) return;
        int delta = hour - lastRecoveredHour;
        // Only the current hour is known to be eligible. Consume all skipped hours below.

        for (int civId = 1, n = CFG.game.getCivsSize(); civId < n; civId++) {
            DivisionModel$State st = DivisionRuntime.state(civId);
            if (st == null || st.divisions == null || st.divisions.isEmpty()) continue;
            for (int i = 0, count = st.divisions.size(); i < count; i++) {
                DivisionModel$Division d = (DivisionModel$Division) st.divisions.get(i);
                double gain = hourlyGainFor(d, null, 1.0, civId);
                if (gain > 0.0) d.stability = Math.min(d.cap(), d.stability + gain);
            }
        }
        lastRecoveredHour = hour;
        for (int i = 0; i < delta; i++) Clock399s43.markRecoveryHour(turn);
    }

    private static double hourlyGainFor(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        int country = resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).c : 0;
        return hourlyGainFor(d, resources, rate, country);
    }

    // Live ticks already know the country, so no World allocation is needed.
    private static double hourlyGainFor(DivisionModel$Division d, DivisionModel$Resources resources,
                                        double rate, int country) {
        if (d == null || d.men <= 0 || d.moving
                || !finite(rate) || rate <= 0.0) return 0.0;
        double cap = d.cap();
        if (!finite(cap) || cap <= 0.0 || !finite(d.stability)
                || d.stability >= cap || Land397l.pending(d)) return 0.0;
        if (country <= 0 && (resources == null || !resources.supplied(d.province))) return 0.0;
        int netGap = country > 0 ? Logistics399s36.gap(d.province, country) : 0;
        int gap = Logistics399s36.upkeepGap(d, netGap);
        if (gap >= 100) return 0.0;
        double supply = 1.0 - gap / 100.0;
        double hourly = Hoi4CombatMath400.hourlyOrgRecovery(cap, d.stability, 1.0,
                Recovery43.threatened(country, d.province), false, false);
        if (!finite(hourly)) return 0.0;
        return Math.min(cap - d.stability, Math.max(0.10, hourly) * supply * rate);
    }

    public static double dailyGain(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        ensureSession();
        if (resources == null || d == null) return 0.0;
        int turn = Game_Calendar.TURN_ID;
        // TURN_ID may advance before the native settlement hook finishes.
        boolean frozen = closingTurn != NONE && (turn == closingTurn || turn == closingTurn + 1);
        if (closingTurn != NONE && !frozen && sessionTurn != turn) return 0.0;
        int settlementTurn = frozen ? closingTurn : turn;
        int hoursLeft = frozen ? closingHoursLeft
                : turn == sessionTurn ? 24 - lastRecoveredHour : 24;
        if (lastConsumedTurn != settlementTurn) {
            consumed.clear();
            lastConsumedTurn = settlementTurn;
        }
        if (hoursLeft <= 0 || consumed.containsKey(d)) return 0.0;
        double hourly = hourlyGainFor(d, resources, rate);
        if (hourly <= 0.0) return 0.0;
        // Only the headroom changes during catch-up. Apply the cap after each addition.
        double cap = d.cap();
        double cur = d.stability;
        for (int i = 0; i < hoursLeft && cur < cap; i++) {
            cur = Math.min(cap, cur + hourly);
        }
        consumed.put(d, Boolean.TRUE);
        return cur - d.stability;
    }
}
