package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Cover bare sectors before garrison assignments. Reassess depth after first-wave orders. */
public final class AiGap399s28 {
    // Fill and the supply evacuation pass run synchronously on the country worker.
    // Keep the full army for coverage counts. Filter only potential transfers.
    private static final ThreadLocal<AiGap399s28> active = new ThreadLocal<AiGap399s28>();
    private final int civ;
    private final List<DivisionModel$Division> army;
    private final Set<Long> assigned, guard;
    private boolean routingRear;

    private AiGap399s28(int civ, List<DivisionModel$Division> army, Set<Long> assigned, Set<Long> guard) {
        this.civ = civ;
        this.army = army;
        this.assigned = assigned;
        this.guard = guard;
    }

    public static void turn(int civ, List<DivisionModel$Division> army) {
        AiGap399s28 previous = active.get();
        try {
            if (army != null && !army.isEmpty() && AiCommit399s28.enabled(civ)) {
                AiGap399s28 current = new AiGap399s28(civ, army, null, null);
                active.set(current);
                // Army333 and AiFront both read live orders. Use the same ground roster
                // and let accepted moves reserve their units through the normal path.
                for (DivisionModel$Division d : army) {
                    if (d == null || d.moving || d.men <= 0 || !current.available(d)) continue;
                    AiLineCoverage290.fill(civ, army);
                    break;
                }
            }
            Army333.turn(civ, army);
        } finally {
            if (previous == null) active.remove();
            else active.set(previous);
        }
    }

    public static boolean before(int civ, List<DivisionModel$Division> army) {
        return !AiCommit399s28.enabled(civ) && AiLineCoverage290.fill(civ, army);
    }

    // AiGarrisons also dispatches orders, including through its inland fallback.
    public static Set<Long> garrison(int civ, List<DivisionModel$Division> army) {
        AiGap399s28 previous = active.get();
        try {
            if (AiCommit399s28.enabled(civ)) active.set(new AiGap399s28(civ, army, null, null));
            return AiGarrisons.assign(civ, army);
        } finally {
            if (previous == null) active.remove();
            else active.set(previous);
        }
    }

    public static boolean after(int civ, List<DivisionModel$Division> army, Set<Long> assigned,
                                Set<Long> guard) {
        if (!AiCommit399s28.enabled(civ)) return AiLineCoverage290.fill(civ, army);
        List<?> orders = DivisionRuntime.state(civ).orders;
        int first = orders.size();
        AiGap399s28 previous = active.get();
        active.set(new AiGap399s28(civ, army, assigned, guard));
        boolean covered;
        try {
            covered = AiLineCoverage290.fill(civ, army);
        } finally {
            if (previous == null) active.remove();
            else active.set(previous);
        }
        // A partially filled line also creates real orders. Only claim accepted IDs.
        for (int i = first; i < orders.size(); i++) {
            DivisionModel$Order order = (DivisionModel$Order) orders.get(i);
            for (Object id : order.divisions) {
                assigned.add((Long) id);
                guard.add((Long) id);
            }
        }
        return covered;
    }

