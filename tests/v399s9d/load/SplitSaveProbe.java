package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.io.ObjectOutputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import static age.of.civilizations2.jakowski.lukasz.RuntimeFiles.*;

public final class SplitSaveProbe {
    private static void object(Path path, Object value) throws Exception {
        try (var stream = new ObjectOutputStream(Files.newOutputStream(path))) { stream.writeObject(value); }
    }

    private static void timelapse(Path folder, String tag) throws Exception {
        Path ts = folder.resolve("TS");
        Files.createDirectories(ts);
        object(ts.resolve(tag + "_O"), new Timelapse_Owners_GameData());
        object(ts.resolve(tag + "_T"), new Timelapse_GameData());
        object(ts.resolve(tag + "_S"), new Timelapse_Stats_GameData());
    }

    private static Save_Civ_GameData authoredCountry() {
        Civilization civilization = new Civilization("GER_保", 40, 90, 120, -1, 1);
        Save_Civ_GameData country = civilization.civGameData;
        country.sCivName = "Save fixture";
        return country;
    }

    private static Save_Provinces_GameData neutralProvince() {
        Save_Provinces_GameData province = new Save_Provinces_GameData();
        province.lArmies.add(new Province_Army(0, 0, 0));
        province.iCivsSize = 1;
        return province;
    }

