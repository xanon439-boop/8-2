package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.add;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.setup;

/** One AI evaluation and one settlement per turn. No industry or reserve manpower. */
public final class TurnProbe {
    private static Method blocked, commit, discard;
    private static boolean rollbackProbe;

    static void resolve(List<DivisionCombat.Job> jobs) {
        if (rollbackProbe) DivisionCombat.resolve(jobs, 20);
        else TurnRecovery.resolveAnimated(jobs, 20);
    }

    private static boolean paused(int civ, int to) throws Exception {
        return blocked != null && (Boolean) blocked.invoke(null, civ, to);
    }

    private static Division infantry(int cell) {
        return add(cell, 10, 0, 0, 0);
    }

    private static Daily398t.Battle advance(State a) throws Exception {
        return advance(a, false);
    }

    private static Daily398t.Battle advance(State a, boolean rollback) throws Exception {
        int now = ++Game_Calendar.TURN_ID;
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        for (Order o : DivisionModel.due(a, now)) {
            assert o.to == 20 && !o.divisions.isEmpty();
            jobs.add(new DivisionCombat.Job(1, o));
        }
        Daily398t.Battle battle;
        rollbackProbe = rollback;
        try {
            battle = ThreeDayCampaign.resolve(jobs);
        } finally {
            rollbackProbe = false;
        }
        if (battle != null) {
            assert battle.atk.turn == now && battle.atk.piercing == -2;
            assert battle.days >= 1 && battle.days <= 3;
        }
        // Only the rollback probe bypasses resolveAnimated. Discard a real
        // pending loss and check that a subsequent commit cannot publish it.
        if (rollback) {
            assert !paused(1, 20) : "uncommitted result visible";
            discard.invoke(null);
            commit.invoke(null);
        }
        return battle;
    }

    private static void replenish(int civ, State s) {
        Land397l.maintain(civ, s);
        DivisionModel.replenish(s, new DivisionRuntime.World(civ));
    }

    private static double kit(State s) {
        double total = 0;
        for (Division u : s.divisions)
            for (int slot = 0; slot < Equipment.SUPPLY; slot++) total += u.equipment[slot];
        return total;
    }

    private static void checkOrders(State a, List<Order> previous) {
        Set<Long> sent = new HashSet<>();
        for (Order o : a.orders) {
            assert o.to == 20 && !o.divisions.isEmpty();
            double threshold = previous.contains(o) ? .70 : .80;
            for (Long id : o.divisions) {
                Division u = DivisionModel.find(a, id);
                assert sent.add(id) && u.moving && u.province == o.from && u.stability > 0;
                double[] need = Equipment.mainRecipe(u.template, u.men);
                for (int slot = 0; slot < Equipment.SUPPLY; slot++)
                    assert u.equipment[slot] + 1e-7 >= threshold * need[slot] : "short slot " + slot;
            }
        }
    }

