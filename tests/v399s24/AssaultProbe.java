package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/** Shared s20 map host. All selection, width, fuel deductions and orders come from the export. */
public final class AssaultProbe {
    // Only the separate counting JVM invokes these hooks.
    static final int[] calls = new int[6];
    static void hit(int index) { calls[index]++; }

    static final BitSet cut = new BitSet();

    private static final class Front extends Game {
        boolean isAlly(int a, int b) { return a == b || a + b == 4; }
        boolean getCivsAtWar(int a, int b) { return a > 0 && b > 0 && (a == 2) != (b == 2); }
    }

    private final DivisionModel.State state, ally;
    private final List<DivisionModel.Division> pool = new ArrayList<>(), guards = new ArrayList<>();
    private final int targets, routes;

    private static DivisionModel.Division unit(int id, boolean armor, int size) {
        Province p = CFG.game.getProvince(id);
        DivisionModel.State army = DivisionRuntime.state(p.owner);
        DivisionModel.Division d = new DivisionModel.Division();
        d.id = army.next();
        d.province = id;
        d.template = new DivisionModel.Template();
        Arrays.fill(d.template.line, -1);
        Arrays.fill(d.template.line, 0, size, 0);
        if (armor) d.template.line[0] = 3;
        d.men = d.maximum();
        d.gear = 100000;
        d.supplies = armor ? 0 : 100;
        d.stability = d.cap();
        army.divisions.add(d);
        p.men += d.men;
        return d;
    }

    private static void queue(int civ, DivisionModel.Division d, int to) {
        DivisionModel.order(DivisionRuntime.state(civ), Collections.singleton(d.id), to,
                new DivisionRuntime.World(civ));
    }

    private AssaultProbe(int targets, int routes, int depth, int defenders, int allies, boolean armor) {
        cut.clear();
        this.targets = targets;
        this.routes = routes;
        CFG.game = new Front();
        DivisionRuntime.game = CFG.game;
        IndustryRules.indexedGame = CFG.game;
        Ai318.resetSession();
        state = DivisionRuntime.state(1);
        ally = DivisionRuntime.state(3);
        FuelLogistics.limit = 100000;
        SupplyRules.cap = 500000L;
        ArmyTransit.fail = 0;
        for (int civ = 1; civ <= 3; civ++)
            Arrays.fill(Equipment.ensure(civ).equipmentStock, 0, Equipment.SUPPLY, 100000);

        // A real backlog, including armored units whose fuel is already committed.
        new Province(90, 1, 91);
        new Province(91, 1, 90);
        for (int i = 0; i < 128; i++) queue(1, unit(90, i % 4 == 0, 10), 91);
        assert state.orders.size() == 128 && DivisionAi.pendingFuel(1) > 0;

        for (int t = 0; t < targets; t++) {
            int to = 60 + t;
            int[] edges = new int[routes + 1];
            for (int r = 0; r < routes; r++) {
                int from = edges[r] = 10 + t * routes + r;
                new Province(from, 1, to) { int getLevelOfFort() { return 1; } };
                DivisionModel.Division guard = unit(from, armor, 10);
                guard.entrenchment = 20;
                guards.add(guard);
                pool.add(guard);
                for (int d = 0; d < depth; d++) pool.add(unit(from, armor, 5));
            }
            edges[routes] = 75 + t;
            new Province(75 + t, 3, to);
            new Province(to, 2, edges);
            for (int i = 0; i < defenders; i++) unit(to, false, 10);
            for (int i = 0; i < allies; i++) queue(3, unit(75 + t, false, 5), to);
            List<DivisionCombat.Force> queued = DivisionAi.queuedForces(1, to);
            assert queued.size() == allies;
            for (DivisionCombat.Force f : queued) assert f.c == 3 && f.order398u != null;
        }
    }

    private static String orders(List<DivisionModel.Order> orders) {
        StringBuilder out = new StringBuilder();
        for (DivisionModel.Order o : orders) {
            out.append(o.id).append('/').append(o.from).append('/').append(o.to).append('/')
                .append(o.moveCost).append('/').append(o.created).append('/').append(o.planSource)
                .append('/').append(o.warEnemy).append(o.divisions);
        }
        return out.toString();
    }

    private String widths() {
        StringBuilder out = new StringBuilder();
        for (int t = 0; t < targets; t++) {
            for (int r = 0; r < routes; r++)
                out.append(CombatWidth.potentialWidth(1, 10 + t * routes + r, 60 + t)).append(',');
        }
        return out.toString();
    }

