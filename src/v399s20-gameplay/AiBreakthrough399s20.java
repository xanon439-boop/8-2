package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Evaluate one joint opening before the usual single-origin attack pass. */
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
        for (Iterator<DivisionModel$Division> it = origin.units.iterator(); it.hasNext();) {
            DivisionModel$Division d = it.next();
            if (!ArmyStock399s20.ready(d)) it.remove();
            else if (guard == null || d.entrenchment > guard.entrenchment) guard = d;
        }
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

        Wave best = null;
        int checked = 0;
        double need = GrowthRules292.aiMain();
        double budget = 0.0;
        for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
            if (entry.getValue().size() < 2) continue;
            if (++checked > MAX_TARGETS) break;
            if (checked == 1) {
                AiSupplyConfig399s13.ensureLoaded();
                budget = DivisionAi.budget(civ);
                if (!Double.isFinite(budget)) budget = 0.0;
            }
            // Give each direction a first unit before a large stack can use
            // the entire budget. Only enlarge an understrength wave.
            int previous = 0;
            for (int depth = 1; depth <= MAX_PER_ORIGIN; depth++) {
                Wave wave = new Wave(civ, entry.getKey(), budget);
                for (Origin origin : entry.getValue()) wave.include(world, origin, depth);
                if (wave.stationed.size() < 2 || wave.ids.size() <= previous) break;
                previous = wave.ids.size();
                double ratio = DivisionAi.organizationRatio(civ, wave.forces, wave.to);
                if (!Double.isFinite(ratio) || ratio < need) continue;
                wave.score += ratio + new AiAssault288$Target(civ, wave.to).score;
                if (best == null || wave.score > best.score) best = wave;
                break;
            }
        }
        if (best == null || !best.selectOrigins(state, need)) return 0;

        // coordinated rechecks the actual participants and cancels the whole
        // batch on a rejected order. Only successful orders append to this list.
        int start = state.orders.size();
        int issued = BattlePlans.coordinated(civ, best.to, best.stationed.keySet(),
                best.ids, best.stationed, need);
        for (int i = 0; i < issued; i++) {
            DivisionModel$Order order = (DivisionModel$Order) state.orders.get(start + i);
            AiSupplyPlanner399s13.recordAssaultOrder(order.from, order.to, order.divisions.size());
        }
        if (issued > 0 && best.deferred != null) {
            // Do not immediately resubmit the unaffordable legs in the regular pass.
            for (Iterator<DivisionModel$Division> it = available.iterator(); it.hasNext();) {
                if (best.deferred.contains(it.next().province)) it.remove();
            }
        }
        return issued;
    }

    private static final class Wave {
        final int civ, to;
        final Set<Long> ids = new HashSet<Long>();
        final Map<Integer, Integer> stationed = new LinkedHashMap<Integer, Integer>();
        final List<DivisionCombat$Force> forces;
        Set<Integer> deferred;
        double fuel, width, score;
        long incoming;

        @SuppressWarnings("unchecked")
        Wave(int civ, int to, double budget) {
            this.civ = civ;
            this.to = to;
            forces = DivisionAi.queuedForces(civ, to);
            width = CombatWidth.total(forces);
            fuel = budget;
        }

        // Only the winning target needs a stock forecast. At most four origins
        // produce six pairs. Keep each origin's already screened group intact.
        boolean selectOrigins(DivisionModel$State state, double need) {
            if (stationed.size() <= 2) return true;
            double[] stock = ArmyStock399s20.openingStock(civ, state);
            if (ArmyStock399s20.fits(state, ids, stock)) return true;

            List<Integer> origins = new ArrayList<Integer>(stationed.keySet());
            for (int i = 0; i < origins.size(); i++) {
                pairs:
                for (int j = i + 1; j < origins.size(); j++) {
                    int a = origins.get(i), b = origins.get(j);
                    Set<Long> pair = new HashSet<Long>();
                    List<DivisionCombat$Force> subset = new ArrayList<DivisionCombat$Force>();
                    for (DivisionCombat$Force f : forces) {
                        if (f.c == civ && ids.contains(f.d.id)) {
                            if (f.d.province != a && f.d.province != b) continue;
                            if (!CombatWidth.canJoin(subset, f, to)) continue pairs;
                            pair.add(f.d.id);
                        }
                        subset.add(f);
                    }
                    if (!ArmyStock399s20.fits(state, pair, stock)) continue;
                    double ratio = DivisionAi.organizationRatio(civ, subset, to);
                    if (!Double.isFinite(ratio) || ratio < need) continue;
                    deferred = new HashSet<Integer>(origins);
                    deferred.remove(a);
                    deferred.remove(b);
                    stationed.keySet().removeAll(deferred);
                    ids.retainAll(pair);
                    return true;
                }
            }
            return false;
        }

        void include(DivisionRuntime$World world, Origin origin, int depth) {
            int from = origin.id;
            int limit = depth;
            boolean access = DivisionLogistics.access(world, from);
            int potential = Math.max(1, CombatWidth.potentialWidth(civ, from, to));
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
