package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.OffensiveProbe.*;

/** Compare the actual orders on identical maps, including the order in which targets were chosen. */
public final class DecisionProbe {
    private static boolean candidate;
    private static DivisionModel.State army() { return DivisionRuntime.state(1); }

    private static void post(int from, int count, int... targets) {
        new Province(from, 1, targets);
        for (int i = 0; i < count; i++) unit(from);
    }

    private static void enemy(int to, int count, int... neighbors) {
        new Province(to, 2, neighbors);
        for (int i = 0; i < count; i++) unit(to);
    }

    private static void check(String name, int[] before, int... after) {
        // This also checks fuel, per-target reservations, readiness, route legality,
        // moving flags, unique IDs, protected IDs, original roster and warehouse stock.
        FrontAIProbe.run(name, true, candidate ? after : before);
    }

    private static int sent(int to) { return DivisionAi.queuedForces(1, to).size(); }

    private static double odds(int to) {
        return DivisionAi.organizationRatio(1, DivisionAi.queuedForces(1, to), to);
    }

    /** Equal width, two available slots, one needed from each direction. */
    private static void selection(boolean reverse, boolean armor) {
        map(0, 1);
        post(10, 0, 20, 22);
        enemy(22, 4, 10, 21);
        AiSupplyBudget399s13.reserveSpawn(22, 200000L);
        DivisionModel.Division guard = unit(10);
        guard.entrenchment = 20;
        DivisionModel.Division ordinary = unit(10);
        if (!armor) ordinary.stability = ordinary.cap() * .6;
        DivisionModel.Division elite = armor ? unit(10, 4) : unit(10);
        DivisionModel.Division shortfall = unit(10, 4, 4);
        equip(shortfall, 0, .7999);
        DivisionModel.Division peer = unit(11);
        if (reverse) Collections.reverse(army().divisions);
        assert AiAssault288.ready(1, ordinary) && ArmyStock399s20.ready(ordinary);
        assert AiAssault288.ready(1, elite) && ArmyStock399s20.ready(elite);
        assert !ArmyStock399s20.ready(shortfall);
        ArmyStats399s26 stats = new ArmyStats399s26();
        stats.read(ordinary);
        double breakthrough = stats.breakthrough;
        stats.read(elite);
        assert armor ? stats.breakthrough > breakthrough : elite.stability > ordinary.stability;
        assert CombatWidth.unit(ordinary) == CombatWidth.unit(elite);
        int width = CombatWidth.potentialWidth(1, 10, 20);
        AiSupplyConfig399s13.assaultHardWidthMult = 41f / width;
        double limit = width * AiSupplyConfig399s13.assaultHardWidthMult;
        assert 2 * CombatWidth.unit(elite) <= limit && limit < 3 * CombatWidth.unit(elite);
        check("selection armor=" + armor + " reverse=" + reverse, new int[]{20, 20}, 20, 20);
        assert !guard.moving && !shortfall.moving && peer.moving && sent(20) == 2;
        assert elite.moving == (candidate || reverse) && ordinary.moving != elite.moving;
        System.out.println("chosen=" + (elite.moving ? "elite" : "ordinary") + " odds=" + odds(20));
    }

