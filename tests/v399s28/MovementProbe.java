package age.of.civilizations2.jakowski.lukasz;

import java.util.Arrays;
import java.util.Collections;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;

public final class MovementProbe {
    static final RuntimeException retry = new RuntimeException("retry after move");
    private static boolean failOnce;
    private static int hits, cases;
    private static State state;
    private static boolean restricted;

    static void profileOut(int phase) {
        if (phase == 10) ++hits;
        if (phase == 3 && failOnce) {
            failOnce = false;
            throw retry;
        }
    }

    private static void reset(boolean player) {
        ++cases;
        CFG.terrainTypesManager = null;
        ThreeDayCampaign.setup();
        CFG.game.player = player;
        OffensiveGuard399s27.reset();
        TurnRecovery.resetSession();
        state = DivisionRuntime.state(1);
    }

    private static Division unit(int province) {
        return ThreeDayCampaign.add(province, 10, 0, 0, 0);
    }

    private static Order order(int to, Long... ids) {
        return DivisionModel.order(state, Arrays.asList(ids), to, new DivisionRuntime.World(1));
    }

    private static void step() {
        ++Game_Calendar.TURN_ID;
        hits = 0;
        TurnRecovery.begin();
        TurnRecovery.combatSweep();
        assert Daily398t.current.get() == null;
        assert TurnRecovery.complete() && !TurnRecovery.deferredCombat();
    }

    private static Order engage(Division attacker) {
        Order battle = order(20, attacker.id);
        step();
        assert hits == 6 && battle.battleDays397k == 3 && attacker.moving;
        return battle;
    }

    private static void victory(boolean player) {
        reset(player);
        Division attacker = unit(10), defender = unit(20);
        Order battle = engage(attacker);
        attacker.stability = attacker.cap() / 5 - 1;
        defender.stability = 1;
        step();
        assert hits == 2 && battle.battleDays397k == 6;
        assert attacker.moving && attacker.stability > 0 && attacker.stability < attacker.cap() / 5;
        assert defender.stability == 0 && Land397l.pending(defender);
        double beforeAdvance = attacker.stability;
        // Forced retreat takes effect after a delay. The winner is still
        // completing its original order, even on days without casualties.
        for (int i = 0; i < 3 && attacker.moving; ++i) {
            Land397l.maintain(2, DivisionRuntime.state(2));
            step();
            assert hits == 0;
        }
        assert defender.province == 21 && !Land397l.pending(defender);
        assert attacker.province == 20 && CFG.game.getProvince(20).owner == 1;
        assert !attacker.moving && state.orders.isEmpty();
        assert attacker.stability > 0 && attacker.stability < attacker.cap() / 5;
        checkOrg(attacker, beforeAdvance - (restricted ? 4 : 6));
        boolean refused = false;
        try {
            order(10, attacker.id);
        } catch (IllegalArgumentException expected) {
            refused = true;
        }
        assert refused == restricted : "new order after capture, org = " + attacker.stability;
        assert attacker.moving != refused && state.orders.isEmpty() == refused;
        if (refused) {
            attacker.stability = attacker.cap() / 5 + .001;
            order(10, attacker.id);
            assert attacker.moving && state.orders.size() == 1;
        }
    }

    private static void exhaustion(boolean player) {
        reset(player);
        Division attacker = unit(10);
        unit(20);
        engage(attacker);
        attacker.stability = 1;
        step();
        assert hits == 2 && attacker.stability == 0 && !attacker.moving;
        assert attacker.province == 10 && CFG.game.getProvince(20).owner == 2 && state.orders.isEmpty();
        assert OffensiveGuard399s27.blocked(1, 20) == !player;
    }

