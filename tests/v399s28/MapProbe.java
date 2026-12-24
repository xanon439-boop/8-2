package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;

/** One ordinary AI vs static defenders. Use the DEX turn sweep for every destination. */
public final class MapProbe {
    private static boolean candidate;
    private static final Map<Integer, Integer> hits = new HashMap<>();
    private static final Map<Integer, Daily398t.Battle> battles = new HashMap<>();

    // TurnTiming.profileOut(10) fires once per side on each simulated combat day.
    static void hit() {
        Daily398t.Battle b = Daily398t.current.get();
        assert b != null && b.atk.turn == Game_Calendar.TURN_ID;
        Daily398t.Battle prior = battles.put(b.cell, b);
        assert prior == null || prior == b;
        int n = hits.getOrDefault(b.cell, 0);
        assert n < 6 && b.days == n / 2 + 1;
        hits.put(b.cell, n + 1);
    }

    private static Province cell(int id) {
        return CFG.game.getProvince(id);
    }

    // Each path joins consecutive IDs in both directions. 10, 11, 12, 40 and 41
    // are friendly at setup. 20-39 are hostile. Only occupation changes owner.
    private static void path(int... ids) {
        for (int i = 0; i < ids.length; i++) {
            int id = ids[i];
            CFG.game.cells.putIfAbsent(id, new Province(id >= 20 && id < 40 ? 2 : 1));
            if (i == 0) continue;
            connect(cell(ids[i - 1]), id);
            connect(cell(id), ids[i - 1]);
        }
    }

    private static void connect(Province p, int to) {
        for (int neighbor : p.neighbors) assert neighbor != to;
        p.neighbors = Arrays.copyOf(p.neighbors, p.neighbors.length + 1);
        p.neighbors[p.neighbors.length - 1] = to;
    }

    private static Division unit(int id) {
        Division d = ThreeDayCampaign.add(id, 10, 0, 0, 0);
        // Same ten full-strength infantry battalions, each at its release's cap.
        assert d.men == d.maximum() && d.stability == d.cap();
        assert Math.abs(d.stability - (candidate ? 60 : 88)) < 1e-7;
        return d;
    }

    private static void reset() {
        ThreeDayCampaign.setup();
        WarDiplomacyRules.dmz = 0;
        CFG.game.cells.clear();
    }

    private static void setup() {
        reset();
        path(40, 10, 20);
    }

    private static void crossingMap(int site, final String kind) {
        reset();
        CFG.game.cells.put(site, new Province(1) {
            boolean getIsCapital() { return kind.equals("Capital"); }
            int getLevelOfFort() { return kind.equals("Fort") ? 1 : 0; }
            int getLevelOfPort() { return kind.equals("Port") ? 1 : 0; }
        });
        path(41, 40, 10, 20);
        path(40, 11, 20);
        path(10, 11);
        path(20, 21);
    }

    private static String positions(State state) {
        StringJoiner result = new StringJoiner("|");
        for (Division d : state.divisions)
            result.add(String.format(Locale.ROOT, "%d@%d/%.3f", d.id, d.province, d.stability));
        return result.toString();
    }

    private static int destination(Division d) {
        // LandMarch packs destination + 1 in the low half of the route.
        return (int) d.marchTarget - 1;
    }

    private static String marches(State state) {
        StringJoiner result = new StringJoiner("|");
        for (Division d : state.divisions)
            if (d.marchTarget != 0) result.add(d.id + ">" + destination(d));
        return result.toString();
    }

    // Both units have pending routes across the initially empty province 40.
    // A unit still waiting to resume that route is not a permanent guard.
    private static void checkCrossing(String name, int t, List<Division> roster) {
        int guards = 0;
        Set<Integer> sectors = new HashSet<>();
        for (Division d : roster) {
            assert !d.moving && d.men > 0 && d.stability > 0;
            if (t == 1) {
                assert d.province == 40 && (destination(d) == 10 || destination(d) == 11);
                sectors.add(destination(d));
            } else {
                assert d.marchTarget == 0 && d.marchWait == 0 : name + " stalled at " + d.province;
                if (d.province == 40) guards++;
                else {
                    assert d.province == 10 || d.province == 11;
                    sectors.add(d.province);
                }
            }
        }
        int keep = candidate && t == 2 && !name.equals("crossPlain") ? 1 : 0;
        assert guards == keep && sectors.size() == (candidate ? 2 - keep : 1) : name;
    }

    private static String cells(Collection<Integer> ids) {
        StringJoiner result = new StringJoiner("|");
        for (int id : ids) result.add(Integer.toString(id));
        return result.toString();
    }

