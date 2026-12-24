package age.of.civilizations2.jakowski.lukasz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.add;

public final class RetreatProbe {
    private static boolean immediate;
    private static State a, b;

    private static void reset(boolean player) {
        ThreeDayCampaign.setup();
        CFG.game.player = player;
        OffensiveGuard399s27.reset();
        TurnRecovery.resetSession();
        a = DivisionRuntime.state(1);
        b = DivisionRuntime.state(2);
    }

    private static Division infantry(int cell) {
        return add(cell, 10, 0, 0, 0);
    }

    private static Order order(Division u, int target) {
        return DivisionModel.order(a, Collections.singletonList(u.id), target, new DivisionRuntime.World(1));
    }

    // ThreeDayCampaign checks both casualty passes on each active day.
    // TurnProbe.resolve uses the DEX TurnRecovery.resolveAnimated checkpoint.
    private static Daily398t.Battle step() {
        int now = ++Game_Calendar.TURN_ID;
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        for (Order o : DivisionModel.due(a, now)) {
            assert o.to == 20;
            jobs.add(new DivisionCombat.Job(1, o));
        }
        assert !jobs.isEmpty();
        return ThreeDayCampaign.resolve(jobs);
    }

    private static void settled(Division d, int cell, int turn) {
        assert d.province == cell && d.men > 0 && d.retreatTurn == turn;
        assert !d.moving && !Land397l.pending(d) && d.withdrawTo397l == 0 && d.withdrawDue397l == 0;
        assert b.divisions.contains(d) && CFG.game.getCiv(1).civGameData.frontlinePrisoners == 0;
    }

    private static void fight(String scenario, boolean player) {
        reset(player);
        boolean low = scenario.equals("lowOrg");
        for (int i = 0; i < (low ? 1 : 2); ++i) {
            if (scenario.equals("armor")) add(10 + i, 0, 0, 4, 4);
            else if (scenario.equals("artillery")) add(10 + i, 9, 1, 0, 0);
            else infantry(10 + i);
        }
        Division lead = a.divisions.get(0), d = infantry(20);
        if (player || low) {
            for (Division u : a.divisions) order(u, 20);
        } else AiFront399s19.prepareAttack(1, a.divisions);
        assert a.orders.size() == a.divisions.size();
        int days = 0, broke = 0, rear = 0;
        double orgAtBreak = -1;
        while (Game_Calendar.TURN_ID < 65) {
            if (low && days == 3) {
                lead.stability = lead.cap() / 5 - 1;
                d.stability = 1;
            }
            Daily398t.Battle battle = step();
            int now = Game_Calendar.TURN_ID;
            if (broke == 0) {
                assert battle != null && battle.days >= 1 && battle.days <= 3;
                days += battle.days;
                if (d.stability == 0) {
                    broke = now;
                    orgAtBreak = lead.stability;
                    assert !Daily398t.hasReady(battle.allD) && Daily398t.hasReady(battle.allA);
                    assert immediate || Land397l.pending(d) && d.withdrawDue397l == now + 2;
                } else assert battle.days == 3 && d.province == 20 && !Land397l.pending(d);
            } else assert battle == null : "extra casualties during withdrawal";
            if (d.province == 21 && rear == 0) {
                settled(d, 21, now);
                rear = now;
            }
            if (CFG.game.getProvince(20).owner == 1) {
                assert rear == now && broke > 0 && a.orders.isEmpty();
                assert Land397l.contact(20, 2) == null && !OffensiveGuard399s27.blocked(1, 20);
                int men = 0;
                for (Division u : a.divisions) {
                    assert u.province == 20 && !u.moving && u.advanceStreak == 1;
                    men += u.men;
                }
                assert CFG.game.getProvince(20).men == men && CFG.game.getProvince(21).men == d.men;
                if (low) {
                    assert lead.stability > 0 && lead.stability < lead.cap() / 5;
                    for (double org : new double[]{lead.stability, lead.cap() / 5}) {
                        double saved = lead.stability;
                        lead.stability = org;
                        try {
                            order(lead, 10);
                            throw new AssertionError("new move at or below 20%");
                        } catch (IllegalArgumentException expected) {
                            assert !lead.moving && a.orders.isEmpty();
                        }
                        lead.stability = saved;
                    }
                }
                System.out.printf(Locale.ROOT, "s%d,%s,%s,%d,%d,%d,%d,%d,%d,%.9f,%.9f,%.9f%n",
                        immediate ? 31 : 30, player ? "player" : "AI", scenario, days, broke, rear,
                        now, men, d.men, orgAtBreak, lead.stability,
                        4 + 4 * lead.template.share(3) + 6 * lead.template.share(4));
                if (low) {
                    lead.stability = lead.cap() / 5 + .001;
                    order(lead, 10);
                    assert lead.moving && a.orders.size() == 1;
                }
                return;
            }
            assert !a.orders.isEmpty() && (!immediate || broke == 0);
            Land397l.maintain(2, b);
            if (broke == 0) {
                DivisionModel.replenish(a, new DivisionRuntime.World(1));
                DivisionModel.replenish(b, new DivisionRuntime.World(2));
                if (!player && !low) AiFront399s19.prepareAttack(1, a.divisions);
            }
        }
        throw new AssertionError("unresolved " + scenario);
    }

