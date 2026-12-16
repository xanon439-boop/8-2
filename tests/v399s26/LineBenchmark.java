package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/** One planned axis with a rear province on each side and up to 20 turns of replenishment. */
public final class LineBenchmark {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message + " at turn " + Game_Calendar.TURN_ID);
    }

    private static DivisionModel.Division unit(int cell, String kind, boolean assigned) {
        DivisionModel.Division d = PlayerOrderProbe.add(cell, 1, assigned);
        Province p = CFG.game.cells.get(cell);
        p.men -= d.men;
        Arrays.fill(d.template.line, -1);
        int n = 0;
        for (char type : kind.toCharArray()) d.template.line[n++] = type - '0';
        ArmyDesign398s.groupNew(d.template);
        d.template.name = "bench";
        d.template.validate();
        d.men = d.maximum();
        p.men += d.men;
        d.gear = 100000;
        d.equipment = null;
        Equipment.sync(d);
        d.stability = d.cap();
        return d;
    }

    private static void checkOrders(DivisionModel.State a, BattlePlans.Plan plan) {
        Set<Long> used = new HashSet<>();
        for (DivisionModel.Order o : a.orders) {
            check(o.from == 10 && o.to == 20 && o.planSource == plan.id, "wrong route or plan");
            check(!o.divisions.isEmpty(), "empty order");
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(a, id);
                check(d != null && plan.units.contains(id) && used.add(id)
                        && d.moving && d.province == o.from, "invalid or repeated division");
            }
        }
    }

    private static void checkState(DivisionModel.State state, double[] stock) {
        for (double count : stock) check(Double.isFinite(count) && count >= 0, "invalid stock");
        for (DivisionModel.Division d : state.divisions) {
            check(d.men >= 0 && Double.isFinite(d.gear) && d.gear >= 0
                    && Double.isFinite(d.stability), "invalid division");
        }
    }

    private static void simulate(String pattern, String def, int aa, int dd, int entrench,
                                 int planPercent, int turns) {
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = g;
        SupplyNetwork.published = new SupplyNetwork();
        DivisionModel.State a = DivisionRuntime.state(1), b = DivisionRuntime.state(2);
        BattlePlans.Plan plan = PlayerOrderProbe.plan = new BattlePlans.Plan();
        plan.id = a.next();
        plan.armySlot = 5;
        plan.enabled = true;
        plan.enemy = 2;
        plan.front.add(10);
        plan.goals.add(20);
        a.battlePlans.add(plan);
        g.cells.put(10, new Province(1, 20, 11));
        g.cells.put(11, new Province(1, 10));
        g.cells.put(20, new Province(2, 10, 21));
        g.cells.put(21, new Province(2, 20));
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        double[] stock = Equipment.ensure(1).equipmentStock;
        double[] other = Equipment.ensure(2).equipmentStock;
        Arrays.fill(stock, 0, 5, 60000);
        Arrays.fill(other, 0, 5, 60000);
        for (int j = 0; j < aa; j++) unit(10, pattern, true).planning = planPercent;
        for (int j = 0; j < dd; j++) unit(20, def, false).entrenchment = entrench;

        int first = 0, took = 0, fights = 0;
        double firstAtk = 0, firstDef = 0;
        for (int t = 1; t <= turns; t++) {
            BattlePlans.player(1);
            checkOrders(a, plan);
            if (!a.orders.isEmpty() && first == 0) first = t;
            Game_Calendar.TURN_ID++;
            List<DivisionCombat.Job> jobs = new ArrayList<>();
            for (DivisionModel.Order o : DivisionModel.due(a, Game_Calendar.TURN_ID))
                jobs.add(new DivisionCombat.Job(1, o));
            if (!jobs.isEmpty()) {
                fights++;
                DivisionCombat.resolve(jobs, 20);
                if (fights == 1) {
                    firstAtk = BattleCampaignProbe.equipped(1);
                    firstDef = BattleCampaignProbe.equipped(2);
                }
            }
            Land397l.maintain(1, a);
            Land397l.maintain(2, b);
            checkState(a, stock);
            checkState(b, other);
            for (Province p : g.cells.values()) check(p.men >= 0, "negative province strength");
            if (g.getProvince(20).owner == 1) {
                check(fights > 1 && a.orders.isEmpty(), "instant or unfinished occupation");
                check(BattleCampaignProbe.at(1, 20) && !BattleCampaignProbe.at(2, 20),
                        "invalid occupation");
                took = t;
                break;
            }
            check(BattleCampaignProbe.at(1, 10), "front abandoned before occupation");
            DivisionModel.replenish(a, new DivisionRuntime.World(1));
            DivisionModel.replenish(b, new DivisionRuntime.World(2));
            checkState(a, stock);
            checkState(b, other);
        }
        System.out.printf(Locale.ROOT, "%s,%s,%d,%d,%d,%d,%d,%d,%d,%.3f,%.3f%n",
                pattern, def, aa, dd, entrench, planPercent, first, fights, took, firstAtk, firstDef);
    }

    public static void main(String[] args) {
        String base = "000000000";
        System.out.println("attack,defender,aa,dd,entrench,plan,first,fights,took,gearA,gearD");
        for (String pat : new String[] {base, "0000000002", "000000022", "44443333",
                                        "444444443333333", "00000000000022"}) {
            for (int[] q : new int[][] {{1,1}, {2,1}, {1,2}, {3,2}, {4,2}, {10,5}, {18,12}}) {
                for (int k : new int[] {0, 20}) simulate(pat, base, q[0], q[1], k, 30, 20);
            }
        }
    }
}
