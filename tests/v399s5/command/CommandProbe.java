package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.zip.ZipFile;

public final class CommandProbe {
    private static Field field(Class<?> type, String name) throws Exception {
        Field result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        field(target.getClass(), name).set(target, value);
    }

    private static <T> T blank(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        for (Field candidate : unsafe.getDeclaredFields()) {
            if (candidate.getType() != unsafe || !Modifier.isStatic(candidate.getModifiers())) continue;
            candidate.setAccessible(true);
            return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(candidate.get(null), type));
        }
        throw new AssertionError("No fixture allocator");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static void neighbors(Province province, String kind, List<?> ids) throws Exception {
        set(province, "l" + kind, ids);
        set(province, "i" + kind + "Size", ids.size());
    }

    private static Province earthProvince(ZipFile zip, int id, int owner) throws Exception {
        Province_GameData2 map;
        try (ObjectInputStream in = new ObjectInputStream(zip.getInputStream(zip.getEntry("Earth/data/provinces/" + id)))) {
            map = (Province_GameData2) in.readObject();
        }
        Province province = blank(Province.class);
        set(province, "iProvinceID", id);
        set(province, "seaProvince", map.getLevelOfPort() < -1);
        for (String kind : List.of("NeighboringProvinces", "NeighboringSeaProvinces")) {
            List<?> ids = (List<?>) field(Province_GameData2.class, "l" + kind).get(map);
            neighbors(province, kind, ids == null ? List.of() : ids);
        }
        Save_Provinces_GameData save = blank(Save_Provinces_GameData.class);
        save.wastelandLevel = -1;
        Province_Army army = blank(Province_Army.class);
        set(army, "iCivID", owner);
        save.lArmies = new ArrayList<>(List.of(army));
        set(province, "saveProvinceData", save);
        return province;
    }

    private static Game setup(Province[] provinces) throws Exception {
        Game game = blank(Game.class);
        var civs = new ArrayList<Civilization>();
        for (int id = 0; id < 3; id++) {
            Civilization civ = blank(Civilization.class);
            civ.civGameData = blank(Save_Civ_GameData.class);
            civ.civGameData.industry = new IndustryRules.Country();
            set(civ, "iCivID", id);
            set(civ, "iNumOfProvinces", id == 0 ? 0 : 1);
            civs.add(civ);
        }
        civs.get(1).civGameData.lRelation = new ArrayList<>(List.of(0f, -100f));
        civs.get(2).civGameData.lRelation = new ArrayList<>(List.of(-100f, 0f));
        set(game, "lCivs", civs);
        set(game, "iCivsSize", civs.size());
        set(game, "lProvinces", Arrays.asList(provinces));
        set(game, "iProvincesSize", provinces.length);
        Player player = blank(Player.class);
        player.savePlayer = blank(Save_Player_GameData.class);
        player.savePlayer.iCivID = 1;
        set(game, "lPlayers", List.of(player));
        set(game, "iPlayersSize", 1);
        CFG.PLAYER_TURNID = 0;
        CFG.game = game;
        CFG.map = blank(AoCMap.class);
        set(CFG.map, "sMAP_TAGS", List.of("Earth"));
        CFG.gameAction = blank(Game_Action.class);
        CFG.gameAction.activeTurnAction = Game_Action.TurnStates.INPUT_ORDERS;
        CFG.menuManager = blank(MenuManager.class);
        CFG.viewsManager = blank(ViewsManager.class);
        Field render = field(CFG.class, "renderUpdate_3");
        render.set(null, Proxy.newProxyInstance(CFG.class.getClassLoader(), new Class<?>[]{render.getType()},
                (object, method, args) -> null));
        DivisionRuntime.game = game;
        IndustryRules.indexedGame = game;
        return game;
    }

    private static DivisionModel.Division division(DivisionModel.State state, long id) {
        var division = new DivisionModel.Division();
        division.id = id;
        division.men = 1000;
        division.province = 1;
        division.template = new DivisionModel.Template();
        division.template.legacyMen = 1000;
        state.divisions.add(division);
        return division;
    }

