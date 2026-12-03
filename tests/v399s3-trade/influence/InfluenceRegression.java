package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;


final class InfluenceRegression extends TradeFixture {
    private static int score(int buyer, int seller) throws Exception {
        Class<?> type = Class.forName("age.of.civilizations2.jakowski.lukasz.TradeInfluence399s");
        return (Integer) method(type, "score", int.class, int.class).invoke(null, buyer, seller);
    }

    private static void oneResourceManyBuyers(boolean sea) throws Exception {
        final int buyers = 130;
        Fixture crowded = new Fixture(1, 2 * buyers, 20, 20, 16, 16, 0, 0);
        int civCount = buyers + 2;
        var results = Arrays.copyOf(crowded.receipts, civCount);
        var countries = Arrays.copyOf(crowded.countries, civCount);
        var names = Arrays.copyOf(crowded.tags, civCount);
        var factories = new int[civCount];
        var ships = new int[civCount];
        var route = sea ? new TradeRoutes.Route(11, 22, 13, 0) : TradeRoutes.LAND;
        List<Civilization> civs = new ArrayList<>();
        List<Player> players = new ArrayList<>();
        civs.add(null);
        for (int id = 1; id < civCount; ++id) {
            Civilization civilization;
            if (id <= SELLER) {
                civilization = crowded.game.getCiv(id);
            } else {
                civilization = allocate(Civilization.class);
                civilization.civGameData = allocate(Save_Civ_GameData.class);
                civilization.civGameData.industry = new IndustryRules.Country();
                civilization.civGameData.sCivTag = "BUY-" + id;
                countries[id] = civilization.civGameData.industry;
                names[id] = civilization.civGameData.sCivTag;
                results[id] = new CampaignTrade.Result(1);
                results[id].reservedExport399s = new int[6];
            }
            civilization.civGameData.lRelation = new ArrayList<>();
            for (int other = 0; other < civCount; ++other) civilization.civGameData.lRelation.add(0f);
            civs.add(civilization);
            if (id == SELLER) continue;
            factories[id] = 4;
            ships[id] = sea ? 4 : 0;
            countries[id].materialStockTargets148 = new int[]{16, 0, 0, 0, 0, 0};
            countries[id].materialOrders = new HashMap<>(Map.of("SELL", new int[]{2, 0, 0, 0, 0, 0}));
            crowded.paths.put(id + "/3/false/", route);
            Player player = allocate(Player.class);
            player.savePlayer = allocate(Save_Player_GameData.class);
            player.savePlayer.iCivID = id;
            players.add(player);
        }
        set(crowded.game, "lCivs", civs);
        set(crowded.game, "iCivsSize", civCount);
        set(crowded.game, "lPlayers", players);
        set(crowded.game, "iPlayersSize", buyers);
        set(crowded.market, "results", results);
        set(crowded.market, "countries", countries);
        set(crowded.market, "marketKeys", names);
        set(crowded.market, "factories", factories);
        set(crowded.market, "ships", ships);
        if (sea) {
            crowded.market.routes.portRoom.put(11, 1000);
            crowded.market.routes.portRoom.put(22, 1000);
        }
        long start = System.nanoTime();
        crowded.market.allocate();
        for (int id = 1; id < civCount; ++id) {
            if (id != SELLER) equal(results[id].imports[STEEL], 2, "one resource 130 buyers, ID " + id);
        }
        equal(results[SELLER].exports[STEEL], 260, "single seller's real deliveries");
        if (sea) {
            equal((Integer) crowded.market.routes.portRoom.get(11), 870, "only real 130 sales consume outbound harbor capacity");
            equal((Integer) crowded.market.routes.portRoom.get(22), 870, "only real 130 sales consume inbound harbor capacity");
        }
        System.out.printf("PASS one seller, one resource, 130 %s buyers in %.1f ms%n",
                sea ? "sea" : "land", (System.nanoTime() - start) / 1e6);
    }

