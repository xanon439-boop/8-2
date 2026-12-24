package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionCombat.CombatEstimate;
import age.of.civilizations2.jakowski.lukasz.DivisionCombat.Force;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.add;

/** Independent one-division examples, followed by the native forecast entry points. */
public final class ExchangeProbe {
    private static void near(double actual, double expected) {
        assert Math.abs(actual - expected) < 1e-7 : actual + " expected " + expected;
    }

    private static void curves() {
        near(LandExchange399s26.hits(0, 10), 0);
        near(LandExchange399s26.hits(3, 20), .03);
        near(LandExchange399s26.hits(1000, 0), 40);
        near(LandExchange399s26.hits(1000, 500), 25);
        near(LandExchange399s26.hits(1000, 1000), 10);
        near(LandExchange399s26.hits(1000, 2000), 10);
        near(LandExchange399s26.protection(0, 0), 0);
        near(LandExchange399s26.protection(100, 49.99), 1);
        near(LandExchange399s26.protection(100, 50), .7);
        near(LandExchange399s26.protection(100, 75), .4);
        near(LandExchange399s26.protection(100, 100), 0);
    }

    private static List<Force> front(int civ, Division d) {
        return Collections.singletonList(new Force(civ, d));
    }

    private static double neutral(Division d, boolean attack) {
        return ArmyStats399s26.loadedPower(d, attack) / d.men;
    }

    private static CombatEstimate exchange(Division attacker, Division defender) {
        List<Force> a = front(1, attacker), d = front(2, defender);
        double attack = neutral(attacker, true), defense = neutral(defender, false);
        CombatEstimate raw = LandExchange399s26.estimate(a, d, 20, attack, defense, 70);
        CombatEstimate nativeEstimate = DivisionCombat.widthEstimate(a, d, 20, attack, defense, 70);
        assert raw != null && raw.aLoss == nativeEstimate.aLoss && raw.dLoss == nativeEstimate.dLoss;
        near(nativeEstimate.aPressure, raw.aPressure);
        near(nativeEstimate.dPressure, raw.dPressure);
        return raw;
    }

    private static void checkFront(double landed, double die, double hp, int men, double pressure, int loss) {
        near(pressure, Math.min(55, landed * die * .053 * 2.5));
        near(loss, Math.min(men / 10, Math.round(landed * .09 * .7 * 4 * men / hp)));
    }

    private static void formations() {
        ThreeDayCampaign.setup();
        Division foot = add(10, 10, 0, 0, 0), target = add(20, 10, 0, 0, 0);
        Division armor = add(10, 0, 0, 4, 4), armoredTarget = add(20, 0, 0, 4, 4);
        ArmyStats399s26 profile = new ArmyStats399s26();
        profile.read(foot);
        near(profile.hp, 250);
        near(profile.breakthrough, 20);
        near(profile.defense, 200);
        near(profile.soft, 30);
        near(profile.hard, 5);
        profile.read(armor);
        near(profile.hp, 118);
        near(profile.hardness, .5);
        near(profile.armor, 42);
        near(profile.piercing, 43);
        CombatEstimate plain = exchange(foot, target);
        // 30 fire vs 20 breakthrough gives two blocked and one unblocked shot.
        // All three shots are blocked by 200 defense in the reverse direction.
        checkFront(72 * .6, 2.5, 250, foot.men, plain.aPressure, plain.aLoss);
        checkFront(72 * .3, 2.5, 250, target.men, plain.dPressure, plain.dLoss);

        CombatEstimate mixed = exchange(armor, target);
        // 50% hard target, unpierced, all shots blocked. Armor returns 88 soft attack.
        checkFront(72 * .175 * .5, 2.5, 118, armor.men, mixed.aPressure, mixed.aLoss);
        checkFront(72 * .88, 3.5, 250, target.men, mixed.dPressure, mixed.dLoss);
        CombatEstimate duel = exchange(armor, armoredTarget);
        // 88 soft, 58 hard against another 50% hard front. Piercing exceeds armor.
        checkFront(72 * .73, 2.5, 118, armor.men, duel.aPressure, duel.aLoss);
        checkFront(72 * .73, 2.5, 118, armoredTarget.men, duel.dPressure, duel.dLoss);

        foot.equipment[0] *= .5;
        Equipment.commit(foot);
        profile.read(foot);
        near(profile.soft, 15);
        near(profile.hp, 250);
        CombatEstimate shortKit = exchange(foot, target);
        near(shortKit.dPressure, plain.dPressure / 2);
        assert shortKit.dLoss < plain.dLoss && shortKit.aPressure > plain.aPressure;
        System.out.printf(Locale.ROOT, "s26 pressure A/D infantry=%.3f/%.3f armor=%.3f/%.3f "
                + "halfKit=%.3f/%.3f armoredDuel=%.3f/%.3f%n", plain.aPressure, plain.dPressure,
                mixed.aPressure, mixed.dPressure, shortKit.aPressure, shortKit.dPressure,
                duel.aPressure, duel.dPressure);
    }

