package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Fill bare sectors after first-wave orders, before fallback plans and spreading. */
public final class AiGap399s28 {
    // Fill and the supply evacuation pass run synchronously on the country worker.
    // Keep the full army for coverage counts. Filter only potential transfers.
    private static final ThreadLocal<AiGap399s28> active = new ThreadLocal<AiGap399s28>();
    private final int civ;
    private final List<DivisionModel$Division> army;
    private final Set<Long> assigned, guard;

    private AiGap399s28(int civ, List<DivisionModel$Division> army, Set<Long> assigned, Set<Long> guard) {
        this.civ = civ;
        this.army = army;
        this.assigned = assigned;
        this.guard = guard;
    }

    public static boolean before(int civ, List<DivisionModel$Division> army) {
        return !AiCommit399s28.enabled(civ) && AiLineCoverage290.fill(civ, army);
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

    private static AiGap399s28 context(AiLineCoverage290$Fill fill) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == fill.country && current.army == fill.army
                ? current : null;
    }

    private boolean available(DivisionModel$Division d) {
        if (!Organization399s28.ready(d) || AiCommit399s28.reserved(d)
                || d.marchTarget != 0L || !BattlePlans.own(civ, d.province)) return false;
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
        if (context(fill) != null && !fill.donors.isEmpty()) {
            // run() has already ranked sectors by threat and rotated ties. One
            // point of depth accepts one fit division, even if badly depleted.
            List<AiLineCoverage290$Sector> gaps = null;
            for (AiLineCoverage290$Sector s : line) {
                if (s.count != 0) continue;
                if (gaps == null) gaps = new ArrayList<AiLineCoverage290$Sector>();
                gaps.add(new AiLineCoverage290$Sector(s.cell, 1, s.threat));
            }
            if (gaps != null) {
                fill.route(gaps, true);
                fill.route(gaps, false);
                for (AiLineCoverage290$Sector gap : gaps) {
                    if (gap.count > 0)
                        ((AiLineCoverage290$Sector) fill.line.get(gap.cell)).count = gap.count;
                }
            }
        }
        // Original depth passes share the same donors, blocked legs and fuel.
        fill.route(line, false);
        fill.route(line, true);
    }
}
