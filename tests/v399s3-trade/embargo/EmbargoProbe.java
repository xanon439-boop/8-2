package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

final class EmbargoProbe {
    private static final int BUYER = 1;
    private static final int SELLER = 3;
    private static final int STEEL = 0;
    private static final int AI_RESERVE = 1000;
    private static final Class<?>[] AI_SIGNATURE = {Game.class, int.class, IndustryRules.Country.class};

    private static void eq(int expected, int actual, String description) {
        if (expected != actual) throw new AssertionError(description + " expected " + expected + ", got " + actual);
    }

    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }

    private static void field(Class<?> type, Object receiver, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(receiver, value);
    }

    private static Object aiMethod(String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = Dip345.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, arguments);
    }

    private static void runAction(int action, int from, int target) throws Exception {
        Class<?> type = Class.forName(Dip345.class.getName() + "$" + action);
        var constructor = type.getDeclaredConstructor(int.class, int.class);
        constructor.setAccessible(true);
        ((Runnable) constructor.newInstance(from, target)).run();
    }

    private static TradeFixture.Fixture fixture() throws Exception {
        var fixture = new TradeFixture.Fixture(42, 80, 20, 0, 24, 0, 0, 0);
        for (int id = 1; id <= SELLER; ++id) {
            var civilization = fixture.game.getCiv(id);
            civilization.civGameData.sCivName = fixture.tags[id];
            field(Civilization.class, civilization, "iNumOfProvinces", 1);
        }
        field(IndustryRules.class, null, "indexedGame", fixture.game);
        Game_Calendar.TURN_ID = 42;
        return fixture;
    }

    private static void player(int cost) throws Exception {
        for (boolean buyerActs : new boolean[]{true, false}) {
            var fixture = fixture();
            int actor = buyerActs ? BUYER : SELLER;
            int target = buyerActs ? SELLER : BUYER;
            fixture.countries[SELLER].materialOrders = new HashMap<>(Map.of(fixture.tags[BUYER], new int[]{1, 0, 0, 0, 0, 0}));
            PoliticalPower.set(actor, cost - 1);
            runAction(10, actor, target);
            eq(cost - 1, PoliticalPower.get(actor), "rejected embargo leaves balance unchanged");
            check(!Dip345.embargoed(actor, target), "embargo rejected below threshold");
            eq(0, (int) fixture.game.getCivRelation_OfCivB(actor, target), "rejected embargo leaves relation unchanged");
            check(!fixture.countries[BUYER].materialOrders.isEmpty() && !fixture.countries[SELLER].materialOrders.isEmpty(),
                    "rejected embargo does not cancel orders");
            PoliticalPower.set(actor, cost);
            runAction(10, actor, target);
            check(Dip345.embargoed(actor, target), "exact threshold enacts real diplomatic click");
            eq(0, PoliticalPower.get(actor), "exact price deducted once");
            eq(-20, (int) fixture.game.getCivRelation_OfCivB(actor, target), "enacted relation penalty");
            eq(-20, (int) fixture.game.getCivRelation_OfCivB(target, actor), "enacted reciprocal relation penalty");
            check(fixture.countries[BUYER].materialOrders.isEmpty() && fixture.countries[SELLER].materialOrders.isEmpty(),
                    "enacted embargo cancels both sides' old orders");
            PoliticalPower.set(actor, cost);
            runAction(10, actor, target);
            eq(cost, PoliticalPower.get(actor), "duplicate click does not charge");
            check(Dip345.blocked(BUYER, SELLER) && Dip345.blocked(SELLER, BUYER), "both trade directions blocked");
            fixture.order(BUYER, 24);
            fixture.market.allocate();
            eq(0, fixture.receipts[BUYER].imports[STEEL], "real market rejects an attempted contract during embargo");
            eq(0, fixture.receipts[SELLER].exports[STEEL], "real market dispatch remains zero during embargo");
            runAction(9, actor, target);
            check(!Dip345.embargoed(actor, target), "actual cancel click lifts embargo");
            eq(cost, PoliticalPower.get(actor), "cancel is free");
            check(!Dip345.blocked(BUYER, SELLER) && !Dip345.blocked(SELLER, BUYER), "both directions reopen");
            fixture.order(BUYER, 24);
            fixture.market.allocate();
            eq(24, fixture.receipts[BUYER].imports[STEEL], "trade can resume after actual cancellation");
        }
    }

    private static void ai(int cost) throws Exception {
        var fixture = fixture();
        field(Game.class, fixture.game, "iPlayersSize", 0);
        fixture.game.setCivRelation_OfCivB(BUYER, SELLER, -68.0f);
        PoliticalPower.set(BUYER, AI_RESERVE + cost - 1);
        boolean poor = (boolean) aiMethod("aiEmbargo", AI_SIGNATURE,
            fixture.game, BUYER, fixture.countries[BUYER]);
        check(!poor && !Dip345.embargoed(BUYER, SELLER), "AI must preserve the full reserve");
        eq(AI_RESERVE + cost - 1, PoliticalPower.get(BUYER), "AI rejection never charges");
        PoliticalPower.set(BUYER, AI_RESERVE + cost);
        boolean paid = (boolean) aiMethod("aiEmbargo", AI_SIGNATURE,
            fixture.game, BUYER, fixture.countries[BUYER]);
        check(paid && Dip345.embargoed(BUYER, SELLER), "AI exact-price embargo on hostile target");
        eq(AI_RESERVE, PoliticalPower.get(BUYER), "AI charge leaves exactly 100 PP");
    }

    private static void attache() throws Exception {
        var fixture = fixture();
        field(Civilization.class, fixture.game.getCiv(SELLER), "isAtWar", true);
        PoliticalPower.set(BUYER, 249);
        runAction(8, BUYER, SELLER);
        check(!Dip345.attache(BUYER, SELLER), "military attache unavailable at 24.9 PP");
        eq(249, PoliticalPower.get(BUYER), "rejected military attache leaves balance unchanged");
        PoliticalPower.set(BUYER, 250);
        runAction(8, BUYER, SELLER);
        check(Dip345.attache(BUYER, SELLER), "military attache remains available at 25 PP");
        eq(0, PoliticalPower.get(BUYER), "military attache deducts exactly 25 PP");
    }

    private static void aiAttache() throws Exception {
        var fixture = fixture();
        field(Game.class, fixture.game, "iPlayersSize", 0);
        field(Civilization.class, fixture.game.getCiv(SELLER), "isAtWar", true);
        fixture.game.setCivRelation_OfCivB(BUYER, SELLER, 50.0f);
        PoliticalPower.set(BUYER, AI_RESERVE + 249);
        boolean poor = (boolean) aiMethod("aiAttache", AI_SIGNATURE,
            fixture.game, BUYER, fixture.countries[BUYER]);
        check(!poor && !Dip345.attache(BUYER, SELLER), "AI military attache declined below 25 PP plus reserve");
        eq(AI_RESERVE + 249, PoliticalPower.get(BUYER), "AI military attache rejection never charges");
        PoliticalPower.set(BUYER, AI_RESERVE + 250);
        boolean paid = (boolean) aiMethod("aiAttache", AI_SIGNATURE,
            fixture.game, BUYER, fixture.countries[BUYER]);
        check(paid && Dip345.attache(BUYER, SELLER), "AI military attache remains available at 25 PP plus reserve");
        eq(AI_RESERVE, PoliticalPower.get(BUYER), "AI military attache deducts exactly 25 PP");
    }

    public static void main(String[] args) throws Exception {
        int rawCost = args[0].equals("baseline") ? 250 : 500;
        player(rawCost);
        ai(rawCost);
        attache();
        aiAttache();
        System.out.printf("Actual embargo click and AI: raw cost %d, free lift, bilateral market reopened, attache stays 250 raw.%n", rawCost);
    }
}
