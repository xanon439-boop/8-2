package age.of.civilizations2.jakowski.lukasz;

import java.util.*;

/** One AI pass and one resolve per target per turn. The map provides supplies but no production
 * or new recruits. Only replenish can issue replacement equipment from the country's stock. */
public final class ThreeDayCampaign {
    private static int hits;
    private static Daily398t.Battle battle;
    static final int[] dayOneMen = new int[2];
    static final double[] dayOnePressure = new double[2];

    // Each active day must enter casualties once for each side, in the same battle.
    static void hit() {
        Daily398t.Battle current = Daily398t.current.get();
        if (hits == 0) battle = current;
        assert current != null && current == battle && current.cell == 20;
        assert hits < 6 && current.days == 1 + hits / 2 : "unexpected daily settlement " + current.days;
        double pressure = LandWarfare399s14.scaleCurrentOrgPressure(1);
        assert pressure == LandWarfare399s14.scaleDefenderOrgPressure(1, hits % 2 == 1);
        if (hits < 2) {
            DivisionModel.Division d = (hits == 0 ? current.frontA : current.frontD).get(0).d;
            dayOneMen[hits] = d.men;
            // Full-strength single-division probes start at cap. Casualties lower this cap before pressure.
            dayOnePressure[hits] = d.cap() - d.stability;
        }
        hits++;
    }

    static void setup() {
        Game g = CFG.game = new Game();
        CFG.SPECTATOR_MODE = g.player = false;
        Game_Calendar.TURN_ID = 45;
        DivisionRuntime.game = IndustryRules.indexedGame = SupplyNetwork.publishedGame = g;
        SupplyNetwork.published = new SupplyNetwork();
        g.cells.put(10, new Province(1, 20, 11, 40));
        g.cells.put(11, new Province(1, 20, 10, 40));
        g.cells.put(40, new Province(1, 10, 11));
        g.cells.put(20, new Province(2, 10, 11, 21));
        g.cells.put(21, new Province(2, 20));
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        AiSupplyConfig399s13.reload();
        for (int c = 1; c <= 2; c++) Arrays.fill(Equipment.ensure(c).equipmentStock, 0, 5, 10000);
    }

    static DivisionModel.Division add(int cell, int infantry, int guns, int motor, int tanks) {
        int n = infantry + guns + motor + tanks;
        DivisionModel.Division d = PlayerOrderProbe.add(cell, n, false);
        int[] line = d.template.line;
        Arrays.fill(line, infantry, infantry + guns, 2);
        Arrays.fill(line, infantry + guns, n - tanks, 3);
        Arrays.fill(line, n - tanks, n, 4);
        CFG.game.getProvince(cell).men += d.maximum() - d.men;
        d.men = d.maximum();
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.stability = d.cap();
        return d;
    }

    private static double kit(DivisionModel.State state) {
        double total = 0;
        // Count all items issued to field units. Exclude carried supply and reserve stocks.
        for (DivisionModel.Division d : state.divisions)
            for (int slot = 0; slot < Equipment.SUPPLY; slot++) total += d.equipment[slot];
        return total;
    }

    private static int advance(DivisionModel.State a) {
        int turn = ++Game_Calendar.TURN_ID;
        List<DivisionCombat.Job> jobs = new ArrayList<>();
        for (DivisionModel.Order o : DivisionModel.due(a, turn)) {
            assert o.to == 20 && !o.divisions.isEmpty();
            jobs.add(new DivisionCombat.Job(1, o));
        }
        resolve(jobs);
        return hits / 2;
    }

    static Daily398t.Battle resolve(List<DivisionCombat.Job> jobs) {
        hits = 0;
        battle = null;
        if (!jobs.isEmpty()) DivisionCombat.resolve(jobs, 20);
        assert Daily398t.current.get() == null;
        assert hits == 0 || hits == 2 * battle.days;
        return battle;
    }

