package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.HashMap;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.*;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.files.FileHandle;

@SuppressWarnings("unchecked")
public final class RefitProbe {
    private static State state;

    private static void reset(boolean war) {
        Game game = CFG.game = new Game();
        game.war = war;
        game.cells.put(10, new Province(1, 11));
        game.cells.put(11, new Province(1, 10, 12));
        game.cells.put(12, new Province(1, 11, 13));
        game.cells.put(13, new Province(2, 12));
        SupplyRules.connected = true;
        SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        SupplyNetwork.published.replacementDistances[10] = 3;
        Game_Calendar.TURN_ID = 65;
        DivisionRuntime.game = IndustryRules.indexedGame = game;
        state = DivisionRuntime.state(1);
        state.templates.clear();
        IndustryRules.Country country = Equipment.ensure(1);
        country.scenarioRoster399s4 = true;
        Arrays.fill(country.equipmentStock, 0, 5, 50000);
        DivisionAi.prepare(1);
        assert state.templates.size() == 3 : state.templates;
        state.sequence = 100;
    }

    private static Template make(String name, int inf, int arty) {
        Template t = new Template();
        t.id = state.next();
        t.name = name;
        Arrays.fill(t.line, 0, inf, 0);
        Arrays.fill(t.line, inf, inf + arty, 2);
        t.validate();
        return t;
    }

    private static Division add(Template t) {
        Division d = new Division();
        d.id = state.next();
        d.province = 10;
        d.template = t.copy();
        d.men = d.maximum();
        d.supplies = 100;
        d.equipment = Equipment.recipe(t, d.men);
        Equipment.commit(d);
        d.stability = d.cap();
        state.divisions.add(d);
        ManpowerSupport.change(CFG.game.getCiv(1), d.men);
        return d;
    }

    private static Template get(int index) { return (Template) state.templates.get(index); }
    private static Division unit(int index) { return (Division) state.divisions.get(index); }

    private static int count(Template t, int type) {
        int n = 0;
        for (int value : t.line) if (value == type) n++;
        return n;
    }

    private static boolean upgraded(Template t, boolean armor) {
        if (CombatWidth.template(t) != 30) return false;
        if (armor) return count(t, 4) == 8 && count(t, 3) == 7;
        return count(t, 0) == 12 && count(t, 2) == 2;
    }

    // Five equipment pools plus free manpower. Add fielded quantities for a closed ledger.
    private static double[] totals() {
        double[] sum = Arrays.copyOf(Equipment.ensure(1).equipmentStock, 6);
        sum[5] = ManpowerSupport.available(CFG.game.getCiv(1));
        for (double n : sum) assert n >= 0;
        for (int i = 0; i < state.divisions.size(); i++) {
            Division d = unit(i);
            assert d.men > 0 && d.men <= d.maximum();
            for (int j = 0; j < 5; j++) {
                assert d.equipment[j] >= 0;
                sum[j] += d.equipment[j];
            }
            sum[5] += d.men;
        }
        return sum;
    }

    private static void conserved(double[] start) {
        double[] end = totals();
        for (int i = 0; i < end.length; i++) {
            assert Math.abs(end[i] - start[i]) < 1e-6 : Arrays.toString(start) + " vs " + Arrays.toString(end);
        }
    }

