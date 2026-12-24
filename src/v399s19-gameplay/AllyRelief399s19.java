package age.of.civilizations2.jakowski.lukasz;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Defensive relief for allies already fighting a common enemy. */
public final class AllyRelief399s19 {
    private AllyRelief399s19() {}

    private static final int MAX_SCAN = 2048;
    private static final int MAX_VISITED = 1024;
    private static final int MAX_GOALS = MAX_VISITED / 4;
    private static final int MAX_DISTANCE = 12;
    private static final int MAX_ATTEMPTS = 8;

    private static WeakReference<Game> session = new WeakReference<Game>(null);
    private static int turn;
    // A same-turn reload can replace each country's state inside the same Game.
    // State uses object identity. Weak keys let the previous armies be collected.
    private static final Set<DivisionModel$State> planned =
            Collections.newSetFromMap(new WeakHashMap<DivisionModel$State, Boolean>());

    private static boolean ally(int civId, int other) {
        Game game = CFG.game;
        return other != civId && FrontlineRules.valid(other)
                && game.getCivsAreAllied(civId, other) && !game.getCivsAtWar(civId, other);
    }

    // Army333.allies runs before the line has been filled. Only defer it when
    // the later AiFront pass can take over for this AI country.
    public static boolean handles(int civId) {
        AiWarfareConfig399s11.ensureLoaded();
        if (!AiWarfareConfig399s11.landEnabled || !ArmyStrategy.ai(civId)
                || AiWarfareConfig399s11.isHumanCiv(civId) || !DivisionRuntime.active(civId)) return false;
        Game game = CFG.game;
        Civilization self = game.getCiv(civId);
        if (!self.isAtWar() || self.getNumOfProvinces() <= 0 || self.getAllianceID() <= 0) return false;
        for (int i = 1; i < game.getCivsSize(); i++) {
            if (ally(civId, i) && game.getCiv(i).getNumOfProvinces() > 0) return true;
        }
        return false;
    }