    private static void campaign(String version, String scenario) throws Exception {
        setup();
        boolean guard = scenario.equals("guard"), weak = scenario.equals("outnumbered");
        boolean aid = scenario.equals("reinforced");
        boolean empty = scenario.equals("unequipped"), tired = scenario.equals("exhausted");
        boolean depot = scenario.equals("depot"), guns = scenario.equals("artillery");
        boolean armor = scenario.equals("armor");
        if (guard) {
            CFG.game.cells.put(10, new Province(1, 20, 11, 40, 30));
            CFG.game.cells.put(30, new Province(2, 10));
            infantry(30);
        }
        State a = DivisionRuntime.state(1), b = DivisionRuntime.state(2);
        double[] stock = Equipment.ensure(1).equipmentStock;
        if (empty || depot) stock[0] = 0;
        boolean single = weak || guard || aid;
        for (int i = 0; i < (single ? 1 : 2); i++) {
            Division u = armor ? add(10 + i, 0, 0, 4, 4)
                    : guns ? add(10 + i, 9, 1, 0, 0) : infantry(10 + i);
            if (empty) {
                Arrays.fill(u.equipment, 0);
                Equipment.commit(u);
                assert u.gear == 0;
            }
            if (tired) u.stability = 0;
        }
        Division d = infantry(20);
        if (single) infantry(20);
        int first = 0, stop = 0, restart = 0, broke = 0, rear = 0, occupied = 0, eligible = 0;
        int full = 0, partial = 0, spent = 0, delivery = empty ? 50 : 0;
        int attacks = 0, orders = 0, combatDays = 0, reinforced = aid ? 55 : 0;
        double lostA = 0, lostD = 0;
        for (int turn = 45; turn <= (weak || guard ? 70 : 110); turn++) {
            assert Game_Calendar.TURN_ID == turn;
            if (turn == reinforced) {
                infantry(10);
                infantry(11);
                infantry(11);
            }
            List<Order> previous = new ArrayList<>(a.orders);
            if (CFG.game.getProvince(20).owner == 2) AiFront399s19.prepareAttack(1, a.divisions);
            if (guard || (empty && turn < delivery) || (tired && turn == 45)
                    || (depot && stop != 0 && turn < delivery)
                    || (blocked != null && (weak || turn < reinforced))) {
                assert a.orders.isEmpty() : scenario + " should hold on " + turn;
                for (Division u : a.divisions) assert !u.moving && (u.province == 10 || u.province == 11);
            }
            checkOrders(a, previous);
            assert a.orders.containsAll(previous);
            orders += a.orders.size() - previous.size();
            if (previous.isEmpty() && !a.orders.isEmpty()) {
                attacks++;
                if (first == 0) first = turn;
                else if (restart == 0) restart = turn;
            }
            double beforeA = kit(a), beforeD = kit(b), balance = stock[0];
            Daily398t.Battle battle = advance(a);
            int now = Game_Calendar.TURN_ID;
            assert now == turn + 1 && stock[0] == balance;
            double org = d.stability;
            if (battle != null) {
                combatDays += battle.days;
                double lossA = beforeA - kit(a), lossD = beforeD - kit(b);
                lostA += lossA;
                lostD += lossD;
                assert lossA > 0 && lossD > 0 && d.lastCombat == now;
                if (battle.days == 3) {
                    if (full++ == 0 && !guns && !armor && !aid) assert lossA / beforeA > lossD / beforeD;
                    if (!aid) assert lossA / beforeA > .06;
                } else {
                    partial++;
                    assert org == 0 || !Daily398t.hasReady(battle.frontA);
                }
                if (!a.orders.isEmpty()) assert !paused(1, 20) : "continuing attack treated as repulse";
                Division lead = a.divisions.get(0);
                if (weak && lead.stability == 0) {
                    assert a.orders.isEmpty() && !lead.moving;
                    if (spent == 0) spent = now;
                }
                if (stop == 0 && a.orders.isEmpty() && !Land397l.pending(d)) {
                    stop = now;
                    if (depot) {
                        assert stock[0] == 0 && lead.equipped() < .70 && lead.stability > 40;
                        delivery = now + 5;
                    }
                }
                if (broke == 0 && org == 0) {
                    assert Land397l.pending(d) && d.withdrawDue397l == now + 2;
                    broke = now;
                }
            }
            if (delivery == now) Equipment.add(1, 0, 10000);
            replenish(1, a);
            replenish(2, b);
            assert DivisionModel.find(b, d.id) == d && d.men > 0;
            if (battle != null || Land397l.pending(d)) assert d.stability == org;
            if (d.province == 21 && rear == 0) {
                assert !Land397l.pending(d) && d.retreatTurn == now && now == broke + 2;
                rear = now;
            }
            if (rear != 0 && now <= rear + 1) assert d.stability == 0;
            if (CFG.game.getProvince(20).owner == 1) {
                if (occupied == 0) occupied = now;
                assert a.orders.isEmpty();
                if (rear != 0 && DivisionRuntime.eligible(2, 21, 20).contains(d)) {
                    eligible = now;
                    break;
                }
            }
        }
        System.out.printf(Locale.ROOT, "s%s,%s,%d,%d,%d,%d,%d,%d,%.1f,%.1f,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",
                version, scenario, first, attacks, orders, full, partial, combatDays, lostA, lostD, stop,
                delivery, restart, spent, broke, rear, occupied, eligible, reinforced);
        if (weak || guard) {
            assert occupied == 0;
            if (guard || blocked != null) assert orders == 0 && combatDays == 0;
            else assert attacks >= 2 && spent > 0;
        } else if (aid) {
            assert combatDays > 0 && occupied > reinforced;
            if (blocked != null) assert first == reinforced;
        } else {
            assert first > 0 && full > 0 && lostA > lostD : scenario;
            assert broke > first && rear > broke && occupied > broke && eligible > rear + 1 : scenario;
            if (empty) assert first >= delivery && stock[0] < 10000;
            if (tired) assert first > 45;
            if (depot) assert stop > first && restart >= delivery && stock[0] < 10000;
            if (scenario.equals("infantry")) assert first == 45;
        }
    }

    private static State opening() {
        setup();
        infantry(10);
        infantry(11);
        infantry(20);
        State a = DivisionRuntime.state(1);
        AiFront399s19.prepareAttack(1, a.divisions);
        assert a.orders.size() == 2;
        return a;
    }

    private static void equipment() {
        State a = opening();
        Division u = a.divisions.get(0);
        DivisionCombat.Job job = new DivisionCombat.Job(1, a.orders.get(0));
        assert job.order.divisions.contains(u.id);
        double need = Equipment.mainRecipe(u.template, u.men)[0];
        assert need > 0;
        for (double amount : new double[]{.6999, .70, .7999, .80}) {
            u.equipment[0] = need * amount;
            Equipment.commit(u);
            assert ArmyStock399s20.ready(u) == (amount >= .80);
            assert ArmyStock399s20.continueAttack(job, a) == (amount >= .70);
        }
    }