    private long run(String name, int expected, int depth) {
        boolean report = name != null;
        int start = state.orders.size();
        String prior = orders(state.orders), friendly = orders(ally.orders);
        String before = report ? widths() : "";
        double[] stock = Equipment.ensure(1).equipmentStock.clone();
        Ai318.prepare(1, pool);
        ArmyTransit.attempts = 0;
        Arrays.fill(calls, 0);
        long then = System.nanoTime();
        int issued = AiBreakthrough399s20.attack(1, pool);
        long ns = System.nanoTime() - then;
        int[] counts = calls.clone();

        assert issued == expected : name + " issued " + issued;
        assert ArmyTransit.attempts == ("rollback".equals(name) ? 2 : expected);
        assert PlanOrders.issuing398u() == null && state.orders.size() == start + issued;
        assert prior.equals(orders(state.orders.subList(0, start))) && friendly.equals(orders(ally.orders));
        assert Arrays.equals(stock, Equipment.ensure(1).equipmentStock);
        for (DivisionModel.Division d : guards) assert !d.moving;
        Set<Long> moved = new HashSet<>();
        List<DivisionModel.Order> added = state.orders.subList(start, state.orders.size());
        for (int i = 0; i < issued; i++) {
            DivisionModel.Order o = added.get(i);
            assert o.from == 10 + i && o.to == 60 + i / routes && o.divisions.size() == depth : name;
        }
        for (DivisionModel.Order o : state.orders) {
            assert !o.divisions.isEmpty();
            for (long id : o.divisions) {
                assert moved.add(id) && DivisionModel.find(state, id).province == o.from;
            }
        }
        for (DivisionModel.Division d : state.divisions) assert d.moving == moved.contains(d.id);
        if (report) {
            StringBuilder supply = new StringBuilder();
            for (int p : new TreeSet<Integer>(CFG.game.cells.keySet()))
                supply.append(AiSupplyBudget399s13.projectedRatio(p, 0)).append(',');
            String after = widths();
            if ("rollback".equals(name) || "empty".equals(name)) {
                assert before.equals(after);
                assert AiSupplyBudget399s13.projectedRatio(60, 0) == CFG.game.getProvince(60).men / (double) SupplyRules.cap;
            }
            if ("low".equals(name)) assert DivisionAi.budget(1) == 0.0 && !before.equals(after);
            System.out.println("RESULT " + name + " attempts=" + ArmyTransit.attempts + " issued=" + issued
                    + " sequence=" + state.sequence + " orders=" + orders(added) + " fuel=" + DivisionAi.budget(1)
                    + " widths=" + before + "/" + after + " supply=" + supply);
            System.out.println("COUNT " + name + " " + Arrays.toString(counts));
        }
        return ns;
    }

    private static void outages() {
        AssaultProbe isolated = new AssaultProbe(1, 2, 3, 10, 3, true);
        cut.set(10, 12);
        double reserve = DivisionAi.budget(1);
        for (DivisionModel.Division d : isolated.pool) {
            double cost = Command375.marchCost(d, 1);
            assert cost > 0 && cost < reserve;
            d.supplies = cost / 2;
            assert DivisionAi.availableFuel(1, d) < cost;
        }
        String narrow = isolated.widths();
        isolated.run("isolated_short", 0, 0);
        for (DivisionModel.Division d : isolated.pool) d.supplies = Command375.marchCost(d, 1);
        assert !narrow.equals(isolated.widths());
        isolated.run("isolated_full", 2, 3);
        assert DivisionAi.budget(1) == reserve;

        // Posts 10 and 12 have no route. Only post 10 carries enough for a full march.
        AssaultProbe mixed = new AssaultProbe(1, 3, 3, 10, 3, true);
        cut.set(10);
        cut.set(12);
        double expected = DivisionAi.budget(1);
        for (DivisionModel.Division d : mixed.pool) {
            double cost = Command375.marchCost(d, 1);
            d.supplies = d.province == 10 ? cost : cost / 2;
            assert (DivisionAi.availableFuel(1, d) >= cost) == (d.province != 12);
            if (d.province == 11 && !mixed.guards.contains(d)) expected -= cost - DivisionLogistics.carried(d);
        }
        assert CombatWidth.potentialWidth(1, 11, 60) > CombatWidth.potentialWidth(1, 12, 60);
        mixed.run("mixed", 2, 3);
        assert Math.abs(DivisionAi.budget(1) - expected) < 1.0e-7;
    }

    private static AssaultProbe large() {
        return new AssaultProbe(12, 4, 5, 10, 2, true);
    }

    public static void main(String[] args) {
        CFG.game = new Front();
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        large().run("large", 4, 3);
        new AssaultProbe(1, 2, 3, 6, 0, false).run("deep", 2, 3);
        new AssaultProbe(2, 3, 9, 0, 1, true).run("ordinary", 6, 9);
        AssaultProbe low = new AssaultProbe(1, 3, 4, 5, 3, true);
        FuelLogistics.limit = DivisionAi.pendingFuel(1);
        low.run("empty", 0, 0);
        FuelLogistics.limit += 2 * Command375.marchCost(low.pool.get(1), 1);
        low.run("low", 2, 1);
        outages();
        AssaultProbe invalid = new AssaultProbe(1, 2, 4, 5, 3, true);
        FuelLogistics.limit = Double.NaN;
        invalid.run("nan", 0, 0);
        FuelLogistics.limit = Double.POSITIVE_INFINITY;
        invalid.run("infinite", 0, 0);
        AssaultProbe fail = new AssaultProbe(1, 2, 1, 1, 0, false);
        ArmyTransit.fail = 11;
        fail.run("rollback", 0, 0);
        ArmyTransit.fail = 0;
        fail.run("retry", 2, 1);
        if (args[0].equals("plain")) {
            for (int i = 0; i < 5; i++) large().run(null, 4, 3);
            long[] ns = new long[9];
            for (int i = 0; i < ns.length; i++) ns[i] = large().run(null, 4, 3);
            Arrays.sort(ns);
            System.out.println("TIME median_ns=" + ns[ns.length / 2] + " samples_ns=" + Arrays.toString(ns));
        }
    }
}
