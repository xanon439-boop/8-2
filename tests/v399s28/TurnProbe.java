package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.add;
import static age.of.civilizations2.jakowski.lukasz.ThreeDayCampaign.setup;

public final class TurnProbe {
    private static boolean sustain;

    static void resolve(List<DivisionCombat.Job> jobs) {
        TurnRecovery.resolveAnimated(jobs, 20);
    }

    private static Division infantry(int cell) {
        return add(cell, 10, 0, 0, 0);
    }

    private static boolean defended() {
        return CFG.game.getProvince(20).owner == 2 && CFG.game.getProvince(20).men > 0;
    }

    private static void plan(State a) {
        List<Order> prior = new ArrayList<>(a.orders);
        AiFront399s19.prepareAttack(1, a.divisions);
        assert a.orders.containsAll(prior);
        Set<Long> sent = new HashSet<>();
        for (Order order : a.orders) {
            assert order.to == 20 && !order.divisions.isEmpty();
            for (Long id : order.divisions) {
                Division u = DivisionModel.find(a, id);
                assert sent.add(id) && u.moving && u.province == order.from && u.stability > 0;
                if (prior.contains(order)) continue;
                if (sustain) assert u.stability > u.cap() / 5.0 : "new move at or below 20%";
                if (!defended()) continue;
                double[] need = Equipment.mainRecipe(u.template, u.men);
                for (int i = 0; i < Equipment.SUPPLY; i++)
                    assert u.equipment[i] + 1e-7 >= .8 * need[i] : "under-equipped new attack";
            }
        }
    }

