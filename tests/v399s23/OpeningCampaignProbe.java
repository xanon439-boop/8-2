package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Same two-origin map and sequence as AiCampaignProbe. Native replenishment, orders, combat
 * and occupation, with no industry or manpower tick. The host supplies a connected depot.
 * Stop at the first occupation or after 25 turns. Stock, delivery and gear are infantry kit.
 */
public final class OpeningCampaignProbe {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static double kit(int civ) {
        double total = 0;
        for (DivisionModel.Division d : DivisionRuntime.state(civ).divisions) {
            Equipment.sync(d);
            total += d.equipment[0];
        }
        return total;
    }

    private static void simulate(int version, int attack, int defend, int init, int deliveryTurn) {
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = g.player = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        SupplyNetwork.publishedGame = g;
        SupplyNetwork.published = new SupplyNetwork();
        DivisionModel.State a = DivisionRuntime.state(1);
        DivisionModel.State b = DivisionRuntime.state(2);
        g.cells.put(10, new Province(1, 20, 11, 40));
        g.cells.put(11, new Province(1, 20, 10, 40));
        g.cells.put(40, new Province(1, 10, 11));
        g.cells.put(20, new Province(2, 10, 11, 21));
        g.cells.put(21, new Province(2, 20));
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        double[] stock = Equipment.ensure(1).equipmentStock;
        double[] reserve = Equipment.ensure(2).equipmentStock;
        Arrays.fill(stock, 0, 5, init);
        Arrays.fill(reserve, 0, 5, 10000);
        for (int i = 0; i < attack; i++) PlayerOrderProbe.add(10 + i, 10, false);
        for (int i = 0; i < defend; i++) PlayerOrderProbe.add(20, 10, false);
        double initialA = kit(1) + stock[0], initialB = kit(2) + reserve[0];
        int first = 0, stop = 0, restart = 0, occupied = 0, delivered = 0;
        for (int turn = 1; turn <= 25; turn++) {
            int delivery = turn == deliveryTurn ? 1500 : 0;
            if (delivery > 0) {
                Equipment.add(1, 0, delivery);
                delivered += delivery;
            }
            DivisionModel.replenish(a, new DivisionRuntime.World(1));
            DivisionModel.replenish(b, new DivisionRuntime.World(2));
            int prior = a.orders.size();
            double ready = BattleCampaignProbe.equipped(1);
            double balance = stock[0];
            AiFront399s19.prepareAttack(1, a.divisions);
            int orders = a.orders.size();
            check(orders >= prior, "lost an existing order");
            if (orders > 0 && first == 0) first = turn;
            if (orders > 0 && stop > 0 && restart == 0) restart = turn;
            if (turn == 1) {
                int expected = version == 23 || (init > 0 && attack == 2) ? attack : 0;
                check(orders == expected, "opening " + attack + " vs " + defend + " stock " + init);
            }
            Set<Long> ids = new HashSet<>();
            for (int i = 0; i < orders; i++) {
                DivisionModel.Order o = a.orders.get(i);
                check(o.to == 20 && !o.divisions.isEmpty(), "unexpected destination or empty order");
                for (Long id : o.divisions) {
                    check(ids.add(id), "duplicate attack");
                    DivisionModel.Division d = DivisionModel.find(a, id);
                    double min = version == 23 ? .80 : .85;
                    if (i >= prior) {
                        check(d.equipment[0] + 1e-7 >= min * Equipment.mainRecipe(d.template, d.men)[0],
                                "attack below threshold");
                    }
                }
            }
            Game_Calendar.TURN_ID++;
            List<DivisionCombat.Job> jobs = new ArrayList<>();
            for (DivisionModel.Order o : DivisionModel.due(a, Game_Calendar.TURN_ID)) {
                jobs.add(new DivisionCombat.Job(1, o));
            }
            if (!jobs.isEmpty()) DivisionCombat.resolve(jobs, 20);
            check(Math.abs(balance - stock[0]) < 1e-6, "order or combat spent reserve");
            int owner = g.getProvince(20).owner;
            if (owner != 1 && orders > 0 && a.orders.isEmpty() && stop == 0) stop = turn;
            double endA = BattleCampaignProbe.equipped(1), endB = BattleCampaignProbe.equipped(2);
            System.out.printf(Locale.ROOT,
                    "%d,%d,%d,%d,%d,%d,%d,%.3f,%.6f,%d,%d,%d,%d,%.6f,%.6f,%.2f,%.2f,%d,%d,%.3f,%.3f,%d%n",
                    version, attack, defend, init, deliveryTurn, turn, delivery, balance, ready,
                    orders - prior, orders, jobs.size(), a.orders.size(), endA, endB,
                    a.divisions.get(0).stability, b.divisions.get(0).stability,
                    DivisionModel.deployed(a), DivisionModel.deployed(b),
                    initialA + delivered - stock[0] - kit(1), initialB - reserve[0] - kit(2), owner);
            if (owner == 1) {
                check(a.orders.isEmpty() && BattleCampaignProbe.at(1, 20)
                        && !BattleCampaignProbe.at(2, 20), "incomplete occupation");
                occupied = turn;
                break;
            }
        }
        if (version == 22) {
            if (attack == 1 || (init == 0 && deliveryTurn == 0))
                check(first == 0, "unexpected baseline opening");
            else if (init == 0) check(first == deliveryTurn, "baseline delivery delayed");
            else if (init == 10000) check(stop == 5 && restart == 9 && occupied == 13, "rich baseline");
            else if (deliveryTurn == 14)
                check(stop == 5 && restart == 14 && occupied == 25, "delivery baseline");
            else check(stop == 5 && restart == 0 && occupied == 0, "limited baseline");
        } else if (attack == 2) {
            check(stop == 5, "ongoing combat stopped above 70% or continued below it");
            if (init == 0 && deliveryTurn == 0)
                check(restart == 0 && occupied == 0, "restarted without replenishment");
            else if (init == 0) check(restart == deliveryTurn, "missed replenishment");
            else check(restart == 8 && occupied > restart && occupied < 14,
                    "expected restart at 80% and occupation before delivery");
        }
    }

    public static void main(String[] args) {
        int version = Integer.parseInt(args[0]);
        check(version == 22 || version == 23, "expected 22 or 23");
        System.out.println("version,attack,defend,initialStock,deliveryTurn,turn,delivery,stock,"
                + "readyBefore,newOrders,orders,due,remaining,attackerEnd,defenderEnd,"
                + "firstAttackerOrg,firstDefenderOrg,attackerMen,defenderMen,"
                + "attackerKitLost,defenderKitLost,owner");
        for (int init : new int[] {10000, 800, 0}) simulate(version, 2, 1, init, 0);
        simulate(version, 2, 1, 800, 14);
        simulate(version, 2, 1, 0, 14);
        simulate(version, 1, 1, 10000, 0);
        simulate(version, 1, 2, 10000, 0);
    }
}
