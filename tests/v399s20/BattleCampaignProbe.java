package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/**
 * Deterministic consecutive combat turns, using native orders, losses, retreat and occupation. No
 * between-turn production, replacements or new divisions.
 */
public final class BattleCampaignProbe {
    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static boolean at(int country, int cell) {
        for (DivisionModel.Division d : DivisionRuntime.state(country).divisions) {
            if (d.province == cell) return true;
        }
        return false;
    }

    static double equipped(int country) {
        double need = 0, gear = 0;
        for (DivisionModel.Division d : DivisionRuntime.state(country).divisions) {
            Equipment.sync(d);
            check(d.gear >= 0 && d.gear <= d.need() + 1e-5, "gear out of range");
            need += d.need();
            gear += d.gear;
        }
        return need == 0 ? 0 : gear / need;
    }

    static void simulate(
            int version, int attack, int defend, int ready, int entrenchment, int battalions) {
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        DivisionModel.State s = DivisionRuntime.state(1);
        BattlePlans.Plan plan = PlayerOrderProbe.plan = new BattlePlans.Plan();
        plan.id = s.next();
        plan.armySlot = 5;
        plan.enabled = true;
        plan.enemy = 2;
        plan.front.add(10);
        plan.goals.add(20);
        s.battlePlans.add(plan);
        g.cells.put(10, new Province(1, 20));
        g.cells.put(20, new Province(2, 10, 21));
        g.cells.put(21, new Province(2, 20));
        for (int i = 0; i < attack; i++)
            PlayerOrderProbe.add(10, battalions, true).planning = ready;
        for (int i = 0; i < defend; i++)
            PlayerOrderProbe.add(20, battalions, false).entrenchment = entrenchment;
        double a = equipped(1), d = equipped(2);
        int first = 0, firstArrival = 0;
        for (int turn = 1; turn <= 16; turn++) {
            BattlePlans.player(1);
            if (first == 0 && !s.orders.isEmpty()) first = turn;
            Game_Calendar.TURN_ID++;
            List<DivisionCombat.Job> jobs = new ArrayList<>();
            for (DivisionModel.Order o : DivisionModel.due(s, Game_Calendar.TURN_ID)) {
                check(o.to == 20, "unexpected destination");
                jobs.add(new DivisionCombat.Job(1, o));
            }
            if (!jobs.isEmpty()) DivisionCombat.resolve(jobs, 20);
            if (turn == 3) {
                a = equipped(1);
                d = equipped(2);
            }
            if (g.getProvince(20).owner == 1) {
                firstArrival = turn;
                check(s.orders.isEmpty(), "order remained after occupation");
                check(at(1, 20), "empty occupation");
                check(!at(2, 20), "no retreat");
                break;
            }
        }
        if (defend > attack || defend == 30 || (attack == 1 && (ready == 0 || entrenchment > 0))) {
            check(first == 0, "charged a poor target");
        }
        if (attack == 3 && defend == 2 && ready == 30 && entrenchment == 0) {
            check(first == 1 && firstArrival > 3, "failed to sustain a viable attack");
            if (version == 19) check(a > .99999 && d > .99999, "legacy gear control");
            else check(a < .8 && d > a + .08, "attacker wear absent");
        }
        if (attack == 90 && defend == 10 || battalions == 15) {
            if (version == 19) check(first == 0, "old width control");
            else check(first == 1 && firstArrival > 3 && firstArrival <= 16, "width deadlock");
        }
        if (attack == 1 && defend == 1 && ready == 30 && entrenchment == 0) {
            check(first == (version == 19 ? 0 : 1) && firstArrival == 0, "equal front control");
        }
        System.out.printf(
                Locale.ROOT,
                "%d,%d,%d,%d,%d,%d,%d,%d,%.4f,%.4f,%.4f,%.4f%n",
                version,
                attack,
                defend,
                ready,
                entrenchment,
                battalions,
                first,
                firstArrival,
                a,
                d,
                equipped(1),
                equipped(2));
    }

    public static void main(String[] args) {
        int v = Integer.parseInt(args[0]);
        check(v == 19 || v == 20, "expected version 19 or 20");
        System.out.println(
                "version,attack,defend,plan,entrenchment,battalions,firstOrder,occupied,attacker3,defender3,attackerEnd,defenderEnd");
        for (int[] pair :
                new int[][] {
                    {1, 1}, {1, 2}, {2, 1}, {3, 2}, {6, 4}, {12, 10}, {90, 10}, {90, 30}
                }) {
            for (int p : new int[] {0, 30}) simulate(v, pair[0], pair[1], p, 0, 10);
        }
        simulate(v, 1, 1, 30, 35, 10);
        simulate(v, 3, 2, 30, 35, 10);
        simulate(v, 20, 6, 30, 0, 15);
    }
}
