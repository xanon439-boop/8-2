package age.of.civilizations2.jakowski.lukasz;

/** Split ordinary organization recovery between live hours and native settlement. */
public final class HourlyRecovery399s57 {
    private HourlyRecovery399s57() {}

    private static final int NONE = Integer.MIN_VALUE;
    private static Object sessionGame;
    private static int sessionTurn = NONE;
    private static int lastProcessedHour = 0;
    private static int closingTurn = NONE;
    private static int closingHoursLeft = 24;

    public static void reset() {
        sessionGame = null;
        sessionTurn = NONE;
        lastProcessedHour = 0;
        closingTurn = NONE;
        closingHoursLeft = 24;
    }

    public static void freezeClosingTurn(int turn) {
        closingTurn = turn;
        closingHoursLeft = Math.max(0, Math.min(24, Clock399s43.remainingRecoveryHours(turn)));
    }

    public static void onHour(int turn, int elapsedHours) {
        if (!RTS.isEnabled() || CFG.game == null || CFG.gameAction == null || !DivisionRuntime.running()) return;
        if (CFG.gameAction.getActiveTurnState() != Game_Action$TurnStates.INPUT_ORDERS) return;
        if (CFG.game != sessionGame || turn != sessionTurn) {
            sessionGame = CFG.game;
            sessionTurn = turn;
            lastProcessedHour = 0;
            closingTurn = NONE;
            closingHoursLeft = 24;
        }
        if (elapsedHours <= lastProcessedHour || elapsedHours < 1 || elapsedHours > 24) return;

        long previous = (long) turn - 1L;
        for (int civId = 1, n = CFG.game.getCivsSize(); civId < n; civId++) {
            if (!DivisionRuntime.active(civId)) continue;
            DivisionModel$State st = DivisionRuntime.state(civId);
            if (st == null || st.divisions == null || st.divisions.isEmpty()) continue;
            DivisionRuntime$World world = null;
            for (int i = 0, count = st.divisions.size(); i < count; i++) {
                DivisionModel$Division d = (DivisionModel$Division) st.divisions.get(i);
                if (d == null || d.refillTurn >= turn || d.template == null || d.men <= 0 || d.moving
                        || d.lastCombat >= previous || d.lastAdvanceTurn >= previous
                        || !(d.stability < d.cap() - 1e-6)) continue;
                if (world == null) world = new DivisionRuntime$World(civId);
                if (!world.safe(d.province) || !world.supplied(d.province)
                        || Recovery399s25.skipNormal(d, world)) continue;

                // Rally recovery mutates retreat state and belongs to native settlement.
                double gain = gain(d, world, 1);
                if (d.refillTurn < turn && gain > 0.0) d.stability = Math.min(d.cap(), d.stability + gain);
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
        if (!RTS.isEnabled() || closingTurn == NONE || CFG.game != sessionGame) {
            return gain(d, resources, 24);
        }
        int left = closingHoursLeft;
        if (left <= 0) return 0.0;
        return gain(d, resources, left);
    }
}