    private static void forecast(List<Force> a, List<Force> d, CombatEstimate estimate,
                                 CombatPreview399q preview) {
        double outgoing = LandBalance399s20.predicted(estimate.dPressure, true)
                * (1 + DivisionCombat.pursuit(a));
        assert preview.attackers == 1 && preview.defenders == 1;
        near(preview.attackPressure, .6 * outgoing);
        near(preview.defensePressure, .6 * estimate.aPressure);
        near(BattleAssessment.percent(a, d, 20, 0, 0), preview.attackerPercent);
        double ratio = outgoing / Math.max(.01, estimate.aPressure)
                * Math.max(1, DivisionAi.green(a)) / Math.max(1, DivisionAi.green(d));
        near(DivisionAi.organizationRatio(1, a, 20), Math.min(6, ratio));
    }

    // Submit exactly one order so each side's measured loss has an unambiguous recipient.
    private static void opening(String scenario) {
        ThreeDayCampaign.setup();
        // Unequal native multipliers expose dropped or swapped modifiers in any of the three paths.
        CFG.gameAction = new Game_Action() {
            float turnMoves_MoveCurrentArmy_Attack_DefensiveModifiers(int n) { return .83f; }
            float turnMoves_MoveCurrentArmy_Attack_OffensiveModifiers(int n) { return 1.15f; }
        };
        boolean sea = scenario.equals("sea");
        boolean ordinary = scenario.equals("foot") || scenario.equals("armor") || scenario.equals("duel");
        if (sea) {
            CFG.game.cells.put(10, new Province(1, 20, 11, 40) {
                boolean getSeaProvince() { return true; }
            });
        }
        if (scenario.equals("disabled")) WarfareNavalConfig399s14.landEnabled = false;
        Division attacker = scenario.equals("foot") ? add(10, 10, 0, 0, 0) : add(10, 0, 0, 4, 4);
        Division defender = scenario.equals("duel") ? add(20, 0, 0, 4, 4) : add(20, 10, 0, 0, 0);
        if (scenario.equals("legacy")) defender.template.legacyMen = defender.men;
        if (scenario.equals("staged")) attacker.staged180 = 1;
        List<Force> a = front(1, attacker), d = front(2, defender);
        assert LandExchange399s26.enabled(a, d, 20) == ordinary : scenario;
        DivisionModel.Order order = new DivisionModel.Order();
        order.id = DivisionRuntime.state(1).next();
        order.from = 10;
        order.to = 20;
        order.created = Game_Calendar.TURN_ID - 1;
        order.divisions.add(attacker.id);
        attacker.moving = true;
        DivisionRuntime.state(1).orders.add(order);

        CombatPreview399q preview = CombatPreview399q.planned(a, d, 20);
        double[] modifiers = BattleAssessment.nativeModifiers399c(a, 20);
        near(modifiers[0], .83f);
        near(modifiers[1], 1.15f);
        double attack = modifiers[0] * DivisionCombat.strength(a, true, 20) / attacker.men;
        double defense = modifiers[1] * DivisionCombat.strength(d, false, 20) / defender.men;
        int width = CombatWidth.battleWidth(a, 20);
        CombatEstimate raw = LandExchange399s26.estimate(a, d, 20, attack, defense, width);
        assert (raw != null) == ordinary;
        CombatEstimate estimate = DivisionCombat.widthEstimate(a, d, 20, attack, defense, width);
        assert estimate != null && estimate.aLoss > 0 && estimate.dLoss > 0;
        if (ordinary) forecast(a, d, raw, preview);

        int menA = attacker.men, menD = defender.men;
        if (ordinary) assert attacker.stability == attacker.cap() && defender.stability == defender.cap();
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        jobs.add(new DivisionCombat.Job(1, order));
        Daily398t.Battle battle = ThreeDayCampaign.resolve(jobs);
        assert battle != null && battle.days == 3 : scenario;
        assert battle.atk.landing == sea && (battle.atk.piercing == -2) == ordinary : scenario;
        int lossA = menA - ThreeDayCampaign.dayOneMen[0], lossD = menD - ThreeDayCampaign.dayOneMen[1];
        double pressureA = ThreeDayCampaign.dayOnePressure[0], pressureD = ThreeDayCampaign.dayOnePressure[1];
        assert lossA > 0 && lossD > 0;
        if (ordinary) {
            near(pressureA, preview.defensePressure / 3);
            near(pressureD, preview.attackPressure / 3);
            assert lossA == Rules397k.loss(estimate.aLoss) / 3 : scenario;
            assert lossD == Rules397k.loss(estimate.dLoss) / 3 : scenario;
        }
        System.out.printf(Locale.ROOT, "s26 %-8s exchange=%b day1MenLost=%d/%d pressure=%.4f/%.4f preview=%.3f%%%n",
                scenario, ordinary, lossA, lossD, pressureA, pressureD, preview.attackerPercent);
    }

    public static void main(String[] args) {
        curves();
        formations();
        for (String scenario : new String[]{"foot", "armor", "duel", "legacy", "staged", "sea", "disabled"})
            opening(scenario);
    }
}