    private static Save_CivDiplo_GameData authoredDiplomacy() throws Exception {
        Save_CivDiplo_GameData diplomacy = allocate(Save_CivDiplo_GameData.class);
        diplomacy.lDefensivePact = new ArrayList<>();
        diplomacy.lGuarantee = new ArrayList<>();
        diplomacy.lMilitirayAccess = new ArrayList<>();
        diplomacy.lNonAggressionPacts = new ArrayList<>();
        diplomacy.lTruce = new ArrayList<>();
        return diplomacy;
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        var gl = (GL20) Proxy.newProxyInstance(GL20.class.getClassLoader(), new Class<?>[] {GL20.class},
                (dummy, method, values) -> method.getReturnType() == int.class ? 0 : null);
        Gdx.gl20 = Gdx.gl = gl;
        Path local = root.resolve("local");
        configure(local, root.resolve("internal"), true);
        Game_Scenarios rows = CFG.game.getGameScenarios();
        Game game = new Game();
        CFG.game = game;
        set(game, "gameScenarios", rows);
        BitmapFont font = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        CFG.fontArmy = CFG.fontBorder = CFG.fontMain = CFG.fontNumber = CFG.fontSpec = font;
        CFG.viewsManager = new ViewsManager();
        CFG.gameAction = new Game_Action();
        CFG.menuManager = allocate(MenuManager.class);
        set(CFG.menuManager, "menus", List.of());
        set(CFG.menuManager, "viewID", 83);
        CFG.timelapseManager = new TimelapseManager();
        CFG.eventsManager = new EventsManager();
        CFG.holyRomanEmpire_Manager = allocate(HolyRomanEmpire_Manager.class);
        CFG.game_NextTurnUpdate = new Game_NextTurnUpdate();
        CFG.plagueManager = allocate(PlagueManager.class);
        CFG.plagueManager.lPlagues_INGAME = new ArrayList<>();
        CFG.ideologiesManager = new Ideologies_Manager();
        CFG.langManager = new LanguageManager("");
        Ideology ideology = allocate(Ideology.class);
        ideology.AI_TYPE = "";
        set(ideology, "extraTag", "保");
        set(ideology, "sName", "Fixture government");
        set(CFG.ideologiesManager, "lIdeologies", List.of(ideology));
        CFG.palletManager = allocate(Pallet_Manager.class);
        set(CFG.map, "mapBG", allocate(Map_BG.class));
        set(CFG.map, "mapCoordinates", new Map_Coordinates());
        set(CFG.map, "mapScroll", allocate(Map_Scroll.class));
        CFG.gameAges = allocate(Game_Ages.class);
        set(CFG.gameAges, "lAges", List.of(allocate(Age.class)));
        set(CFG.gameAges, "iAgesSize", 1);
        var map = new ArrayList<Province>();
        for (int i = 0; i < 2; ++i) {
            var p = allocate(Province.class);
            p.saveProvinceData = neutralProvince();
            set(p, "iProvinceID", i);
            set(p, "iPointsSize", 3);
            set(p, "lPointsX", List.of((short) (i*10), (short) (i*10+5), (short) (i*10)));
            set(p, "lPointsY", List.of((short) 0,(short) 0,(short) 5));
            set(p, "lNeighboringProvinces", new ArrayList<Integer>());
            set(p, "seaProvince", true);
            map.add(p);
        }
        set(game, "lProvinces", map);
        set(game, "iProvincesSize", 2);
        CFG.oAI = new AI();
        ResourceGeometryCache.invalidate();
        set(rows, "lScenarios_TagsList", List.of("playing", "transferred", "legacy"));
        set(rows, "isInternal", List.of(false, false, false));
        set(rows, "lScenarios_Year", List.of(1939, 1440, 1780));
        set(rows, "lScenarios_Month", List.of(1, 10, 5));
        set(rows, "lScenarios_Day", List.of(1, 10, 6));
        game.setScenarioID(0);
        expect(recordStart(game), "source fixture failed to start");
        rows.sActiveScenarioTag = "playing";
        SaveManager.saveTag = "ongoing";
        SaveManager.gameCanBeContinued = true;
        Game_Calendar.TURN_ID = 52;
        Game_Calendar.currentYear = 1939;

        var header = new Save_GameData_1();
        header.iTurnID = 23;
        header.GAME_SPEED = 1.0f;
        header.iYear = 1440;
        header.iMonth = 10;
        header.iDay = 10;
        CampaignIdentity399s.capture(header);
        header.sActiveScenarioTag = "transferred";
        header.scenarioOpening399s = 14401010;
        set(header, "scenarioRules399s", null);
        var provinces = new Save_GameData_4();
        provinces.lProvincesData = new ArrayList<>(List.of(neutralProvince(), neutralProvince()));
        Path folder = local.resolve("saves/games/Earth/copy");
        Files.createDirectories(folder);
        Files.write(local.resolve("saves/games/Earth/Age_of_Civilizations"),
                "copy;old;".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        object(folder.resolve("copy_1"), header);
        object(folder.resolve("copy_4"), provinces);

        Game_NewGame menu = allocate(Game_NewGame.class);
        CFG.gameNewGame = menu;


        Save_GameData_2 civs = new Save_GameData_2();
        civs.lCivsData.add(authoredCountry());
        object(folder.resolve("copy_2X"), civs);
        Save_GameData_3 diplomacy = new Save_GameData_3();
        diplomacy.lCivsDiploData.add(authoredDiplomacy());
        object(folder.resolve("copy_3"), diplomacy);
        object(folder.resolve("copy_5"), new Save_GameData_5());
        object(folder.resolve("copy_6"), new Save_GameData_6());
        object(folder.resolve("copy_7"), new Save_GameData_7());
        object(folder.resolve("copy_8"), new Save_GameData_8());
        object(folder.resolve("copy_9"), new Save_GameData_9());
        Save_GameData_10 empire = new Save_GameData_10();
        empire.holyRomanEmpire_GameData = new HolyRomanEmpire_GameData();
        object(folder.resolve("copy_10"), empire);
        Save_GameData_11 events = new Save_GameData_11();
        events.eventsGameData = new Events_GameData();
        object(folder.resolve("copy_11"), events);
        timelapse(folder, "copy");
        object(folder.resolve("copy_2"), new Save_GameData2());
        Save_GameData legacy = new Save_GameData();
        legacy.sActiveScenarioTag = "legacy";
        legacy.scenarioSource399s = CampaignIdentity399s.LOCAL;
        legacy.scenarioOpening399s = 17800506;
        legacy.iTurnID = 16;
        legacy.GAME_SPEED = 1;
        legacy.iYear = 1780;
        legacy.iMonth = 5;
        legacy.iDay = 6;
        legacy.lCivsData.add(authoredCountry());
        legacy.lCivsDiploData.add(authoredDiplomacy());
        legacy.holyRomanEmpire_GameData = empire.holyRomanEmpire_GameData;
        legacy.eventsGameData = events.eventsGameData;
        legacy.lProvincesData = provinces.lProvincesData;
        Path old = folder.getParent().resolve("old");
        timelapse(old, "old");
        object(old.resolve("old"), legacy);

        String mode = args[1];
        boolean single = mode.endsWith("Old");
        int choice = single ? 1 : 0;
        CFG.settingsManager = allocate(SettingsManager.class);
        CFG.settingsManager.TURNS_BETWEEN_AUTOSAVE = 1;
        header.tempoClock390 = 1;
        var two = authoredCountry();
        two.sCivTag = "FRA_工";
        two.sCivName = "Target-A";
        civs.lCivsData.add(two);
        diplomacy.lCivsDiploData.add(authoredDiplomacy());
        for (var row : civs.lCivsData) row.lRelation = new ArrayList<Float>(List.of(0f, 0f));
        var players = new Save_GameData_5();
        var player = new Save_Player_GameData();
        player.iCivID = 1;
        players.lPlayers.add(player);
        object(folder.resolve("copy_5"), players);
        object(folder.resolve("copy_3"), diplomacy);
        object(folder.resolve("copy_2X"), civs);
        CFG.toast = new Toast();
        CFG.serviceRibbon_Manager = allocate(ServiceRibbon_Manager.class);
        menu.loadGame(0);
        expect(!SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 23, "source");
        header.iTurnID = legacy.iTurnID = 41;
        header.sActiveScenarioTag = "candidate";
        legacy.lCivsData = civs.lCivsData;
        legacy.lCivsDiploData = diplomacy.lCivsDiploData;
        legacy.lPlayers = players.lPlayers;
        String tag = single ? "old" : "copy";
        Path slot = single ? old : folder;
        if (mode.equals("shadowOld")) {
            Path shadow = root.resolve("internal/saves/games/Earth/old");
            Files.createDirectories(shadow);
            object(shadow.resolve("old_1"), header);
            object(old.resolve("old_2"), new Save_GameData2());
        }
        object(folder.resolve("copy_1"), header);
        object(old.resolve("old"), legacy);
        if (mode.startsWith("malformed")) {
            SaveManager.saveRequest = true;
            SaveManager.iTurnsSinceLastSave = 7;
            for (String fault : List.of("tag", "truce", "truceNull", "truceBad", "armyNull", "armyMissing",
                    "armyEmpty", "armyCount", "armyBad", "relation", "relationNull", "relationNan", "event",
                    "eventRows", "eventCount", "dmzNull", "dmzKey", "dmzBad", "claimKey", "claimTarget",
                    "claimNull", "claimLength", "claimExpiry", "claimFlag")) {
                var country = authoredCountry();
                country.lRelation = new ArrayList<Float>(List.of(0f, 0f));
                var province = neutralProvince();
                var dip = authoredDiplomacy();
                var state = new IndustryRules.Country();
                state.persistedDmz = new java.util.HashMap<>();
                state.persistedClaims = new java.util.HashMap<>();
                country.industry = state;
                events.eventsGameData = new Events_GameData();
                switch (fault) {
                    case "tag": country.sCivTag = null; break;
                    case "truce": dip.lTruce = null; break;
                    case "truceNull": dip.lTruce.add(null); break;
                    case "truceBad": dip.lTruce.add(new Save_CivDiploInfo_GameData(3, 1)); break;
                    case "armyNull": province.lArmies.set(0, null); break;
                    case "armyMissing": province.lArmies = null; break;
                    case "armyEmpty": province.lArmies.clear(); break;
                    case "armyCount": province.iCivsSize = 3; break;
                    case "armyBad": province.lArmies.set(0, new Province_Army(3, 0, 0)); break;
                    case "relation": country.lRelation = null; break;
                    case "relationNull": country.lRelation.set(1, null); break;
                    case "relationNan": country.lRelation.set(1, Float.NaN); break;
                    case "event": events.eventsGameData = null; break;
                    case "eventRows": events.eventsGameData.lEvents = null; break;
                    case "eventCount": events.eventsGameData.iEventsSize = 1; break;
                    case "dmzNull": state.persistedDmz.put(0, null); break;
                    case "dmzKey": state.persistedDmz.put(null, 123); break;
                    case "dmzBad": state.persistedDmz.put(2, 123); break;
                    case "claimKey": state.persistedClaims.put(null, Tempo390.packClaim(5, 60, 10, -1)); break;
                    case "claimTarget": state.persistedClaims.put(3, Tempo390.packClaim(5, 60, 10, -1)); break;
                    case "claimNull": state.persistedClaims.put(2, null); break;
                    case "claimLength": state.persistedClaims.put(2, new int[]{1, 2, 3}); break;
                    case "claimExpiry": state.persistedClaims.put(2, Tempo390.packClaim(5, 60, 10, -2)); break;
                    case "claimFlag": state.persistedClaims.put(2, new int[]{5, 60, 10, -1, 3, 2}); break;
                    default: throw new AssertionError(fault);
                }
                civs.lCivsData.set(0, country);
                provinces.lProvincesData.set(0, province);
                diplomacy.lCivsDiploData.set(0, dip);
                legacy.eventsGameData = events.eventsGameData;
                if (single) object(old.resolve("old"), legacy);
                else {
                    object(folder.resolve("copy_2X"), civs);
                    object(folder.resolve("copy_3"), diplomacy);
                    object(folder.resolve("copy_4"), provinces);
                    object(folder.resolve("copy_11"), events);
                }
                menu.loadGame(choice);
                expect(SaveSafe.loadFailed() && "transferred".equals(CampaignIdentity399s.tag(game))
                        && Game_Calendar.TURN_ID == 23 && SaveManager.saveRequest
                        && SaveManager.iTurnsSinceLastSave == 7 && "copy".equals(SaveManager.saveTag), fault);
                expect(game.getCivRelation_OfCivB(1, 2) == 0 && game.getProvince(0).getCivID() == 0
                        && CFG.eventsManager.getEventsSize() == 0, "source damaged by " + fault);
                System.out.println("rejected " + mode + " " + fault);
            }
            return;
        }
        if (mode.startsWith("tables")) {
            set(CFG.map, "iMAP_NUM_OF_PROVINCES", List.of(2));
            var state = new IndustryRules.Country();
            state.persistedClaims = new java.util.HashMap<>();
            state.persistedDmz = new java.util.HashMap<>();
            state.persistedDmz.put(0, 89);
            civs.lCivsData.get(0).industry = state;
            for (int size : List.of(4, 5, 6)) {
                state.persistedClaims.put(2, java.util.Arrays.copyOf(new int[]{5, 60, 10, -1, 3, 1}, size));
                if (single) object(old.resolve("old"), legacy);
                else object(folder.resolve("copy_2X"), civs);
                menu.loadGame(choice);
                expect(!SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 41, "claim format " + size);
                for (int id = 1; id <= 2; id++) set(game.getCiv(id), "iNumOfProvinces", 1);
                WarDiplomacyRules.ensure();
                expect(Integer.valueOf(89).equals(WarDiplomacyRules.DMZ_PROVINCES.get(0)), "active DMZ missing");
                expect(WarDiplomacyRules.getClaim(1, 2) != null, "claim missing " + size);
            }
            return;
        }
        menu.loadGame(choice);
        expect(!SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 41 && tag.equals(SaveManager.saveTag), mode);
        if (mode.equals("shadowOld")) return;
        Path dir = slot.resolve("TS/TURN");
        Path index = dir.resolve("Age_of_Civilizations");
        Path first = dir.resolve(tag + "_C_0");
        Path next = dir.resolve(tag + "_C_1");
        save(1);
        byte[] original = Files.readAllBytes(first);
        if (mode.equals("oneBased")) {
            Files.move(first, next);
            Files.write(index, "1".getBytes());
            first = next;
            next = dir.resolve(tag + "_C_2");
        }
        if (mode.startsWith("missing")) Files.delete(index);
        if (mode.startsWith("broken")) Files.write(index, "x".getBytes());
        if (mode.equals("partial")) Files.copy(first, dir.resolve(tag + "_C_2"));
        if (mode.equals("invalid")) Files.write(index, "8".getBytes());
        Game_Calendar.TURN_ID = 59;
        menu.loadGame(choice);
        if (mode.equals("partial") || mode.equals("invalid")) {
            expect(SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 59 && !Files.exists(next), "incomplete frames");
            expect(java.util.Arrays.equals(original, Files.readAllBytes(first)), "partial changed file");
            return;
        }
        expect(!SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 42, "midload");
        replay(1);
        if (mode.startsWith("missing")) expect(!Files.exists(index), "reading should not write index");
        if (mode.startsWith("broken")) expect("x".equals(new String(Files.readAllBytes(index))), "premature repair");
        save(2);
        expect(java.util.Arrays.equals(original, Files.readAllBytes(first)), "overwrote first frame");
        String expectedIndex = mode.equals("oneBased") ? "2" : "1";
        expect(expectedIndex.equals(new String(Files.readAllBytes(index))) && Files.exists(next), "missing second frame");
        if (mode.startsWith("downgrade")) {
            Files.delete(slot.resolve(tag + "_1"));
            menu.loadGame(choice);
            expect(SaveSafe.loadFailed() && Game_Calendar.TURN_ID == 43, "silent rollback");
            if (single) expect(Files.exists(old.resolve("old")), "lost original legacy data");
            return;
        }
        if (mode.equals("stale")) {
            Files.write(index, "0".getBytes());
            byte[] second = Files.readAllBytes(next);
            save(1);
            expect(java.util.Arrays.equals(second, Files.readAllBytes(next))
                    && "2".equals(new String(Files.readAllBytes(index))), "overwrote second frame");
        }
        menu.loadGame(choice);
        expect(!SaveSafe.loadFailed() && Game_Calendar.TURN_ID == (mode.equals("stale") ? 44 : 43), "reload");
        replay(mode.equals("stale") ? 3 : 2);
    }

    private static void save(int marker) {
        var changes = new ArrayList<Timelapse_TurnChanges>();
        changes.add(new Timelapse_TurnChanges(0, marker, false));
        CFG.timelapseManager.timelapseTurnChanges.lTurnChanges.add(changes);
        Game_Calendar.TURN_ID++;
        SaveManager.trySaveGame();
        expect(SaveManager.gameSaved && SaveManager.iTurnsSinceLastSave == 0, "auto-save");
    }

    private static void replay(int count) {
        CFG.timelapseManager.buildTimeline();
        int seen = 0;
        for (var changes : CFG.timelapseManager.timelineOwners_Changes.lTurnChanges) {
            for (var change : changes) expect(change.iToCivID == 1 + (seen++ % 2), "frame order");
        }
        expect(seen == count, "replayed " + seen + " / " + count);
    }
}
