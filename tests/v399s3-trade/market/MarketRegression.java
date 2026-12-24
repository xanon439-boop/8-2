package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

final class MarketRegression {
    private static final int STEEL = 0;
    private static final int OIL = 1;
    private static final int SELLER = 2;
    private static final Unsafe UNSAFE = unsafe();

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static <T> T allocate(Class<T> type) throws InstantiationException {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    private static void set(Object instance, String name, Object value) throws Exception {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }

    private static Method method(Class<?> type, String name, Class<?>... arguments) throws Exception {
        Method method = type.getDeclaredMethod(name, arguments);
        method.setAccessible(true);
        return method;
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }

    private static void near(double actual, double expected, String name) {
        check(Math.abs(actual - expected) < 1e-8, name + ": expected " + expected + ", actual " + actual);
    }

    private static Game world(IndustryRules.Country buyer, IndustryRules.Country seller) throws Exception {
        Game game = allocate(Game.class);
        Civilization a = allocate(Civilization.class);
        Civilization b = allocate(Civilization.class);
        a.civGameData = allocate(Save_Civ_GameData.class);
        b.civGameData = allocate(Save_Civ_GameData.class);
        set(a.civGameData, "industry", buyer);
        set(b.civGameData, "industry", seller);
        set(a.civGameData, "lBonuses", new ArrayList<>());
        set(b.civGameData, "lBonuses", new ArrayList<>());
        set(game, "lCivs", Arrays.asList(null, a, b));
        set(game, "iCivsSize", 3);
        CFG.game = game;
        return game;
    }

    private static CampaignTrade.Market market(IndustryRules.Country[] countries,
                                               CampaignTrade.Result buyer, CampaignTrade.Result seller) throws Exception {
        CampaignTrade.Market market = allocate(CampaignTrade.Market.class);
        set(market, "game", CFG.game);
        TradeRoutes routes = allocate(TradeRoutes.class);
        set(routes, "portRoom", new HashMap<>(Map.of(11, 20, 22, 20)));
        set(market, "routes", routes);
        set(market, "results", new CampaignTrade.Result[]{null, buyer, seller});
        set(market, "countries", countries);
        set(market, "countryTags", new String[]{"NONE", "BUY", "SELL"});
        set(market, "marketKeys", new String[]{"NONE", "BUY", "SELL"});
        set(market, "factories", new int[]{0, 20, 10});
        set(market, "ships", new int[]{0, 10, 10});
        set(market, "locked", new BitSet());
        set(market, "changedSeller", new BitSet());
        return market;
    }

    private static Object quote(CampaignTrade.Market market, TradeRoutes.Route route, int raw, int lots, int cargo)
            throws Exception {
        Method quote = method(CampaignTrade.Market.class, "quoteCargo0", int.class, int.class, int.class,
                TradeRoutes.Route.class, int.class, int.class, int.class, int.class, Map.class, long.class);
        return quote.invoke(market, 1, SELLER, raw, route, lots, 10, cargo, 80, Map.of(11, 20, 22, 20), 0L);
    }

    private static void reserve(CampaignTrade.Result result, int civ) throws Exception {
        method(Class.forName("age.of.civilizations2.jakowski.lukasz.TradeMarket399s"),
                "reserve", CampaignTrade.Result.class, int.class).invoke(null, result, civ);
    }

    private static int quantity(CampaignTrade.Result result, String name, int raw) throws Exception {
        return (Integer) method(CampaignTrade.Result.class, name, int.class).invoke(result, raw);
    }

    private static CampaignTrade.Result receipt() {
        CampaignTrade.Result receipt = new CampaignTrade.Result(1);
        receipt.domestic[STEEL] = 100;
        receipt.exports[STEEL] = 8;
        receipt.imports[STEEL] = 11;
        return receipt;
    }

    private static void write(CampaignTrade.Result result, Path path) throws Exception {
        try (var out = new ObjectOutputStream(Files.newOutputStream(path))) {
            out.writeObject(result);
        }
    }

    private static CampaignTrade.Result read(Path path) throws Exception {
        try (var in = new ObjectInputStream(Files.newInputStream(path))) {
            return (CampaignTrade.Result) in.readObject();
        }
    }

    private static void stock(CampaignTrade.Result seller, IndustryRules.Country country) {
        country.materialStockTargets148 = new int[]{200, 200, 200, 200, 200, 200};
        CampaignTrade.saveStock(country, seller, false);
        near(country.materialStock148[STEEL], 27, "unsold reserved steel did not join inventory");
        near(country.materialStock148[OIL], 28, "only retained crude and opening inventory booked");
        near(country.oilCarry234, .75, "half crude and stored fractional crude preserved");
    }

    private static void cases(Path oldReceipt, Path newReceipt) throws Exception {
        IndustryRules.Country buyerCountry = new IndustryRules.Country();
        IndustryRules.Country sellerCountry = new IndustryRules.Country();
        Game game = world(buyerCountry, sellerCountry);
        IndustryRules.Country[] countries = {null, buyerCountry, sellerCountry};
        for (int law = 0; law < 4; ++law) {
            sellerCountry.tradeLaw341 = law;
            CampaignTrade.Result opened = new CampaignTrade.Result(1);
            Arrays.fill(opened.domestic, 100);
            reserve(opened, SELLER);
            int reserved = new int[]{50, 80, 25, 0}[law];
            for (int raw = 0; raw < CampaignTrade.NAMES.length; ++raw) {
                near(quantity(opened, "marketReserve399s", raw), reserved, "all resources share the legal rate");
                near(quantity(opened, "homeOutput399s", raw), 100 - reserved, "domestic retention");
                near(opened.inputs()[raw], 100 - reserved, "unbought output unavailable for production");
            }
        }
        sellerCountry.tradeLaw341 = 1;
        var constrained = new CampaignTrade.Result(Game_Calendar.currentTurn());
        constrained.domestic[STEEL] = 100;
        constrained.domestic[OIL] = 20;
        constrained.stockAtOpening = new int[]{0, 100, 0, 0, 0, 0};
        constrained.workloads[0] = 50;
        constrained.equipmentLines[0] = true;
        reserve(constrained, SELLER);
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, constrained);
        check(constrained.balance(STEEL) < 0 && constrained.allocation().rate[0] < 1.0,
                "industry and shortage use the smaller domestic pool");
        sellerCountry.materialResult = constrained;
        constrained.imports[OIL] = 1;
        check(!CampaignTrade.hasReliableOil(SELLER), "AI oil reliability excludes reserve and temporary stock");
        constrained.imports[OIL] = 2;
        check(CampaignTrade.hasReliableOil(SELLER), "AI oil reliability includes actual imports");

        CampaignTrade.Result seller = new CampaignTrade.Result(1);
        Arrays.fill(seller.domestic, 100);
        seller.domesticHalfMask390 = 1 << OIL;
        seller.stockAtOpening = new int[]{7, 8, 0, 0, 0, 0};
        seller.stockOilRemainder = .25;
        CampaignTrade.Result buyer = new CampaignTrade.Result(1);
        reserve(seller, SELLER);
        reserve(buyer, 1);
        near(seller.inputs()[OIL], 28.75, "fractional retained oil feeds refinery");
        var market = market(countries, buyer, seller);
        near(market.surplus(SELLER, STEEL), 80, "buyer can buy from the legal reserve");
        near(seller.exportFactories, 0, "unsold pool generates no trade labor");
        stock(seller, sellerCountry);

        Object first = quote(market, TradeRoutes.LAND, STEEL, 8, market.surplus(SELLER, STEEL));
        Object second = quote(market, TradeRoutes.LAND, STEEL, 4, market.surplus(SELLER, STEEL));
        Method fits = method(CampaignTrade.Market.class, "fits", List.class, first.getClass());
        check(!(Boolean) fits.invoke(market, List.of(first), second), "a combined quote cannot oversell a resource");
        Method commit = method(CampaignTrade.Market.class, "commit", first.getClass());
        commit.invoke(market, first);
        near(seller.exports[STEEL], 64, "actual packed cargo counted");
        near(buyer.imports[STEEL], 64, "actual land arrival counted");
        near(seller.exportFactories, buyer.importFactories, "only actual order paid trade labor");
        near(market.surplus(SELLER, STEEL), 16, "only packed cargo debits reserve");
        near(seller.inputs()[STEEL], 27, "sale does not debit home supply a second time");
        try {
            commit.invoke(market, second);
            throw new AssertionError("oversold quote accepted");
        } catch (InvocationTargetException rejected) {
            check(rejected.getCause() instanceof IllegalStateException, "oversold quote diagnosed");
        }
        near(seller.exports[STEEL], 64, "rejected order leaves shipment ledger alone");
        near(market.factories[1], 12, "rejected order leaves buyer labor alone");
        check(!market.locked.get(SELLER), "fixture open market");

        Object sea = quote(market, new TradeRoutes.Route(11, 22, 13, .25), OIL, 1, market.surplus(SELLER, OIL));
        commit.invoke(market, sea);
        near(seller.exports[OIL], 8, "crude debits packed amount at departure");
        near(buyer.imports[OIL], 6, "crude credits only the sea arrival");
        near(seller.inputs()[OIL], 28.75, "oil export recognized exactly once");
        near(market.surplus(SELLER, OIL), 72, "unbought crude stays reserved");
        stock(seller, sellerCountry);

        write(seller, newReceipt);
        CampaignTrade.Result loaded = read(newReceipt);
        near(quantity(loaded, "marketReserve399s", OIL), 80, "new receipt keeps legal pool");
        near(loaded.inputs()[OIL], 28.75, "new receipt retains fractional crude");
        near(quantity(loaded.copyForExports(), "marketReserve399s", OIL), 80, "locked copy keeps original policy");
        sellerCountry.tradeLaw341 = 3;
        near(market(countries, buyer, loaded).surplus(SELLER, OIL), 72, "later law cannot mutate a period receipt");

        CampaignTrade.Result legacy = read(oldReceipt);
        near(quantity(legacy, "marketReserve399s", STEEL), -1, "old receipt reports absent reserve");
        near(quantity(legacy, "homeOutput399s", STEEL), 92, "old receipt reports old net domestic");
        near(legacy.inputs()[STEEL], 103, "old receipt keeps historical accounting");
        sellerCountry.tradeLaw341 = 1;
        var recovered = market(countries, buyer, legacy.copyForExports());
        recovered.locked.set(SELLER);
        near(recovered.surplus(SELLER, STEEL), 72, "pre-upgrade locked settlement remains resumable");

        sellerCountry.tradeLaw341 = 0;
        var spirit = new CivBonus_GameData();
        spirit.BONUS_TYPE = CivBonus_Type.BONUS;
        spirit.systemExportShare = .25f;
        spirit.systemSpiritInactive = false;
        var civilization = game.getCiv(SELLER);
        civilization.civGameData.lBonuses.add(spirit);
        var boosted = new CampaignTrade.Result(2);
        boosted.domestic[STEEL] = 100;
        reserve(boosted, SELLER);
        near(quantity(boosted, "marketReserve399s", STEEL), 75, "national spirit counts in legal reservation");
        spirit.systemSpiritInactive = true;
        var inactive = new CampaignTrade.Result(3);
        inactive.domestic[STEEL] = 100;
        reserve(inactive, SELLER);
        near(quantity(inactive, "marketReserve399s", STEEL), 50, "inactive national spirit does not reserve");
        var estimates = CampaignTrade.class.getDeclaredField("productionEstimates");
        estimates.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Integer, CampaignTrade.Result> forecasts = (Map<Integer, CampaignTrade.Result>) estimates.get(null);
        forecasts.put(SELLER, boosted);
        SpiritRules.remove(civilization, spirit);
        check(forecasts.isEmpty(), "real spirit removal refreshes shared forecasts");
        System.out.println("PASS market law, industry and AI, receipts, six resources, stocks, crude, routes, labor and spirits");
    }

    public static void main(String[] arguments) throws Exception {
        if (arguments.length == 1) {
            write(receipt(), Path.of(arguments[0]));
        } else {
            cases(Path.of(arguments[0]), Path.of(arguments[1]));
        }
    }
}
