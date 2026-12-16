package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Division;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.Order;
import age.of.civilizations2.jakowski.lukasz.DivisionModel.State;

/** Static enemy on 20 faces two friendly sectors, 10 and 11. 40 and 41 are rear areas. */
public final class FillProbe {
    private static int version, hits;
    private static State army;
    private static String scenario;

    static void hit() {
        Daily398t.Battle b = Daily398t.current.get();
        assert b != null && b.cell == 20 && b.days == hits / 2 + 1 && hits < 6 : scenario;
        hits++;
    }

    private static Division add(int cell) {
        return ThreeDayCampaign.add(cell, 10, 0, 0, 0);
    }

    private static void setup(String name, String site) {
        scenario = name;
        ThreeDayCampaign.setup();
        WarDiplomacyRules.lostVP = name.startsWith("fallback") ? 0 : .5;
        army = DivisionRuntime.state(1);
        CFG.game.cells.put(40, new Province(1, 10, 11, 41) {
            boolean getIsCapital() { return site.equals("capital"); }
            int getLevelOfPort() { return site.equals("port") ? 2 : 0; }
            int getLevelOfFort() { return site.equals("fort") ? 1 : 0; }
        });
        CFG.game.cells.put(41, new Province(1, 40));
        if (!name.equals("plan")) for (int i = 0; i < 8; i++) add(20);
        int capital = CFG.game.getCiv(1).getCapitalProvinceID();
        assert Army333.value(1, 40, capital) == (site.equals("capital") ? 100 : site.equals("port") ? 6 : 0);
    }

    private static String positions() {
        StringJoiner positions = new StringJoiner("|");
        for (Division d : army.divisions)
            positions.add(String.format(Locale.ROOT, "%d@%d/%.3f", d.id, d.province, d.stability));
        return positions.toString();
    }

    private static void play(int turns) {
        List<Division> roster = new ArrayList<>(army.divisions);
        for (int t = 1; t <= turns; t++) {
            String start = positions();
            List<Order> prior = new ArrayList<>(army.orders);
            LandMarch.resume(1, army);
            BattlePlans.aiCore(1);
            if (CFG.game.player) BattlePlans.player(1);
            List<Order> orders = new ArrayList<>(army.orders);
            BattlePlans.aiCore(1);
            if (CFG.game.player) BattlePlans.player(1);
            assert orders.equals(army.orders) && orders.containsAll(prior) : scenario;
            assert PlanOrders.issuing398u() == null;
            StringJoiner routes = new StringJoiner("|");
            Map<Long, Integer> sent = new HashMap<>();
            for (Order o : orders) {
                if (scenario.startsWith("motor") && o.from == 41 && o.to != 40) assert o.viaPlusOne == 41;
                else assert BattlePlans.adjacent(o.from, o.to);
                assert !o.divisions.isEmpty();
                for (long id : o.divisions) {
                    Division d = DivisionModel.find(army, id);
                    assert d != null && d.province == o.from && d.moving;
                    assert prior.contains(o) || d.stability > d.cap() / 5 : scenario;
                    Integer duplicate = sent.put(id, o.to);
                    assert duplicate == null : scenario;
                    routes.add(id + "@" + o.from + ">" + o.to);
                }
            }
            for (Division d : roster) assert d.moving == sent.containsKey(d.id) : scenario;
            if (scenario.equals("combat")) {
                assert prior.size() == 1 && prior.get(0).to == 20;
                for (int i = 0; i < 5; i++) {
                    long id = roster.get(i).id;
                    assert prior.get(0).divisions.contains(id) && sent.get(id) == 20;
                }
            }
            if (scenario.equals("plan")) {
                assert orders.size() == 1 && orders.get(0).planSource == army.battlePlans.get(0).id;
            }
            hits = 0;
            ++Game_Calendar.TURN_ID;
            DivisionCombat.advance();
            // Measure movement costs before upkeep restores organization.
            if (scenario.startsWith("motor") && t == 1) {
                for (Division d : roster) {
                    int legs = d.province == 41 ? 0 : d.province == 40 ? 1 : 2;
                    assert d.stability == d.cap() - 4 * legs : scenario;
                }
            }
            if (scenario.equals("combat")) assert army.orders.size() == 1;
            assert hits % 2 == 0 && Daily398t.current.get() == null;
            for (int c = 1; c <= 2; c++) {
                State state = DivisionRuntime.state(c);
                Land397l.maintain(c, state);
                DivisionModel.replenish(state, new DivisionRuntime.World(c));
            }
            assert roster.equals(army.divisions);
            if (!scenario.equals("combat")) assert army.orders.isEmpty();
            for (int id : CFG.game.getCiv(1).territory()) {
                int men = 0;
                for (Division d : roster) if (d.province == id) men += d.men;
                assert CFG.game.getProvince(id).men == men : scenario;
            }
            StringJoiner marches = new StringJoiner("|");
            for (Division d : roster) {
                assert DivisionModel.at(army, d.province).contains(d);
                if (d.marchTarget != 0L) marches.add(d.id + ">" + ((int)d.marchTarget - 1));
                Integer to = sent.get(d.id);
                if (to != null && to != 20) assert !d.moving && d.province == to : scenario;
            }
            System.out.printf(Locale.ROOT, "s%d,%s,%d,%s,%s,%s,%s,%d,%d,%d,%d,%d%n",
                    version, scenario, t, start, routes, positions(), marches, hits / 2,
                    DivisionModel.at(army, 10).size(), DivisionModel.at(army, 11).size(),
                    DivisionModel.at(army, 40).size(), DivisionModel.at(army, 41).size());
        }
    }