    private static void campaign(int version, boolean war) {
        reset(war);
        for (int i = 0; i < 2; i++) {
            add(make("Starter", 8, 0));
            add(make("Mixed", 9, 1));
            add(make("[AI Wide] Infantry 99", 15, 0));
            add(get(0));  // Scenario artillery infantry
            add(get(2));  // Scenario armor
            add(get(0));
        }
        double[] start = totals();
        boolean[] changed = new boolean[12];
        int changes = 0;
        for (int turn = 1; turn <= 32; turn++, Game_Calendar.TURN_ID++) {
            Template[] before = new Template[12];
            for (int i = 0; i < 12; i++) before[i] = unit(i).template;
            int result = Ai318.refit0(1);
            assert state.divisions.size() == 12 && state.templates.size() <= 6;
            int actual = 0;
            for (int i = 0; i < 12; i++) {
                Template t = unit(i).template;
                if (t == before[i]) continue;
                assert !changed[i] : "repeat refit " + i;
                changed[i] = true;
                actual++;
                if (version == 23) {
                    assert upgraded(t, i % 6 == 4) : i + " " + t.name;
                    assert !state.templates.contains(t) : "shared mutable template";
                } else {
                    assert (i % 6 == 0 || i % 6 == 2) && t.name.equals(get(0).name);
                }
            }
            assert actual == result && actual <= 1 : "count or limit at " + turn;
            changes += actual;
            conserved(start);
        }
        assert changes == (version == 22 ? 4 : 12) : changes;
        int wide = 0;
        for (int i = 0; i < 12; i++) if (upgraded(unit(i).template, i % 6 == 4)) wide++;
        assert wide == (version == 22 ? 0 : 12);
        System.out.printf("s%d war=%s turns=32 divisions=12 refits=%d upgraded=%d%n",
                          version, war, changes, wide);
    }

    private static void recruit(int version) {
        reset(false);
        for (int i = 0; i < 12; i++) add(get(i < 2 ? 2 : 0));
        Template foot = make("Plain", 20, 0);
        state.templates.add(foot);
        double[] start = totals();
        Template winner = DivisionAi.template(1, 10);
        assert version == 22 ? winner == foot : upgraded(winner, false);
        System.out.println("s" + version + " recruit=" + winner.name);
        if (version == 23) {
            assert Math.abs(AiRefit399s23.recruit(1, winner, 100) - 145) < 1e-6;
            assert AiRefit399s23.recruit(1, foot, 100) == 125;
            assert AiRefit399s23.recruit(1, winner, 0) == 0;
            CFG.game.player = true;
            assert AiRefit399s23.recruit(1, winner, 100) == 100;
            assert DivisionAi.template(1, 10) == null;
            CFG.game.player = false;
        }
        conserved(start);
        Arrays.fill(Equipment.ensure(1).equipmentStock, 0, 5, 0);
        Game_Calendar.TURN_ID++;
        assert DivisionAi.template(1, 10) == null;
    }

    private static void exclusions() {
        reset(true);
        Template starter = make("Starter", 8, 0);
        assert Ai318.nearEnemy(1, 12) && !Ai318.nearEnemy(1, 10);
        add(starter).province = 12;
        add(starter).moving = true;
        add(starter).retreatPort = 1;
        add(starter).retreatTurn = Game_Calendar.TURN_ID;
        add(starter).ferryCoast = 1;
        add(starter).retreatLanding = 1L;
        add(starter).retreatPacket180 = 1L;
        add(starter).marchTarget = 11;
        add(starter).rail398t = new int[] {10, 11};
        add(starter).exercising = true;
        add(starter).lastCombat = Game_Calendar.TURN_ID - 1;
        add(starter).volunteerFrom340 = 2;
        add(starter).volunteerTransit343 = 2;
        add(starter).volunteerSelf343 = true;
        Division retreat = add(starter);
        retreat.withdrawFrom397l = 10;
        retreat.withdrawTo397l = 11;
        Template special = make("Special", 8, 0);
        TemplateSpecialties.setLine(special, 0, 5);
        special.validate();
        assert SpecialForces.specialists(special) > 0;
        add(special);
        Order order = new Order();
        order.divisions.add(add(starter).id);
        state.orders.add(order);
        BattlePlans.Plan plan = new BattlePlans.Plan();
        plan.enabled = true;
        plan.units.add(add(starter).id);
        state.battlePlans.add(plan);
        state.garrisonTemplate348 = add(make("Guard", 8, 0)).template.id;
        FormationRefit.setOrders(state, new HashMap<>());
        long pending = add(make("Pending", 8, 0)).template.id;
        FormationRefit.Batch batch = new FormationRefit.Batch(get(0), 1);
        FormationRefit.orders(state).put(pending, batch);

        // A rear unit after all exclusions must still use the wartime slot.
        Division rear = add(starter);
        double[] start = totals();
        assert Ai318.refit0(1) == 1 && upgraded(rear.template, false);
        assert Ai318.refit0(1) == 0;
        assert state.orders.contains(order) && order.divisions.size() == 1;
        assert state.battlePlans.contains(plan) && plan.units.size() == 1;
        assert FormationRefit.current(state, pending) == batch;
        conserved(start);
    }

