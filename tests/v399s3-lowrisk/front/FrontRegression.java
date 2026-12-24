package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FrontRegression {
    private static final Class<?> PLAN = gameClass("BattlePlans$Plan");
    private static final Class<?> STATE = gameClass("DivisionModel$State");
    private static final int FRIENDLY = 1;
    private static final int ENEMY = 2;
    private static final int START = 2;
    private static final int SIX_AWAY = START + 6;
    private static final int FIVE_AWAY = START + 5;
    private static final List<Integer> GOALS = List.of(20);
    private static final List<List<Integer>> STAGES = List.of(List.of(21), List.of(22));
    private static final List<Order> ORDERS = new ArrayList<>();
    private static boolean candidate;

    private record Order(
            String kind, boolean ai, boolean marine, boolean fallback, List<Integer> front) {}

    private static Class<?> gameClass(String name) {
        try {
            return Class.forName(FrontRegression.class.getPackageName() + "." + name);
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Field field(String name) {
        try {
            Field field = PLAN.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object invoke(
            String type, String name, Class<?>[] signature, Object... arguments) {
        try {
            Method method = gameClass(type).getDeclaredMethod(name, signature);
            method.setAccessible(true);
            return method.invoke(null, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object get(Object plan, String name) {
        try {
            return field(name).get(plan);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void put(Object plan, String name, Object value) {
        try {
            field(name).set(plan, value);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> front(Object plan) {
        return (List<Integer>) get(plan, "front");
    }

    private static void same(Object actual, Object expected, String message) {
        if (!expected.equals(actual))
            throw new AssertionError(message + " expected " + expected + ", got " + actual);
    }

    private static Object plan(
            boolean enabled, int anchor, List<Integer> goals, List<List<Integer>> stages)
            throws Exception {
        Constructor<?> ctor = PLAN.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object plan = ctor.newInstance();
        put(plan, "id", 31L);
        put(plan, "armySlot", 41L);
        put(plan, "enemy", ENEMY);
        put(plan, "front", new ArrayList<>(List.of(anchor)));
        put(plan, "goals", new ArrayList<>(goals));
        List<List<Integer>> stageCopies = new ArrayList<>();
        for (List<Integer> stage : stages) stageCopies.add(new ArrayList<>(stage));
        put(plan, "stages", stageCopies);
        put(plan, "units", new ArrayList<>(List.of(51L)));
        put(plan, "enabled", enabled);
        put(plan, "holdUntilWar", true);
        put(plan, "prepared", 18);
        put(plan, "planningCarry376", 2);
        put(plan, "ready398t", 7);
        put(plan, "status", "计划已绘制");
        return plan;
    }

    private static Object saveAndRead(Object plan) throws Exception {
        same(
                ObjectStreamClass.lookup(PLAN).getSerialVersionUID(),
                1L,
                "keep Plan serialization version");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(bytes)) {
            out.writeObject(plan);
        }
        try (var in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();
        }
    }

    // ASM routes only the downstream movement endpoints here. The plan state machine stays native.
    public static void order(Object plan, String name, boolean ai) {
        ORDERS.add(
                new Order(
                        name,
                        ai,
                        (Boolean) get(plan, "marine"),
                        (Boolean) get(plan, "fallback"),
                        List.copyOf(front(plan))));
    }

    private static void step(Object plan, boolean ai) {
        ORDERS.clear();
        invoke(
                "ArmySlots",
                "step",
                new Class<?>[] {int.class, PLAN, boolean.class},
                FRIENDLY,
                plan,
                ai);
    }

    private static void checkPlan(Object plan, boolean enabled, int anchor) {
        same(front(plan), List.of(anchor), "front");
        same(get(plan, "goals"), GOALS, "goals");
        same(get(plan, "stages"), STAGES, "stages");
        same(get(plan, "enabled"), enabled, "enabled");
        same(get(plan, "holdUntilWar"), true, "holdUntilWar");
        same(get(plan, "prepared"), 18, "prepared");
        same(get(plan, "planningCarry376"), 2, "planning carry");
        same(get(plan, "ready398t"), 7, "ready");
        same(get(plan, "units"), List.of(51L), "membership");
        same(get(plan, "armySlot"), 41L, "army slot");
    }

    private static void checkLost(Object plan, boolean enabled) {
        same(ORDERS, List.of(), "disconnected front produces no orders");
        if (candidate) {
            checkPlan(plan, enabled, START);
        } else {
            same(front(plan), List.of(), "baseline erases anchor");
            same(get(plan, "goals"), List.of(), "baseline erases current goals");
            same(get(plan, "stages"), List.of(), "baseline erases future stages");
            same(get(plan, "enabled"), false, "baseline disables plan");
            same(get(plan, "holdUntilWar"), false, "baseline resets hold");
            same(get(plan, "prepared"), 0, "baseline resets preparation");
            same(get(plan, "planningCarry376"), 0, "baseline resets carry");
            same(get(plan, "ready398t"), 0, "baseline resets readiness");
        }
    }

    private static void testLossAndReturn(boolean enabled, int reconnectAt) throws Exception {
        Object plan = plan(enabled, START, GOALS, STAGES);
        CFG.game.straightBorder(SIX_AWAY); // A real border remains outside the five-hop window.
        step(plan, false);
        checkLost(plan, enabled);
        String statusAfterLoss = (String) get(plan, "status");
        plan = saveAndRead(plan);
        same(get(plan, "status"), statusAfterLoss, "status survived serialization");
        checkLost(plan, enabled);
        step(plan, false);
        checkLost(plan, enabled);

        CFG.game.straightBorder(reconnectAt);
        step(plan, false);
        if (candidate) {
            checkPlan(plan, enabled, reconnectAt);
            if (statusAfterLoss.equals(get(plan, "status"))) {
                throw new AssertionError("connected front still says it is lost");
            }
            boolean offense = ORDERS.stream().anyMatch(order -> order.kind().equals("execute"));
            same(offense, enabled, "explicit pause survives reconnection");
        } else {
            same(front(plan), List.of(), "baseline cannot reconnect");
            same(ORDERS, List.of(), "baseline keeps lost plan inert");
        }
        System.out.printf(
                "PASS %s loss, save/reload, six-hop disconnection, restored at distance %d%n",
                enabled ? "active" : "paused", reconnectAt - START);
    }

    private static void testSearch() {
        for (int edge : List.of(FIVE_AWAY, SIX_AWAY)) {
            CFG.game.straightBorder(edge);
            Set<Integer> result = new LinkedHashSet<>();
            invoke(
                    "ArmySlots",
                    "nearestFront",
                    new Class<?>[] {int.class, int.class, Set.class, Set.class},
                    FRIENDLY,
                    ENEMY,
                    Set.of(START),
                    result);
            same(result, edge == SIX_AWAY ? Set.of() : Set.of(edge), "native border search");
        }
        System.out.println("PASS native search at ordinary and six-province distances");
    }

    private static void testRefreshResult() throws Exception {
        if (!candidate) return;
        Class<?>[] signature = {int.class, PLAN, STATE, boolean.class};
        Object plan = plan(true, START, GOALS, STAGES);
        CFG.game.straightBorder(SIX_AWAY);
        Object connected =
                invoke("ArmySlots", "refreshFront", signature, FRIENDLY, plan, null, true);
        same(connected, false, "live refresh returns disconnected");
        checkPlan(plan, true, START);
        CFG.game.straightBorder(FIVE_AWAY);
        connected = invoke("ArmySlots", "refreshFront", signature, FRIENDLY, plan, null, true);
        same(connected, true, "live refresh returns connected");
        checkPlan(plan, true, FIVE_AWAY);
        System.out.println("PASS direct live refresh result with preserved plan");
    }

    private static void testStages() throws Exception {
        CFG.game.straightBorder(3);
        Object plan = plan(true, START, List.of(3), List.of(List.of(4), List.of(5)));
        invoke("ArmySlots", "advanceStages", new Class<?>[] {int.class, PLAN}, FRIENDLY, plan);
        same(front(plan), List.of(3), "completed goal becomes front");
        same(get(plan, "goals"), List.of(4), "next goal");
        same(get(plan, "stages"), List.of(List.of(5)), "remaining stage order");

        Object atTurn = plan(true, START, List.of(3), List.of(List.of(4), List.of(5)));
        step(atTurn, false);
        same(front(atTurn), List.of(3), "turn processing follows newly advanced front");
        same(get(atTurn, "goals"), List.of(4), "turn processes advance");
        same(
                ORDERS,
                List.of(new Order("execute", false, false, false, List.of(3))),
                "one attack dispatch on new stage");
        Object paused = plan(false, START, List.of(3), List.of(List.of(4), List.of(5)));
        step(paused, false);
        same(get(paused, "goals"), List.of(3), "paused plan cannot consume completed goal");
        same(
                ORDERS.stream().anyMatch(order -> order.kind().equals("execute")),
                false,
                "paused plan never attacks");

        CFG.game.straightBorder(SIX_AWAY);
        Object reachableAfterAdvance =
                plan(true, FIVE_AWAY, List.of(3), List.of(List.of(9), List.of(10)));
        step(reachableAfterAdvance, false);
        same(front(reachableAfterAdvance), List.of(SIX_AWAY), "new stage follows a reachable line");
        same(get(reachableAfterAdvance, "goals"), List.of(9), "new stage goal");
        same(get(reachableAfterAdvance, "stages"), List.of(List.of(10)), "future stage remains");
        same(
                ORDERS,
                List.of(new Order("execute", false, false, false, List.of(SIX_AWAY))),
                "offensive order uses refreshed new stage");

        Object movedAfterAdvance =
                plan(true, FIVE_AWAY, List.of(START), List.of(List.of(20), List.of(21)));
        step(movedAfterAdvance, false);
        if (candidate) {
            same(
                    front(movedAfterAdvance),
                    List.of(START),
                    "achieved objective remains as the new anchor");
            same(
                    get(movedAfterAdvance, "goals"),
                    List.of(20),
                    "new stage goal waits for reconnection");
            same(get(movedAfterAdvance, "stages"), List.of(List.of(21)), "future stage waits too");
            same(ORDERS, List.of(), "new stage cannot issue commands from an out-of-range anchor");
            CFG.game.straightBorder(FIVE_AWAY);
            step(movedAfterAdvance, false);
            same(front(movedAfterAdvance), List.of(FIVE_AWAY), "new stage reconnects within range");
            same(
                    ORDERS,
                    List.of(new Order("execute", false, false, false, List.of(FIVE_AWAY))),
                    "resumed new stage uses current front");
        } else {
            same(front(movedAfterAdvance), List.of(), "baseline erases the new stage anchor");
            same(ORDERS, List.of(), "baseline cannot dispatch after losing the new stage");
        }
        System.out.println("PASS completed stages and explicit pause");
    }

    private static void testMarshalProjection() throws Exception {
        CFG.game.straightBorder(14);
        Object temp = plan(true, START, GOALS, STAGES);
        invoke(
                "ArmySlots",
                "followFront",
                new Class<?>[] {int.class, PLAN, STATE},
                FRIENDLY,
                temp,
                null);
        same(front(temp), List.of(), "temporary projection uses empty result");
        Object result =
                invoke(
                        "Marshal389",
                        "follow",
                        new Class<?>[] {int.class, STATE, int.class, List.class, List.class},
                        FRIENDLY,
                        null,
                        ENEMY,
                        List.of(START),
                        List.of());
        same(result, List.of(), "native marshal absent front");

        CFG.game.straightBorder(START);
        result =
                invoke(
                        "Marshal389",
                        "follow",
                        new Class<?>[] {int.class, STATE, int.class, List.class, List.class},
                        FRIENDLY,
                        null,
                        ENEMY,
                        List.of(START),
                        List.of());
        same(result, List.of(START), "native marshal active front");
        System.out.println("PASS legacy followFront wrapper and real marshal projection");
    }

    private static void testOtherModes() throws Exception {
        CFG.game.straightBorder(14);
        for (String mode : List.of("fallback", "marine")) {
            Object plan = plan(true, START, GOALS, STAGES);
            put(plan, mode, true);
            boolean ai = mode.equals("marine");
            step(plan, ai);
            checkPlan(plan, true, START);
            List<Order> expected =
                    ai
                            ? List.of(new Order("execute", true, true, false, List.of(START)))
                            : List.of(
                                    new Order("reinforce", false, false, true, List.of(START)),
                                    new Order("gather", false, false, true, List.of(START)),
                                    new Order("defend", false, false, true, List.of(START)));
            same(ORDERS, expected, mode + " order path is unaffected");
        }
        System.out.println("PASS fallback and marine order dispatch");
    }

    public static void main(String[] args) throws Exception {
        candidate = args[0].equals("candidate");
        testLossAndReturn(true, FIVE_AWAY);
        testLossAndReturn(false, FIVE_AWAY);
        testLossAndReturn(false, START);
        testSearch();
        testRefreshResult();
        testStages();
        testMarshalProjection();
        testOtherModes();
        System.out.println("PASS " + args[0] + " front-plan regression");
    }
}