    public static void main(String[] args) {
        version = Integer.parseInt(args[0]);
        System.out.println("version,scenario,turn,start,routes,end,marches,combatDays,left,right,hub,rear");
        for (String site : new String[]{"plain", "capital", "port", "fort"}) {
            setup(site, site);
            add(40);
            play(1);

            setup("cross-" + site, site);
            add(41);
            add(41);
            play(3);

            setup("last-" + site, site);
            add(10);
            play(1);

            setup("depth-" + site, site);
            add(10);
            add(40);
            play(1);

            setup("extra-" + site, site);
            add(10);
            add(11);
            add(40);
            play(1);
        }

        // Four divisions and no lost victory points activate the fallback
        // garrison pass. Three tired neighbors cannot replace the last guard.
        setup("fallback-last", "capital");
        add(10);
        for (int i = 0; i < 3; i++) add(11).stability = 12;
        play(1);

        setup("fallback-fill", "capital");
        add(10);
        add(40);
        add(41).stability = 12;
        add(41).stability = 12;
        play(1);

        setup("split-threat", "capital");
        CFG.game.getProvince(11).neighbors = new int[]{10, 40, 21};
        CFG.game.getProvince(20).neighbors = new int[]{10, 21};
        CFG.game.getProvince(21).neighbors = new int[]{11, 20};
        add(21);
        add(10);
        add(40);
        play(1);

        for (double org : new double[]{11.999, 12, 12.001}) {
            setup("org-" + org, "capital");
            add(40).stability = org;
            play(1);
        }

        setup("inbound", "capital");
        add(10);
        DivisionModel.order(army, Collections.singletonList(add(41).id), 40, new DivisionRuntime.World(1));
        play(1);

        // The left sector is already receiving one division. Fill the right
        // with the remaining guard at the capital.
        setup("booked", "capital");
        Division first = add(40);
        add(40);
        DivisionModel.order(army, Collections.singletonList(first.id), 10, new DivisionRuntime.World(1));
        play(1);

        // Independent reservations from OrderProbe, now with real settlement.
        for (String reserved : new String[]{"volunteer", "retreat", "exercise"}) {
            setup(reserved, "capital");
            Division d = add(40);
            if (reserved.equals("retreat")) d.retreatTurn = Game_Calendar.TURN_ID;
            if (reserved.equals("volunteer")) d.volunteerFrom340 = 2;
            if (reserved.equals("exercise")) d.exercising = true;
            play(1);
        }

        setup("motorized", "plain");
        CFG.game.cells.put(41, new Province(1, 40) {
            boolean getIsCapital() { return true; }
        });
        for (int i = 0; i < 2; i++) ThreeDayCampaign.add(41, 0, 0, 8, 0);
        play(2);

        setup("motor-hub", "capital");
        for (int i = 0; i < 2; i++) ThreeDayCampaign.add(41, 0, 0, 8, 0);
        play(2);

        setup("peace", "capital");
        CFG.game.war = false;
        add(40);
        play(1);

        setup("manual", "capital");
        CFG.game.player = true;
        DivisionModel.order(army, Collections.singletonList(add(40).id), 10, new DivisionRuntime.World(1));
        add(40);
        play(1);

        setup("plan", "capital");
        CFG.game.player = true;
        BattlePlans.Plan plan = new BattlePlans.Plan();
        plan.id = army.next();
        plan.armySlot = 5;
        plan.enabled = true;
        plan.enemy = 2;
        plan.goals.add(20);
        plan.front.add(10);
        army.battlePlans.add(plan);
        Division lead = add(10);
        plan.units.add(lead.id);
        lead.readyProvince398t = 10;
        lead.readyPlan398t = plan.id;
        lead.planning = 30;
        add(40);
        play(1);
        assert lead.province == 20 && CFG.game.getProvince(20).owner == 1;
        assert plan.lastTurn == Game_Calendar.TURN_ID - 1;

        setup("combat", "capital");
        List<Long> group = new ArrayList<>();
        for (int i = 0; i < 5; i++) group.add(add(10).id);
        DivisionModel.order(army, group, 20, new DivisionRuntime.World(1));
        add(10);
        add(40);
        play(2);
    }
}