    private static void army(ZipFile earth, boolean baseline) throws Exception {
        Province[] provinces = new Province[6596];
        provinces[1] = earthProvince(earth, 1, 1);
        Game game = setup(provinces);
        require(FrontRoster.country() == 1, "real player order context");
        var state = new DivisionModel.State();
        state.armySlots = new java.util.LinkedHashMap<>();
        state.armyMembers = new java.util.LinkedHashMap<>();
        game.getCiv(1).civGameData.divisionState = state;
        var plan = new BattlePlans.Plan();
        plan.id = 100;
        plan.armySlot = 110;
        plan.front.add(1);
        state.armySlots.put(110L, "");
        state.battlePlans.add(plan);

        division(state, 1);
        division(state, 2).moving = true;
        DivisionModel.Division selfCommanded = division(state, 3);
        selfCommanded.volunteerFrom340 = 2;
        selfCommanded.volunteerSelf343 = true;
        DivisionModel.Division transit = division(state, 4);
        transit.volunteerTransit343 = 1;
        DivisionModel.Division received = division(state, 5);
        received.volunteerFrom340 = 2;
        division(state, 6);
        state.armyMembers.put(6L, 110L);
        DivisionModel.Division reserveSelfCommanded = division(state, 7);
        reserveSelfCommanded.volunteerFrom340 = 2;
        reserveSelfCommanded.volunteerSelf343 = true;
        state.armyMembers.put(7L, 110L);
        DivisionModel.Division reserveTransit = division(state, 8);
        reserveTransit.volunteerTransit343 = 1;
        state.armyMembers.put(8L, 110L);

        require(Army378Ops.fieldUnit(received, 1, 1), "received volunteer uses ordinary map orders");
        for (var onlyExternal : List.of(selfCommanded, transit, reserveSelfCommanded, reserveTransit)) {
            require(!Army378Ops.fieldUnit(onlyExternal, 1, 1), "division outside local command " + onlyExternal.id);
        }
        List<Long> available = ArmyDesk.available(state);
        ArmyDesk.autoAssign(state, plan);
        var assigned = new LinkedHashSet<>(plan.units);
        System.out.printf("ArmyDesk.available=%s autoAssign=%s armyMembers=%s%n", available, assigned, state.armyMembers);
        require(available.equals(baseline ? List.of(1L, 3L, 4L, 5L) : List.of(1L, 5L)), "idle candidates");
        require(assigned.equals(new LinkedHashSet<>(baseline ? List.of(1L, 3L, 4L, 5L, 6L, 7L, 8L)
                : List.of(1L, 5L, 6L))), "reinforcement from unassigned and existing slot reserves");
        require(state.armyMembers.get(1L).equals(110L) && state.armyMembers.get(5L).equals(110L), "writes eligible membership");
        require(state.armyMembers.containsKey(3L) == baseline && state.armyMembers.containsKey(4L) == baseline,
                "writes no ineligible new membership");
    }

