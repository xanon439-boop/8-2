package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/** Time within a three-day land sweep. No extra orders, serialized fields or movement points. */
final class Rally399s32 {
    private Rally399s32() {}

    static final class Leg {
        final int country, from, to;
        final double arrival;
        Leg(int c, int start, int end, double hour) {
            country = c;
            from = start;
            to = end;
            arrival = hour;
        }
    }

    // Battle resolution is serialized. Keep neither the game nor divisions alive
    // if an interrupted sweep is abandoned. Never reuse a leg on another map.
    private static WeakReference<Object> session = new WeakReference<Object>(null);
    private static int turn;
    private static final Map<DivisionModel$Division, Leg> legs = new WeakHashMap<>();

    private static void checkTurn() {
        if (turn != Game_Calendar.TURN_ID || session.get() != CFG.game) {
            legs.clear();
            turn = Game_Calendar.TURN_ID;
            session = new WeakReference<Object>(CFG.game);
        }
    }

    // An infantry march across one large map cell takes about two days.
    // A mixed column moves at the speed of its slowest line battalion.
    static double hours(DivisionModel$Division d, int to) {
        double speed = 4.0;
        DivisionModel$Template t = d.template;
        if (!ArmyStats399s26.legacy(t)) {
            speed = 12.0;
            for (int id : t.line) {
                if (id == 0 || id == 2) { speed = 4.0; break; }
                if (id == 1) speed = Math.min(speed, 6.4);
                if (id == 4) speed = Math.min(speed, 8.0);
            }
            if (speed > 4.0) speed = 4.0 + (speed - 4.0) * Math.max(0.0, Math.min(1.0, d.equipped()));
        }
        double terrain = 1.0;
        Province p = FrontlineRules.province(to);
        if (p != null && CFG.terrainTypesManager != null) {
            try {
                float m = CFG.terrainTypesManager.getMovementCost(p.getTerrainTypeID());
                if (!Float.isNaN(m) && !Float.isInfinite(m)) terrain = Math.max(0.5, 1.0 + m);
            } catch (IndexOutOfBoundsException missingTerrain) {
                // A custom map can omit the movement table.
            }
        }
        return 192.0 * terrain / speed;
    }

    // Midpoint of the final combat day. Empty ground needs no combat day.
    static double battleHours(int days) {
        return days <= 0 ? 0.0 : Math.min(3, days) * 24.0 - 12.0;
    }

    static synchronized Leg at(DivisionModel$Division d, int c, int cell) {
        checkTurn();
        Leg l = legs.get(d);
        return l != null && l.country == c && l.to == cell && d.province == cell
                && d.retreatTurn == turn ? l : null;
    }

    static synchronized void record(DivisionCombat$Force f, int from, int to, double start) {
        checkTurn();
        DivisionModel$Division d = f.d;
        if (d.province != to || d.retreatTurn != turn || Land397l.pending(d)) return;
        Leg prior = legs.get(d);
        if (prior != null && prior.country == f.c && prior.to == from) {
            start = Math.max(start, prior.arrival);
        }
        legs.put(d, new Leg(f.c, from, to, start + hours(d, to) / 1.25));
    }

    private static double gain(DivisionModel$Division d, double supply, double cap,
                               double hours, int country) {
        if (hours <= 0.0 || supply <= 0.0) return 0.0;
        boolean threatened = d.stability < cap * 0.25
                && Recovery43.threatened(country, d.province);
        double rate = 5.0 * supply * Recovery43.distanceFactor(country, d.province);
        return Recovery43.gain(rate, d.stability, cap, threatened, false, hours);
    }

    static double rate(DivisionModel$Division d, double supply) {
        return rate(d, supply, 24.0);
    }

    static double rate(DivisionModel$Division d, double supply, double hours) {
        if (d.moving || Land397l.pending(d)) return 0.0;
        return gain(d, supply, d.cap(), hours, 0);
    }

    // An orderly retreat sets a floor once, including late arrivals. Early
    // arrivals can earn more from the remaining time, never both gains.
    static double credit(DivisionModel$Division d, double supply, double arrival) {
        return credit(d, supply, arrival, 24.0);
    }

    static double credit(DivisionModel$Division d, double supply, double arrival, double hours) {
        return credit(d, supply, arrival, hours, 0);
    }

    private static double credit(DivisionModel$Division d, double supply, double arrival,
                                 double hours, int country) {
        if (hours <= 0.0 || d.moving || Land397l.pending(d)) return 0.0;
        double cap = d.cap();
        double floor = cap * 0.08 * supply - d.stability;
        double timed = gain(d, supply, cap, Math.max(0.0, hours - arrival), country);
        double earned = Math.min(timed, Math.max(0.0, d.rallyBudget));
        double room = Math.min(50.0, cap) - d.stability;
        return Math.max(0.0, Math.min(room, Math.max(earned, floor)));
    }

    private static void rest(DivisionModel$Division d, Leg leg) {
        if (d.retreatTurn != turn || d.province != leg.to
                || d.men <= 0 || d.moving || Land397l.pending(d)) return;
        DivisionRuntime$World w = new DivisionRuntime$World(leg.country);
        if (!w.safe(leg.to)) return;
        double supply = w.supplied(leg.to) ? (w.connected(leg.to) ? 1.0 : 0.6) : 0.0;
        if (supply == 0 && DivisionLogistics.carried(d) + 1e-7 >= Math.max(0.01, DivisionBalance.upkeep(d))) {
            supply = 0.35;
        }
        double credit = credit(d, supply, leg.arrival, 24.0, leg.country);
        if (credit > 0.0) {
            d.stability += credit;
            d.rallyBudget = Math.max(0.0, d.rallyBudget - credit);
        }
    }

    // Pay only after all destinations have resolved. A second attack can
    // intercept an unfinished leg, and never fights the same day's rest credit.
    static synchronized void finish() {
        checkTurn();
        if (legs.isEmpty() || TurnRecovery.deferredCombat()) return;
        for (Map.Entry<DivisionModel$Division, Leg> e : legs.entrySet()) {
            DivisionModel$Division d = e.getKey();
            if (d != null) rest(d, e.getValue());
        }
        legs.clear();
    }
}
