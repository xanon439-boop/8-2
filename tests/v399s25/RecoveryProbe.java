package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.Locale;

/** The s24 manpower host supplies map responses. World, upkeep calculations, equipment,
 * manpower, campaign modifiers, recovery and the once-per-turn checks come from the DEX. */
public final class RecoveryProbe {
    static boolean connected, supplied;
    private static boolean old;
    private static DivisionModel.State state;
    private static DivisionModel.Division d;
    private static double[] stock;

    private static void reset(boolean legacy) {
        Game game = CFG.game = new Game(100);
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        connected = supplied = true;
        Game_Calendar.TURN_ID = 0;
        state = DivisionRuntime.state(1);
        stock = Equipment.ensure(1).equipmentStock;
        Arrays.fill(stock, 0, 5, 10000);
        d = new DivisionModel.Division();
        d.id = state.next();
        d.province = 10;
        d.template = new DivisionModel.Template();
        if (legacy) d.template.legacyMen = 1000;
        else Arrays.fill(d.template.line, 0, 8, 0);
        d.men = d.maximum();
        d.supplies = 100;
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.stability = 0;
        state.divisions.add(d);
    }

    private static void near(double actual, double expected, String label) {
        if (!(Math.abs(actual - expected) < 1e-7))
            throw new AssertionError(label + " expected " + expected + " got " + actual);
    }

    private static void tick(String label, double gain, double spent) {
        double before = d.stability, budget = d.rallyBudget;
        DivisionRuntime.World w = new DivisionRuntime.World(1);
        DivisionModel.replenish(state, w);
        near(d.stability, before + gain, label);
        near(d.rallyBudget, budget - spent, label + " budget");
        int men = d.men;
        double[] gear = d.equipment.clone(), reserve = stock.clone();
        double trench = d.entrenchment;
        DivisionModel.replenish(state, w);
        assert d.men == men && Arrays.equals(gear, d.equipment) && Arrays.equals(reserve, stock) : label;
        near(d.stability, before + gain, label + " repeated");
        near(d.rallyBudget, budget - spent, label + " repeated budget");
        near(d.entrenchment, trench, label + " repeated entrenchment");
        System.out.printf(Locale.ROOT, "s%d %-19s t%d org=%.3f budget=%.3f men=%d gear=%.2f trench=%.2f%n",
                old ? 24 : 25, label, Game_Calendar.TURN_ID, d.stability, d.rallyBudget,
                men, d.gear, trench);
        Game_Calendar.TURN_ID++;
    }

    private static void ordinary() {
        reset(false);
        double rate = old ? 9 : 4.5;
        tick("opening", rate, 0);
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
        supplied = false;
        tick("no station", 0, 0);
        supplied = true;
        d.withdrawFrom397l = d.province;
        d.withdrawTo397l = 13;
        tick("pending", old ? rate : 0, 0);
        d.withdrawFrom397l++;
        tick("stale withdrawal", rate, 0);
        d.stability = d.cap() - .25;
        tick("unit cap", .25, 0);
        reset(true);
        tick("legacy", old ? 25 : 6, 0);
    }

    private static void routed() {
        reset(false);
        Game_Calendar.TURN_ID = 10;
        d.retreatTurn = 8;
        d.rallyBudget = 50;
    }

    private static void rally() {
        double rate = old ? 25 : 4.5;
        String[] events = {"rally combat+1", "rally advance+1", "rally pending"};
        for (int event = 0; event < events.length; event++) {
            routed();
            if (event == 0) d.lastCombat = 9;
            if (event == 1) d.lastAdvanceTurn = 9;
            if (event == 2) {
                d.withdrawFrom397l = d.province;
                d.withdrawTo397l = 13;
            }
            tick(events[event], old ? rate : 0, old ? rate : 0);
        }
        routed();
        d.rallyBudget = 0;
        d.retreatTurn = 10;
        tick("zero budget arrival", old ? 9 : 0, 0);
        tick("zero budget +1", old ? 9 : 0, 0);
        tick("zero budget +2", old ? 9 : 4.5, 0);
        routed();
        connected = false;
        tick("isolated", rate * .60, rate * .60);
        routed();
        supplied = false;
        d.supplies = 0;
        tick("no supplies", 0, 0);
        d.supplies = 100;
        tick("carried only", rate * .35, rate * .35);
        routed();
        d.rallyBudget = .1;
        tick("last budget", .1, .1);
        tick("exhausted", old ? 9 : 4.5, 0);
        routed();
        d.stability = 49;
        tick("rally cap", 1, 1);
        tick("no fallback", old ? 9 : 0, 0);
        Game_Calendar.TURN_ID = 15;
        tick("expired", old ? 9 : 4.5, 0);
    }

    private static void replacements() {
        reset(false);
        d.men = 4000;
        d.equipment = Equipment.recipe(d.template, d.men);
        d.equipment[0] -= 150;
        Equipment.commit(d);
        d.retreatTurn = 0;
        d.rallyBudget = 50;
        int free = ManpowerSupport.available(CFG.game.getCiv(1));
        double reserve = stock[0];
        tick("arrival", old ? 9 : 0, 0);
        near(d.entrenchment, 2.5, "arrival trench");
        near(d.gear, 350, "arrival kit");
        tick("arrival+1", old ? 25 : 0, old ? 25 : 0);
        near(d.entrenchment, 5, "second trench");
        assert d.men == 4500;
        near(d.gear, 450, "second kit");
        near(free - ManpowerSupport.available(CFG.game.getCiv(1)), d.men - 4000, "men");
        near(reserve - stock[0], d.equipment[0] - 250, "kit");
        tick("arrival+2", old ? 16 : 4.5, old ? 16 : 4.5);
    }

    public static void main(String[] args) {
        old = "24".equals(args[0]);
        ordinary();
        rally();
        replacements();
    }
}
