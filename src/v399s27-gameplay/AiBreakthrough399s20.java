package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Arrays;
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
    // Only an adjacent diversion may accept worse odds than a main attack.
    private static final double PIN_ODDS = 0.60;
    private static final double POCKET_FLOOR = 0.85;
    private static final double EPS = 1.0e-7;

    // The ordinary scorer runs inside AiAssault288, which checks individual
    // legs only. Limit suppression to sectors covered during this invocation.
    private static final ThreadLocal<Set<Integer>> covered = new ThreadLocal<Set<Integer>>();

    private static final ThreadLocal<Fronts> workspace = new ThreadLocal<Fronts>();
    private static Object lastGame;
    private static byte[] wasAtWar = new byte[0];
    private static long[] lastTerrHash = new long[0];
    private static int[] lastObservedWarTurn = new int[0];

    private static synchronized void observePeace(Object game, int civ) {
        if (game == lastGame && civ >= 0 && civ < wasAtWar.length) wasAtWar[civ] = 0;
    }

    private static synchronized boolean observeWar(Object game, int civ, int turn, long hash) {
        if (lastGame != game) {
            lastGame = game;
            Arrays.fill(wasAtWar, (byte) 0);
        }
        if (civ >= wasAtWar.length) {
            int size = Math.max(civ + 1, 2 * wasAtWar.length + 16);
            wasAtWar = Arrays.copyOf(wasAtWar, size);
            lastTerrHash = Arrays.copyOf(lastTerrHash, size);
            lastObservedWarTurn = Arrays.copyOf(lastObservedWarTurn, size);
        }
        boolean wake = wasAtWar[civ] == 0 || turn - lastObservedWarTurn[civ] > 1
                || lastTerrHash[civ] != hash;
        wasAtWar[civ] = 1;
        lastObservedWarTurn[civ] = turn;
        lastTerrHash[civ] = hash;
        return wake;
    }

    public static int attack(int civ, List<DivisionModel$Division> attackers) {
        int issued = 0;
        List<DivisionModel$Division> available = attackers;
        // AiFront has already removed all protected units.
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        Game game = CFG.game;
        Civilization country = game != null && civ > 0 && civ < game.getCivsSize() ? game.getCiv(civ) : null;
        boolean war = country != null && country.isAtWar();
        if (!war) observePeace(game, civ);
        if (attackers != null && !attackers.isEmpty() && AiWarfareConfig399s11.landEnabled
                && WarfareNavalConfig399s14.landEnabled && !ArmyTransit.onMission()
                && DivisionAi.enabled(civ) && !AiWarfareConfig399s11.isHumanCiv(civ)
                && war && PlanOrders.issuing398u() == null) {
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
        if ((sent != null && sent.contains(to)) || OffensiveGuard399s27.blocked(civ, to)) return Double.NEGATIVE_INFINITY;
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

    // One snapshot per coordinate call. Walk only land cells touching the
    // opposing side, including quiet sectors and posts with protected guards.
    private static final class Fronts {
        int civ, epoch, curEpoch;
        int[] sideEpoch = new int[0], factorEpoch, pocketEpoch, seenEpoch, cells, axes;
        byte[] sides, pockets;
        double[] factors;
        double[] thresholds = new double[0];
        double staticThreshold = Double.NaN;

        void scoreThresholds(Set<Integer> targets, final double need) {
            int count = targets.size();
            final double[] parallelOut = new double[count];
            final double[] input = new double[count];
            final boolean[] flags = new boolean[count];
            int index = 0;
            boolean hasPocket = false;
            for (int to : targets) {
                flags[index] = pocket(to);
                if (flags[index]) hasPocket = true;
                else input[index] = factor(to);
                index++;
            }
            final double limit = hasPocket ? GrowthRules292.aiPocket() : 0.0;
            ClausewitzEngine399s50.parallelFor(count, 8, new ClausewitzEngine399s50.RangeTask() {
                public void run(int start, int end) {
                    for (int i = start; i < end; i++) {
                        parallelOut[i] = flags[i]
                                ? Math.max(POCKET_FLOOR, Math.min(need, limit))
                                : Math.max(0.95, need * input[i]);
                    }
                }
            });
            thresholds = parallelOut;
        }
        final int[][] groups = new int[5][];
        final int[] sizes = new int[5];
        final ArmyStats399s26 stats = new ArmyStats399s26();
        final List<DivisionCombat$Force> defenders = new ArrayList<DivisionCombat$Force>();
        final Map<Integer, Set<Long>> counted = new LinkedHashMap<Integer, Set<Long>>();

        void ensureSize(int n) {
            if (sideEpoch.length >= n) return;
            sideEpoch = new int[n];
            factorEpoch = new int[n];
            pocketEpoch = new int[n];
            seenEpoch = new int[n];
            cells = new int[n];
            axes = new int[n];
            sides = new byte[n];
            pockets = new byte[n];
            factors = new double[n];
            for (int i = 0; i < groups.length; i++) groups[i] = new int[n];
        }

        void begin(int country) {
            civ = country;
            ensureSize(CFG.game.getProvincesSize());
            if (++epoch <= 0) {
                Arrays.fill(sideEpoch, 0);
                Arrays.fill(factorEpoch, 0);
                Arrays.fill(pocketEpoch, 0);
                epoch = 1;
            }
        }

        boolean pocket(int id) {
            return pocketEpoch[id] == epoch && pockets[id] != 0;
        }

        private int side(int id) {
            Province p = FrontlineRules.province(id);
            if (p == null || !BattlePlans.land(id)) return 0;
            return p.getCivID() == civ ? 1 : BattlePlans.enemy(civ, id, -1) ? -1 : 0;
        }

        private int contact(int id) {
            if (id < 0 || id >= sides.length) return 0;
            if (sideEpoch[id] == epoch) return sides[id];
            sideEpoch[id] = epoch;
            int sign = side(id);
            if (sign != 0) {
                Province p = FrontlineRules.province(id);
                for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
                    int other = p.getNeighboringProvinces(i);
                    if (side(other) != -sign) continue;
                    int from = sign > 0 ? id : other, to = sign > 0 ? other : id;
                    if (!BattlePlans.openLandEdge399q(civ, from, to)) continue;
                    sides[id] = (byte) sign;
                    return sign;
                }
            }
            sides[id] = 0;
            return 0;
        }

        private double power(DivisionModel$Division d) {
            if (d.template == null || d.men <= 0 || d.stability <= 0) return 0;
            stats.read(d);
            double value = stats.loaded(true) * Math.min(1.0, d.stability / Math.max(1.0, d.cap()));
            return Double.isFinite(value) && value > 0 ? value : 0;
        }

        double factor(int target) {
            if (factorEpoch[target] == epoch) return factors[target];
            if (contact(target) != -1) return 1.0;
            if (++curEpoch <= 0) {
                Arrays.fill(seenEpoch, 0);
                curEpoch = 1;
            }
            for (Set<Long> ids : counted.values()) ids.clear();
            int tail = 0;
            cells[tail++] = target;
            seenEpoch[target] = curEpoch;
            double own = 0, enemy = 0;
            for (int k = 0; k < tail; k++) {
                int id = cells[k];
                Province p = FrontlineRules.province(id);
                for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
                    int next = p.getNeighboringProvinces(i);
                    if (next < 0 || next >= seenEpoch.length || seenEpoch[next] == curEpoch || contact(next) == 0) continue;
                    int from = contact(id) > 0 ? id : next, to = from == id ? next : id;
                    if (contact(id) != contact(next) && !BattlePlans.openLandEdge399q(civ, from, to)) continue;
                    seenEpoch[next] = curEpoch;
                    cells[tail++] = next;
                }
                if (contact(id) > 0) {
                    for (Object item : ArmyIndex371.candidates(DivisionRuntime.state(civ), id)) {
                        DivisionModel$Division d = (DivisionModel$Division) item;
                        if (d != null && d.province == id && first(counted, civ, d.id)) own += power(d);
                    }
                } else {
                    defenders.clear();
                    DivisionCombat.collectDefenders(defenders, civ, id);
                    for (DivisionCombat$Force force : defenders) {
                        DivisionModel$Division d = force.d;
                        if (d != null && d.province == id && first(counted, force.c, d.id)) enemy += power(d);
                    }
                }
            }
            double ratio = own > 0 && enemy > 0 ? own / enemy : 1.0;
            double result = ratio < 0.85 ? 1.15 : ratio < 1.10 ? 1.00 : ratio < 1.40 ? 0.90 : 0.87;
            defenders.clear();
            for (int i = 0; i < tail; i++) {
                factorEpoch[cells[i]] = epoch;
                factors[cells[i]] = result;
            }
            return result;
        }

        private static boolean first(Map<Integer, Set<Long>> counted, int country, long id) {
            Set<Long> ids = counted.get(country);
            if (ids == null) {
                ids = new HashSet<Long>();
                counted.put(country, ids);
            }
            return ids.add(id);
        }
    }

    private static final class Origin {
        final int id;
        Fronts fronts;
        int stationed, sectors, firstDepth = 1;
        boolean opposed, launched;
        Map<Integer, DivisionModel$Division> reservations;
        final List<DivisionModel$Division> units = new ArrayList<DivisionModel$Division>();

        Origin(int id) {
            this.id = id;
        }
    }

    // Rank local copies once. Compare fielded attack and breakthrough per
    // width, with current organization. Stable ties retain the model's order.
    private static final class Ranked implements Comparable<Ranked> {
        final DivisionModel$Division unit;
        final double power;

        Ranked(DivisionModel$Division d, ArmyStats399s26 stats) {
            unit = d;
            stats.read(d);
            double attack = stats.loaded(true) + 20.0 * stats.breakthrough;
            double readiness = Math.min(1.0, d.stability / Math.max(1.0, d.cap()));
            double value = attack * readiness / CombatWidth.unit(d);
            power = Double.isFinite(value) ? value : 0.0;
        }

        public int compareTo(Ranked other) {
            return Double.compare(other.power, power);
        }
    }

    private static boolean affordable(int civ, DivisionModel$Division d, double fuel) {
        double cost = Command375.marchCost(d, civ), carried = DivisionLogistics.carried(d);
        return Double.isFinite(cost) && cost >= 0.0 && Double.isFinite(carried)
                && cost <= Math.max(0.0, carried) + fuel + EPS;
    }

    // Both passes must leave the same guards behind. The second pass can
    // otherwise use a different edge, or follow an already successful attack.
    private static boolean prepare(int civ, Origin origin, List<DivisionModel$Division> available,
                                   DivisionRuntime$World world, double budget) {
        if (!CFG.game.getCiv(civ).isAtWar()) observePeace(CFG.game, civ);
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

        double fuel = Double.isFinite(budget) && budget > 0 && DivisionLogistics.access(world, origin.id)
                ? budget : 0.0;
        if (origin.units.size() == 1) {
            DivisionModel$Division only = origin.units.get(0);
            if ((keep && origin.stationed == 1) || !ArmyStock399s20.ready(only)
                    || !affordable(civ, only, fuel)) return false;
            available.add(only);
            return home;
        }
        Ranked guard = null;
        ArmyStats399s26 stats = new ArmyStats399s26();
        List<Ranked> ranked = new ArrayList<Ranked>(origin.units.size());
        for (DivisionModel$Division d : origin.units) {
            if (!ArmyStock399s20.ready(d) || !affordable(civ, d, fuel)) continue;
            Ranked entry = new Ranked(d, stats);
            ranked.add(entry);
            if (guard == null || d.entrenchment > guard.unit.entrenchment
                    || (d.entrenchment == guard.unit.entrenchment && entry.power < guard.power))
                guard = entry;
        }
        // Existing guards and units short of equipment or fuel stay at this post.
        if (keep && origin.stationed == ranked.size()) ranked.remove(guard);
        Collections.sort(ranked);
        origin.units.clear();
        for (Ranked entry : ranked) origin.units.add(entry.unit);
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
        double budget = DivisionAi.budget(civ);
        Game game = CFG.game;
        Civilization country = game.getCiv(civ);
        int provinces = country.getNumOfProvinces();
        long sum = 0L, xor = 0L;
        for (int i = 0; i < provinces; i++) {
            long x = country.getProvinceID(i) + 0x9e3779b97f4a7c15L;
            x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
            x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
            x ^= (x >>> 31);
            sum += x;
            xor ^= x;
        }
        int turn = Clock399s43.dayIndex();
        boolean wake = observeWar(game, civ, turn, (sum * 31L) ^ xor ^ ((long) provinces << 32));
        if (RTS.isEnabled() && !wake && ((civ + turn) & 0x7FFFFFFF) % 3 != 0) {
            for (Origin origin : posts.values()) prepare(civ, origin, available, world, budget);
            return 0;
        }
        Map<Integer, Set<Origin>> targets = new LinkedHashMap<Integer, Set<Origin>>();
        Fronts fronts = workspace.get();
        if (fronts == null) {
            fronts = new Fronts();
            workspace.set(fronts);
        }
        fronts.begin(civ);
        Ai318$Plan plan = Ai318.plan(civ);
        for (Origin origin : posts.values()) {
            if (!prepare(civ, origin, available, world, budget)) continue;
            Province p = FrontlineRules.province(origin.id);
            for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
                int to = p.getNeighboringProvinces(i);
                if (booked.contains(to) || !BattlePlans.enemy(civ, to, -1)
                        || !FrontlineRules.enemyAt(FrontlineRules.province(to), civ)
                        || !BattlePlans.openLandEdge399q(civ, origin.id, to)
                        || !world.moveAllowed(origin.id, to)) continue;
                origin.opposed = true;
                origin.fronts = fronts;
                if (OffensiveGuard399s27.blocked(civ, to)) continue;
                Set<Origin> origins = targets.get(to);
                if (origins == null) {
                    origins = new LinkedHashSet<Origin>();
                    targets.put(to, origins);
                    fronts.pockets[to] = (byte) (Ai318.pocket(plan, civ, to) ? 1 : 0);
                    fronts.pocketEpoch[to] = fronts.epoch;
                }
                if (origins.add(origin)) origin.sectors++;
            }
        }

        AiSupplyConfig399s13.ensureLoaded();
        double need = Math.abs(GrowthRules292.aiMain());
        boolean scored = targets.size() >= 16 && need >= 0;
        if (scored) fronts.scoreThresholds(targets.keySet(), Math.abs(need));
        Wave best = null, fallback = null;
        // Search all pockets before spending either ordinary search budget.
        for (int pass = 0; pass < 4; pass++) {
            boolean pocket = pass < 2;
            // Both views of the unchanged LinkedHashMap have insertion order.
            int checked = 0, index = -1;
            for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
                index++;
                int to = entry.getKey();
                Set<Origin> origins = entry.getValue();
                if ((origins.size() > 1) != (pass % 2 == 0) || fronts.pocket(to) != pocket) continue;
                if (!pocket && ++checked > MAX_TARGETS && best != null) break;
                Wave wave;
                fronts.staticThreshold = scored ? fronts.thresholds[index] : Double.NaN;
                try {
                    wave = evaluate(civ, to, origins, world, budget, need);
                } finally {
                    fronts.staticThreshold = Double.NaN;
                }
                if (wave == null) continue;
                if (wave.preferredTo(best)) {
                    fallback = best;
                    best = wave;
                } else if (wave.preferredTo(fallback)) fallback = wave;
            }
        }
        // Bypass a held line with a single division, from a post actually
        // facing it. Leave other empty destinations to the normal sweep.
        if (best == null) {
            for (Origin origin : posts.values()) {
                if (!origin.opposed) continue;
                Wave open = openRoute(civ, origin, world, booked, budget, need);
                if (open != null && open.preferredTo(best)) best = open;
            }
        }
        if (best == null) return 0;
        if (targets.containsKey(best.to)) best = share(best, targets, posts, world, budget);
        booked.clear();
        int issued = send(civ, best, posts, booked, ordered);
        if (issued == 0 && fallback != null)
            issued = send(civ, fallback, posts, booked, ordered);
        if (issued == 0) return 0;
        issued += pinFront399s25(civ, targets, posts, world, booked, ordered, need);

        // Skip another full width/budget computation at posts with nothing left
        // to attack. Keep local priority for ordinary destinations.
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
                    if (!booked.contains(to) && BattlePlans.enemy(civ, to, -1)
                            && !OffensiveGuard399s27.blocked(civ, to)) {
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
                              DivisionRuntime$World world, double budget) {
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
                            candidate = detach(main, origin, posts, world, mainWidths, budget);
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
                        boolean pocket = origin.fronts.pocket(to);
                        if (!Double.isFinite(ratio) || ratio < (pocket ? POCKET_FLOOR : PIN_ODDS)) continue;
                        earmarked.addAll(pin.ids);
                        if (supply) incoming.put(node, prior + pin.incoming - before);
                        spent += fuel - pin.fuel;
                        candidate.pins = main.pins;
                        if (candidate.pins == null) candidate.pins = new LinkedHashMap<Integer, DivisionModel$Division>();
                        candidate.pins.put(to, pin.forces.get(pin.forces.size() - 1).d);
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
                               double budget) {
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
        reduced.minimum = main.minimum;
        reduced.pocket = main.pocket;
        reduced.ratio = DivisionAi.organizationRatio(main.civ, reduced.forces, main.to);
        return Double.isFinite(reduced.ratio) && reduced.ratio >= reduced.minimum ? reduced : null;
    }

    // Native coordinated issue owns rollback of this wave alone. Neither a
    // refused leg nor a filtered-out ID may consume troops, fuel or supply.
    private static int send(int civ, Wave wave, Map<Integer, Origin> posts,
                            Set<Integer> booked, Set<Long> ordered) {
        DivisionModel$State state = DivisionRuntime.state(civ);
        if (!(wave.minimum > 0.0 && wave.ratio >= wave.minimum) || !Double.isFinite(wave.ratio)
                || OffensiveGuard399s27.blocked(civ, wave.to)) return 0;
        int start = state.orders.size();
        if (wave.stationed.size() == 1) {
            int from = wave.stationed.keySet().iterator().next();
            BattlePlans.issue(civ, from, wave.to, new ArrayList<Long>(wave.ids));
        } else {
            BattlePlans.coordinated(civ, wave.to, wave.stationed.keySet(),
                    wave.ids, wave.stationed, wave.minimum);
        }
        for (int i = start; i < state.orders.size(); i++) {
            DivisionModel$Order order = (DivisionModel$Order) state.orders.get(i);
            AiSupplyPlanner399s13.recordAssaultOrder(order.from, order.to, order.divisions.size());
            booked.add(order.to);
            for (Object id : order.divisions) ordered.add((Long) id);
            Origin origin = posts.get(order.from);
            origin.launched = true;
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
        if (state.orders.size() > start && wave.pins != null) {
            for (Map.Entry<Integer, DivisionModel$Division> entry : wave.pins.entrySet()) {
                Origin post = posts.get(entry.getValue().province);
                if (post.reservations == null) post.reservations = new LinkedHashMap<Integer, DivisionModel$Division>();
                post.reservations.put(entry.getKey(), entry.getValue());
            }
        }
        return state.orders.size() - start;
    }

    private static int pinFront399s25(int civ, Map<Integer, Set<Origin>> targets,
                                      Map<Integer, Origin> posts, DivisionRuntime$World world,
                                      Set<Integer> booked, Set<Long> ordered, double need) {
        int issued = 0;
        int main = booked.iterator().next();
        boolean defendedMain = targets.containsKey(main) && FrontlineRules.enemyAt(FrontlineRules.province(main), civ);
        // Capture proximity before secondary orders appear. No chain of
        // increasingly distant diversions off a single successful assault.
        Fronts scratch = workspace.get();
        int axisCount = 0;
        for (Origin post : posts.values()) if (post.launched) scratch.axes[axisCount++] = post.id;
        int[] sizes = scratch.sizes;
        Arrays.fill(sizes, 0);
        for (Map.Entry<Integer, Set<Origin>> entry : targets.entrySet()) {
            int to = entry.getKey();
            if (to == main) continue;
            boolean reserved = false;
            int sources = 0;
            boolean local = BattlePlans.adjacent(main, to);
            for (Origin origin : entry.getValue()) {
                if (!origin.units.isEmpty()) sources++;
                if (origin.reservations != null && origin.reservations.containsKey(to)) reserved = true;
                for (int a = 0; a < axisCount; a++) {
                    int from = scratch.axes[a];
                    if (origin.id == from || BattlePlans.adjacent(from, origin.id)) local = true;
                }
            }
            // Cover the last available route before more flexible fronts.
            if (sources == 0) continue;
            int group = reserved ? 0 : (local ? 1 : 3) + (sources == 1 ? 0 : 1);
            scratch.groups[group][sizes[group]++] = to;
        }
        int localCount = defendedMain ? sizes[0] + sizes[1] + sizes[2] : 0;
        int length = 0;
        for (int g = 0; g < sizes.length; g++) {
            System.arraycopy(scratch.groups[g], 0, scratch.axes, length, sizes[g]);
            length += sizes[g];
        }
        for (int i = 0; i < length; i++) {
            int to = scratch.axes[i];
            Set<Origin> origins = targets.get(to);
            Set<Origin> active = new LinkedHashSet<Origin>();
            for (Origin origin : origins) {
                DivisionModel$Division reserved = origin.reservations == null ? null : origin.reservations.get(to);
                if (reserved != null && origin.units.contains(reserved)) {
                    Origin spare = new Origin(origin.id);
                    spare.fronts = origin.fronts;
                    spare.stationed = origin.stationed;
                    spare.units.add(reserved);
                    active.clear();
                    active.add(spare);
                    break;
                }
                if (!origin.units.isEmpty()) active.add(origin);
            }
            if (active.isEmpty()) continue;
            // Rebuild from the actual remaining fuel, widths and supply after
            // each success. A distant front has to win on its own merits.
            Wave wave = evaluate(civ, to, active, world, DivisionAi.budget(civ),
                    i < localCount ? -need : need);
            if (wave != null) issued += send(civ, wave, posts, booked, ordered);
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
                    || OffensiveGuard399s27.blocked(civ, to)
                    || FrontlineRules.enemyAt(FrontlineRules.province(to), civ)
                    || !BattlePlans.openLandEdge399q(civ, origin.id, to)
                    || !world.moveAllowed(origin.id, to)) continue;
            if (++checked > MAX_TARGETS && best != null) break;
            Wave wave = evaluate(civ, to, Collections.singleton(origin), world, budget, need);
            if (wave != null && wave.ratio >= need && wave.preferredTo(best)) best = wave;
        }
        return best;
    }

    private static Wave evaluate(int civ, int to, Set<Origin> origins, DivisionRuntime$World world,
                                 double budget, double need) {
        double staticThreshold = origins.iterator().next().fronts.staticThreshold;
        boolean joint = origins.size() > 1;
        boolean defended = FrontlineRules.enemyAt(FrontlineRules.province(to), civ);
        // A negative request allows a diversion beside a confirmed main
        // attack. Only a positive threshold can enter the actual order.
        boolean local = need < 0;
        double threshold = Math.abs(need);
        Ai318$Plan plan = Ai318.plan(civ);
        Fronts fronts = origins.iterator().next().fronts;
        boolean pocket = defended && (fronts.pocketEpoch[to] == fronts.epoch
                ? fronts.pocket(to) : Ai318.pocket(plan, civ, to));
        if (defended && !Double.isNaN(staticThreshold)) threshold = staticThreshold;
        else if (pocket) threshold = Math.max(POCKET_FLOOR, Math.min(threshold, GrowthRules292.aiPocket()));
        else if (defended && !local) threshold = Math.max(0.95, threshold * fronts.factor(to));
        WidthBatch399s24 widths = new WidthBatch399s24(civ, to, origins.size(), budget);
        Wave candidate = null;
        Set<Long> previous = Collections.emptySet();
        // A local attack that cannot win can still hold a nearby enemy in
        // place with one or two divisions. Never send a larger losing wave.
        int passes = joint ? MAX_PER_ORIGIN : local ? 2 : 1;
        // On a separate front with one destination per post, start the
        // recheck at the first depth that worked. Still rebuild every leg
        // with the current fuel, supply, width and actual remaining troops.
        int start = joint && !local ? origins.iterator().next().firstDepth : 1;
        for (int depth = start; depth <= passes; depth++) {
            Wave wave = new Wave(civ, to, budget, widths);
            int index = 0;
            for (Origin origin : origins) {
                int limit = joint ? depth : origin.units.size();
                if (!defended || (local && !joint && depth == 1)) limit = 1;
                wave.include(world, origin, limit, widths, index++);
                if (index == MAX_ORIGINS) break;
            }
            if (wave.ids.isEmpty() || wave.ids.equals(previous)) break;
            previous = wave.ids;
            wave.ratio = DivisionAi.organizationRatio(civ, wave.forces, to);
            if (!Double.isFinite(wave.ratio) || wave.ratio <= 0.0) continue;
            if (wave.ratio >= threshold) {
                if (joint && !local) wave.depth = depth;
                wave.minimum = threshold;
                candidate = wave;
                break;
            }
            if (local && !pocket && wave.ids.size() <= 2 && wave.ratio >= PIN_ODDS && candidate == null) {
                wave.minimum = PIN_ODDS;
                candidate = wave;
            }
        }
        if (candidate == null) return null;
        candidate.pocket = defended && pocket;
        double value = candidate.ratio;
        if (defended && !joint && candidate.ids.size() > 1 && value >= threshold)
            value = LandExchange399s26.mainScore(value, origins.iterator().next().sectors);
        // Ai318 gives its preselected axis four points based on a capped
        // estimate. Replace that preference with this wave's actual odds,
        // retaining its pocket bonus and a small tie-break for convergence.
        if (plan != null && plan.main.contains(to)) value -= Ai318.MAIN_BONUS;
        if (candidate.stationed.size() > 1) value += 0.5;
        candidate.score += value + new AiAssault288$Target(civ, to).score;
        Origin first = origins.iterator().next();
        if (candidate.depth > 0 && first.sectors == 1) first.firstDepth = candidate.depth;
        return Double.isFinite(candidate.score) ? candidate : null;
    }

    private static final class Wave {
        final int civ, to;
        int depth;
        final Set<Long> ids = new LinkedHashSet<Long>();
        final Map<Integer, Integer> stationed = new LinkedHashMap<Integer, Integer>();
        final List<DivisionCombat$Force> forces;
        double fuel, width, score, ratio, minimum;
        boolean pocket;
        Map<Integer, DivisionModel$Division> pins;
        long incoming;

        Wave(int civ, int to, double budget, WidthBatch399s24 widths) {
            this.civ = civ;
            this.to = to;
            forces = widths.copyQueued();
            width = widths.booked;
            fuel = Double.isFinite(budget) ? budget : 0.0;
        }

        boolean preferredTo(Wave other) {
            if (other != null && pocket != other.pocket) {
                // Prefer encirclement only within 15% of the alternative's odds.
                Wave encircled = pocket ? this : other;
                Wave ordinary = pocket ? other : this;
                return pocket == (encircled.ratio >= Math.max(POCKET_FLOOR, ordinary.ratio * 0.85));
            }
            return other == null || score > other.score;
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
