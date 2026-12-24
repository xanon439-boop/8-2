package age.of.civilizations2.jakowski.lukasz;

import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipFile;

public final class RaidReadinessProbe {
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

    private static NavalRules.SavedState navy(Game game, int civ, int[] zones) throws Exception {
        field(NavalRules.class, "cachedGame").set(null, game);
        field(NavalRules.class, "provinceZone").set(null, zones);
        var state = new NavalRules.SavedState();
        NavalRules.STATES.put(civ, state);
        game.getCiv(civ).civGameData.industry.persistedNaval = state;
        return state;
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

    private static void raidResult(Game game, String label, boolean allowed) {
        MaritimePlans.coasts(game, null, null);
        require(NavalRules.seaSupplyAllowed(1, 934) && NavalRules.seaSupplyAllowed(1, 936), "open endpoint seas");
        require(Rail361.port(game, 18, 1) && Rail361.port(game, 22, 1), "open ports");
        double control = NavalRules.supremacy(1, 1);
        double raids = NavalRules.enemyRaidPressure(1, 1);
        boolean actual = NavalRules.seaSupplyAllowed(1, 935);
        float rail = Rail361.factor(22, 1);
        long production = RailFactors.scale(100, 22, game.getCiv(1), new RailFactors(game.getProvincesSize()));
        System.out.printf("%s: control=%.6f raidPressure=%.6f seaSupplyAllowed=%s railFactor=%.3f production=%d%n",
                label, control, raids, actual, rail, production);
        require(actual == allowed && rail == (allowed ? 0.5f : 0) && production == (allowed ? 50 : 0), label);
        if (label.equals("waiting baseline")) require(control == 1 && raids >= 0.65, "raid alone keeps blockade");
    }

    private static void rail(ZipFile earth, boolean baseline) throws Exception {
        Province[] provinces = new Province[6596];
        for (int id : new int[]{18, 20, 22, 934, 935, 936}) {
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
        provinces[18].saveProvinceData.rail361 = new int[]{20, 3};
        provinces[20].saveProvinceData.rail361 = new int[]{18, 3};
        Rail361.routesChanged();
        int[] zones = new int[provinces.length];
        Arrays.fill(zones, -1);
        for (int id = 934; id <= 936; id++) zones[id] = id - 934;
        navy(game, 1, zones);
        var enemy = navy(game, 2, zones);
        raidResult(game, "no enemy", true);

        var fleet = new NavalRules.Fleet();
        fleet.ships[3] = 50;
        fleet.mission = 1;
        fleet.mapPositionPlusOne = 936;
        var fuel = new FuelLogistics.Usage();
        Game_Calendar.TURN_ID = 70;
        fuel.turn = 70;
        fuel.supplied = fuel.wanted = 50;
        fleet.fuel230 = fuel;
        enemy.fleets.put(1, fleet);
        SeaBattle.Status status = SeaBattle.status(fleet);
        status.area = new SeaAreas.Task(new int[]{935}, 1);

        SupplyRules.invalidateMaritime();
        raidResult(game, "ready", false);
        status.org = 0;
        NavalOperations.unavailable(2, enemy, fleet);
        require(status.area.guardState == 5 && fleet.mission == 1, "authentic no-port guard state");
        require(SeaBattle.score(fleet) == 0 && NavalCombat386.ready(2, fleet, 100) == 0, "fleet has zero sea-control and combat readiness");
        SupplyRules.invalidateMaritime();
        System.out.printf("guard=%d mission=%d raid=%.6f eligible=%.6f%n",
                status.area.guardState, fleet.mission, SeaBattle.raid(fleet), NavalCombat386.ready(2, fleet, 100));
        raidResult(game, baseline ? "waiting baseline" : "waiting candidate", !baseline);
        require((SeaBattle.raid(fleet) == 0) != baseline, "readiness gate in stationary raid");

        var voyage = new SeaMap.Voyage();
        voyage.fleet = fleet;
        voyage.slot = 1;
        voyage.path = new int[]{934, 935, 936};
        voyage.index = 1;
        enemy.voyages = new ArrayList<>(List.of(voyage));
        status.org = 100;
        SupplyRules.invalidateMaritime();
        raidResult(game, "ready voyage", false);
        status.org = 0;
        SupplyRules.invalidateMaritime();
        raidResult(game, "exhausted voyage", !baseline);
        enemy.voyages.clear();

        fleet.ships[0] = 100;
        require((SeaBattle.screen(fleet) == 0) != baseline, "same exhausted readiness for the escort contribution");
        status.org = 1;
        require(SeaBattle.score(fleet) > 0 && SeaBattle.raid(fleet) > 0 && SeaBattle.screen(fleet) > 0,
                "a recovered crew uses each native calculation");
        var uninitialized = new NavalRules.Fleet();
        uninitialized.ships[0] = 100;
        uninitialized.mission = 1;
        require(SeaBattle.score(uninitialized) > 0 && SeaBattle.raid(uninitialized) > 0
                && SeaBattle.screen(uninitialized) > 0, "missing legacy combat state remains ready");
        status.org = 0;
        fuel.supplied = 0;
        SupplyRules.invalidateMaritime();
        raidResult(game, "no fuel", true);
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile earth = new ZipFile(args[1])) {
            rail(earth, args[0].equals("baseline"));
        }
    }
}
