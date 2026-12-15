package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Compare the same player turn on a DEX translated by dex2jar. Run with 19 or 20 as the only
 * argument. Ratios describe a hypothetical first division and all assigned divisions. The actual
 * turn selects and issues its own orders.
 */
public final class PlayerOrderProbe {
    static boolean old;

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static BattlePlans.Plan plan;

    static DivisionModel.Division add(int cell, int battalions, boolean assigned) {
        Province p = CFG.game.getProvince(cell);
        DivisionModel.State s = DivisionRuntime.state(p.owner);
        DivisionModel.Division d = new DivisionModel.Division();
        d.id = s.next();
        d.province = cell;
        d.template = new DivisionModel.Template();
        Arrays.fill(d.template.line, 0, battalions, 0);
        d.men = d.maximum();
        d.gear = 100000;
        d.supplies = 100;
        d.stability = d.cap();
        s.divisions.add(d);
        if (assigned) {
            plan.units.add(d.id);
            d.readyProvince398t = cell;
            d.readyPlan398t = plan.id;
            d.planning = 30;
        }
        p.men += d.men;
        return d;
    }

    @SuppressWarnings("unchecked")
    static double ratio(int count) throws Exception {
        java.lang.reflect.Field f = PlanOrders.class.getDeclaredField("source");
        f.setAccessible(true);
        ThreadLocal<BattlePlans.Plan> tls = (ThreadLocal<BattlePlans.Plan>) f.get(null);
        tls.set(plan);
        try {
            ArrayList<DivisionCombat.Force> forces = new ArrayList<>();
            for (long id : plan.units.subList(0, count))
                forces.add(
                        new DivisionCombat.Force(
                                1, DivisionModel.find(DivisionRuntime.state(1), id)));
            return DivisionAi.organizationRatio(1, forces, 20);
        } finally {
            tls.remove();
        }
    }

