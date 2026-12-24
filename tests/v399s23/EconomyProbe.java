package age.of.civilizations2.jakowski.lukasz;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Run against one translated release per JVM. stdout contains the raw allocation bits. */
public final class EconomyProbe {
    private static final DataOutputStream OUT = new DataOutputStream(new BufferedOutputStream(System.out));

    private static void allocate(double[] demand, double[] stock) throws IOException {
        double[] before = demand.clone(), inventory = stock.clone();
        MaterialAllocation result = new MaterialAllocation(demand, stock);
        assert Arrays.equals(demand, before) && Arrays.equals(stock, inventory);
        assert result.rate.length == 7 && result.used.length == 6;
        for (double value : result.rate) OUT.writeLong(Double.doubleToRawLongBits(value));
        for (double value : result.used) OUT.writeLong(Double.doubleToRawLongBits(value));
    }

    private static void production() throws IOException {
        double[] demand = {5, 4, 3, 2, 7, 8, 1};
        double[] full = {100, 100, 100, 100, 100, 100};
        allocate(new double[7], full);
        allocate(demand, new double[6]);
        allocate(demand, full);
        // Exhaust different materials in successive rounds.
        allocate(demand, new double[]{23, 6, 0.75, 3.5, 0.5, 0.75});
        for (double threshold : new double[]{1e-8, 1.0 - 1e-8}) {
            for (double x : new double[]{Math.nextDown(threshold), threshold, Math.nextUp(threshold)}) {
                allocate(new double[]{x, 1, -0.0, 0, x, 1, x}, new double[]{x, x, 1, x, 1, 1});
            }
        }
        // Keep IntStream.sum semantics for zero and overflowing recipe totals.
        int[] row = MaterialAllocation.RECIPES[0];
        try {
            MaterialAllocation.RECIPES[0] = new int[6];
            allocate(demand, full);
            MaterialAllocation.RECIPES[0] = new int[]{Integer.MAX_VALUE, Integer.MAX_VALUE, 2, 0, 0, 0};
            allocate(demand, full);
        } finally {
            MaterialAllocation.RECIPES[0] = row;
        }
        Random random = new Random(39923L);
        for (int n = 0; n < 4096; n++) {
            double[] stock = new double[6];
            for (int i = 0; i < demand.length; i++) demand[i] = random.nextInt(41) * random.nextDouble();
            for (int i = 0; i < stock.length; i++) stock[i] = random.nextInt(64) * random.nextDouble();
            allocate(demand, stock);
        }
    }

    private static final class Counts<K, V> extends HashMap<K, V> {
        int gets;
        @Override public V get(Object key) {
            gets++;
            return super.get(key);
        }
    }

    // Skip only the world-loading constructor. The market, results, supply,
    // clearing, routes, shipment carry and comparator are real game classes.
    private static CampaignTrade.Market market() throws Exception {
        Class<?> allocator = Class.forName("sun.misc.Unsafe");
        Field singleton = allocator.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        Class<CampaignTrade.Market> type = CampaignTrade.Market.class;
        CampaignTrade.Market market = type.cast(allocator.getMethod("allocateInstance", Class.class)
                .invoke(singleton.get(null), type));
        CampaignTrade.Result[] results = new CampaignTrade.Result[5];
        IndustryRules.Country[] countries = new IndustryRules.Country[5];
        for (int i = 1; i < results.length; i++) {
            countries[i] = new IndustryRules.Country();
            results[i] = new CampaignTrade.Result(i);
            results[i].reservedExport399s = new int[]{8, 0, 0, 0, 0, 0};
        }
        results[4].broken = true;
        for (String name : new String[]{"results", "countries", "marketKeys"}) {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(market, name.equals("results") ? results : name.equals("countries") ? countries
                    : new String[]{"", "buyer", "two", "three", "four"});
        }
        return market;
    }

    private static void trade(boolean patched) throws Exception {
        CampaignTrade.Market market = market();
        assert TradeInfluence399s.limit(market, 1, 2, 0, 11) == 11;
        market.influence399s = new TradeInfluence399s.Clearing(market);
        assert TradeInfluence399s.limit(market, 1, 2, 0, -3) == -3;
        Counts<Long, Map<Integer, Integer>> limits = new Counts<>();
        market.influence399s.limits = limits;
        assert TradeInfluence399s.limit(market, 1, 2, 0, 13) == 13;
        assert limits.gets == (patched ? 0 : 1);
        limits.put(2L << 32, Collections.singletonMap(1, 5));
        assert TradeInfluence399s.limit(market, 1, 2, 1, 6) == 6;
        assert TradeInfluence399s.limit(market, 3, 2, 0, 6) == 0;
        assert TradeInfluence399s.limit(market, 1, 2, 0, 6) == 5;
        assert TradeInfluence399s.limit(market, 1, 2, 0, 4) == 4;
        limits.clear();
        limits.gets = 0;

        Method sellers = market.getClass().getDeclaredMethod("sellers0", int.class, int.class, boolean.class);
        sellers.setAccessible(true);
        Counts<String, TradeRoutes.Route> routes = new Counts<>();
        market.routeCache = routes;
        String two = "1/2/false/", three = "1/3/false/";
        market.results[3].reservedExport399s[0] = 0;
        routes.put(two, null);
        assert sellers.invoke(market, 1, 0, false).equals(Collections.emptyList());
        assert routes.gets == 1;
        limits.gets = 0;
        routes.gets = 0;
        routes.put(two, TradeRoutes.LAND);
        assert sellers.invoke(market, 1, 0, false).equals(Collections.singletonList(2));
        int perRoute = patched ? 1 : 3;
        assert routes.gets == perRoute;
        assert limits.gets == (patched ? 0 : 3);
        System.err.println("land route reads " + routes.gets + ", empty quota reads " + limits.gets);

        // One unit at 60% loss arrives only with the existing carried fraction.
        routes.gets = 0;
        routes.put(two, new TradeRoutes.Route(10, 20, 18, 0.60));
        market.results[2].reservedExport399s[0] = 1;
        assert sellers.invoke(market, 1, 0, true).equals(Collections.emptyList());
        market.results[1].dispatchedCargo = Collections.singletonMap("损耗/two/0", 200000L);
        assert sellers.invoke(market, 1, 0, true).equals(Collections.singletonList(2));
        assert routes.gets == 2 * perRoute;

        // Compare both sort policies. Each comparison has two separate lookups.
        routes.gets = 0;
        market.results[2].reservedExport399s[0] = 8;
        market.results[3].reservedExport399s[0] = 1;
        routes.put(three, TradeRoutes.LAND);
        assert sellers.invoke(market, 1, 0, false).equals(Arrays.asList(3, 2));
        assert sellers.invoke(market, 1, 0, true).equals(Arrays.asList(2, 3));
        assert routes.gets == 4 * perRoute + 4;
        limits.put(2L << 32, Collections.singletonMap(3, 5));
        assert sellers.invoke(market, 1, 0, true).equals(Collections.singletonList(3));
    }

    public static void main(String[] args) throws Exception {
        if (!EconomyProbe.class.desiredAssertionStatus()) throw new IllegalStateException("use -ea");
        production();
        trade("23".equals(args[0]));
        OUT.flush();
    }
}
