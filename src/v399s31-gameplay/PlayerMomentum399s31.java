package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A single pass over a player's active land offensive. No persistent orders or routes. */
final class PlayerMomentum399s31 {
    private static final ThreadLocal<PlayerMomentum399s31> current = new ThreadLocal<PlayerMomentum399s31>();

    // PlanOrders has already set its source. Only begin(), after gather, roster
    // filtering and the normal war checks, can enable a pass. Isolate nested calls.
    static void execute(int civ, BattlePlans$Plan plan, boolean ai) {
        PlayerMomentum399s31 previous = current.get();
        if (previous != null) current.remove();
        try {
            BattlePlans.executeCore(civ, plan, ai);
        } finally {
            if (previous == null) current.remove();
            else current.set(previous);
        }
    }

    static void begin(int civ, Set<Long> roster, Map<Integer, Integer> distance) {
        BattlePlans$Plan plan = PlanOrders.issuing398u();
        if (plan == null || plan.id <= 0 || plan.marshalGroup389 != 0 || plan.aiLanding
                || !Front397q.ownsLine(plan) || !Advance397t.priority(civ, plan, false)
                || ArmyTransit.onMission() || roster.isEmpty() || distance.isEmpty()) return;
        AiWarfareConfig399s11.ensureLoaded();
        WarfareNavalConfig399s14.ensureLoaded();
        if (AiWarfareConfig399s11.landEnabled && WarfareNavalConfig399s14.landEnabled)
            current.set(new PlayerMomentum399s31(civ, plan, roster, distance));
    }

    private final int civ;
    private final BattlePlans$Plan plan;
    private final Map<Integer, Integer> distance;
    private final Set<Long> roster;
    private final DivisionModel$State state;
    private final DivisionRuntime$World world;
    private final Set<Long> available;
    private final List<DivisionModel$State> opponents = new ArrayList<DivisionModel$State>();
    private final Set<Integer> engaged = new HashSet<Integer>();
    private boolean indexed;

    private PlayerMomentum399s31(int country, BattlePlans$Plan p, Set<Long> units, Map<Integer, Integer> goals) {
        civ = country;
        plan = p;
        distance = goals;
        roster = units;
        world = new DivisionRuntime$World(civ);
        state = DivisionRuntime.state(civ);
        available = free(state, p, roster);
    }

    private static Set<Long> free(DivisionModel$State state, BattlePlans$Plan p, Collection<Long> units) {
        Set<Long> available = new HashSet<Long>(units);
        if (p.pausedUnits != null) available.removeAll(p.pausedUnits);
        if (p.relief != null) available.removeAll(p.relief.keySet());
        for (Object item : state.battlePlans) {
            BattlePlans$Plan other = (BattlePlans$Plan) item;
            if (other != null && other != p && other.units != null) available.removeAll(other.units);
        }
        for (Object item : state.orders) {
            DivisionModel$Order order = (DivisionModel$Order) item;
            if (order.divisions != null) available.removeAll(order.divisions);
        }
        return available;
    }

    // Once the objective is held, Advance399s19 resets the line to the goals.
    // Keep exposed flanks while filling gaps. Once covered, release only
    // surplus guards for a substantially more threatened post.
    // The plan, its active roster and all explicit orders remain untouched.
    @SuppressWarnings("unchecked")
    private static final class Garrison {
        final BattlePlans$Plan plan;
        final Set<Long> guards = new HashSet<Long>();

        Garrison(int country, BattlePlans$Plan p, DivisionModel$State state) {
            plan = p;
            Set<Long> free = free(state, p, p.units);
            Set<Integer> line = new HashSet<Integer>(p.front);
            Map<Integer, List<Long>> posts = new HashMap<Integer, List<Long>>();
            for (Object item : state.divisions) {
                DivisionModel$Division d = (DivisionModel$Division) item;
                if (d == null || d.men <= 0 || d.moving || d.province < 0 || d.marchTarget != 0
                        || d.readyPlan398t != p.id || d.readyProvince398t != d.province
                        || !free.contains(d.id) || AiCommit399s28.reserved(d)) continue;
                int cell = d.province;
                List<Long> at = posts.get(cell);
                if (at == null) {
                    if (!BattlePlans.own(country, cell) || WarDiplomacyRules.isDmzFor(country, cell)
                            || (!line.contains(cell) && DivisionRuntime.onlyThreat(country, cell, -1))) continue;
                    at = new ArrayList<Long>();
                    posts.put(cell, at);
                }
                at.add(d.id);
            }
            boolean full = !line.isEmpty() && posts.keySet().containsAll(line);
            double peak = 0;
            if (full) {
                for (int cell : line)
                    peak = Math.max(peak, AiEmergencyRetreat.threat(country, FrontlineRules.province(cell)));
            }
            for (Map.Entry<Integer, List<Long>> post : posts.entrySet()) {
                int cell = post.getKey();
                if (!full && line.contains(cell)) continue;
                List<Long> at = post.getValue();
                if (full && at.size() > 1 && peak <= 1.6 * AiEmergencyRetreat.threat(country, FrontlineRules.province(cell)))
                    guards.addAll(at);
                else guards.add(at.get(0));
            }
        }
    }

    private static final ThreadLocal<Garrison> garrison = new ThreadLocal<Garrison>();

