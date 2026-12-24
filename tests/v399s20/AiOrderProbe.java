package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/** Replay the real AiFront, Ai318, BattlePlans and DivisionModel in a small generated map. */
public final class AiOrderProbe {
    private static boolean old;
    private static DivisionModel.State state;
    private static int cases;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static DivisionModel.Division add(int id) {
        return add(id, false);
    }

    private static DivisionModel.Division add(int id, boolean motorized) {
        Province p = CFG.game.getProvince(id);
        DivisionModel.State s = DivisionRuntime.state(p.stationed);
        DivisionModel.Division d = new DivisionModel.Division();
        d.id = s.next();
        d.province = id;
        d.template = new DivisionModel.Template();
        Arrays.fill(d.template.line, 0, 10, 0);
        if (motorized) d.template.line[0] = 3;
        d.men = d.maximum();
        d.gear = 100000;
        d.supplies = 100;
        d.stability = d.cap();
        s.divisions.add(d);
        p.men += d.men;
        return d;
    }

    private static void map(int depth, int defense) {
        Game g = CFG.game = new Game();
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        state = DivisionRuntime.state(1);
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        SupplyRules.cap = 100000L;
        FuelLogistics.limit = 100000.0;
        WarDiplomacyRules.dmz = ArmyTransit.fail = ArmyTransit.attempts = 0;
        Arrays.fill(Equipment.ensure(1).equipmentStock, 0, 5, 100000.0);
        new Province(10, 1, 20, 11, 40);
        new Province(11, 1, 20, 10, 40);
        new Province(40, 1, 10, 11);
        new Province(20, 2, 10, 11, 21);
        new Province(21, 2, 20);
        for (int i = 0; i < depth; i++) {
            add(10);
            add(11);
        }
        for (int i = 0; i < defense; i++) add(20);
    }

