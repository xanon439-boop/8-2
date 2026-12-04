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

    private static void unchanged(Game game, CampaignIdentity399s.Identity identity, ViewsManager views) throws Exception {
        expect(SaveSafe.loadFailed() && game.campaignIdentity399s == identity
                && CampaignIdentity399s.tag(game).equals("playing") && "ongoing".equals(SaveManager.saveTag)
                && SaveManager.gameCanBeContinued && Game_Calendar.currentYear == 1939 && Game_Calendar.TURN_ID == 52
                && CFG.viewsManager == views && get(CFG.menuManager, "viewID").equals(83),
                "invalid save changed the current campaign or view state");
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

    private static Object prepare(Game game, int slot) throws Exception {
        var binder = Class.forName("age.of.civilizations2.jakowski.lukasz.CampaignSaveRead399s");
        var stage = binder.getDeclaredMethod("prepare", Game.class, int.class, boolean.class);
        stage.setAccessible(true);
        return stage.invoke(null, game, slot, false);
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
        var expectedIdentity = game.campaignIdentity399s;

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
        ViewsManager views = CFG.viewsManager;
        game.loadSavedGame_NEW(0);
        unchanged(game, expectedIdentity, views);
        Game_NewGame menu = allocate(Game_NewGame.class);
        CFG.gameNewGame = menu;
        menu.loadGame(0);
        unchanged(game, expectedIdentity, views);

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
        Path corrupt = folder.resolve("copy_11");
        byte[] valid = Files.readAllBytes(corrupt);
        object(corrupt, new Save_GameData_6());
        menu.loadGame(0);
        unchanged(game, expectedIdentity, views);
        Files.write(corrupt, valid);
        System.out.println("PASS missing _2X and wrong _11 leave all prior state and Continue intact");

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

        var preparedSplit = prepare(game, 0);
        var preparedLegacy = prepare(game, 1);
        expect(preparedSplit != null && preparedLegacy != null, "complete save preflight failed");
        var splitParts = (java.util.Map<?, ?>) get(preparedSplit, "parts");
        var focus = (Save_Game_Zetvl) splitParts.get("copy_Zetvl");
        expect(splitParts.size() == 16 && focus != null && focus.lCivsFocusData.size() == 1
                && focus.lCivsFocusData.get(0).civTag.equals("GER_保"), "missing decoded split records or wrong optional focus fallback");
        expect(((java.util.Map<?, ?>) get(preparedLegacy, "parts")).size() == 4
                && game.campaignIdentity399s == expectedIdentity && Game_Calendar.TURN_ID == 52,
                "legacy preparation changed the current session");
        System.out.println("PASS complete split and legacy monolith decoded with all required auxiliary data");

        menu.loadGame(0);
        expect(!SaveSafe.loadFailed() && CampaignIdentity399s.tag(game).equals("transferred")
                && Game_Calendar.TURN_ID == 23 && Game_Calendar.currentYear == 1440
                && "copy".equals(SaveManager.saveTag) && game.getCiv(1).civFocus != null
                && SaveManager.gameCanBeContinued, "complete split save without _Zetvl did not load");
        System.out.println("PASS complete split save loads through Game_NewGame.loadGame with synthesized optional focus rows");

        menu.loadGame(1);
        expect(!SaveSafe.loadFailed() && CampaignIdentity399s.tag(game).equals("legacy")
                && Game_Calendar.TURN_ID == 16 && Game_Calendar.currentYear == 1780
                && "old".equals(SaveManager.saveTag) && game.getCiv(1).civFocus != null
                && SaveManager.gameCanBeContinued, "complete legacy monolith did not load");
        System.out.println("PASS complete legacy save loads through the same entry with optional _2 absent");
    }
}