    public static void main(String[] args) throws Exception {
        Fixture single = new Fixture(1, 80, 0, 20, 0, 80, 0, -80);
        single.market.allocate();
        single.checkTrades(0, 80, "one poor-opinion buyer can buy the full order");
        for (int turn : new int[]{1, 2, 3}) {
            Fixture scarce = new Fixture(turn, 80, 20, 20, 80, 80, 100, -50);
            scarce.market.allocate();
            scarce.checkTrades(57, 23, "fair distribution at native rotation " + turn);
        }
        Fixture ample = new Fixture(1, 160, 20, 20, 80, 80, 100, -50);
        ample.market.allocate();
        ample.checkTrades(80, 80, "ample supply admits both full orders");
        Fixture budget = new Fixture(1, 80, 1, 20, 80, 80, 100, -50);
        budget.market.allocate();
        budget.checkTrades(8, 72, "unused claim returns to another buyer");
        Fixture mixed = new Fixture(1, 80, 20, 20, 80, 0, 100, -50);
        set(mixed.game, "iPlayersSize", 1);
        mixed.receipts[2].workloads[0] = 40;
        mixed.receipts[2].equipmentLines[0] = true;
        method(CampaignTrade.class, "finishDemand", CampaignTrade.Result.class).invoke(null, mixed.receipts[2]);
        mixed.market.allocate();
        check(mixed.receipts[2].imports[STEEL] > 0 && mixed.receipts[1].imports[STEEL] > 0,
                "an automatic industrial buyer and a manual buyer share scarcity");
        mixed.checkTrades(57, 23, "manual and automatic orders compete on the same terms");
        Fixture war = new Fixture(1, 80, 20, 20, 80, 80, -100, -80);
        war.market.allocate();
        war.checkTrades(0, 80, "enemy does not hold a share");
        for (int side : new int[]{1, SELLER}) {
            Fixture embargo = new Fixture(1, 80, 20, 20, 80, 80, 100, -80);
            embargo.countries[side].embargo345 = new HashSet<>(List.of(side == 1 ? SELLER : 1));
            embargo.market.allocate();
            embargo.checkTrades(0, 80, "embargo is enforced from either side");
        }
        Fixture unavailable = new Fixture(1, 80, 20, 20, 80, 80, 100, -80);
        unavailable.paths.put("1/3/false/", null);
        unavailable.market.allocate();
        unavailable.checkTrades(0, 80, "no route does not hold a share");
        Fixture berth = new Fixture(1, 80, 20, 20, 80, 80, 100, -80);
        var sea = new TradeRoutes.Route(11, 22, 13, .25);
        Class<?> type = CampaignTrade.Market.class;
        Method quote = method(type, "quoteCargo", int.class, int.class, int.class, TradeRoutes.Route.class,
                int.class, int.class, int.class, int.class, Map.class, long.class);
        check(quote.invoke(berth.market, 1, SELLER, STEEL, sea, 1, 20, 80, 80,
                Map.of(11, 0, 22, 20), 0L) == null, "full export port remains blocked");
        Fixture sailing = new Fixture(1, 80, 20, 0, 80, 0, 100, -80);
        TradeRoutes.Lane lane = allocate(TradeRoutes.Lane.class);
        set(lane, "zone", 42);
        set(sea, "lane", lane);
        // The real game can recompute this chart when the capacity-dependent cache is cleared.
        Map<String, TradeRoutes.Route> fixedChart = new HashMap<>() {
            @Override public void clear() {
                super.clear();
                put("1/3/false/", sea);
            }
        };
        fixedChart.put("1/3/false/", sea);
        set(sailing.market, "routeCache", fixedChart);
        fixedChart.put("unrelated", TradeRoutes.LAND);
        sailing.market.allocate();
        equal(sailing.receipts[SELLER].exports[STEEL], 80, "one actual shipload stream");
        equal(sailing.receipts[1].imports[STEEL], 60, "only actual arrival counts");
        equal((Integer) sailing.market.routes.portRoom.get(11), 30, "probe cannot consume seller harbor slots");
        equal((Integer) sailing.market.routes.portRoom.get(22), 30, "probe cannot consume buyer harbor slots");
        equal(sailing.receipts[1].importFactories, 10, "probe cannot consume industrial budget");
        equal(sailing.receipts[1].importLotsByMaterial[STEEL], 10, "probe cannot duplicate receipts");
        equal(sailing.market.factories[1], 10, "no sale income became the buyer's budget");
        equal(sailing.market.factories[SELLER], 0, "settled export income does not fund this period's orders");
        equal((int) sailing.receipts[1].seaTraffic.get(42).cargo, 80, "history includes only the real voyages");
        check(sailing.receipts[1].navalReceipts == null && sailing.receipts[SELLER].navalExports == null,
                "preview keeps sea histories read-only");
        check(sailing.market.routeCache == fixedChart && fixedChart.containsKey("unrelated"),
                "normal sea probes do not discard warmed routes");
        Fixture exhausted = new Fixture(1, 80, 20, 0, 80, 0, 100, -80);
        exhausted.paths.put("1/3/false/", sea);
        exhausted.paths.put("unrelated", TradeRoutes.LAND);
        var routes = exhausted.market.routes;
        routes.portRoom.put(11, 10);
        routes.portRoom.put(22, 10);
        Map<?, ?> originalBerths = routes.berthRoutes;
        Map<?, ?> originalShortest = routes.shortestBerthRoutes;
        Map<?, ?> originalForecast = routes.forecastCharts;
        exhausted.market.allocate();
        equal(exhausted.receipts[SELLER].exports[STEEL], 80, "actual shipment survives a projected exhaustion");
        equal((Integer) routes.portRoom.get(11), 0, "only real shipment exhausts a berth");
        check(exhausted.market.routeCache == exhausted.paths && exhausted.paths.containsKey("unrelated")
                        && routes.berthRoutes == originalBerths && routes.shortestBerthRoutes == originalShortest
                        && routes.forecastCharts == originalForecast,
                "exhaustion restores every original market and harbor chart map");
        Fixture subject = new Fixture(1, 80, 20, 20, 80, 80, 25, 0);
        subject.game.getCiv(SELLER).civGameData.iPuppetOfCivID = 1;
        equal(score(1, SELLER), 575, "buyer receives subject preference");
        equal(score(SELLER, 1), 150, "trade influence is directional");
        subject.market.allocate();
        subject.checkTrades(63, 17, "subject score competes with other demand");
        var estimates = CampaignTrade.class.getDeclaredField("productionEstimates");
        estimates.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Integer, CampaignTrade.Result> forecast = (Map<Integer, CampaignTrade.Result>) estimates.get(null);
        forecast.put(1, subject.receipts[1]);
        subject.game.getCiv(SELLER).setRelation(0, 26f);
        check(forecast.isEmpty(), "a real diplomacy change invalidates cached industry estimates");
        equal(score(1, SELLER), 576, "new preview reads the updated trade influence");
        oneResourceManyBuyers(false);
        oneResourceManyBuyers(true);
        System.out.println("PASS actual Market.allocate for solo, scarce, ample, automated, budget, war, embargo, routes and subjects");
    }
}
