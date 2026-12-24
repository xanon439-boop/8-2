package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import static age.of.civilizations2.jakowski.lukasz.MapProbe.*;
import static age.of.civilizations2.jakowski.lukasz.TimingProbe.*;

public final class CostProbe {
    public static void main(String[] args) {
        start();
        Division d = routed(21, 0);
        for (double scale : new double[]{1, .6, .35, 0}) {
            close(Rally399s32.credit(d, scale, 100), 4.8 * scale);
            close(Rally399s32.credit(d, scale, 0), 10 * scale);
        }
        d.stability = 3;
        close(Rally399s32.credit(d, 1, 96), 1.8);
        close(Rally399s32.credit(d, .6, 96), 0);
        d.stability = 9;
        close(Rally399s32.credit(d, 1, 96), 0);
        d.stability = 0;
        d.rallyBudget = 0;
        Rally399s32.record(new DivisionCombat.Force(2, d), 20, 21, 60);
        Rally399s32.finish();
        Rally399s32.finish();
        close(d.stability, 4.8);
        close(d.rallyBudget, 0);
        Division armor = ThreeDayCampaign.add(21, 0, 0, 0, 8);
        armor.stability = 0;
        close(Rally399s32.credit(armor, 1, 72), armor.cap() * .08);
        assert armor.cap() < d.cap();

        Division a = unit(10);
        double[] costs = {4, 7, 10, 13, 16, 16};
        for (int i = 0; i < costs.length; ++i) {
            a.stability = 60;
            close(DivisionManeuver.advanced(a, ++Game_Calendar.TURN_ID), costs[i]);
            close(a.stability, 60 - costs[i]);
            assert a.advanceStreak == Math.min(5, i + 1);
            String preview = DivisionManeuver.status(a);
            String expected = IndustryRules.fmt(costs[Math.min(i + 1, 5)]);
            assert preview.contains("再次进占基准消耗 " + expected + " 组织度") : preview;
        }
        CFG.terrainTypesManager.modifier = .25f;
        close(DivisionManeuver.advanced(a, ++Game_Calendar.TURN_ID), 8 * 1.25 + 8);
        Game_Calendar.TURN_ID += 2;
        close(DivisionManeuver.advanced(a, Game_Calendar.TURN_ID), 5);
        close(DivisionManeuver.advanced(a, ++Game_Calendar.TURN_ID), 5 * 1.25 + 2);
        double before = a.stability;
        MoveCost399s28.step(a, 20);
        close(before - a.stability, 5);
        a.stability = .3;
        close(DivisionManeuver.advanced(a, ++Game_Calendar.TURN_ID), .3);
        close(a.stability, 0);
        System.out.println("Supply, budget, late arrivals, cap, advance, reset, terrain and preview PASS");
    }
}
