package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import static age.of.civilizations2.jakowski.lukasz.FrontWaveProbe.*;
import static age.of.civilizations2.jakowski.lukasz.PlayerOrderProbe.*;

/** Player orders on a fixed land grid. The DEX decides all routes, battles and occupation. */
public final class PlayerMomentumProbe {
    private static String version;
    private static int hits;

    // TurnTiming.profileOut(10) runs once per side on each day of land combat.
    static void hit() {
        Daily398t.Battle b = Daily398t.current.get();
        assert b != null && b.days >= 1 && b.days <= 3;
        hits++;
    }

    private static Province cell(int id) {
        return game.getProvince(id);
    }

    private static void connect(int from, int to) {
        game.cells.putIfAbsent(from, new Province(from < 20 ? 1 : 2));
        Province p = cell(from);
        p.neighbors = Arrays.copyOf(p.neighbors, p.neighbors.length + 1);
        p.neighbors[p.neighbors.length - 1] = to;
    }

    private static void link(int a, int b) {
        connect(a, b);
        connect(b, a);
    }

    // 7-9 are rear provinces. The front starts at 10-12, with goals 40-42.
    // Each column continues one extra province to catch overshoots.
    private static void grid(int width) {
        setup(false, 0, 0);
        SupplyNetwork.publishedGame = game;
        SupplyNetwork.published = new SupplyNetwork();
        game.cells.clear();
        plan.front.clear();
        for (int col = 0; col < width; col++) {
            plan.front.add(10 + col);
            plan.goals.add(40 + col);
            link(7 + col, 10 + col);
            for (int id = 10 + col; id <= 50 + col; id += 10) {
                if (id < 50) link(id, id + 10);
                if (col > 0) link(id - 1, id);
            }
        }
    }

    private static Division unit(int id, int battalions) {
        Division d = add(id, battalions, cell(id).owner == 1);
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.stability = d.cap();
        return d;
    }

    private static String positions(int country) {
        StringJoiner out = new StringJoiner("|");
        for (Division d : DivisionRuntime.state(country).divisions)
            out.add(String.format(Locale.ROOT, "%d@%d/%.3f", d.id, d.province, d.stability));
        return out.toString();
    }

    private static String cells(Collection<Integer> ids) {
        StringJoiner out = new StringJoiner("|");
        for (int id : ids) out.add(Integer.toString(id));
        return out.toString();
    }

    private static Order commands(String name, int t, List<Division> roster) {
        Division lead = roster.get(0);
        Order manual = null;
        if (t == 2) {
            switch (name) {
                case "stop": plan.enabled = false; break;
                case "paused": plan.pausedUnits = Collections.singleton(lead.id); break;
                case "dry": lead.supplies = 0; break;
                case "manual":
                    manual = DivisionModel.order(state, Collections.singleton(lead.id), 10,
                            new DivisionRuntime.World(1));
                    assert manual != null && manual.planSource < 0;
                    break;
            }
        }
        // Let both reserves reach the threatened province, then restore both
        // to the active roster on T5. The lead reaches its goal one turn earlier in s31.
        if (name.equals("spares")) {
            if (t == 3) plan.pausedUnits = new HashSet<>(Arrays.asList(roster.get(1).id, roster.get(2).id));
            if (t == 5) {
                for (Division guard : roster.subList(1, 3))
                    assert guard.province == 20 && guard.readyProvince398t == 20 && guard.readyPlan398t == plan.id;
                plan.pausedUnits = null;
            }
        }
        if (t == 5) {
            switch (name) {
                case "released":
                case "rearPause":
                    DivisionModel.State enemy = DivisionRuntime.state(2);
                    Order away = DivisionModel.order(enemy, Collections.singleton(enemy.divisions.get(0).id),
                            26, new DivisionRuntime.World(2));
                    assert away != null;
                    if (name.equals("rearPause"))
                        plan.pausedUnits = Collections.singleton(roster.get(1).id);
                    break;
                case "rearManual":
                    manual = DivisionModel.order(state, Collections.singleton(roster.get(1).id),
                            10, new DivisionRuntime.World(1));
                    assert manual != null && manual.planSource < 0;
                    break;
            }
        }
        return manual;
    }

