package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import static age.of.civilizations2.jakowski.lukasz.OffensiveProbe.*;

/** Compare real first-wave orders and full AI turns on the same small maps. */
public final class OrderProbe {
    private static boolean candidate;
    private static int cases;

    private static Province cell(int id) { return CFG.game.getProvince(id); }
    private static DivisionModel.State army() { return DivisionRuntime.state(1); }

    private static void add(int p, int n) {
        for (int i = 0; i < n; i++) unit(p);
    }

    private static Province extraTarget(int to) {
        for (int p : new int[]{10, 21}) {
            int[] old = cell(p).neighbors;
            cell(p).neighbors = Arrays.copyOf(old, old.length + 1);
            cell(p).neighbors[old.length] = to;
        }
        return new Province(to, 2, 10, 21);
    }

    private static DivisionModel.Order prior(DivisionModel.Division d, int to) {
        return DivisionModel.order(army(), Collections.singleton(d.id), to, new DivisionRuntime.World(1));
    }

    private static Map<Long, Integer> orders(String name, int civ) {
        DivisionModel.State state = DivisionRuntime.state(civ);
        Map<Long, Integer> sent = new TreeMap<>();
        for (DivisionModel.Order o : state.orders) {
            assert !o.divisions.isEmpty() && BattlePlans.adjacent(o.from, o.to) : name;
            assert cell(o.from).owner == civ && (cell(o.to).owner == civ
                    || (BattlePlans.enemy(civ, o.to, -1) && BattlePlans.openLandEdge399q(civ, o.from, o.to))) : name;
            for (long id : o.divisions) {
                DivisionModel.Division d = DivisionModel.find(state, id);
                assert d != null && d.moving && d.province == o.from : name;
                if (candidate) assert d.stability > d.cap() / 5.0 : name + " new order at " + d.stability;
                Integer previous = sent.put(id, o.to);
                assert previous == null : name + " reused " + id;
            }
        }
        assert PlanOrders.issuing398u() == null : name;
        return sent;
    }

    private static List<Integer> run(String name, int civ, boolean core) {
        DivisionModel.State state = DivisionRuntime.state(civ);
        List<DivisionModel.Division> roster = new ArrayList<>(state.divisions);
        double[] stock = Equipment.ensure(civ).equipmentStock.clone();
        Map<Long, Integer> existing = orders(name, civ);
        Set<Long> assigned = null;
        if (core) BattlePlans.aiCore(civ);
        else assigned = AiFront399s19.prepareAttack(civ, state.divisions);
        Map<Long, Integer> sent = orders(name, civ);
        assert sent.entrySet().containsAll(existing.entrySet()) : name;
        if (core) {
            List<DivisionModel.Order> first = new ArrayList<>(state.orders);
            BattlePlans.aiCore(civ);
            assert first.equals(state.orders) && sent.equals(orders(name, civ)) : name;
        } else if (AiWarfareConfig399s11.landEnabled && WarfareNavalConfig399s14.landEnabled) {
            assert assigned.containsAll(sent.keySet()) : name;
        }
        assert roster.equals(state.divisions) && Arrays.equals(stock, Equipment.ensure(civ).equipmentStock) : name;
        List<Integer> targets = new ArrayList<>(sent.values());
        Collections.sort(targets);
        cases++;
        System.out.println((core ? "core " : "front ") + name + " " + targets);
        return targets;
    }

    private static void front(String name, Integer... expected) {
        List<Integer> targets = run(name, 1, false);
        if (candidate) assert targets.equals(Arrays.asList(expected)) : name + " " + targets;
    }

