package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import static age.of.civilizations2.jakowski.lukasz.MapProbe.*;
import java.util.*;

/** Full turn settlement on a controlled dry map. Compile with both whole DEX exports. */
public final class PursuitProbe {
    private static int version;
    private static boolean modern() { return version == 32; }

    private static void start() {
        reset();
        TurnRecovery.resetSession();
        candidate = true;
        CFG.terrainTypesManager = null;
        path(40, 10, 20, 21, 22, 23, 24, 25, 26);
    }

    private static void order(Division d, int to) {
        DivisionModel.order(DivisionRuntime.state(1), Collections.singletonList(d.id), to,
                            new DivisionRuntime.World(1));
    }

    private static void step(boolean maintain) {
        ++Game_Calendar.TURN_ID;
        if (maintain) for (int c = 1; c <= 2; ++c) DivisionRuntime.maintainCountry(c);
        hits.clear();
        battles.clear();
        DivisionCombat.advance();
        assert Daily398t.current.get() == null && !TurnRecovery.deferredCombat();
    }

    private static void chase(int count, boolean split, int guards) {
        start();
        if (split) { path(20, 31, 32, 33); path(20, 34, 35, 36); }
        Division a = unit(10);
        List<Division> lost = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Division d = unit(20);
            d.stability = 0;
            d.lastCombat = 45;
            lost.add(d);
        }
        for (int i = 0; i < guards; i++) unit(21);
        for (int t = 1; t <= 7; ++t) {
            if (t <= 5 && a.stability > a.cap() * 0.2 && !a.moving && a.province != 24)
                order(a, a.province == 10 ? 20 : a.province + 1);
            step(true);
            int displaced = 0, zero = 0, main = 0, left = 0, right = 0;
            double total = 0;
            for (Division d : lost) {
                if (d.retreatTurn == Game_Calendar.TURN_ID) displaced++;
                if (d.stability == 0) zero++;
                if (d.province == 31) left++;
                else if (d.province == 34) right++;
                else main++;
                total += d.stability;
                assert d.stability >= 0 && d.stability <= d.cap() + 1e-6;
                if (t == 1 && modern()) {
                    assert Math.abs(d.stability - 14.0 / 3) < 1e-6;
                    assert Math.abs(d.rallyBudget + d.stability - 50) < 1e-6;
                }
                if (t == 2 && guards > 0 && modern()) {
                    assert d.province == 21 && d.lastCombat == 45 && d.retreatTurn == 46;
                }
            }
            assert main + left + right == count;
            if (t == 1 && split) {
                if (modern()) assert Math.max(main, Math.max(left, right)) - Math.min(main, Math.min(left, right)) <= 1;
                else if (count == 105) assert main == 91 && left == 7 && right == 7;
            }
            if (t == 2 && guards > 0) {
                assert CFG.game.getProvince(21).owner == 2;
                assert displaced == (modern() ? 0 : count);
            }
            if (!split && guards == 0 && t <= 5) {
                if (modern()) assert zero < count && a.province == 20;
                else assert zero == count && displaced == count;
            }
            System.out.printf(Locale.ROOT, "s%d,chase,%d,%d,%d,%d,%d,%d,%d,%d,%d,%.6f,%d,%d%n",
                    version, count, split ? 3 : 1, guards, t, a.province, main, left, right,
                    displaced, total / count, zero, CFG.game.getCiv(1).civGameData.frontlinePrisoners);
        }
    }

    private static void intercept(boolean player, boolean fast, boolean cover, boolean alternate) {
        start();
        CFG.game.player = player;
        path(40, 11, 21);
        path(10, 11);
        if (alternate) path(20, 31, 32);
        Division first = unit(10), next = fast ? ThreeDayCampaign.add(11, 0, 0, 8, 0) : unit(11);
        unit(11);
        Division d = unit(20);
        d.stability = 1;
        if (cover) for (int i = 0; i < 3; i++) unit(21);
        int before = d.men;
        order(first, 20);
        order(next, 21);
        step(false);
        Save_Civ_GameData a = CFG.game.getCiv(1).civGameData;
        Save_Civ_GameData b = CFG.game.getCiv(2).civGameData;
        boolean caught = modern() && fast && !cover && !alternate;
        System.out.printf(Locale.ROOT,"s%d,%s-%s-%s,1,%d,%d,1,%d,%d,%d,0,%d,%.6f,%d,%d%n",
                version, player ? "player" : "AI", fast ? "motor" : "infantry",
                alternate ? "escape" : cover ? "covered" : "intercept", alternate ? 2 : 1, cover ? 3 : 0,
                next.province, d.province == 31 || d.men == 0 ? 0 : 1, d.province == 31 ? 1 : 0,
                d.retreatTurn == 46 ? 1 : 0, d.stability, d.stability == 0 ? 1 : 0, a.frontlinePrisoners);
        assert first.province == 20 && CFG.game.getProvince(20).owner == 1;
        assert CFG.game.getProvince(21).owner == (cover ? 2 : 1);
        assert next.province == (cover ? 11 : 21);
        assert a.frontlinePrisoners == b.frontlineCaptured;
        assert d.men + b.frontlineCaptured > 0 && d.men + b.frontlineCaptured <= before;
        assert !Land397l.pending(d);
        if (caught) {
            assert d.men == 0 && d.equipment == null && a.frontlinePrisoners > 0;
            assert CFG.game.getProvince(22).men == 0;
        } else {
            assert d.men > 0 && a.frontlinePrisoners == 0;
            if (modern() && alternate) assert d.province == 31;
            else if (modern() && cover) assert d.province == 21;
            else if (!alternate && !cover) assert d.province == 22;
        }
    }

    public static void main(String[] args) {
        version = Integer.parseInt(args[0]);
        System.out.println("version,scenario,divisions,exits,guards,turn,attacker,main,left,right,withdrew,avgOrg,zero,captured");
        chase(36, false, 0);
        chase(36, false, 3);
        for (int n : new int[]{3, 21, 22, 60, 105, 180}) chase(n, true, 0);
        for (boolean human : new boolean[]{false, true}) {
            intercept(human, false, false, false);
            intercept(human, true, false, false);
            intercept(human, true, true, false);
            intercept(human, true, false, true);
        }
    }
}
