package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A single, synchronous AI move into an unoccupied hostile province. */
final class AiCommit399s28 {
    private static final ThreadLocal<AiCommit399s28> current = new ThreadLocal<AiCommit399s28>();
    private final int civ, from, to;
    private final Opposition opposition;
    private final DivisionModel$Division unit;
    private final List<Long> ids;

    private AiCommit399s28(Opposition opposition, int from, int to, DivisionModel$Division unit) {
        this.opposition = opposition;
        this.civ = opposition.civ;
        this.from = from;
        this.to = to;
        this.unit = unit;
        ids = Collections.singletonList(unit.id);
    }

    private static boolean automated(int country) {
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        return AiWarfareConfig399s11.landEnabled && WarfareNavalConfig399s14.landEnabled
                && !ArmyTransit.onMission() && DivisionAi.enabled(country)
                && !AiWarfareConfig399s11.isHumanCiv(country) && CFG.game.getCiv(country).isAtWar();
    }

    static boolean enabled(int country) {
        return PlanOrders.issuing398u() == null && automated(country);
    }

    // A lagging map can omit an entire third-country contingent. Resolve the
    // belligerents lazily, once per advance pass. Each lookup uses their
    // province indexes, not a world-wide division scan.
    static final class Opposition {
        final int civ;
        private List<DivisionModel$State> states;

        Opposition(int civ) { this.civ = civ; }

        boolean vacant(int cell) {
            if (!BattlePlans.enemy(civ, cell, -1)
                    || FrontlineRules.enemyAt(FrontlineRules.province(cell), civ)) return false;
            if (states == null) {
                states = new ArrayList<DivisionModel$State>();
                for (int c = 1; c < CFG.game.getCivsSize(); c++) {
                    if (c != civ && FrontlineRules.valid(c) && CFG.game.getCivsAtWar(civ, c)
                            && DivisionRuntime.active(c)) states.add(DivisionRuntime.state(c));
                }
            }
            for (DivisionModel$State state : states) {
                for (Object item : ArmyIndex371.candidates(state, cell)) {
                    DivisionModel$Division d = (DivisionModel$Division) item;
                    if (d != null && d.province == cell && d.men > 0) return false;
                }
            }
            return true;
        }
    }