    static boolean assigning(int civ) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == civ && current.assigned == null;
    }

    private static AiGap399s28 context(AiLineCoverage290$Fill fill) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == fill.country && current.army == fill.army
                ? current : null;
    }

    // The early pass has no first-wave reservations yet. The native census
    // already accounts for stationary, incoming and multi-leg coverage here.
    public static boolean covered(AiLineCoverage290$Fill fill) {
        AiGap399s28 current = context(fill);
        if (current == null || current.assigned != null) return false;
        for (Object item : fill.line.values()) {
            if (((AiLineCoverage290$Sector) item).count == 0) return false;
        }
        return true;
    }

    static boolean rearTransfer(int civ) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == civ && current.routingRear;
    }

    private static long leg(int from, int to) {
        return ((long) from << 32) | (to & 0xffffffffL);
    }

    // For a single rear donor, use the same two-leg eligibility as LandMarch.Paths.hop.
    // Keep the original first step if slow, short of fuel, or retrying a refused route.
    public static boolean direct(AiLineCoverage290$Fill fill, AiLineCoverage290$Sector sector,
                                 DivisionModel$Division unit, int hop) {
        int to = sector.cell, from = unit.province;
        if (hop == to || !rearTransfer(fill.country) || !BattlePlans.adjacent(hop, to)
                || fill.world.moveAllowed(from, to) || !LandMarch.landStep(fill.world, hop, to)
                || fill.blocked.contains(leg(from, to)) || fill.blocked.contains(leg(hop, from))
                || fill.blocked.contains(leg(to, hop))) return false;
        int legs = CrossProvinceMarch.roughLegs(Collections.singletonList(unit));
        if (MobileReserve.via(fill.world, from, to, legs) != hop) return false;
        double cost = 2 * Command375.marchCost(unit, fill.country)
                - Math.max(0.0, DivisionLogistics.carried(unit));
        return cost <= 1.0e-7 || (cost <= fill.fuel + 1.0e-7 && DivisionLogistics.access(fill.world, from));
    }

    public static boolean incoming(AiLineCoverage290$Fill fill, int from, DivisionModel$Order order) {
        if (order.viaPlusOne <= 0 || context(fill) == null)
            return LandMarch.landStep(fill.world, from, order.to);
        int via = order.viaPlusOne - 1;
        return order.from == from && fill.pass(via) && LandMarch.landStep(fill.world, from, via)
                && LandMarch.landStep(fill.world, via, order.to);
    }

    private boolean available(DivisionModel$Division d) {
        if (!Organization399s28.ready(d) || AiCommit399s28.reserved(d)
                || d.marchTarget != 0L || !BattlePlans.own(civ, d.province)) return false;
        if (assigned == null) return true;
        Long id = d.id;
        return !assigned.contains(id) && !guard.contains(id);
    }

    public static boolean donor(AiLineCoverage290$Fill fill, DivisionModel$Division d) {
        if (!Land397l.fit(d)) return false;
        AiGap399s28 current = context(fill);
        return current == null || current.available(d);
    }

    // A fully supplied line can still enter the separate overload evacuation loop.
    // Respect the same ground roster (which excludes active landings) and reservations.
    public static List<?> ground(int civ, DivisionModel$State state) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == civ ? current.army : state.divisions;
    }

    public static boolean evacuable(int civ, DivisionModel$Division d, boolean attack) {
        AiGap399s28 current = active.get();
        return (current == null || current.civ != civ || current.available(d))
                && BattlePlans.ready(civ, d, attack);
    }

    public static int surplus(AiLineCoverage290$Fill fill, int cell, AiLineCoverage290$Sector sector,
                              int stationed) {
        int keep = AiSupplyPlanner399s13.minKeepDivs(fill.country, cell, sector);
        // protect() already restricted the list by combat weight. Its remaining
        // size is further limited by headcount here. Incoming units cannot donate.
        return context(fill) == null ? keep : Math.max(0, stationed - keep);
    }

    public static void route(AiLineCoverage290$Fill fill, List<AiLineCoverage290$Sector> line) {
        AiGap399s28 current = context(fill);
        if (current != null && !fill.donors.isEmpty()) {
            // run() has already ranked sectors by threat and rotated ties. One
            // point of depth accepts one fit division, even if badly depleted.
            List<AiLineCoverage290$Sector> gaps = null;
            for (AiLineCoverage290$Sector s : line) {
                if (s.count != 0) continue;
                if (gaps == null) gaps = new ArrayList<AiLineCoverage290$Sector>();
                gaps.add(new AiLineCoverage290$Sector(s.cell, 1, s.threat));
            }
            if (gaps != null) {
                current.routingRear = current.assigned == null;
                try {
                    fill.route(gaps, true);
                } finally {
                    current.routingRear = false;
                }
                fill.route(gaps, false);
                for (AiLineCoverage290$Sector gap : gaps) {
                    if (gap.count > 0)
                        ((AiLineCoverage290$Sector) fill.line.get(gap.cell)).count = gap.count;
                }
            }
        }
        if (current != null && current.assigned == null) return;
        // Original depth passes share the same donors, blocked legs and fuel.
        fill.route(line, false);
        fill.route(line, true);
    }
}
