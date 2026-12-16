package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Choose the main effort, pin remaining defended sectors, then run ordinary assaults. */
public final class AiBreakthrough399s20 {
    private AiBreakthrough399s20() {}

    private static final int MAX_TARGETS = 12;
    private static final int MAX_ORIGINS = 4;
    private static final int MAX_PER_ORIGIN = 3;
    private static final double EPS = 1.0e-7;

    // The ordinary scorer runs inside AiAssault288, which checks individual
    // legs only. Limit suppression to sectors covered during this invocation.
    private static final ThreadLocal<Set<Integer>> covered = new ThreadLocal<Set<Integer>>();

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
        if (issued == 0 || available.isEmpty()) return issued + AiAssault288.attack(civ, available);
        List<?> orders = DivisionRuntime.state(civ).orders;
        Set<Integer> sent = new HashSet<Integer>();
        for (int i = orders.size() - issued; i < orders.size(); i++)
            sent.add(((DivisionModel$Order) orders.get(i)).to);
        Set<Integer> previous = covered.get();
        covered.set(sent);
        try {
            return issued + AiAssault288.attack(civ, available);
        } finally {
            if (previous == null) covered.remove();
            else covered.set(previous);
        }
    }

    // AiAssault288 groups one origin's divisions before recording any of its
    // orders. Reject a full destination while the unit can still pick another.
    public static double evaluateAssault399s23(int civ, int to, int from, double unit, double booked,
                                               double potential, double base,
                                               Map<Integer, AiAssault288$Batch> batches) {
        Set<Integer> sent = covered.get();
        if (sent != null && sent.contains(to)) return Double.NEGATIVE_INFINITY;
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
        int stationed, sectors;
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
                if (origins.add(origin)) origin.sectors++;
            }
        }

        if (targets.isEmpty()) return 0;
        AiSupplyConfig399s13.ensureLoaded();
        // No order is issued until the search (including openRoute) is over.
        // Keep the raw value for potential widths. Only Wave sanitizes its fuel.
        double budget = DivisionAi.budget(civ);
        double need = GrowthRules292.aiMain();
        Wave best = null;
        // Keep the main search bounded once a usable opening exists. If the
        // first twelve are all blocked, continue to the first possible attack.
        for (int pass = 0; pass < 2; pass++) {
            int checked = 0;
            for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
                Set<Origin> origins = entry.getValue();
                if ((origins.size() > 1) != (pass == 0)) continue;
                if (++checked > MAX_TARGETS && best != null) break;
                Wave wave = evaluate(civ, entry.getKey(), origins, world, budget, need);
                if (wave != null && wave.preferredTo(best, need)) best = wave;
            }
            if (best != null && best.ratio >= need && best.stationed.size() > 1) break;
        }
        if (best == null) return 0;

        Wave open = null;
        if (best.stationed.size() == 1 && best.ratio < need) {
            // A clear advance from the same post still beats a losing solo attack.
            Origin origin = posts.get(best.stationed.keySet().iterator().next());
            open = openRoute(civ, origin, world, booked, budget, need);
        }
        // Rank full-strength attacks first. Only the winning route can lend
        // troops, and only while it still clears the main attack threshold.
        if (open != null) open = share(open, targets, posts, world, budget, need);
        else if (best.ratio >= need) best = share(best, targets, posts, world, budget, need);
        // Existing orders have already been excluded from targets and openRoute.
        // Only newly covered sectors should suppress an ordinary follow-up.
        booked.clear();
        int issued = open == null ? 0 : send(civ, open, posts, booked, ordered);
        if (issued == 0) issued = send(civ, best, posts, booked, ordered);
        if (issued == 0) return 0;
        issued += pinFront399s25(civ, targets, posts, world, booked, ordered, need);

        // Skip another full width/budget computation at posts with nothing left
        // to attack. Keep the original roster order for ordinary destinations.
        int kept = 0;
        int last = -1;
        boolean useful = false;
        for (int i = 0; i < available.size(); i++) {
            DivisionModel$Division d = available.get(i);
            if (ordered.contains(d.id)) continue;
            if (last != d.province) {
                last = d.province;
                Province p = FrontlineRules.province(last);
                useful = false;
                for (int j = 0; j < p.getNeighboringProvincesSize(); j++) {
                    int to = p.getNeighboringProvinces(j);
                    if (!booked.contains(to) && BattlePlans.enemy(civ, to, -1)) {
                        useful = true;
                        break;
                    }
                }
            }
            if (!useful) continue;
            if (kept != i) available.set(kept, d);
            kept++;
        }
        if (kept < available.size()) available.subList(kept, available.size()).clear();
        return issued;
    }

    private static Wave share(Wave main, Map<Integer, Set<Origin>> targets, Map<Integer, Origin> posts,
                              DivisionRuntime$World world, double budget, double need) {
        // No extra search on independent fronts or one-division attack legs.
        if (main.ids.size() <= main.stationed.size()) return main;
        boolean shared = false;
        int own = targets.containsKey(main.to) ? 1 : 0;
        for (int from : main.stationed.keySet())
            if (posts.get(from).sectors > own) shared = true;
        if (!shared) return main;

        // Dry runs only. Never write supply reservations or issue orders here.
        Set<Long> earmarked = new HashSet<Long>();
        Map<Integer, Long> incoming = new LinkedHashMap<Integer, Long>();
        double spent = 0.0;
        WidthBatch399s24 mainWidths = null;
        boolean supply = AiSupplyConfig399s13.enabled && AiSupplyConfig399s13.assaultEnabled;
        for (int group = 0; group < 2; group++) {
            nextTarget:
            for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
                int to = entry.getKey();
                Set<Origin> origins = entry.getValue();
                if (to == main.to || (origins.size() == 1) != (group == 0)) continue;
                boolean adjacent = false;
                for (Origin origin : origins)
                    if (main.stationed.containsKey(origin.id)) adjacent = true;
                if (!adjacent) continue;
                WidthBatch399s24 widths = new WidthBatch399s24(main.civ, to, origins.size(), budget);
                // Prefer any available local division over detaching one from
                // the main effort. At most one reservation per destination.
                for (int pass = 0; pass < 2; pass++) {
                    int index = -1;
                    for (Origin origin : origins) {
                        index++;
                        Wave candidate = main;
                        if (pass == 1) {
                            if (!main.stationed.containsKey(origin.id)) continue;
                            if (mainWidths == null)
                                mainWidths = new WidthBatch399s24(main.civ, main.to, main.stationed.size(), budget);
                            candidate = detach(main, origin, posts, world, mainWidths, budget, need);
                            if (candidate == null) continue;
                        }
                        Origin spare = new Origin(origin.id);
                        for (DivisionModel$Division d : origin.units)
                            if (!candidate.ids.contains(d.id) && !earmarked.contains(d.id)) spare.units.add(d);
                        if (spare.units.isEmpty()) continue;

                        double fuel = candidate.fuel - spent;
                        if (fuel < -EPS) continue;
                        Wave pin = new Wave(main.civ, to, fuel, widths);
                        int node = 0;
                        long prior = 0;
                        if (supply) {
                            if (AiSupplyBudget399s13.sameNode(main.to, to)) pin.incoming = candidate.incoming;
                            node = AiSupplyBudget399s13.nodeId(to);
                            Long reserved = incoming.get(node);
                            if (reserved != null) prior = reserved;
                            pin.incoming += prior;
                        }
                        long before = pin.incoming;
                        pin.include(world, spare, 1, widths, index);
                        if (pin.ids.isEmpty()) continue;
                        double ratio = DivisionAi.organizationRatio(main.civ, pin.forces, to);
                        if (!Double.isFinite(ratio) || ratio < 0.0) continue;
                        earmarked.addAll(pin.ids);
                        if (supply) incoming.put(node, prior + pin.incoming - before);
                        spent += fuel - pin.fuel;
                        main = candidate;
                        if (main.ids.size() <= main.stationed.size()) return main;
                        continue nextTarget;
                    }
                }
            }
        }
        return main;
    }

    // Remove just the last participant of one leg. Retain every direction
    // and recheck the exact remaining roster against width, fuel and odds.
    private static Wave detach(Wave main, Origin source, Map<Integer, Origin> posts,
                               DivisionRuntime$World world, WidthBatch399s24 widths,
                               double budget, double need) {
        Wave reduced = new Wave(main.civ, main.to, budget, widths);
        int index = 0;
        for (int from : main.stationed.keySet()) {
            Origin selected = new Origin(from);
            Origin post = posts.get(from);
            selected.stationed = post.stationed;
            for (DivisionModel$Division d : post.units)
                if (main.ids.contains(d.id)) selected.units.add(d);
            if (post == source) {
                if (selected.units.size() <= 1) return null;
                selected.units.remove(selected.units.size() - 1);
            }
            reduced.include(world, selected, selected.units.size(), widths, index++);
        }
        if (reduced.ids.size() != main.ids.size() - 1) return null;
        reduced.ratio = DivisionAi.organizationRatio(main.civ, reduced.forces, main.to);
        return Double.isFinite(reduced.ratio) && reduced.ratio >= need ? reduced : null;
    }

    // Native coordinated issue owns rollback of this wave alone. Neither a
    // refused leg nor a filtered-out ID may consume troops, fuel or supply.
    private static int send(int civ, Wave wave, Map<Integer, Origin> posts,
                            Set<Integer> booked, Set<Long> ordered) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        int start = state.orders.size();
        if (wave.stationed.size() == 1) {
            int from = wave.stationed.keySet().iterator().next();
            BattlePlans.issue(civ, from, wave.to, new ArrayList<Long>(wave.ids));
        } else {
            BattlePlans.coordinated(civ, wave.to, wave.stationed.keySet(),
                    wave.ids, wave.stationed, 0.0);
        }
        for (int i = start; i < state.orders.size(); i++) {
            DivisionModel$Order order = (DivisionModel$Order) state.orders.get(i);
            AiSupplyPlanner399s13.recordAssaultOrder(order.from, order.to, order.divisions.size());
            booked.add(order.to);
            for (Object id : order.divisions) ordered.add((Long) id);
            Origin origin = posts.get(order.from);
            origin.stationed -= order.divisions.size();
            int kept = 0;
            for (int j = 0; j < origin.units.size(); j++) {
                DivisionModel$Division d = origin.units.get(j);
                if (ordered.contains(d.id)) continue;
                if (kept != j) origin.units.set(kept, d);
                kept++;
            }
            origin.units.subList(kept, origin.units.size()).clear();
        }
        return state.orders.size() - start;
    }

    private static int pinFront399s25(int civ, Map<Integer, Set<Origin>> targets,
                                      Map<Integer, Origin> posts, DivisionRuntime$World world,
                                      Set<Integer> booked, Set<Long> ordered, double need) {
        int issued = 0;
        // Recount after the main advance. Visit single-source bottlenecks
        // before shared sectors, retaining insertion order within each group.
        List<Integer> sequence = new ArrayList<Integer>();
        List<Integer> joint = new ArrayList<Integer>();
        for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
            int to = entry.getKey();
            int count = 0;
            for (Origin origin : entry.getValue()) {
                if (booked.contains(to)) origin.sectors--;
                else if (!origin.units.isEmpty()) count++;
            }
            if (count == 1) sequence.add(to);
            else if (count > 1) joint.add(to);
        }
        sequence.addAll(joint);
        for (int to : sequence) {
            Set<Origin> origins = targets.get(to);
            for (Origin origin : origins) origin.sectors--;
            double budget = DivisionAi.budget(civ);
            WidthBatch399s24 widths = new WidthBatch399s24(civ, to, origins.size(), budget);
            Wave wave = new Wave(civ, to, budget, widths);
            // Two spare posts may pin together. If every post also needs
            // its troops elsewhere, borrow only one division for this target.
            for (int pass = 0; pass < 2 && wave.ids.isEmpty(); pass++) {
                int limit = pass == 0 ? 2 : 1;
                int index = 0;
                for (Origin origin : origins) {
                    if (!origin.units.isEmpty() && (origin.units.size() > origin.sectors) == (pass == 0))
                        wave.include(world, origin, 1, widths, index);
                    if (wave.ids.size() >= limit) break;
                    index++;
                }
            }
            if (wave.ids.isEmpty()) continue;
            wave.ratio = DivisionAi.organizationRatio(civ, wave.forces, to);
            if (!Double.isFinite(wave.ratio) || wave.ratio < 0.0) continue;
            // A second division from the same post is worthwhile if it can
            // turn the pin into a favorable attack without taking a neighbor's share.
            if (wave.ids.size() == 1 && wave.ratio < need && origins.size() == 1) {
                Origin origin = origins.iterator().next();
                if (origin.units.size() > origin.sectors + 1) {
                    Wave pair = new Wave(civ, to, budget, widths);
                    pair.include(world, origin, 2, widths, 0);
                    if (pair.ids.size() == 2) {
                        double ratio = DivisionAi.organizationRatio(civ, pair.forces, to);
                        if (Double.isFinite(ratio) && ratio >= need) wave = pair;
                    }
                }
            }
            issued += send(civ, wave, posts, booked, ordered);
        }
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
            for (Origin origin : origins) {
                wave.include(world, origin, joint ? depth : origin.units.size(), widths, index++);
                if (index == MAX_ORIGINS) break;
            }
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