    // Only the completed ordinary player plan enters here. The original gather
    // runs outside this scope, including any relief requested by the player.
    static void guard(int country, BattlePlans$Plan plan, DivisionModel$State state) {
        Garrison previous = garrison.get();
        try {
            if (plan.id > 0 && !ArmyTransit.onMission())
                garrison.set(new Garrison(country, plan, state));
            else garrison.remove();
            PlanOrders.reinforce(country, plan, state);
        } finally {
            if (previous == null) garrison.remove();
            else garrison.set(previous);
        }
    }

    // CampaignOps.active just copied plan.units. This also covers transit
    // reinforcement without changing the answer for any other plan.
    static void keep(BattlePlans$Plan plan, List<Long> copy) {
        Garrison pass = garrison.get();
        if (pass != null && pass.plan == plan && !pass.guards.isEmpty()) copy.removeAll(pass.guards);
    }

    // Like AiCommit399s28.Opposition, consult every hostile division index, even
    // when the province display omits a third country. Also protect contested
    // cells and enemy moves into an apparently empty corridor. No turn cache.
    private void index() {
        for (int c = 1; c < CFG.game.getCivsSize(); c++) {
            if (!FrontlineRules.valid(c) || !DivisionRuntime.active(c)) continue;
            boolean hostile = c != civ && CFG.game.getCivsAtWar(civ, c);
            DivisionModel$State s = DivisionRuntime.state(c);
            if (hostile) opponents.add(s);
            for (Object item : s.orders) {
                DivisionModel$Order order = (DivisionModel$Order) item;
                if (order.divisions == null || order.divisions.isEmpty()) continue;
                if (hostile || order.battleDays397k > 0 || order.combatSuspended) engaged.add(order.to);
            }
        }
        indexed = true;
    }

    private boolean clear(int cell) {
        Province p = FrontlineRules.province(cell);
        if (p == null || FrontlineRules.enemyAt(p, civ)) return false;
        if (!indexed) index();
        if (engaged.contains(cell)) return false;
        for (DivisionModel$State enemy : opponents) {
            for (Object item : ArmyIndex371.candidates(enemy, cell)) {
                DivisionModel$Division d = (DivisionModel$Division) item;
                if (d != null && d.province == cell && d.men > 0) return false;
            }
        }
        return true;
    }

    private boolean unopposed(int cell, int except) {
        Province p = FrontlineRules.province(cell);
        for (int i = 0; i < p.getNeighboringProvincesSize(); i++) {
            int neighbor = p.getNeighboringProvinces(i);
            if (neighbor != except && BattlePlans.land(neighbor) && !clear(neighbor)) return false;
        }
        return true;
    }

    private boolean opening(int country, int from, int to) {
        if (civ != country || plan != PlanOrders.issuing398u() || !plan.enabled || ArmyTransit.onMission())
            return false;
        Integer start = distance.get(from), end = distance.get(to);
        return start != null && end != null && end < start
                && BattlePlans.own(civ, from) && BattlePlans.adjacent(from, to)
                && BattlePlans.openLandEdge399q(civ, from, to) && BattlePlans.enemy(civ, to, -1)
                && clear(to) && clear(from) && world.moveAllowed(from, to);
    }

    private boolean eligible(DivisionModel$Division d) {
        return available.contains(d.id) && !AiCommit399s28.reserved(d)
                && d.marchTarget == 0 && d.supplyShortage == 0;
    }

    // Called once per candidate edge, before evaluating the divisions. Keep the
    // stance threshold for a mixed batch. attack(d, 0) still requires >20% of
    // current capacity. Native equipment, supply, width, odds and issue follow.
    static double organization(int civ, int from, int to, double stance) {
        PlayerMomentum399s31 pass = current.get();
        if (pass == null || pass.civ != civ || pass.plan != PlanOrders.issuing398u()) return stance;
        stance = FrontWave399s25.organization(pass.plan.stance);
        if (!pass.opening(civ, from, to)) return stance;
        boolean found = false;
        for (Object item : ArmyIndex371.candidates(pass.state, from)) {
            DivisionModel$Division d = (DivisionModel$Division) item;
            if (d == null || d.province != from || d.men <= 0 || d.moving || !pass.roster.contains(d.id)) continue;
            if (!pass.eligible(d)) return stance;
            found = true;
        }
        return found && pass.unopposed(from, to) && pass.unopposed(to, from) ? 0.0 : stance;
    }

    // Only the failed supported() branch for a stationary recent captor reaches
    // this hook. Never waive the pause when leaving an exposed flank.
    static boolean follow(int civ, int from, int to, DivisionModel$Division d) {
        PlayerMomentum399s31 pass = current.get();
        return pass != null && d.province == from && pass.eligible(d)
                && pass.opening(civ, from, to) && pass.unopposed(from, to) && pass.unopposed(to, from)
                && AttackReadiness.supplied(civ, d) && Organization399s28.ready(d);
    }

    // A threatened last post passed needed(), but its relief cannot count
    // towards pace until paired() has placed it. Defer only the route preview.
    // The actual issue still checks supported() and paired cancels on failure.
    static boolean preview(int civ, int from, int to, List<Long> ids) {
        PlayerMomentum399s31 pass = current.get();
        if (pass == null || ids.size() != 1 || !pass.opening(civ, from, to)) return false;
        DivisionModel$Division d = DivisionModel.find(pass.state, ids.get(0));
        return d != null && d.province == from && pass.eligible(d);
    }
}
