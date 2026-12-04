package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.I18NBundle;
import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ScenarioProbe {
    private static final String SCENARIOS = "map/Earth/scenarios/";
    private static Game game;
    private static Scenario_GameData scenario;
    private static List<Integer> openingOwners;
    private static int usa;
    private static int workers;
    private static int union;
    private static int germany;

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void field(Object receiver, String key, Object value) throws Exception {
        Field target = receiver.getClass().getDeclaredField(key);
        target.setAccessible(true);
        target.set(receiver, value);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> allocator = Class.forName("sun.misc.Unsafe");
        for (Field field : allocator.getDeclaredFields()) {
            if (field.getType() == allocator && Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                return type.cast(allocator.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
            }
        }
        throw new IllegalStateException("test allocator is unavailable");
    }

    private static void emptyCollections(Object receiver) throws Exception {
        for (Field target : receiver.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(target.getModifiers())) continue;
            target.setAccessible(true);
            if (target.get(receiver) != null) continue;
            if (target.getType() == List.class) target.set(receiver, new ArrayList<>());
            if (target.getType() == Map.class) target.set(receiver, new HashMap<>());
        }
    }

    private static <T> T read(Path path, Class<T> type) throws Exception {
        try (ObjectInputStream stream = new ObjectInputStream(java.nio.file.Files.newInputStream(path))) {
            return type.cast(stream.readObject());
        }
    }

    private static void setup(Path internal) throws Exception {
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (instance, method, args) -> new FileHandle(internal.resolve((String) args[0]).toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class},
                (instance, method, args) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getName().equals("error") && args.length == 3) {
                        ((Throwable) args[2]).printStackTrace(System.out);
                    }
                    return null;
                });
        Path source = internal.resolve(SCENARIOS + "kaissreich");
        scenario = read(source.resolve("kaissreich"), Scenario_GameData.class);
        openingOwners = read(source.resolve("kaissreich_PD"), Scenario_GameData_Province2.class).lProvinceOwners;
        usa = index("USA_自");
        workers = index("CSA_工");
        union = index("CSACW");
        germany = index("GER_保");
        check(scenario.lCivsCapitals.get(workers - 1) == -1 && scenario.lCivsCapitals.get(union - 1) == -1,
                "civil war faction visible at opening");

        game = new Game();
        CFG.game = game;
        Field render = CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, Proxy.newProxyInstance(render.getType().getClassLoader(),
                new Class<?>[]{render.getType()}, (receiver, method, args) -> null));
        CFG.eventsManager = new EventsManager();
        FileHandle labels = Gdx.files.internal("scenario_test_labels");
        labels.sibling(labels.name() + ".properties").writeString("CivAIsNowAtWarWithCivB=At war\n", false, "UTF-8");
        I18NBundle.setExceptionOnMissingKey(false);
        CFG.langManager = allocate(LanguageManager.class);
        emptyCollections(CFG.langManager);
        field(CFG.langManager, "bundle", I18NBundle.createBundle(labels));
        CFG.langManager.updateKeyOutput();
        CFG.fontMain = new BitmapFont(new BitmapFont.BitmapFontData(), new TextureRegion(), false);
        CFG.gameAction = new Game_Action();
        CFG.game_NextTurnUpdate = new Game_NextTurnUpdate();
        CFG.map = allocate(AoCMap.class);
        field(CFG.map, "sMAP_TAGS", List.of("Earth"));
        field(CFG.map, "MAP_WORLD_MAP", List.of(false));
        field(CFG.map, "iMAP_DEFAULT_SCALE", List.of(1));
        field(CFG.map, "iMAP_SCALE", List.of(1));
        field(CFG.map, "iMAP_NUM_OF_PROVINCES", List.of(openingOwners.size()));
        field(CFG.map, "mapBG", allocate(Map_BG.class));
        field(CFG.map.getMapBG(), "iMaxDistance", openingOwners.size());
        CFG.ideologiesManager = allocate(Ideologies_Manager.class);
        field(CFG.ideologiesManager, "lIdeologies", List.of(allocate(Ideology.class)));
        CFG.oAI = new AI();
        CFG.oAI.PLAYABLE_PROVINCES = openingOwners.size();
        CFG.timelapseManager = new TimelapseManager();
        CFG.timelapseManager.newTurn();
        CFG.historyManager = allocate(HistoryManager.class);
        CFG.timelapseManager.timelapseStatsGD.lHistory = new ArrayList<>();
        CFG.historyManager.addNewTurn();
        CFG.eventsManager.eventsGD = read(source.resolve("events/kaissreich_E"), Events_GameData.class);

        List<Civilization> civilizations = new ArrayList<>();
        for (int id = 0; id <= scenario.lCivsTags.size(); id++) {
            Civilization civ = allocate(Civilization.class);
            emptyCollections(civ);
            civ.civGameData = new Save_Civ_GameData();
            civ.civGameData.sCivTag = id == 0 ? "" : scenario.lCivsTags.get(id - 1);
            civ.civGameData.sCivName = civ.civGameData.sCivTag;
            civ.civGameData.iPuppetOfCivID = id;
            civ.civGameData.iCapitalProvinceID = id == 0 ? -1 : scenario.lCivsCapitals.get(id - 1);
            civ.civGameData.civilization_Diplomacy_GameData = new Civilization_Diplomacy_GameData();
            civ.civGameData.industry = new IndustryRules.Country();
            field(civ, "iCivID", id);
            civilizations.add(civ);
        }
        field(game, "lCivs", civilizations);
        field(game, "iCivsSize", civilizations.size());
        List<Province> provinces = new ArrayList<>();
        for (int id = 0; id < openingOwners.size(); id++) {
            int owner = openingOwners.get(id);
            Province province = allocate(Province.class);
            emptyCollections(province);
            Save_Provinces_GameData data = new Save_Provinces_GameData();
            data.iTrueOwnerOfProvince = owner;
            data.lArmies.add(new Province_Army(owner, 0, id));
            data.iCivsSize = 1;
            field(province, "iProvinceID", id);
            field(province, "saveProvinceData", data);
            province.setPopulationData(new Province_Population());
            provinces.add(province);
            if (owner > 0) civilizations.get(owner).addProvince_Just(id);
        }
        field(game, "lProvinces", provinces);
        field(game, "iProvincesSize", provinces.size());
        field(game, "lPlayers", List.of(new Player(germany)));
        field(game, "iPlayersSize", 1);
        for (int id = 0; id < civilizations.size(); id++) {
            Civilization civ = civilizations.get(id);
            for (int other = 0; other < civilizations.size(); other++) civ.updateDiplomacy_AfterAddingCivilization();
        }
        Game_Scenarios catalog = allocate(Game_Scenarios.class);
        catalog.lScenarios_TagsList = List.of("kaissreich", "renamed", "empty");
        field(catalog, "lScenarios_Events", List.of(14, 14, 0));
        field(catalog, "isInternal", List.of(true, true, true));
        field(game, "gameScenarios", catalog);
        game.setScenarioID(0);
        field(game, "lWars", new ArrayList<War_GameData>());
        IndustryRules.indexedGame = game;
    }

    private static int index(String tag) {
        return scenario.lCivsTags.indexOf(tag) + 1;
    }

    private static Event_GameData event(String id) {
        return CFG.eventsManager.eventsGD.lEvents.stream().filter(row -> id.equals(row.getEventTag()))
                .findFirst().orElseThrow(() -> new AssertionError("event missing: " + id));
    }

    private static void date(int year, int month, int day) {
        Game_Calendar.currentYear = year;
        Game_Calendar.currentMonth = month;
        Game_Calendar.currentDay = day;
        Game_Calendar.TURN_ID++;
    }

    private static void decide(Event_GameData event, int choice) {
        check(EventEffects.apply(event.lDecisions.get(choice)), "native decision did not settle: " + event.getEventTag());
        game.getCiv(event.getCivID()).addEvent_DecisionTaken(event.getEventTag() + "_" + choice);
    }

    private static void opening() {
        check(CFG.eventsManager.eventsGD.iEventsSize == 14, "incorrect native event count");
        date(1936, 1, 1);
        OrdinaryEventWindow399.opening();
        OrdinaryEventWindow399.scan(CFG.eventsManager);
        String[] opening = {"ger", "fra", "eng", "can", "aus", "rus", "usa", "jap"};
        for (String country : opening) {
            Event_GameData row = event("kr_" + country + "_opening");
            check(row.getWasFired() && game.getCiv(row.getCivID()).getEventsToRunSize() == 1,
                    "opening event not queued for " + country);
            check(row.lDecisions.size() == 2 && !row.lDecisions.get(0).lOutcomes.isEmpty()
                    && !row.lDecisions.get(1).lOutcomes.isEmpty(), "opening choices have no effects " + country);
        }
        check(!event("kr_usa_civil_war").getWasFired() && !event("kr_usa_victory").getWasFired(),
                "civil war unexpectedly active at opening");
        System.out.println("PASS native opening queues two effective choices for all eight majors");
    }

    private static void civilWar() throws Exception {
        Event_GameData outbreak = event("kr_usa_civil_war");
        Event_GameData confirmed = event("kr_usa_civil_war_confirmed");
        Event_GameData victory = event("kr_usa_victory");
        date(1937, 3, 1);
        OrdinaryEventWindow399.scan(CFG.eventsManager);
        check(!outbreak.getWasFired() && !EventLogic.event(victory), "calendar and peace granted false victory");
        if (focusHooks()) {
            FocusTrees.state(usa).completed.add("USA_president_borah");
            check(!FocusTrees.canStart(usa, focus("usa", "USA_victory_in_the_civil_war")),
                    "focus unlocked in a peaceful, elected United States");
            FocusTrees.state(usa).completed.clear();
        }

        if (focusHooks()) {
            List<FocusTrees.Node> candidates = List.of(focus("usa", "USA_president_borah"),
                    focus("usa", "USA_president_landon"), focus("usa", "USA_president_olson"),
                    focus("usa", "USA_president_long"));
            check(FocusTrees.aiPickFocus(usa, candidates) == candidates.get(2), "US AI disregarded route weights");
            check(FocusTrees.start(usa, candidates.get(2).id), "US election focus did not start");
        } else {
            CFG.eventsManager.runEvent_Tag("kr_usa_inauguration");
        }
        check(event("kr_usa_inauguration").getWasFired(), "presidential completion did not queue inauguration");
        decide(event("kr_usa_inauguration"), 0);
        date(1937, 3, 4);
        OrdinaryEventWindow399.scan(CFG.eventsManager);
        check(outbreak.getWasFired() && !EventLogic.event(victory), "president alone granted victory");
        CFG.SPECTATOR_MODE = true;
        decide(outbreak, 0);
        CFG.SPECTATOR_MODE = false;
        check(game.getCivsAtWar(usa, workers) && game.getCivsAtWar(usa, union), "war declaration missing");
        check(WarDiplomacyRules.findWar(usa, workers) != null && WarDiplomacyRules.findWar(usa, union) != null,
                "native war records missing");
        check(game.getProvince(2186).getCivID() == workers && game.getProvince(821).getCivID() == union,
                "secession did not transfer territory");
        check(game.getProvince(2186).getArmyCivID(workers) > 0 && game.getProvince(821).getArmyCivID(union) > 0,
                "civil war factions lack troops");
        check(game.getCiv(workers).getCapitalProvinceID() == 2186 && game.getCiv(union).getCapitalProvinceID() == 821,
                "civil war faction capitals missing");
        date(1937, 3, 7);
        OrdinaryEventWindow399.scan(CFG.eventsManager);
        check(confirmed.getWasFired(), "actual war was not recorded");
        decide(confirmed, 0);
        check(!EventLogic.event(victory), "active civil war granted false victory");

        game.setCivRelation_OfCivB(usa, workers, 0);
        game.setCivRelation_OfCivB(usa, union, 0);
        game.getCiv(usa).setIsAtWar(false);
        check(!EventLogic.event(victory), "white peace granted false victory");
        for (Event_Outcome outcome : outbreak.lDecisions.get(0).lOutcomes) {
            if (outcome instanceof Event_Outcome_ChangeOwner) {
                for (int id : ((Event_Outcome_ChangeOwner) outcome).getProvinces()) {
                    game.getProvince(id).setCivID(usa, false);
                    game.getProvince(id).setTrueOwnerOfProvince(usa);
                }
            }
        }
        date(1937, 3, 10);
        OrdinaryEventWindow399.scan(CFG.eventsManager);
        check(victory.getWasFired(), "annexation and restored peace did not grant federal victory");
        decide(victory, 0);
        Save_Civ_GameData after = (Save_Civ_GameData) CFG.deserialize(CFG.serialize(game.getCiv(usa).civGameData));
        check(after.lEvents_DecisionsTaken.contains("kr_usa_victory_0"), "save lost victory history");
        if (focusHooks()) {
            game.getCiv(usa).civGameData = after;
            FocusTrees.resetSession();
            check(FocusTrees.canStart(usa, focus("usa", "USA_victory_in_the_civil_war")),
                    "recorded victory unavailable after save/load");
        }
        System.out.println("PASS actual native outbreak starts two wars and creates troops; white peace fails and reunification records victory");
    }

    private static FocusTrees.Node focus(String tree, String id) {
        FocusTrees.ensureLoaded();
        FocusTrees.Node result = FocusTrees.findNode(FocusTrees.TREES.get(tree), id);
        if (result == null) throw new AssertionError("focus missing: " + id);
        return result;
    }

    private static boolean focusHooks() {
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioFocusHooks399s");
            return true;
        } catch (ClassNotFoundException baseline) {
            return false;
        }
    }

    private static void coalition() throws Exception {
        date(1937, 5, 1);
        FocusTrees.state(germany).completed.add("GER_von_schleicher_cabinet");
        List<FocusTrees.Node> cabinets = List.of(focus("ger", "GER_red_general"),
                focus("ger", "GER_conservative_revolution"), focus("ger", "GER_victory_of_democracy"));
        check(FocusTrees.aiPickFocus(germany, cabinets) == cabinets.get(2), "German AI disregarded route weights");
        FocusTrees.state(germany).completed.add(cabinets.get(2).id);
        String committee = "GER_interfaction_committee";
        check(FocusTrees.start(germany, committee), "democratic committee did not start");
        check(event("kr_ger_committee_opening").getWasFired(), "start hook did not queue committee event");
        check(!event("kr_ger_lvp_negotiation").getWasFired(), "negotiation queued before completion");
        Kr398g.complete(germany, committee, true);
        Event_GameData negotiation = event("kr_ger_lvp_negotiation");
        check(negotiation.getWasFired(), "complete hook did not queue negotiation");
        FocusTrees.Node accepted = focus("ger", "GER_lvp_demands_finished");
        FocusTrees.Node withdrawn = focus("ger", "GER_lvp_no_demands");
        check(!FocusTrees.canStart(germany, accepted) && !FocusTrees.canStart(germany, withdrawn),
                "unfinished negotiations opened a result");
        check(accepted.mutuallyExclusive.contains(withdrawn.id) && withdrawn.mutuallyExclusive.contains(accepted.id),
                "German endings lack reciprocal exclusion");
        Civilization subject = game.getCiv(germany);
        byte[] before = CFG.serialize(subject.civGameData);
        for (int choice = 0; choice < 2; choice++) {
            subject.civGameData = (Save_Civ_GameData) CFG.deserialize(before);
            decide(negotiation, choice);
            subject.civGameData = (Save_Civ_GameData) CFG.deserialize(CFG.serialize(subject.civGameData));
            FocusTrees.resetSession();
            check(FocusTrees.canStart(germany, accepted) == (choice == 0)
                    && FocusTrees.canStart(germany, withdrawn) == (choice == 1),
                    "negotiation result was lost on reloading choice " + choice);
        }
        System.out.println("PASS native focus start and completion hooks, weighted German/US AI, and both mutually exclusive saved negotiation results");
    }

    private static void selectedEventFragment() {
        game.setScenarioID(1);
        ScenarioEvents399s.load(game.getGameScenarios());
        check(event("kr_usa_civil_war").getCivID() == usa, "renamed scenario failed to load its native events");
        check(focus("usa", "USA_victory_in_the_civil_war").id.equals("USA_victory_in_the_civil_war"),
                "renamed scenario failed to load its own focus file");
        game.setScenarioID(2);
        ScenarioEvents399s.load(game.getGameScenarios());
        check(CFG.eventsManager.eventsGD.lEvents.isEmpty(), "empty scenario inherited another scenario's events");
        FocusTrees.ensureLoaded();
        check(FocusTrees.TREES.isEmpty(), "empty scenario inherited another scenario's focus data");
        System.out.println("PASS same DEX reads renamed scenario and independent empty scenario");
    }

    public static void main(String[] args) throws Exception {
        setup(Paths.get(args[0]));
        opening();
        civilWar();
        if (focusHooks()) coalition();
        selectedEventFragment();
    }
}
