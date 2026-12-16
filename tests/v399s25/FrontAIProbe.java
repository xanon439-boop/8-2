package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.OffensiveProbe.*;

/** Use the s23 map and s24 supply cutoffs with the actual DEX order and reservation paths. */
public final class FrontAIProbe {
    private static DivisionModel.State army() { return DivisionRuntime.state(1); }

    // The s24 main effort keeps its four routes of three divisions. Check each extra leg.
    static void pin(DivisionModel.Order order, int leg) {
        assert order.to == 61 + leg / 2 && order.from == 14 + 4 * (leg / 2) + leg % 2;
        assert order.divisions.size() == 1;
    }

    static void opening(String name, int first, int pins) {
        run(name, true, pins == 2 ? new int[]{23, 20, 20} : new int[]{23, 20});
        assert army().orders.get(0).divisions.size() == first;
        for (int i = 1; i <= pins; i++) assert army().orders.get(i).divisions.size() == 1;
    }

    private static void source(int from, int depth, int... targets) {
        new Province(from, 1, targets);
        for (int i = 0; i < depth; i++) unit(from);
    }

    private static void defended(int to, int depth, int... posts) {
        new Province(to, 2, posts);
        for (int i = 0; i < depth; i++) unit(to);
    }

    // Check all destinations, including rejected ones, for leaked reservations.
    private static void run(String name, boolean full, int... expected) {
        DivisionModel.State state = army();
        assert state.orders.isEmpty();
        List<DivisionModel.Division> roster = new ArrayList<>(state.divisions);
        double[] stock = Equipment.ensure(1).equipmentStock.clone();
        double fuel = DivisionAi.budget(1);
        Map<Integer, Double> projected = new TreeMap<>();
        for (Province p : CFG.game.cells.values())
            if (p.owner == 2) projected.put(p.id, AiSupplyBudget399s13.projectedRatio(p.id, 0));

        Set<Long> protectedIds = null;
        if (full) {
            protectedIds = AiFront399s19.prepareAttack(1, state.divisions);
        } else {
            Ai318.prepare(1, state.divisions);
            int count = AiBreakthrough399s20.attack(1, state.divisions);
            assert count == state.orders.size() : name;
        }
        Set<Long> moved = new HashSet<>();
        Set<String> routes = new HashSet<>();
        List<Integer> targets = new ArrayList<>();
        for (DivisionModel.Order o : state.orders) {
            targets.add(o.to);
            assert !o.divisions.isEmpty() && routes.add(o.from + "/" + o.to) : name;
            assert BattlePlans.openLandEdge399q(1, o.from, o.to) && BattlePlans.adjacent(o.from, o.to);
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(state, id);
                assert d.province == o.from && moved.add(id) && ArmyStock399s20.ready(d) : name;
                assert !full || protectedIds.contains(id) : name;
                fuel -= Math.max(0, Command375.marchCost(d, 1) - DivisionLogistics.carried(d));
                projected.put(o.to, projected.get(o.to)
                        + AiSupplyConfig399s13.defaultDivisionTroops / (double) SupplyRules.cap);
            }
        }
        System.out.println(name + " destinations=" + targets + " units=" + moved.size());
        assert targets.size() == expected.length : name;
        for (int i = 0; i < expected.length; i++) assert targets.get(i) == expected[i] : name;
        for (DivisionModel.Division d : roster) assert d.moving == moved.contains(d.id) : name;
        assert roster.equals(state.divisions) && Arrays.equals(stock, Equipment.ensure(1).equipmentStock);
        assert Math.abs(fuel - DivisionAi.budget(1)) < 1e-7 : name;
        assert PlanOrders.issuing398u() == null;
        for (int to : projected.keySet())
            assert Math.abs(projected.get(to) - AiSupplyBudget399s13.projectedRatio(to, 0)) < 1e-8
                    : name + " leaked supply at " + to;
    }

    private static void mainForce(int target, int units) {
        List<DivisionCombat.Force> sent = DivisionAi.queuedForces(1, target);
        double ratio = DivisionAi.organizationRatio(1, sent, target);
        assert sent.size() == units : target + " expected " + units + " received " + sent.size();
        assert ratio >= GrowthRules292.aiMain() : target + " ratio " + ratio;
        for (DivisionModel.Order order : army().orders) {
            if (order.to != target) continue;
            int guards = 0;
            for (DivisionModel.Division d : army().divisions)
                if (!d.moving && d.province == order.from) guards++;
            assert guards == 1 : "guards at " + order.from + " = " + guards;
        }
    }

    private static void blocked() {
        // The two flank destinations exceed the local supply limit before selection.
        for (boolean joint : new boolean[]{false, true}) {
            map(0, joint ? 3 : 2);
            if (joint) {
                source(10, 3, 20, 22);
                source(11, 3, 20, 23);
            } else {
                source(10, 4, 20, 22, 23);
            }
            defended(22, 2, 10);
            defended(23, 2, joint ? 11 : 10);
            for (int to : new int[]{22, 23}) AiSupplyBudget399s13.reserveSpawn(to, 200000L);
            run("blocked flanks joint=" + joint, true, joint ? new int[]{20, 20} : new int[]{20});
            mainForce(20, joint ? 4 : 3);
            for (DivisionModel.Order order : army().orders) assert order.divisions.size() == (joint ? 2 : 3);
        }
    }

    private static void commonTargets(boolean candidate) {
        map(0, 2);
        source(10, 3, 20, 22);
        source(11, 3, 20, 22);
        defended(22, 5, 10, 11);
        run("two shared targets", true, candidate ? new int[]{20, 20, 22} : new int[]{20, 20});
        mainForce(20, candidate ? 3 : 4);

        // Extra origins can cover both sides without drawing down the main attack.
        map(0, 2);
        source(10, 3, 20, 22);
        source(11, 3, 20, 23);
        source(12, 1, 22);
        source(13, 1, 23);
        defended(22, 5, 10, 12);
        defended(23, 5, 11, 13);
        run("independent flanks", true, candidate ? new int[]{20, 20, 22, 23} : new int[]{20, 20});
        mainForce(20, 4);
        if (candidate) assert army().orders.get(2).from == 12 && army().orders.get(3).from == 13;
    }

    private static void shared() {
        map(0, 1);
        source(10, 4, 20, 22, 23);
        defended(22, 2, 10);
        defended(23, 3, 10);
        run("limited shared", true, 20, 22);
        mainForce(20, 2);

        map(0, 1);
        source(10, 6, 20, 22, 23);
        defended(22, 2, 10);
        defended(23, 3, 10);
        DivisionModel.Division guard = army().divisions.get(3);
        guard.entrenchment = 20;
        run("shared", false, 22, 20, 23);
        mainForce(22, 3);
        assert !guard.moving;

        map(1, 1);
        source(12, 2, 22, 23);
        source(13, 1, 22);
        defended(22, 4, 12, 13);
        defended(23, 4, 12);
        run("bottleneck", false, 20, 20, 23, 22);
        assert army().orders.get(2).from == 12 && army().orders.get(3).from == 13;

        // Both posts reach both flanks, but each has only one spare division.
        map(1, 1);
        source(12, 2, 22, 23);
        source(13, 2, 22, 23);
        defended(22, 5, 12, 13);
        defended(23, 5, 12, 13);
        run("shared flank posts", true, 20, 20, 22, 23);
        DivisionModel.Order left = army().orders.get(2), right = army().orders.get(3);
        assert left.from != right.from && left.divisions.size() == 1 && right.divisions.size() == 1;

        map(0, 6);
        source(10, 4, 20, 22);
        defended(22, 0, 10);
        run("prefer open", false, 22, 20);

        map(1, 1);
        for (int i = 12; i < 15; i++) source(i, 5, 22, 23);
        defended(22, 8, 12, 13, 14);
        defended(23, 0, 12, 13, 14);
        run("ordinary follow-up", false, 20, 20, 22, 22, 23, 23, 23);
        assert army().orders.get(2).divisions.size() == 1 && army().orders.get(3).divisions.size() == 1;
    }

    private static void longFront(int blocked) {
        map(0, 0);
        CFG.game.cells.clear();
        int[] expected = new int[15 - blocked];
        for (int i = 0; i < 15; i++) {
            source(i + 1, 1, 60 + i);
            defended(60 + i, 2, i + 1);
            if (i < blocked) AiSupplyBudget399s13.reserveSpawn(60 + i, 200000L);
            else expected[i - blocked] = 60 + i;
        }
        run("15 targets, blocked=" + blocked, false, expected);
    }

    private static void rollback() {
        map(1, 1);
        for (int from = 12; from <= 15; from++) {
            source(from, 0, from < 14 ? 22 : 23);
            unit(from, 3).supplies = 0;
        }
        defended(22, 4, 12, 13);
        defended(23, 4, 14, 15);
        // Fuel covers only one pair. A leaked reservation would strand the last pair.
        FuelLogistics.limit = 2 * Command375.marchCost(army().divisions.get(2), 1);
        assert FuelLogistics.limit > 0;
        ArmyTransit.fail = 13;
        run("refused second leg", false, 20, 20, 23, 23);
        assert ArmyTransit.attempts == 6;
        assert DivisionAi.queuedForces(1, 22).isEmpty() && DivisionAi.budget(1) == 0.0;
    }

    private static void capacity() {
        map(1, 1);
        source(12, 1, 22);
        defended(22, 4, 12);
        source(13, 1, 23);
        defended(23, 4, 13);
        DivisionModel.Division wide = army().divisions.get(2);
        Arrays.fill(wide.template.line, 0);
        wide.men = CFG.game.getProvince(12).men = wide.maximum();
        equip(wide, 0, 1);
        double normal = CombatWidth.unit(army().divisions.get(0));
        AiSupplyConfig399s13.assaultHardWidthMult = .1875f;
        assert normal * 2 <= CombatWidth.potentialWidth(1, 10, 20) * .1875;
        assert CombatWidth.unit(wide) > CombatWidth.potentialWidth(1, 12, 22) * .1875;
        run("over width", false, 20, 20, 23);

        map(1, 1);
        for (int from = 12; from <= 13; from++) {
            source(from, 0, from + 10);
            unit(from, 3).supplies = 0;
            defended(from + 10, 4, from);
        }
        FuelLogistics.limit = Command375.marchCost(army().divisions.get(2), 1);
        run("fuel for one pin", false, 20, 20, 22);
        assert DivisionAi.budget(1) == 0.0;
    }

    private static void limits() {
        map(1, 1);
        source(12, 1, 22);
        defended(22, 4, 12);
        equip(army().divisions.get(2), 0, .7999);
        source(13, 1, 23);
        defended(23, 4, 13);
        army().divisions.get(3).stability = 0;
        source(14, 0, 24);
        defended(24, 4, 14);
        unit(14, 3).supplies = 0;
        AssaultProbe.cut.set(14);
        source(15, 1, 25);
        defended(25, 4, 15);
        CFG.game.getProvince(15).capital = true;
        source(16, 1, 26);
        defended(26, 4, 16);
        WarDiplomacyRules.dmz = 26;
        source(17, 1, 27);
        defended(27, 4, 17);
        run("unavailable posts", true, 20, 20, 27);
        AssaultProbe.cut.clear();

        map(1, 1);
        source(12, 1, 22);
        defended(22, 4, 12);
        CFG.game.player = true;
        run("player", true);
        assert ArmyTransit.attempts == 0;
    }

    public static void main(String[] args) {
        blocked();
        boolean candidate = args[0].equals("s25");
        assert candidate || args[0].equals("s24");
        commonTargets(candidate);
        if (!candidate) return;
        shared();
        longFront(0);
        longFront(12);
        rollback();
        capacity();
        limits();
    }
}