    private static void singleTarget(boolean war, int count, int available, double guns) {
        reset(war);
        Template starter = make("Starter", 8, 0);
        for (int i = 0; i < count; i++) add(starter);
        // Isolate one feasible target. No cheaper fallback when testing reservations.
        IndustryRules.Country country = Equipment.ensure(1);
        country.scenarioRoster399s4 = false;
        state.templates.clear();
        state.templates.add(make("Target", 12, 2));
        country.equipmentStock[1] = guns;
        CFG.game.getCiv(1).civGameData.mpCommitted = 2000000 - available;
    }

    private static void batch(boolean war, int available, double guns, int expected) {
        singleTarget(war, 100, available, guns);
        double[] start = totals();
        int result = Ai318.refit0(1);
        assert result == expected : "batch " + available + "/" + guns + " got " + result;
        for (int i = 0; i < 100; i++) assert upgraded(unit(i).template, false) == (i < expected);
        conserved(start);
    }

    // Count the whole deployed force, including moving units that cannot refit this turn.
    private static void checkBudget(DivisionRuntime.World world) {
        int men = 0;
        double[] missing = new double[5];
        for (int i = 0; i < state.divisions.size(); i++) {
            Division d = unit(i);
            men += d.maximum() - d.men;
            double[] full = Equipment.recipe(d.template, d.maximum());
            for (int j = 0; j < 5; j++) missing[j] += Math.max(0, full[j] - d.equipment[j]);
        }
        assert 2L * men <= world.manpower() : "short " + men + " available " + world.manpower();
        for (int j = 0; j < 5; j++) {
            assert 1.25 * missing[j] <= Equipment.stock(1, j) + 1e-6
                    : "item " + j + " short " + missing[j] + " stock " + Equipment.stock(1, j);
        }
    }

    private static void recurring(boolean mobile, boolean scarceMen) {
        // Either 12,000 spare men or 95 artillery pieces can fund one full expansion.
        // Current-strength debits alone would authorize a second, unaffordable refit.
        singleTarget(true, 10, scarceMen ? 12000 : 500000, scarceMen ? 50000 : 95);
        DivisionRuntime.World world = new DivisionRuntime.World(1);
        double[] start = totals();
        int changes = 0;
        for (int turn = 1; turn <= 5; turn++, Game_Calendar.TURN_ID++) {
            if (turn > 1 && !mobile) Equipment.replenish(unit(0), world);
            changes += Ai318.refit(1);
            if (mobile) unit(0).moving = true;
            conserved(start);
            checkBudget(world);
            assert changes == 1 && upgraded(unit(0).template, false) : "turn " + turn;
            for (int i = 1; i < 10; i++) assert !upgraded(unit(i).template, false);
        }
        int received = unit(0).men - 8000;
        assert mobile ? received == 0 : received > 0 && received < 5000;
        if (scarceMen) {
            ManpowerSupport.change(CFG.game.getCiv(1), -10000);
            start[5] += 10000;
        } else {
            Equipment.add(1, 1, 60);
            start[1] += 60;
        }
        assert Ai318.refit(1) == 1 && upgraded(unit(1).template, false);
        conserved(start);
        checkBudget(world);
        System.out.printf("s23 scarce=%s moving=%s turns=5 refits=%d reinforced=%d afterDelivery=1%n",
                          scarceMen ? "men" : "guns", mobile, changes, received);
    }