    private static void play(String name, int turns) {
        boolean wide = name.startsWith("wide");
        grid(wide ? 3 : 1);
        Division lead = unit(10, 10);
        assert lead.cap() == 60;
        if (wide) {
            if (!name.equals("wideGap")) {
                unit(11, 10);
                unit(12, 10);
            }
            for (int i = 7; i <= 9; i++) unit(i, 10);
            if (name.equals("wideBattle")) unit(21, 1);
        }
        switch (name) {
            case "threshold": lead.stability = lead.cap() / 5; break;
            case "above": lead.stability = lead.cap() / 5 + .001; break;
            case "guarded": unit(20, 15); break;
            case "lowGuarded":
            case "lowNeighbor":
                lead.stability = lead.cap() / 5 + .001;
                unit(name.equals("lowGuarded") ? 20 : 30, 1);
                break;
            case "shortKit":
                lead.equipment[0] *= .35;
                Equipment.commit(lead);
                Equipment.ensure(1).equipmentStock[0] = 0;
                lead.stability = lead.cap();
                break;
            case "hidden":
                // The province reports no enemy, but another hostile country has a division here.
                lead.stability = lead.cap() / 5 + .001;
                game.cells.put(25, new Province(3));
                Division hostile = unit(25, 1);
                hostile.province = 20;
                cell(25).men = 0;
                assert cell(20).men == 0 && DivisionModel.at(DivisionRuntime.state(3), 20).contains(hostile);
                break;
            case "dmz": WarDiplomacyRules.dmz = 30; break;
            case "otherWar":
                link(10, 25);
                link(25, 40);
                cell(25).owner = 3;
                assert game.getCivsAtWar(1, 3);
                break;
            case "flank":
            case "relief":
            case "released":
            case "rearManual":
            case "rearPause":
            case "spares":
                link(20, 25);
                unit(25, 1);
                if (!name.equals("flank")) unit(7, 10);
                if (name.equals("spares")) unit(7, 10);
                if (name.equals("released") || name.equals("rearPause")) link(25, 26);
                break;
            case "preview":
            case "paired":
            case "pausedReserve":
                link(10, 25);
                unit(25, 1);
                Division guard = unit(7, 10);
                // Synthetic input for the paired-order preview. In "relief", an actual
                // capture has not yet updated readyProvince on the next decision.
                if (name.equals("preview")) {
                    lead.lastAdvanceTurn = Game_Calendar.TURN_ID;
                    lead.advanceStreak = 1;
                }
                if (name.equals("pausedReserve")) plan.pausedUnits = Collections.singleton(guard.id);
                break;
        }
        List<Division> roster = new ArrayList<>(state.divisions);
        List<Integer> goals = new ArrayList<>(plan.goals);
        for (int t = 1; t <= turns; t++) {
            assert Game_Calendar.TURN_ID == 44 + t;
            Order manual = commands(name, t, roster);
            String before = positions(1);
            List<Integer> own = game.getCiv(1).territory();
            int readyProvince = lead.readyProvince398t;
            double planning = lead.planning;
            List<Order> queued = new ArrayList<>(state.orders);
            // Calls BattlePlans.player twice and rejects duplicate orders, divisions and non-edges.
            issue();
            assert state.orders.containsAll(queued) && goals.equals(plan.goals);
            if (manual != null) assert manual.to == 10 && manual.planSource < 0;
            StringJoiner routes = new StringJoiner("|");
            Map<Long, Integer> sent = new HashMap<>();
            for (Order o : state.orders) {
                assert o.planSource == plan.id || queued.contains(o);
                assert cell(o.from).owner == 1 && o.to < 50 && o.to != 25;
                assert cell(o.to).owner == 1 || cell(o.to).owner == plan.enemy;
                assert !WarDiplomacyRules.isDmzFor(1, o.to);
                for (long id : o.divisions) {
                    Division d = DivisionModel.find(state, id);
                    if (!queued.contains(o)) assert d.stability > d.cap() / 5 : name + " " + before;
                    sent.put(id, o.to);
                    routes.add(id + "@" + o.from + ">" + o.to);
                }
            }

            hits = 0;
            ++Game_Calendar.TURN_ID;
            // PhaseSettlement.advance runs country upkeep before the combat sweep.
            // This calls Army398t.tick, Land397l.maintain and Army398t.allocate in order.
            for (int c = 1; c < game.getCivsSize(); c++) DivisionRuntime.maintainCountry(c);
            assert state.tick398t == Army398t.clock();
            String maintained = positions(1);
            DivisionCombat.advance();
            assert Daily398t.current.get() == null && hits % 2 == 0;
            for (Division d : roster) {
                Integer dest = sent.get(d.id);
                if (dest != null && cell(dest).owner == 1)
                    assert d.province == dest && !d.moving : name + " " + routes;
            }
            // PhaseSettlement.settleMarch queues the next leg before the next player turn.
            List<Order> outstanding = new ArrayList<>(state.orders);
            LandMarch.resume(1, state);
            assert state.orders.containsAll(outstanding);
            for (Order o : state.orders) {
                if (outstanding.contains(o)) continue;
                for (long id : o.divisions) {
                    Division d = DivisionModel.find(state, id);
                    assert d.stability > d.cap() / 5 : name + " resumed";
                }
            }
            List<Integer> owned = game.getCiv(1).territory();
            assert owned.containsAll(own) && state.divisions.equals(roster);
            for (Division d : roster) assert cell(d.province).owner == 1;
            for (int id : owned) {
                int men = 0;
                for (Division d : roster) if (d.province == id) men += d.men;
                assert cell(id).men == men;
                if (!own.contains(id)) assert men > 0 && sent.containsValue(id);
            }
            if (name.equals("otherWar")) assert cell(25).owner == 3;
            if (name.equals("released") || name.equals("rearPause")) {
                assert DivisionRuntime.state(2).divisions.get(0).province == (t < 5 ? 25 : 26);
                assert (cell(25).men > 0) == (t < 5);
            }
            if (name.equals("rearPause") && t >= 5)
                assert plan.pausedUnits.contains(roster.get(1).id);
            int held = 0;
            for (int goal : goals) if (cell(goal).owner == 1 && cell(goal).men > 0) held++;
            System.out.printf(Locale.ROOT, "s%s,%s,%d,%d,%s,%s,%s,%s,%s,%s,%s,%d,%d,%d,%.3f,%s%n",
                    version, name, t, Game_Calendar.TURN_ID, cells(plan.front), before, routes,
                    maintained, positions(1), positions(name.equals("hidden") ? 3 : 2), cells(owned), held, hits / 2,
                    readyProvince, planning, plan.status.replace(',', '，'));
        }
    }

    public static void main(String[] args) {
        version = args[0];
        System.out.println("version,scenario,turn,settled,front,start,orders,maintained,arrival,enemy,"
                + "owned,held,combatDays,readyProvince,planning,status");
        play("column", 6);
        play("threshold", 2);
        play("above", 4);
        play("manual", 2);
        for (String name : new String[] {"dry", "stop", "paused", "guarded", "dmz", "paired",
                "pausedReserve", "flank", "lowGuarded", "lowNeighbor", "shortKit", "hidden"}) play(name, 3);
        play("preview", 3);
        play("otherWar", 6);
        play("relief", 6);
        play("released", 8);
        play("rearPause", 8);
        play("rearManual", 6);
        play("spares", 8);
        play("wide", 6);
        play("wideGap", 8);
        play("wideBattle", 12);
    }
}