    private static void gaps() {
        map(0, 0);
        unit(10);
        front("unthreatened lone division", 20);

        map(0, 0);
        DivisionModel.Division advancing = unit(10);
        advancing.lastAdvanceTurn = Game_Calendar.TURN_ID;
        advancing.advanceStreak = 2;
        front("recent capture", 20);

        map(0, 0);
        extraTarget(22);
        extraTarget(23);
        add(10, 4);
        front("three gaps", 20, 22, 23);
        double reservation = AiSupplyConfig399s13.defaultDivisionTroops / (double) SupplyRules.cap;
        front("repeat gaps", 20, 22, 23);
        if (candidate) for (int p : new int[]{20, 22, 23}) {
            assert Math.abs(AiSupplyBudget399s13.projectedRatio(p, 0) - reservation) < 1e-8;
        }

        map(2, 0);
        front("shared target", 20);

        for (boolean reverse : new boolean[]{false, true}) {
            map(1, 0);
            extraTarget(22);
            if (reverse) Collections.reverse(army().divisions);
            front("one exclusive edge reverse=" + reverse, 20, 22);
            if (candidate) for (DivisionModel.Order o : army().orders) assert o.from == (o.to == 22 ? 10 : 11);
        }

        map(0, 0);
        DivisionModel.Order old = prior(unit(10), 20);
        unit(11);
        front("already ordered", 20);
        assert army().orders.get(0) == old;

        map(1, 0);
        ArmyTransit.fail = 10;
        front("one route refused", 20);
        if (candidate) assert army().orders.get(0).from == 11;

        map(0, 0);
        unit(10);
        ArmyTransit.fail = 10;
        front("order refusal");
        assert ArmyTransit.attempts > 0 && !army().divisions.get(0).moving;
        assert AiSupplyBudget399s13.projectedRatio(20, 0) == 0;
        ArmyTransit.fail = 0;
        front("retry", 20);

        for (boolean funded : new boolean[]{false, true}) {
            map(0, 0);
            DivisionModel.Division d = unit(10, 3);
            d.supplies = 0;
            double cost = Command375.marchCost(d, 1);
            assert cost > 0 && Double.isFinite(cost);
            FuelLogistics.limit = funded ? cost : cost / 2;
            AiSupplyBudget399s13.reserveSpawn(20, 300000L);
            assert AiSupplyBudget399s13.projectedRatio(20, 0) > AiSupplyConfig399s13.assaultHardSupplyRatio;
            front("overloaded fuel=" + funded, funded ? new Integer[]{20} : new Integer[0]);
            if (candidate) assert Math.abs(DivisionAi.budget(1) - (funded ? 0 : cost / 2)) < 1e-7;
        }
    }

    private static void defense() {
        for (double ratio : new double[]{.7999, .80}) {
            map(1, 1);
            Equipment.ensure(1).equipmentStock[0] = 0;
            for (DivisionModel.Division d : army().divisions) {
                equip(d, 0, ratio);
                assert ArmyStock399s20.ready(d) == (ratio >= .8);
            }
            List<Integer> targets = run("defended issued=" + ratio, 1, false);
            assert (ratio < .8 ? targets.isEmpty() : targets.equals(Arrays.asList(20, 20)));
        }

        for (boolean shortfall : new boolean[]{true, false}) {
            map(0, 0);
            DivisionModel.Division d = unit(10);
            if (shortfall) equip(d, 0, .5);
            else mark(d, "above20%");
            front(shortfall ? "equipment alone low" : "organization just above 20%", 20);
        }

        for (String boundary : new String[]{"below20%", "at20%"}) {
            map(0, 0);
            mark(unit(10), boundary);
            front("organization " + boundary);
        }

        map(0, 0);
        DivisionModel.Division shortKit = unit(10);
        equip(shortKit, 0, .5);
        assert shortKit.cap() < shortKit.template.stabilityCap();
        mark(shortKit, "at20%");
        front("short kit exactly at 20%");

        for (int guard : new int[]{0, 2, 3, -3}) {
            map(0, 0);
            DivisionModel.Division d = unit(10);
            equip(d, 0, .5);
            mark(d, "above20%");
            if (guard != 0) {
                cell(20).stationed = Math.abs(guard);
                unit(20);
                // Zero the map counter. For -3 remove the foreign country as
                // well, leaving only the real division in country 3's state.
                if (guard < 0) cell(20).stationed = 2;
                cell(20).men = 0;
                assert !DivisionRuntime.state(Math.abs(guard)).divisions.isEmpty();
            }
            List<DivisionCombat.Force> defenders = new ArrayList<>();
            DivisionCombat.collectDefenders(defenders, 1, 20);
            assert defenders.size() == (guard > 0 ? 1 : 0);
            front("weak unit hidden defender=" + guard, guard == 0 ? new Integer[]{20} : new Integer[0]);
        }

        map(0, 0);
        extraTarget(22);
        unit(20);
        DivisionModel.Division weak = unit(10);
        unit(10).entrenchment = 20;
        equip(weak, 0, .5);
        add(10, 2);
        List<Integer> mixed = run("keep strength for defended neighbor", 1, false);
        if (candidate) {
            assert Collections.frequency(mixed, 22) == 1 && Collections.frequency(mixed, 20) >= 2;
            assert Integer.valueOf(22).equals(orders("mixed", 1).get(weak.id));
        }

        for (int source : new int[]{10, 11}) {
            map(0, 0);
            unit(source);
            cell(source).capital = true;
            front("last capital guard " + source);
        }

        for (int guards : new int[]{1, 2}) {
            map(0, 0);
            extraTarget(22).stationed = 3;
            add(22, 5);
            if (guards == 1) cell(22).stationed = 2;
            cell(22).men = 0;
            add(10, guards);
            front("hidden flank threat guards=" + guards, guards == 1 ? new Integer[0] : new Integer[]{20});
        }
    }