    private static void reinforcement(boolean player) {
        reset(player);
        Division front = unit(10), support = unit(10), reserve = unit(11);
        unit(20);
        Order battle = order(20, front.id, support.id);
        step();
        assert hits == 6 && battle.battleDays397k == 3 && front.moving && support.moving;
        order(20, reserve.id);
        // Same target, different orders. Only the committed division qualifies.
        front.stability = front.cap() / 5 - 1;
        support.stability = support.cap() / 5 - 1;
        reserve.stability = 12;
        step();
        assert hits == 6 && battle.battleDays397k == 6 && front.moving && support.moving;
        assert front.stability < front.cap() / 5 && support.stability < support.cap() / 5;
        assert state.orders.contains(battle) && state.orders.size() == (restricted ? 1 : 2);
        if (restricted) {
            assert !reserve.moving && reserve.province == 11 && reserve.stability == 12;
            assert reserve.lastCombat != Game_Calendar.TURN_ID;
        } else {
            assert reserve.moving && reserve.lastCombat == Game_Calendar.TURN_ID;
        }
    }

    private static void queued(boolean player, int to, boolean allLow) {
        reset(player);
        Division first = unit(10), second = unit(10);
        boolean attack = to == 20;
        // Keep the eligible attacker fighting through day three, so we can
        // inspect the IDs that survived filtering in the original order.
        if (attack) ThreeDayCampaign.add(20, 5, 0, 0, 0);
        Order pending = order(to, first.id, second.id);
        assert first.moving && second.moving && pending.battleDays397k == 0;
        if (restricted) assert first.cap() == 60 && second.cap() == 60;
        first.stability = 12;
        second.stability = allLow ? 11.99 : 12.001;
        int men = first.men;
        step();
        assert pending.combatReceiptTurn == Game_Calendar.TURN_ID + 1;
        assert !pending.combatSuspended && !OffensiveGuard399s27.blocked(1, 20);
        if (restricted) {
            assert !first.moving && first.province == 10 && first.men == men && first.stability == 12;
            if (allLow) {
                assert !second.moving && second.province == 10 && second.stability == 11.99;
                assert hits == 0 && state.orders.isEmpty() && pending.battleDays397k == 0;
                // Restoring readiness must not replay canceled work.
                first.stability = second.stability = 12.001;
                step();
                assert hits == 0 && state.orders.isEmpty() && first.province == 10 && second.province == 10;
                return;
            }
            assert pending.divisions.equals(Collections.singletonList(second.id));
        }
        if (attack) {
            assert hits == 6 && pending.battleDays397k == 3 && state.orders.contains(pending);
            assert second.moving && second.lastCombat == Game_Calendar.TURN_ID;
            if (!restricted) assert first.moving && first.lastCombat == Game_Calendar.TURN_ID;
        } else {
            assert hits == 0 && state.orders.isEmpty() && !second.moving && second.province == to;
            if (restricted) checkOrg(second, 8.001);
            else assert !first.moving && first.province == to;
        }
    }

    private static void checkOrg(Division d, double expected) {
        assert Math.abs(d.stability - expected) < 1e-7
                : "cell " + d.province + " expected org " + expected + ", got " + d.stability;
    }

    private static Division understrength(int cell) {
        Division d = unit(cell);
        int before = d.men;
        d.men /= 2;
        CFG.game.getProvince(cell).men -= before - d.men;
        return d;
    }

    private static void differentCaps(boolean player, boolean damaged) {
        reset(player);
        Division full = unit(10);
        Division lower = damaged ? understrength(10) : ThreeDayCampaign.add(10, 0, 0, 4, 4);
        assert lower.cap() < full.cap();
        Order pending = order(40, full.id, lower.id);
        // At the same 12 points, the smaller cap makes the second division eligible.
        full.stability = lower.stability = 12;
        if (restricted) assert lower.stability > lower.cap() / 5;
        step();
        assert !full.moving && !lower.moving && state.orders.isEmpty();
        assert lower.province == 40 && full.province == (restricted ? 10 : 40);
        if (restricted) assert pending.divisions.equals(Collections.singletonList(lower.id));
        checkOrg(full, 12);
        checkOrg(lower, restricted ? 8 : 12);
    }