    private static void check(String name, int t, List<Division> roster, int days) {
        Division lead = roster.get(0);
        if (name.equals("mixed")) {
            int[] combatDays = candidate ? new int[]{3, 3, 1, 0, 0, 0} : new int[]{3, 3, 2, 0, 0, 0};
            assert days == combatDays[t - 1];
            assert cell(21).owner == 1 && cell(20).owner == (t >= 5 ? 1 : 2);
            if (t == 1 && candidate) assert cell(10).men > 0 && !lead.moving;
        } else if (name.equals("continue")) {
            Division defender = DivisionRuntime.state(2).divisions.get(0);
            if (!candidate) {
                assert days == (t <= 6 ? 3 : 0);
                assert defender.stability > 0 && defender.province == 20 && !Land397l.pending(defender);
                for (Division d : roster) {
                    assert d.moving == (t < 6) && d.province == 10 && d.stability > 0;
                }
            } else {
                assert days == (t <= 3 ? 3 : t == 4 ? 2 : 0);
                if (t >= 4) {
                    assert Land397l.pending(defender) == (t < 6);
                    assert defender.province == (t < 6 ? 20 : 30);
                    if (t <= 6) assert defender.stability == 0;
                }
                for (Division d : roster) {
                    assert d.moving == (t < 6) && d.province == (t >= 6 ? 20 : 10);
                    if (t <= 6) assert d.stability > 0 && d.stability < d.cap() / 5;
                }
            }
        } else assert days == 0 : name;
        if (name.startsWith("cross")) checkCrossing(name, t, roster);
        if (name.equals("rear")) {
            assert roster.get(1).province == 11 && roster.get(2).province == 12;
        } else if (name.equals("follow") && t == 1) {
            assert lead.province != 10 && roster.get(1).province == 10;
        } else if (name.equals("inflight")) {
            assert lead.province == 20;
        } else if (name.equals("invalid")) {
            assert cell(20).owner == 1 && cell(21).owner == 2 && cell(22).owner == 2;
        }
        if (name.equals("reinforce")) assert lead.province == (candidate && t == 1 ? 40 : 10);
        if (!candidate) return;
        if (name.equals("column")) {
            assert lead.province == 19 + t;
            // Base 4 and the consecutive advance modifier give costs of 4,5,6,7,8.
            assert Math.abs(lead.stability - (60 - 4 * t - t * (t - 1) / 2)) < 1e-7;
        }
        if (name.equals("split")) assert roster.get(1).province == (t == 1 ? 10 : 11);
        if (name.equals("flank") || name.equals("capital")) assert lead.province == 10;
        if (name.equals("drain")) {
            assert lead.province == (t < 4 ? 20 : 21);
            if (t == 1) assert Math.abs(lead.stability - 8.001) < 1e-7;
        }
        if (name.equals("threshold") || name.equals("rest")) {
            assert lead.province == (t < (name.equals("threshold") ? 2 : 4) ? 10 : 20);
        }
    }