    private static void mark(DivisionModel.Division d, String mode) {
        switch (mode) {
            case "ready": break;
            case "above20%": d.stability = d.cap() / 5.0 + .001; break;
            case "at20%": d.stability = d.cap() / 5.0; break;
            case "below20%": d.stability = d.cap() / 5.0 - .001; break;
            case "capital": cell(d.province).capital = true; break;
            case "self": d.volunteerSelf343 = true; break;
            case "zero": d.stability = 0; break;
            case "march": d.marchTarget = d.province == 40 ? 12 : 41; break;
            case "retreat": d.retreatTurn = Game_Calendar.TURN_ID; break;
            case "rail": d.rail398t = new int[]{d.province, d.province == 40 ? 10 : 40}; break;
            case "ferry": d.ferryCoast = d.province; break;
            case "staged": d.staged180 = 1; break;
            case "route": d.stagingRoute180 = 1; break;
            case "landing": d.retreatLanding = 1; break;
            case "volunteer": d.volunteerFrom340 = 3; break;
            case "volunteerTransit": d.volunteerTransit343 = 3; break;
            case "packet": d.retreatPacket180 = 1; break;
            case "retreatRoute": d.retreatRoute162 = 1; break;
            case "exercise": d.exercising = true; break;
            case "port": d.retreatPort = 10; break;
            case "withdraw": d.withdrawFrom397l = 10; d.withdrawTo397l = 40; break;
            case "moving": d.moving = true; break;
            default: throw new AssertionError(mode);
        }
    }

    private static void boundaries() {
        for (String mode : new String[]{"zero", "march", "retreat", "rail", "ferry", "staged",
                "route", "landing", "volunteer", "volunteerTransit", "packet", "retreatRoute",
                "exercise", "port", "withdraw", "moving", "player", "peace", "DMZ",
                "sea", "waste", "s11", "s14"}) {
            map(0, 0);
            DivisionModel.Division d = unit(10);
            switch (mode) {
                case "player": CFG.game.player = true; break;
                case "peace": CFG.game.war = false; break;
                case "DMZ": WarDiplomacyRules.dmz = 20; break;
                case "sea": new Province(20, 2, 10, 11, 21) {
                    boolean getSeaProvince() { return true; }
                }; break;
                case "waste": new Province(20, 2, 10, 11, 21) {
                    int getWasteland() { return 1; }
                }; break;
                case "s11": AiWarfareConfig399s11.landEnabled = false; break;
                case "s14": WarfareNavalConfig399s14.landEnabled = false; break;
                default: mark(d, mode);
            }
            if (mode.equals("s11") || mode.equals("s14")) {
                List<Integer> fallback = run(mode, 1, false);
                assert fallback.equals(Collections.singletonList(20)) : mode;
                continue;
            }
            front(mode);
            if (candidate) assert d.moving == mode.equals("moving") : mode;
        }

        map(0, 0);
        new Province(30, 3, 10, 31);
        new Province(31, 3, 30);
        cell(10).neighbors = new int[]{20, 30, 11, 40};
        unit(20);
        unit(30);
        for (int civ : new int[]{2, 3}) {
            List<Integer> targets = run("independent civ=" + civ, civ, false);
            if (candidate) assert targets.equals(Collections.singletonList(10));
        }
        assert army().orders.isEmpty();
    }

