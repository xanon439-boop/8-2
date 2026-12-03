package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class EconomyRegression {
    private static final int COUNTRY = 1;
    private static final int CAPACITY = 450;
    private static final int INITIAL_PP = 1000;
    private static final String SUPPLY_KEY = "emergency_supply";
    private static final Class<?> DESK = DecisionDesk.class;
    private static final Class<?> STATUS = nested("Status");
    private static final Class<?> ORDER = nested("Decision");
    private static final Object SUPPLY = supplyOrder();

    private static Class<?> nested(String name) {
        try {
            return Class.forName(DESK.getName() + "$" + name);
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object supplyOrder() {
        try {
            Field field = ORDER.getDeclaredField("SUPPLY");
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object call(
            Class<?> owner,
            String name,
            Object instance,
            Class<?>[] signature,
            Object... arguments) {
        try {
            Method method = owner.getDeclaredMethod(name, signature);
            method.setAccessible(true);
            return method.invoke(instance, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static boolean patched;

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    private static void reset(double fuel, int points) {
        CampaignTrade.abortPreview = false;
        CampaignTrade.afterPost = null;
        CFG.lastFailure = null;
        FieldTouch.lastMessage = null;
        CFG.game = new Game();
        IndustryRules.state = new IndustryRules.Country();
        IndustryRules.state.stock = fuel;
        IndustryRules.state.equipmentStock[5] = fuel;
        IndustryRules.state.equipmentStock[0] = 100;
        Game_Calendar.TURN_ID = 100;
        PoliticalPower.set(COUNTRY, points);
        DecisionsUi.reset();
        FuelStorage.invalidateCapacity();
    }

    private static int cooldown() {
        return DecisionsUi.cooldownLeft(COUNTRY, SUPPLY_KEY);
    }

    private static Object status() {
        try {
            Constructor<?> constructor = STATUS.getDeclaredConstructor(int.class);
            constructor.setAccessible(true);
            return constructor.newInstance(COUNTRY);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static boolean ready(Object status) {
        return (Boolean) call(STATUS, "ready", status, new Class<?>[] {ORDER}, SUPPLY);
    }

    private static String reason(Object status) {
        return (String) call(STATUS, "reason", status, new Class<?>[] {ORDER}, SUPPLY);
    }

    private static boolean matches(Object status, Object other) {
        return (Boolean) call(STATUS, "matches", status, new Class<?>[] {STATUS}, other);
    }

    private static boolean execute(Object status) {
        return (Boolean) call(DESK, "apply", null, new Class<?>[] {STATUS, ORDER}, status, SUPPLY);
    }

    private static void balances(double fuel, int pp, int cooldown, String message) {
        check(
                Equipment.stock(COUNTRY, 5) == fuel && IndustryRules.state.stock == fuel,
                message + " fuel actual=" + Equipment.stock(COUNTRY, 5) + ", wanted=" + fuel);
        check(PoliticalPower.get(COUNTRY) == pp, message + " PP");
        check(cooldown() == cooldown, message + " cooldown");
    }

    private static void testWarSupport(Path advisorCatalog) throws IOException {
        reset(0, INITIAL_PP);
        var civ = CFG.game.civ;
        Advisors.loadFromJson(Files.readString(advisorCatalog));
        WarSupportRules.setBase(civ, 65);
        int initialGain = PoliticalPower.baseGain390(COUNTRY);
        check(Advisors.equip(COUNTRY, 0, "adv_propagandist"), "equip the official catalog propagandist");
        check(Math.abs(Advisors.warSupportBonus(COUNTRY) - 0.14) < 0.0001, "real advisor total");
        check(WarSupportRules.base(civ) == 65, "base value stays independent");
        check(WarSupportRules.value(civ) == (patched ? 79 : 65), "effective war support");
        int gain = PoliticalPower.baseGain390(COUNTRY);
        check(
                gain == (patched ? 67 : 61) && initialGain == 60,
                "75 percent PP threshold: base=" + initialGain + ", hired=" + gain);
        String description = WarSupportRules.hover(civ);
        check(description.contains("顾问修正：14.0%") == patched, "tooltip breakdown");

        Advisors.resetSession();
        check(
                WarSupportRules.value(civ) == (patched ? 79 : 65),
                "saved advisor remains applied once");
        WarSupportRules.setBase(civ, 95);
        check(WarSupportRules.value(civ) == (patched ? 100 : 95), "100 percent clamp");
        WarSupportRules.setBase(civ, 65);
        check(Advisors.equip(COUNTRY, 0, ""), "dismiss propagandist");
        check(
                WarSupportRules.value(civ) == 65
                        && PoliticalPower.baseGain390(COUNTRY) == initialGain,
                "dismiss removes modifier");
        System.out.println("PASS advisor hire, reload, clamp, dismissal and PP gain");
    }

    private static void testQuotesAndApply() {
        for (int room : new int[] {0, 10, 249, 250, 450}) {
            double before = CAPACITY - room;
            reset(before, INITIAL_PP);
            Object visible = status();
            boolean ready = !patched || room >= 250;
            check(ready(visible) == ready, "ready at " + room);
            if (!ready) check(reason(visible).contains("250"), "capacity reason");
            check(execute(visible) == ready, "apply at " + room);
            balances(
                    ready ? Math.min(before + 250, CAPACITY) : before,
                    ready ? INITIAL_PP - 400 : INITIAL_PP,
                    ready ? 10 : 0,
                    "room " + room);
        }
        reset(200, INITIAL_PP);
        Object ready = status();
        FuelStorage.set(COUNTRY, 201);
        check(matches(ready, status()) != patched, "UI sees capacity crossing");
        check(execute(ready) != patched, "quote rechecked during execution");
        if (patched) balances(201, INITIAL_PP, 0, "stale display");

        reset(0, INITIAL_PP);
        Object stale = status();
        check(execute(stale), "first click");
        check(!execute(stale), "second click rejected");
        if (patched) balances(250, 600, 10, "second click preserves successful purchase");

        reset(0, 399);
        check(!ready(status()), "cannot afford");
        check(!execute(status()), "execute rejects insufficient PP");
        balances(0, 399, 0, "insufficient PP");

        System.out.println(
                "PASS price, inventory boundary, stale display, cooldown and denied purchase");
    }

    private static void checkRefundNotice(String failure) {
        check(
                CFG.lastFailure != null && failure.equals(CFG.lastFailure.getMessage()),
                "original failure reaches player diagnostics");
        check("燃油未入库 · 花费已退回".equals(FieldTouch.lastMessage), "player refund is shown");
    }

    private static void seedFailingPersistence() {
        final int expiredTurn = Game_Calendar.TURN_ID - 1;
        DecisionsUi.COOLDOWNS.put(COUNTRY + ":" + SUPPLY_KEY, expiredTurn);
        IndustryRules.state.persistedDecisionCooldowns =
                new HashMap<>(Map.of(SUPPLY_KEY, expiredTurn)) {
                    @Override
                    public Integer put(String key, Integer value) {
                        Integer old = super.put(key, value);
                        if (key.equals(SUPPLY_KEY) && value > Game_Calendar.TURN_ID) {
                            throw new SyntheticFailure("persisted cooldown");
                        }
                        return old;
                    }
                };
    }

    private static void checkRestoredPersistence() {
        int expiredTurn = Game_Calendar.TURN_ID - 1;
        check(
                DecisionsUi.COOLDOWNS.get(COUNTRY + ":" + SUPPLY_KEY).equals(expiredTurn),
                "live cooldown entry restored");
        check(
                IndustryRules.state.persistedDecisionCooldowns.get(SUPPLY_KEY).equals(expiredTurn),
                "saved cooldown entry restored");
    }

    private static void testFailures() {
        if (!patched) return;
        reset(0, INITIAL_PP);
        IndustryRules.state.stock = 1e-8;
        CampaignTrade.abortPreview = true;
        check(!execute(status()), "injected inventory failure");
        check(
                Equipment.stock(COUNTRY, 5) == 0 && IndustryRules.state.stock == 1e-8,
                "both original balance fields restored");
        check(
                PoliticalPower.get(COUNTRY) == INITIAL_PP && cooldown() == 0,
                "failed inventory is free");
        checkRefundNotice("inventory preview");

        reset(10, INITIAL_PP);
        seedFailingPersistence();
        check(!execute(status()), "injected failure after persisted cooldown write");
        balances(10, INITIAL_PP, 0, "failed cooldown write");
        checkRestoredPersistence();
        checkRefundNotice("persisted cooldown");

        reset(10, INITIAL_PP);
        CampaignTrade.afterPost =
                () -> {
                    PoliticalPower.set(COUNTRY, 73);
                    DecisionsUi.setCooldown(COUNTRY, SUPPLY_KEY, 3);
                };
        check(!execute(status()), "ordinary adoption rejection");
        balances(10, 73, 3, "adoption false preserves later changes");
        check(CFG.lastFailure == null, "routine refusal has no exception");

        reset(10, INITIAL_PP);
        CFG.game.civ.wartime = true;
        seedFailingPersistence();
        try {
            DecisionsUi.ai(COUNTRY);
            throw new AssertionError("AI should propagate the genuine exception");
        } catch (SyntheticFailure failure) {
            check(
                    "persisted cooldown".equals(failure.getMessage()),
                    "AI receives the original exception");
        }
        balances(10, INITIAL_PP, 0, "failed AI cooldown write");
        checkRestoredPersistence();
        check(
                CFG.lastFailure == null && FieldTouch.lastMessage == null,
                "AI failure is left to its settlement caller");
        System.out.println(
                "PASS exact rollback, player diagnostics, ordinary refusal and AI exception"
                    + " propagation");
    }

    @SuppressWarnings("unchecked")
    private static void setSimulatedCapacity(int capacity) throws Exception {
        FuelStorage.capacity(COUNTRY);
        Field field = FuelStorage.class.getDeclaredField("capacityCache");
        field.setAccessible(true);
        ((Map<Integer, Integer>) field.get(null)).put(COUNTRY, capacity);
    }

    private static void testAi() throws Exception {
        reset(10, INITIAL_PP);
        CFG.game.civ.wartime = true;
        DecisionsUi.ai(COUNTRY);
        balances(260, 600, 10, "AI successful buy");
        DecisionsUi.ai(COUNTRY);
        balances(260, 600, 10, "AI no duplicate buy");

        reset(10, INITIAL_PP);
        CFG.game.civ.wartime = true;
        setSimulatedCapacity(100);
        DecisionsUi.ai(COUNTRY);
        balances(
                patched ? 10 : 100,
                patched ? INITIAL_PP : 600,
                patched ? 0 : 10,
                "AI storage failure");
        System.out.println(
                patched
                        ? "PASS real AI route uses the same full-delivery rule"
                        : "PASS baseline AI reproduces partial delivery at full cost");
    }

    private static void testDoubleClick() throws InterruptedException {
        if (!patched) return;
        reset(0, INITIAL_PP);
        var view = status();
        var start = new CountDownLatch(1);
        var count = new AtomicInteger();
        Runnable click =
                () -> {
                    try {
                        start.await();
                        if (execute(view)) count.incrementAndGet();
                    } catch (InterruptedException failure) {
                        throw new AssertionError(failure);
                    }
                };
        Thread first = new Thread(click);
        Thread second = new Thread(click);
        first.start();
        second.start();
        start.countDown();
        first.join();
        second.join();
        check(count.get() == 1, "concurrent clicks accepted exactly once");
        balances(250, 600, 10, "concurrent clicks");
        System.out.println("PASS concurrent execution accepts exactly one order");
    }

    public static void main(String[] args) throws Exception {
        patched = args[0].equals("candidate");
        testWarSupport(Path.of(args[1]));
        testQuotesAndApply();
        testAi();
        testFailures();
        testDoubleClick();
    }
}
