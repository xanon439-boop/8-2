package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class EconomyRegression extends TradeFixture {
    private static final int BUYER = 1;
    private static final int TUNGSTEN = 4;
    private static final int OIL = 1;
    private static final int FUEL = 5;
    private static final int TURN = 100;
    private static final String PREFIX = "age.of.civilizations2.jakowski.lukasz.";

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Object get(Object object, String name) throws Exception {
        return field(object.getClass(), name).get(object);
    }

    private static Class<?> type(String name) throws Exception {
        return Class.forName(PREFIX + name);
    }

    private static void eq(Object actual, Object expected, String name) {
        if (!expected.equals(actual)) throw new AssertionError(name + ": expected " + expected + ", got " + actual);
    }

    private static void contains(String text, String expected) {
        check(text.contains(expected), "expected " + expected + " in " + text);
    }

    private static Fixture fixture(int turn, int supply, int free) throws Exception {
        Fixture fixture = new Fixture(turn, supply, free, 0, 0, 0, 20f, 20f);
        field(IndustryRules.class, "indexedGame").set(null, fixture.game);
        Game_Calendar.TURN_ID = TURN;
        return fixture;
    }

    private static void stockManual(boolean auto, int free, boolean priority, boolean canDeliver,
                                    int steel, int tungsten) throws Exception {
        Fixture f = fixture(TURN, 100, free);
        IndustryRules.Country buyer = f.countries[BUYER];
        CampaignTrade.Result result = f.receipts[BUYER];
        buyer.tradeManual323 = !auto;
        buyer.materialOrders = new HashMap<>(Map.of("SELL", new int[]{0, 0, 0, 0, 1, 0}));
        buyer.materialStockTargets148 = new int[]{0, 0, 0, 0, 8, 0};
        if (priority) buyer.materialPriority = new HashSet<>(Arrays.asList("SELL/4"));
        f.receipts[SELLER].domestic[TUNGSTEN] = canDeliver ? 200 : 0;
        ((int[]) get(f.receipts[SELLER], "reservedExport399s"))[TUNGSTEN] = canDeliver ? 100 : 0;
        result.workloads[0] = 40;
        result.equipmentLines[0] = true;
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, result);
        f.market.allocate();
        eq(result.imports[STEEL], steel, "steel");
        eq(result.imports[TUNGSTEN], tungsten, "tungsten");
        eq(result.importFactories, (steel + tungsten) / 8, "buyer labor");
        eq(f.receipts[SELLER].exportFactories, result.importFactories, "seller labor");
        eq(f.receipts[SELLER].exports[STEEL], steel, "steel charged to seller");
        eq(f.receipts[SELLER].exports[TUNGSTEN], tungsten, "tungsten charged to seller");
        System.out.printf("manual auto=%s free=%d priority=%s supplier=%s imports=%d steel/%d tungsten%n",
                auto, free, priority, canDeliver, steel, tungsten);
    }

    private static Object desk(Fixture f) throws Exception {
        Object desk = allocate(type("CampaignTrade$Desk"));
        set(desk, "civ", BUYER);
        set(desk, "turn", TURN);
        set(desk, "market", f.market);
        set(desk, "country", f.countries[BUYER]);
        set(desk, "game", f.game);
        return desk;
    }

    private static void stockFigures() throws Exception {
        Fixture f = fixture(TURN, 100, 1);
        CampaignTrade.Result r = f.receipts[BUYER];
        r.domestic[STEEL] = 100;
        ((int[]) get(r, "reservedExport399s"))[STEEL] = 80;
        r.imports[STEEL] = 8;
        r.demand[STEEL] = 40;
        Object desk = desk(f);
        Method figures = method(type("TradePanels399s"), "figures", desk.getClass(), r.getClass(), int.class);
        Method account = method(type("TradePanels399s"), "account",
                StringBuilder.class, desk.getClass(), r.getClass(), int.class);
        for (int opening : new int[]{0, 5, 12, 20}) {
            r.stockAtOpening = new int[]{opening, 0, 0, 0, 0, 0};
            Object line = figures.invoke(null, desk, r, STEEL);
            eq(get(line, "opening"), (double) opening, "opening stock");
            eq(get(line, "homeExact"), 20d, "domestic");
            eq(get(line, "imports"), 8, "arrivals");
            eq(get(line, "demandExact"), 40d, "demand");
            eq(get(line, "net"), opening - 12, "shown balance");
            eq(r.balance(STEEL), opening - 12, "engine balance");
            Class<?> view = type("TradeDeskView400");
            String[] names = (String[]) method(view, "figureNames", line.getClass()).invoke(null, line);
            String[] values = (String[]) method(view, "figureValues", line.getClass(), boolean.class).invoke(null, line, true);
            eq(Arrays.asList(names).subList(0, 4), Arrays.asList("期初库存", "国产可用", "实到", "需求"),
                    "summary columns");
            eq(Arrays.asList(values).subList(0, 4), Arrays.asList(String.valueOf(opening), "20", "8", "40"),
                    "rendered summary values");
            contains(values[values.length - 1], "民工");
            StringBuilder text = new StringBuilder();
            account.invoke(null, text, desk, r, STEEL);
            contains(text.toString(), "第100回合");
            contains(text.toString(), "期初库存 " + opening + " · 实到 8 · 需求 40");
            contains(text.toString(), "国产可用 20 · 净额 " + (opening - 12));
        }
        r.stockAtOpening[OIL] = 2;
        r.stockOilRemainder = 0.25;
        r.domestic[OIL] = 3;
        r.domesticHalfMask390 = 2;
        r.preciseOil234 = true;
        r.exactDemand = new double[6];
        r.exactDemand[OIL] = 6.75;
        r.imports[OIL] = 1;
        Object line = figures.invoke(null, desk, r, OIL);
        eq(get(line, "opening"), 2.25, "oil opening includes carry");
        eq(get(line, "homeExact"), 3.5, "oil domestic includes half output");
        eq(get(line, "demandExact"), 6.75, "oil exact demand");
        eq(get(line, "net"), 0, "oil net");
        System.out.println("account opening 0/5/12/20 -> net -12/-7/0/+8 and fractional oil");
    }

    @SuppressWarnings("unchecked")
    private static void sellerFigures(boolean forecast) throws Exception {
        Fixture f = fixture(TURN + (forecast ? 1 : 0), 5, 1);
        CampaignTrade.Result buyer = f.receipts[BUYER];
        CampaignTrade.Result seller = f.receipts[SELLER];
        f.order(BUYER, 8);
        field(CampaignTrade.Market.class, "initialFactories").set(f.market, new int[]{0, 1, 0, 0});
        Object desk = desk(f);
        Method snapshot = method(type("TradePanels399s"), "recordOrders", CampaignTrade.Market.class, int.class);
        snapshot.invoke(null, f.market, BUYER);
        buyer.deliveries.put("SELL", new int[]{4, 0, 0, 0, 0, 0});
        buyer.imports[STEEL] = 4;
        if (!forecast) f.countries[BUYER].materialResult = buyer;

        Method sellers = method(type("TradeDeskData400"), "sellers", desk.getClass(), int.class);
        Method standard = method(type("TradeDeskView400"), "orderLine", type("TradeDeskData400$Seller"));
        Method compact = method(type("TradeDeskView400"), "compactSellerLine", type("TradeDeskData400$Seller"), boolean.class);
        for (int exported : new int[]{4, 5}) {
            seller.exports[STEEL] = exported;
            List<Object> rows = (List<Object>) sellers.invoke(null, desk, STEEL);
            Object row = rows.get(0);
            eq(get(row, "offered"), 5 - exported, "export capacity");
            eq(get(row, "arrived"), 4, "actual delivery after capacity change");
            eq(get(row, "ordered"), 1, "paid-period order");
            String arrival = (forecast ? "预计到货" : "实到") + " 4 · 当期订 1批";
            contains((String) standard.invoke(null, row), arrival);
            contains((String) compact.invoke(null, row, true), arrival + " · 可出口 " + (5 - exported));
        }
        f.countries[BUYER].materialOrders.clear();
        Object oldOrder = ((List<?>) sellers.invoke(null, desk, STEEL)).get(0);
        eq(get(oldOrder, "mine"), 0, "current order cancellation");
        eq(get(oldOrder, "ordered"), 1, "settled order preserved");
        field(buyer.getClass(), "ordersAtOpening399s4").set(buyer, null);
        Object oldSave = ((List<?>) sellers.invoke(null, desk, STEEL)).get(0);
        eq(get(oldSave, "ordered"), -1, "old save lacks order snapshot");
        eq(get(oldSave, "arrived"), 4, "old save arrival preserved");
        System.out.println((forecast ? "forecast" : "actual") + " seller row keeps 4 after export capacity reaches zero");
    }

    private static void layout() throws Exception {
        Class<?> paramsType = type("TradeDeskLayout400$Params");
        Class<?> layoutType = type("TradeDeskLayout400");
        Method usable = method(layoutType, "usable", paramsType);
        Method compute = method(layoutType, "compute", paramsType);
        for (int height : new int[]{264, 600, 640, 720, 1000}) {
            Object p = allocate(paramsType);
            set(p, "width", 1320);
            set(p, "height", height);
            set(p, "density", 2f);
            set(p, "textHeight", 28);
            set(p, "padding", 5);
            set(p, "rowCount", 12);
            boolean standard = (boolean) usable.invoke(null, p);
            eq(standard, height >= 720, "layout at height " + height);
            if (standard) {
                Object view = compute.invoke(null, p);
                check((int) get(view, "statsH") >= 6 * 33, "full standard overview fits");
            } else {
                set(p, "compact", true);
                set(p, "subpage", 3);
                Object view = compute.invoke(null, p);
                int rows = (int) get(view, "figureRows");
                int pages = (int) method(view.getClass(), "figurePages").invoke(view);
                check(rows > 0 && rows * pages >= 9, "all rows reachable at " + height);
            }
        }
        System.out.println("short 1320×600 and 1320×640 landscape has complete accessible overview");
    }

    private static void rounding() throws Exception {
        Fixture f = fixture(TURN, 100, 1);
        Class<?> market = type("TradeMarket399s");
        Method reserve = method(market, "reserve", CampaignTrade.Result.class, int.class);
        Method percent = method(market, "exportPercent", int.class, int.class);
        float[] deltas = {0f, -0.05f, -0.2f, 0.1f, -0.045f};
        String[] labels = {"50%", "45%", "30%", "60%", "45.5%"};
        int[][] outputs = {{50, 49}, {45, 44}, {30, 29}, {60, 59}, {45, 45}};
        for (int i = 0; i < deltas.length; i++) {
            CivBonus_GameData spirit = allocate(CivBonus_GameData.class);
            spirit.BONUS_TYPE = CivBonus_Type.BONUS;
            spirit.systemExportShare = deltas[i];
            f.game.getCiv(SELLER).civGameData.lBonuses = new ArrayList<>(Arrays.asList(spirit));
            eq(percent.invoke(null, SELLER, Law341.trade(SELLER)), labels[i], "displayed export share");
            for (int j = 0; j < 2; j++) {
                CampaignTrade.Result r = new CampaignTrade.Result(TURN);
                r.domestic[STEEL] = 100 - j;
                reserve.invoke(null, r, SELLER);
                eq(r.marketReserve399s(STEEL), outputs[i][j], "reserved exports");
                eq(r.homeOutput399s(STEEL), r.domestic[STEEL] - outputs[i][j], "domestic allocation");
            }
        }
        System.out.println("export percentage and floor agree for 100 and 99 units with five modifiers");
    }

    private static void emergencyFuel() throws Exception {
        Fixture f = fixture(TURN, 10, 1);
        IndustryRules.Country country = f.countries[BUYER];
        country.equipmentStock[FUEL] = 100;
        country.stock = 100;
        PoliticalPower.set(BUYER, 399);
        DecisionsUi.reset();
        Method buy = method(type("EmergencyFuel399"), "purchase", int.class, Civilization.class);
        Class<?> fuel = type("Fuel391");
        Method status = method(fuel, "productionStatus", int.class);
        Method produced = method(fuel, "produced", IndustryRules.Country.class, int.class, double[].class);
        produced.invoke(null, country, TURN, country.equipmentStock.clone());
        String original = (String) status.invoke(null, BUYER);
        contains(original, "入库 0.000 · 支出 0.000 · 净额 0");
        eq(buy.invoke(null, BUYER, f.game.getCiv(BUYER)), false, "political points rejection");
        eq(country.equipmentStock[FUEL], 100d, "stock after rejection");
        eq(PoliticalPower.get(BUYER), 399, "political points after rejection");
        eq(status.invoke(null, BUYER), original, "fuel receipt after rejection");

        PoliticalPower.set(BUYER, 1000);
        double full = ((Number) method(type("FuelStorage"), "capacity", int.class).invoke(null, BUYER)).doubleValue();
        country.equipmentStock[FUEL] = full;
        country.stock = full;
        eq(buy.invoke(null, BUYER, f.game.getCiv(BUYER)), false, "capacity rejection");
        eq(country.equipmentStock[FUEL], full, "stock after capacity rejection");
        eq(PoliticalPower.get(BUYER), 1000, "points after capacity rejection");
        eq(status.invoke(null, BUYER), original, "receipt after capacity rejection");
        country.equipmentStock[FUEL] = 100;
        country.stock = 100;
        eq(buy.invoke(null, BUYER, f.game.getCiv(BUYER)), true, "purchase succeeds");
        eq(country.equipmentStock[FUEL], 350d, "stock after purchase");
        eq(country.stock, 350d, "legacy fuel mirror");
        eq(PoliticalPower.get(BUYER), 600, "political points after purchase");
        String after = (String) status.invoke(null, BUYER);
        contains(after, "入库 250.000 · 支出 0.000 · 净额 +250.000 · 征购 250.000");
        eq(buy.invoke(null, BUYER, f.game.getCiv(BUYER)), false, "cooldown rejects duplicate");
        eq(status.invoke(null, BUYER), after, "purchase recorded once");
        eq(country.equipmentStock[FUEL], 350d, "stock after cooldown rejection");
        eq(PoliticalPower.get(BUYER), 600, "political points after cooldown rejection");

        Field history = field(country.getClass(), "fuelHistory391");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(history.get(country));
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            history.set(country, in.readObject());
        }
        eq(status.invoke(null, BUYER), after, "saved history retains requisition");
        Game_Calendar.TURN_ID = TURN + 1;
        produced.invoke(null, country, TURN + 1, country.equipmentStock.clone());
        String next = (String) status.invoke(null, BUYER);
        contains(next, "本期实际（第101回合）  入库 0.000");
        contains(next, "第100回合实际  入库 250.000");
        System.out.println("fuel stock 100 -> 350, political points 100 -> 60, +250 requisition only in turn 100");
    }

    public static void main(String[] args) throws Exception {
        stockManual(false, 1, false, true, 0, 8);
        stockManual(true, 1, false, true, 0, 8);
        stockManual(true, 1, true, true, 0, 8);
        stockManual(true, 2, false, true, 8, 8);
        stockManual(true, 1, false, false, 8, 0);
        stockFigures();
        sellerFigures(false);
        sellerFigures(true);
        layout();
        rounding();
        emergencyFuel();
        System.out.println("PASS economy audit regressions");
    }
}