    private static void friendly(boolean player, int terrain, int cost) {
        reset(player);
        CFG.terrainTypesManager = new TerrainTypesManager();
        CFG.game.getProvince(40).terrain = terrain;
        Division d = unit(10);
        d.stability = 12.001;
        order(40, d.id);
        checkOrg(d, 12.001);
        step();
        assert d.province == 40 && !d.moving && state.orders.isEmpty();
        double remaining = restricted ? 12.001 - cost : 12.001;
        checkOrg(d, remaining);
        TurnRecovery.combatSweep();
        checkOrg(d, remaining);
        assert TurnRecovery.complete();
    }

    private static void retrySettlement(boolean player) {
        reset(player);
        Division d = unit(10);
        d.stability = 40;
        order(40, d.id);
        // Fail immediately after resolve. The checkpoint must roll back
        // the first charge before the second attempt commits the move.
        failOnce = true;
        step();
        assert !failOnce && d.province == 40 && !d.moving && state.orders.isEmpty();
        checkOrg(d, restricted ? 36 : 40);
    }

    private static void retreat(boolean player) {
        reset(player);
        CFG.terrainTypesManager = new TerrainTypesManager();
        CFG.game.getProvince(40).terrain = 1;
        Division d = unit(10);
        d.stability = 10;
        Land397l.forced(new DivisionCombat.Force(1, d), 40, Game_Calendar.TURN_ID);
        assert Land397l.pending(d);
        checkOrg(d, 10);
        Game_Calendar.TURN_ID = d.withdrawDue397l;
        Land397l.maintain(1, state);
        assert d.province == 40 && !Land397l.pending(d);
        checkOrg(d, restricted ? 5 : 10);
    }

    private static void noMove(boolean player, boolean cancel) {
        reset(player);
        Division d = unit(10);
        d.stability = 40;
        Order pending = order(40, d.id);
        if (cancel) DivisionModel.cancelOrder(state, pending.id);
        else CFG.game.getProvince(10).neighbors = new int[]{11, 20};
        step();
        assert state.orders.isEmpty() && !d.moving && d.province == 10;
        checkOrg(d, 40);
    }

    private static void via(boolean player, double margin, boolean discount) {
        reset(player);
        CFG.terrainTypesManager = new TerrainTypesManager();
        CFG.game.getProvince(10).neighbors = new int[]{11, 20};
        CFG.game.getProvince(40).neighbors = new int[]{11};
        CFG.game.getProvince(11).terrain = 1;
        CFG.game.getProvince(40).terrain = discount ? 2 : 0;
        Division a = ThreeDayCampaign.add(10, 0, 0, 8, 0);
        Division b = ThreeDayCampaign.add(10, 0, 0, 8, 0);
        a.stability = 40;
        double org = b.cap() / 5 + 5 + margin;
        b.stability = org;
        Order march = order(40, a.id, b.id);
        assert march.viaPlusOne == 12;
        // A separate order to the same destination travels only the last leg.
        Division direct = unit(11);
        direct.stability = 12.001;
        order(40, direct.id);
        step();
        assert direct.province == 40 && !direct.moving;
        int lastLeg = discount ? 3 : 4;
        checkOrg(direct, restricted ? 12.001 - lastLeg : 12.001);
        boolean stop = restricted && margin <= 0;
        int cost = restricted ? 5 + (stop ? 0 : lastLeg) : 0;
        assert state.orders.isEmpty() && !a.moving && !b.moving;
        assert a.province == (stop ? 11 : 40) && a.province == b.province;
        checkOrg(a, 40 - cost);
        checkOrg(b, org - cost);
    }

    private static void captures(boolean player, int motor, int tanks) {
        reset(player);
        CFG.terrainTypesManager = new TerrainTypesManager();
        CFG.game.getProvince(20).terrain = 1;
        CFG.game.getProvince(21).terrain = 2;
        Division d = ThreeDayCampaign.add(10, 8 - motor - tanks, 0, motor, tanks);
        double start = d.stability;
        double base = (restricted ? 4 : 6) + 4 * d.template.share(3) + 6 * d.template.share(4);
        double first = base * (restricted ? 1.25 : 1);
        double second = base * 1.25 * (restricted ? .75 : 1);
        order(20, d.id);
        step();
        assert d.province == 20 && d.advanceStreak == 1 && !d.moving && hits == 0;
        checkOrg(d, start - first);
        order(21, d.id);
        step();
        assert d.province == 21 && d.advanceStreak == 2 && !d.moving && hits == 0;
        checkOrg(d, start - first - second);
    }

