package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.PlayerOrderProbe.*;

/** Only the game host and fixtures are local. All decisions go through BattlePlans.player. */
public final class FrontWaveProbe {
    static boolean wave;
    static DivisionModel.State state;
    static Game game;
    static int main, side;
    static int cases;

    // Only side has a choice. Swap province numbers to catch dependence on iteration order.
    static void setup(boolean mirror, int units, int defenders, int... goals) {
        cases++;
        game = CFG.game = new Game();
        Game_Calendar.TURN_ID = 45;
        WarDiplomacyRules.dmz = 0;
        DivisionRuntime.game = game;
        IndustryRules.indexedGame = game;
        state = DivisionRuntime.state(1);
        plan = new BattlePlans.Plan();
        plan.id = state.next();
        plan.armySlot = 5;
        plan.enabled = true;
        plan.enemy = 2;
        for (int goal : goals) plan.goals.add(goal);
        state.battlePlans.add(plan);
        main = mirror ? 11 : 10;
        side = mirror ? 10 : 11;
        plan.front.add(main);
        plan.front.add(side);
        game.cells.put(main, new Province(1, 20));
        game.cells.put(side, new Province(1, 20, 21));
        game.cells.put(20, new Province(2, main, side, 21));
        game.cells.put(21, new Province(2, side, 20));
        for (int cell : plan.front)
            for (int i = 0; i < units; i++) add(cell, 10, true);
        if (defenders > 0) add(21, defenders, false);
    }

