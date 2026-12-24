package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.FrontWaveProbe.*;
import static age.of.civilizations2.jakowski.lukasz.PlayerOrderProbe.*;
import static age.of.civilizations2.jakowski.lukasz.BattleCampaignProbe.at;

/** Resolve all due orders together per province, including reinforcements for an existing battle. */
final class WaveCampaign {
    static int resolve() {
        Game_Calendar.TURN_ID++;
        Map<Integer, List<DivisionCombat.Job>> byTarget = new TreeMap<>();
        int pending = state.orders.size();
        List<DivisionModel.Order> due = DivisionModel.due(state, Game_Calendar.TURN_ID);
        check(due.size() == pending, "expected every adjacent movement due");
        for (DivisionModel.Order o : due) {
            if (!byTarget.containsKey(o.to)) byTarget.put(o.to, new ArrayList<DivisionCombat.Job>());
            byTarget.get(o.to).add(new DivisionCombat.Job(1, o));
        }
        for (int cell : byTarget.keySet()) DivisionCombat.resolve(byTarget.get(cell), cell);
        return byTarget.size();
    }

    // Both provinces have a defender and a route back to 22. As in the s20 host,
    // no new troops, between-turn recovery or voluntary enemy redeployment.
    static void defended(int mainUnits, int sideUnits, int defense, int stance,
                         int mainTurn, int splitTurn) {
        setup(false, 0, 0, 20);
        plan.stance = stance;
        game.cells.put(9, new Province(1, main, side));
        game.cells.get(main).neighbors = new int[] {9, 20};
        game.cells.get(side).neighbors = new int[] {9, 20, 21};
        game.cells.get(20).neighbors = new int[] {main, side, 21, 22};
        game.cells.get(21).neighbors = new int[] {side, 20, 22};
        game.cells.put(22, new Province(2, 21, 20));
        for (int i = 0; i < mainUnits; i++) add(main, 10, true);
        for (int i = 0; i < sideUnits; i++) add(side, 10, true);
        DivisionModel.Division flank = add(21, 9, false);
        DivisionModel.Division center = add(20, defense, false);
        int initialCenter = center.men, initialFlank = flank.men;
        boolean split = wave && splitTurn > 0;
        int occupied = 0, pinned = 0;
        for (int turn = 1; turn <= 12; turn++) {
            issue();
            if (turn == 1) {
                check(state.orders.size() == 2, "both origins must contribute");
                route(main, 20, mainUnits);
                route(side, split ? 21 : 20, sideUnits - 1);
            }
            for (DivisionModel.Order o : state.orders)
                check(o.planSource == plan.id && (o.to == 20 || (split && o.to == 21)),
                        "unexpected diversion against " + defense + " battalions");
            int targets = resolve();
            if (turn == 1) {
                check(targets == (split ? 2 : 1) && center.men < initialCenter, "main battle missing");
                check(split ? flank.men < initialFlank : flank.men == initialFlank, "flank losses");
            }
            if (occupied == 0 && game.getProvince(20).owner == 1) occupied = turn;
            if (pinned == 0 && game.getProvince(21).owner == 1) pinned = turn;
        }
        System.out.println("defended=" + defense + "/9 stance=" + stance + " units=" + mainUnits
                + "/" + sideUnits + " occupied20Turn=" + occupied + " occupied21Turn=" + pinned);
        check(occupied == mainTurn && center.province == 22 && at(1, 20), "main delayed or lost");
        check(pinned == (split ? splitTurn : 0) && flank.province == (split ? 22 : 21), "flank outcome");
        check(state.orders.isEmpty() && plan.front.equals(plan.goals), "failed to hold main goal");
    }

    static void run(int... goals) {
        setup(false, 2, 1, goals);
        boolean deep = goals[0] == 30;
        boolean both = goals.length == 2;
        // 22 gives defenders a retreat path. 31 is a tempting empty province past the goal.
        game.cells.get(21).neighbors = new int[] {side, 20, 22};
        game.cells.put(22, new Province(2, 21));
        if (deep) {
            game.cells.get(20).neighbors = new int[] {main, side, 21, 30};
            game.cells.put(30, new Province(2, 20, 31));
            game.cells.put(31, new Province(2, 30));
        }
        DivisionModel.Division defender = DivisionRuntime.state(2).divisions.get(0);
        int initialMen = defender.men;
        opening(wave, wave ? 2 : 1);
        DivisionModel.Order pin = wave ? route(side, 21, 2) : null;
        int firstTargets = resolve();
        check(firstTargets == (wave ? 2 : 1), "missing first battle");
        check(game.getProvince(20).owner == 1 && at(1, 20), "main did not occupy");
        check(at(2, 21) && (wave ? defender.men < initialMen : defender.men == initialMen),
                "wrong first-turn flank losses");

        int captured = 0;
        for (int turn = 2; turn <= 10; turn++) {
            boolean holding = game.getProvince(goals[goals.length - 1]).owner == 1;
            issue();
            if (turn == 2) {
                check(plan.front.contains(20), "front did not follow occupation");
                if (deep) route(20, 30, wave ? 1 : 2);
                if (both) route(20, 21, wave ? 2 : 3);
            }
            if (wave && captured == 0) {
                check(route(side, 21, 2) == pin && pin.battleDays397k > 0, "pin replaced or stalled");
            }
            if (holding) check(plan.front.containsAll(plan.goals), "failed to hold goals");
            for (DivisionModel.Order o : state.orders) {
                check(o.planSource == plan.id && o.to != 22 && o.to != 31, "outside drawn front");
                // Existing combat may finish and friendly units may return to the line.
                if (holding && game.getProvince(o.to).owner != 1)
                    check(o == pin, "new offensive past completed goal");
            }
            resolve();
            if (deep && turn == 2)
                check(at(1, 20) && at(1, 30) && game.getProvince(30).owner == 1, "lost guard or advance");
            if (captured == 0 && game.getProvince(21).owner == 1) {
                captured = turn;
                check(at(1, 21) && !at(2, 21) && at(2, 22), "occupation or retreat missing");
            }
        }
        check((wave || both) ? captured > 2 : captured == 0, "unexpected flank result");
        check(state.orders.isEmpty(), "orders left after regrouping");
        for (int goal : goals)
            check(game.getProvince(goal).owner == 1 && at(1, goal), "empty goal " + goal);
        System.out.println("goals=" + plan.goals + " firstTargets=" + firstTargets
                + " occupied21Turn=" + captured + " holding=" + plan.front);
    }
}
