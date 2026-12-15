package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;
import java.util.WeakHashMap;

/** Let a lone division consolidate for the issue phase of its capture turn. */
final class Pace399s20 {
    private Pace399s20() {}

    // Rail398t writes the same turn as a capture without resetting advanceStreak.
    // The route can end or break after any step. Remember only the latest stop
    // of each actual instance, never a reusable country or division ID.
    private static final WeakHashMap<DivisionModel$Division, Integer> stops = new WeakHashMap<>();
    private static WeakReference<Object> railGame = new WeakReference<Object>(null);
    private static int railTurn;

    static synchronized void railStep(DivisionModel$Division d) {
        if (railTurn != Game_Calendar.TURN_ID || railGame.get() != CFG.game) {
            stops.clear();
            railTurn = Game_Calendar.TURN_ID;
            railGame = new WeakReference<Object>(CFG.game);
        }
        stops.put(d, d.province);
    }

    private static synchronized boolean railArrival(DivisionModel$Division d) {
        if (railTurn != Game_Calendar.TURN_ID || railGame.get() != CFG.game) return false;
        Integer stop = stops.get(d);
        return stop != null && stop == d.province;
    }

    // Called after PlanOrders.forIssue. Never split a batch or restore filtered IDs.
    static List<Long> filter(int civ, int from, int target, List<Long> ids) {
        return allow(civ, from, target, ids) ? ids : Collections.<Long>emptyList();
    }

    static boolean allow(int civ, int from, int target, List<Long> ids) {
        if (ids == null || ids.isEmpty() || !DivisionRuntime.active(civ)) return true;
        DivisionModel$State state = DivisionRuntime.state(civ);
        DivisionModel$Division lone = null;
        for (Long id : ids) {
            if (id == null) continue;
            DivisionModel$Division d = DivisionModel.find(state, id);
            if (!stationary(d, from)) continue;
            if (!justAdvanced(d) || (lone != null && d.id != lone.id)) return true;
            lone = d;
        }
        return lone == null || supported(civ, target, lone, state);
    }

    // AiAssault288 still has a Division at scoring time. Test only candidates
    // that beat the best accepted s13 score, before booking width and fuel.
    static boolean candidate(int civ, int target, DivisionModel$Division d) {
        return d == null || !justAdvanced(d) || !stationary(d, d.province)
                || !DivisionRuntime.active(civ) || supported(civ, target, d, DivisionRuntime.state(civ));
    }

    private static boolean justAdvanced(DivisionModel$Division d) {
        // DivisionManeuver.advanced caps the streak at five.
        return d.lastAdvanceTurn == Game_Calendar.TURN_ID && d.advanceStreak > 0
                && d.advanceStreak <= 5 && !railArrival(d);
    }

    private static boolean stationary(DivisionModel$Division d, int from) {
        return d != null && d.province == from && d.men > 0 && !d.moving
                && !d.exercising && d.retreatPort == 0 && d.retreatTurn != Game_Calendar.TURN_ID
                && d.rail398t == null && d.marchTarget == 0L
                && d.ferryCoast == 0 && d.staged180 == 0L && d.stagingRoute180 == 0L
                && d.retreatLanding == 0L && !Land397l.pending(d);
    }

    private static boolean automatic(int civ) {
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || !WarfareNavalConfig399s14.landEnabled
                || ArmyTransit.onMission()) return false;
        BattlePlans$Plan p = PlanOrders.issuing398u();
        if (p != null && (p.marine || p.aiLanding || p.fallback || p.marshalGroup389 != 0)) return false;
        // AI first wave has no plan. Its fallback uses a temporary plan without an army slot.
        return !CountryControl.human(civ) || (p != null && p.armySlot > 0
                && p.front != null && !p.front.isEmpty() && p.units != null && !p.units.isEmpty());
    }

    private static boolean supported(int civ, int target, DivisionModel$Division d,
                                     DivisionModel$State state) {
        int from = d.province;
        if (!automatic(civ) || !BattlePlans.own(civ, from) || !BattlePlans.enemy(civ, target, -1)
                || !BattlePlans.adjacent(from, target) || !BattlePlans.openLandEdge399q(civ, from, target)) {
            return true;
        }
        if (defended(civ, target) || hasGuard(state, from, d)) return true;
        Province origin = FrontlineRules.province(from);
        for (int i = 0; i < origin.getCivsSize(); i++) {
            int other = origin.getCivID(i);
            if (other != civ && DivisionRuntime.active(other) && Land397l.friendly(civ, other)
                    && hasGuard(DivisionRuntime.state(other), from, null)) return true;
        }
        // Count a relief already on its way, or another source joining this attack.
        // Inspect orders only for an isolated recent captor facing an empty province.
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order == null || order.from == from || order.combatSuspended || order.divisions == null
                    || (order.to != from && order.to != target)
                    || !BattlePlans.adjacent(order.from, order.to)
                    || !BattlePlans.openLandEdge399q(civ, order.from, order.to)) continue;
            for (Object id : order.divisions) {
                if (id == null) continue;
                DivisionModel$Division other = DivisionModel.find(state, (Long) id);
                if (other != null && other.moving && other.men > 0 && other.province == order.from
                        && other.retreatPort == 0 && !Land397l.pending(other)) return true;
            }
        }
        return false;
    }

    private static boolean hasGuard(DivisionModel$State state, int from, DivisionModel$Division exclude) {
        for (Object item : ArmyIndex371.candidates(state, from)) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (stationary(d, from) && (exclude == null || d.id != exclude.id)) return true;
        }
        return false;
    }

    // Match collectDefenders across all hostile countries, including a third
    // country's defenders and divisions whose displayed army count is stale.
    private static boolean defended(int civ, int target) {
        Province p = FrontlineRules.province(target);
        for (int i = 0; i < p.getCivsSize(); i++) {
            int enemy = p.getCivID(i);
            if (!FrontlineRules.valid(enemy) || !CFG.game.getCivsAtWar(civ, enemy)) continue;
            if (p.getArmy(i) > 0) return true;
            if (!DivisionRuntime.active(enemy)) continue;
            for (Object item : ArmyIndex371.candidates(DivisionRuntime.state(enemy), target)) {
                DivisionModel$Division d = (DivisionModel$Division) item;
                if (d != null && d.province == target && d.men > 0) return true;
            }
        }
        return false;
    }
}