    private static void campaign(String version, String scenario) {
        setup();
        boolean guard = scenario.equals("guard");
        boolean outnumbered = guard || scenario.equals("outnumbered");
        if (guard) {
            CFG.game.cells.put(10, new Province(1, 20, 11, 40, 30));
            CFG.game.cells.put(30, new Province(2, 10));
            add(30, 10, 0, 0, 0);
        }
        boolean empty = scenario.equals("unequipped");
        boolean tired = scenario.equals("exhausted");
        boolean depot = scenario.equals("depot");
        boolean guns = scenario.equals("artillery");
        boolean armor = scenario.equals("armor");
        DivisionModel.State a = DivisionRuntime.state(1), b = DivisionRuntime.state(2);
        double[] stock = Equipment.ensure(1).equipmentStock;
        if (empty || depot) stock[0] = 0;
        for (int i = 0; i < (outnumbered ? 1 : 2); i++) {
            DivisionModel.Division unit = armor ? add(10 + i, 0, 0, 4, 4)
                    : add(10 + i, guns ? 9 : 10, guns ? 1 : 0, 0, 0);
            if (empty) {
                Arrays.fill(unit.equipment, 0);
                Equipment.commit(unit);
                assert unit.gear == 0;
            }
            if (tired) unit.stability = 0;
        }
        DivisionModel.Division d = add(20, 10, 0, 0, 0);
        if (outnumbered) add(20, 10, 0, 0, 0);
        int first = 0, stop = 0, restart = 0, broke = 0, rear = 0, occupied = 0, eligible = 0;
        int full = 0, partial = 0, spent = 0, delivery = empty ? 50 : 0;
        double firstA = 0, firstD = 0, minimum = 1, lostA = 0, lostD = 0;
        for (int turn = 45; turn <= (outnumbered ? 70 : 110); turn++) {
            boolean enemy = CFG.game.getProvince(20).owner == 2;
            int prior = a.orders.size();
            if (enemy) AiFront399s19.prepareAttack(1, a.divisions);
            if (guard || (empty && turn < delivery) || (tired && turn == 45)
                    || (depot && stop != 0 && turn < delivery)) {
                assert a.orders.isEmpty() : scenario + " should hold on " + turn;
                for (DivisionModel.Division u : a.divisions)
                    assert !u.moving && (u.province == 10 || u.province == 11);
            }
            Set<Long> sent = new HashSet<>();
            for (int i = 0; i < a.orders.size(); i++) {
                DivisionModel.Order order = a.orders.get(i);
                assert order.to == 20 && !order.divisions.isEmpty();
                for (Long id : order.divisions) {
                    DivisionModel.Division u = DivisionModel.find(a, id);
                    assert sent.add(id) && u.moving && u.province == order.from;
                    assert u.stability > 0;
                    double minimumKit = i >= prior ? .80 : .70;
                    double[] need = Equipment.mainRecipe(u.template, u.men);
                    for (int slot = 0; slot < Equipment.SUPPLY; slot++)
                        assert u.equipment[slot] + 1e-7 >= minimumKit * need[slot] : scenario + " slot " + slot;
                }
            }
            if (!sent.isEmpty()) {
                if (first == 0) first = turn;
                if (stop != 0 && restart == 0) restart = turn;
            }
            double beforeA = kit(a), beforeD = kit(b), stockBefore = stock[0];
            int days = advance(a);
            int now = Game_Calendar.TURN_ID;
            assert now == turn + 1 && stock[0] == stockBefore;
            double afterA = kit(a), afterD = kit(b), org = d.stability;
            if (days > 0) {
                assert battle.atk.turn == now && (battle.atk.piercing == -2) == version.equals("26");
                double wearA = 1 - afterA / beforeA, wearD = 1 - afterD / beforeD;
                lostA += beforeA - afterA;
                lostD += beforeD - afterD;
                assert wearA > 0 && wearD > 0 && d.lastCombat == now;
                if (days == 3) {
                    if (full++ == 0) {
                        firstA = wearA;
                        firstD = wearD;
                    }
                    minimum = Math.min(minimum, wearA);
                } else {
                    partial++;
                    assert org == 0 || !Daily398t.hasReady(battle.frontA) : "early end with both fronts ready";
                }
                DivisionModel.Division lead = a.divisions.get(0);
                if (outnumbered && lead.stability == 0) {
                    assert a.orders.isEmpty() && !lead.moving : "exhausted attack continued";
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
            Land397l.maintain(1, a);
            Land397l.maintain(2, b);
            DivisionModel.replenish(a, new DivisionRuntime.World(1));
            DivisionModel.replenish(b, new DivisionRuntime.World(2));
            assert DivisionModel.find(b, d.id) == d && d.men > 0;
            if (days > 0 || Land397l.pending(d)) assert d.stability == org;
            if (d.province == 21 && rear == 0) {
                assert !Land397l.pending(d) && d.retreatTurn == now && now == broke + 2;
                rear = now;
            }
            if (rear != 0 && now <= rear + 1) assert d.stability == 0 : "instant recovery";
            if (CFG.game.getProvince(20).owner == 1) {
                if (occupied == 0) occupied = now;
                assert a.orders.isEmpty();
                if (rear != 0 && DivisionRuntime.eligible(2, 21, 20).contains(d)) {
                    eligible = now;
                    break;
                }
            }
        }
        System.out.printf(Locale.ROOT, "s%s %-12s first=%d full=%d partial=%d firstWear=%.2f/%.2f%% "
                + "minAtk=%.2f%% kitLost=%.1f/%.1f stop=%d delivery=%d restart=%d "
                + "atkExhausted=%d broke=%d rear=%d occupied=%d eligible=%d%n",
                version, scenario, first, full, partial, firstA * 100, firstD * 100, full == 0 ? 0 : minimum * 100,
                lostA, lostD, stop, delivery, restart, spent, broke, rear, occupied, eligible);
        if (outnumbered) {
            if (guard) assert first == 0 && full + partial == 0;
            assert occupied == 0;
            return;
        }
        assert first > 0 && full > 0 && minimum > .06 && lostA > lostD : scenario;
        // Against stronger formations, defender casualties can account for a larger fraction of a smaller stock.
        if (!guns && !armor) assert firstA > firstD : scenario;
        if (!tired && !empty)
            assert broke > first && rear > broke && occupied > broke && eligible > rear + 1 : scenario;
        if (empty) assert first >= delivery && stock[0] < 10000;
        if (tired) assert first > 45;
        if (depot) assert stop > first && restart >= delivery && stock[0] < 10000;
    }

    public static void main(String[] args) {
        for (String scenario : new String[]{"infantry", "guard", "outnumbered", "unequipped",
                "exhausted", "depot", "artillery", "armor"})
            campaign(args[0], scenario);
    }
}
