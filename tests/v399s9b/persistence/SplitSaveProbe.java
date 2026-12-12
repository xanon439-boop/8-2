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

    static War_GameData war(int id) throws Exception {
        var war=allocate(War_GameData.class);
        war.WAR_TAG="test-war-"+id;
        set(war,"lAggressors",new ArrayList<>(List.of(new WarCiv_GameData(1))));
        set(war,"lDefenders",new ArrayList<>(List.of(new WarCiv_GameData(2))));
        return war;
    }
    static void endWar(Game game,int id) throws Exception {
        set(game,"lWars",new ArrayList<>(List.of(war(id))));
        set(game,"iWarsSize",1);
        WarDiplomacyRules.recordCombat(1,2,100,1.0,10,false);
        PeaceIdentity399.removeWar(game,0);
    }
    static void countRows(Game game,String phase) throws Exception {
        WarDiplomacyRules.ensure();
        var table=(java.util.Map<?,?>)field(WarDiplomacyRules.class,"LEDGERS").get(null);
        var scores=IndustryRules.country(1).persistedWarScores;
        // 无活动账本时发行版按需分配的可选分数字段可以为 null。
        expect(game.getWarsSize()==0 && table.isEmpty() && (scores==null || scores.isEmpty()),"closed war persisted "+phase);
        System.out.println(phase+" live=0 ledgers=0 persistedScores=0");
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

        String mode=args[1];
        System.out.println("mode="+mode+" active="+CampaignIdentity399s.tag(game)+" turn="+Game_Calendar.TURN_ID+" continue="+SaveManager.gameCanBeContinued);
        if(mode.startsWith("player")||mode.startsWith("legacyPlayer")){
            var players=new Save_GameData_5();
            var player=new Save_Player_GameData();
            player.iCivID=mode.endsWith("Bad")?99:1;
            players.lPlayers.add(player);
            legacy.lPlayers.add(player); object(old.resolve("old"),legacy);
            object(folder.resolve("copy_5"),players);
        }
        if(mode.equals("legacyBadDate")) {
            legacy.iMonth=2;legacy.iDay=30;
            object(old.resolve("old"),legacy);
        }
        if(mode.equals("legacyBadSpeed")) {
            legacy.GAME_SPEED=0;
            object(old.resolve("old"),legacy);
        }
        if(mode.equals("badSpeed")) {
            header.GAME_SPEED=Float.NaN;object(folder.resolve("copy_1"),header);
        }
        if(mode.startsWith("modern")){
            header.tempoClock390=24;
            header.legacyDay399s5=mode.equals("modernBadAnchor")?1051926:1051927;
            header.legacySpeed399s5=mode.equals("modernBadSpeed")?0f:1f;
            object(folder.resolve("copy_1"),header);
        }
        if(mode.startsWith("native") || mode.equals("multiPlayer")){
            header.tempoClock390=1;
            object(folder.resolve("copy_1"),header);
            var two=authoredCountry(); two.sCivTag="FRA_工";
            civs.lCivsData.add(two);
            diplomacy.lCivsDiploData.add(authoredDiplomacy());
            object(folder.resolve("copy_2X"),civs);
            object(folder.resolve("copy_3"),diplomacy);
        }
        if(mode.equals("multiPlayer")) {
            var players=new Save_GameData_5();
            for(int id:new int[]{2,1}){
                var player=new Save_Player_GameData();
                player.iCivID=id;
                players.lPlayers.add(player);
            }
            object(folder.resolve("copy_5"),players);
        }
        if(mode.equals("monthEnd") || mode.equals("yearEnd")){
            header.iMonth=mode.equals("monthEnd")?2:12;
            header.iDay=mode.equals("monthEnd")?28:31;
            object(folder.resolve("copy_1"),header);
        }
        if(mode.equals("invalidDate")) {
            header.iMonth=16;
            header.iDay=47;
            object(folder.resolve("copy_1"),header);
        }
        if(mode.equals("legacySet")){
            var ai=new Save_GameData2(); ai.AI_AGGRESSIVNESS=1.25f;
            object(old.resolve("old_2"), ai);
        }
        Game_Calendar.AI_AGGRESSIVNESS=1.0f;
        var slot=mode.startsWith("legacy")?1:0;
        menu.loadGame(slot);
        if(mode.equals("nativeMixed")) {
            var wars=new Save_GameData_7();
            wars.lWars.add(war(1));
            wars.lWars.add(war(2));
            object(folder.resolve("copy_7"),wars);
            var country=civs.lCivsData.get(0);
            country.industry=new IndustryRules.Country();
            country.industry.persistedWarScores=new java.util.HashMap<>();
            for(int i=1;i<=3;i++) country.industry.persistedWarScores.put("test-war-"+i,new double[]{i,1,0});
            object(folder.resolve("copy_2X"),civs);
            menu.loadGame(slot);
        }
        if(mode.contains("Bad") || mode.equals("invalidDate") || mode.equals("badSpeed")){
            unchanged(game,expectedIdentity,views);
            expect(Game_Calendar.AI_AGGRESSIVNESS==1.0f,"AI changed during preflight");
            System.out.println("PASS rejected before world change: "+mode);
            return;
        }
        expect(!SaveSafe.loadFailed() && SaveManager.gameCanBeContinued,"valid load failed "+mode);
        expect(CampaignIdentity399s.tag(game).equals(slot==1?"legacy":"transferred"),"wrong campaign");
        if(mode.endsWith("Good") && mode.toLowerCase(java.util.Locale.ROOT).contains("player")){
            expect(game.getPlayer(0).getCivID()==1 && game.getCurrentCiv()==game.getCiv(1),"wrong player");
        }
        if(mode.equals("multiPlayer")){
            expect(game.getPlayersSize()==2 && game.getCurrentCiv()==game.getCiv(2),"last country wrong");
            CFG.PLAYER_TURNID=1;
            expect(game.getCurrentCiv()==game.getCiv(1),"player rotation failed");
        }
        if(mode.equals("legacySet")) expect(Game_Calendar.AI_AGGRESSIVNESS==1.25f,"explicit legacy setting");
        if(mode.equals("legacyMissing")) expect(Game_Calendar.AI_AGGRESSIVNESS==0f,"missing legacy setting");
        if(mode.startsWith("native")){
            CFG.toast=new Toast();
            if(mode.equals("nativeClosed")){
                for(int i=1;i<=100;i++){
                    endWar(game,i);
                    if(i==1 || i==10 || i==100){
                        WarDiplomacyRules.syncPersistence();
                        countRows(game,"closed "+i);
                    }
                }
                SaveManager.saveGame();
                expect(SaveManager.gameSaved,"save failed");
                menu.loadGame(0);
                expect(!SaveSafe.loadFailed(),"reload failed");
                countRows(game,"after reload");
            } else if(mode.equals("nativeMixed")){
                WarDiplomacyRules.ensure();
                var scores=IndustryRules.country(1).persistedWarScores;
                expect(scores.size()==2 && !scores.containsKey("test-war-3"),"stale old score");
                PeaceIdentity399.removeWar(game,0);
                SaveManager.saveGame();
                expect(SaveManager.gameSaved,"mixed war save failed");
                menu.loadGame(0);
                expect(!SaveSafe.loadFailed() && game.getWarsSize()==1,"active war missing");
                scores=IndustryRules.country(1).persistedWarScores;
                expect(scores.size()==1 && scores.get("test-war-2")[0]==2,"unrelated score lost");
            } else {
                WarDiplomacyRules.grantReadyClaim(1,2);
                if(!mode.equals("native"))WarDiplomacyRules.syncPersistence();
                boolean remove=mode.startsWith("nativeRemove");
                if(remove)WarDiplomacyRules.removeClaim(1,2);
                if(mode.equals("nativeRemoveSync"))WarDiplomacyRules.syncPersistence();
                // 这个空白世界没有领土，只检查档中是否有宣称，不模拟宣战许可。
                expect((WarDiplomacyRules.getClaim(1,2)!=null)!=remove,"initial claim");
                SaveManager.saveGame();
                expect(SaveManager.gameSaved,"save failed");
                if(mode.equals("nativeCross")) {
                    menu.loadGame(1);
                    expect(!SaveSafe.loadFailed() && WarDiplomacyRules.getClaim(1,2)==null,"claim leaked");
                }
                menu.loadGame(0);
                expect(!SaveSafe.loadFailed(),"reload failed");
                SaveManager.saveGame();
                expect(SaveManager.gameSaved,"immediate resave failed");
                menu.loadGame(0);
                var restored=WarDiplomacyRules.getClaim(1,2);
                expect(!SaveSafe.loadFailed() && (restored!=null)!=remove,"claim mismatch");
                if(!remove) expect(restored.validUntilTurn==23+WarDiplomacyRules.CLAIM_VALID_TURNS,"claim expiry changed");
            }
        }
        System.out.println("PASS "+mode);
    }
}
