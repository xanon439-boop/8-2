package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/** Exercise the actual AI, order and continuation hooks, using only the s20 map host. */
public final class OffensiveProbe {
    private static boolean newer;
    private static DivisionModel.State state;
    private static double[] stock;
    private static int cases;

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static DivisionModel.Division unit(int province, int... special) {
        Province p = CFG.game.getProvince(province);
        DivisionModel.State army = DivisionRuntime.state(p.stationed);
        DivisionModel.Division d = new DivisionModel.Division();
        d.id = army.next();
        d.province = province;
        d.template = new DivisionModel.Template();
        Arrays.fill(d.template.line, 0, 10, 0);
        System.arraycopy(special, 0, d.template.line, 0, special.length);
        d.men = d.maximum();
        d.gear = 100000;
        d.supplies = 100;
        d.stability = d.cap();
        army.divisions.add(d);
        p.men += d.men;
        return d;
    }

    private static void map(Game game, int depth, int defenders) {
        CFG.game = game;
        DivisionRuntime.game = game;
        IndustryRules.indexedGame = game;
        state = DivisionRuntime.state(1);
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        SupplyRules.cap = 100000L;
        FuelLogistics.limit = 100000;
        WarDiplomacyRules.dmz = ArmyTransit.fail = ArmyTransit.attempts = 0;
        stock = Equipment.ensure(1).equipmentStock;
        Arrays.fill(stock, 0, Equipment.SUPPLY, 100000);
        new Province(10, 1, 20, 11, 40);
        new Province(11, 1, 20, 10, 40);
        new Province(40, 1, 10, 11);
        new Province(20, 2, 10, 11, 21);
        new Province(21, 2, 20);
        for (int i = 0; i < depth; i++) {
            unit(10);
            unit(11);
        }
        for (int i = 0; i < defenders; i++) unit(20);
    }

    private static void map(int depth, int defenders) {
        map(new Game(), depth, defenders);
    }

    private static void equip(DivisionModel.Division d, int category, double fraction) {
        d.equipment = Equipment.recipe(d.template, d.men);
        check(d.equipment[category] > 0, "missing test category");
        d.equipment[category] *= fraction;
        Equipment.commit(d);
    }

    private static DivisionModel.Order order(DivisionModel.Division d, int to) {
        return DivisionModel.order(state, Collections.singleton(d.id), to, new DivisionRuntime.World(1));
    }

    private static Set<Long> run(String name, int routes, int units) {
        return run(name, routes, units, 20, state.divisions);
    }

    private static Set<Long> run(String name, int routes, int units, int target,
                                 List<DivisionModel.Division> army) {
        List<DivisionModel.Order> prior = new ArrayList<>(state.orders);
        List<DivisionModel.Division> roster = new ArrayList<>(state.divisions);
        double[] balance = stock.clone();
        double before = AiSupplyBudget399s13.projectedRatio(target, 0);
        Set<Long> protectedIds = AiFront399s19.prepareAttack(1, army);
        check(roster.equals(state.divisions), name + " changed army");
        check(Arrays.equals(balance, stock), name + " spent warehouse stock");
        check(state.orders.size() == prior.size() + routes, name + " orders " + state.orders.size());
        check(state.orders.subList(0, prior.size()).equals(prior), name + " old order replaced");
        Set<Integer> origins = new TreeSet<>();
        Set<Long> ids = new TreeSet<>();
        for (int i = prior.size(); i < state.orders.size(); i++) {
            DivisionModel.Order o = state.orders.get(i);
            check(o.to == target && !o.divisions.isEmpty() && origins.add(o.from), name + " bad route");
            for (Long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(state, id);
                check(d.moving && d.province == o.from && ids.add(id), name + " duplicate " + id);
                check(protectedIds.contains(id), name + " unprotected " + id);
                double[] need = Equipment.mainRecipe(d.template, d.men);
                for (int k = 0; k < Equipment.SUPPLY; k++)
                    check(d.equipment[k] + 1e-7 >= (newer ? .80 : .85) * need[k],
                            name + " category " + k + " not ready");
            }
        }
        check(ids.size() == units, name + " units " + ids);
        double after = AiSupplyBudget399s13.projectedRatio(target, 0);
        int delta = AiSupplyConfig399s13.assaultEnabled
                ? units * AiSupplyConfig399s13.defaultDivisionTroops : 0;
        check(Math.abs(after - before - delta / (double) SupplyRules.cap) < 1e-8, name + " supply");
        check(PlanOrders.issuing398u() == null, name + " plan leaked");
        System.out.println(name + " target=" + target + " from=" + origins + " units=" + ids);
        cases++;
        return ids;
    }

