package age.of.civilizations2.jakowski.lukasz;

/** Split ordinary organization recovery between live hours and native settlement. */
public final class HourlyRecovery399s57 {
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
                if (d == null || d.men <= 0 || d.moving) continue;
                double cap = d.cap();
                if (d.stability >= cap || Land397l.pending(d)) continue;

                double supply = Math.max(0.0, Math.min(1.0,
                        1.0 - Logistics399s36.gap(d.province, civId) / 100.0));
                double hourly = Hoi4CombatMath400.hourlyOrgRecovery(cap, d.stability, supply,
                        Recovery43.threatened(civId, d.province), false, false);
                double gain = Math.max(supply > 0.0 ? 0.10 : 0.0, hourly);
                d.stability = Math.min(cap, d.stability + gain);
            }
        }
        lastProcessedHour = elapsedHours;
        Clock399s43.markRecoveryHour(turn);
    }

    private static double gain(DivisionModel$Division d, DivisionModel$Resources resources, int hours) {
        if (d.supplyShortage > 0 || !resources.supplied(d.province)) return 0.0;
        int country = resources instanceof DivisionRuntime$World ? ((DivisionRuntime$World) resources).c : 0;
        double supply = country > 0 ? 1.0 - Logistics399s36.gap(d.province, country) / 100.0 : 1.0;
        double cap = d.cap();
        double hourly = Hoi4CombatMath400.hourlyOrgRecovery(cap, d.stability, supply,
                Recovery43.threatened(country, d.province), d.moving, Land397l.pending(d));
        // Movement costs are settled separately. Only credit available headroom.
        return Math.max(0.0, Math.min(cap - d.stability, hourly * hours));
    }

    // Keep the legacy rate argument for the native hook. The core owns the hourly base.
    public static double dailyGain(DivisionModel$Division d, DivisionModel$Resources resources, double rate) {
        if (resources == null) return 0.0;
        if (closingTurn == NONE || CFG.game != sessionGame) {
            return gain(d, resources, 24);
        }
        int left = closingHoursLeft;
        if (left <= 0) return 0.0;
        return gain(d, resources, left);
    }
}