    private static void play(String name, int turns) {
        State a = DivisionRuntime.state(1);
        List<Division> roster = new ArrayList<>(a.divisions);
        List<Integer> home = CFG.game.getCiv(1).territory();
        for (int t = 1; t <= turns; t++) {
            assert Game_Calendar.TURN_ID == 44 + t;
            List<Integer> before = CFG.game.getCiv(1).territory();
            String start = positions(a);
            List<Order> prior = new ArrayList<>(a.orders);
            LandMarch.resume(1, a);
            BattlePlans.aiCore(1);
            List<Order> orders = new ArrayList<>(a.orders);
            assert orders.containsAll(prior);
            BattlePlans.aiCore(1);
            assert a.orders.equals(orders) && PlanOrders.issuing398u() == null;

            StringJoiner routes = new StringJoiner("|");
            Map<Long, Integer> sent = new HashMap<>();
            Set<Integer> open = new TreeSet<>();
            int empty = 0, assault = 0, transfer = 0;
            for (Order o : orders) {
                Province p = cell(o.to);
                assert !o.divisions.isEmpty() && cell(o.from).owner == 1 && BattlePlans.adjacent(o.from, o.to);
                assert !WarDiplomacyRules.isDmzFor(1, o.to) && BattlePlans.land(o.to);
                assert p.owner == 1 || BattlePlans.enemy(1, o.to, -1);
                for (long id : o.divisions) {
                    Division d = DivisionModel.find(a, id);
                    Integer duplicate = sent.put(id, o.to);
                    assert duplicate == null && d.moving && d.province == o.from;
                    // The movement threshold applies to new orders, not ongoing combat.
                    if (candidate && !prior.contains(o)) assert d.stability > d.cap() / 5 : name + " " + start;
                    routes.add(id + "@" + o.from + ">" + o.to);
                    if (p.owner == 1) {
                        transfer++;
                        continue;
                    }
                    assert d.stability > 0;
                    if (p.men == 0) {
                        open.add(o.to);
                        empty++;
                    } else assault++;
                }
            }
            assert !candidate || empty == open.size() : name + " duplicate open target " + routes;
            if (name.equals("mixed") && t == 1) assert empty == 1 && assault == (candidate ? 4 : 5);
            for (Division d : a.divisions) assert sent.containsKey(d.id) == d.moving;

            hits.clear();
            battles.clear();
            ++Game_Calendar.TURN_ID;
            // The production sweep groups due orders by target, rotates jobs and
            // passes each group to TurnRecovery.resolveAnimated exactly once.
            DivisionCombat.advance();
            assert Daily398t.current.get() == null;
            int days = 0;
            for (Daily398t.Battle battle : battles.values()) {
                assert hits.get(battle.cell) == 2 * battle.days && battle.days <= 3;
                days += battle.days;
            }
            // Friendly moves recover organization in upkeep. Measure their cost before that.
            if (name.startsWith("cross")) {
                for (Division d : roster) {
                    if (sent.containsKey(d.id)) assert d.stability == (candidate ? 56 : 88);
                }
            }
            for (int c = 1; c <= 2; c++) {
                State s = DivisionRuntime.state(c);
                Land397l.maintain(c, s);
                DivisionModel.replenish(s, new DivisionRuntime.World(c));
            }

            List<Integer> owned = CFG.game.getCiv(1).territory();
            assert owned.containsAll(before) && owned.containsAll(open);
            assert a.divisions.equals(roster);
            for (Division d : roster) {
                assert cell(d.province).owner == 1 && DivisionModel.at(a, d.province).contains(d);
                Integer to = sent.get(d.id);
                if (to != null && owned.contains(to))
                    assert d.province == to && !d.moving : name + " failed move " + routes;
            }
            for (int id : owned) {
                int men = 0;
                for (Division d : roster) if (d.province == id) men += d.men;
                assert cell(id).men == men;
                if (!before.contains(id)) assert men > 0 && sent.containsValue(id);
            }
            check(name, t, roster, days);
            System.out.printf(Locale.ROOT, "s%d,%s,%d,%d,%d,%d,%d,%d,%d,%s,%s,%s,%s,%s,%s,%s%n",
                    candidate ? 28 : 27, name, t, Game_Calendar.TURN_ID, empty, assault, transfer, days,
                    owned.size() - home.size(), cells(open), cells(owned), start, routes, positions(a),
                    positions(DivisionRuntime.state(2)), marches(a));
        }
    }

    // A motorized reserve can reach 10 or 11 through 40 in one turn. This
    // order path must honor the same guard and assignment checks as a single leg.
    private static void motorized(String mode, int count) {
        crossingMap(41, mode);
        for (int i = 0; i < count; i++) ThreeDayCampaign.add(41, 0, 0, 8, 0);
        for (int i = 0; i < 8; i++) unit(20);
        State a = DivisionRuntime.state(1);
        Division first = a.divisions.get(0);
        boolean reserved = true;
        switch (mode) {
            case "Volunteer": first.volunteerFrom340 = 2; break;
            case "Ferry": first.ferryCoast = 41; break;
            case "Staged": first.staged180 = 1; break;
            case "Retreat": first.retreatTurn = Game_Calendar.TURN_ID; break;
            case "Route": first.retreatRoute162 = 1; break;
            case "Threshold": first.stability = first.cap() / 5; break;
            default: reserved = false;
        }
        String label = mode + " x" + count;
        int keep = mode.equals("Plain") ? 0 : 1;
        double start = first.stability;
        BattlePlans.aiCore(1);
        Map<Long, Integer> sent = new HashMap<>();
        Set<Integer> reached = new HashSet<>();
        for (Order o : a.orders) {
            assert o.from == 41 && !o.divisions.isEmpty() : label;
            if (o.to == 40) assert o.viaPlusOne == 0 : label;
            else {
                assert (o.to == 10 || o.to == 11) && o.viaPlusOne == 41 : label;
                reached.add(o.to);
            }
            for (long id : o.divisions) {
                Integer duplicate = sent.put(id, o.to);
                assert duplicate == null && (!reserved || id != first.id) : label;
            }
        }
        assert sent.size() == count - keep : label;
        // With four units, even a protected origin has a spare two-leg mover.
        if (count == 4) assert reached.size() == 2 - keep : label;
        ++Game_Calendar.TURN_ID;
        DivisionCombat.advance();
        assert a.orders.isEmpty() && a.divisions.size() == count : label;
        for (Division d : a.divisions) {
            int target = sent.getOrDefault(d.id, 41);
            assert !d.moving && d.province == target && DivisionModel.at(a, target).contains(d) : label;
            if (target == 41) {
                assert d.marchTarget == 0 && (!reserved || d == first) : label;
                assert d.stability == start : label;
            } else {
                assert d.stability == d.cap() - (target == 40 ? 4 : 8) : label;
            }
        }
    }