    private static void rail(boolean player, double org, int terrain, int expectedStop, double remaining) {
        rail(player, org, terrain, expectedStop, remaining, false);
    }

    private static void rail(boolean player, double org, int terrain, int expectedStop,
                             double remaining, boolean damaged) {
        reset(player);
        CFG.game.getProvince(10).saveProvinceData.rail361 = new int[]{11, 1};
        CFG.game.getProvince(11).saveProvinceData.rail361 = new int[]{10, 1, 40, 1};
        CFG.game.getProvince(40).saveProvinceData.rail361 = new int[]{11, 1};
        if (terrain != 0) {
            CFG.terrainTypesManager = new TerrainTypesManager();
            CFG.game.getProvince(11).terrain = terrain;
        }
        Division d = damaged ? understrength(10) : unit(10);
        d.stability = org;
        boolean eligible = !restricted || org > d.cap() / 5;
        assert Rail398t.available(1, d) == eligible;
        double expected = restricted ? remaining : Math.min(org, d.cap() * .35);
        Rail398t.Request preview = new Rail398t.Request(1, 40, state, Collections.singleton(d.id));
        if (!eligible) assert preview.ways.isEmpty();
        else {
            assert preview.ways.containsKey(d.id);
            assert Math.abs(preview.minOrg - expected) < 1e-7 && preview.maxOrg == preview.minOrg;
        }
        checkOrg(d, org);
        // A route can already exist when organization drops or a save is loaded.
        d.rail398t = Rail398t.path(10, 40, Rail398t.routes(1, 40, Collections.singleton(10)));
        assert Arrays.equals(d.rail398t, new int[]{10, 11, 40});
        Rail398t.advance(1, state);
        int stop = restricted ? expectedStop : 40;
        assert d.province == stop && d.rail398t == null : "rail stop " + d.province + ", expected " + stop;
        checkOrg(d, expected);
        ++Game_Calendar.TURN_ID;
        Rail398t.advance(1, state);
        assert d.province == stop;
        checkOrg(d, expected);
        d.stability = d.cap() / 5 + .001;
        assert Rail398t.available(1, d);
    }

    public static void main(String[] args) {
        restricted = args[0].equals("28");
        for (boolean player : new boolean[]{false, true}) {
            cases = 0;
            System.out.print("s" + args[0] + (player ? " player " : " AI "));
            victory(player);
            exhaustion(player);
            reinforcement(player);
            for (boolean allLow : new boolean[]{false, true}) {
                queued(player, 40, allLow);
                queued(player, 20, allLow);
            }
            differentCaps(player, false);
            differentCaps(player, true);
            friendly(player, 1, 5);
            friendly(player, 2, 3);
            friendly(player, 3, 0);
            noMove(player, true);
            noMove(player, false);
            retrySettlement(player);
            retreat(player);
            via(player, 0, true);
            via(player, .001, true);
            via(player, 1, false);
            captures(player, 0, 0);
            captures(player, 4, 4);
            captures(player, 4, 0);
            rail(player, 12, 0, 10, 12);
            rail(player, 12.001, 0, 11, 8.001);
            rail(player, 16, 0, 11, 12);
            rail(player, 16.001, 0, 40, 8.001);
            rail(player, 20, 0, 40, 12);
            rail(player, 40, 0, 40, 32);
            rail(player, 17, 1, 11, 12);
            rail(player, 15.001, 2, 40, 8.001);
            rail(player, 12, 0, 11, 8, true);
            rail(player, 14, 0, 40, 6, true);
            System.out.println(cases + " cases passed, post-capture move " + (restricted ? "blocked" : "allowed")
                    + ", rail at 16 stops at " + (restricted ? 11 : 40));
        }
    }
}