    private static void reinforce() {
        // No new resources arrive. Replacements reduce both the reserve and unmet demand.
        singleTarget(true, 2, 17000, 50000);
        DivisionRuntime.World world = new DivisionRuntime.World(1);
        double[] start = totals();
        assert Ai318.refit(1) == 1 && upgraded(unit(0).template, false);
        for (int tick = 1; tick <= 16; tick++) {
            Game_Calendar.TURN_ID++;
            Equipment.replenish(unit(0), world);
            int missing = unit(0).maximum() - unit(0).men;
            boolean ready = world.manpower() >= 2L * (missing + 5000);
            int changed = Ai318.refit(1);
            assert changed == (ready ? 1 : 0) : "reinforcement tick " + tick;
            conserved(start);
            checkBudget(world);
            if (ready) {
                assert tick > 1 && upgraded(unit(1).template, false);
                System.out.println("s23 refits resumed after reinforcement ticks=" + tick);
                return;
            }
        }
        throw new AssertionError("reinforcement did not free the reservation");
    }

    private static void partial() {
        // The candidate's own vacancies are replaced by its new full-strength requirement.
        singleTarget(true, 0, 500000, 50000);
        Division d = add(make("Understrength", 8, 1));
        d.men = 4000;
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        Template target = get(0);
        double[] full = Equipment.recipe(target, target.manpower());
        double guns = 1.25 * (full[1] - d.equipment[1]);
        int available = 2 * (target.manpower() - d.men);
        CFG.game.getCiv(1).civGameData.mpCommitted = 2000000 - available;
        Equipment.ensure(1).equipmentStock[1] = guns;
        double[] start = totals();
        assert Ai318.refit(1) == 1 && upgraded(d.template, false) : "double-counted candidate";
        conserved(start);
        checkBudget(new DivisionRuntime.World(1));
    }

    private static void cavalry() {
        singleTarget(true, 0, 500000, 50000);
        for (int riders : new int[] {1, 4, 8}) {
            Template t = make("Mounted", 8, 0);
            Arrays.fill(t.line, 0, riders, 1);
            t.validate();
            add(t);
        }
        double[] start = totals();
        assert Ai318.refit(1) == 0;
        assert count(unit(0).template, 1) == 1 && count(unit(1).template, 1) == 4
                && count(unit(2).template, 1) == 8;
        conserved(start);
    }

    private static void controls() {
        reset(false);
        Division d = add(make("Starter", 8, 0));
        Template old = d.template;
        double[] start = totals();
        CFG.game.player = true;
        assert Ai318.refit0(1) == 0 && state.templates.size() == 3;
        CFG.game.player = false;
        SupplyRules.connected = false;
        assert Ai318.refit0(1) == 0 && d.template == old;
        SupplyRules.connected = true;
        conserved(start);
        assert Ai318.refit0(1) == 1 && upgraded(d.template, false);
        conserved(start);
    }

    public static void main(String[] args) {
        int version = Integer.parseInt(args[0]);
        ScenarioOpeningFiles.economy = new JsonReader().parse(new FileHandle(args[1]));
        campaign(version, false);
        campaign(version, true);
        recruit(version);
        if (version == 23) {
            for (boolean mobile : new boolean[] {false, true}) {
                recurring(mobile, true);
                recurring(mobile, false);
            }
            reinforce();
            partial();
            cavalry();
            controls();
            exclusions();
            batch(false, 500000, 50000, 4);
            batch(true, 500000, 50000, 1);
            batch(false, 0, 50000, 0);
            batch(false, 12000, 50000, 1);
            batch(false, 500000, 0, 0);
            batch(false, 500000, 100, 1);
        }
    }
}