    private static DivisionModel.State roundTrip(DivisionModel.State original) throws Exception {
        var stored = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(stored)) {
            output.writeObject(original);
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(stored.toByteArray()))) {
            return (DivisionModel.State) input.readObject();
        }
    }

    private static void restoredArmy(ZipFile earth, boolean baseline) throws Exception {
        Province[] provinces = new Province[6596];
        provinces[1] = earthProvince(earth, 1, 1);
        Game game = setup(provinces);
        var original = new DivisionModel.State();
        ArmySlots.sync(original);
        var plan = new BattlePlans.Plan();
        plan.id = 100;
        plan.armySlot = 110;
        plan.front.add(1);
        original.armySlots.put(110L, "");
        original.battlePlans.add(plan);
        division(original, 1);
        var borrowed = division(original, 2);
        borrowed.volunteerFrom340 = 2;
        borrowed.volunteerSelf343 = true;
        borrowed.moving = true;
        var transit = division(original, 3);
        transit.volunteerTransit343 = 2;
        var transferred = division(original, 4);
        transferred.volunteerFrom340 = 2;
        var nowLocal = division(original, 5);
        nowLocal.volunteerFrom340 = 1;
        nowLocal.volunteerSelf343 = true;
        for (long id = 1; id <= 5; id++) {
            plan.units.add(id);
            original.armyMembers.put(id, 110L);
        }

        var localOrders = blank(DivisionModel.Order.class);
        localOrders.divisions = new ArrayList<>(List.of(1L, 2L, 3L, 4L));
        localOrders.planSource = 100;
        var senderOrder = blank(DivisionModel.Order.class);
        senderOrder.divisions = new ArrayList<>(List.of(2L));
        original.orders.add(localOrders);
        original.orders.add(senderOrder);

        DivisionModel.State loaded = roundTrip(original);
        game.getCiv(1).civGameData.divisionState = loaded;
        BattlePlans.Plan loadedPlan = loaded.battlePlans.get(0);
        int before = ArmyLimit389.planCount(loaded, loadedPlan);
        require(before == 5, "serialized bad membership affects command count on old load");
        if (!baseline) {
            Class<?> repair = Class.forName("age.of.civilizations2.jakowski.lukasz.VolunteerRoster399s5");
            var restore = repair.getDeclaredMethod("restore", Game.class);
            restore.setAccessible(true);
            restore.invoke(null, game);
            restore.invoke(null, game);
        }
        int after = ArmyLimit389.planCount(loaded, loadedPlan);
        System.out.printf("restored volunteer roster %d -> %d, plan=%s, mixed order=%s, sender order=%s%n", before,
                after, loadedPlan.units, loaded.orders.get(0).divisions, loaded.orders.get(1).divisions);
        require(after == (baseline ? 5 : 3), "command count rebuilt after old save");
        require(loadedPlan.units.equals(baseline ? List.of(1L, 2L, 3L, 4L, 5L) : List.of(1L, 4L, 5L)),
                "repair keeps legal transferred and now-local plan units");
        require(loaded.orders.get(0).divisions.equals(baseline ? List.of(1L, 2L, 3L, 4L) : List.of(1L, 4L)),
                "managed order keeps legal participants");
        require(loaded.orders.get(1).divisions.equals(List.of(2L)) && DivisionModel.find(loaded, 2).moving,
                "sender's hand-issued order remains active");
        require(DivisionModel.find(loaded, 2).volunteerFrom340 == 2 && DivisionModel.find(loaded, 3).volunteerTransit343 == 2,
                "retain the volunteer deployment and transit progress");
    }

    private static NavalRules.SavedState navy(Game game, int civ, int[] zones) throws Exception {
        field(NavalRules.class, "cachedGame").set(null, game);
        field(NavalRules.class, "provinceZone").set(null, zones);
        var state = new NavalRules.SavedState();
        NavalRules.STATES.put(civ, state);
        game.getCiv(civ).civGameData.industry.persistedNaval = state;
        return state;
    }

    private static void seaControl(ZipFile earth, boolean baseline) throws Exception {
        Province[] provinces = new Province[6596];
        provinces[1] = earthProvince(earth, 1, 2);
        provinces[3809] = earthProvince(earth, 3809, 0);
        Game game = setup(provinces);
        int[] zones = new int[provinces.length];
        Arrays.fill(zones, -1);
        zones[3809] = 3;
        var state = navy(game, 1, zones);
        var fleet = new NavalRules.Fleet();
        fleet.ships[2] = 6;
        fleet.mapPositionPlusOne = 3810;
        fleet.mission = 1;
        state.fleets.put(3, fleet);
        var usage = new FuelLogistics.Usage();
        Game_Calendar.TURN_ID = 70;
        usage.turn = 70;
        usage.supplied = usage.wanted = 7.5;
        fleet.fuel230 = usage;
        double legacy = SeaBattle.presence(state, 3);
        var status = SeaBattle.status(fleet);
        status.area = new SeaAreas.Task(new int[]{3809}, 1);
        double full = SeaBattle.presence(state, 3);
        require(game.getCivsAtWar(1, 2) && NavalRules.canInvade(1, 3809, 1), "ready fleet allows enemy landing");

        status.org = 0;
        NavalOperations.unavailable(1, state, fleet);
        double waiting = SeaBattle.presence(state, 3);
        double landingControl = NavalRules.landingControl(1, 3);
        boolean waitingLanding = NavalRules.canInvade(1, 3809, 1);
        require(status.area.guardState == 5 && fleet.mission == 1, "native waiting-for-port state");
        require(NavalCombat386.ready(1, fleet, 100) == 0, "exhausted combat readiness");
        status.org = 1;
        double recovered = SeaBattle.presence(state, 3);
        usage.supplied = 0;
        double dry = SeaBattle.presence(state, 3);
        System.out.printf("SeaBattle.presence legacy=%.2f ready=%.2f waiting=%.2f recovered=%.2f dry=%.2f landingControl=%.2f landing=%s%n",
                legacy, full, waiting, recovered, dry, landingControl, waitingLanding);
        require(full > 0 && full == legacy && full == recovered && dry == 0, "preserve ordinary fleet and fuel rules");
        require(waiting == (baseline ? full : 0), "waiting fleet's sea control contribution");
        require(landingControl == (baseline ? 1 : 0) && waitingLanding == baseline, "real contested coast invasion gate");
    }

    private static void railNeighbors(Province province, Integer... sea) throws Exception {
        var ids = new ArrayList<Short>();
        for (int id : sea) ids.add((short) id);
        neighbors(province, "NeighboringSeaProvinces", ids);
        neighbors(province, "NeighboringProvinces", List.of());
    }

    private static void railResult(Game game, String label, float expected, boolean middleOpen) {
        MaritimePlans.coasts(game, null, null);
        require(NavalRules.seaSupplyAllowed(1, 934) && NavalRules.seaSupplyAllowed(1, 936), "open port neighbors");
        require(NavalRules.seaSupplyAllowed(1, 935) == middleOpen, "intermediate naval rules for " + label);
        require(Rail361.port(game, 18, 1) && Rail361.port(game, 22, 1), "both land ports open");
        float factor = Rail361.factor(22, 1);
        long production = RailFactors.scale(100, 22, game.getCiv(1), new RailFactors(game.getProvincesSize()));
        float land = Rail361.factor(20, 1);
        System.out.printf("rail %s: middleOpen=%s seaFactor=%.3f production=%d landFactor=%.3f%n",
                label, middleOpen, factor, production, land);
        require(factor == expected && production == (long)(100 * expected), "sea rail production for " + label);
        require(land > 0.5f, "unrelated land railway for " + label);
    }

    private static void rail(ZipFile earth, boolean baseline) throws Exception {
        Province[] provinces = new Province[6596];
        for (int id : new int[]{18, 20, 22, 934, 935, 936, 937}) {
            provinces[id] = earthProvince(earth, id, id < 100 ? 1 : 0);
        }
        Game game = setup(provinces);
        set(game.getCiv(1).civGameData, "iCapitalProvinceID", 18);
        set(game.getCiv(2).civGameData, "iCapitalProvinceID", -1);
        set(provinces[18].saveProvinceData, "iPort", 1);
        set(provinces[22].saveProvinceData, "iPort", 1);
        railNeighbors(provinces[18], 934);
        railNeighbors(provinces[20]);
        railNeighbors(provinces[22], 936);
        railNeighbors(provinces[934], 935);
        railNeighbors(provinces[935], 934, 936);
        railNeighbors(provinces[936], 935);
        railNeighbors(provinces[937]);
        provinces[18].saveProvinceData.rail361 = new int[]{20, 3};
        provinces[20].saveProvinceData.rail361 = new int[]{18, 3};
        Rail361.routesChanged();

        int[] zones = new int[provinces.length];
        Arrays.fill(zones, -1);
        for (int id = 934; id <= 937; id++) zones[id] = id - 934;
        navy(game, 1, zones);
        var enemy = navy(game, 2, zones);
        railResult(game, "open", 0.5f, true);
        var fleet = new NavalRules.Fleet();
        fleet.ships[0] = 50;
        fleet.mission = 1;
        fleet.mapPositionPlusOne = 936;
        enemy.fleets.put(1, fleet);
        SupplyRules.invalidateMaritime();
        railResult(game, "blocked", baseline ? 0.5f : 0, false);

        railNeighbors(provinces[934], 935, 937);
        railNeighbors(provinces[936], 935, 937);
        railNeighbors(provinces[937], 934, 936);
        Rail361.routesChanged();
        railResult(game, "detour", 0.5f, false);
        railNeighbors(provinces[934], 935);
        railNeighbors(provinces[936], 935);
        railNeighbors(provinces[937]);
        Rail361.routesChanged();
        railResult(game, "detour removed", baseline ? 0.5f : 0, false);

        enemy.fleets.remove(1);
        SupplyRules.invalidateMaritime();
        railResult(game, "reopened", 0.5f, true);
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args[1].equals("baseline");
        try (ZipFile earth = new ZipFile(args[2])) {
            switch (args[0]) {
                case "army": army(earth, baseline); break;
                case "restored-army": restoredArmy(earth, baseline); break;
                case "sea": seaControl(earth, baseline); break;
                case "rail": rail(earth, baseline); break;
                default: throw new IllegalArgumentException(args[0]);
            }
        }
    }
}
