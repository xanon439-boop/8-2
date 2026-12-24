package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Run both production planners together. Host doubles below model one AI army,
 * diplomacy, movement checks, supply and accepted orders. No engine turn runs:
 * we advance a successful march by hand and inspect the wave passed to assault.
 */
public final class ReliefScenarios {
    static Game g;

    // AI 1 defends province 1 against 6 and 7. The reserve at 2 can reach
    // ally 2's front at 5 via home province 3 and allied province 4.
    static void start(int size) {
        CFG.game = g = new Game();
        g.add(1, 1); g.add(2, 1); g.add(3, 1);
        g.add(4, 2); g.add(5, 2); g.add(6, 3); g.add(7, 3); g.add(8, 4);
        g.edge(1, 2); g.edge(2, 3); g.edge(3, 4); g.edge(4, 5); g.edge(5, 6);
        g.edge(1, 6); g.edge(1, 7); g.edge(1, 8);
        g.p[6].troops[3] = 100;
        for (int i = 1; i <= size; i++) {
            g.army.add(new DivisionModel$Division(i, i > size - 2 ? 2 : 1));
        }
        if (size > 0) unit(1).entrenchment = 50;
        AiWarfareConfig399s11.landEnabled = AiWarfareConfig399s11.evacuateBeforeAssault = true;
    }

    static DivisionModel$Division unit(int id) { return g.army.get(id - 1); }

    static Set<Long> plan(int moves) {
        int before = g.reserved;
        g.trace = "";
        g.wave.clear();
        List<DivisionModel$Division> army = Collections.unmodifiableList(g.army);
        Set<Long> guard = AiFront399s19.prepareAttack(1, army);
        assert g.prepared != army && g.trace.equals(
                AiWarfareConfig399s11.evacuateBeforeAssault && !army.isEmpty() ? "GEPA" : "GPA") : g.trace;
        assert g.reserved - before == moves : g.reserved - before;
        for (DivisionModel$Order o : g.state.orders) assert guard.containsAll(o.divisions);
        return guard;
    }

    static void wave(Long... expected) {
        assert g.wave.equals(Arrays.asList(expected)) : g.wave;
    }

    static void flank() {
        start(0);
        plan(0); wave();
        start(4);
        unit(1).entrenchment = 0;
        unit(2).entrenchment = 80;
        g.garrison = Collections.singleton(3L);
        g.evacuate = 4L;
        g.attackOrder = true;
        Set<Long> guard = plan(0);
        wave(1L); // 2 held back for the first wave only. A new assault order protects 1.
        assert guard.equals(new HashSet<>(Arrays.asList(1L, 3L, 4L))) : guard;

        start(4);
        g.garrison = Collections.singleton(2L);
        plan(1); wave(1L, 4L); // existing garrison already covers the front
        start(4);
        g.evacuate = 1L;
        plan(1); wave(4L); // the retreating veteran cannot cover for 2
        start(4);
        g.state.orders.add(new DivisionModel$Order(1, 2, 1L));
        plan(1); wave(4L); // neither can a defender already ordered away

        start(8);
        unit(2).moving = true;
        unit(3).rail398t = new int[1];
        unit(4).pending = true;
        unit(5).marchTarget = 10;
        unit(6).retreatPort = 3;
        g.state.orders.add(new DivisionModel$Order(2, 1, 7L));
        g.evacuate = 8L;
        guard = plan(0);
        wave(); // 1 is the last stationary defender
        assert guard.contains(7L) && guard.contains(8L);

        start(3);
        g.p[6].troops[3] = 0;
        g.p[6].troops[4] = g.p[8].troops[4] = 500;
        plan(0); wave(1L, 2L, 3L); // neutral forces do not count
        g.p[6].troops[3] = 1;
        g.p[1].neighbors.remove(Integer.valueOf(7));
        g.p[1].neighbors.add(6);
        plan(0); wave(1L, 2L, 3L); // duplicate edge does not make two enemy provinces
    }