    private static void coverage() {
        for (boolean capital : new boolean[]{true, false}) {
            map(0, 0);
            unit(10);
            if (capital) cell(10).capital = true;
            else {
                extraTarget(22);
                add(22, 8);
            }
            List<Integer> sent = run("last guard capital=" + capital, 1, true);
            if (candidate) assert sent.isEmpty();
        }

        map(0, 0);
        add(10, 2);
        extraTarget(22);
        List<Integer> attacks = run("claim before redeploy", 1, true);
        if (candidate) assert attacks.equals(Arrays.asList(20, 22));

        map(0, 8);
        add(40, 2);
        List<Integer> filled = run("two rear reserves", 1, true);
        if (candidate) assert filled.equals(Arrays.asList(10, 11));

        map(0, 8);
        add(10, 4);
        DivisionModel.Division rear = unit(40);
        run("backfill from rear first", 1, true);
        if (candidate) {
            DivisionModel.Order first = army().orders.get(0);
            assert first.from == 40 && first.to == 11 && first.divisions.contains(rear.id);
        }

        map(0, 8);
        DivisionModel.Division guard = unit(10);
        unit(40);
        List<Integer> spare = run("protect last donor", 1, true);
        if (candidate) assert !guard.moving && spare.equals(Collections.singletonList(11));

        map(0, 8);
        DivisionModel.Order old = prior(unit(40), 10);
        unit(40);
        List<Integer> inbound = run("inbound counts", 1, true);
        assert army().orders.get(0) == old;
        if (candidate) assert inbound.equals(Arrays.asList(10, 11));

        map(0, 8);
        unit(10);
        List<Integer> lone = run("no surplus", 1, true);
        if (candidate) assert lone.isEmpty();

        map(0, 0);
        unit(10);
        CFG.game.player = true;
        List<Integer> player = run("player", 1, true);
        assert player.isEmpty();
    }

    // A rear unit is physically fit for line coverage. A later fallback plan
    // must not commandeer it if it was withheld from the initial fill.
    private static void reserve() {
        for (String mode : new String[]{"ready", "above20%", "at20%", "below20%", "zero", "capital",
                "volunteer", "volunteerTransit", "self", "retreat", "landing", "packet", "retreatRoute",
                "ferry", "staged", "route", "rail", "exercise", "march"}) {
            map(0, 8);
            DivisionModel.Division d = unit(40);
            mark(d, mode);
            if (!mode.equals("zero") && !mode.equals("rail") && !mode.equals("exercise")
                    && !mode.equals("march")) assert Land397l.fit(d) : mode;
            long march = d.marchTarget;
            List<Integer> sent = run("lone rear " + mode, 1, true);
            if (candidate) {
                if (mode.equals("ready") || mode.equals("above20%")) {
                    assert sent.size() == 1 && (sent.contains(10) || sent.contains(11)) : mode;
                } else {
                    assert sent.isEmpty() && !d.moving && march == d.marchTarget : mode;
                }
            }
        }
    }

    private static void convergence() {
        for (String mode : new String[]{"ordinary", "capital", "volunteer", "retreat", "below20%", "at20%", "above20%"}) {
            map(0, 0);
            cell(40).neighbors = new int[]{10, 11, 20};
            cell(20).neighbors = new int[]{10, 11, 40, 21};
            DivisionModel.Division guard = unit(10);
            unit(11);
            unit(40);
            if (mode.equals("capital")) cell(10).capital = true;
            else if (!mode.equals("ordinary")) {
                for (DivisionModel.Division d : army().divisions) mark(d, mode);
            }
            List<Integer> sent = run("three sources " + mode, 1, true);
            if (candidate) {
                if (mode.equals("capital")) assert !guard.moving && guard.marchTarget == 0;
                if (mode.equals("volunteer") || mode.equals("retreat")
                        || mode.equals("below20%") || mode.equals("at20%"))
                    assert sent.isEmpty() : mode;
                else assert Collections.frequency(sent, 20) == 1 : mode;
            }
        }
    }

