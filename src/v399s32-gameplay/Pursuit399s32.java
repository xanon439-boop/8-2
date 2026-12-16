package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-battle retreat and interception. Occupation, losses and prisoners stay native. */
final class Pursuit399s32 {
    private final Map<Integer, RetreatPaths399s32> surveys = new HashMap<>();
    private final int cell;
    private final Daily398t$Battle battle;
    private final Set<DivisionCombat$Force> failed;
    private final boolean holds;
    private final double arrival;

    private static boolean resting(DivisionModel$Division d) {
        return d.men > 0 && !d.moving && DivisionManeuver.recentRetreat(d, Game_Calendar.TURN_ID)
                && !Land397l.pending(d) && !Organization399s28.ready(d);
    }

    // Shelter only already-routed columns. Fresh reserves still use the
    // original reinforcement rolls, including the risk of a failed defense.
    static List<DivisionCombat$Force> screen(List<DivisionCombat$Force> all) {
        boolean guard = false, column = false;
        for (DivisionCombat$Force f : all) {
            DivisionModel$Division d = f.d;
            if (resting(d)) column = true;
            else if (!guard && d.men > 0 && d.stability > 0 && !d.moving && !Land397l.pending(d)
                    && Organization399s28.ready(d)) guard = true;
            if (guard && column) break;
        }
        if (!guard || !column) return all;
        List<DivisionCombat$Force> active = new ArrayList<>();
        for (DivisionCombat$Force f : all) if (!resting(f.d)) active.add(f);
        return active;
    }

    private Pursuit399s32(int target, Daily398t$Battle b, Set<DivisionCombat$Force> broken) {
        cell = target;
        battle = b;
        failed = broken;
        boolean defended = false;
        for (Object row : b.allD) {
            DivisionCombat$Force f = (DivisionCombat$Force) row;
            DivisionModel$Division d = f.d;
            if (d.men > 0 && d.province == cell && !broken.contains(f)
                    && (Land397l.withdrawalHolds(f) || d.stability > 0 && !Land397l.pending(d))) {
                defended = true;
                break;
            }
        }
        holds = defended;
        double earliest = Double.POSITIVE_INFINITY;
        if (!holds) for (Object row : b.allA) {
            DivisionCombat$Force f = (DivisionCombat$Force) row;
            if (f.d.men <= 0 || !(f.d.stability > 0) || Land397l.pending(f.d)
                    || b.days > 0 && !b.attackersSeen.contains(f)) continue;
            // Include a six-hour deployment margin. A tie favors the retreat.
            double hour = Rally399s32.battleHours(b.days) + Rally399s32.hours(f.d, cell) + 6.0;
            earliest = Math.min(earliest, hour);
        }
        arrival = earliest;
    }

    static Pursuit399s32 begin(List<DivisionCombat$Force> all, Set<DivisionCombat$Force> broken, int target) {
        Daily398t$Battle b = (Daily398t$Battle) Daily398t.current.get();
        if (b == null || b.cell != target || b.allA == null || b.allD == null) return null;
        Pursuit399s32 p = new Pursuit399s32(target, b, broken);
        if (all != b.allD && all.size() > b.allD.size()) {
            Set<?> active = new HashSet<Object>(b.allD);
            for (DivisionCombat$Force f : all) {
                if (!active.contains(f) && resting(f.d)) {
                    if (p.holds) broken.remove(f);
                    else if (p.arrival < Double.POSITIVE_INFINITY) broken.add(f);
                }
            }
        }
        return p;
    }

    // True leaves the force for the original control check. Under cover the
    // province holds. On a real interception the native capture branch runs
    // only once, and only if a living attacker defeats every remaining guard.
    static boolean stay(Pursuit399s32 p, DivisionCombat$Force f) {
        if (p == null || f.d.province != p.cell || Land397l.pending(f.d)) return false;
        if (p.holds) {
            return !p.failed.contains(f) && !p.battle.defendersSeen.contains(f)
                    && (f.d.stability <= 0 || resting(f.d));
        }
        if (p.arrival > 72.0 || f.d.retreatTurn != Game_Calendar.TURN_ID) return false;
        Rally399s32.Leg leg = Rally399s32.at(f.d, f.c, p.cell);
        if (leg == null || p.arrival >= leg.arrival
                || !ArmyStrategy.hostile(f.c, FrontlineRules.province(leg.from))) return false;
        f.d.stability = 0.0;
        return true;
    }

    static void trapped(Pursuit399s32 p, DivisionCombat$Force f) {
        // A covered column with residual organization is not a new garrison
        // when the actual guard is beaten and all routes have closed.
        if (p != null && !p.holds && p.arrival < Double.POSITIVE_INFINITY
                && p.failed.contains(f) && resting(f.d)) f.d.stability = 0.0;
    }

    static void withdraw(Pursuit399s32 p, DivisionCombat$Force f, List<Integer> routes) {
        int now = Game_Calendar.TURN_ID;
        if (p == null || f.d.province != p.cell) {
            Land397l.forced(f, DivisionManeuver.destination(f.c, f.d, routes), now);
            return;
        }
        int to;
        if (routes.size() == 1) to = routes.get(0);
        else {
            RetreatPaths399s32 paths = p.surveys.get(f.c);
            if (paths == null) {
                paths = new RetreatPaths399s32(f.c, p.cell, p.battle.allA);
                p.surveys.put(f.c, paths);
            }
            to = paths.choose(f.d, routes);
        }
        // A second displacement cannot start before the intercepting column
        // arrives. Do not spend the same 72 hours on two successive legs.
        double departure = Rally399s32.battleHours(p.battle.days);
        if (f.d.retreatTurn == now && !p.holds && p.arrival < Double.POSITIVE_INFINITY) {
            Rally399s32.Leg previous = Rally399s32.at(f.d, f.c, p.cell);
            if (previous != null) departure = Math.max(departure, p.arrival);
        }
        Land397l.forced(f, to, now);
        Rally399s32.record(f, p.cell, to, departure);
    }
}