    static void march() {
        start(8);
        assert AllyRelief399s19.handles(1);
        for (int next = 3; next <= 5; next++) {
            Set<Long> guard = plan(1);
            assert guard.contains(7L) && g.state.orders.size() == 1;
            wave(2L, 3L, 4L, 5L, 6L, 8L);
            DivisionModel$Order step = g.state.orders.get(0);
            assert step.from == next - 1 && step.to == next && step.divisions.contains(7L);
            Game_Calendar.TURN_ID++;
            plan(0); // still pending, no duplicate column even on the next turn
            assert g.state.orders.size() == 1;
            g.state.orders.clear();
            unit(7).province = next;
            Game_Calendar.TURN_ID++;
        }
        Set<Long> guard = plan(0);
        assert !guard.contains(7L) && g.state.orders.isEmpty();
        wave(2L, 3L, 4L, 5L, 6L, 8L); // one exit: hold only until the assault is over
        start(8); plan(1); // new game, same turn number
        g.state.orders.clear();
        plan(0); // duplicate invocation even without a pending order
        Game_Calendar.TURN_ID++;
        plan(1);
    }

    static void sameTurnReload() {
        start(8);
        plan(1);
        DivisionModel$State previous = g.state;
        // Loading a save can replace the army state without replacing CFG.game
        // or changing the turn number, country, or division IDs.
        g.state = new DivisionModel$State();
        g.garrison = Collections.singleton(7L);
        plan(1);
        assert previous.orders.size() == 1 && previous.orders.get(0).divisions.contains(7L);
        assert g.state.orders.size() == 1 && g.state.orders.get(0).divisions.contains(8L);
        g.state.orders.clear();
        plan(0);
        assert g.state.orders.isEmpty();
    }

    static void post(int size) {
        start(size);
        unit(2).province = 5;
        g.add(9, 2);
        g.edge(5, 9); // two allied exits, one enemy
    }

    static void checkPost(boolean held) {
        Set<Long> guard = plan(0);
        assert guard.contains(2L) == held : guard;
        assert !g.wave.contains(2L) : g.wave;
    }

    static void arrivals() {
        post(4); checkPost(true);
        post(3); checkPost(false);
        post(4); g.p[5].overloaded = true; checkPost(false);
        post(4); g.p[5].access = false; checkPost(false);
        post(4); g.add(10, 3); g.edge(5, 7); g.edge(5, 10); checkPost(false);
        // An unsafe post cannot cancel an older assignment or evacuation.
        post(8);
        g.p[5].access = false;
        unit(3).province = unit(4).province = unit(5).province = 5;
        g.garrison = Collections.singleton(3L);
        g.evacuate = 4L;
        g.state.orders.add(new DivisionModel$Order(5, 4, 5L));
        Set<Long> guard = plan(0);
        assert guard.equals(new HashSet<>(Arrays.asList(3L, 4L, 5L))) : guard;
        wave(6L, 7L, 8L);
    }

    static void industry() {
        start(8);
        g.p[2].value = 6;
        unit(8).province = 1; // only one local defender
        Set<Long> guard = plan(0);
        assert guard.contains(7L) && !g.wave.contains(7L);
        start(8);
        g.p[2].value = 7;
        unit(6).province = 2;
        unit(6).volunteerFrom340 = 2; // cannot count as the home defender
        guard = plan(1);
        assert guard.contains(7L) && !g.wave.contains(7L);
        assert g.state.orders.get(0).divisions.contains(8L);
        start(8);
        g.p[2].value = 5.99;
        plan(1);
        assert g.state.orders.get(0).divisions.contains(7L);
    }

    static void priority() {
        // Two equally close targets. Prefer an undefended front, then give
        // a threatened capital precedence unless its supply access is cut.
        start(8);
        unit(7).province = 4;
        g.add(9, 2); g.edge(4, 9); g.edge(9, 6);
        g.p[5].troops[2] = 100;
        plan(1);
        assert g.state.orders.remove(0).to == 9;
        Game_Calendar.TURN_ID++;
        g.c[2].capital = 5;
        plan(1);
        assert g.state.orders.remove(0).to == 5;
        Game_Calendar.TURN_ID++;
        g.p[5].access = false;
        plan(1);
        assert g.state.orders.remove(0).to == 9;
    }