    private static void targets() {
        map(1, 1);
        post(12, 2, 23);
        enemy(23, 1, 12, 21);
        check("equal odds favor joint", new int[]{20, 20, 23}, 20, 20, 23);
        assert sent(20) == 2 && sent(23) == 2;
        assert odds(20) >= GrowthRules292.aiMain() && Math.abs(odds(20) - odds(23)) < 1e-7;

        map(1, 1);
        for (DivisionModel.Division d : army().divisions) d.stability = d.cap() * .4;
        post(12, 2, 23);
        enemy(23, 1, 12, 21);
        check("strong single before marginal joint", new int[]{20, 20, 23}, 23, 20, 20);
        assert sent(20) == 2 && sent(23) == 2;
        assert odds(20) >= GrowthRules292.aiMain() && odds(23) > 4 * odds(20);

        map(0, 2);
        post(10, 4, 20, 22);
        enemy(22, 1, 10, 21);
        check("weaker defense", new int[]{22, 20}, 22);
        assert sent(22) >= 2 && odds(22) >= GrowthRules292.aiMain();

        map(0, 6);
        post(10, 4, 20, 22, 23, 24);
        enemy(22, 0, 10, 21);
        enemy(23, 0, 10, 21);
        enemy(24, 0, 10, 21);
        WarDiplomacyRules.dmz = 22;
        AiSupplyBudget399s13.reserveSpawn(23, 200000L);
        check("only passable gap", new int[]{24, 20}, 24);
        assert sent(24) == (candidate ? 1 : 2);

        map(0, 0);
        CFG.game.cells.clear();
        new Province(90, 2);
        int[] all = new int[16];
        for (int i = 0; i < 16; i++) {
            post(i + 10, i == 15 ? 2 : 1, 60 + i);
            enemy(60 + i, i == 15 ? 1 : 2, i + 10, 90);
            all[i] = 60 + i;
        }
        check("opportunity after 15 weak targets", all, 75);
        assert sent(75) == 2 && odds(75) >= GrowthRules292.aiMain();
    }

    @SuppressWarnings("unchecked")
    private static void support() {
        map(1, 1);
        CFG.game.getProvince(20).neighbors = new int[]{10, 11, 21, 22, 23};
        for (int i = 12; i <= 15; i++) {
            post(i, 1, i + 10);
            enemy(i + 10, i % 2 == 0 ? 1 : 4, i, i < 14 ? 20 : 21);
        }
        check("near and distant flanks", new int[]{20, 20, 22, 23, 24, 25}, 20, 20, 22);
        assert sent(20) == 2 && odds(20) >= GrowthRules292.aiMain();
        assert sent(22) == 1 && odds(22) >= .6 && odds(22) < GrowthRules292.aiMain();

        // A nearby attack may use the lower pin threshold. Even a neighboring
        // target must be declined if the attacker's organization is too low.
        map(1, 1);
        CFG.game.getProvince(20).neighbors = new int[]{10, 11, 21, 22, 23};
        for (int i = 12; i <= 13; i++) {
            post(i, 0, i + 10);
            enemy(i + 10, 1, i, 20);
            DivisionModel.Division d = unit(i);
            d.stability = d.cap() * (i == 12 ? .8 : .9);
            assert AiAssault288.ready(1, d);
            double ratio = DivisionAi.organizationRatio(1,
                    Ai318.forces(1, i + 10, DivisionModel.at(army(), i)), i + 10);
            assert ratio < GrowthRules292.aiMain() && (ratio >= .6) == (i == 13);
        }
        check("pin threshold", new int[]{20, 20, 22, 23}, 20, 20, 23);

        map(0, 1);
        post(10, 4, 20, 22);
        enemy(22, 1, 10, 21);
        check("borrow from shared post", new int[]{20, 22}, 20, 22);
        assert sent(20) == 2 && sent(22) == 1 && odds(20) >= GrowthRules292.aiMain();

        map(1, 6);
        post(12, 1, 23);
        enemy(23, 4, 12, 21);
        check("no viable attack", new int[]{23, 20, 20});
        if (candidate) assert ArmyTransit.attempts == 0;
    }

    private static void rollback() {
        map(0, 1);
        unit(10, 1).supplies = unit(11, 1).supplies = 0;
        FuelLogistics.limit = 2 * Command375.marchCost(army().divisions.get(0), 1);
        assert FuelLogistics.limit > 0;
        ArmyTransit.fail = 11;
        check("funded joint refused", new int[]{});
        assert ArmyTransit.attempts == 2 && DivisionAi.budget(1) == FuelLogistics.limit;
        ArmyTransit.fail = 0;
        check("funded joint retry", new int[]{20, 20}, 20, 20);
        assert ArmyTransit.attempts == 4 && DivisionAi.budget(1) == 0.0;
    }

    public static void main(String[] args) {
        candidate = "27".equals(args[0]);
        assert candidate || "26".equals(args[0]);
        for (boolean armor : new boolean[]{false, true})
            for (boolean reverse : new boolean[]{false, true}) selection(reverse, armor);
        targets();
        support();
        rollback();
    }
}