    private static boolean threatened(int civId, Province p) {
        int owner = p.getCivID();
        if (!ally(civId, owner) || !CFG.game.getCiv(owner).isAtWar()) return false;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int next = p.getNeighboringProvinces(i);
            if (!BattlePlans.land(next)) continue;
            int enemy = CFG.game.getProvince(next).getCivID();
            if (enemy != owner && enemy != civId && FrontlineRules.valid(enemy)
                    && CFG.game.getCivsAtWar(civId, enemy) && CFG.game.getCivsAtWar(owner, enemy)) {
                return true;
            }
        }
        return false;
    }

    private static boolean homeDefense(int civId, int id, Province p) {
        return p.getIsCapital() || id == CFG.game.getCiv(civId).getCapitalProvinceID()
                || p.getLevelOfFort() > 0 || p.getLevelOfPort() > 0
                || BattlePlans.border(civId, id, -1);
    }

    // Next points toward the threatened province, even though the search
    // expands outwards. Equal-length paths inherit the higher-priority goal.
    private static final class Route implements Comparable<Route> {
        final int id, goal, priority, distance;
        final Route next;

        Route(int id, int priority) {
            this.id = goal = id;
            this.priority = priority;
            distance = 0;
            next = null;
        }

        Route(int id, Route next) {
            this.id = id;
            this.next = next;
            goal = next.goal;
            priority = next.priority;
            distance = next.distance + 1;
        }

        public int compareTo(Route other) {
            if (priority != other.priority) return other.priority - priority;
            if (distance != other.distance) return distance - other.distance;
            return Integer.compare(id, other.id);
        }
    }

    private static Map<Integer, Route> routes(int civId, DivisionRuntime$World world,
                                               Set<Integer> covered) {
        Game game = CFG.game;
        ArrayList<Route> queue = new ArrayList<Route>();
        Map<Integer, Route> paths = new HashMap<Integer, Route>();
        int scanned = 0;
        for (int a = 1; a < game.getCivsSize() && scanned < MAX_SCAN; a++) {
            if (!ally(civId, a)) continue;
            Civilization friend = game.getCiv(a);
            if (!friend.isAtWar()) continue;
            for (int i = 0; i < friend.getNumOfProvinces() && scanned < MAX_SCAN; i++, scanned++) {
                int id = friend.getProvinceID(i);
                if (covered.contains(id) || !BattlePlans.land(id)) continue;
                Province p = game.getProvince(id);
                if (p.getCivID() != a || !threatened(civId, p) || !FrontlineRules.safe(civId, id)
                        || !canReceive(world, id, 0L)) continue;
                int priority = p.getIsCapital() || id == friend.getCapitalProvinceID() ? 2 : 0;
                if (p.getArmyCivID(a) <= 0) priority++;
                queue.add(new Route(id, priority));
            }
        }
        Collections.sort(queue);
        if (queue.size() > MAX_GOALS) queue.subList(MAX_GOALS, queue.size()).clear();
        for (Route goal : queue) paths.put(goal.id, goal);
        for (int pos = 0; pos < queue.size() && paths.size() < MAX_VISITED; pos++) {
            Route next = queue.get(pos);
            if (next.distance >= MAX_DISTANCE) break;
            // A cut-off province can be the origin, but never a transit stop.
            // Let the search reach its neighbors via a longer supplied route.
            if (next.distance > 0 && !canReceive(world, next.id, 0L)) continue;
            Province p = game.getProvince(next.id);
            for (int i = 0; i < p.getNeighboringProvincesSize() && paths.size() < MAX_VISITED; i++) {
                int id = p.getNeighboringProvinces(i);
                if (paths.containsKey(id) || covered.contains(id) || !BattlePlans.land(id)) continue;
                Province prev = game.getProvince(id);
                if (prev.getCivID() == civId) {
                    // A later pass must be able to move this division onward.
                    if (homeDefense(civId, id, prev)) continue;
                } else if (!ally(civId, prev.getCivID())) continue;
                if (!FrontlineRules.safe(civId, id) || !LandMarch.landStep(world, id, next.id)) continue;
                Route r = new Route(id, next);
                queue.add(r);
                paths.put(id, r);
            }
        }
        return paths;
    }

    private static boolean canReceive(DivisionRuntime$World world, int id, long extra) {
        return DivisionLogistics.access(world, id)
                && AiSupplyBudget399s13.capacity(id) > 0L
                && !AiSupplyBudget399s13.isOverloadedForEvac(id)
                && AiSupplyBudget399s13.projectedRatio(id, extra) <= 1.0;
    }

    private static boolean supplied(DivisionRuntime$World world, Route path, long troops) {
        for (Route step = path.next; step != null; step = step.next) {
            long extra = AiSupplyBudget399s13.sameNode(path.id, step.id) ? 0L : troops;
            if (!canReceive(world, step.id, extra)) return false;
        }
        return true;
    }

    // Match the exit counts used by FrontlineAi.withdraw. Release threatened
    // posts after the first wave so its native retreat checks still run.
    private static boolean safePost(int civId, DivisionRuntime$World world, int id) {
        if (!canReceive(world, id, 0L)) return false;
        Province p = CFG.game.getProvince(id);
        Set<Integer> seen = new HashSet<Integer>();
        int exits = 0, enemies = 0;
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int next = p.getNeighboringProvinces(i);
            if (next == id || !seen.add(next) || !BattlePlans.land(next)) continue;
            if (BattlePlans.enemy(civId, next, -1)) enemies++;
            else if (FrontlineRules.safe(civId, next)) exits++;
        }
        return exits > 2 || (exits == 2 && enemies < 3);
    }

    private static final class Candidate implements Comparable<Candidate> {
        final DivisionModel$Division unit;
        final Route path;
        final boolean abroad;

        Candidate(DivisionModel$Division unit, Route path, boolean abroad) {
            this.unit = unit;
            this.path = path;
            this.abroad = abroad;
        }

        public int compareTo(Candidate other) {
            if (abroad != other.abroad) return abroad ? -1 : 1;
            int rank = path.compareTo(other.path);
            return rank != 0 ? rank : Long.compare(unit.id, other.unit.id);
        }
    }

    public static void send(int civId, List<DivisionModel$Division> army,
                            Set<Long> guard, List<Long> temporary) {
        if (army == null || army.isEmpty() || guard == null || temporary == null || !handles(civId)) return;
        Game game = CFG.game;
        boolean newGame = session.get() != game;
        if (newGame || turn != Game_Calendar.TURN_ID) {
            if (newGame) session = new WeakReference<Game>(game);
            turn = Game_Calendar.TURN_ID;
            planned.clear();
        }
        DivisionModel$State state = DivisionRuntime.state(civId);
        if (!planned.add(state)) return;

        Set<Long> deployed = new HashSet<Long>();
        Set<Integer> covered = new HashSet<Integer>();
        List<DivisionModel$Division> arrived = new ArrayList<DivisionModel$Division>();
        List<DivisionModel$Division> free = new ArrayList<DivisionModel$Division>();
        int total = 0;
        // ArmyAutomation.groundUnits has already removed active marine plans.
        for (DivisionModel$Division d : army) {
            if (d == null || d.men <= 0 || !ArmyRules399s9c.own(d) || d.retreatPort != 0
                    || d.ferryCoast != 0 || d.staged180 != 0L || d.stagingRoute180 != 0L
                    || d.retreatLanding != 0L || !BattlePlans.land(d.province)) continue;
            total++;
            Province p = game.getProvince(d.province);
            if (p.getCivID() != civId) {
                deployed.add(d.id);
                if (!ally(civId, p.getCivID())) continue;
                if (threatened(civId, p)) {
                    if (guard.add(d.id)) arrived.add(d);
                    covered.add(d.province);
                    continue;
                }
            } else if (homeDefense(civId, d.province, p)) continue;
            if (!guard.contains(d.id) && BattlePlans.ready(civId, d, false)
                    && !DivisionManeuver.recentRetreat(d, turn)) free.add(d);
        }
        AiSupplyConfig399s13.ensureLoaded();
        DivisionRuntime$World world = new DivisionRuntime$World(civId);
        for (DivisionModel$Division d : arrived) {
            if (total < 4 || !safePost(civId, world, d.province)) temporary.add(d.id);
        }
        if (total < 4 || free.isEmpty()) return;
        Map<Integer, Route> paths = routes(civId, world, covered);
        if (paths.isEmpty()) return;

        // Count pending border crossings, and don't start another column for
        // a goal already being approached by an outstanding one-step order.
        for (Object entry : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) entry;
            if (order == null || order.divisions == null || order.divisions.isEmpty()) continue;
            if (BattlePlans.land(order.to) && ally(civId, game.getProvince(order.to).getCivID())) {
                for (Object id : order.divisions) deployed.add((Long) id);
            }
            Route from = paths.get(order.from);
            Route to = paths.get(order.to);
            if (to != null && (to.distance == 0 || (from != null && from.next == to))) covered.add(to.goal);
        }

        List<Candidate> candidates = new ArrayList<Candidate>();
        Set<Integer> checked = new HashSet<Integer>();
        int capital = game.getCiv(civId).getCapitalProvinceID();
        for (DivisionModel$Division d : free) {
            Route path = paths.get(d.province);
            if (path != null && path.next != null && !covered.contains(path.goal)) {
                boolean abroad = game.getProvince(d.province).getCivID() != civId;
                // Army333.garrison retains the first division at valuable sites.
                // Its local held set is gone by the time line coverage finishes.
                if (!abroad && checked.add(d.province)
                        && Army333.value(civId, d.province, capital) >= 6.0) {
                    guard.add(d.id);
                    continue;
                }
                candidates.add(new Candidate(d, path, abroad));
            }
        }
        Collections.sort(candidates);
        int slots = total / 4 - deployed.size();
        int budget = Math.min(3, Math.max(1, total / 10));
        int attempts = 0;
        for (Candidate candidate : candidates) {
            if (attempts >= MAX_ATTEMPTS || budget <= 0 || (!candidate.abroad && slots <= 0)) break;
            DivisionModel$Division d = candidate.unit;
            Route path = candidate.path;
            if (covered.contains(path.goal) || guard.contains(d.id)) continue;
            long troops = AiSupplyBudget399s13.estimateDivisionTroops(d);
            if (!supplied(world, path, troops)) continue;
            int next = path.next.id;
            attempts++;
            if (BattlePlans.issue(civId, d.province, next, Collections.singletonList(d.id))) {
                guard.add(d.id);
                covered.add(path.goal);
                AiSupplyBudget399s13.reserveMove(path.id, next, troops);
                if (!candidate.abroad) slots--;
                budget--;
            }
        }
    }
}