    private static Daily398t.Battle advance(State a) {
        int now = ++Game_Calendar.TURN_ID;
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        Map<Long, Order> before = new HashMap<>();
        for (Order order : DivisionModel.due(a, now)) {
            for (Long id : order.divisions) {
                Order duplicate = before.put(id, order);
                assert duplicate == null;
            }
            jobs.add(new DivisionCombat.Job(1, order));
        }
        // The shared hit counter requires one casualty pass per side per active day.
        Daily398t.Battle battle = ThreeDayCampaign.resolve(jobs);
        if (battle == null) return null;
        assert battle.atk.turn == now && battle.days >= 1 && battle.days <= 3;
        if (defended() && Daily398t.hasReady(battle.frontD)) {
            for (Long id : before.keySet()) {
                Division u = DivisionModel.find(a, id);
                Order order = before.get(id);
                boolean held = a.orders.contains(order) && order.divisions.contains(id);
                if (u == null || u.men <= 0 || u.stability <= 0) assert !held;
                else if (sustain) assert held && u.moving : "early stop on " + now;
            }
            if (!a.orders.isEmpty()) assert !OffensiveGuard399s27.blocked(1, 20);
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

    private static void campaign(String version, String scenario) {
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
        int full = 0, partial = 0, spent = 0, delivery = empty ? 50 : depot ? 55 : 0;
        int attacks = 0, orders = 0, combatDays = 0, reinforced = aid ? 55 : 0;
        double lostA = 0, lostD = 0;
        double org50 = -1, kit50 = -1;
        int held50 = -1;
        Division lead = a.divisions.get(0);
        double initialCap = lead.cap();
        if (sustain && !empty) assert initialCap == (armor ? 35 : guns ? 54 : 60) : initialCap;
        for (int turn = 45; turn <= 110; turn++) {
            assert Game_Calendar.TURN_ID == turn;
            if (turn == reinforced) {
                infantry(10);
                infantry(11);
                infantry(11);
            }
            int prior = a.orders.size();
            if (occupied == 0) plan(a);
            if (guard || weak || turn < reinforced || (empty && turn < delivery) || (tired && turn == 45))
                assert a.orders.isEmpty() : scenario + " should hold on " + turn;
            orders += a.orders.size() - prior;
            if (prior == 0 && !a.orders.isEmpty()) {
                attacks++;
                if (first == 0) first = turn;
                else if (restart == 0) restart = turn;
            }
            double beforeA = kit(a), beforeD = kit(b);
            Daily398t.Battle battle = advance(a);
            int now = Game_Calendar.TURN_ID;
            if (battle != null) {
                combatDays += battle.days;
                lostA += beforeA - kit(a);
                lostD += beforeD - kit(b);
                if (battle.days == 3) full++;
                else partial++;
                if (a.orders.isEmpty() && !Land397l.pending(d) && stop == 0) stop = now;
                if (spent == 0 && !Daily398t.hasReady(battle.frontA)) spent = now;
                if (broke == 0 && d.stability == 0) {
                    assert Land397l.pending(d) && d.withdrawDue397l == now + 2;
                    broke = now;
                }
            }
            if (depot && now == 50) {
                org50 = lead.stability;
                kit50 = lead.equipment[0] / Equipment.mainRecipe(lead.template, lead.men)[0];
                held50 = a.orders.size();
                assert stock[0] == 0;
                if (!sustain) assert kit50 < .70 && org50 > 40 && held50 == 0;
            }
            if (delivery == now) Equipment.add(1, 0, 10000);
            replenish(1, a);
            replenish(2, b);
            if (d.province == 21 && rear == 0) {
                assert d.retreatTurn == now && now == broke + 2;
                rear = now;
            }
            if (CFG.game.getProvince(20).owner == 1) {
                if (occupied == 0) occupied = now;
                assert a.orders.isEmpty();
                if (rear != 0 && DivisionRuntime.eligible(2, 21, 20).contains(d)) {
                    eligible = now;
                    break;
                }
            }
        }
        System.out.printf(Locale.ROOT, "s%s,%s,%d,%d,%d,%d,%d,%d,%.1f,%.1f,%d,%d,%d,%d,%d,%d,%d,%d,%d,%.2f,%.9f,%d,%.2f%n",
                version, scenario, first, attacks, orders, full, partial, combatDays, lostA, lostD, stop,
                delivery, restart, spent, broke, rear, occupied, eligible, reinforced, org50, kit50, held50, initialCap);
        if (guard || weak) {
            assert orders == 0 && combatDays == 0 && occupied == 0;
            return;
        }
        assert first > 0 && combatDays > 0 && lostA > 0 && lostD > 0 : scenario;
        assert occupied > first : scenario;
        if (!aid) assert broke > first && rear > broke && eligible > rear + 1;
        if (aid) assert first == reinforced;
        if (empty) assert first >= delivery;
        if (tired) assert first > 45;
        if (sustain && stop != 0) {
            assert spent > first && stop == spent;
            if (restart != 0) assert restart >= spent + 2;
        }
        if (depot) {
            assert first == 45;
            if (!sustain) assert stop == 50 && restart == delivery;
        }
    }

    private static void equip(Division d, double ratio) {
        d.equipment[0] = Equipment.mainRecipe(d.template, d.men)[0] * ratio;
        Equipment.commit(d);
    }

    private static void checkOpening(State a, Division u, Division v) {
        equip(u, .7999);
        equip(v, .7999);
        plan(a);
        assert a.orders.isEmpty();
        equip(u, .80);
        equip(v, .80);
        plan(a);
        assert a.orders.size() == 2;
    }

    private static void thresholds() {
        setup();
        Division u = infantry(10), v = infantry(11);
        infantry(20);
        State a = DivisionRuntime.state(1);
        checkOpening(a, u, v);
        DivisionCombat.Job job = new DivisionCombat.Job(1, a.orders.get(0));
        assert job.order.divisions.contains(u.id);
        for (double ratio : new double[]{0, .6999, .70, .7999, .80}) {
            equip(u, ratio);
            assert ArmyStock399s20.ready(u) == (ratio >= .80);
            assert ArmyStock399s20.continueAttack(job, a) == (sustain || ratio >= .70);
        }
        assert advance(a) != null && a.orders.size() == 2;
        CFG.game.player = true;
        for (Order order : new ArrayList<>(a.orders)) DivisionModel.cancelOrder(a, order.id);
        assert a.orders.isEmpty() && !u.moving && !v.moving && advance(a) == null;
    }

    // Normal wear may never cross 70% before the defenders break. Isolate that
    // decision after a real first turn, without forcing either side's organization.
    private static void shortage(String version) {
        setup();
        Division u = infantry(10), v = infantry(11), d = infantry(20);
        State a = DivisionRuntime.state(1), b = DivisionRuntime.state(2);
        Equipment.ensure(1).equipmentStock[0] = 0;
        plan(a);
        List<Order> original = new ArrayList<>(a.orders);
        assert original.size() == 2;
        Daily398t.Battle opening = advance(a);
        assert opening != null && opening.days == 3 && a.orders.containsAll(original);
        equip(u, .60);
        equip(v, .60);
        int days = 0;
        while (Game_Calendar.TURN_ID < 110) {
            replenish(1, a);
            replenish(2, b);
            plan(a);
            assert a.orders.equals(original);
            assert u.equipped() < .70 && v.equipped() < .70;
            Daily398t.Battle battle = advance(a);
            assert battle != null;
            days += battle.days;
            int now = Game_Calendar.TURN_ID;
            boolean spent = u.stability == 0 && v.stability == 0;
            if (!sustain || spent || d.stability == 0) {
                if (!sustain) assert now == 47 && u.stability > 0 && v.stability > 0
                        && d.stability > 0 && a.orders.isEmpty();
                else if (spent) assert a.orders.isEmpty();
                else assert Land397l.pending(d);
                System.err.printf(Locale.ROOT, "s%s shortage 60%% after opening: turn=%d daysAfterCut=%d "
                        + "orgA=%.2f/%.2f orgD=%.2f held=%d%n",
                        version, now, days, u.stability, v.stability, d.stability, a.orders.size());
                return;
            }
            assert a.orders.equals(original) && u.lastCombat == now && v.lastCombat == now;
        }
        throw new AssertionError("unresolved shortage battle");
    }

    private static void mixed(boolean zero) {
        setup();
        Division u = infantry(10), v = add(10, 9, 1, 0, 0);
        infantry(20);
        State a = DivisionRuntime.state(1);
        Order order = DivisionModel.order(a, Arrays.asList(u.id, v.id), 20, new DivisionRuntime.World(1));
        // Start both divisions above the movement limit before testing an ongoing battle.
        Daily398t.Battle opening = advance(a);
        assert opening != null && opening.days == 3 && u.lastCombat == 46 && v.lastCombat == 46;
        assert a.orders.size() == 1 && a.orders.get(0) == order && order.divisions.size() == 2;
        u.stability = 1;
        if (zero) {
            Arrays.fill(v.equipment, 0);
            Equipment.commit(v);
            assert v.gear == 0;
        }
        Daily398t.Battle battle = advance(a);
        assert battle != null && battle.days == 3 && u.stability == 0 && !u.moving && v.stability > 0;
        assert u.lastCombat == 47 && v.lastCombat == 47;
        if (zero && !sustain) {
            assert a.orders.isEmpty();
            return;
        }
        assert a.orders.size() == 1 && a.orders.get(0) == order;
        assert order.divisions.equals(Collections.singletonList(v.id)) && v.moving;
        v.stability = 1;
        battle = advance(a);
        assert battle != null && battle.days == 1 && v.stability == 0 && !v.moving;
        assert u.lastCombat == 47 && v.lastCombat == 48;
        assert a.orders.isEmpty() && OffensiveGuard399s27.blocked(1, 20);
        assert advance(a) == null && OffensiveGuard399s27.blocked(1, 20);
        assert advance(a) == null && !OffensiveGuard399s27.blocked(1, 20);
        Division x = infantry(10), y = infantry(11);
        checkOpening(a, x, y);
        assert advance(a) != null;
    }

    public static void main(String[] args) {
        sustain = args[0].equals("28");
        System.out.println("version,scenario,first,attacks,orders,full,partial,combatDays,kitLostA,kitLostD,"
                + "stop,delivery,restart,atkExhausted,broke,rear,occupied,eligible,reinforced,org50,kit50,held50,initialCap");
        for (String scenario : new String[]{"infantry", "guard", "outnumbered", "unequipped",
                "exhausted", "depot", "artillery", "armor", "reinforced"})
            campaign(args[0], scenario);
        shortage(args[0]);
        thresholds();
        mixed(false);
        mixed(true);
    }
}