    static void restrictions() {
        start(8); g.sharedWar = false; plan(0);
        start(8); g.c[2].alliance = 0; assert !AllyRelief399s19.handles(1); plan(0);
        start(8); g.p[4].owner = 4; plan(0);
        start(8); g.p[4].sea = true; plan(0);
        start(8); g.p[4].passable = false; plan(0);
        start(8); g.p[5].unsafe = true; plan(0);
        start(8); g.p[4].access = false; plan(0);
        // The short path via 4 is cut off. A longer, supplied route still works.
        g.add(9, 1); g.add(10, 2); g.add(11, 2);
        g.edge(2, 9); g.edge(9, 10); g.edge(10, 11); g.edge(11, 5);
        Game_Calendar.TURN_ID++;
        plan(1);
        assert g.state.orders.get(0).to == 9;
        start(8); g.p[5].capacity = 4999; plan(0); // free now, overloaded after arrival
        start(8); g.p[3].capacity = 0; plan(0);
        start(8); g.p[2].fort = 1; plan(0);
        start(8); g.p[2].port = 1; plan(0);
        start(8); g.c[1].capital = 2; plan(0);
        start(8); g.edge(2, 6); plan(0);
        start(8); unit(7).retreatTurn = Game_Calendar.TURN_ID; unit(8).volunteerFrom340 = 2; plan(0);
        start(8); unit(7).staged180 = 1; unit(8).ferryCoast = 4; plan(0);
        start(8); g.garrison = Collections.singleton(7L); g.evacuate = 8L; plan(0);
        start(8); g.reject = true;
        Set<Long> guard = plan(0);
        assert g.attempts > 0 && guard.isEmpty() && g.state.orders.isEmpty();
        wave(2L, 3L, 4L, 5L, 6L, 7L, 8L);
    }

    static void budgets() {
        start(3); plan(0);
        start(4); unit(1).province = 4; g.garrison = Collections.singleton(1L); plan(0);
        start(4);
        // A crossing to a separate allied province consumes the single slot.
        g.add(9, 2); g.edge(3, 9);
        unit(1).province = 3;
        g.state.orders.add(new DivisionModel$Order(3, 9, 1L));
        plan(0);
        for (int size : new int[]{10, 20, 30, 40}) {
            start(size);
            // Three additional, independent sources and goals.
            for (int i = 0; i < 3; i++) {
                int home = 9 + 2 * i;
                g.add(home, 1); g.add(home + 1, 2);
                g.edge(home, home + 1); g.edge(home + 1, 6);
                unit(i + 2).province = home;
            }
            int limit = Math.min(3, size / 10);
            plan(limit);
            assert g.state.orders.size() == limit;
        }
    }

    static void fallback() {
        assert !AllyRelief399s19.handles(1);
        Set<Long> guard = AiFront399s19.prepareAttack(1, g.army);
        assert g.trace.equals("PLG") && g.prepared == g.army && guard == g.garrison;
        assert g.attempts == 0;
    }

    public static void main(String[] args) {
        flank();
        march();
        sameTurnReload();
        arrivals();
        industry();
        priority();
        restrictions();
        budgets();
        start(8); AiWarfareConfig399s11.landEnabled = false; fallback();
        start(8); g.human = true; fallback();
        start(8); g.player = true; fallback();
        start(8); g.c[1].war = false; fallback();
        start(8); AiWarfareConfig399s11.evacuateBeforeAssault = false; plan(1);
    }
}

class CFG { static Game game; }
class Game_Calendar { static int TURN_ID = 1; }

class Game {
    Civilization[] c = {null, new Civilization(1), new Civilization(1),
                        new Civilization(0), new Civilization(0)};
    Province[] p = new Province[16];
    List<DivisionModel$Division> army = new ArrayList<>(), prepared;
    DivisionModel$State state = new DivisionModel$State();
    Set<Long> garrison = Collections.emptySet();
    List<Long> wave = new ArrayList<>();
    String trace = "";
    int attempts, reserved;
    long evacuate;
    boolean sharedWar = true, player, human, attackOrder, reject;

