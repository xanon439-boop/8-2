package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;

public final class RestProbe {
    private static DivisionModel.State state;
    private static DivisionModel.Division d;

    private static void reset() {
        Game game = CFG.game = new Game(100);
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        RecoveryProbe.connected = RecoveryProbe.supplied = true;
        Game_Calendar.TURN_ID = 10;
        state = DivisionRuntime.state(1);
        Arrays.fill(Equipment.ensure(1).equipmentStock, 0, 5, 10000);
        DivisionModel.Template t = new DivisionModel.Template();
        Arrays.fill(t.line, 0, 8, 0);
        d = DivisionTactics.full(t);
        d.id = state.next();
        d.province = 10;
        d.supplies = 100;
        d.stability = 0;
        state.divisions.add(d);
    }

    private static void near(String label, double actual, double expected) {
        if (!(Math.abs(actual - expected) < 1e-7))
            throw new AssertionError(label + " expected " + expected + " got " + actual);
    }

    private static void tick(String label, double gain, double spent) {
        DivisionRuntime.World w = new DivisionRuntime.World(1);
        double target = d.stability + gain, budget = d.rallyBudget - spent;
        for (int call = 0; call < 2; call++) {
            DivisionModel.replenish(state, w);
            near(label + " org call " + call, d.stability, target);
            near(label + " budget call " + call, d.rallyBudget, budget);
        }
        Game_Calendar.TURN_ID++;
    }

    private static double displayed() throws Exception {
        Class<?> snapshot = Class.forName(TemplateStatsUi.class.getName() + "$Snapshot");
        Constructor<?> ctor = snapshot.getDeclaredConstructor(DivisionModel.Template.class);
        ctor.setAccessible(true);
        Field values = snapshot.getDeclaredField("values");
        values.setAccessible(true);
        return ((double[]) values.get(ctor.newInstance(d.template)))[8];
    }

    public static void main(String[] args) throws Exception {
        double rate = "28".equals(args[0]) ? 4.5 : 5;
        reset();
        near("raw infantry", d.template.recovery(), 18);
        near("template panel", displayed(), rate);
        near("half rate", Recovery399s25.normal(9), rate / 2);
        near("limit", Recovery399s25.normal(36), 6);
        tick("three days", rate, 0);
        tick("six days", rate, 0);
        d.lastCombat = Game_Calendar.TURN_ID;
        tick("combat", 0, 0);
        tick("combat+1", 0, 0);
        tick("combat+2", rate, 0);
        d.lastAdvanceTurn = Game_Calendar.TURN_ID;
        tick("advance", 0, 0);
        tick("advance+1", 0, 0);
        tick("advance+2", rate, 0);
        d.moving = true;
        tick("moving", 0, 0);
        d.moving = false;
        RecoveryProbe.supplied = false;
        tick("no station", 0, 0);
        RecoveryProbe.supplied = true;
        d.stability = d.cap() - .25;
        tick("unit cap", .25, 0);

        reset();
        d.retreatTurn = Game_Calendar.TURN_ID;
        d.rallyBudget = 50;
        tick("arrival", 0, 0);
        tick("arrival+1", 0, 0);
        tick("arrival+2", rate, rate);
        RecoveryProbe.connected = false;
        tick("isolated", rate * .60, rate * .60);
        RecoveryProbe.supplied = false;
        d.supplies = 0;
        tick("empty", 0, 0);
        d.supplies = 100;
        tick("carried", rate * .35, rate * .35);

        reset();
        d.retreatTurn = 8;
        d.rallyBudget = 50;
        d.withdrawFrom397l = d.province;
        d.withdrawTo397l = 13;
        tick("pending", 0, 0);
        d.withdrawFrom397l++;
        d.stability = 49;
        tick("rally cap", 1, 1);
        tick("no fallback", 0, 0);
        d.stability = 0;
        d.rallyBudget = .1;
        tick("last budget", .1, .1);
        tick("exhausted", rate, 0);
        System.out.println("s" + args[0] + " infantry, panel and rally per turn = " + rate
                + ", cap, cooldown, supply and repeat checks passed");
    }
}
