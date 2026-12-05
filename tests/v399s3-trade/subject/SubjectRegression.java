package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

final class SubjectRegression {
    private static final int BUYER = 1;
    private static final int OTHER = 2;
    private static final int SELLER = 3;
    private static final int STEEL = 0;
    private static final int OIL = 1;
    private static final int RUBBER = 2;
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

    private static void expect(long actual, long expected, String description) {
        if (actual != expected) throw new AssertionError(description + ": wanted " + expected + ", got " + actual);
    }

    private static final class Fixture {
        final CampaignTrade.Market market;
        final CampaignTrade.Result[] results = new CampaignTrade.Result[4];
        final IndustryRules.Country[] countries = new IndustryRules.Country[4];

        Fixture(boolean subject, int factoryOne, int factoryTwo) throws Exception {
            Game game = allocate(Game.class);
            var citizens = new ArrayList<Civilization>();
            citizens.add(null);
            var names = new String[]{"NONE", "BUY", "OTHER", "SUB"};
            var identities = new HashMap<String, Integer>();
            for (int id = 1; id <= SELLER; ++id) {
                Civilization civ = allocate(Civilization.class);
                civ.civGameData = allocate(Save_Civ_GameData.class);
                countries[id] = new IndustryRules.Country();
                civ.civGameData.industry = countries[id];
                civ.civGameData.sCivTag = names[id];
                civ.civGameData.lRelation = new ArrayList<>(List.of(0f, 0f, 0f, 0f));
                civ.civGameData.iPuppetOfCivID = id == SELLER && subject ? BUYER : id;
                citizens.add(civ);
                identities.put(names[id], id);
                results[id] = new CampaignTrade.Result(1);
                results[id].reservedExport399s = new int[6];
            }
            set(game, "lCivs", citizens);
            set(game, "iCivsSize", citizens.size());
            var players = new ArrayList<Player>();
            for (int id = 1; id <= SELLER; ++id) {
                Player player = allocate(Player.class);
                player.savePlayer = allocate(Save_Player_GameData.class);
                player.savePlayer.iCivID = id;
                players.add(player);
            }
            set(game, "lPlayers", players);
            set(game, "iPlayersSize", players.size());
            CFG.game = game;

            market = allocate(CampaignTrade.Market.class);
            TradeRoutes routes = allocate(TradeRoutes.class);
            set(routes, "game", game);
            set(routes, "portRoom", new HashMap<>(Map.of(11, 40, 22, 40)));
            set(routes, "ports", List.of(List.of(), List.of(22), List.of(), List.of(11)));
            set(routes, "berthRoutes", new HashMap<>());
            set(routes, "shortestBerthRoutes", new HashMap<>());
            set(routes, "forecastCharts", new HashMap<>());
            set(market, "routes", routes);
            set(market, "game", game);
            set(market, "turn", 1);
            set(market, "results", results);
            set(market, "countries", countries);
            set(market, "factories", new int[]{0, factoryOne, factoryTwo, 0});
            set(market, "ships", new int[]{0, 20, 20, 20});
            set(market, "locked", new BitSet());
            set(market, "changedSeller", new BitSet());
            set(market, "countryTags", names);
            set(market, "marketKeys", names);
            set(market, "tags", identities);
            set(market, "identities", new HashMap<>());
            set(market, "openOrders", new HashMap<>());
            set(market, "routeCache", new HashMap<>(Map.of("1/3/false/", TradeRoutes.LAND,
                    "2/3/false/", TradeRoutes.LAND, "3/1/false/", TradeRoutes.LAND)));
        }

        void supply(int seller, int raw, int amount) {
            results[seller].domestic[raw] = amount * 2;
            results[seller].reservedExport399s[raw] = amount;
        }

        void contract(int buyer, String key, int... target) {
            int[] orders = new int[6];
            for (int i = 0; i < target.length; ++i) orders[i] = (target[i] + 7) / 8;
            countries[buyer].materialStockTargets148 = target;
            countries[buyer].materialOrders = new HashMap<>(Map.of(key, orders));
        }