    void add(int id, int owner) {
        p[id] = new Province(owner);
        c[owner].provinces.add(id);
    }
    void edge(int a, int b) { p[a].neighbors.add(b); p[b].neighbors.add(a); }
    boolean getCivsAreAllied(int a, int b) {
        return c[a].alliance > 0 && c[a].alliance == c[b].alliance;
    }
    boolean getCivsAtWar(int a, int b) {
        if (a == 3) return b != 3 && getCivsAtWar(b, a);
        return b == 3 && (a == 1 || a == 2 && sharedWar) && c[a].war;
    }
    int getCivsSize() { return c.length; }
    Civilization getCiv(int id) { return c[id]; }
    Province getProvince(int id) { return p[id]; }
}

class Province {
    int owner, fort, port, capacity = 5000;
    double value;
    int[] troops = new int[5];
    boolean sea, unsafe, overloaded, passable = true, access = true;
    List<Integer> neighbors = new ArrayList<>();
    Province(int owner) { this.owner = owner; }
    int getCivID() { return owner; }
    int getArmyCivID(int c) { return troops[c]; }
    int getNeighboringProvincesSize() { return neighbors.size(); }
    int getNeighboringProvinces(int i) { return neighbors.get(i); }
    boolean getIsCapital() { return false; }
    int getLevelOfFort() { return fort; }
    int getLevelOfPort() { return port; }
}

class Civilization {
    int alliance, capital = -1;
    boolean war = true;
    List<Integer> provinces = new ArrayList<>();
    Civilization(int alliance) { this.alliance = alliance; }
    int getAllianceID() { return alliance; }
    int getCapitalProvinceID() { return capital; }
    int getNumOfProvinces() { return provinces.size(); }
    int getProvinceID(int i) { return provinces.get(i); }
    boolean isAtWar() { return war; }
}

class DivisionModel$Division {
    long id, marchTarget, staged180, stagingRoute180, retreatLanding;
    int men = 5000, province, retreatPort, ferryCoast, volunteerFrom340, retreatTurn = Integer.MIN_VALUE;
    boolean moving, pending;
    int[] rail398t;
    double entrenchment;
    DivisionModel$Division(long id, int province) { this.id = id; this.province = province; }
}
class DivisionModel$Order {
    int from, to;
    List<Long> divisions;
    DivisionModel$Order(int from, int to, long id) {
        this.from = from;
        this.to = to;
        divisions = Collections.singletonList(id);
    }
}
class DivisionModel$State { List<DivisionModel$Order> orders = new ArrayList<>(); }
class DivisionRuntime$World { DivisionRuntime$World(int c) {} }
class DivisionRuntime {
    static boolean active(int c) { return c == 1; }
    static DivisionModel$State state(int c) { assert c == 1; return CFG.game.state; }
}
class AiWarfareConfig399s11 {
    static boolean landEnabled, evacuateBeforeAssault;
    static void ensureLoaded() {}
    static boolean isHumanCiv(int c) { return CFG.game.human; }
}
class ArmyStrategy { static boolean ai(int c) { return !CFG.game.player; } }
class Army333 {
    static double value(int civId, int province, int capital) {
        assert civId == 1 && capital == CFG.game.c[1].capital;
        return CFG.game.p[province].value;
    }
}
class ArmyRules399s9c { static boolean own(DivisionModel$Division d) { return d.volunteerFrom340 == 0; } }
class Land397l { static boolean pending(DivisionModel$Division d) { return d.pending; } }
class DivisionManeuver {
    static boolean recentRetreat(DivisionModel$Division d, int turn) {
        return d.retreatTurn <= turn && (long) turn - d.retreatTurn <= 6;
    }
}
class FrontlineRules {
    static boolean valid(int c) { return c > 0 && c < CFG.game.getCivsSize(); }
    static Province province(int id) { return CFG.game.p[id]; }
    static boolean safe(int c, int id) {
        return BattlePlans.land(id) && !province(id).unsafe
                && (BattlePlans.own(c, id) || CFG.game.getCivsAreAllied(c, province(id).owner));
    }
}
class LandMarch {
    static boolean landStep(DivisionRuntime$World w, int from, int to) {
        return CFG.game.p[from].neighbors.contains(to) && CFG.game.p[to].passable;
    }
}
class DivisionLogistics {
    static boolean access(DivisionRuntime$World w, int id) { return CFG.game.p[id].access; }
}
class AiSupplyConfig399s13 { static void ensureLoaded() {} }
class AiSupplyBudget399s13 {
    static long capacity(int id) { return CFG.game.p[id].capacity; }
    static boolean isOverloadedForEvac(int id) { return CFG.game.p[id].overloaded; }
    static boolean sameNode(int a, int b) { return a == b; }
    static double projectedRatio(int id, long extra) { return (double) extra / capacity(id); }
    static long estimateDivisionTroops(DivisionModel$Division d) { return d.men; }
    static void reserveMove(int from, int to, long troops) {
        List<DivisionModel$Order> orders = CFG.game.state.orders;
        DivisionModel$Order last = orders.get(orders.size() - 1);
        assert last.from == from && last.to == to && troops == 5000;
        CFG.game.reserved++;
    }
}

