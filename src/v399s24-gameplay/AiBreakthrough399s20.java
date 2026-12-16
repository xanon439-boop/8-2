package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Choose one defended opening before the usual single-origin attack pass. */
public final class AiBreakthrough399s20 {
    private AiBreakthrough399s20() {}

    private static final int MAX_TARGETS = 12;
    private static final int MAX_ORIGINS = 4;
    private static final int MAX_PER_ORIGIN = 3;
    private static final double EPS = 1.0e-7;

    public static int attack(int civ, List<DivisionModel$Division> attackers) {
        int issued = 0;
        List<DivisionModel$Division> available = attackers;
        // AiFront has already removed all protected units.
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        if (attackers != null && !attackers.isEmpty() && AiWarfareConfig399s11.landEnabled
                && WarfareNavalConfig399s14.landEnabled && !ArmyTransit.onMission()
                && DivisionAi.enabled(civ) && !AiWarfareConfig399s11.isHumanCiv(civ)
                && CFG.game.getCiv(civ).isAtWar() && PlanOrders.issuing398u() == null) {
            available = new ArrayList<DivisionModel$Division>(attackers.size());
            issued = coordinate(civ, attackers, available);
        }
        // The original pass reads the updated fuel budget, booked widths, IDs and legs.
        return issued + AiAssault288.attack(civ, available);
    }

    // AiAssault288 groups one origin's divisions before recording any of its
    // orders. Reject a full destination while the unit can still pick another.
    public static double evaluateAssault399s23(int civ, int to, int from, double unit, double booked,
                                               double potential, double base,
                                               Map<Integer, AiAssault288$Batch> batches) {
        AiSupplyConfig399s13.ensureLoaded();
        double score = AiSupplyPlanner399s13.evaluateAssaultTarget(
                civ, to, from, unit, booked, potential, base);
        if (!AiSupplyConfig399s13.enabled || !AiSupplyConfig399s13.assaultEnabled
                || !Double.isFinite(score)) return score;
        // The original scorer returns the base score for zero booked width.
        if (booked + unit > Math.max(1.0, potential) * AiSupplyConfig399s13.assaultHardWidthMult)
            return Double.NEGATIVE_INFINITY;
        long incoming = 0L;
        if (!AiSupplyBudget399s13.sameNode(from, to)) {
            long count = 1L;
            // Only adjacent destinations already selected at this post. Earlier
            // origins are in projectedRatio, and all batches here share one source.
            if (!batches.isEmpty()) {
                int node = AiSupplyBudget399s13.nodeId(to);
                for (AiAssault288$Batch batch : batches.values()) {
                    if (AiSupplyBudget399s13.nodeId(batch.target.id) == node)
                        count += batch.ids.size();
                }
            }
            incoming = count * Math.max(1, AiSupplyConfig399s13.defaultDivisionTroops);
        }
        return AiSupplyBudget399s13.projectedRatio(to, incoming) > AiSupplyConfig399s13.assaultHardSupplyRatio
                ? Double.NEGATIVE_INFINITY : score;
    }

    private static final class Origin {
        final int id;
        int stationed;
        final List<DivisionModel$Division> units = new ArrayList<DivisionModel$Division>();

        Origin(int id) {
            this.id = id;
        }
    }

    // Both passes must leave the same guards behind. The second pass can
    // otherwise use a different edge, or follow an already successful attack.
    private static boolean prepare(int civ, Origin origin, List<DivisionModel$Division> available) {
        if (origin.units.isEmpty()) return false;
        Province p = FrontlineRules.province(origin.id);
        boolean home = p.getCivID() == civ;
        boolean keep = home && (p.getIsCapital() || p.getLevelOfPort() > 0 || p.getLevelOfFort() > 0
                || CFG.game.getCiv(civ).getCapitalProvinceID() == origin.id);
        boolean front = false;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int to = p.getNeighboringProvinces(i);
            if (!BattlePlans.enemy(civ, to, -1)) continue;
            front = true;
            if (!home || keep) break;
            // Includes troops of other hostile countries on the neighboring land.
            if (!DivisionRuntime.onlyThreat(civ, origin.id, to)) keep = true;
        }
        if (!front) return false;

