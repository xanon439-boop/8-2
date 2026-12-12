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

        String mode=args[1];
        var settings=allocate(SettingsManager.class);
        CFG.settingsManager=settings;
        settings.TURNS_BETWEEN_AUTOSAVE=0;
        header.tempoClock390=1;
        var two=authoredCountry(); two.sCivTag="FRA_工"; two.sCivName="Target-A";
        civs.lCivsData.add(two);
        diplomacy.lCivsDiploData.add(authoredDiplomacy());
        for (var row:civs.lCivsData) row.lRelation=new ArrayList<Float>(List.of(0f,0f));
        var players=new Save_GameData_5();
        var player=new Save_Player_GameData();
        player.iCivID=1;
        players.lPlayers.add(player);
        object(folder.resolve("copy_5"),players);
        object(folder.resolve("copy_3"),diplomacy);
        int start=5;
        var claim=new WarDiplomacyRules.ClaimState(1,2,start,60);
        while (Claim359.foundAt(claim)<=0) claim=new WarDiplomacyRules.ClaimState(1,2,++start,60);
        int threshold=Claim359.foundAt(claim);
        header.iTurnID=start+threshold;
        var row=civs.lCivsData.get(0);
        row.industry=new IndustryRules.Country();
        row.industry.persistedClaims=new java.util.HashMap<>();
        row.industry.persistedClaims.put(2,Tempo390.packClaim(start,60,threshold,-1));
        object(folder.resolve("copy_1"),header);
        object(folder.resolve("copy_2X"),civs);
        if(mode.startsWith("save")) {
            row.industry.persistedClaims.clear();
            object(folder.resolve("copy_2X"),civs);
            CFG.toast=new Toast();
            CFG.serviceRibbon_Manager=allocate(ServiceRibbon_Manager.class);
            expect(SaveStore399s.load(java.util.Arrays.asList(SaveStore399s.key("copy"),SaveStore399s.key("old")),1,menu),"load A");
            expect(!SaveSafe.loadFailed(),"old save failed");
            if(mode.equals("saveManual") || mode.equals("saveFailed")){ CFG.dialogType=Dialog.SAVE_THE_GAME; CFG.dialog_True(); expect(SaveManager.saveRequest, "request not recorded"); }
            if(mode.equals("saveOptions")){
                // 保存并返回时会缩放地图，重建当前战争栏并关闭选项与省份菜单。
                set(CFG.map, "mapScale", new Map_Scale());
                MenuManager manager = CFG.menuManager;
                manager.INGAME = 1;
                set(manager, "viewID", manager.INGAME);
                manager.INGAME_OPTIONS = 0;
                manager.INGAME_PROVINCE_ACTION = 1;
                manager.INGAME_PROVINCE_ACTION_COLONIZE = 2;
                manager.INGAME_PROVINCE_ACTION_COLONIZE_TECH_REQUIRED = 3;
                manager.INGAME_CURRENT_WARS = 4;
                manager.INGAME_CURRENT_WARS_INFO = 5;
                var panels = new ArrayList<SliderMenu>();
                var order = new ArrayList<Integer>();
                for (int i = 0; i <= manager.INGAME_CURRENT_WARS_INFO; ++i) {
                    panels.add(new SliderMenu());
                    order.add(i);
                }
                set(manager, "menus", List.of(List.of(), panels));
                set(manager, "orderOfMenu", List.of(List.of(), order));
                panels.get(manager.INGAME_OPTIONS).setVisible(true);
                CFG.dialogType=Dialog.SAVE_THE_GAME_OPTIONS;
                CFG.dialog_True();
                expect(SaveManager.saveRequest, "request not recorded");
                expect(!panels.get(manager.INGAME_OPTIONS).getVisible(), "options did not close");
            }
            if(mode.equals("saveFailed")){
                header.iMonth=16;
                object(folder.resolve("copy_1"),header);
                menu.loadGame(0);
                expect(SaveSafe.loadFailed() && SaveManager.saveRequest && "old".equals(SaveManager.saveTag)
                        && Game_Calendar.TURN_ID==16,"failed load dropped pending save");
                System.out.println("PASS rejected load preserves current slot and its pending save");
                return;
            }
            if(mode.equals("saveAuto")){
                settings.TURNS_BETWEEN_AUTOSAVE=5;
                for(int i=0;i<4;i++) SaveManager.trySaveGame();
            }
            System.out.println("mode="+mode+" active="+CampaignIdentity399s.tag(game)+" tag="+SaveManager.saveTag+" turn="+Game_Calendar.TURN_ID+" auto="+settings.TURNS_BETWEEN_AUTOSAVE+" since="+SaveManager.iTurnsSinceLastSave+" pending="+SaveManager.saveRequest+" next="+SaveManager.gameWillBeSavedInNextTurn());
            expect(SaveStore399s.load(java.util.Arrays.asList(SaveStore399s.key("copy"),SaveStore399s.key("old")),0,menu),"load B");
            expect(!SaveSafe.loadFailed(),"Load failed");
            System.out.println("post load active="+CampaignIdentity399s.tag(game)+" tag="+SaveManager.saveTag+" turn="+Game_Calendar.TURN_ID+" auto="+settings.TURNS_BETWEEN_AUTOSAVE+" since="+SaveManager.iTurnsSinceLastSave+" pending="+SaveManager.saveRequest+" next="+SaveManager.gameWillBeSavedInNextTurn());
            expect(!SaveManager.saveRequest && SaveManager.iTurnsSinceLastSave==0, "save state leaked");
            var before=Files.readAllBytes(folder.resolve("copy_1"));
            Game_Calendar.TURN_ID++;
            SaveManager.trySaveGame();
            var after=Files.readAllBytes(folder.resolve("copy_1"));
            System.out.println("copy_1 changed="+!java.util.Arrays.equals(before,after)+" bytes="+before.length+" to "+after.length);
            expect(java.util.Arrays.equals(before,after), "cross-slot write");
            try(var input=new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(after))){
                var reread=(Save_GameData_1)input.readObject();
                System.out.println("copy_1 disk turn="+reread.iTurnID+" original turn="+header.iTurnID);
            }
            System.out.println("after Turn_NewTurn call gameSaved="+SaveManager.gameSaved+" tag="+SaveManager.saveTag+" forced="+SaveManager.forceShowNextPlayerTurnView);
            return;
        }
        System.out.println("mode="+mode+" turn="+header.iTurnID+" start="+start+" threshold="+threshold);
        for(int repeat=0;repeat<3;repeat++){
            if(repeat==2){
                header.sActiveScenarioTag="legacy"; header.iTurnID=11;
                object(folder.resolve("copy_1"),header);
                two.sCivName="Target-B";
                row.industry.persistedClaims.clear();
                object(folder.resolve("copy_2X"),civs);
            }
            expect(SaveStore399s.load(java.util.Arrays.asList(SaveStore399s.key("copy"),SaveStore399s.key("old")),0,menu),"load B");
            expect(!SaveSafe.loadFailed(),"load failed");
            expect(CFG.game==game, "world host changed");
            CFG.gameAction.activeTurnAction=Game_Action.TurnStates.INPUT_ORDERS;
            for(int c=1;c<=2;c++) set(game.getCiv(c),"iNumOfProvinces",1);
            WarDiplomacyRules.ensure();
            Politics356.tick(game);
            var cl=WarDiplomacyRules.getClaim(1,2);
            System.out.println("load #"+repeat+" game="+CampaignIdentity399s.tag(game)+" turn="+Game_Calendar.TURN_ID+" human="+FrontRoster.country()+" progress="+(cl==null?"none":cl.progressTurns)+" rel="+game.getCivRelation_OfCivB(1,2)+"/"+game.getCivRelation_OfCivB(2,1)+" news="+Politics356.NEWS.size());
            if(repeat==2) {
                var items=new java.util.LinkedHashMap<String,Object>();
                var news=Alert352.class.getDeclaredMethod("news",java.util.Map.class);
                news.setAccessible(true);
                news.invoke(null,items);
                expect(items.isEmpty() && Politics356.NEWS.isEmpty(),"previous news leaked");
                for(var item:items.entrySet())System.out.println("alert "+item.getKey()+" "+get(item.getValue(),"lines"));
                break;
            }
            expect(cl.progressTurns==threshold && Claim359.foundAt(cl)==threshold,"claim mismatch");
            Game_Calendar.TURN_ID++;
            MenuManager restoreManager=CFG.menuManager;
            CFG.menuManager=null;
            if(mode.equals("replayTurn"))WarDiplomacyRules.advanceTurn();else Claim359.tick();
            CFG.menuManager=restoreManager;
            expect(game.getCivRelation_OfCivB(1,2)==-5f && game.getCivRelation_OfCivB(2,1)==-15f,"replay mismatch");
            expect(Politics356.NEWS.size()==1,"news count");
            System.out.println("after turn="+Game_Calendar.TURN_ID+" progress="+cl.progressTurns+" rel="+game.getCivRelation_OfCivB(1,2)+"/"+game.getCivRelation_OfCivB(2,1)+" news="+Politics356.NEWS.size()+" done="+field(Claim359.class,"DONE").get(null));
        }
    }
}
