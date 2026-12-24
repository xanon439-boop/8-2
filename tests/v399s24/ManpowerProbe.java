package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.*;

@SuppressWarnings("unchecked")
public final class ManpowerProbe {
    private static Game reset(int n) {
        Game game = CFG.game = new Game(n);
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        Arrays.fill(SupplyNetwork.published.replacementDistances, (byte)3);
        Game_Calendar.TURN_ID++;
        return game;
    }

    private static State army(int civ, int units) {
        State state = DivisionRuntime.state(civ);
        Arrays.fill(Equipment.ensure(civ).equipmentStock, 0, 5, 500000);
        Template t = new Template();
        t.id = state.next();
        t.name = "Infantry";
        Arrays.fill(t.line, 0, 8, 0);
        t.validate();
        for (int i = 0; i < units; i++) {
            Division d = new Division();
            d.id = state.next();
            d.province = CFG.game.getCiv(civ).first + 10;
            d.template = t.copy();
            d.men = 4000;
            d.supplies = 100;
            d.equipment = Equipment.recipe(t, d.men);
            Equipment.commit(d);
            d.stability = d.cap();
            state.divisions.add(d);
        }
        return state;
    }

    private static void replenish(int civ, State state) {
        MaintenanceSteps.replenish(state, new DivisionRuntime.World(civ));
        assert (state.upkeepStage & 2) != 0;
    }

    private static void stress(int n, int units, boolean scarce) {
        Game game = reset(n);
        State state = army(1, units);
        Civilization c = game.getCiv(1);
        Save_Civ_GameData data = c.civGameData;
        data.mpEventAdjustment = 111;
        int before = ManpowerSupport.available(c);
        assert before == n * 100000 - units * 4000 + 111;
        if (scarce) {
            ManpowerSupport.change(c, before - 31234);
            before = ManpowerSupport.available(c);
            assert before == 31234;
        }
        long committed = data.mpCommitted;
        game.visits = game.populations = 0;
        replenish(1, state);
        int visits = game.visits, reads = game.populations;
        int after = ManpowerSupport.available(c);
        int received = 0;
        for (Object value : state.divisions) {
            Division d = (Division) value;
            assert d.refillTurn == Game_Calendar.TURN_ID;
            received += d.men - 4000;
            System.out.println("unit " + d.id + " " + d.men + " " + d.gear + " " + Arrays.toString(d.equipment));
        }
        assert state.divisions.size() == units && received == (scarce ? 31234 : 250 * units) : received;
        assert before - after == received && data.mpCommitted == committed + received;
        assert data.mpEventAdjustment == 0 && data.mpEventSpent == 111 && data.iManPower == after;
        System.out.println("stock " + Arrays.toString(data.industry.equipmentStock));
        System.out.println("result " + n + " " + units + " " + before + " " + after + " " + data.mpCommitted);
        System.out.println("work " + n + " " + units + " " + visits + " " + reads);
    }

    private static void check(Civilization c, int expected) {
        int value = ManpowerSupport.available(c);
        assert value == expected && c.civGameData.iManPower == expected : value + " vs " + expected;
        ManpowerSupport.Cache entry = ManpowerSupport.CACHE.get(c.civGameData);
        assert entry.observedTurn == Game_Calendar.TURN_ID && entry.provinces == c.count;
    }

    // Run probes from inside the exported replenish loop, between real supply and manpower reads.
    private static void boundaries() {
        final Game game = reset(100);
        final Civilization c = game.getCiv(1), other = game.getCiv(2);
        final State first = army(1, 2), second = army(2, 1);
        final Province_Population pop = game.cells[0].people;
        SupplyRules.callback = new Runnable() {
            public void run() {
                int free = 10000000 - 8000;
                check(c, free);
                ManpowerSupport.change(c, 456);
                check(c, free - 456);
                ManpowerSupport.change(c, -456);
                check(c, free);
                c.civGameData.mpEventAdjustment = 42;
                c.civGameData.industry.focusManpowerReserve = 17;
                free += 59;
                check(c, free);
                c.count--;
                check(c, free - 100000);
                c.count++;
                check(c, free);
                pop.value += 1000;
                Game_Calendar.TURN_ID++;
                free += 100;
                check(c, free);
                check(other, 20000000 - 4000);
                game.cells[other.first].people.value += 1000;
                check(other, 20000000 - 4000 + 100);
                check(c, free);

                // Removing the native cache must also re-observe deployed personnel.
                ManpowerSupport.CACHE.remove(c.civGameData);
                c.civGameData.mpCommitted = 1;
                pop.value += 1000;
                free += 100;
                check(c, free);
                assert c.civGameData.mpCommitted == 8000;
                ManpowerSupport.CACHE.get(c.civGameData).core = 0;
                pop.value += 1000;
                free += 100;
                check(c, free);

                // Keep the country and save objects identical while changing just the map.
                Game replacement = new Game(100);
                replacement.civs[1] = c;
                CFG.game = replacement;
                assert ManpowerSupport.mobilized0(c) == 10000017;
                CFG.game = game;
                check(c, free);
                Save_Civ_GameData old = c.civGameData;
                c.civGameData = new Civilization(1, 0, 100).civGameData;
                pop.value += 1000;
                assert ManpowerSupport.mobilized0(c) == 10000400;
                c.civGameData = old;
                free += 100;
                check(c, free);

                replenish(2, second);
                pop.value += 1000;
                check(c, free + 100);
                check(other, 20000000 - 4000 + 100 - 250);
            }
        };
        replenish(1, first);
        assert SupplyRules.callback == null;
        pop.value += 1000;
        check(c, 10000000 - 8000 + 59 + 600 - 500);
        game.cells[0].core.id = 2;
        game.cells[1].original = 2;
        game.cells[2].people.value = -1;
        game.cells[3].owner = 2;
        game.cells[4].people = null;
        game.cells[5].core = null;
        check(c, 9400000 - 8000 + 59 - 500);
    }

    private static void largePopulation() {
        final Game game = reset(100);
        final Civilization c = game.getCiv(1);
        for (int i = 0; i < c.count; i++) game.cells[i].people.value = 30000000;
        State state = army(1, 1);
        SupplyRules.callback = new Runnable() {
            public void run() {
                check(c, 300000000 - 4000);
                c.civGameData.mpMobilizedRate = 0.05;
                check(c, 150000000 - 4000);
                c.civGameData.iConscriptionLaw = 5;
                assert ManpowerSupport.total(c) == 600000000;
                Game_Calendar.TURN_ID++;
                check(c, 153000000 - 4000);
                assert ManpowerSupport.CACHE.get(c.civGameData).core == 3000000000L;
            }
        };
        replenish(1, state);
        check(c, 153000000 - 4250);
    }

    private static void exceptionalExit() {
        final Game game = reset(100);
        final Civilization c = game.getCiv(1);
        State state = army(1, 1);
        final RuntimeException stop = new IllegalStateException("interrupted upkeep");
        SupplyRules.callback = new Runnable() {
            public void run() {
                check(c, 9996000);
                throw stop;
            }
        };
        try {
            replenish(1, state);
            throw new AssertionError("exception swallowed");
        } catch (RuntimeException failure) {
            assert failure == stop && (state.upkeepStage & 2) == 0;
        }
        game.cells[0].people.value += 1000;
        check(c, 9996100);
    }

    public static void main(String[] args) {
        Game_Calendar.TURN_ID = 65;
        stress(100, 300, false);
        stress(500, 400, true);
        stress(1000, 600, false);
        boundaries();
        largePopulation();
        exceptionalExit();
    }
}
