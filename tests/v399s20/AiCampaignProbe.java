package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Run one AI opening and settlement per turn. Both sides use the native replenishment code and a
 * fully connected depot, with no manpower reserve. No industry tick. At most one explicitly
 * recorded warehouse delivery.
 */
public final class AiCampaignProbe {
    static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    static void simulate(int version, int init) {
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = false;
        g.player = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        SupplyNetwork.publishedGame = g;
        SupplyNetwork.published = new SupplyNetwork();
        DivisionModel.State s = DivisionRuntime.state(1);
        g.cells.put(10, new Province(1, 20, 11, 40));
        g.cells.put(11, new Province(1, 20, 10, 40));
        g.cells.put(40, new Province(1, 10, 11));
        g.cells.put(20, new Province(2, 10, 11, 21));
        g.cells.put(21, new Province(2, 20));
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        IndustryRules.Country stock = Equipment.ensure(1);
        Arrays.fill(stock.equipmentStock, 0, 5, init);
        Arrays.fill(Equipment.ensure(2).equipmentStock, 0, 5, 10000);
        PlayerOrderProbe.add(10, 10, false);
        PlayerOrderProbe.add(11, 10, false);
        PlayerOrderProbe.add(20, 10, false);
        int stop = 0, restart = 0, occupied = 0;
        for (int turn = 1; turn <= 25; turn++) {
            int delivery = init == 800 && turn == 14 ? 1500 : 0;
            if (delivery > 0) Equipment.add(1, 0, delivery);
            DivisionModel.replenish(s, new DivisionRuntime.World(1));
            DivisionModel.replenish(DivisionRuntime.state(2), new DivisionRuntime.World(2));
            int prior = s.orders.size();
            double ready = BattleCampaignProbe.equipped(1);
            double balance = stock.equipmentStock[0];
            AiFront399s19.prepareAttack(1, s.divisions);
            int orders = s.orders.size();
            if (stop > 0 && restart == 0 && orders > 0) restart = turn;
            if (version == 19 || init == 0)
                check(orders == 0, "old deadlock or empty stock control changed");
            if (version == 20 && init > 0 && turn == 1)
                check(orders == 2, "failed to start coordinated attack");
            if (balance == 0) check(orders == 0, "attacked without reserves");
            if (prior == 0 && orders > 0) {
                for (DivisionModel.Order o : s.orders) {
                    for (Long id : o.divisions) {
                        check(
                                DivisionModel.find(s, id).equipped() + 1e-7 >= .85,
                                "premature restart");
                    }
                }
            }
            Game_Calendar.TURN_ID++;
            List<DivisionCombat.Job> jobs = new ArrayList<>();
            for (DivisionModel.Order o : DivisionModel.due(s, Game_Calendar.TURN_ID)) {
                check(o.to == 20, "unexpected destination");
                jobs.add(new DivisionCombat.Job(1, o));
            }
            if (!jobs.isEmpty()) DivisionCombat.resolve(jobs, 20);
            check(
                    Math.abs(balance - stock.equipmentStock[0]) < 1e-6,
                    "order or combat spent reserve");
            int owner = g.getProvince(20).owner;
            if (owner != 1 && orders > 0 && s.orders.isEmpty() && stop == 0) stop = turn;
            System.out.printf(
                    Locale.ROOT,
                    "%d,%d,%d,%d,%.3f,%.4f,%d,%d,%.4f,%.4f,%.2f,%.2f,%d%n",
                    version,
                    init,
                    turn,
                    delivery,
                    balance,
                    ready,
                    orders,
                    s.orders.size(),
                    BattleCampaignProbe.equipped(1),
                    BattleCampaignProbe.equipped(2),
                    s.divisions.get(0).stability,
                    DivisionRuntime.state(2).divisions.get(0).stability,
                    owner);
            if (owner == 1) {
                check(s.orders.isEmpty() && BattleCampaignProbe.at(1, 20), "incomplete occupation");
                occupied = turn;
                break;
            }
        }
        if (version == 20 && init > 0) {
            check(
                    stop > 0 && restart > stop && occupied > restart,
                    "no stop, restart or occupation");
            if (init == 10000) check(restart >= stop + 3, "rest window skipped");
            if (init == 800) check(restart >= 14, "restarted before delivery");
        } else check(occupied == 0, "unexpected capture");
    }

    public static void main(String[] args) {
        int v = Integer.parseInt(args[0]);
        check(v == 19 || v == 20, "expected version 19 or 20");
        System.out.println(
                "version,initialStock,turn,delivery,stock,readyBefore,orders,remaining,attackerEnd,"
                        + "defenderEnd,firstAttackerOrg,defenderOrg,owner");
        for (int initial : new int[] {10000, 800, 0}) simulate(v, initial);
    }
}