    private static boolean booked(DivisionModel$State state, int target) {
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order.to == target && !order.divisions.isEmpty()) return true;
        }
        return false;
    }

    static boolean issue(Opposition opposition, int origin, int target, DivisionModel$Division d) {
        int country = opposition.civ;
        if (!enabled(country) || !AiVacancy399s28.stationary(country, d)
                || d.province != origin || !BattlePlans.own(country, origin)
                || !BattlePlans.adjacent(origin, target) || !BattlePlans.openLandEdge399q(country, origin, target)
                || !opposition.vacant(target) || !new DivisionRuntime$World(country).moveAllowed(origin, target))
            return false;
        DivisionModel$State state = DivisionRuntime.state(country);
        if (DivisionModel.find(state, d.id) != d || booked(state, target) || current.get() != null)
            return false;
        AiCommit399s28 move = new AiCommit399s28(opposition, origin, target, d);
        current.set(move);
        try {
            // Keep normal validation, movement costs, order IDs and settlement.
            return BattlePlans.issue(country, origin, target, move.ids);
        } finally {
            current.remove();
        }
    }

    private boolean matches(int country, int origin, int target) {
        return country == civ && origin == from && target == to;
    }

    static boolean occupation(int country, int origin, int target, List<DivisionModel$Division> units) {
        AiCommit399s28 move = current.get();
        return move != null && move.matches(country, origin, target)
                && units.size() == 1 && units.get(0) == move.unit && move.opposition.vacant(target);
    }

    // Only the exact single-unit list sent by issue may skip the usual
    // starting-organization and post-capture consolidation checks.
    static boolean allow(int country, int origin, int target, List<Long> units) {
        AiCommit399s28 move = current.get();
        return (move != null && move.ids == units && move.matches(country, origin, target))
                || Pace399s20.allow(country, origin, target, units);
    }

    static List<Long> filter(int country, int origin, int target, List<Long> units) {
        AiCommit399s28 move = current.get();
        if (move != null && move.ids == units && move.matches(country, origin, target)) return units;
        return AiAssault288.filter(country, origin, target, units);
    }

    static boolean reserved(DivisionModel$Division d) {
        return d.volunteerFrom340 > 0 || d.volunteerTransit343 != 0 || d.volunteerSelf343
                || d.retreatTurn == Game_Calendar.TURN_ID || d.retreatLanding != 0L
                || d.retreatPacket180 != 0L || d.retreatRoute162 != 0L || d.retreatPort != 0
                || d.ferryCoast != 0 || d.staged180 != 0L || d.stagingRoute180 != 0L
                || d.rail398t != null || d.exercising || Land397l.pending(d);
    }

    static boolean hasGuard(DivisionModel$State state, int origin, List<DivisionModel$Division> units) {
        for (Object item : ArmyIndex371.candidates(state, origin)) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d != null && d.province == origin && !d.moving && d.men > 0 && d.stability > 0
                    && !reserved(d) && d.marchTarget == 0L && !units.contains(d)) return true;
        }
        return false;
    }

    static boolean important(int country, int cell, Province p) {
        return p.getIsCapital() || p.getLevelOfPort() > 0 || p.getLevelOfFort() > 0
                || CFG.game.getCiv(country).getCapitalProvinceID() == cell;
    }

    // LandMarch packs the next stop and the final destination separately.
    // Recheck the actual destination when resuming, including across a save.
    private static boolean toGap(int country, DivisionModel$State state, DivisionModel$Division d) {
        long route = LandMarch.target(d);
        int target = (int) route - 1;
        return route != 0L && !d.marchAttack && d.marchEnemy <= 0
                && target >= 0 && target < CFG.game.getProvincesSize()
                && BattlePlans.border(country, target, -1) && FrontlineRules.safe(country, target)
                && !WarDiplomacyRules.isDmzFor(country, target)
                && !hasGuard(state, target, Collections.<DivisionModel$Division>emptyList());
    }

    private static boolean relief(int country, DivisionModel$State state,
                                  List<DivisionModel$Division> units, int to) {
        if (!FrontlineRules.safe(country, to) || WarDiplomacyRules.isDmzFor(country, to))
            return false;
        if (AiGap399s28.rearTransfer(country)) return true;
        for (DivisionModel$Division d : units) {
            if (!toGap(country, state, d)) return false;
        }
        return !units.isEmpty();
    }

    // An empty rear hub may be a way station on the route to a bare front.
    // Otherwise the first arrival still becomes a real garrison.
    static boolean resume(int country, DivisionModel$State state, DivisionModel$Division d) {
        if (!Organization399s28.ready(d)) return false;
        int cell = d.province;
        if (d.men <= 0 || reserved(d) || !enabled(country) || !BattlePlans.own(country, cell))
            return true;
        int target = (int) LandMarch.target(d) - 1;
        boolean front = BattlePlans.border(country, cell, -1);
        boolean domestic = !d.marchAttack && d.marchEnemy <= 0
                && target >= 0 && target < CFG.game.getProvincesSize() && BattlePlans.own(country, target);
        boolean hold = front && domestic;
        // A saved relief march may have reached a sector that now needs its
        // own guard. Recheck the final destination, not the intermediate hop.
        if (domestic && (front || BattlePlans.border(country, target, -1))
                && AiGap399s28.locked(country, cell, target, Collections.singletonList(d), true)) {
            LandMarch.target(d, 0L);
            return false;
        }
        if (!hold && important(country, cell, FrontlineRules.province(cell)))
            hold = front || !toGap(country, state, d);
        if (hold && !hasGuard(state, cell, Collections.<DivisionModel$Division>emptyList())) {
            LandMarch.target(d, 0L);
            return false;
        }
        return true;
    }

    // BattlePlans.coordinated issues its legs through DivisionModel.order
    // directly. Check the resolved units here as well as the first-wave roster.
    static void guard(DivisionModel$State state, List<DivisionModel$Division> units,
                      int from, int to, DivisionModel$Resources resources) {
        if (!(resources instanceof DivisionRuntime$World)) return;
        int country = ((DivisionRuntime$World) resources).c;
        if (!automated(country) || !BattlePlans.own(country, from) || !BattlePlans.land(to)) return;
        // Domestic mobile reserves may have a valid two-leg path. They must
        // obey the same garrison and assignment rules as adjacent relief.
        if (!BattlePlans.own(country, to) && (!BattlePlans.adjacent(from, to)
                || !BattlePlans.openLandEdge399q(country, from, to))) return;
        BattlePlans$Plan plan = PlanOrders.issuing398u();
        if (plan != null && (plan.id > 0 || plan.marine || plan.aiLanding || plan.fallback
                || plan.marshalGroup389 != 0)) return;
        for (DivisionModel$Division d : units) {
            if (reserved(d) || (plan != null && d.marchTarget != 0L))
                throw new IllegalArgumentException("部队已有其他任务");
        }
        boolean hostile = BattlePlans.enemy(country, to, -1);
        boolean open = hostile && !FrontlineRules.enemyAt(FrontlineRules.province(to), country);
        AiCommit399s28 move = current.get();
        if (open && (units.size() != 1 || booked(state, to)))
            throw new IllegalArgumentException("空地只需一个师进占");
        Province p = FrontlineRules.province(from);
        boolean hold = important(country, from, p);
        if (open && move == null) {
            // Automatic follow-up plans can run after the temporary flank
            // reservations have been released. Never undo them on a quiet edge.
            Opposition opposition = new Opposition(country);
            if (!opposition.vacant(to)) throw new IllegalArgumentException("目标仍有守军");
            for (int i = 0; !hold && i < p.getNeighboringProvincesSize(); i++) {
                int other = p.getNeighboringProvinces(i);
                if (other != to && BattlePlans.enemy(country, other, -1) && !opposition.vacant(other))
                    hold = true;
            }
        }
        // Protect the last front-line unit while assigning rear garrisons.
        // Emergency withdrawals and ordinary direct orders remain independent.
        if (!hostile && AiGap399s28.assigning(country) && BattlePlans.own(country, to)
                && BattlePlans.border(country, from, -1)) {
            hold = true;
            // The broader assignment context also wraps supply evacuation.
            if (plan == null && AiGap399s28.garrisonPass(country)
                    && AiGap399s28.locked(country, from, to, units, false))
                throw new IllegalArgumentException("前线驻军无需调动");
        }
        if (hold && !hasGuard(state, from, units)) {
            if (hostile || plan != null || BattlePlans.border(country, from, -1)
                    || !relief(country, state, units, to))
                throw new IllegalArgumentException("要地需要保留守军");
        }
        if (!hostile) {
            for (Object item : state.orders) {
                DivisionModel$Order earlier = (DivisionModel$Order) item;
                if (earlier.to == from && earlier.from == to && !earlier.combatSuspended)
                    throw new IllegalArgumentException("该路段已有反向调动");
            }
        }
    }
}
