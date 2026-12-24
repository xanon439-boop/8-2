package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import sun.misc.Unsafe;

final class TradeProbe {
    static final int STEEL = 0;
    static final int OIL = 1;
    static final int SELLER = 1;
    static final int BUYER = 2;
    static final int TURN = 42;
    static final Unsafe UNSAFE = unsafe();
    static final Class<?> RESERVATION = reservationClass();

    static Class<?> reservationClass() {
        try {
            return Class.forName(TradeProbe.class.getPackageName() + ".TradeMarket399s");
        } catch (ClassNotFoundException baseline) {
            return null;
        }
    }

    static Class<?> lawClass() throws ClassNotFoundException {
        return Class.forName(TradeProbe.class.getPackageName() + ".TradeLaw399s");
    }

    static boolean enact(int law) throws Exception {
        return (boolean) call(null, lawClass(), "enact", new Class<?>[]{int.class, int.class}, SELLER, law);
    }

    static void reserve(CampaignTrade.Result result, int owner) throws Exception {
        if (RESERVATION != null) {
            call(null, RESERVATION, "reserve", new Class<?>[]{CampaignTrade.Result.class, int.class}, result, owner);
        }
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException failure) {
            throw new ExceptionInInitializerError(failure);
        }
    }

    static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static int intValue(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(target);
    }

    static <T> T alloc(Class<T> type) throws Exception {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    static Object call(Object target, Class<?> type, String name, Class<?>[] types, Object... arguments) throws Exception {
        Method method = type.getDeclaredMethod(name, types);
        method.setAccessible(true);
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException wrapper) {
            if (wrapper.getCause() instanceof Exception failure) throw failure;
            throw wrapper;
        }
    }

    static void eq(double expected, double actual, String description) {
        if (!(Math.abs(expected - actual) < 1e-7)) {
            throw new AssertionError(description + " expected " + expected + ", got " + actual);
        }
    }

    static final class Fixture {
        final Game game;
        final Civilization seller;
        final Civilization buyer;
        final IndustryRules.Country sellerIndustry;
        final IndustryRules.Country buyerIndustry;
        final CampaignTrade.Result sold;
        final CampaignTrade.Result bought;
        final CampaignTrade.Market market;
        final Map<Integer, Integer> portBudget = new HashMap<>();

        Fixture(int sellerLaw, int buyerLaw) throws Exception {
            game = alloc(Game.class);
            seller = alloc(Civilization.class);
            buyer = alloc(Civilization.class);
            seller.civGameData = alloc(Save_Civ_GameData.class);
            buyer.civGameData = alloc(Save_Civ_GameData.class);
            sellerIndustry = new IndustryRules.Country();
            buyerIndustry = new IndustryRules.Country();
            set(seller.civGameData, "industry", sellerIndustry);
            set(buyer.civGameData, "industry", buyerIndustry);
            sellerIndustry.tradeLaw341 = sellerLaw;
            buyerIndustry.tradeLaw341 = buyerLaw;
            set(game, "lCivs", Arrays.asList(null, seller, buyer));
            set(game, "iCivsSize", 3);
            set(game, "lProvinces", Arrays.asList((Object) null));
            set(seller.civGameData, "politicalStability370", 0.75f);
            set(buyer.civGameData, "politicalStability370", 0.75f);
            CFG.game = game;
            Field indexedGame = IndustryRules.class.getDeclaredField("indexedGame");
            indexedGame.setAccessible(true);
            indexedGame.set(null, game);
            Game_Calendar.TURN_ID = TURN;
            sold = new CampaignTrade.Result(TURN);
            bought = new CampaignTrade.Result(TURN);
            market = alloc(CampaignTrade.Market.class);
            set(market, "game", game);
            set(market, "turn", TURN);
            set(market, "results", new CampaignTrade.Result[]{null, sold, bought});
            set(market, "countries", new IndustryRules.Country[]{null, sellerIndustry, buyerIndustry});
            set(market, "factories", new int[]{0, 20, 20});
            set(market, "ships", new int[]{0, 20, 20});
            set(market, "locked", new BitSet());
            set(market, "changedSeller", new BitSet());
            set(market, "marketKeys", new String[]{"", "seller", "buyer"});
            portBudget.put(3, 20);
            portBudget.put(4, 20);
            var routes = alloc(TradeRoutes.class);
            set(routes, "portRoom", portBudget);
            set(routes, "berthRoutes", new HashMap<>());
            set(market, "routes", routes);
            reserve(bought, BUYER);
        }

        void supply(int steel, int oil) throws Exception {
            sold.addDeposits(new int[]{steel * 2, oil * 2, 0, 0, 0, 0});
            reserve(sold, SELLER);
        }

        void requireAllSteel() {
            sold.workloads[0] = 50;
            sold.equipmentLines[0] = true;
        }

        Object quote(int raw, int cap, int lots, double loss) throws Exception {
            TradeRoutes.Route route = loss == 0 ? TradeRoutes.LAND : new TradeRoutes.Route(3, 4, 1, loss);
            return call(market, CampaignTrade.Market.class, "quoteCargo0",
                new Class<?>[]{int.class, int.class, int.class, TradeRoutes.Route.class, int.class, int.class, int.class, int.class, Map.class, long.class},
                BUYER, SELLER, raw, route, lots, 20, cap, cap, portBudget, 0L);
        }

        void dispatch(Object quote) throws Exception {
            call(market, CampaignTrade.Market.class, "commit", new Class<?>[]{quote.getClass()}, quote);
        }

        void trade(int raw, int packed, int arrived, int lots, double loss) throws Exception {
            var quote = quote(raw, packed, lots, loss);
            if (quote == null) throw new AssertionError("quote present");
            eq(packed, intValue(quote, "packed"), "shipment packed");
            eq(arrived, intValue(quote, "arrived"), "shipment arrived");
            eq(lots, intValue(quote, "lots"), "shipment lots");
            dispatch(quote);
        }
    }

    static void baseLaws() throws Exception {
        double[] shares = {.5, .8, .25, 0};
        double[] factoryRates = {1, 1.05, .95, .9};
        double[] researchRates = {1, 1.05, .96, .95};
        for (int law = 0; law < shares.length; ++law) {
            var f = new Fixture(law, 0);
            f.supply(100, 100);
            f.requireAllSteel();
            var factory = alloc(IndustryRules.Factory.class);
            factory.health = 1;
            var site = alloc(IndustryRules.Site.class);
            eq(factoryRates[law], IndustryRules.effective(factory, site, SELLER), "effective factory factor");
            eq(researchRates[law], Law341.researchSpeed(SELLER, 1), "research factor");

            int quota = (int)(100 * shares[law]);
            eq(0, f.market.surplusRaw324(SELLER, STEEL), "old demand-guarded function");
            eq(quota, f.market.surplus(SELLER, STEEL), "current export allowance");
            eq(100, f.sold.inputs()[STEEL], "unsold quota remains domestic");
            if (quota > 0) {
                f.trade(STEEL, 8, 8, 1, 0);
                eq(quota - 8, f.market.surplus(SELLER, STEEL), "remaining quota after 1 full lot");
                eq(92, f.sold.inputs()[STEEL], "actual shipment debits domestic");
                eq(8, f.bought.inputs()[STEEL], "buyer receives the goods");
            }
            System.out.printf("%s allowance %d, no-sale domestic 100, effective factories ×%.2f, research ×%.2f%n",
                Law341.TRADE[law], quota, factoryRates[law], researchRates[law]);
        }
    }

    static void baselineTrade() throws Exception {
        var f = new Fixture(1, 0);
        f.supply(100, 100);
        f.trade(STEEL, 16, 12, 2, .25);
        eq(16, f.sold.exports[STEEL], "sea dispatched export counter");
        eq(12, f.bought.imports[STEEL], "sea delivered import counter");
        eq(84, f.sold.inputs()[STEEL], "dispatched rather than delivered is charged");
        eq(12, f.bought.inputs()[STEEL], "buyer only receives surviving raw");
        eq(2, f.sold.exportFactories, "seller receives two construction labor");
        eq(2, f.bought.importFactories, "buyer pays two construction labor");
        eq(2, f.bought.convoyLots, "two hull slots");
        eq(0, f.market.surplus(BUYER, STEEL), "cannot resell incoming steel without production");

        f.sold.stockAtOpening = new int[]{7, 9, 0, 0, 0, 0};
        f.sold.imports[STEEL] = 11;
        eq(102, f.sold.inputs()[STEEL], "stocks/imports after actual export");
        eq(64, f.market.surplus(SELLER, STEEL), "stock/import not included in export cap");
        eq(80, f.market.surplus(SELLER, OIL), "raw oil ordinary export cap");
        f.trade(OIL, 4, 4, 1, 0);
        eq(105, f.sold.inputs()[OIL], "raw oil stock plus production less dispatched");
        var idle = new Fixture(1, 0);
        idle.supply(0, 0);
        idle.sold.stockAtOpening = new int[]{7, 9, 0, 0, 0, 0};
        idle.sold.imports[STEEL] = 11;
        eq(0, idle.market.surplus(SELLER, STEEL), "no-output stock cannot be sold");

        f = new Fixture(1, 0);
        f.supply(100, 0);
        f.trade(STEEL, 80, 80, 10, 0);
        eq(20, f.sold.inputs()[STEEL], "baseline full quota shipped");
        eq(0, f.market.surplus(SELLER, STEEL), "baseline full quota exhausted");
        eq(1.0, IndustryRules.factorySpeed(SELLER), "old construction does not apply trade factor");
        eq(4.0, ProductionDesk.output(SELLER), "old naval production base");
        System.out.printf("Baseline military production factor %.5f%n", Equipment.productionFactor(SELLER));
        PoliticalPower.set(SELLER, 1500);
        eq(1500, PoliticalPower.get(SELLER), "real PP starting balance");
        Law341.setTrade(SELLER, 2);
        eq(2, Law341.trade(SELLER), "old law can change");
        eq(1500, PoliticalPower.get(SELLER), "old law changes without paying PP");
        System.out.println("Actual 8-unit land and 16→12 sea settlements, labor, stocks, crude and no-output caps passed.");
    }

    static void actualEstimate(boolean fixed, boolean checkRefresh) throws Exception {
        var f = new Fixture(1, 0);
        Province province = alloc(Province.class);
        province.saveProvinceData = alloc(Save_Provinces_GameData.class);
        province.saveProvinceData.wastelandLevel = -1;
        var army = alloc(Province_Army.class);
        army.setCivID(SELLER);
        set(province.saveProvinceData, "lArmies", List.of(army));
        set(province.saveProvinceData, "iTrueOwnerOfProvince", SELLER);
        set(f.game, "lProvinces", List.of(province));
        set(f.game, "iProvincesSize", 1);
        set(f.seller, "lProvinces", List.of(0));
        set(f.seller, "iNumOfProvinces", 1);
        set(f.seller.civGameData, "iCapitalProvinceID", 0);
        f.game.resourceDeposits = new LinkedHashMap<>();
        f.game.resourceDeposits.put(0, new int[]{40, 0, 0, 0, 0, 0});
        var estimate = CampaignTrade.productionEstimate(SELLER);
        eq(100, estimate.domestic[STEEL], "true resource yield and production estimate accumulate 100 steel gross");
        eq(fixed ? 20 : 100, estimate.inputs()[STEEL], "true production estimate sees the right domestic input");
        System.out.printf("Actual CampaignTrade.productionEstimate: gross %.0f, domestic usable %.0f%n",
            (double) estimate.domestic[STEEL], estimate.inputs()[STEEL]);
        if (checkRefresh) {
            PoliticalPower.set(SELLER, 1500);
            var refreshes = new AtomicInteger();
            Runnable back = refreshes::incrementAndGet;
            call(null, lawClass(), "choose", new Class<?>[]{int.class, int.class, Runnable.class}, SELLER, 2, back);
            eq(1, refreshes.get(), "actual trade-law menu choice refreshes once");
            eq(0, Law341.trade(SELLER), "change valid in real estimate fixture");
            var updated = CampaignTrade.productionEstimate(SELLER);
            eq(50, updated.inputs()[STEEL], "same-turn actual preview refresh applies new law");
            eq(20, estimate.inputs()[STEEL], "prior estimate object keeps immutable reserve");
        }
    }

    static void fixedPools() throws Exception {
        int[] caps = {50, 80, 25, 0};
        for (int law = 0; law < caps.length; ++law) {
            var f = new Fixture(law, 0);
            f.supply(100, 100);
            f.requireAllSteel();
            int quota = caps[law];
            int domestic = 100 - quota;
            eq(quota, f.market.surplus(SELLER, STEEL), "legal export pool");
            for (int repeat = 0; repeat < 3; ++repeat) {
                eq(domestic, f.sold.inputs()[STEEL], "no sale and repeated reads use the same domestic pool");
                eq(domestic / 100.0, f.sold.productionRate(0), "direct domestic industry shortfall");
            }
            if (quota > 0) {
                int partial = quota / 2;
                int remainder = quota - partial;
                f.trade(STEEL, partial, partial, (partial + 7) / 8, 0);
                eq(quota - partial, f.market.surplus(SELLER, STEEL), "half of export pool shipped");
                eq(domestic, f.sold.inputs()[STEEL], "no second subtraction after half sale");
                f.trade(STEEL, remainder, remainder, (remainder + 7) / 8, 0);
                eq(0, f.market.surplus(SELLER, STEEL), "all export pool shipped");
                eq(domestic, f.sold.inputs()[STEEL], "no second subtraction after all sales");
                eq(quota, f.bought.inputs()[STEEL], "buyer retains full arrival");
                eq(0, f.market.surplus(BUYER, STEEL), "a buyer without production cannot re-export");
            }
            System.out.printf("%s withheld %d and domestic %d before and after sales%n", Law341.TRADE[law], quota, domestic);
        }
    }

    static void fixedStocksAndTransport() throws Exception {
        var f = new Fixture(1, 0);
        f.supply(100, 100);
        f.sold.stockAtOpening = new int[]{7, 9, 0, 0, 0, 0};
        f.sold.imports[STEEL] = 11;
        f.sold.imports[OIL] = 3;
        eq(80, f.market.surplus(SELLER, STEEL), "stock and imports cannot enlarge legal steel pool");
        eq(80, f.market.surplus(SELLER, OIL), "stock and imports cannot enlarge legal crude pool");
        eq(38, f.sold.inputs()[STEEL], "domestic steel plus stock/import");
        eq(32, f.sold.inputs()[OIL], "domestic crude plus stock/import");
        f.trade(STEEL, 8, 8, 1, 0);
        f.trade(STEEL, 16, 12, 2, .25);
        eq(24, f.sold.exports[STEEL], "seller charged the actual cargo dispatched in both shipments");
        eq(20, f.bought.imports[STEEL], "buyer receives both cargoes net of sea loss");
        eq(3, f.sold.exportFactories, "one + two lots credits three construction labor");
        eq(3, f.bought.importFactories, "one + two lots charges three construction labor");
        eq(2, f.bought.convoyLots, "two sea hull slots");
        eq(56, f.market.surplus(SELLER, STEEL), "sea loss does not restore the export allowance");
        eq(38, f.sold.inputs()[STEEL], "sold cargo charged against withheld export pool");
        f.trade(OIL, 8, 8, 1, 0);
        eq(32, f.sold.inputs()[OIL], "crude actual export does not double-debit");
        eq(72, f.market.surplus(SELLER, OIL), "crude reserve actual post-sale allowance");
        f.sellerIndustry.materialStockTargets148 = new int[]{100,100,0,0,0,0};
        CampaignTrade.saveStock(f.sellerIndustry, f.sold, false);
        eq(38, f.sellerIndustry.materialStock148[STEEL], "unsold export allocation does not join domestic stocks");
        eq(32, f.sellerIndustry.materialStock148[OIL], "unsold crude does not join domestic stock");
        CampaignTrade.saveStock(f.sellerIndustry, f.sold, false);
        eq(38, f.sellerIndustry.materialStock148[STEEL], "duplicated stock save is idempotent");
        eq(32, f.sellerIndustry.materialStock148[OIL], "duplicated crude stock save is idempotent");

        var idle = new Fixture(1, 0);
        idle.supply(0, 0);
        idle.sold.stockAtOpening = new int[]{7, 9, 0, 0, 0, 0};
        idle.sold.imports[STEEL] = 11;
        eq(18, idle.sold.inputs()[STEEL], "no-output nation retains its existing stock and imports");
        eq(0, idle.market.surplus(SELLER, STEEL), "no-output nation cannot resell stock/arrival");
        eq(9, idle.sold.inputs()[OIL], "no-output nation retains its existing crude");
        eq(0, idle.market.surplus(SELLER, OIL), "no-output nation cannot resell crude from stock");

        var crude = new Fixture(1, 0);
        crude.supply(0, 100);
        eq(20, crude.sold.inputs()[OIL], "free-trade original crude 100 without stock leaves 20");
        crude.sold.preciseOil234 = true;
        crude.sold.stockAtOpening = new int[]{0, 2, 0, 0, 0, 0};
        crude.sold.stockOilRemainder = 0.5;
        eq(22.5, crude.sold.inputs()[OIL], "prior precise crude stock remains fractional");
        var oversale = new Fixture(1, 0);
        oversale.supply(100, 0);
        var first = oversale.quote(STEEL, 48, 6, 0);
        var later = oversale.quote(STEEL, 40, 5, 0);
        eq(0, Boolean.TRUE.equals(call(oversale.market, CampaignTrade.Market.class, "fits",
            new Class<?>[]{List.class, later.getClass()}, List.of(first), later)) ? 1 : 0,
            "combined quote refuses same seller/material overbooking before commit");
        oversale.dispatch(first);
        try {
            oversale.dispatch(later);
            throw new AssertionError("stale quote exceeding remaining pool accepted");
        } catch (IllegalStateException wanted) {
            if (wanted.getMessage() == null || !wanted.getMessage().contains("48") && !wanted.getMessage().contains("40")) {
                throw wanted;
            }
        }
        eq(48, oversale.sold.exports[STEEL], "rejected quote never erodes export inventory");
        eq(48, oversale.bought.imports[STEEL], "rejected quote leaves buyer goods intact");
        eq(6, oversale.bought.importFactories, "rejected quote leaves buyer civilian budget intact");
        System.out.println("Fixed actual land+sea shipments, crude, save-stock idempotence, no production and no resale passed.");
    }

    static void fixedLawEffects() throws Exception {
        double[] production = {1.10, 1.15, 1.05, 1};
        double[] research = {1.05, 1.10, 1.01, 1};
        new Fixture(3, 0);
        double baseMilitary = Equipment.productionFactor(SELLER);
        if (baseMilitary <= 0) throw new AssertionError("nonzero base military production required");
        for (int law = 0; law < production.length; ++law) {
            var f = new Fixture(law, 0);
            var factory = alloc(IndustryRules.Factory.class);
            factory.health = 1;
            var site = alloc(IndustryRules.Site.class);
            eq(1, IndustryRules.effective(factory, site, SELLER), "trade law leaves effective factory and material workload unchanged");
            eq(baseMilitary * production[law], Equipment.productionFactor(SELLER), "actual military equipment production coefficient");
            eq(6 * production[law], ConstructionCalendar.output(SELLER, 2, 3), "actual construction output");
            eq(4 * production[law], ProductionDesk.output(SELLER), "actual dockyard per-line production output");
            eq(research[law], Law341.researchSpeed(SELLER, 1), "research speed");
        }
        System.out.println("Actual military, construction, shipyard and research multipliers passed with effective factories unchanged.");
    }

    static void transportOutput(boolean fixed) throws Exception {
        var f = new Fixture(1, 0);
        Province port = alloc(Province.class);
        port.saveProvinceData = alloc(Save_Provinces_GameData.class);
        port.saveProvinceData.wastelandLevel = -1;
        set(port.saveProvinceData, "iPort", 1);
        var garrison = alloc(Province_Army.class);
        garrison.setCivID(SELLER);
        set(port.saveProvinceData, "lArmies", List.of(garrison));
        set(port.saveProvinceData, "iTrueOwnerOfProvince", SELLER);
        set(port, "lNeighboringSeaProvinces", List.of((short)1));
        set(port, "iNeighboringSeaProvincesSize", 1);
        Province sea = alloc(Province.class);
        set(sea, "seaProvince", true);
        set(f.game, "lProvinces", List.of(port, sea));
        set(f.game, "iProvincesSize", 2);
        set(f.seller, "lProvinces", List.of(0));
        set(f.seller, "iNumOfProvinces", 1);

        var navy = new NavalRules.SavedState();
        navy.dockyards = 1;
        f.sellerIndustry.persistedNaval = navy;
        navy.transportQueue = new ArrayList<>(Collections.nCopies(100, TURN));
        eq(1, NavalIndustry.operationalDocks(SELLER, navy), "real port supports one dockyard");

        f.game.resourceDeposits = new LinkedHashMap<>();
        f.game.resourceDeposits.put(0, new int[]{40, 0, 0, 0, 0, 0});
        navy.transportFraction398z = 0.9;
        var context = alloc(ProductionDesk.Context.class);
        set(context, "civ", SELLER);
        set(context, "operational", 1);
        set(context, "turn", TURN);
        set(context, "state", navy);
        set(context, "game", f.game);
        int[] dates = Shipyards398z.transportEta(context, navy.transportQueue, 2);
        if (dates == null) throw new AssertionError("one supplied dock with a real queue must have an ETA");
        System.out.printf("Actual Shipyards398z.transportEta at carry 0.9: %s%n", Arrays.toString(dates));
        eq(2, dates.length, "ETA is a delay plus the number of completions");
        eq(1, dates[0], "first due orders complete after a single turn");
        eq(fixed && Law341.factoryBonus(SELLER) > 1.11 ? 2 : 1, dates[1],
            "baseline predicts one due completion and accelerated accrued work predicts two");
        navy.transportFraction398z = 0;
        for (int step = 0; step < 20; ++step) {
            Game_Calendar.TURN_ID = TURN + step;
            var materials = new CampaignTrade.Result(Game_Calendar.TURN_ID);
            materials.addDeposits(new int[]{200, 0, 0, 0, 0, 0});
            reserve(materials, SELLER);
            call(null, CampaignTrade.class, "readNavalWork",
                new Class<?>[]{int.class, CampaignTrade.Result.class, IndustryRules.Country.class, int.class},
                SELLER, materials, f.sellerIndustry, Game_Calendar.TURN_ID);
            eq(1, materials.transportBooked398z, "actual readNavalWork books one transport dock");
            eq(1, materials.workloads[MaterialAllocation.DOCK], "transport bonus must not charge for additional docks");
            f.sellerIndustry.materialResult = materials;
            Shipyards398z.settle(SELLER, navy);
            int completed = navy.transports;
            Shipyards398z.settle(SELLER, navy);
            eq(completed, navy.transports, "shipyard receipt settles once per turn");
        }
        double multiplier = fixed ? Law341.factoryBonus(SELLER) : 1;
        int expected = (int) Math.floor(20 * multiplier + 1e-9) * 4;
        eq(expected, navy.transports, "one fully supplied dockyard including retained fractions over 20 turns");
        System.out.printf("Actual Shipyards398z.settle: one dock, 20 turns, multiplier %.2f, %d transport hulls completed%n",
            multiplier, navy.transports);
    }

    static CampaignTrade.Result reload(CampaignTrade.Result result) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(bytes)) {
            output.writeObject(result);
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (CampaignTrade.Result) input.readObject();
        }
    }

    static void fixedLawChange() throws Exception {
        var f = new Fixture(0, 0);
        f.sellerIndustry.tradeLawTurn341 = TURN - 1;
        PoliticalPower.set(SELLER, 1499);
        enact(1);
        eq(0, Law341.trade(SELLER), "unaffordable change leaves law unchanged");
        eq(1499, PoliticalPower.get(SELLER), "unaffordable change leaves political points unchanged");
        eq(TURN - 1, f.sellerIndustry.tradeLawTurn341, "rejected transaction does not modify any legacy switch marker");
        f.supply(100, 0);
        var recorded = reload(f.sold.copyForExports());
        eq(50, recorded.inputs()[STEEL], "baseline-law snapshot before a change");
        PoliticalPower.set(SELLER, 4500);
        try {
            enact(4);
            throw new AssertionError("invalid law ID unexpectedly accepted");
        } catch (IllegalArgumentException expected) {
            eq(4500, PoliticalPower.get(SELLER), "invalid law never charges");
        }
        enact(1);
        eq(1, Law341.trade(SELLER), "affordable change applies");
        eq(3000, PoliticalPower.get(SELLER), "one valid change costs displayed 150.0 PP");
        reserve(recorded, SELLER);
        eq(50, recorded.inputs()[STEEL], "recorded ticket survives a same-turn law change and refresh");
        var preview = new CampaignTrade.Result(TURN);
        preview.addDeposits(new int[]{200,0,0,0,0,0});
        reserve(preview, SELLER);
        eq(20, preview.inputs()[STEEL], "fresh same-turn preview uses the new rate");
        enact(1);
        eq(3000, PoliticalPower.get(SELLER), "repeat of same choice is free and idempotent");
        enact(2);
        eq(1, Law341.trade(SELLER), "limited exports rejected below partial mobilization");
        eq(3000, PoliticalPower.get(SELLER), "economic threshold rejects without charge");
        set(f.seller.civGameData, "iEconomyLaw", 1);
        enact(2);
        eq(2, Law341.trade(SELLER), "second change can occur in same turn under partial mobilization");
        eq(1500, PoliticalPower.get(SELLER), "second change charges once");
        enact(3);
        eq(2, Law341.trade(SELLER), "closed economy rejected in peace");
        eq(1500, PoliticalPower.get(SELLER), "rejected closure is free");
        set(f.seller, "isAtWar", true);
        enact(3);
        eq(2, Law341.trade(SELLER), "closed economy rejected below wartime economy");
        set(f.seller.civGameData, "iEconomyLaw", 2);
        enact(3);
        eq(3, Law341.trade(SELLER), "closed economy available in own war with war economy");
        eq(0, PoliticalPower.get(SELLER), "exact remaining 150.0 PP is sufficient");
        var baselineTicket = new CampaignTrade.Result(TURN);
        baselineTicket.domestic[STEEL] = 100;
        baselineTicket.exports[STEEL] = 10;
        eq(90, reload(baselineTicket).inputs()[STEEL], "old serialized ticket without reserve retains original behavior");
        System.out.println("Fixed law PP, gate, same-turn repeat/change and recorded versus new preview passed.");
    }

    static void fixedMarket() throws Exception {
        actualEstimate(true, false);
        fixedPools();
        fixedStocksAndTransport();
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "baseline" -> {
                actualEstimate(false, false);
                baseLaws();
                baselineTrade();
            }
            case "market" -> fixedMarket();
            case "laws" -> {
                fixedLawChange();
                actualEstimate(true, true);
            }
            case "bonuses" -> fixedLawEffects();
            case "transport-baseline" -> transportOutput(false);
            case "transport" -> transportOutput(true);
            case "fixed", "complete" -> {
                fixedMarket();
                fixedLawEffects();
                fixedLawChange();
                actualEstimate(true, true);
                if (args[0].equals("complete")) transportOutput(true);
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