    private static Set<Long> run(String name, int expected, int units, int... extraOrigins) {
        List<DivisionModel.Order> prior = new ArrayList<>(state.orders);
        List<DivisionModel.Division> roster = new ArrayList<>(state.divisions);
        double before = AiSupplyBudget399s13.projectedRatio(20, 0);
        Set<Long> guard = AiFront399s19.prepareAttack(1, state.divisions);
        check(state.divisions.equals(roster), name + " roster changed");
        check(state.orders.size() == prior.size() + expected, name + " orders=" + state.orders.size());
        check(state.orders.subList(0, prior.size()).equals(prior), name + " old order replaced");
        Set<Long> sent = new HashSet<>();
        Set<Integer> from = new HashSet<>();
        Set<Integer> origins = new HashSet<>(Arrays.asList(10, 11));
        for (int extra : extraOrigins) origins.add(extra);
        for (int i = prior.size(); i < state.orders.size(); i++) {
            DivisionModel.Order o = state.orders.get(i);
            check(o.to == 20 && origins.contains(o.from) && from.add(o.from), name + " route");
            check(!o.divisions.isEmpty(), name + " empty order");
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(state, id);
                check(d.moving && d.province == o.from && sent.add(id), name + " duplicate or stale ID");
                if (!CFG.game.player && CFG.game.war && AiWarfareConfig399s11.landEnabled)
                    check(guard.contains(id), name + " order not protected");
            }
        }
        check(sent.size() == units, name + " issued IDs " + sent);
        long booked = AiSupplyConfig399s13.assaultEnabled
                ? (long) units * AiSupplyConfig399s13.defaultDivisionTroops : 0L;
        double after = AiSupplyBudget399s13.projectedRatio(20, 0);
        check(Math.abs(after - before - booked / (double) SupplyRules.cap) < 1e-8,
                name + " booked supply " + before + " to " + after);
        check(PlanOrders.issuing398u() == null, name + " leaked plan");
        cases++;
        return sent;
    }

    @SuppressWarnings("unchecked")
    private static void formations() {
        int pair = old ? 0 : 2;
        map(1, 1);
        List<DivisionCombat.Force> one = Ai318.forces(1, 20, DivisionModel.at(state, 10));
        List<DivisionCombat.Force> both = Ai318.forces(1, 20, state.divisions);
        double single = DivisionAi.organizationRatio(1, one, 20);
        double joint = DivisionAi.organizationRatio(1, both, 20);
        check(single < GrowthRules292.aiMain() && joint >= GrowthRules292.aiMain(), "fixture odds");
        run("two directions", pair, pair);
        System.out.printf(Locale.ROOT, "s%s single=%.4f joint=%.4f orders=%d%n",
                old ? "19" : "20", single, joint, state.orders.size());
        run("repeat", 0, 0);

        map(2, 2);
        run("expand when needed", pair, pair * 2);
        map(1, 2);
        run("insufficient odds", 0, 0);
        map(1, 0);
        run("undefended fallback", 2, 2);
        map(1, 0);
        CFG.game.getProvince(20).stationed = 3;
        add(20);
        run("third-country defenders", pair, pair);

        // s19 temporarily keeps the most entrenched unit where two occupied borders meet.
        map(2, 1);
        for (int from = 10; from <= 11; from++) {
            CFG.game.getProvince(from).neighbors = new int[]{20, from + 20, 40, 21 - from};
            new Province(from + 20, 2, from);
            add(from + 20);
        }
        state.divisions.get(0).entrenchment = state.divisions.get(1).entrenchment = 20;
        Set<Long> sent = run("retain both flank guards", pair, pair);
        for (int i = 0; i < 2; i++) {
            DivisionModel.Division held = state.divisions.get(i);
            check(!sent.contains(held.id) && !held.moving, "guard pulled away");
        }

        map(1, 1);
        new Province(12, 1, 13);
        new Province(13, 1, 12);
        DivisionModel.Division other = add(12);
        DivisionModel.Order manual = DivisionModel.order(state, Collections.singleton(other.id),
                13, new DivisionRuntime.World(1));
        run("separate existing order", pair, pair);
        check(state.orders.get(0) == manual && other.moving && manual.to == 13, "changed existing order");
        map(1, 1);
        state.divisions.get(0).retreatTurn = Game_Calendar.TURN_ID - 10;
        run("old retreat", pair, pair);
    }

    private static void guardedPosts() {
        // The third origin can join the successful pair via the regular AI
        // pass unless that pass also respects the first wave's reserve.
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
                // Neither enemy province is defended by its actual owner.
                CFG.game.getProvince(20).stationed = 3;
                new Province(22, 2, 15).stationed = 3;
                add(22);
            }
            add(20);
            DivisionModel.Division guard = add(15);
            run("reserve after joint order " + mode, old ? 0 : 2, old ? 0 : 2);
            check(!guard.moving && guard.province == 15, "regular pass sent the guard");
        }
    }

    private static void underEquip(DivisionModel.Division d) {
        d.equipment = Equipment.recipe(d.template, d.men);
        d.equipment[0] *= 0.80;
        Equipment.commit(d);
    }

    private static void mixed() {
        if (old) return;
        for (int mask : new int[]{3, 6, 9, 12}) {
            map(2, 1);
            Set<Long> ready = new HashSet<>();
            for (int i = 0; i < 4; i++) {
                DivisionModel.Division d = state.divisions.get(i);
                if ((mask & (1 << i)) != 0) underEquip(d);
                else ready.add(d.id);
            }
            check(run("mixed roster " + mask, 2, 2).equals(ready), "wrong pair");
        }
        map(2, 1);
        CFG.game.getProvince(10).capital = true;
        underEquip(state.divisions.get(0));
        underEquip(state.divisions.get(1));
        run("under-equipped guard covers capital", 2, 2);

        // A single origin must still be able to use the ordinary pass.
        map(0, 1);
        DivisionModel.Division weak = add(10);
        underEquip(weak);
        add(10);
        add(10);
        run("single-origin mixed batch", 1, 2);
        check(!weak.moving, "ordinary pass sent an under-equipped division");
    }

    private static void stockCoverage(String name, int stock, int expected) {
        double[] warehouse = Equipment.ensure(1).equipmentStock;
        warehouse[0] = stock;
        int attempts = ArmyTransit.attempts;
        long sequence = state.sequence;
        run(name, expected, expected, 15, 16);
        check(warehouse[0] == stock, name + " spent stock");
        check(ArmyTransit.attempts == attempts + expected && state.sequence == sequence + expected,
                name + " submitted a speculative order");
    }

    private static void threeOrigins() {
        map(1, 1);
        CFG.game.getProvince(20).neighbors = new int[]{10, 11, 15, 21};
        CFG.game.getProvince(40).neighbors = new int[]{10, 11, 15};
        new Province(15, 1, 20, 40);
        add(15);
    }

    private static void smallerWaves() {
        if (old) return;
        for (int stock : new int[]{559, 560, 840}) {
            threeOrigins();
            stockCoverage("three origins with stock " + stock, stock, stock < 560 ? 0 : stock / 280);
        }

        threeOrigins();
        CFG.game.getProvince(20).neighbors = new int[]{10, 11, 15, 16, 21};
        CFG.game.getProvince(40).neighbors = new int[]{10, 11, 15, 16};
        new Province(16, 1, 20, 40);
        add(16);
        // All four units qualify. The first two also need replacements.
        for (int i = 0; i < 2; i++) {
            DivisionModel.Division d = state.divisions.get(i);
            d.equipment = Equipment.recipe(d.template, d.men);
            d.equipment[0] *= 0.90;
            Equipment.commit(d);
        }
        stockCoverage("only the final pair fits", 560, 2);
        check(state.divisions.get(2).moving && state.divisions.get(3).moving, "wrong pair selected");

        threeOrigins();
        new Province(12, 1, 23);
        new Province(23, 2, 12);
        DivisionModel.Division busy = add(12);
        DivisionModel.order(state, Collections.singleton(busy.id), 23, new DivisionRuntime.World(1));
        stockCoverage("another live order needs 280", 840, 2);

        threeOrigins();
        DivisionModel.Division d = state.divisions.get(0);
        DivisionModel.Recruit q = new DivisionModel.Recruit();
        q.template = d.template;
        q.id = state.next();
        q.paidMen398p = d.men;
        q.province = d.province;
        state.recruits.add(q);
        Equipment.promote(1, 1);
        stockCoverage("recruitment has priority for 1000", 1560, 2);
    }

    private static void safety() {
        map(1, 1);
        CFG.game.player = true;
        run("human", 0, 0);
        map(1, 1);
        CFG.game.war = false;
        run("peace", 0, 0);
        map(1, 1);
        WarDiplomacyRules.dmz = 20;
        run("DMZ", 0, 0);
        map(1, 1);
        AiWarfareConfig399s11.landEnabled = false;
        run("s11 off", 0, 0);
        map(1, 1);
        WarfareNavalConfig399s14.landEnabled = false;
        run("s14 off", 0, 0);
        map(1, 1);
        state.divisions.get(0).stability = 0.0;
        run("zero organization", 0, 0);
        map(1, 1);
        state.divisions.get(0).marchTarget = 123;
        run("prior march", 0, 0);
        map(1, 1);
        state.divisions.get(0).retreatTurn = Game_Calendar.TURN_ID;
        run("retreating", 0, 0);
        map(1, 1);
        CFG.game.getProvince(10).capital = true;
        run("capital", 0, 0);
        map(0, 1);
        add(10, true).supplies = add(11, true).supplies = 0;
        FuelLogistics.limit = Command375.marchCost(state.divisions.get(0), 1);
        check(FuelLogistics.limit > 0, "fixture fuel cost");
        run("fuel for one only", 0, 0);
        FuelLogistics.limit *= 2.0;
        run("fuel for both", old ? 0 : 2, old ? 0 : 2);
        map(1, 1);
        AiSupplyConfig399s13.assaultHardWidthMult = 0.1f;
        run("width", 0, 0);
        map(1, 1);
        SupplyRules.cap = 15000; // one additional unit fits, the pair exceeds 1.65
        run("combined supply", 0, 0);
        map(1, 1);
        SupplyRules.cap = 15000;
        AiSupplyConfig399s13.assaultEnabled = false;
        run("s13 off", old ? 0 : 2, old ? 0 : 2);
        map(1, 1);
        ArmyTransit.fail = 11;
        run("second order refused", 0, 0);
        check(ArmyTransit.attempts == (old ? 0 : 2), "did not exercise second-order rollback");
        for (DivisionModel.Division d : state.divisions) check(!d.moving, "rollback left movement");
        map(1, 1);
        Arrays.fill(Equipment.ensure(1).equipmentStock, 0, 5, 0.0);
        run("empty equipment stores", 0, 0);
        map(1, 1);
        DivisionModel.Division sample = state.divisions.get(0);
        double[] recipe = Equipment.mainRecipe(sample.template, sample.men);
        double[] stock = Equipment.ensure(1).equipmentStock;
        for (int i = 0; i < 5; i++) stock[i] = 0.30 * recipe[i];
        run("stock covers one order only", 0, 0);
        check(ArmyTransit.attempts == (old ? 0 : 1), "stock did not reject the second order");
        for (DivisionModel.Division d : state.divisions) check(!d.moving, "failed to roll back stock");
        Arrays.fill(stock, 0, 5, 100000.0);
        run("retry after restock", old ? 0 : 2, old ? 0 : 2);
    }

    public static void main(String[] args) {
        check(args.length == 1 && ("19".equals(args[0]) || "20".equals(args[0])), "expected 19 or 20");
        old = "19".equals(args[0]);
        formations();
        guardedPosts();
        mixed();
        smallerWaves();
        safety();
        System.out.println("AI order scenarios passed = " + cases);
    }
}