    // Force a rout after AI orders are issued, before the live daily settlement.
    // Fresh reinforcements ensure that the cooldown, not readiness, prevents a retry.
    private static State repulse() throws Exception {
        return repulse(false);
    }

    private static State repulse(boolean rollback) throws Exception {
        State a = opening();
        for (Division d : a.divisions) d.stability = 1;
        Daily398t.Battle battle = advance(a, rollback);
        assert battle != null && battle.days == 1 && CFG.game.getProvince(20).owner == 2;
        assert a.orders.isEmpty() && DivisionRuntime.state(2).divisions.get(0).stability > 0;
        for (Division d : a.divisions) assert d.stability == 0 && !d.moving;
        assert paused(1, 20) == (blocked != null && !rollback);
        assert !paused(2, 20) && !paused(1, 21);
        infantry(10);
        infantry(11);
        return a;
    }

    @SuppressWarnings("unchecked")
    private static void issue(State a, BattlePlans.Plan plan, boolean allow) throws Exception {
        Field f = PlanOrders.class.getDeclaredField("source");
        f.setAccessible(true);
        ThreadLocal<BattlePlans.Plan> source = (ThreadLocal<BattlePlans.Plan>) f.get(null);
        assert source.get() == null;
        Division u = a.divisions.get(2);
        assert !u.moving && a.orders.isEmpty();
        try {
            source.set(plan);
            Order o = DivisionModel.order(a, Collections.singletonList(u.id), 20, new DivisionRuntime.World(1));
            assert allow && u.moving && a.orders.size() == 1 && o.to == 20 && o.divisions.contains(u.id);
        } catch (IllegalArgumentException rejected) {
            assert !allow && rejected.getMessage().contains("进攻受挫") : rejected;
            assert a.orders.isEmpty() && !u.moving;
        } finally {
            source.remove();
        }
    }

    private static void cooldown() throws Exception {
        State a = repulse();
        if (blocked != null) {
            for (int age = 0; age < 2; age++) {
                assert paused(1, 20) && Game_Calendar.TURN_ID == 46 + age;
                AiFront399s19.prepareAttack(1, a.divisions);
                assert a.orders.isEmpty();
                issue(a, null, false);
                BattlePlans.Plan temporary = new BattlePlans.Plan();
                temporary.id = 0;
                issue(a, temporary, false);
                assert advance(a) == null;
                replenish(1, a);
                replenish(2, DivisionRuntime.state(2));
            }
        }
        assert !paused(1, 20);
        AiFront399s19.prepareAttack(1, a.divisions);
        assert !a.orders.isEmpty() : "no retry after cooldown";
        Daily398t.Battle resumed = advance(a);
        assert resumed != null && resumed.days == 3 && !a.orders.isEmpty();
        assert !paused(1, 20);
        System.err.println("Forced rout on turn 46, retry on " + (Game_Calendar.TURN_ID - 1));
        if (blocked == null) return;
        // A lost lead division must not halt a battle sustained by the other origin.
        a = opening();
        a.divisions.get(0).stability = 1;
        Daily398t.Battle continued = advance(a);
        assert continued != null && continued.days == 3 && a.divisions.get(0).stability == 0;
        assert !a.orders.isEmpty() && !paused(1, 20);
        repulse(true);
        a = repulse();
        BattlePlans.Plan permanent = new BattlePlans.Plan();
        permanent.id = a.next();
        issue(a, permanent, true);
        assert paused(1, 20);
        DivisionRuntime.resetSession();
        assert !paused(1, 20);
        a = repulse();
        CFG.game.player = true;
        issue(a, null, true);
        assert !paused(1, 20);
        repulse();
        CFG.game.war = false;
        assert !paused(1, 20);
        CFG.game.war = true;
        assert !paused(1, 20);
        repulse();
        Province p = CFG.game.getProvince(20);
        int men = p.men;
        p.men = 0;
        assert !paused(1, 20);
        p.men = men;
        assert !paused(1, 20);
        System.err.println("Cooldown age 0/1, AI orders, plan IDs, reset, player, peace, vacated target and discard passed");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("27")) {
            Class<?> guard = Class.forName(TurnProbe.class.getPackage().getName() + ".OffensiveGuard399s27");
            blocked = guard.getMethod("blocked", int.class, int.class);
            commit = guard.getMethod("commit");
            discard = guard.getMethod("discard");
        }
        System.out.println("version,scenario,first,attacks,orders,full,partial,combatDays,kitLostA,kitLostD,"
                + "stop,delivery,restart,atkExhausted,broke,rear,occupied,eligible,reinforced");
        for (String scenario : new String[]{"infantry", "guard", "outnumbered", "unequipped",
                "exhausted", "depot", "artillery", "armor", "reinforced"})
            campaign(args[0], scenario);
        equipment();
        cooldown();
    }
}