        DivisionModel$Division guard = null;
        int kept = 0;
        for (int i = 0; i < origin.units.size(); i++) {
            DivisionModel$Division d = origin.units.get(i);
            if (!ArmyStock399s20.ready(d)) continue;
            if (kept != i) origin.units.set(kept, d);
            kept++;
            if (guard == null || d.entrenchment > guard.entrenchment) guard = d;
        }
        if (kept < origin.units.size()) origin.units.subList(kept, origin.units.size()).clear();
        // An existing garrison or an under-equipped unit can already cover this post.
        if (keep && origin.stationed == origin.units.size()) origin.units.remove(guard);
        available.addAll(origin.units);
        return home && !origin.units.isEmpty();
    }

    private static int coordinate(int civ, List<DivisionModel$Division> attackers,
                                  List<DivisionModel$Division> available) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        Set<Long> allowed = new HashSet<Long>();
        for (DivisionModel$Division d : attackers) {
            if (d != null) allowed.add(d.id);
        }
        Set<Integer> booked = new HashSet<Integer>();
        Set<Long> ordered = new HashSet<Long>();
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            booked.add(order.to);
            for (Object id : order.divisions) ordered.add((Long) id);
        }

        // Count actual stationary defenders, including guards. Only the incoming
        // whitelist may contribute IDs to an order. Keep the model's unit order.
        Map<Integer, Origin> posts = new LinkedHashMap<Integer, Origin>();
        for (Object item : state.divisions) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d == null || d.template == null || d.retreatTurn == Game_Calendar.TURN_ID
                    || d.ferryCoast != 0 || d.staged180 != 0L || d.stagingRoute180 != 0L
                    || d.retreatLanding != 0L || ordered.contains(d.id)
                    || !BattlePlans.ready(civ, d, false) || !BattlePlans.land(d.province)) continue;
            Origin origin = posts.get(d.province);
            if (origin == null) {
                origin = new Origin(d.province);
                posts.put(d.province, origin);
            }
            origin.stationed++;
            if (allowed.contains(d.id) && AiAssault288.ready(civ, d)) origin.units.add(d);
        }

        DivisionRuntime$World world = new DivisionRuntime$World(civ);
        Map<Integer, Set<Origin>> targets = new LinkedHashMap<Integer, Set<Origin>>();
        for (Origin origin : posts.values()) {
            if (!prepare(civ, origin, available)) continue;
            Province p = FrontlineRules.province(origin.id);
            for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
                int to = p.getNeighboringProvinces(i);
                if (booked.contains(to) || !BattlePlans.enemy(civ, to, -1)
                        || !FrontlineRules.enemyAt(FrontlineRules.province(to), civ)
                        || !BattlePlans.openLandEdge399q(civ, origin.id, to)
                        || !world.moveAllowed(origin.id, to)) continue;
                Set<Origin> origins = targets.get(to);
                if (origins == null) {
                    origins = new LinkedHashSet<Origin>();
                    targets.put(to, origins);
                }
                if (origins.size() < MAX_ORIGINS) origins.add(origin);
            }
        }

        if (targets.isEmpty()) return 0;
        AiSupplyConfig399s13.ensureLoaded();
        // No order is issued until the search (including openRoute) is over.
        // Keep the raw value for potential widths. Only Wave sanitizes its fuel.
        double budget = DivisionAi.budget(civ);
        double need = GrowthRules292.aiMain();
        Wave best = null;
        // Keep the full joint search. Only spend a second bounded pass on single
        // origins when no favorable joint opening was found.
        for (int pass = 0; pass < 2; pass++) {
            int checked = 0;
            for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
                Set<Origin> origins = entry.getValue();
                if ((origins.size() > 1) != (pass == 0)) continue;
                if (++checked > MAX_TARGETS) break;
                Wave wave = evaluate(civ, entry.getKey(), origins, world, budget, need);
                if (wave != null && wave.preferredTo(best, need)) best = wave;
            }
            if (best != null && best.ratio >= need && best.stationed.size() > 1) break;
        }
        if (best == null) return 0;

        // Use the native issuers for revalidation and coordinated rollback. Count
        // and reserve only real orders, including any last-minute roster filtering.
        int start = state.orders.size();
        int issued;
        if (best.stationed.size() == 1) {
            int from = best.stationed.keySet().iterator().next();
            // Preserve an easy advance from this same post ahead of a losing solo attack.
            // issue also checks Pace. If the advance is refused, the defended route remains.
            Wave open = best.ratio < need
                    ? openRoute(civ, posts.get(from), world, booked, budget, need) : null;
            boolean sent = open != null && BattlePlans.issue(civ, from, open.to, new ArrayList<Long>(open.ids));
            if (!sent) sent = BattlePlans.issue(civ, from, best.to, new ArrayList<Long>(best.ids));
            issued = sent ? 1 : 0;
        } else {
            issued = BattlePlans.coordinated(civ, best.to, best.stationed.keySet(),
                    best.ids, best.stationed, 0.0);
        }
        if (issued == 0) return 0;
        for (int i = 0; i < issued; i++) {
            DivisionModel$Order order = (DivisionModel$Order) state.orders.get(start + i);
            AiSupplyPlanner399s13.recordAssaultOrder(order.from, order.to, order.divisions.size());
            for (Object id : order.divisions) ordered.add((Long) id);
        }
        int kept = 0;
        for (int i = 0; i < available.size(); i++) {
            DivisionModel$Division d = available.get(i);
            if (ordered.contains(d.id)) continue;
            if (kept != i) available.set(kept, d);
            kept++;
        }
        if (kept < available.size()) available.subList(kept, available.size()).clear();
        return issued;
    }

    private static Wave openRoute(int civ, Origin origin, DivisionRuntime$World world, Set<Integer> booked,
                                  double budget, double need) {
        Province p = FrontlineRules.province(origin.id);
        Wave best = null;
        int checked = 0;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int to = p.getNeighboringProvinces(i);
            if (booked.contains(to) || !BattlePlans.enemy(civ, to, -1)
                    || FrontlineRules.enemyAt(FrontlineRules.province(to), civ)
                    || !BattlePlans.openLandEdge399q(civ, origin.id, to)
                    || !world.moveAllowed(origin.id, to)) continue;
            if (++checked > MAX_TARGETS) break;
            Wave wave = evaluate(civ, to, Collections.singleton(origin), world, budget, need);
            if (wave != null && wave.ratio >= need && wave.preferredTo(best, need)) best = wave;
        }
        return best;
    }

    private static Wave evaluate(int civ, int to, Set<Origin> origins, DivisionRuntime$World world,
                                 double budget, double need) {
        // Single origins get one full batch, as in the ordinary assault pass. For
        // joint attacks, give each direction a chance before adding more depth.
        boolean joint = origins.size() > 1;
        WidthBatch399s24 widths = new WidthBatch399s24(civ, to, origins.size(), budget);
        Wave candidate = null;
        int previous = 0;
        for (int depth = 1; depth <= (joint ? MAX_PER_ORIGIN : 1); depth++) {
            Wave wave = new Wave(civ, to, budget, widths);
            int index = 0;
            for (Origin origin : origins)
                wave.include(world, origin, joint ? depth : origin.units.size(), widths, index++);
            if (wave.ids.size() <= previous) break;
            if (candidate != null && candidate.stationed.size() > 1 && wave.stationed.size() == 1) break;
            previous = wave.ids.size();
            wave.ratio = DivisionAi.organizationRatio(civ, wave.forces, to);
            if (!Double.isFinite(wave.ratio) || wave.ratio < 0.0) continue;
            candidate = wave;
            if (wave.ratio >= need) break;
        }
        if (candidate == null) return null;
        candidate.score += candidate.ratio + new AiAssault288$Target(civ, to).score;
        return Double.isFinite(candidate.score) ? candidate : null;
    }

    private static final class Wave {
        final int civ, to;
        final Set<Long> ids = new LinkedHashSet<Long>();
        final Map<Integer, Integer> stationed = new LinkedHashMap<Integer, Integer>();
        final List<DivisionCombat$Force> forces;
        double fuel, width, score, ratio;
        long incoming;

        Wave(int civ, int to, double budget, WidthBatch399s24 widths) {
            this.civ = civ;
            this.to = to;
            forces = widths.copyQueued();
            width = widths.booked;
            fuel = Double.isFinite(budget) ? budget : 0.0;
        }

        boolean preferredTo(Wave other, double need) {
            if (other == null) return true;
            if ((ratio >= need) != (other.ratio >= need)) return ratio >= need;
            if (ratio >= need && (stationed.size() > 1) != (other.stationed.size() > 1))
                return stationed.size() > 1;
            return score > other.score;
        }

        void include(DivisionRuntime$World world, Origin origin, int depth, WidthBatch399s24 widths, int index) {
            int from = origin.id;
            int limit = depth;
            boolean access = DivisionLogistics.access(world, from);
            int potential = widths.width(index, from);
            boolean supply = AiSupplyConfig399s13.enabled && AiSupplyConfig399s13.assaultEnabled;
            long extra = supply && !AiSupplyBudget399s13.sameNode(from, to)
                    ? Math.max(1, AiSupplyConfig399s13.defaultDivisionTroops) : 0L;
            for (DivisionModel$Division d : origin.units) {
                double cost = Command375.marchCost(d, civ);
                double carried = DivisionLogistics.carried(d);
                if (!Double.isFinite(cost) || cost < 0.0 || !Double.isFinite(carried)) continue;
                cost = Math.max(0.0, cost - Math.max(0.0, carried));
                if (cost > EPS && (!access || cost > fuel + EPS)) continue;
                double unit = CombatWidth.unit(d);
                if (!Double.isFinite(unit) || unit <= 0.0) continue;
                // The s13 scorer skips hard limits for the first unit on an empty front.
                if (supply && width + unit > potential * (double) AiSupplyConfig399s13.assaultHardWidthMult)
                    continue;
                DivisionCombat$Force force = new DivisionCombat$Force(civ, d);
                if (!CombatWidth.canJoin(forces, force, to)) continue;
                double adjustment = AiSupplyPlanner399s13.evaluateAssaultTarget(
                        civ, to, from, unit, width, potential, 0.0);
                if (!Double.isFinite(adjustment)) continue;
                // Before the batch commits, earlier legs have no reservations yet.
                if (supply && AiSupplyBudget399s13.projectedRatio(to, incoming + extra)
                        > AiSupplyConfig399s13.assaultHardSupplyRatio) continue;
                if (!ids.add(d.id)) continue;
                stationed.put(from, origin.stationed);
                forces.add(force);
                score += adjustment;
                width += unit;
                incoming += extra;
                fuel = Math.max(0.0, fuel - cost);
                if (--limit == 0) break;
            }
        }
    }
}