    private static Division underEquipped() {
        Division d = unit(10);
        d.equipment[0] *= .6;
        Equipment.commit(d);
        d.stability = d.cap();
        Equipment.ensure(1).equipmentStock[0] = 0;
        assert !ArmyStock399s20.ready(d);
        return d;
    }

    public static void main(String[] args) {
        candidate = args[0].equals("28");
        System.out.println("version,scenario,turn,settled,empty,assault,transfer,combatDays,gained,"
                + "openTargets,owned,start,routes,end,defenders,marches");

        setup();
        path(20, 21, 22, 23, 24);
        unit(10);
        play("column", 5);

        setup();
        path(20, 30);
        path(10, 21, 31);
        path(10, 22, 32);
        for (int i = 0; i < 3; i++) unit(10);
        play("fan", 2);

        setup();
        path(20, 30);
        path(10, 21, 31);
        for (int i = 0; i < 6; i++) unit(10);
        unit(20);
        play("mixed", 6);

        // Rear reserve must cover vacant 11 without pulling the guard out of 12.
        setup();
        path(20, 30);
        path(40, 11, 21);
        path(40, 12, 22);
        unit(10);
        unit(40);
        unit(12);
        unit(21);
        unit(21);
        for (int i = 0; i < 3; i++) unit(22);
        play("rear", 2);

        // The second unit moves into 10 as the first one leaves for an open target.
        setup();
        path(10, 21);
        unit(10);
        unit(40);
        play("follow", 2);

        // No fresh reserve. A second unit at 10 can fill 11 once 20 is friendly.
        setup();
        path(20, 30);
        path(10, 11, 21);
        unit(10);
        unit(10);
        unit(21);
        unit(21);
        play("split", 2);

        setup();
        path(10, 21);
        Division lead = unit(10);
        unit(10);
        unit(10);
        DivisionModel.order(DivisionRuntime.state(1), Collections.singletonList(lead.id),
                20, new DivisionRuntime.World(1));
        play("inflight", 1);

        setup();
        path(10, 21);
        unit(10);
        unit(20);
        play("flank", 2);

        setup();
        CFG.game.cells.put(10, new Province(1, 40, 20) {
            boolean getIsCapital() { return true; }
        });
        unit(10);
        play("capital", 2);

        setup();
        path(20, 21);
        unit(10).stability = 12.001;
        play("drain", 5);

        setup();
        unit(10).stability = 12;
        play("threshold", 2);

        setup();
        unit(10).stability = 0;
        play("rest", 4);

        // At exactly 20% the reserve cannot move to a friendly sector either.
        setup();
        unit(40).stability = 12;
        play("reinforce", 2);

        // Seed one valid order just above 20% of the new cap. All five units drop
        // below the movement threshold. Never reissue the order or force a win.
        setup();
        path(20, 30);
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Division d = unit(10);
            d.stability = 12.001;
            ids.add(d.id);
        }
        unit(20);
        DivisionModel.order(DivisionRuntime.state(1), ids, 20, new DivisionRuntime.World(1));
        play("continue", 8);

        setup();
        path(20, 21);
        underEquipped();
        play("shortKit", 2);

        // The same 10 points can be above one fifth of a reduced field cap.
        setup();
        Division reduced = underEquipped();
        reduced.stability = 10;
        assert (reduced.stability > reduced.cap() / 5) == candidate;
        play("reducedCap", 1);

        setup();
        path(10, 21);
        path(10, 22);
        WarDiplomacyRules.dmz = 21;
        CFG.game.cells.put(22, new Province(2, 10) {
            int getWasteland() { return 1; }
        });
        unit(10);
        unit(10);
        play("invalid", 2);

        for (String kind : new String[]{"Plain", "Capital", "Fort", "Port"}) {
            crossingMap(40, kind);
            unit(41);
            unit(41);
            for (int i = 0; i < 8; i++) unit(20);
            play("cross" + kind, 2);
        }

        if (candidate) {
            for (String mode : new String[]{"Plain", "Capital", "Fort", "Port", "Volunteer",
                    "Ferry", "Staged", "Retreat", "Route", "Threshold"})
                for (int count = 1; count <= 4; count++) motorized(mode, count);
        }
    }
}