    static void simulate(int axes, int units, int def, int flank, int ent, int ready)
            throws Exception {
        Game g = CFG.game = new Game();
        DivisionRuntime.game = g;
        DivisionModel.State s = DivisionRuntime.state(1);
        plan = new BattlePlans.Plan();
        plan.id = s.next();
        plan.armySlot = 5;
        plan.enabled = true;
        plan.enemy = 2;
        plan.goals.add(20);
        s.battlePlans.add(plan);
        g.cells.put(20, new Province(2, axes == 1 ? new int[] {10} : new int[] {10, 11}));
        for (int i = 0; i < axes; i++) {
            plan.front.add(10 + i);
            g.cells.put(10 + i, new Province(1, 20, 30 + i, 40 + i));
            g.cells.put(30 + i, new Province(2, 10 + i));
            g.cells.put(40 + i, new Province(1, 10 + i));
            for (int j = 0; j < units; j++) add(10 + i, 10, true).planning = ready;
            if (flank > 0) add(30 + i, flank, false);
            add(40 + i, 10, false);
        }
        if (def > 0) add(20, def, false).entrenchment = ent;
        System.out.printf(
                Locale.ROOT,
                "axes=%d n=%d def=%d flank=%d ent=%d plan=%d ratios=%.3f/%.3f   ",
                axes,
                units,
                def,
                flank,
                ent,
                ready,
                ratio(1),
                ratio(plan.units.size()));
        BattlePlans.player(1);
        check(plan.lastTurn == Game_Calendar.TURN_ID, "player turn skipped");
        check(PlanOrders.issuing398u() == null, "plan context leaked");
        Set<Long> used = new HashSet<>();
        for (DivisionModel.Order o : s.orders) {
            check(
                    o.to == 20 && plan.front.contains(o.from) && o.planSource == plan.id,
                    "wrong route or plan");
            check(!o.divisions.isEmpty(), "empty order");
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(s, id);
                check(
                        plan.units.contains(id) && used.add(id) && d.moving && d.province == o.from,
                        "invalid or repeated division");
            }
        }
        if (old) {
            int deployable = units - (flank > 0 ? 1 : 0);
            boolean attacks = deployable > 0 && (def < 10 || axes * deployable >= 2);
            check(s.orders.size() == (attacks ? axes : 0), "s19 regression: " + plan.status);
            check(used.size() == (attacks ? deployable * axes : 0), "wrong s19 guard count");
        }
        if (flank == 0 && def == 0) check(s.orders.size() == axes, "empty target blocked");
        if (flank == 0 && def == 10 && axes == 1 && units == 1 && ready == 30 && ent == 0)
            check(s.orders.size() == (old ? 0 : 1), "prepared single attack");
        int first = s.orders.size();
        BattlePlans.player(1);
        check(first == s.orders.size(), "more orders on same turn");
        System.out.print(plan.status + " ");
        for (DivisionModel.Order o : s.orders)
            System.out.print(
                    "["
                            + o.from
                            + "=>"
                            + o.to
                            + " ids="
                            + o.divisions
                            + " plan="
                            + o.planSource
                            + "]");
        System.out.println();
    }

    // Use the native Front397q.cover pass and then resolve both movements.
    // One neighboring guard cannot be counted twice, even with two empty posts.
    static void handover(int flank, boolean assigned, boolean secondGap, int railStreak) {
        Game g = CFG.game = new Game();
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        DivisionModel.State state = DivisionRuntime.state(1);
        plan = new BattlePlans.Plan();
        state.battlePlans.add(plan);
        plan.id = state.next();
        plan.enabled = true;
        plan.armySlot = 5;
        plan.enemy = 2;
        plan.front.add(10);
        plan.goals.add(20);
        g.cells.put(10, new Province(1, 20, 30, 40));
        g.cells.put(20, new Province(2, 10, 21));
        g.cells.put(21, new Province(2, 20));
        g.cells.put(30, new Province(2, 10));
        g.cells.put(40, new Province(1, 10));
        if (secondGap) {
            g.cells.put(10, new Province(1, 20, 30, 40, 9));
            g.cells.put(20, new Province(2, 10, 9, 21));
            g.cells.put(40, new Province(1, 10, 9));
            g.cells.put(9, new Province(1, 10, 20, 31, 40));
            g.cells.put(31, new Province(2, 9));
            plan.front.add(9);
            add(31, 10, false);
        }
        DivisionModel.Division front = add(10, 10, true);
        DivisionModel.Division rear = add(40, 10, assigned);
        if (flank > 0) add(30, flank, false);
        if (railStreak >= 0) {
            plan.stance = 2;
            front.province = 40;
            front.rail398t = new int[] {40, 10};
            front.advanceStreak = railStreak;
            front.lastAdvanceTurn = railStreak == 0 ? Integer.MIN_VALUE : 4;
            g.cells.get(40).saveProvinceData.rail361 = new int[] {10, 1};
            g.cells.get(10).saveProvinceData.rail361 = new int[] {40, 1};
            Rail398t.advance(1, state);
            check(front.province == 10 && front.rail398t == null, "train did not arrive");
        }
        BattlePlans.player(1);
        System.out.printf(
                "flank=%d assigned=%s secondGap=%s railStreak=%d orders=%d%n",
                flank, assigned, secondGap, railStreak, state.orders.size());
        Game_Calendar.TURN_ID++;
        for (DivisionModel.Order o : DivisionModel.due(state, Game_Calendar.TURN_ID)) {
            DivisionCombat.resolve(Collections.singletonList(new DivisionCombat.Job(1, o)), o.to);
        }
        if (railStreak >= 0) {
            check(front.province == 20, "rail arrival confused with capture");
        } else {
            check(front.province == 10 || rear.province == 10, "abandoned threatened flank");
            if (!assigned) check(rear.province == 40 && front.province == 10, "unassigned cover");
            if (assigned && !secondGap && flank == 1)
                check(front.province == (old ? 10 : 20) && rear.province == 10, "failed handover");
        }
    }

    public static void main(String[] args) throws Exception {
        check(
                args.length == 1 && ("19".equals(args[0]) || "20".equals(args[0])),
                "expected 19 or 20");
        old = "19".equals(args[0]);
        for (int def : new int[] {0, 5, 10})
            for (int flank : new int[] {0, 1, 10}) {
                simulate(1, 1, def, flank, 0, 30);
                simulate(1, 2, def, flank, 0, 30);
                simulate(2, 1, def, flank, 0, 30);
            }
        for (int ent : new int[] {0, 20, 35})
            for (int ready : new int[] {0, 10, 20, 30}) {
                simulate(1, 1, 10, 0, ent, ready);
                simulate(1, 2, 10, 0, ent, ready);
            }
        handover(1, false, false, -1);
        handover(9, false, false, -1);
        handover(1, true, false, -1);
        handover(1, true, true, -1);
        handover(9, true, true, -1);
        handover(0, false, false, 0);
        handover(0, false, false, 1);
    }
}
