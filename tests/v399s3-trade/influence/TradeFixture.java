package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import sun.misc.Unsafe;

class TradeFixture {
    static final int STEEL = 0;
    static final int SELLER = 3;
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

    static <T> T allocate(Class<T> type) throws InstantiationException {
        return type.cast(UNSAFE.allocateInstance(type));
    }

    static void set(Object instance, String name, Object value) throws Exception {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }

    static Method method(Class<?> type, String name, Class<?>... args) throws Exception {
        Method method = type.getDeclaredMethod(name, args);
        method.setAccessible(true);
        return method;
    }

    static void equal(int actual, int expected, String name) {
        if (actual != expected) throw new AssertionError(name + ": expected " + expected + ", actual " + actual);
    }

    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    static final class Fixture {
        final Game game;
        final CampaignTrade.Market market;
        final IndustryRules.Country[] countries = new IndustryRules.Country[4];
        final CampaignTrade.Result[] receipts = new CampaignTrade.Result[4];
        final String[] tags = {"NONE", "AAA", "BBB", "SELL"};
        final Map<String, TradeRoutes.Route> paths = new HashMap<>();

        Fixture(int turn, int supply, int budgetOne, int budgetTwo, int demandOne, int demandTwo,
                float opinionOne, float opinionTwo) throws Exception {
            // 真实存档前一版没有出口预留字段，旧版对照用当期国产量计算。
            boolean hasReserve = Arrays.stream(CampaignTrade.Result.class.getDeclaredFields())
                    .anyMatch(field -> field.getName().equals("reservedExport399s"));
            game = allocate(Game.class);
            List<Civilization> civs = new ArrayList<>();
            civs.add(null);
            for (int id = 1; id <= SELLER; ++id) {
                Civilization civilization = allocate(Civilization.class);
                civilization.civGameData = allocate(Save_Civ_GameData.class);
                countries[id] = new IndustryRules.Country();
                civilization.civGameData.industry = countries[id];
                civilization.civGameData.sCivTag = tags[id];
                civilization.civGameData.lRelation = new ArrayList<>(Arrays.asList(0f, 0f, 0f, 0f));
                civs.add(civilization);
                receipts[id] = new CampaignTrade.Result(turn);
                if (hasReserve) {
                    int[] remaining = new int[6];
                    if (id == SELLER) remaining[STEEL] = supply;
                    set(receipts[id], "reservedExport399s", remaining);
                }
            }
            receipts[SELLER].domestic[STEEL] = supply * 2;
            civs.get(SELLER).civGameData.lRelation.set(0, opinionOne);
            civs.get(SELLER).civGameData.lRelation.set(1, opinionTwo);
            set(game, "lCivs", civs);
            set(game, "iCivsSize", civs.size());
            ArrayList<Player> players = new ArrayList<>();
            for (int id = 1; id <= 2; ++id) {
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
            set(routes, "berthRoutes", new HashMap<>());
            set(routes, "shortestBerthRoutes", new HashMap<>());
            set(routes, "forecastCharts", new HashMap<>());
            set(routes, "ports", List.of(List.of(), List.of(22), List.of(), List.of(11)));
            set(market, "routes", routes);
            set(market, "game", game);
            set(market, "turn", turn);
            set(market, "results", receipts);
            set(market, "countries", countries);
            set(market, "factories", new int[]{0, budgetOne, budgetTwo, 0});
            set(market, "ships", new int[]{0, 20, 20, 0});
            set(market, "locked", new BitSet());
            set(market, "changedSeller", new BitSet());
            set(market, "countryTags", tags);
            set(market, "marketKeys", tags);
            set(market, "tags", new HashMap<>(Map.of("AAA", 1, "BBB", 2, "SELL", SELLER)));
            set(market, "identities", new HashMap<>());
            set(market, "openOrders", new HashMap<>());
            set(market, "routeCache", paths);
            for (int buyer = 1; buyer <= 2; buyer++) paths.put(buyer + "/3/false/", TradeRoutes.LAND);
            order(1, demandOne);
            order(2, demandTwo);
        }

        void order(int buyer, int amount) {
            if (amount == 0) return;
            countries[buyer].materialStockTargets148 = new int[]{amount, 0, 0, 0, 0, 0};
            countries[buyer].materialOrders = new HashMap<>(Map.of("SELL",
                    new int[]{(amount + 7) / 8, 0, 0, 0, 0, 0}));
        }

        void checkTrades(int first, int second, String name) {
            equal(receipts[1].imports[STEEL], first, name + " buyer 1 actual receipts");
            equal(receipts[2].imports[STEEL], second, name + " buyer 2 actual receipts");
            equal(receipts[SELLER].exports[STEEL], first + second, name + " seller actual shipments");
            equal(receipts[SELLER].exportFactories, receipts[1].importFactories + receipts[2].importFactories,
                    name + " live trade labor");
        }
    }

}