        void receive(int from, int to, int raw, int packed, int arrived) {
            expect(results[from].exports[raw], packed, "real shipped amount of resource " + raw);
            expect(results[to].imports[raw], arrived, "real arrived amount of resource " + raw);
        }

        Object quote(int buyer, int seller, int raw, TradeRoutes.Route route, int lots, int target) throws Exception {
            return method(CampaignTrade.Market.class, "quoteCargo", int.class, int.class, int.class,
                    TradeRoutes.Route.class, int.class, int.class, int.class, int.class, Map.class, long.class)
                    .invoke(market, buyer, seller, raw, route, lots, 20, 80, target, market.routes.portRoom, 0L);
        }

        void commit(Object shipment) throws Exception {
            if (shipment == null) throw new AssertionError("expected a valid shipment");
            method(CampaignTrade.Market.class, "commit", shipment.getClass()).invoke(market, shipment);
        }
    }

    private static CampaignTrade.Result roundTrip(CampaignTrade.Result original) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(bytes)) {
            output.writeObject(original);
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (CampaignTrade.Result) input.readObject();
        }
    }

    public static void main(String[] args) throws Exception {
        Fixture mixed = new Fixture(true, 1, 0);
        for (int raw = 0; raw < 3; ++raw) mixed.supply(SELLER, raw, 80);
        mixed.contract(BUYER, "SUB", 13, 16, 12);
        mixed.market.allocate();
        mixed.receive(SELLER, BUYER, STEEL, 13, 13);
        mixed.receive(SELLER, BUYER, OIL, 16, 16);
        mixed.receive(SELLER, BUYER, RUBBER, 11, 11);
        expect(mixed.results[BUYER].importFactories, 1, "three materials share one worker");
        expect(mixed.results[SELLER].exportFactories, 1, "no notional seller revenue for later loads");
        expect((Long) mixed.results[BUYER].subjectPacked399s.get("SUB"), 40, "exact pair shipment accounting");
        expect(mixed.market.factories[BUYER], 0, "real budget stayed spent");

        Fixture ports = new Fixture(true, 1, 0);
        ports.supply(SELLER, STEEL, 80);
        var sea = new TradeRoutes.Route(11, 22, 13, .25);
        ports.market.routeCache.put("1/3/false/", sea);
        var offer = ports.market.purchaseOffer(BUYER, SELLER, STEEL, 80, 1, 80);
        expect(offer.capacity, 30, "actual offer sends forty but receives thirty after loss");
        ports.contract(BUYER, "SUB", 80);
        ports.market.allocate();
        ports.receive(SELLER, BUYER, STEEL, 40, 30);
        expect((Integer) ports.market.routes.portRoom.get(11), 35, "physical freight takes five berth lots");
        expect((Integer) ports.market.routes.portRoom.get(22), 35, "destination physical berth usage");
        expect(ports.results[BUYER].importFactories, 1, "shipping discount is not a hull discount");

        Fixture normal = new Fixture(true, 0, 1);
        normal.supply(SELLER, STEEL, 80);
        normal.contract(OTHER, "SUB", 80);
        normal.market.allocate();
        normal.receive(SELLER, OTHER, STEEL, 8, 8);
        expect(normal.results[OTHER].importFactories, 1, "ordinary country unchanged");
        Fixture reverse = new Fixture(true, 0, 0);
        reverse.market.factories[SELLER] = 1;
        reverse.supply(BUYER, STEEL, 80);
        reverse.contract(SELLER, "BUY", 80);
        reverse.market.allocate();
        reverse.receive(BUYER, SELLER, STEEL, 8, 8);

        Fixture tail = new Fixture(true, 1, 0);
        tail.supply(SELLER, STEEL, 80);
        tail.supply(SELLER, RUBBER, 80);
        tail.commit(tail.quote(BUYER, SELLER, STEEL, TradeRoutes.LAND, 1, 8));
        var restored = roundTrip(tail.results[BUYER].copyForExports());
        expect((Long) restored.subjectPacked399s.get("SUB"), 8, "locked-copy receipt and saved reload keep paid balance");
        var corrupt = restored.copyForExports();
        set(corrupt, "subjectPacked399s", Map.of("SUB", "8"));
        try {
            roundTrip(corrupt);
            throw new AssertionError("corrupt subject ledger was silently accepted");
        } catch (InvalidObjectException expected) {
            if (!expected.getMessage().contains("附庸贸易收据")) throw expected;
        }
        tail.results[BUYER] = restored;
        var unspent = tail.market.purchaseOffer(BUYER, SELLER, RUBBER, 80, 0, 80);
        expect(unspent.capacity, 32, "zero new factories can still use exact paid tail");
        tail.results[BUYER].workloads[2] = 16;
        tail.results[BUYER].equipmentLines[2] = true;
        tail.results[BUYER].domestic[STEEL] = 40;
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, tail.results[BUYER]);
        tail.countries[BUYER].autoImportBudgetPlusOne399s = 1;
        TradeBudget399s.buy(tail.market, BUYER);
        tail.receive(SELLER, BUYER, RUBBER, 16, 16);
        expect(restored.importFactories, 1, "zero auto budget can spend previously paid tail only");
        expect((Long) restored.subjectPacked399s.get("SUB"), 24, "automatic trade uses and records the shared tail");

        Fixture combined = new Fixture(true, 1, 0);
        combined.supply(SELLER, OIL, 80);
        combined.supply(SELLER, STEEL, 80);
        combined.supply(SELLER, RUBBER, 80);
        combined.commit(combined.quote(BUYER, SELLER, OIL, TradeRoutes.LAND, 1, 8));
        combined.results[BUYER].workloads[2] = 16;
        combined.results[BUYER].equipmentLines[2] = true;
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, combined.results[BUYER]);
        combined.countries[BUYER].autoImportBudgetPlusOne399s = 1;
        TradeBudget399s.buy(combined.market, BUYER);
        combined.receive(SELLER, BUYER, STEEL, 16, 16);
        combined.receive(SELLER, BUYER, RUBBER, 16, 16);
        expect(combined.results[BUYER].importFactories, 1, "complementary resources share the paid tail");
        expect((Long) combined.results[BUYER].subjectPacked399s.get("SUB"), 40, "combined zero-cost plan fills the balance");

        Fixture competition = new Fixture(true, 1, 1);
        competition.supply(SELLER, STEEL, 40);
        competition.contract(BUYER, "SUB", 40);
        competition.contract(OTHER, "SUB", 40);
        competition.market.allocate();
        expect(competition.results[BUYER].imports[STEEL], 32, "subject budget enters scarce bidding at actual capacity");
        expect(competition.results[OTHER].imports[STEEL], 8, "ordinary competitor gets usable quota");
        expect(competition.results[SELLER].exportFactories, 2, "influence trial produced no actual revenue");

        Fixture manualTail = new Fixture(true, 1, 0);
        manualTail.supply(SELLER, OIL, 80);
        manualTail.supply(SELLER, RUBBER, 80);
        manualTail.commit(manualTail.quote(BUYER, SELLER, OIL, TradeRoutes.LAND, 1, 8));
        manualTail.results[BUYER].workloads[2] = 16;
        manualTail.results[BUYER].equipmentLines[2] = true;
        manualTail.results[BUYER].domestic[STEEL] = 40;
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, manualTail.results[BUYER]);
        int[] manualOrders = new int[6];
        manualOrders[RUBBER] = 2;
        manualTail.countries[BUYER].materialOrders = new HashMap<>(Map.of("SUB", manualOrders));
        manualTail.countries[BUYER].tradeManual323 = true;
        manualTail.market.allocate();
        int[] delivered = (int[]) manualTail.results[BUYER].deliveries.get("SUB");
        if (delivered == null || delivered[RUBBER] <= 0) {
            throw new AssertionError("zero-factory manual contract using subject free tail should settle: got "
                    + (delivered == null ? "null" : delivered[RUBBER]));
        }
        manualTail.receive(SELLER, BUYER, RUBBER, 16, 16);
        expect(manualTail.results[BUYER].importFactories, 1, "manual contract on subject free tail spends zero extra factories");
        System.out.println("PASS subject direction, cumulative multi-resource fees, shipping and stock, saved tail, auto budget and competition");
    }
}
