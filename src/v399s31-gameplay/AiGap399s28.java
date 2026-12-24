package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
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
    private boolean inGarrison;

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
            if (AiCommit399s28.enabled(civ)) {
                AiGap399s28 current = new AiGap399s28(civ, army, null, null);
                current.inGarrison = true;
                active.set(current);
            }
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
        // Add accepted order IDs to any in-place guards reserved during routing.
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

    static boolean garrisonPass(int civ) {
        AiGap399s28 current = active.get();
        return current != null && current.civ == civ && current.inGarrison;
    }

    private static boolean urgent(double source, double target) {
        return target > source && target * 20.0 >= source * 29.0;
    }

    static boolean locked(int civ, int from, int to, List<DivisionModel$Division> units,
                          boolean resuming) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        if ((!resuming || BattlePlans.border(civ, from, -1))
                && !AiCommit399s28.hasGuard(state, from, units)) return true;
        if (!BattlePlans.border(civ, to, -1)) return true;
        if (!AiCommit399s28.hasGuard(state, to, Collections.<DivisionModel$Division>emptyList()))
            return false;
        // Match Fill.run's enemy approaches and supply-adjusted depth.
        Province target = FrontlineRules.province(to);
        int enemies = 0;
        for (int i = 0; i < target.getNeighboringProvincesSize() && enemies < 2; i++) {
            if (BattlePlans.enemy(civ, target.getNeighboringProvinces(i), -1)) enemies++;
        }
        BattleAssessment$Sector local = BattleAssessment.sector(civ, to, enemies >= 2 ? 3 : 2);
        int depth = AiSupplyPlanner399s13.adjustSectorDepth(civ, to,
                BattleAssessment.aiSector(local, to, 0.0)).depth;
        if (local.localWeight * 10L >= depth * 9L) return true;
        if (resuming || local.localWeight * 20L < depth * 13L) return false;
        return !urgent(AiEmergencyRetreat.threat(civ, FrontlineRules.province(from)),
                AiEmergencyRetreat.threat(civ, target));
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
        return current == null || (!d.moving && d.men > 0 && current.available(d)
                && BattleAssessment.weight(d) > 0);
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

    private static int minimum(int civ, int cell, AiLineCoverage290$Sector sector) {
        if (sector == null && !BattlePlans.border(civ, cell, -1)
                && !AiCommit399s28.important(civ, cell, FrontlineRules.province(cell))) return 0;
        return Math.max(1, AiSupplyPlanner399s13.minKeepDivs(civ, cell, sector));
    }

    public static int surplus(AiLineCoverage290$Fill fill, int cell, AiLineCoverage290$Sector sector,
                              int stationed) {
        if (context(fill) == null) return AiSupplyPlanner399s13.minKeepDivs(fill.country, cell, sector);
        // protect() already restricted the list by combat weight. Its remaining
        // size is further limited by headcount here. Incoming units cannot donate.
        return Math.max(0, stationed - minimum(fill.country, cell, sector));
    }

    private static boolean ordinary(Province p) {
        return p != null && !p.getIsCapital() && p.getLevelOfPort() <= 0 && p.getLevelOfFort() <= 0;
    }

    private double fuelNeeded(DivisionModel$Division d) {
        double carried = DivisionLogistics.carried(d);
        if (!Double.isFinite(carried)) return Double.POSITIVE_INFINITY;
        return Math.max(0.0, Command375.marchCost(d, civ) - Math.max(0.0, carried));
    }

    private static boolean affordable(AiLineCoverage290$Fill fill, int from, double fuel) {
        return Double.isFinite(fuel) && (fuel <= 1.0e-7
                || (fuel <= fill.fuel + 1.0e-7 && DivisionLogistics.access(fill.world, from)));
    }

    private List<?> rearDonors(AiLineCoverage290$Fill fill, int from, int cell) {
        List<?> donors = (List<?>) fill.donors.get(from);
        if (donors == null || fill.line.containsKey(from) || !BattlePlans.own(civ, from)
                || !LandMarch.landStep(fill.world, from, cell) || fill.blocked.contains(leg(from, cell))
                || fill.blocked.contains(leg(cell, from))) return Collections.emptyList();
        return donors;
    }

    // Fill.route takes donors from the tail and issues a whole leg together.
    // Add a second division only if a lone arrival would immediately withdraw
    // through this same exit, and the pair can hold under the same rule.
    private int rearDepth(AiLineCoverage290$Fill fill, AiLineCoverage290$Sector sector) {
        boolean lone = fill.line.size() == 1 && fill.donors.size() == 1;
        if (assigned != null && !lone) return 1;
        int cell = sector.cell;
        List<?> exits = FrontlineRules.routes(civ, cell);
        if (exits.size() != 1) return 1;
        int from = (Integer) exits.get(0);
        List<?> donors = rearDonors(fill, from, cell);
        if (donors.isEmpty() || (!lone && donors.size() < 2)) return 1;
        Province rear = FrontlineRules.province(from), front = FrontlineRules.province(cell);
        int capital = fill.game.getCiv(civ).getCapitalProvinceID();
        if (from == capital || cell == capital || !ordinary(rear) || !ordinary(front)
                || AiEmergencyRetreat.threat(civ, rear) != 0.0) return 1;

        DivisionModel$Division first = (DivisionModel$Division) donors.get(donors.size() - 1);
        DivisionModel$Division second = donors.size() < 2 ? null
                : (DivisionModel$Division) donors.get(donors.size() - 2);
        int weight = BattleAssessment.weight(first);
        if (weight <= 0 || weight >= sector.depth || (second != null && BattleAssessment.weight(second) <= 0)
                || !affordable(fill, from, fuelNeeded(first) + (second == null ? 0 : fuelNeeded(second)))) return 1;

        boolean retry = lone && (second == null ? recovering(first, cell)
                : donors.size() == 2 && (advancedHere(first, cell) || advancedHere(second, cell)));
        if (!retry && (second == null || wornDown(first) || wornDown(second))) return 1;

        // On a repeat approach, one step can move either division below the
        // worn-down threshold. Test both the power and the multiplier on arrival.
        DivisionModel$Division lead = retry ? arrival(first, cell) : first;
        double threat = AiEmergencyRetreat.threat(civ, front);
        double power = lead.power(false);
        double limit = multiplier(lead, from);
        if (threat < power * limit) return 1;
        if (second != null) {
            DivisionModel$Division relief = retry ? arrival(second, cell) : second;
            limit = Math.min(limit, multiplier(relief, from));
            if (threat < (power + relief.power(false)) * limit) return weight + 1;
        }
        if (!retry) return 1;
        // Reserve the exit for this planning pass only. These are guards
        // in place, not transfers. Reassess the threat on the next turn.
        if (assigned != null) {
            assigned.add(first.id);
            guard.add(first.id);
            if (second != null) {
                assigned.add(second.id);
                guard.add(second.id);
            }
        }
        return 0;
    }

    // A recent return can put the scout below the movement gate. The sole
    // ready reserve can wait for it, but cannot order the scout to move.
    private boolean recovering(DivisionModel$Division first, int cell) {
        DivisionModel$Division other = null;
        for (Object item : ArmyIndex371.candidates(DivisionRuntime.state(civ), first.province)) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d == null || d == first || d.province != first.province || d.men <= 0) continue;
            if (other != null) return false;
            other = d;
        }
        return other != null && !other.moving && other.marchTarget == 0L
                && other.lastAdvanceTurn == Game_Calendar.TURN_ID - 1 && advancedHere(other, cell)
                && !AiCommit399s28.reserved(other) && !Organization399s28.ready(other)
                && other.supplyShortage == 0 && ArmyStock399s20.ready(other)
                && (assigned == null || (!assigned.contains(other.id) && !guard.contains(other.id)));
    }

    // A single-exit withdrawal is an ordinary move, so retreatTurn is not
    // stamped. Infer a prior push from the preparation site and an advance
    // since the last battle. A zero site can also be an unset save field.
    private static boolean advancedHere(DivisionModel$Division d, int cell) {
        return cell > 0 && d.readyProvince398t == cell && d.lastAdvanceTurn > 0 && d.advanceStreak > 0
                && d.lastAdvanceTurn < Game_Calendar.TURN_ID && d.lastCombat < d.lastAdvanceTurn;
    }

    // Keep this in sync with AiEncirclement.wornDown and singleExit.
    private static boolean wornDown(DivisionModel$Division d) {
        return !Organization399s28.attack(d, 30.0) || d.supplyShortage >= 2;
    }

    private double multiplier(DivisionModel$Division d, int from) {
        return AiLandEnhancer399s11.singleExitMultiplier(civ, d, from, wornDown(d) ? 1.5 : 2.5);
    }

    private static DivisionModel$Division arrival(DivisionModel$Division d, int cell) {
        DivisionModel$Division copy = BattleViewer399s27.copy(d);
        MoveCost399s28.step(copy, cell);
        copy.province = cell;
        copy.supplyShortage = d.supplyShortage;
        return copy;
    }

    private boolean adjacentReserve(AiLineCoverage290$Fill fill, int cell) {
        Province p = FrontlineRules.province(cell);
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int from = p.getNeighboringProvinces(i);
            List<?> donors = rearDonors(fill, from, cell);
            if (donors.isEmpty()) continue;
            DivisionModel$Division first = (DivisionModel$Division) donors.get(donors.size() - 1);
            if (affordable(fill, from, fuelNeeded(first))) return true;
        }
        return false;
    }

    // A worker may enter another fill while its caller still has hidden donors.
    private static final ThreadLocal<Workspace> free = new ThreadLocal<Workspace>();

    private static Workspace acquire() {
        Workspace w = free.get();
        if (w == null) return new Workspace();
        free.set(w.next);
        w.next = null;
        return w;
    }

    private static final class Workspace {
        Workspace next;
        int[] epoch = new int[0], activeIdx = new int[0], count = new int[0];
        long[] weight = new long[0];
        int curEpoch = 1, activeCount;
        final List<AiLineCoverage290$Sector> near = new ArrayList<AiLineCoverage290$Sector>();
        final List<AiLineCoverage290$Sector> far = new ArrayList<AiLineCoverage290$Sector>();
        Integer[] heldKeys = new Integer[0];
        Object[] heldValues = new Object[0];
        int heldCount;

        void ensureSize(int n) {
            if (n <= epoch.length) return;
            int size = Math.max(n, Math.max(64, epoch.length * 2));
            epoch = Arrays.copyOf(epoch, size);
            activeIdx = Arrays.copyOf(activeIdx, size);
            count = Arrays.copyOf(count, size);
            weight = Arrays.copyOf(weight, size);
        }

        boolean contains(int cell) {
            return cell >= 0 && cell < epoch.length && epoch[cell] == curEpoch;
        }

        void mark(int cell) {
            if (cell < 0 || contains(cell)) return;
            ensureSize(cell + 1);
            epoch[cell] = curEpoch;
            activeIdx[activeCount++] = cell;
        }

        void hold(Integer key, Object value) {
            if (heldCount == heldKeys.length) {
                int size = Math.max(16, heldCount * 2);
                heldKeys = Arrays.copyOf(heldKeys, size);
                heldValues = Arrays.copyOf(heldValues, size);
            }
            heldKeys[heldCount] = key;
            heldValues[heldCount++] = value;
        }

        void release() {
            while (activeCount > 0) {
                int cell = activeIdx[--activeCount];
                count[cell] = 0;
                weight[cell] = 0L;
                // Retire every stamp locally, including before epoch wrap.
                epoch[cell] = 0;
            }
            curEpoch = curEpoch == Integer.MAX_VALUE ? 1 : curEpoch + 1;
            while (heldCount > 0) {
                heldKeys[--heldCount] = null;
                heldValues[heldCount] = null;
            }
            near.clear();
            far.clear();
            next = free.get();
            free.set(this);
        }
    }

    // Index this turn's single-division advances once for all tied sectors.
    private void advancing(AiLineCoverage290$Fill fill, Workspace cells) {
        int n = fill.game.getProvincesSize();
        for (Object item : DivisionRuntime.state(civ).orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order == null || order.created != Game_Calendar.TURN_ID || order.combatSuspended
                    || order.from < 0 || order.from >= n || order.to < 0 || order.to >= n
                    || order.planSource != FrontPreparation399q.AI
                    || order.divisions == null || order.divisions.size() != 1
                    || !assigned.contains(order.divisions.get(0))) continue;
            AiLineCoverage290$Sector s = (AiLineCoverage290$Sector) fill.line.get(order.from);
            if (s != null && s.count == 0 && BattlePlans.enemy(civ, order.to, -1)
                    && !FrontlineRules.enemyAt(FrontlineRules.province(order.to), civ))
                cells.mark(order.from);
        }
    }

    // Prefer a reserve that can follow its own column. Preserve the rotation
    // within each group and leave all other gaps at their original positions.
    private void follow(AiLineCoverage290$Fill fill, List<AiLineCoverage290$Sector> gaps) {
        if (assigned == null || gaps.size() < 2) return;
        Workspace moving = acquire();
        try {
            follow(fill, gaps, moving);
        } finally {
            moving.release();
        }
    }

    private void follow(AiLineCoverage290$Fill fill, List<AiLineCoverage290$Sector> gaps, Workspace moving) {
        List<AiLineCoverage290$Sector> near = moving.near, far = moving.far;
        for (int start = 0, end; start < gaps.size(); start = end) {
            end = start + 1;
            while (end < gaps.size() && gaps.get(end).threat == gaps.get(start).threat) end++;
            if (end == start + 1) continue;
            if (moving.activeCount == 0) {
                advancing(fill, moving);
                if (moving.activeCount < 2) return;
            }
            near.clear();
            far.clear();
            for (int i = start; i < end; i++) {
                AiLineCoverage290$Sector gap = gaps.get(i);
                if (!moving.contains(gap.cell)) continue;
                if (adjacentReserve(fill, gap.cell)) near.add(gap);
                else far.add(gap);
            }
            if (near.isEmpty() || far.isEmpty()) continue;
            int n = 0, f = 0;
            for (int i = start; i < end; i++) {
                if (moving.contains(gaps.get(i).cell))
                    gaps.set(i, n < near.size() ? near.get(n++) : far.get(f++));
            }
        }
    }

    // Cap the entire transferable tail once, before any pass can spend it.
    // Incoming orders cannot replace the stationary source guard.
    private void protectSources(AiLineCoverage290$Fill fill) {
        Workspace stock = acquire();
        try {
            protectSources(fill, stock);
        } finally {
            stock.release();
        }
    }

    private void protectSources(AiLineCoverage290$Fill fill, Workspace stock) {
        int n = fill.game.getProvincesSize();
        for (Object key : fill.donors.keySet()) {
            if (key == null) continue;
            int id = (Integer) key;
            if (id < 0 || id >= n) continue;
            stock.mark(id);
        }
        for (DivisionModel$Division d : army) {
            if (d == null || d.moving || d.men <= 0 || d.marchTarget != 0L
                    || !stock.contains(d.province)) continue;
            stock.count[d.province]++;
            stock.weight[d.province] += Math.max(0, BattleAssessment.weight(d));
        }
        Iterator<?> keys = fill.donors.keySet().iterator();
        while (keys.hasNext()) {
            Integer key = (Integer) keys.next();
            if (key == null || !stock.contains(key)) {
                keys.remove();
                continue;
            }
            int from = key;
            List<?> units = (List<?>) fill.donors.get(key);
            AiLineCoverage290$Sector source = (AiLineCoverage290$Sector) fill.line.get(key);
            int keep = minimum(civ, from, source);
            int stationed = stock.count[from];
            if (stationed <= 0 || units == null || stationed <= keep) {
                keys.remove();
                continue;
            }
            long budget = stock.weight[from] - (source == null ? 0 : source.depth);
            for (int i = units.size() - 1; i >= 0; i--) {
                int weight = BattleAssessment.weight((DivisionModel$Division) units.get(i));
                if (stationed <= keep || weight <= 0 || weight > budget) units.remove(i);
                else {
                    stationed--;
                    budget -= weight;
                }
            }
            if (units.isEmpty()) keys.remove();
        }
    }

    // Hide ineligible origins only for this target. Keep native consumption,
    // path rejection and fuel accounting across all three passes.
    @SuppressWarnings("unchecked")
    private static <V> void reinforce(AiLineCoverage290$Fill fill, Map<Integer, V> donors,
                                  AiLineCoverage290$Sector target, int pass, boolean weak) {
        Workspace held = acquire();
        try {
            Iterator<Map.Entry<Integer, V>> it = donors.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, V> entry = it.next();
                AiLineCoverage290$Sector src = (AiLineCoverage290$Sector) fill.line.get(entry.getKey());
                boolean urgent = src != null && urgent(src.threat, target.threat);
                boolean allow = pass == 0 ? src == null && (weak || (target.threat > 0
                        && target.threat * 20.0 >= 29.0 * AiEmergencyRetreat.threat(
                                fill.country, FrontlineRules.province(entry.getKey()))))
                        : src != null && src.cell != target.cell && (pass == 1 ? urgent : weak);
                if (!allow) {
                    held.hold(entry.getKey(), entry.getValue());
                    it.remove();
                }
            }
            if (!donors.isEmpty()) {
                held.near.add(target);
                fill.route(held.near, pass == 0);
            }
        } finally {
            try {
                for (int i = 0; i < held.heldCount; i++)
                    donors.put(held.heldKeys[i], (V) held.heldValues[i]);
            } finally {
                held.release();
            }
        }
    }

    private static java.lang.ref.WeakReference<Game> scheduleGame;
    private static boolean[] observed, wasAtWar, awake;
    private static long[] lastTerrHash;
    private static int[] lastSeenTurn;

    // Share observations across country workers. Never hold this lock while routing.
    private static synchronized boolean due(Game game, int country, boolean war, long terrHash, int day) {
        if (country <= 0 || country >= game.getCivsSize()) return false;
        if (scheduleGame == null || scheduleGame.get() != game) {
            int n = game.getCivsSize();
            observed = new boolean[n];
            wasAtWar = new boolean[n];
            awake = new boolean[n];
            lastTerrHash = new long[n];
            lastSeenTurn = new int[n];
            scheduleGame = new java.lang.ref.WeakReference<Game>(game);
        } else if (country >= observed.length) {
            int n = Math.max(game.getCivsSize(), observed.length * 2);
            observed = Arrays.copyOf(observed, n);
            wasAtWar = Arrays.copyOf(wasAtWar, n);
            awake = Arrays.copyOf(awake, n);
            lastTerrHash = Arrays.copyOf(lastTerrHash, n);
            lastSeenTurn = Arrays.copyOf(lastSeenTurn, n);
        }
        // A country without a front may never have reached route in peacetime.
        // Let both early and post-order passes run on the day of a surprise.
        boolean known = observed[country] && day >= lastSeenTurn[country];
        awake[country] = (war && !known)
                || (known && (war != wasAtWar[country] || day - lastSeenTurn[country] > 1))
                || (known && (terrHash != lastTerrHash[country]
                        || (day == lastSeenTurn[country] && awake[country])));
        observed[country] = true;
        wasAtWar[country] = war;
        lastTerrHash[country] = terrHash;
        lastSeenTurn[country] = day;
        return awake[country] || ((country + day) & 0x7FFFFFFF) % (war ? 2 : 7) == 0;
    }

    public static void route(AiLineCoverage290$Fill fill, List<AiLineCoverage290$Sector> line) {
        if (RTS.isEnabled()) {
            if (fill == null || line == null) return;
            int country = fill.country;
            Game game = CFG.game;
            if (game == null || country <= 0 || country >= game.getCivsSize()) return;
            Civilization civ = game.getCiv(country);
            if (civ == null) return;
            int numProvinces = civ.getNumOfProvinces();
            long sum = 0L, xor = 0L;
            for (int i = 0; i < numProvinces; i++) {
                long x = civ.getProvinceID(i) + 0x9e3779b97f4a7c15L;
                x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
                x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
                x ^= (x >>> 31);
                sum += x;
                xor ^= x;
            }
            long h = (sum * 31L) ^ xor ^ ((long) numProvinces << 32);
            if (!due(game, country, civ.isAtWar(), h, Clock399s43.dayIndex())) return;
        }
        AiGap399s28 current = context(fill);
        if (current != null && !fill.donors.isEmpty()) {
            current.protectSources(fill);
            // run() has already ranked sectors by threat and rotated ties. One
            // point of depth accepts one fit division, even if badly depleted.
            List<AiLineCoverage290$Sector> gaps = null;
            for (AiLineCoverage290$Sector s : line) {
                if (s.count != 0) continue;
                if (gaps == null) gaps = new ArrayList<AiLineCoverage290$Sector>();
                gaps.add(new AiLineCoverage290$Sector(s.cell, 1, s.threat));
            }
            if (gaps != null) {
                current.follow(fill, gaps);
                AiLineCoverage290$Sector single = null;
                if (gaps.size() == 1) {
                    AiLineCoverage290$Sector gap = gaps.get(0);
                    int depth = current.rearDepth(fill, (AiLineCoverage290$Sector) fill.line.get(gap.cell));
                    if (depth == 0) return;
                    if (current.assigned == null && depth > 1)
                        single = gaps.set(0, new AiLineCoverage290$Sector(gap.cell, depth, gap.threat));
                }
                current.routingRear = current.assigned == null;
                try {
                    fill.route(gaps, true);
                } finally {
                    current.routingRear = false;
                }
                if (single != null) {
                    single.count = gaps.get(0).count;
                    gaps.set(0, single);
                }
                fill.route(gaps, false);
                for (AiLineCoverage290$Sector gap : gaps) {
                    if (gap.count > 0)
                        ((AiLineCoverage290$Sector) fill.line.get(gap.cell)).count = gap.count;
                }
            }
        }
        if (current == null) {
            fill.route(line, false);
            fill.route(line, true);
            return;
        }
        if (current.assigned == null || fill.donors.isEmpty()) return;
        for (AiLineCoverage290$Sector s : line) {
            if (s.count == 0 || s.count * 10L >= s.depth * 9L) continue;
            boolean weak = s.count * 20L < s.depth * 13L;
            int stop = (int) ((s.depth * 9L + 9L) / 10L);
            AiLineCoverage290$Sector target = new AiLineCoverage290$Sector(s.cell, stop, s.threat);
            target.count = s.count;
            for (int pass = 0; pass < 3 && target.count < stop; pass++) {
                if (pass == 2 && !weak) break;
                reinforce(fill, fill.donors, target, pass, weak);
            }
            s.count = target.count;
        }
    }
}
