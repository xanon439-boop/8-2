package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

final class BudgetProbe {
    private static final int BUYER = 1;
    private static final int SELLER = 3;
    private static final int STEEL = 0;
    private static final int START_LABOR = 20;

    private static Field budgetField() throws NoSuchFieldException {
        Field field = IndustryRules.Country.class.getDeclaredField("autoImportBudgetPlusOne399s");
        field.setAccessible(true);
        return field;
    }

    private static void eq(int expected, int actual, String description) {
        if (expected != actual) throw new AssertionError(description + " expected " + expected + ", got " + actual);
    }

    private static TradeFixture.Fixture fixture(int turn, int code, int manual) throws Exception {
        var fixture = new TradeFixture.Fixture(turn, 232, START_LABOR, 0, manual, 0, 20.0f, 20.0f);
        budgetField().setInt(fixture.countries[BUYER], code);
        demand(fixture, BUYER, 0);
        return fixture;
    }

    private static void demand(TradeFixture.Fixture fixture, int buyer, int product) throws Exception {
        fixture.receipts[buyer].workloads[product] = 40;
        fixture.receipts[buyer].equipmentLines[product] = true;
        Method finish = CampaignTrade.class.getDeclaredMethod("finishDemand", CampaignTrade.Result.class);
        finish.setAccessible(true);
        finish.invoke(null, fixture.receipts[buyer]);
    }

    private static void ledger(TradeFixture.Fixture fixture, int shipped, int labor, String description) {
        eq(shipped, fixture.receipts[BUYER].imports[STEEL], description + " actual arrivals");
        eq(shipped, fixture.receipts[SELLER].exports[STEEL], description + " actual dispatch");
        eq(labor, fixture.receipts[BUYER].importFactories, description + " actual spent labor");
        eq(labor, fixture.receipts[SELLER].exportFactories, description + " actual credited labor");
        eq(START_LABOR - labor, fixture.market.factories[BUYER], description + " unused labor restored");
    }

    private static void afterReruns(TradeFixture.Fixture fixture, int shipped, int labor, String description)
            throws Exception {
        fixture.market.allocate();
        ledger(fixture, shipped, labor, description);
        fixture.market.allocate();
        ledger(fixture, shipped, labor, description + " repeated same-period allocation");
    }

    private static byte[] snapshot(IndustryRules.Country country) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var stream = new ObjectOutputStream(bytes)) {
            stream.writeObject(country);
        }
        return bytes.toByteArray();
    }

    private static IndustryRules.Country reload(byte[] bytes) throws Exception {
        try (var stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (IndustryRules.Country) stream.readObject();
        }
    }

    private static void verifyNewSaves() throws Exception {
        for (int encoded : new int[]{0, 1, 2, 7}) {
            var country = new IndustryRules.Country();
            country.tradeNoAuto324 = 4;
            budgetField().setInt(country, encoded);
            var reloaded = reload(snapshot(country));
            eq(encoded, budgetField().getInt(reloaded), "custom GetField round trip");
            eq(4, reloaded.tradeNoAuto324, "adjacent persisted field");
        }
        System.out.println("Actual Country readObject retains unlimited, zero and positive auto budgets.");
    }

    private static void scarceSupply() throws Exception {
        var competition = new TradeFixture.Fixture(1, 80, START_LABOR, START_LABOR, 0, 0, 20.0f, 20.0f);
        budgetField().setInt(competition.countries[BUYER], 2);
        demand(competition, BUYER, 0);
        demand(competition, 2, 0);
        competition.market.allocate();
        eq(8, competition.receipts[BUYER].imports[STEEL], "capped buyer only takes one lot during shared scarcity");
        eq(72, competition.receipts[2].imports[STEEL], "unlimited buyer can use the remainder");
        eq(80, competition.receipts[SELLER].exports[STEEL], "no duplicated probe dispatch");
        eq(19, competition.market.factories[BUYER], "unused cap-withheld labor is restored under competition");
    }

    private static void sharedBudgetAcrossResources() throws Exception {
        var shared = new TradeFixture.Fixture(2, 80, START_LABOR, 0, 0, 0, 20.0f, 20.0f);
        budgetField().setInt(shared.countries[BUYER], 2);
        int tungsten = 4;
        shared.receipts[SELLER].domestic[tungsten] = 80;
        Field reserve = CampaignTrade.Result.class.getDeclaredField("reservedExport399s");
        reserve.setAccessible(true);
        ((int[]) reserve.get(shared.receipts[SELLER]))[tungsten] = 40;
        demand(shared, BUYER, 0);
        demand(shared, BUYER, 1);
        for (int repeat = 0; repeat < 2; ++repeat) {
            shared.market.allocate();
            int[] receipts = shared.receipts[BUYER].imports;
            eq(8, receipts[STEEL] + receipts[tungsten], "steel and tungsten share one total import budget");
            eq(1, shared.receipts[BUYER].importFactories, "total cap across materials");
            eq(1, shared.receipts[SELLER].exportFactories, "one actual shipment across materials");
        }
    }

    private static void checkCases() throws Exception {
        for (int turn : new int[]{1, 2, 3}) {
            afterReruns(fixture(turn, 1, 0), 0, 0, "explicit zero budget");
            afterReruns(fixture(turn, 2, 0), 8, 1, "automatic cap one factory");
            afterReruns(fixture(turn, 0, 0), 80, 10, "default unlimited");
            afterReruns(fixture(turn, 2, 8), 8, 1, "one manual lot exhausts cap");
            afterReruns(fixture(turn, 1, 16), 16, 2, "explicit zero passes two manual lots");
            afterReruns(fixture(turn, 2, 16), 16, 2, "manual imports may exceed automatic cap");
            afterReruns(fixture(turn, 3, 8), 16, 2, "after one manual lot, auto uses only one remaining");
        }
        scarceSupply();
        sharedBudgetAcrossResources();
        System.out.println("Actual multi-round Market.allocate budget checks passed for three turn rotations, scarce supply and shared material budgets.");
        verifyNewSaves();
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "check" -> checkCases();
            case "legacy-write" -> {
                var original = new IndustryRules.Country();
                original.tradeNoAuto324 = 4;
                Files.write(Path.of(args[1]), snapshot(original));
            }
            case "legacy-read" -> {
                var reloaded = reload(Files.readAllBytes(Path.of(args[1])));
                eq(0, budgetField().getInt(reloaded), "old DEX country defaults to unlimited");
                eq(4, reloaded.tradeNoAuto324, "old DEX adjacent field retained");
                System.out.println("Actual old DEX Country stream loads with unlimited budget and its existing flags.");
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