    private static void thresholds() {
        for (int reserve : new int[] {0, 10000}) {
            for (double ratio : new double[] {.6999, .70, .7001, .7999, .80, .8001, .85, 1.0}) {
                String name = "issued=" + ratio + " stock=" + reserve;
                boolean open = newer ? ratio >= .80 : reserve > 0 && ratio >= .85;
                map(1, 1);
                stock[0] = reserve;
                for (DivisionModel.Division d : state.divisions) {
                    equip(d, 0, ratio);
                    check(ArmyStock399s20.ready(d) == (ratio >= (newer ? .80 : .85)), name);
                }
                run(name, open ? 2 : 0, open ? 2 : 0);

                // Submit a real order for a half-strength division. Check it again after
                // cancellation, and independently test the hook called by combat hold.
                map(0, 1);
                DivisionModel.Division d = unit(10);
                d.men /= 2;
                CFG.game.getProvince(10).men = d.men;
                DivisionModel.Order active = order(d, 20);
                stock[0] = reserve;
                equip(d, 0, ratio);
                boolean keep = ArmyStock399s20.continueAttack(new DivisionCombat.Job(1, active), state);
                check(keep == (ratio >= .70 && (newer || reserve > 0)), name + " hold");
                DivisionModel.cancelOrder(state, active.id, new DivisionRuntime.World(1));
                boolean issued;
                try {
                    order(d, 20);
                    issued = true;
                } catch (IllegalArgumentException rejected) {
                    issued = false;
                }
                check(issued == open && d.moving == issued && state.orders.size() == (issued ? 1 : 0),
                        name + " reissue");
                check(stock[0] == reserve, name + " stock spent");
                System.out.println(name + " continued=" + keep + " reissued=" + issued);
                cases++;
            }
        }

        for (int category = 0; category < 4; category++) {
            map(0, 1);
            DivisionModel.Division d = unit(10, 2, 3, 4);
            equip(d, category, .7999);
            check(!ArmyStock399s20.ready(d), "one required category below threshold");
            run("mixed equipment short " + category, 0, 0);
            equip(d, category, .80);
            check(ArmyStock399s20.ready(d) == newer, "one category at threshold");
            stock[category] = 0;
            run("mixed equipment ready " + category, newer ? 1 : 0, newer ? 1 : 0);

            map(0, 1);
            d = unit(10, 2, 3, 4);
            DivisionModel.Division peer = unit(10);
            DivisionModel.Order active = DivisionModel.order(state, Arrays.asList(peer.id, d.id),
                    20, new DivisionRuntime.World(1));
            DivisionCombat.Job job = new DivisionCombat.Job(1, active);
            equip(d, category, .6999);
            check(!ArmyStock399s20.continueAttack(job, state), "one item below 70%");
            equip(d, category, .70);
            check(ArmyStock399s20.continueAttack(job, state), "one item at 70%");
            cases++;
        }

        map(0, 1);
        DivisionModel.Division d = unit(10);
        d.template = new DivisionModel.Template();
        Arrays.fill(d.template.line, -1);
        check(Equipment.total(Equipment.mainRecipe(d.template, d.men)) == 0, "nonempty recipe");
        check(ArmyStock399s20.ready(d) == !newer, "empty recipe");
        check(!ArmyStock399s20.ready(null), "null ready");
        if (newer) {
            for (double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1.0}) {
                d = unit(10);
                equip(d, 0, 1);
                d.equipment[0] = value;
                check(!ArmyStock399s20.ready(d), "invalid amount " + value);
            }
        }
        cases++;
    }

    @SuppressWarnings("unchecked")
    private static void formations() {
        map(0, 1);
        unit(10);
        double single = DivisionAi.organizationRatio(1, Ai318.forces(1, 20, state.divisions), 20);
        check(single < GrowthRules292.aiMain(), "expected low single ratio");
        run("low single " + single, newer ? 1 : 0, newer ? 1 : 0);
        run("repeat single", 0, 0);
        map(1, 2);
        double joint = DivisionAi.organizationRatio(1, Ai318.forces(1, 20, state.divisions), 20);
        check(joint < GrowthRules292.aiMain(), "expected low joint ratio");
        run("low joint " + joint, newer ? 2 : 0, newer ? 2 : 0);
        run("repeat joint", 0, 0);
        map(1, 1);
        run("favorable joint", 2, 2);
        run("repeat favorable", 0, 0);
        map(2, 2);
        run("expand wave", 2, 4);
        map(1, 0);
        run("undefended", 2, 2);
        map(1, 0);
        CFG.game.getProvince(20).stationed = 3;
        unit(20);
        run("third country defense", 2, 2);
        map(1, 1);
        List<DivisionModel.Division> duplicate = new ArrayList<>(state.divisions);
        duplicate.addAll(state.divisions);
        run("duplicate inputs", 2, 2, 20, duplicate);

        for (int mask : new int[] {3, 6, 9, 12}) {
            map(2, 1);
            Set<Long> expected = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                DivisionModel.Division d = state.divisions.get(i);
                if ((mask & (1 << i)) != 0) equip(d, 0, .7999);
                else expected.add(d.id);
            }
            check(run("mixed " + mask, 2, 2).equals(expected), "wrong pair");
        }
        map(0, 1);
        DivisionModel.Division weak = unit(10);
        equip(weak, 0, .7999);
        unit(10);
        unit(10);
        run("single mixed", 1, 2);
        check(!weak.moving, "weak unit sent");

        // The first defended target has insufficient odds even with both origins.
        // A later favorable single opening must take priority over that fallback.
        map(1, 2);
        new Province(12, 1, 23);
        new Province(23, 2, 12);
        unit(12);
        unit(12);
        unit(23);
        run("prefer favorable single", 1, 2, 23, state.divisions);

        map(0, 2);
        unit(10);
        new Province(12, 1, 23, 41);
        new Province(41, 1, 12);
        new Province(23, 2, 12, 24);
        new Province(24, 2, 23);
        unit(12);
        unit(23);
        double hard = DivisionAi.organizationRatio(1,
                Ai318.forces(1, 20, DivisionModel.at(state, 10)), 20);
        double easier = DivisionAi.organizationRatio(1,
                Ai318.forces(1, 23, DivisionModel.at(state, 12)), 23);
        check(hard < easier && easier < GrowthRules292.aiMain(), "fixture odds " + hard + " / " + easier);
        run("choose just one low target " + hard + " / " + easier, newer ? 1 : 0, newer ? 1 : 0, 23, state.divisions);
    }

    private static void posts() {
        map(2, 1);
        for (int from = 10; from <= 11; from++) {
            CFG.game.getProvince(from).neighbors = new int[]{20, from + 20, 40, 21 - from};
            new Province(from + 20, 2, from);
            unit(from + 20);
        }
        state.divisions.get(0).entrenchment = state.divisions.get(1).entrenchment = 20;
        run("threatened flanks", 2, 2);
        for (int i = 0; i < 2; i++) check(!state.divisions.get(i).moving, "flank exposed");

        for (int mode = 0; mode < 4; mode++) {
            map(1, 0);
            final int site = mode;
            Province p = new Province(15, 1, 20, 40) {
                int getLevelOfFort() { return site == 1 ? 1 : 0; }
                int getLevelOfPort() { return site == 2 ? 1 : 0; }
            };
            p.capital = mode == 0;
            CFG.game.getProvince(40).neighbors = new int[]{10, 11, 15};
            CFG.game.getProvince(20).neighbors = new int[]{10, 11, 15, 21};
            if (mode == 3) {
                p.neighbors = new int[]{20, 40, 22};
                CFG.game.getProvince(20).stationed = 3;
                new Province(22, 2, 15).stationed = 3;
                unit(22);
            }
            unit(20);
            DivisionModel.Division sentry = unit(15);
            run("retain guard " + mode, 2, 2);
            check(!sentry.moving, "guard sent");
        }

        map(2, 1);
        CFG.game.getProvince(10).capital = true;
        equip(state.divisions.get(0), 0, .7999);
        equip(state.divisions.get(1), 0, .7999);
        run("weak garrison covers capital", 2, 2);

        for (int test = 0; test < 10; test++) {
            map(1, 1);
            DivisionModel.Division d = state.divisions.get(0);
            switch (test) {
                case 0: d.stability = 0; break;
                case 1: d.marchTarget = 123; break;
                case 2: d.retreatTurn = Game_Calendar.TURN_ID; break;
                case 3: d.rail398t = new int[]{10, 40}; break;
                case 4: d.ferryCoast = 10; break;
                case 5: d.staged180 = 1L; break;
                case 6: d.stagingRoute180 = 1L; break;
                case 7: d.retreatLanding = 1L; break;
                case 8: d.retreatPort = 10; break;
                default: CFG.game.getProvince(10).capital = true;
            }
            run("unavailable " + test, newer ? 1 : 0, newer ? 1 : 0);
            check(!d.moving, "unavailable unit sent " + test);
        }
        map(1, 1);
        state.divisions.get(0).retreatTurn = Game_Calendar.TURN_ID - 10;
        run("old retreat", 2, 2);
    }

    private static void boundaries() {
        map(1, 1);
        CFG.game.player = true;
        run("player", 0, 0);
        map(1, 1);
        CFG.game.war = false;
        run("peace", 0, 0);
        map(1, 1);
        WarDiplomacyRules.dmz = 20;
        run("DMZ", 0, 0);
        map(1, 1);
        AiWarfareConfig399s11.landEnabled = false;
        run("s11 disabled", 0, 0);
        map(1, 1);
        WarfareNavalConfig399s14.landEnabled = false;
        run("s14 disabled", 0, 0);

        for (int relation = 0; relation < 3; relation++) {
            final int mode = relation;
            map(new Game() {
                boolean getCivsAtWar(int a, int b) {
                    return super.getCivsAtWar(a, b) && (a == 3 || b == 3);
                }
                boolean isAlly(int a, int b) { return a == b || (mode == 0 && a + b == 3); }
                int getMilitaryAccess(int a, int b) { return mode == 1 && a + b == 3 ? 10 : 0; }
            }, 1, 1);
            run("ally, access or neutral " + relation, 0, 0);
        }
        map(1, 0);
        new Province(20, 2, 10, 11, 21) {
            boolean getSeaProvince() { return true; }
        };
        unit(20);
        run("sea", 0, 0);
        map(1, 0);
        new Province(20, 2, 10, 11, 21) {
            int getWasteland() { return 1; }
        };
        unit(20);
        run("impassable", 0, 0);

        map(0, 1);
        unit(10, 3).supplies = unit(11, 3).supplies = 0;
        FuelLogistics.limit = 0;
        run("no fuel", 0, 0);
        FuelLogistics.limit = Command375.marchCost(state.divisions.get(0), 1);
        check(FuelLogistics.limit > 0, "fixture fuel cost");
        run("fuel for one", newer ? 1 : 0, newer ? 1 : 0);
        map(0, 1);
        unit(10, 3).supplies = unit(11, 3).supplies = 0;
        FuelLogistics.limit = Command375.marchCost(state.divisions.get(0), 1) * 2;
        run("fuel for both", 2, 2);
        map(1, 1);
        AiSupplyConfig399s13.assaultHardWidthMult = 0.01f;
        run("width", 0, 0);
        map(0, 1);
        unit(10);
        unit(10);
        AiSupplyConfig399s13.assaultHardWidthMult = 0.01f;
        run("favorable single constrained width", 0, 0);
        map(0, 1);
        unit(10);
        unit(10);
        SupplyRules.cap = 5000;
        run("favorable single constrained supply", 0, 0);
        map(1, 1);
        SupplyRules.cap = 5000;
        run("no spare supply", 0, 0);
        map(1, 1);
        SupplyRules.cap = 15000;
        run("one fits supply", newer ? 1 : 0, newer ? 1 : 0);
        map(1, 1);
        SupplyRules.cap = 15000;
        AiSupplyConfig399s13.assaultEnabled = false;
        run("s13 disabled", 2, 2);
    }

    private static void ordinarySupply() {
        // s22 can send the first unit even when the whole destination is full,
        // then scores every later member as if it were the only incoming unit.
        for (int count : new int[]{1, 4}) {
            map(0, 0);
            for (int i = 0; i < count; i++) equip(unit(10), 0, newer ? .80 : 1.0);
            if (newer) stock[0] = 0;
            SupplyRules.cap = count == 1 ? 5000 : 15000;
            int fit = newer ? (count == 1 ? 0 : 2) : count;
            run("ordinary empty cap " + SupplyRules.cap, fit == 0 ? 0 : 1, fit);
            check(!newer || AiSupplyBudget399s13.projectedRatio(20, 0)
                    <= AiSupplyConfig399s13.assaultHardSupplyRatio, "empty target overloaded");
        }
        map(0, 0);
        unit(10);
        AiSupplyConfig399s13.assaultHardWidthMult = .01f;
        run("empty first width", newer ? 0 : 1, newer ? 0 : 1);
        map(0, 0);
        unit(10);
        unit(10);
        SupplyRules.cap = 5000;
        AiSupplyConfig399s13.assaultEnabled = false;
        run("empty s13 disabled", 1, 2);

        map(1, 0);
        SupplyRules.cap = 10000;
        run("empty earlier origin booked", 1, 1);
        map(0, 0);
        unit(10);
        unit(10);
        SupplyRules.cap = 15000;
        AiSupplyBudget399s13.reserveSpawn(20, 10000L);
        run("empty prior reservation", 1, newer ? 1 : 2);

        // The coordinated opening at 20 must not suppress a feasible second
        // front. Include its defender in the target's existing load.
        map(1, 1);
        new Province(12, 1, 23, 41);
        new Province(23, 2, 12, 42);
        new Province(41, 1, 12);
        new Province(42, 2, 23);
        for (int i = 0; i < 4; i++) unit(12);
        unit(23);
        SupplyRules.cap = 20000;
        if (newer) {
            for (DivisionModel.Division d : state.divisions) equip(d, 0, .80);
            stock[0] = 0;
        }
        AiFront399s19.prepareAttack(1, state.divisions);
        check(state.orders.size() == 3 && state.orders.get(0).to == 20
                && state.orders.get(1).to == 20, "lost coordinated opening");
        DivisionModel.Order second = state.orders.get(2);
        check(second.from == 12 && second.to == 23 && second.divisions.size() == (newer ? 2 : 4),
                "secondary front size");
        check(Math.abs(AiSupplyBudget399s13.projectedRatio(23, 0) - (newer ? 1.5 : 2.5)) < 1e-8,
                "secondary reservation");
        cases++;

        // A rejected candidate can still fill an adjacent destination.
        map(0, 0);
        CFG.game.getProvince(10).neighbors = new int[]{20, 22, 11, 40};
        new Province(22, 2, 10, 21);
        for (int i = 0; i < 4; i++) unit(10);
        SupplyRules.cap = 15000;
        AiFront399s19.prepareAttack(1, state.divisions);
        if (newer) {
            check(state.orders.size() == 2 && state.orders.get(0).to != state.orders.get(1).to,
                    "second open destination skipped");
            for (DivisionModel.Order o : state.orders) {
                check(o.from == 10 && (o.to == 20 || o.to == 22) && o.divisions.size() == 2,
                        "incorrect split");
                check(Math.abs(AiSupplyBudget399s13.projectedRatio(o.to, 0) - 4.0 / 3.0) < 1e-8,
                        "split reservation");
            }
            cases++;
        }
    }

    private static void orders() {
        map(1, 1);
        new Province(12, 1, 13);
        new Province(13, 1, 12);
        DivisionModel.Division busy = unit(12);
        equip(busy, 0, .75);
        DivisionModel.Order prior = order(busy, 13);
        int attempts = ArmyTransit.attempts;
        ArmyTransit.fail = 11;
        run("second route refused", 0, 0);
        check(ArmyTransit.attempts == attempts + 2, "second route not attempted");
        for (DivisionModel.Division d : state.divisions)
            check(d.moving == (d == busy), "partial rollback");
        ArmyTransit.fail = 0;
        run("retry", 2, 2);
        check(prior == state.orders.get(0) && busy.moving && prior.from == 12 && prior.to == 13
                && prior.divisions.equals(Collections.singletonList(busy.id)), "old move lost");

        map(1, 1);
        stock[0] = 300;
        run("stock for one old route", newer ? 2 : 0, newer ? 2 : 0);
        check(ArmyTransit.attempts == (newer ? 2 : 1), "unexpected warehouse refusal");
        if (!newer) {
            for (DivisionModel.Division d : state.divisions) check(!d.moving, "partial stock rollback");
            stock[0] = 100000;
            run("retry after restock", 2, 2);
        }

        map(1, 1);
        new Province(12, 1, 23);
        new Province(23, 2, 12);
        busy = unit(12);
        prior = order(busy, 23);
        stock[0] = 0;
        run("prior offensive order", newer ? 2 : 0, newer ? 2 : 0);
        check(prior == state.orders.get(0) && busy.moving && prior.to == 23, "prior attack lost");

        map(0, 1);
        DivisionModel.Division d = unit(10);
        CFG.game.player = true;
        stock[0] = 0;
        equip(d, 0, .69);
        DivisionModel.Order o = order(d, 20);
        DivisionCombat.Job job = new DivisionCombat.Job(1, o);
        check(ArmyStock399s20.continueAttack(job, state), "player continuation blocked");
        CFG.game.player = false;
        o.planSource = 10;
        check(ArmyStock399s20.continueAttack(job, state), "explicit plan blocked");
        o.planSource = 0;
        o.combatSuspended = true;
        check(ArmyStock399s20.continueAttack(job, state), "suspended order affected");
        o.combatSuspended = false;
        check(!ArmyStock399s20.continueAttack(job, state), "automatic continuation allowed");
        cases++;
    }

    public static void main(String[] args) {
        newer = args[0].equals("23");
        check(newer || args[0].equals("22"), "expected 22 or 23");
        thresholds();
        formations();
        posts();
        boundaries();
        ordinarySupply();
        orders();
        System.out.println("Passed " + cases + " scenarios");
    }
}
