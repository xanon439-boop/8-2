package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.MapProbe.*;

public final class TimingProbe {
    static void close(double a, double b) { assert Math.abs(a - b) < 1e-6 : a + " vs " + b; }

    static void start() {
        reset();
        TurnRecovery.resetSession();
        candidate = true;
        path(40, 10, 20, 21, 22, 23);
        CFG.terrainTypesManager = new TerrainTypesManager();
    }

    static Division routed(int id, double org) {
        Division d = unit(id);
        d.retreatTurn = 45;
        d.rallyBudget = 50;
        d.stability = org;
        return d;
    }

    static void elapsed(double terrain, int day, double expected) {
        start();
        CFG.terrainTypesManager.modifier = (float) terrain;
        Division d = routed(21, 0);
        DivisionCombat.Force f = new DivisionCombat.Force(2, d);
        Rally399s32.record(f, 20, 21, Rally399s32.battleHours(day));
        assert Rally399s32.at(d, 2, 21) != null;
        assert Rally399s32.at(d, 1, 21) == null && Rally399s32.at(d, 2, 22) == null;
        Rally399s32.finish();
        Rally399s32.finish();
        close(d.stability, expected);
        close(d.rallyBudget, 50 - expected);
        assert !Organization399s28.ready(d);
    }

    static void collapse(boolean escape) {
        start();
        if (!escape) CFG.game.getProvince(20).neighbors = new int[]{10};
        Division guard = unit(20), column = routed(20, 4);
        guard.stability = 13;
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 6; i++) ids.add(ThreeDayCampaign.add(10, 0, 0, 4, 4).id);
        Division attacker = DivisionRuntime.state(1).divisions.get(0);
        DivisionModel.order(DivisionRuntime.state(1), ids,
                            20, new DivisionRuntime.World(1));
        hits.clear();
        battles.clear();
        Game_Calendar.TURN_ID++;
        DivisionCombat.advance();
        assert attacker.province == 20 && CFG.game.getProvince(20).owner == 1 : "guard=" + guard.stability + " column=" + column.stability;
        assert column.lastCombat != Game_Calendar.TURN_ID;
        if (escape) {
            assert guard.province == 21 && column.province == 21 && column.men > 0;
            close(column.stability, battles.get(20).days == 1 ? 3 : 0);
        } else {
            assert column.men == 0 && guard.men == 0;
            assert CFG.game.getCiv(1).civGameData.frontlinePrisoners > 10000;
        }
    }

    public static void main(String[] args) {
        start();
        Division infantry = routed(21, 0), motor = ThreeDayCampaign.add(21, 0, 0, 8, 0);
        Division mixed = ThreeDayCampaign.add(21, 1, 0, 7, 0);
        Division armor = ThreeDayCampaign.add(21, 0, 0, 4, 4);
        close(Rally399s32.hours(infantry, 22), 48);
        close(Rally399s32.hours(motor, 22), 16);
        close(Rally399s32.hours(mixed, 22), 48);
        close(Rally399s32.hours(armor, 22), 24);
        close(Rally399s32.rate(infantry, 0), 0);
        close(Rally399s32.rate(infantry, .35), 3.5);
        close(Rally399s32.rate(infantry, .6), 6);
        close(Rally399s32.rate(infantry, 1), 10);
        infantry.stability = 13;
        close(Rally399s32.rate(infantry, 1), 6);
        infantry.stability = 15;
        close(Rally399s32.rate(infantry, 1), 5);
        infantry.stability = 0;
        Rally399s32.record(new DivisionCombat.Force(2, infantry), 20, 21, 0);
        ++Game_Calendar.TURN_ID;
        Rally399s32.finish();
        close(infantry.stability, 0);
        elapsed(0, 0, 14.0 / 3);
        elapsed(0, 1, 3);
        elapsed(.25, 1, 5.0 / 3);
        elapsed(0, 2, 0);
        elapsed(0, 3, 0);
        collapse(true);
        collapse(false);
        System.out.println("Timing, supply, terrain, repeated settlement, losing the guard and no exit PASS");
    }
}
