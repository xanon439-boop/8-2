package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RulesRegression {
    private static final String ROOT = "map/Earth/scenarios/";
    private static final String CUSTOM_RULES = "{"
            + "\"calendarOrigin\":[1066,9,28],\"aiSeed\":90210,"
            + "\"countryAliases\":{\"ALLY\":[{\"tag\":\"NEW_COUNTRY\"}]},"
            + "\"focusTrees\":{\"NEW_COUNTRY\":[{\"tree\":\"author_tree\",\"subject\":true}]},"
            + "\"stateRights\":{\"801\":[\"NEW_COUNTRY\"]},"
            + "\"catalogs\":{\"generals\":{\"generals\":[{\"id\":\"author_general\",\"name\":\"另一将领\",\"country\":\"ger\"}]},"
            + "\"advisors\":{\"advisors\":[{\"id\":\"author_advisor\",\"name\":\"另一顾问\",\"country\":\"ger\"}]}},"

            + "\"missions\":{\"new_mission\":{\"country\":\"NEW_COUNTRY\",\"durationDays\":19}},"
            + "\"legacy\":{\"timerKeys\":[\"var/deadline399g_new_mission\"]}}";

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static void write(Path root, String relative, String text) throws Exception {
        Path target = root.resolve(relative);
        java.nio.file.Files.createDirectories(target.getParent());
        java.nio.file.Files.write(target, text.getBytes("UTF-8"));
    }

    private static void set(Object object, String key, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(key);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        for (Field field : unsafe.getDeclaredFields()) {
            if (field.getType() == unsafe && Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                return type.cast(unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
            }
        }
        throw new AssertionError("missing allocator");
    }

    private static Civilization civ(int id, String tag, int parent) throws Exception {
        Civilization civ = allocate(Civilization.class);
        set(civ, "iCivID", id);
        set(civ, "iNumOfProvinces", 2);
        set(civ, "lEventsToRun", new ArrayList<>());
        set(civ, "lProvinces", List.of(0, 1));
        civ.civGameData = new Save_Civ_GameData();
        civ.civGameData.sCivTag = tag;
        civ.civGameData.iPuppetOfCivID = parent;
        civ.civGameData.industry = new IndustryRules$Country();
        civ.civGameData.industry.equipmentStock = new double[6];
        civ.civGameData.industry.equipmentReady = true;
        return civ;
    }

    private static void select(int row) throws Exception {
        set(CFG.game, "scenarioID", row);
        ScenarioRules399s.invalidate();
    }

    private static FocusTrees$Node node(String id, String settings) {
        Object parsed = FocusTrees.parseConfig(settings);
        FocusTrees$Node node = new FocusTrees$Node();
        node.id = id;
        KrFocus391.read(node, (Map<?, ?>) parsed);
        return node;
    }

    private static void world(Path root, Path stock) throws Exception {
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (files, method, args) -> new FileHandle(root.resolve(method.getName()).resolve((String) args[0]).toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, (app, method, args) -> null);
        write(root.resolve("local"), ROOT + "author/author_RULES.json", CUSTOM_RULES);
        write(root.resolve("internal"), ROOT + "kaissreich/kaissreich_RULES.json",
                new String(java.nio.file.Files.readAllBytes(stock), "UTF-8"));

        CFG.game = allocate(Game.class);
        CFG.map = allocate(AoCMap.class);
        set(CFG.map, "sMAP_TAGS", List.of("Earth"));
        Game_Scenarios scenarios = allocate(Game_Scenarios.class);
        set(CFG.game, "gameScenarios", scenarios);
        set(scenarios, "lScenarios_TagsList", List.of("plain", "author", "kaissreich"));
        set(scenarios, "isInternal", List.of(true, false, true));
        set(scenarios, "lScenarios_Year", new ArrayList<>(List.of(2027, 1066, 1936)));
        set(scenarios, "lScenarios_Month", new ArrayList<>(List.of(3, 9, 1)));
        set(scenarios, "lScenarios_Day", new ArrayList<>(List.of(12, 28, 1)));
        List<Civilization> countries = List.of(civ(0, "", 0), civ(1, "NEW_COUNTRY", 2), civ(2, "QIE", 2),
                civ(3, "RUS1", 3), civ(4, "JAP", 2), civ(5, "CANGV", 5), civ(6, "GER", 6));
        set(CFG.game, "lCivs", countries);
        set(CFG.game, "iCivsSize", countries.size());
        List<Province> provinces = new ArrayList<>();
        for (int id = 0; id < 2; id++) {
            Province province = allocate(Province.class);
            set(province, "iProvinceID", id);
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.lArmies.add(allocate(Province_Army.class));
            provinces.add(province);
        }
        set(CFG.game, "lProvinces", provinces);
        set(CFG.game, "iProvincesSize", provinces.size());
        FocusTrees.sessionGame = CFG.game;
        IndustryRules.indexedGame = CFG.game;
        FocusTrees.TREES = new HashMap<String, List<?>>();
        FocusTrees.TREES.put("author_tree", List.of(node("author_home", "{}")));
        FocusTrees.TREES.put("jap", List.of(node("country_home", "{}")));
        FocusTrees.TREES.put("jap_subject", List.of(node("subject_home", "{}")));
    }

    private static void scenarioRules() throws Exception {
        select(0);
        check(KrFocus391.foreign("CHN") == -1 && KrFocus391.foreign("RUS") == -1
                && KrFocus391.foreign("CAN") == -1, "plain scenario invented country aliases");
        check("jap".equals(FocusClock391.nationalKey(4, "JAP")), "plain scenario invented a subject tree");
        check(Flow399g.stateGuard("577", 1, 1, 1, "", List.of("rights399g", "JAP")) == 0,
                "plain scenario invented a state right");
        check(!Flow399g.timedMission("RUS_land_reform_in_progress"), "plain scenario invented a timed mission");
        check(ScenarioRules399s.calendarOrigin() == Kr398g.day(2027, 3, 12), "calendar ignored selected start day");

        select(1);
        check(KrFocus391.foreign("ALLY") == 1 && Checks398n.country("NEW_COUNTRY", 2, 2, 2) == 1,
                "custom country and alias");
        check("author_tree".equals(FocusClock391.nationalKey(1, "NEW_COUNTRY")), "custom subject tree");
        check(Flow399g.stateGuard("801", 1, 1, 1, "", List.of("rights399g", "NEW_COUNTRY")) == 1,
                "custom state right");
        check(Flow399g.timedMission("new_mission") && ScenarioRules399s.calendarOrigin() == Kr398g.day(1066, 9, 28),
                "custom mission and calendar");
        Game_Calendar.currentYear = 1066;
        Game_Calendar.currentMonth = 9;
        Game_Calendar.currentDay = 28;
        Flow399g.mission(1, "new_mission", "activate_mission", 0, "fixture");
        check(Flow399g.due(1, "new_mission") == Kr398g.today() + 19, "configured mission deadline");

        select(2);
        check(KrFocus391.foreign("CHN") == 2 && KrFocus391.foreign("RUS") == 3
                && KrFocus391.foreign("CAN") == 5, "stock authored country aliases");
        check("jap_subject".equals(FocusClock391.nationalKey(4, "JAP")), "stock authored subject tree");
        check(Flow399g.stateGuard("577", 1, 1, 1, "", List.of("rights399g", "JAP")) == 1,
                "stock authored state right");
        check(Checks398n.idMatchesElection("russia_elections_events.51"), "stock declared event context");
        check("219".equals(ScenarioRules399s.region("moscow")), "stock authored geography");

        select(0);
        check(!Checks398n.idMatchesElection("russia_elections_events.51") && ScenarioRules399s.region("moscow") == null,
                "switch retained previous event context or region");
        ScenarioFocusAuthority.refreshSelection();
        check(ScenarioFocusAuthority.load() && FocusTrees.TREES.isEmpty(),
                "selected empty scenario inherited global focus trees");
    }

    private static void catalogs() throws Exception {
        select(2);
        CatalogFilesAuthority.generals();
        CatalogFilesAuthority.advisors();
        check(Generals.BY_ID.containsKey("guderian") && Advisors.BY_ID.containsKey("schacht"),
                "stock scenario did not opt into its shared roster");
        check(AdmiralCatalog.get(6, "pei") != null, "stock scenario did not opt into its admirals");
        check(PoliticsFilesAuthority.catalogAvailable() && PoliticsFilesAuthority.rules().containsKey("countries"),
                "stock scenario did not opt into its shared politics");

        select(1);
        CatalogFilesAuthority.generals();
        CatalogFilesAuthority.advisors();
        check(Generals.BY_ID.containsKey("author_general") && !Generals.BY_ID.containsKey("guderian")
                && Advisors.BY_ID.containsKey("author_advisor") && !Advisors.BY_ID.containsKey("schacht"),
                "same country inherited stock people despite custom catalogs");
        check(AdmiralCatalog.officers(6).isEmpty(), "undeclared admiral roster inherited stock personnel");
        check(!PoliticsFilesAuthority.catalogAvailable() && PoliticsFilesAuthority.rules().isEmpty(),
                "politics cache crossed a scenario boundary");

        select(0);
        CatalogFilesAuthority.generals();
        CatalogFilesAuthority.advisors();
        check(Generals.BY_ID.isEmpty() && Advisors.BY_ID.isEmpty()
                && !PoliticsFilesAuthority.catalogAvailable(), "empty scenario retained previous people");
    }

    private static void hooks() throws Exception {
        select(1);
        CFG.SPECTATOR_MODE = true;
        CFG.eventsManager = allocate(EventsManager.class);
        CFG.eventsManager.eventsGD = new Events_GameData();
        Event_GameData event = new Event_GameData();
        event.setEventTag("native_result");
        event.setCivID(1);
        event.setRepeatable(true);
        event.lDecisions.add(new Event_Decision());
        CFG.eventsManager.eventsGD.lEvents.add(event);
        CFG.eventsManager.eventsGD.iEventsSize = 1;

        FocusTrees$Node focus = node("renamed_route", "{\"aiWeight\":25,"
                + "\"onStart\":[[\"nativeEvent\",\"native_result\"],[\"variable\",\"open\",\"add\",1]],"
                + "\"onComplete\":[[\"ideology\",\"author\"]],"
                + "\"onAI\":[[\"variable\",\"chosen\",\"add\",1]],"
                + "\"completionGate\":[\"decision\",\"native_result_0\"]}");
        for (int attempt = 0; attempt < 2; attempt++) Kr398g.begin(1, focus);
        int queued = CFG.game.getCiv(1).getEventsToRunSize();
        check(queued == 1, "native trigger pending count " + queued + " · "
                + java.util.Arrays.toString(CFG.game.campaignTurnIssues));
        check(Kr398g.get(1, "var", "open") == 1 && Kr398g.get(1, "var", "chosen") == 1, "start and AI receipt");
        check(!ScenarioFocusHooks399s.allowCompletion(1, focus), "queued event granted completion");
        CFG.game.getCiv(1).addEvent_DecisionTaken("native_result_0");
        check(ScenarioFocusHooks399s.allowCompletion(1, focus), "taken decision denied completion");
        check(KrFocus391.eval(2, "cross_country", List.of("eventTaken", "native_result", "ALLY"), 0),
                "foreign event result was not read");
        ScenarioFocusHooks399s.completed(1, focus);
        check("author".equals(ScenarioRules399s.ideology(1, "")), "completion rule did not apply author ideology");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(bytes)) { stream.writeObject(Kr398g.state(1)); }
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            Kr398g.field(IndustryRules.country(1), (Kr398g$State) stream.readObject());
        }
        Kr398g.begin(1, focus);
        check(Kr398g.get(1, "var", "open") == 1 && Kr398g.get(1, "var", "chosen") == 1,
                "saved receipts did not survive reload");

        FocusTrees$Node second = node("unweighted_route", "{}");
        check(ScenarioFocusHooks399s.aiScore(0, focus) == 25
                && ScenarioFocusHooks399s.aiScore(0, second) == 0, "authored AI weight");
        check(ScenarioFocusHooks399s.tie(1, focus, second) == ScenarioFocusHooks399s.tie(1, second, focus),
                "tie depends on candidate ordering");

        HashMap<String, Double> timers = new HashMap<>();
        timers.put("var/deadline399g_new_mission", 400000d);
        timers.put("var/deadline399g_RUS_land_reform_in_progress", 400000d);
        EventClock399s.legacyTimers(timers);
        check(timers.get("var/deadline399g_new_mission") == EventClock399s.legacy(400000)
                && timers.get("var/deadline399g_RUS_land_reform_in_progress") == 400000d,
                "legacy timer conversion ignored selected rules");
    }

    private static void ai(Path root) throws Exception {
        select(1);
        String path = ROOT + "author/author_FOCUSES.json";
        String choice = "{\"trees\":{\"author_tree\":["
                + "{\"id\":\"one\",\"name\":\"一\",\"krDays\":21},"
                + "{\"id\":\"two\",\"name\":\"二\",\"krDays\":21%s}]}}";
        write(root.resolve("local"), path, String.format(choice, ""));
        FocusTrees.reload();
        FocusTrees$Node first = FocusTrees.aiPickFocus(1, FocusTrees.treeFor(1));
        List<?> reordered = new ArrayList<>(FocusTrees.treeFor(1));
        java.util.Collections.reverse(reordered);
        check(first != null && first == FocusTrees.aiPickFocus(1, reordered),
                "AI entry point did not resolve a tie consistently");

        write(root.resolve("local"), path, String.format(choice, ",\"aiWeight\":25"));
        FocusTrees.reload();
        FocusTrees$Node weighted = FocusTrees.aiPickFocus(1, FocusTrees.treeFor(1));
        check(weighted != null && "two".equals(weighted.id), "AI entry point ignored author weight after editing");
    }

    private static void dateRows(List<String> tags, List<Boolean> sources, List<Integer> days) throws Exception {
        Game_Scenarios rows = CFG.game.getGameScenarios();
        set(rows, "lScenarios_TagsList", tags);
        set(rows, "isInternal", sources);
        set(rows, "lScenarios_Year", java.util.Collections.nCopies(tags.size(), 1900));
        set(rows, "lScenarios_Month", java.util.Collections.nCopies(tags.size(), 1));
        set(rows, "lScenarios_Day", days);
    }

    private static void openingDates(Path root) throws Exception {
        String scenario = ROOT + "dual/dual";
        write(root.resolve("internal"), scenario + "_RULES.json", "{\"regions\":{\"origin\":\"internal\"}}");
        write(root.resolve("local"), scenario + "_RULES.json", "{\"regions\":{\"origin\":\"local\"}}");
        write(root.resolve("internal"), scenario + "_COMPAT.json",
                "{\"planningEnd\":{\"year\":1900,\"month\":1,\"day\":31}}");
        write(root.resolve("local"), scenario + "_COMPAT.json",
                "{\"planningEnd\":{\"year\":1900,\"month\":1,\"day\":21}}");
        int[] months = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
        Game_Calendar.currentYear = 1900;
        Game_Calendar.currentMonth = 1;
        Game_Calendar.currentDay = 26;

        dateRows(List.of("dual", "dual"), List.of(true, false), List.of(7, 15));
        select(0);
        check(ScenarioRules399s.calendarOrigin() == Kr398g.day(1900, 1, 7)
                && "internal".equals(ScenarioRules399s.region("origin"))
                && CreatorCatalog399s.planning(1, months, true) == 24,
                "internal selection did not use its row and files");
        select(1);
        check(ScenarioRules399s.calendarOrigin() == Kr398g.day(1900, 1, 15)
                && "local".equals(ScenarioRules399s.region("origin"))
                && CreatorCatalog399s.planning(1, months, true) == 6,
                "same-tag local selection inherited an internal row or file");

        Save_GameData saved = new Save_GameData();
        saved.sActiveScenarioTag = "dual";
        saved.scenarioMap399s = "Earth/";
        saved.scenarioSource399s = CampaignIdentity399s.INTERNAL;
        saved.scenarioOpening399s = 19000104;
        saved.lProvincesData = new ArrayList<>(List.of(new Save_Provinces_GameData(), new Save_Provinces_GameData()));

        dateRows(List.of("dual"), List.of(false), List.of(15));
        CampaignIdentity399s.restore(CFG.game, saved);
        check(CFG.game.getScenarioID() == 0 && !CFG.game.getGameScenarios().getScenarioIsInternal(0),
                "fixture did not hide the saved internal source behind the local row");
        checkRestoredOpening(months, "local override");

        dateRows(List.of("other"), List.of(true), List.of(19));
        CampaignIdentity399s.restore(CFG.game, saved);
        check(CFG.game.getScenarioID() < 0, "fixture still had a row for the saved tag");
        checkRestoredOpening(months, "missing scenario row");

        set(CFG.map, "sMAP_TAGS", List.of("Alternate"));
        select(0);
        check(ScenarioRules399s.startDay() == Kr398g.day(1900, 1, 19)
                && ScenarioRules399s.region("origin") == null
                && CreatorCatalog399s.planning(1, months, true) == 1,
                "restored identity crossed a map boundary");
        select(-1);
        check(ScenarioRules399s.startDay() == Kr398g.today(), "missing identity and row did not use current day");
        System.out.println("PASS opening date and planning use restored source with a shadowing row or no row");
    }

    private static void checkRestoredOpening(int[] months, String context) {
        int opening = Kr398g.day(1900, 1, 4);
        check(ScenarioRules399s.startDay() == opening && ScenarioRules399s.calendarOrigin() == opening
                && ScenarioRules399s.aiSeed() == opening && "internal".equals(ScenarioRules399s.region("origin")),
                context + " changed the saved opening date or rule source");
        check(CreatorCatalog399s.planning(1, months, true) == 27
                && CreatorCatalog399s.planning(1, months, false) == 5,
                context + " changed full or remaining industrial planning");
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        world(root, Paths.get(args[1]));
        scenarioRules();
        hooks();
        catalogs();
        ai(root);
        openingDates(root);
        System.out.println("PASS P1-06/P1-12 selected stock, empty and custom rules, hooks, native decisions, AI and saved receipts");
    }
}