    private static void exhaustion(boolean player) {
        reset(player);
        Division u = infantry(10), d = infantry(20);
        order(u, 20);
        assert step().days == 3;
        u.stability = 1;
        assert step().days == 1;
        assert u.province == 10 && u.stability == 0 && !u.moving && a.orders.isEmpty();
        assert OffensiveGuard399s27.blocked(1, 20) == !player;
        assert d.province == 20 && d.stability > 0 && CFG.game.getProvince(20).owner == 2;
    }

    private static void forcedCost() {
        // Real combat sets routed organization to zero. A nonzero test value
        // here makes a missing or repeated movement charge observable.
        reset(false);
        Division d = infantry(20), old = infantry(20);
        Land397l.start(b, old, 21, 45);
        d.stability = 10;
        d.entrenchment = 5;
        d.exercising = d.marchAttack = true;
        LandMarch.target(d, 21);
        Land397l.forced(new DivisionCombat.Force(2, d), 21, 45);
        assert !d.exercising && !d.marchAttack && LandMarch.target(d) == 0;
        assert Land397l.pending(old) && b.withdrawalDue397l == 47;
        if (immediate) {
            settled(d, 21, 45);
            assert d.stability == 6;
        } else assert Land397l.pending(d) && d.stability == 10;
        Game_Calendar.TURN_ID = 47;
        Land397l.maintain(2, b);
        settled(d, 21, immediate ? 45 : 47);
        settled(old, 21, 47);
        assert d.entrenchment == 0 && d.stability == 6 && b.withdrawalDue397l == 0;
    }

    private static void encircled(boolean player) {
        reset(player);
        CFG.game.getProvince(20).neighbors = new int[]{10, 11};
        Division u = infantry(10), d = infantry(20);
        assert FrontlineRules.routes(2, 20).isEmpty();
        order(u, 20);
        d.stability = 1;
        Daily398t.Battle battle = step();
        assert battle.days == 1;
        int captured = battle.allD.get(0).captured;
        assert captured > 0 && d.men == 0 && !Land397l.pending(d);
        assert CFG.game.getCiv(1).civGameData.frontlinePrisoners == captured;
        assert CFG.game.getCiv(2).civGameData.frontlineCaptured == captured;
        assert u.province == 20 && CFG.game.getProvince(20).owner == 1;
    }

    private static void reserve(boolean player) {
        reset(player);
        Division u = infantry(10);
        for (int i = 0; i < 30; ++i) infantry(20);
        for (int i = 0; i < 8; ++i) order(infantry(10), 20);
        order(u, 20);
        Daily398t.Battle first = step();
        assert first.days == 3 && first.frontD.size() < first.allD.size();
        List<Division> fresh = new ArrayList<>();
        for (DivisionCombat.Force f : first.allD) {
            if (first.frontD.contains(f)) f.d.stability = 0;
            else fresh.add(f.d);
        }
        Daily398t.Battle second = step();
        assert second.days == 3 && Daily398t.hasReady(second.allD);
        assert !Daily398t.hasReady(first.frontD) : "original defenders still ready";
        boolean joined = false;
        for (DivisionCombat.Force f : second.frontD)
            if (fresh.contains(f.d) && f.d.lastCombat == 47 && f.d.stability > 0) joined = true;
        assert joined && u.moving && u.province == 10 && CFG.game.getProvince(20).owner == 2;
        assert Land397l.contact(20, 2) != null;
    }

    private static void withdraw(boolean legacy) {
        reset(true);
        Division u = infantry(10), d = infantry(20);
        order(u, 20);
        assert step().days == 3;
        DivisionMap.CombatBubble battle = Land397l.contact(20, 2);
        assert battle != null;
        if (legacy) {
            // Recreate the persisted fields of a pre-s31 forced withdrawal.
            d.withdrawFrom397l = 20;
            d.withdrawTo397l = 22;
            b.withdrawalDue397l = d.withdrawDue397l = 48;
        } else {
            CFG.game.viewer = CFG.game.getCiv(2);
            Land397l.withdraw(2, 20, 21, b, battle, Collections.singleton(d.id));
            CFG.game.viewer = null;
        }
        assert Land397l.pending(d) && d.withdrawDue397l == 48 && b.withdrawalDue397l == 48;
        d.stability = 0;
        assert step() == null;
        Land397l.maintain(2, b);
        assert d.province == 20 && Land397l.pending(d) && d.withdrawDue397l == 48;
        assert u.province == 10 && u.moving && CFG.game.getProvince(20).owner == 2;
        assert step() == null;
        settled(d, 21, 48);
        assert CFG.game.getProvince(20).owner == 1 && u.province == 20;
    }

