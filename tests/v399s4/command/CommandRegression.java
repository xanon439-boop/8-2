package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

public final class CommandRegression {
    private static Field field(Class<?> type, String name) throws Exception {
        Field result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static void set(Object object, String name, Object value) throws Exception {
        field(object.getClass(), name).set(object, value);
    }

    private static <T> T blank(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        for (Field candidate : unsafe.getDeclaredFields()) {
            if (candidate.getType() != unsafe) continue;
            candidate.setAccessible(true);
            return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(candidate.get(null), type));
        }
        throw new AssertionError("No fixture allocator");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static <T> T roundTrip(T value, Class<T> type) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return type.cast(in.readObject());
        }
    }

    private static Game game(int civCount, Province[] provinces) throws Exception {
        Game game = blank(Game.class);
        ArrayList<Civilization> civs = new ArrayList<>();
        for (int id = 0; id < civCount; id++) {
            Civilization civ = blank(Civilization.class);
            set(civ, "iCivID", id);
            set(civ, "iNumOfProvinces", 1);
            set(civ, "lTruce", new ArrayList<>(Collections.nCopies(civCount, 0)));
            set(civ, "lOpt_Truce", new ArrayList<Integer>());
            set(civ, "lMilitirayAccess", new ArrayList<>(Collections.nCopies(civCount, (byte) 0)));
            civ.civGameData = new Save_Civ_GameData();
            civ.civGameData.sCivTag = "T" + id;
            civ.civGameData.lRelation = new ArrayList<>(Collections.nCopies(civCount, 0f));
            civ.civGameData.civilization_Diplomacy_GameData = new Civilization_Diplomacy_GameData();
            civ.civGameData.lWarReparationsGets = new ArrayList<>();
            civ.civGameData.lWarReparationsPay = new ArrayList<>();
            civ.civGameData.industry = new IndustryRules.Country();
            civ.civGameData.industry.equipmentReady = true;
            civ.civGameData.industry.equipmentStock = new double[6];
            civs.add(civ);
        }
        set(game, "lCivs", civs);
        set(game, "iCivsSize", civCount);
        set(game, "lProvinces", Arrays.asList(provinces));
        set(game, "iProvincesSize", provinces.length);
        set(game, "lWars", new ArrayList<War_GameData>());
        Player player = blank(Player.class);
        player.savePlayer = new Save_Player_GameData();
        player.savePlayer.iCivID = 1;
        set(game, "lPlayers", Collections.singletonList(player));
        set(game, "iPlayersSize", 1);
        game.lPeaceTreaties = new ArrayList<>();
        CFG.PLAYER_TURNID = 0;
        CFG.game = game;
        CFG.historyManager = blank(HistoryManager.class);
        CFG.gameAction = blank(Game_Action.class);
        IndustryRules.indexedGame = game;
        return game;
    }

    private static Province earthProvince(ZipFile zip, int id) throws Exception {
        Province_GameData2 geometry;
        try (ObjectInputStream in = new ObjectInputStream(zip.getInputStream(zip.getEntry("Earth/data/provinces/" + id)))) {
            geometry = (Province_GameData2) in.readObject();
        }
        Province province = blank(Province.class);
        set(province, "iProvinceID", id);
        set(province, "seaProvince", geometry.getLevelOfPort() < -1);
        for (String kind : new String[]{"NeighboringProvinces", "NeighboringSeaProvinces"}) {
            List<?> neighbors = (List<?>) field(Province_GameData2.class, "l" + kind).get(geometry);
            if (neighbors == null) neighbors = Collections.emptyList();
            set(province, "l" + kind, neighbors);
            set(province, "i" + kind + "Size", neighbors.size());
        }
        return province;
    }

    private static void shore(String earth) throws Exception {
        int coast = 1;
        int sea = 3809;
        Province[] provinces = new Province[6596];
        try (ZipFile zip = new ZipFile(earth)) {
            provinces[coast] = earthProvince(zip, coast);
            provinces[sea] = earthProvince(zip, sea);
        }
        Game game = game(2, provinces);
        int[] zones = new int[provinces.length];
        Arrays.fill(zones, -1);
        zones[sea] = 3;
        field(NavalRules.class, "cachedGame").set(null, game);
        field(NavalRules.class, "provinceZone").set(null, zones);
        NavalRules.SavedState navy = new NavalRules.SavedState();
        NavalRules.STATES.clear();
        NavalRules.STATES.put(1, navy);
        NavalRules.Fleet fleet = new NavalRules.Fleet();
        fleet.ships[2] = 6;
        fleet.mapPositionPlusOne = sea + 1;
        navy.fleets.put(3, fleet);
        double cost = FuelLogistics.navalDemand253(navy, fleet);
        Game_Calendar.TURN_ID = 70;
        Method prepare = FuelLogistics.class.getDeclaredMethod("prepareShoreFuel399s4");
        prepare.setAccessible(true);
        IndustryRules.Country fuel = IndustryRules.country(1);
        fuel.equipmentStock[5] = cost;
        fuel.stock = cost;
        prepare.invoke(null);
        require(Equipment.stock(1, 5) == 0 && ShoreSupport399s.bombardment(1, coast) == 0.15,
                "initial fuel or bombardment");

        Game_Calendar.TURN_ID++;
        require(ShoreSupport399s.bombardment(1, coast) == 0, "stale fuel powered the next turn");
        prepare.invoke(null);
        require(fleet.fuel230.turn == Game_Calendar.TURN_ID && fleet.fuel230.ratio() == 0 &&
                ShoreSupport399s.bombardment(1, coast) == 0, "dry navy provided shore fire");
        fuel.equipmentStock[5] = cost * 2;
        fuel.stock = cost * 2;
        navy = roundTrip(navy, NavalRules.SavedState.class);
        NavalRules.STATES.put(1, navy);
        SeaMap.advance(1, navy);
        require(Equipment.stock(1, 5) == cost * 2 && ShoreSupport399s.bombardment(1, coast) == 0,
                "sailing after a save and refill reran settled allocation");

        for (int i = 0; i < 2; i++) {
            Game_Calendar.TURN_ID++;
            prepare.invoke(null);
            require(Equipment.stock(1, 5) == cost * (1 - i) && ShoreSupport399s.bombardment(1, coast) == 0.15,
                    "refilled or continuously supplied navy lost shore support");
            SeaMap.advance(1, navy);
            require(Equipment.stock(1, 5) == cost * (1 - i), "navy stage charged again");
        }
        System.out.println("Earth shore fuel passed initial, dry, same-turn reload/retry, refill and continuous supply");
    }

    private static PeaceTreaty_Data conference(String war, int first, int second, int score) throws Exception {
        PeaceTreaty_Data view = blank(PeaceTreaty_Data.class);
        view.peaceTreatyGameData = new PeaceTreaty_GameData();
        view.peaceTreatyGameData.WAR_TAG = war;
        PeaceTreaty_Demands demand = new PeaceTreaty_Demands(first, 0);
        demand.iTotalNumOfVicotryPoints = score;
        demand.iVictoryPointsLeft = score;
        view.peaceTreatyGameData.lCivsDemands_Aggressors.add(demand);
        view.peaceTreatyGameData.lCivsDemands_Defenders.add(new PeaceTreaty_Demands(second, 0));
        return view;
    }

    private static void pass() throws Exception {
        game(3, new Province[0]);
        Class<?> type = Class.forName("age.of.civilizations2.jakowski.lukasz.PeacePass399s4");
        Method blockedText = type.getDeclaredMethod("blockedText", int.class);
        blockedText.setAccessible(true);
        Method buttonText = type.getDeclaredMethod("buttonText");
        buttonText.setAccessible(true);
        for (int pct : new int[]{0, 15, 30}) {
            ScenarioSetup.GlobalRules rules = new ScenarioSetup.GlobalRules();
            rules.peacePassBonusPct = pct / 100.0;
            rules.peaceMaxPasses = 3;
            rules.applyToRuntime();
            PeaceTreaty_Data view = conference("pass", 1, 2, 100);
            CFG.peaceTreatyData = view;
            PeaceTreaty_Demands demand = view.peaceTreatyGameData.lCivsDemands_Aggressors.get(0);
            int starting = demand.iVictoryPointsLeft;
            for (int uses = 0; uses < 3; uses++) WarDiplomacyRules.onPeaceAction(5, null);
            require(WarDiplomacyRules.conference(view).round == 4 && demand.iVictoryPointsLeft == starting + 3 * pct,
                    "file score or zero-reward skip " + pct);
            int denied = WarDiplomacyRules.passTurn(view, 1);
            WarDiplomacyRules.onPeaceAction(5, null);
            require(denied < 0 && WarDiplomacyRules.conference(view).round == 4 &&
                            buttonText.invoke(null).equals("跳过+" + pct + "%") &&
                            ((String) blockedText.invoke(null, denied)).contains("3次"), "configured UI label or limit");
        }
        System.out.println("Conference file rules passed 0%, 15%, 30%, three successful actions and fourth denial");
    }

    private static void oldSave(String path) throws Exception {
        Save_GameData_8 save = new Save_GameData_8();
        PeaceTreaty_GameData_MessageData row = blank(PeaceTreaty_GameData_MessageData.class);
        row.PEACE_TREATY_TAG = "legacy-proposal";
        row.peaceTreaty_GameData = conference("legacy-war", 1, 2, 100).peaceTreatyGameData;
        save.lPeaceTreaties.add(row);
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(path))) {
            out.writeObject(save);
        }
    }

    private static void peace(String oldSave) throws Exception {
        Field terms = field(PeaceTreaty_GameData.class, "terms399s4");
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(oldSave))) {
            Save_GameData_8 old = (Save_GameData_8) in.readObject();
            PeaceTreaty_GameData_MessageData row = old.lPeaceTreaties.get(0);
            require(row.PEACE_TREATY_TAG.equals("legacy-proposal") && terms.get(row.peaceTreaty_GameData) == null,
                    "old proposal did not load with absent terms");
        }

        Province[] provinces = new Province[]{blank(Province.class), blank(Province.class)};
        for (Province province : provinces) {
            province.saveProvinceData = new Save_Provinces_GameData();
            Province_Army owner = blank(Province_Army.class);
            owner.setCivID(3);
            province.saveProvinceData.lArmies.add(owner);
        }
        Game game = game(6, provinces);
        Game_Calendar.TURN_ID = 50;
        PeaceTreaty_Data a = conference("war-a", 1, 3, 100);
        PeaceTreaty_Data b = conference("war-b", 4, 5, 100);
        WarDiplomacyRules.conference(a).manualDmz.add(0);
        WarDiplomacyRules.conference(b).manualDmz.add(1);
        PeaceTreaty_Demands aPayer = a.peaceTreatyGameData.lCivsDemands_Defenders.get(0);
        aPayer.iPaysWarReparationsToCivID = 1;
        a.peaceTreatyGameData.lCivsDemands_Aggressors.get(0).lWarReparationsFromCivsID.add(3);
        CFG.peaceTreatyData = a;

        Equipment.set(3, 0, 100);
        Method capture = terms.getType().getDeclaredMethod("capture", PeaceTreaty_GameData.class, PeaceTreaty_Data.class);
        capture.setAccessible(true);
        terms.set(a.peaceTreatyGameData, capture.invoke(null, a.peaceTreatyGameData, a));
        terms.set(b.peaceTreatyGameData, capture.invoke(null, b.peaceTreatyGameData, b));
        game.lPeaceTreaties.add(new PeaceTreaty_GameData_MessageData(a.peaceTreatyGameData));
        game.lPeaceTreaties.add(new PeaceTreaty_GameData_MessageData(b.peaceTreatyGameData));
        Save_GameData_8 save = new Save_GameData_8();
        save.buildData();
        game.lPeaceTreaties = roundTrip(save, Save_GameData_8.class).lPeaceTreaties;
        CFG.peaceTreatyData = b;
        Equipment.set(3, 0, 200);

        PeaceTreaty_GameData_MessageData row = game.lPeaceTreaties.get(0);
        Field answering = field(PeaceIdentity399.class, "answering");
        answering.set(null, row);
        PeaceIdentity399.nativeSucceeded();
        Map<?, ?> dmz = (Map<?, ?>) field(WarDiplomacyRules.class, "DMZ_PROVINCES").get(null);
        require(dmz.equals(Collections.singletonMap(0, 80)) && game.lPeaceTreaties.size() == 1 &&
                game.lPeaceTreaties.get(0).peaceTreaty_GameData.WAR_TAG.equals("war-b"), "settlement used the other conference");
        require(Equipment.stock(3, 0) == 170 && Equipment.stock(1, 0) == 30 &&
                IndustryRules.country(1).lastCaptured == 30, "frozen equipment amount was not debited correctly");
        PeaceIdentity399.nativeSucceeded();
        require(Equipment.stock(3, 0) == 170 && Equipment.stock(1, 0) == 30, "repeated callback charged equipment twice");
        answering.set(null, null);
        System.out.println("Proposal success callback passed legacy load, terms round-trip, parallel conference and repeated settlement");
    }

    private static void nativePeace(boolean forced) throws Exception {
        Province province = blank(Province.class);
        province.saveProvinceData = new Save_Provinces_GameData();
        province.saveProvinceData.iTrueOwnerOfProvince = 3;
        Province_Army owner = blank(Province_Army.class);
        owner.setCivID(3);
        province.saveProvinceData.lArmies.add(owner);
        Game game = game(6, new Province[]{province});
        Game_Calendar.TURN_ID = 65;
        War_GameData war = new War_GameData(1, 2);
        war.WAR_TAG = "coalition-war";
        war.addDefender(3);
        War_GameData other = new War_GameData(4, 5);
        other.WAR_TAG = "parallel-war";
        set(game, "lWars", new ArrayList<>(Arrays.asList(war, other)));
        set(game, "iWarsSize", 2);
        require(war.getDefenderID(0).getCivID() == 2 && game.getCivsAtWar(1, 3), "missing nonleader war seat");

        PeaceTreaty_Data view = conference(war.WAR_TAG, 1, 3, 100);
        PeaceTreaty_GameData treaty = view.peaceTreatyGameData;
        treaty.lCivsDemands_Defenders.get(0).iPaysWarReparationsToCivID = 1;
        treaty.lCivsDemands_Aggressors.get(0).lWarReparationsFromCivsID.add(3);
        WarDiplomacyRules.conference(view).manualDmz.add(0);
        CFG.peaceTreatyData = view;
        Equipment.set(3, 0, 100);
        DiplomacyManager.sendPeaceTreaty(true, 1, treaty);
        require(game.lPeaceTreaties.size() == 1 && game.lPeaceTreaties.get(0).peaceTreaty_GameData == treaty,
                "native send did not queue the separate offer");
        Save_GameData_8 save = new Save_GameData_8();
        save.buildData();
        game.lPeaceTreaties = roundTrip(save, Save_GameData_8.class).lPeaceTreaties;
        PeaceTreaty_GameData_MessageData row = game.lPeaceTreaties.get(0);
        CFG.peaceTreatyData = conference(other.WAR_TAG, 4, 5, 100);

        if (forced) {
            WarDiplomacyRules.FORCED_PEACE.set(Boolean.TRUE);
            try {
                WarDiplomacyRules.onPeaceTreatySent(row.peaceTreaty_GameData);
            } finally {
                WarDiplomacyRules.FORCED_PEACE.remove();
            }
        } else {
            new Message_PeaceTreaty(1, row.PEACE_TREATY_TAG).onAccept(3);
        }
        require(game.lPeaceTreaties.isEmpty(), "native settlement did not complete, forced=" + forced);
        require(game.getCivsAtWar(1, 2) && !game.getCivsAtWar(1, 3) && game.getCivsAtWar(4, 5),
                "native separate peace touched excluded leader or parallel war");
        List<WarReparations> recipient = game.getCiv(1).civGameData.lWarReparationsGets;
        List<WarReparations> payer = game.getCiv(3).civGameData.lWarReparationsPay;
        require(recipient.size() == 1 && recipient.get(0).iFromCivID == 3 &&
                payer.size() == 1 && payer.get(0).iFromCivID == 1, "native money reparations missing");
        require(Equipment.stock(3, 0) == 70 && Equipment.stock(1, 0) == 30 && WarDiplomacyRules.isDmz(0) &&
                        IndustryRules.country(3).persistedDmz.equals(Collections.singletonMap(0, 95)),
                "proposal equipment or DMZ did not settle, forced=" + forced);
        PeaceIdentity399.force(row.peaceTreaty_GameData);
        DiplomacyManager.acceptPeaceTreaty(3, row.PEACE_TREATY_TAG);
        require(Equipment.stock(1, 0) == 30 && game.getCiv(1).civGameData.lWarReparationsGets.size() == 1,
                "native response replayed reparations");
        System.out.println("Native " + (forced ? "forced" : "message") + " separate peace passed money, equipment and DMZ");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("legacy")) {
            oldSave(args[1]);
            return;
        }
        shore(args[0]);
        pass();
        peace(args[1]);
        nativePeace(false);
        nativePeace(true);
    }
}