class BattlePlans {
    static boolean land(int id) { return CFG.game.p[id] != null && !CFG.game.p[id].sea; }
    static boolean own(int c, int id) { return land(id) && CFG.game.p[id].owner == c; }
    static boolean enemy(int c, int id, int target) {
        int owner = CFG.game.p[id].owner;
        return land(id) && CFG.game.getCivsAtWar(c, owner) && (target < 0 || owner == target);
    }
    static boolean border(int c, int id, int target) {
        for (int n : CFG.game.p[id].neighbors) if (enemy(c, n, target)) return true;
        return false;
    }
    static boolean ready(int c, DivisionModel$Division d, boolean attack) {
        return !d.moving && d.rail398t == null && d.retreatPort == 0 && !d.pending && d.marchTarget == 0;
    }
    static void evacuateAiEncircled(int c, List<DivisionModel$Division> army, Set<Long> guard) {
        Game g = CFG.game;
        g.trace += "E";
        assert guard.equals(g.garrison);
        if (g.evacuate != 0) guard.add(g.evacuate);
    }
    static boolean issue(int c, int from, int to, List<Long> ids) {
        Game g = CFG.game;
        g.attempts++;
        assert ids.size() == 1 && g.p[from].neighbors.contains(to);
        assert own(c, to) || g.getCivsAreAllied(c, g.p[to].owner);
        assert g.army.get(ids.get(0).intValue() - 1).province == from;
        if (g.reject) return false;
        for (DivisionModel$Order o : g.state.orders) if (o.from == from && o.to == to) return false;
        g.state.orders.add(new DivisionModel$Order(from, to, ids.get(0)));
        return true;
    }
}
class AiGarrisons {
    static Set<Long> assign(int c, List<DivisionModel$Division> army) {
        CFG.game.trace += "G";
        return CFG.game.garrison;
    }
}
class Ai318 {
    static void prepare(int c, List<DivisionModel$Division> army) {
        CFG.game.trace += "P";
        CFG.game.prepared = army;
    }
}
class AiLandEnhancer399s11 {
    static int attack(int c, List<DivisionModel$Division> army) {
        CFG.game.trace += "L";
        assert army == CFG.game.prepared;
        return 0;
    }
}
class AiAssault288 {
    static int attack(int c, List<DivisionModel$Division> army) {
        Game g = CFG.game;
        g.trace += "A";
        assert army == g.prepared;
        for (DivisionModel$Division d : army) g.wave.add(d.id);
        if (g.attackOrder) g.state.orders.add(new DivisionModel$Order(1, 6, g.wave.get(0)));
        return army.size();
    }
}