    private static void nextTurnOrder(Division d) {
        ++Game_Calendar.TURN_ID;
        Land397l.maintain(2, b);
        settled(d, 22, 46);
        DivisionRuntime.World world = new DivisionRuntime.World(2);
        for (double org : new double[]{0, d.cap() / 5}) {
            d.stability = org;
            try {
                DivisionModel.order(b, Collections.singletonList(d.id), 23, world);
                throw new AssertionError("routed unit moved at or below 20%");
            } catch (IllegalArgumentException expected) {
                assert !d.moving && b.orders.isEmpty();
            }
        }
        d.stability = d.cap() / 5 + .001;
        DivisionModel.order(b, Collections.singletonList(d.id), 23, world);
        assert d.moving && b.orders.size() == 1;
    }

    // Compare the full turn against two separate checkpoints. Only the first
    // battle has a ready defender and may apply daily casualties.
    private static int twice(boolean player, boolean escape, int expectedMen) {
        reset(player);
        CFG.game.getProvince(11).neighbors = new int[]{10, 20, 21, 40};
        CFG.game.getProvince(21).neighbors = escape ? new int[]{11, 20, 22} : new int[]{11, 20};
        CFG.game.cells.put(22, new Province(2, 21, 23));
        CFG.game.cells.put(23, new Province(2, 22));
        Division first = infantry(10), next = infantry(11), d = infantry(20);
        infantry(11); // Garrison the other border while attacking 21.
        d.stability = 1;
        int fresh = next.men;
        Save_Civ_GameData attacker = CFG.game.getCiv(1).civGameData;
        Save_Civ_GameData defender = CFG.game.getCiv(2).civGameData;
        attacker.iManPower = 12345;
        defender.iManPower = 23456;
        Order one = order(first, 20), two = order(next, 21);
        ++Game_Calendar.TURN_ID;
        if (expectedMen == 0) {
            assert DivisionModel.due(a, 46).containsAll(a.orders) && a.orders.size() == 2;
            Daily398t.Battle battle = ThreeDayCampaign.resolve(
                    Collections.singletonList(new DivisionCombat.Job(1, one)));
            assert battle.days == 1 && first.province == 20 && d.stability == 0;
            settled(d, 21, 46);
            expectedMen = d.men;
            TurnRecovery.resolveAnimated(Collections.singletonList(new DivisionCombat.Job(1, two)), 21);
        } else {
            ThreeDayCampaign.hits = 0;
            DivisionCombat.advance();
        }
        assert ThreeDayCampaign.hits == 2 && Daily398t.current.get() == null;
        assert first.province == 20 && next.province == 21 && next.men == fresh;
        assert !first.moving && !next.moving && a.orders.isEmpty() && b.orders.isEmpty();
        assert CFG.game.getProvince(20).owner == 1 && CFG.game.getProvince(20).men == first.men;
        assert CFG.game.getProvince(21).owner == 1 && CFG.game.getProvince(21).men == next.men;
        assert !Land397l.pending(d) && b.withdrawalDue397l == 0;
        int prisoners = escape ? 0 : expectedMen;
        assert attacker.iManPower == 12345 && defender.iManPower == 23456;
        assert attacker.frontlinePrisoners == prisoners && defender.frontlineCaptured == prisoners;
        assert d.men + prisoners == expectedMen && CFG.game.getProvince(22).men == d.men;
        if (escape) {
            settled(d, 22, 46);
            assert d.stability == 0;
            nextTurnOrder(d);
        }
        return expectedMen;
    }

    public static void main(String[] args) {
        immediate = args[0].equals("31");
        System.out.println("version,mode,scenario,combatDays,broke,rear,occupied,menA,menD,"
                + "orgAtBreak,orgAfterAdvance,cost");
        for (boolean player : new boolean[]{false, true}) {
            for (String scenario : new String[]{"infantry", "artillery", "armor", "lowOrg"})
                fight(scenario, player);
            exhaustion(player);
            encircled(player);
            reserve(player);
            if (immediate) {
                for (boolean escape : new boolean[]{true, false}) {
                    int survivors = twice(player, escape, 0);
                    twice(player, escape, survivors);
                }
            }
        }
        forcedCost();
        withdraw(false);
        withdraw(true);
    }
}