    static void issue() {
        List<Integer> goals = new ArrayList<>(plan.goals);
        BattlePlans.player(1);
        List<DivisionModel.Order> first = new ArrayList<>(state.orders);
        BattlePlans.player(1);
        check(first.equals(state.orders), "same-turn reissue");
        check(goals.equals(plan.goals) && PlanOrders.issuing398u() == null, "plan changed or leaked");
        if (plan.enabled) check(plan.lastTurn == Game_Calendar.TURN_ID, "skipped player turn");
        Set<Long> used = new HashSet<>();
        for (DivisionModel.Order o : state.orders) {
            check(!o.divisions.isEmpty() && BattlePlans.adjacent(o.from, o.to), "empty or invalid move");
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(state, id);
                check(used.add(id) && plan.units.contains(id) && d.moving && d.province == o.from,
                        "duplicate or unavailable unit " + id);
            }
        }
    }

    static DivisionModel.Order route(int from, int to, int count) {
        for (DivisionModel.Order o : state.orders) {
            if (o.from == from && o.to == to && o.planSource == plan.id
                    && o.divisions.size() == count) return o;
        }
        throw new AssertionError("expected " + from + " to " + to + " x " + count + ", " + plan.status);
    }

    static void opening(boolean split, int sideUnits) {
        issue();
        check(state.orders.size() == 2, "expected two axes " + plan.status);
        DivisionModel.Order attack = route(main, 20, 2);
        route(side, split ? 21 : 20, sideUnits);
        if (split) check(state.orders.get(0) == attack, "pin before main attack");
    }

    enum Block { MARCH, PAUSE, ORGANIZATION, EQUIPMENT }

    static void blocked(boolean mirror, int[] goals, Block reason) {
        setup(mirror, 2, 1, goals);
        Set<Long> paused = new HashSet<>();
        for (DivisionModel.Division d : state.divisions) {
            if (d.province != main) continue;
            switch (reason) {
                case MARCH: d.marchTarget = 20; break;
                case PAUSE: paused.add(d.id); break;
                case ORGANIZATION: d.stability = 0; break;
                case EQUIPMENT: d.gear = d.need() * .35; break;
            }
        }
        if (reason == Block.PAUSE) plan.pausedUnits = new HashSet<>(paused);
        issue();
        check(state.orders.size() == 1, "blocked axis used " + reason);
        route(side, 20, 1);
        for (DivisionModel.Division d : state.divisions) {
            if (d.province != main) continue;
            check(!d.moving && (reason != Block.MARCH || d.marchTarget == 20), "overrode march");
        }
        if (reason == Block.PAUSE) check(paused.equals(plan.pausedUnits), "cleared unit pause");
    }

    static void boundaries() {
        setup(false, 2, 1, 20);
        plan.enabled = false;
        issue();
        check(state.orders.isEmpty(), "disabled plan");

        setup(false, 2, 1, 20);
        WarDiplomacyRules.dmz = 20;
        issue();
        check(state.orders.isEmpty(), "unreachable goal");

        setup(false, 2, 1, 20);
        WarDiplomacyRules.dmz = 21;
        opening(false, 1);

        setup(false, 2, 1, 20);
        game.cells.get(20).neighbors = new int[] {main, side};
        game.cells.get(21).neighbors = new int[] {side};
        opening(false, 1); // Side enemy is not adjacent to the attack.

        setup(false, 2, 0, 20);
        opening(false, 2); // An empty non-goal cannot be pinned.

        setup(false, 0, 1, 20);
        plan.front.remove(Integer.valueOf(main));
        game.cells.get(main).neighbors = new int[0];
        game.cells.get(20).neighbors = new int[] {side, 21};
        add(side, 10, true);
        add(side, 10, true);
        issue();
        check(state.orders.size() == 1, "single axis split");
        route(side, 20, 1);

        setup(false, 2, 1, 20);
        game.cells.get(side).neighbors = new int[] {20, 21, 22};
        game.cells.put(22, new Province(2, side));
        add(22, 1, false);
        opening(wave, 1); // Preserve the original garrison against the extra threat.
    }

    static void rejected(boolean previousOrder) {
        setup(false, 2, 1, 20);
        for (int i = 0; i < 6; i++) add(20, 25, false);
        DivisionModel.Order manual = null;
        long id = plan.units.get(0);
        if (previousOrder) {
            manual = DivisionModel.order(state, Collections.singleton(id), 20,
                    new DivisionRuntime.World(1));
            check(manual != null && manual.planSource < 0, "manual fixture");
            Game_Calendar.TURN_ID++;
        }
        issue();
        check(state.orders.size() == (previousOrder ? 1 : 0), "pin without new main attack");
        if (previousOrder)
            check(state.orders.get(0) == manual && manual.to == 20 && manual.planSource < 0
                    && manual.divisions.equals(Collections.singletonList(id)), "manual order changed");
    }

    static void queuedFlank() {
        setup(false, 2, 1, 20);
        // Leave enough spare units to launch a second pin if the queue is ignored.
        long id = add(side, 10, true).id;
        add(side, 10, true);
        DivisionModel.Order manual = DivisionModel.order(state, Collections.singleton(id), 21,
                new DivisionRuntime.World(1));
        check(manual != null, "manual flank fixture");
        Game_Calendar.TURN_ID++;
        issue();
        check(state.orders.size() == 3 && state.orders.contains(manual)
                && manual.to == 21 && manual.planSource < 0
                && manual.divisions.equals(Collections.singletonList(id)), "duplicated or replaced pin");
        route(main, 20, 2);
        route(side, 20, 2);
    }

    public static void main(String[] args) {
        check(args.length == 1 && ("24".equals(args[0]) || "25".equals(args[0])), "version");
        wave = "25".equals(args[0]);
        for (boolean mirror : new boolean[] {false, true}) {
            for (int[] goals : new int[][] {{20}, {20, 21}}) {
                setup(mirror, 2, 1, goals);
                opening(wave, wave ? 2 : 1);
                for (Block reason : Block.values()) blocked(mirror, goals, reason);
            }
        }
        for (int stance = 0; stance <= 2; stance++) {
            for (int defense : new int[] {1, 23, 25}) {
                setup(false, 2, defense, 20);
                plan.stance = stance;
                boolean split = wave && (defense == 1 || stance == 2 || (stance == 0 && defense == 23));
                opening(split, split ? 2 : 1);
            }
        }
        boundaries();
        rejected(false);
        rejected(true);
        queuedFlank();
        System.out.println("s" + args[0] + " player opening cases=" + cases);
        WaveCampaign.run(20);
        WaveCampaign.run(20, 21);
        WaveCampaign.run(30);
        // Main/side divisions, main defender battalions, stance, capture turns (zero means held).
        WaveCampaign.defended(2, 2, 23, 2, 10, 0);
        WaveCampaign.defended(2, 2, 19, 0, 9, 0);
        WaveCampaign.defended(1, 2, 9, 0, 8, 0);
        // Three divisions can break through alone, but splitting costs one turn at 20.
        WaveCampaign.defended(3, 3, 9, 0, wave ? 7 : 6, 8);
        WaveCampaign.defended(4, 3, 9, 0, 6, 8);
    }
}