    private static DivisionModel.Division formation(String kind) {
        DivisionModel.Division d = unit(10);
        Arrays.fill(d.template.line, -1);
        Arrays.fill(d.template.line, 0, 9, kind.equals("cavalry") ? 1 : 0);
        d.template.support[0] = kind.equals("engineer");
        d.men = kind.equals("halfManned") ? d.maximum() / 2 : d.maximum();
        cell(10).men = d.men;
        equip(d, 0, 1);
        double cap = d.cap();
        if (candidate) {
            // Nine infantry have 60 points. One engineer adds 20 to the
            // numerator and one company to the divisor. Half manpower
            // leaves a full kit but scales the fielded cap to 70%.
            double design = kind.equals("cavalry") ? 70 : kind.equals("engineer") ? 56 : 60;
            assert d.template.stabilityCap() == design : kind;
            double expected = kind.equals("halfManned") ? 42 : design;
            assert Math.abs(cap - expected) < 1e-8 : kind + " cap=" + cap;
        }
        return d;
    }

    private static void direct(boolean player, int to, String kind, String boundary) {
        map(0, 0);
        CFG.game.player = player;
        DivisionModel.Division d = formation(kind);
        mark(d, boundary);
        double org = d.stability;
        String name = String.format(Locale.ROOT, "direct player=%s to=%d %s %s org=%.3f/%.3f",
                player, to, kind, boundary, org, d.cap());
        boolean accepted;
        try {
            prior(d, to);
            accepted = true;
        } catch (IllegalArgumentException refused) {
            accepted = false;
        }
        assert accepted == (candidate ? boundary.equals("above20%") : to == 40 || org > 0) : name;
        assert d.moving == accepted && d.stability == org : name;
        assert orders(name, 1).size() == (accepted ? 1 : 0) : name;
        System.out.println(name + " accepted=" + accepted);
        cases++;
    }

    private static void directOrders() {
        for (boolean player : new boolean[]{false, true}) {
            for (int to : new int[]{20, 40}) {
                for (String kind : new String[]{"infantry", "cavalry", "engineer", "halfManned"}) {
                    for (String boundary : new String[]{"zero", "below20%", "at20%", "above20%"})
                        direct(player, to, kind, boundary);
                }

                if (!player) continue;
                map(0, 0);
                CFG.game.player = true;
                DivisionModel.Division fit = unit(10), tired = unit(10);
                mark(tired, "at20%");
                String name = "mixed player order to=" + to;
                boolean refused = false;
                try {
                    DivisionModel.order(army(), Arrays.asList(fit.id, tired.id), to, new DivisionRuntime.World(1));
                } catch (IllegalArgumentException rejected) {
                    refused = true;
                }
                Map<Long, Integer> sent = orders(name, 1);
                assert refused == candidate && sent.size() == (refused ? 0 : 2) : name;
                assert fit.moving == sent.containsKey(fit.id) && tired.moving == sent.containsKey(tired.id);
                System.out.println(name + " sent=" + sent.size());
                cases++;
            }
        }
    }

    private static void capitalGaps() {
        map(0, 0);
        extraTarget(22);
        extraTarget(23);
        cell(10).capital = true;
        add(10, 3);
        List<Integer> sent = run("capital with three open neighbors", 1, true);
        if (candidate) {
            assert sent.size() == 2 && !sent.get(0).equals(sent.get(1));
            assert Arrays.asList(20, 22, 23).containsAll(sent);
        }
    }

    public static void main(String[] args) {
        candidate = "28".equals(args[0]);
        assert candidate || "27".equals(args[0]);
        System.out.println("s" + args[0] + " order destinations by division");
        gaps();
        defense();
        boundaries();
        coverage();
        reserve();
        convergence();
        directOrders();
        capitalGaps();
        assert cases == 156 : cases;
        System.out.println("s" + args[0] + " order scenarios " + cases);
    }
}
