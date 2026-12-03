package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import sun.misc.Unsafe;

public final class CatalogProbe {
    private static final class DataFiles implements Files {
        private final Path packaged;
        final Map<String, String> external = new LinkedHashMap<>();
        final Map<String, String> local = new LinkedHashMap<>();

        DataFiles(Path packaged) {
            this.packaged = packaged;
        }

        private FileHandle supplied(String path, FileType type, Map<String, String> overrides) {
            return new FileHandle(path, type) {
                @Override
                public boolean exists() {
                    return overrides.containsKey(path);
                }

                @Override
                public String readString(String encoding) {
                    if (!overrides.containsKey(path)) throw new IllegalArgumentException(path);
                    return overrides.get(path);
                }
            };
        }

        @Override
        public FileHandle getFileHandle(String path, FileType type) {
            if (type == FileType.Internal) return internal(path);
            if (type == FileType.External) return external(path);
            if (type == FileType.Local) return local(path);
            return absolute(path);
        }
        @Override public FileHandle classpath(String path) { return supplied(path, FileType.Classpath, Map.of()); }
        @Override public FileHandle internal(String path) { return new FileHandle(packaged.resolve(path).toFile()); }
        @Override public FileHandle external(String path) { return supplied(path, FileType.External, external); }
        @Override public FileHandle absolute(String path) { return new FileHandle(path); }
        @Override public FileHandle local(String path) { return supplied(path, FileType.Local, local); }
        @Override public String getExternalStoragePath() { return ""; }
        @Override public boolean isExternalStorageAvailable() { return true; }
        @Override public String getLocalStoragePath() { return ""; }
        @Override public boolean isLocalStorageAvailable() { return true; }
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void near(double actual, double wanted, String label) {
        check(Math.abs(actual - wanted) < 1e-6, label + " expected " + wanted + " actual " + actual);
    }

    private static Object field(Object source, String name) throws ReflectiveOperationException {
        Field field = source.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(source);
    }

    private static String generals(int limit) {
        return "{\"maxDivisions\":" + limit + ",\"generals\":[{\"id\":\"authority_sample\","
                + "\"name\":\"文件中的将领\",\"modifiers\":{\"attack\":0.33,\"planningSpeed\":0.21}}]}";
    }

    private static void command(DataFiles files) {
        Generals.ensureLoaded();
        check(Generals.maxDivisions == 24 && Generals.get("guderian") != null, "official command payload");
        files.local.put("frontline/generals.json", generals(11));
        files.external.put("AoC2_Frontline/generals.json", generals(10));
        Generals.reload();
        check(Generals.get("guderian") == null, "override not merged with official roster");
        near(Generals.get("authority_sample").attack, 0.33, "external perk");
        near(ArmyLimit389.efficiency(10), 1, "10 divisions at 10 cap");
        near(ArmyLimit389.efficiency(11), 0.5, "11 divisions at 10 cap");
        near(ArmyLimit389.efficiency(12), 0, "12 divisions at 10 cap");
        files.external.remove("AoC2_Frontline/generals.json");
        Generals.reload();
        near(ArmyLimit389.efficiency(10), 1, "10 divisions at 11 cap");
        near(ArmyLimit389.efficiency(11), 1, "11 divisions at 11 cap");
        near(ArmyLimit389.efficiency(12), 6.0 / 11.0, "12 divisions at 11 cap");
        files.local.remove("frontline/generals.json");
        files.external.put("AoC2_Frontline/generals.json", generals(12));
        Generals.reload();
        near(ArmyLimit389.efficiency(12), 1, "12 divisions at 12 cap");
        files.external.put("AoC2_Frontline/generals.json", "{ invalid");
        Generals.reload();
        check(Generals.maxDivisions == 12 && Generals.get("authority_sample") != null, "broken external preserves last source");
        files.external.remove("AoC2_Frontline/generals.json");
        Generals.reload();
        check(Generals.maxDivisions == 24 && Generals.get("guderian") != null, "official asset default 24");
        files.external.put("AoC2_Frontline/generals.json", "{\"generals\":[],"
                + "\"experience\":{\"turnDays\":3,\"maxPerTurn\":4,\"levelBonus\":0.07}}");
        GeneralXp292.load();
        check(GeneralXp292.PER_TURN == 8, "experience is read from the same winning generals file");
        near(GeneralXp292.LEVEL_BONUS, 0.07, "general level strength consumes edited file");
        files.external.remove("AoC2_Frontline/generals.json");
        System.out.println("PASS actual command limit plus 10/11/12 A/B and source precedence");
    }

    private static void otherRosters(DataFiles files) throws Exception {
        Advisors.ensureLoaded();
        check(Advisors.maxSlots == 3 && Advisors.get("schacht") != null, "official advisor catalog");
        Advisors.loaded = false;
        files.local.put("frontline/advisors.json", "{\"maxSlots\":4,\"advisors\":[{\"id\":\"custom\","
                + "\"name\":\"新顾问\",\"modifiers\":{\"ppGain\":0.17}}]}");
        Advisors.ensureLoaded();
        check(Advisors.maxSlots == 4 && Advisors.get("schacht") == null, "advisor local override");
        near(Advisors.get("custom").ppGain, 0.17, "advisor perk");
        check(AdmiralCatalog.issues().isEmpty(), "official admiral data checks");
        files.external.put("AoC2_Frontline/admirals.json",
                "{\"admirals\":[{\"id\":\"authority_admiral\",\"name\":\"新提督\",\"rank\":\"上将\","
                + "\"organization\":2,\"hull\":1}]}");
        AdmiralCatalog.reload();
        check(AdmiralCatalog.issues().isEmpty(), "admiral override data checks");
        var rosterMethod = AdmiralCatalog.class.getDeclaredMethod("roster");
        rosterMethod.setAccessible(true);
        Map<?, ?> roster = (Map<?, ?>) field(rosterMethod.invoke(null), "data");
        var admiral = roster.get("authority_admiral");
        check(admiral != null && field(admiral, "name").equals("新提督"), "edited admiral available");
        check(!roster.containsKey("pei"), "no admiral from packaged fallback");
        System.out.println("PASS official and edited personnel rosters");
    }

    private static String project(String id, String title, int turns) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + title
                + "\",\"category\":\"步兵\",\"categoryId\":\"rifle1\",\"year\":1936,\"turns\":"
                + turns + ",\"col\":0,\"row\":0,\"prereq\":[],\"effect\":\"rifle\",\"bonus\":7}";
    }

    private static Research.State restored(Research.State state) throws Exception {
        var buffer = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(buffer)) {
            out.writeObject(state);
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            return (Research.State) input.readObject();
        }
    }

    private static void reactor(Path assets) throws Exception {
        var files = new DataFiles(assets);
        String canonical = project("reactor_engineering", "作者使用的技术编号", 33);
        String authoredReactor = project("author_reactor", "作者的反应堆", 27)
                .replace("\"col\":0", "\"col\":1").replace("\"effect\":\"rifle\",\"bonus\":7",
                        "\"effect\":\"reactor\",\"bonus\":1");
        files.external.put("AoC2_Frontline/research.json", "{\"projects\":[" + canonical + "," + authoredReactor + "]}");
        Gdx.files = files;
        Research.load();
        check(Research.catalog.size() == 2 && Research.catalog.containsKey("reactor_engineering")
                && Research.catalog.containsKey("author_reactor"), "author IDs are never changed or injected");
        Field singleton = Unsafe.class.getDeclaredField("theUnsafe");
        singleton.setAccessible(true);
        Unsafe memory = (Unsafe) singleton.get(null);
        Civilization civ = (Civilization) memory.allocateInstance(Civilization.class);
        civ.civGameData = (Save_Civ_GameData) memory.allocateInstance(Save_Civ_GameData.class);
        Research.State state = new Research.State();
        civ.civGameData.researchProjects = state;
        var unlocked = ReactorResearch.class.getDeclaredMethod("unlocked", Civilization.class);
        unlocked.setAccessible(true);
        state.done.add("reactor_engineering");
        check(!(Boolean) unlocked.invoke(null, civ), "unrelated technology with historic ID must not unlock reactor");
        state.done.add("author_reactor");
        check((Boolean) unlocked.invoke(null, civ), "configured reactor effect drives actual construction unlock");
        System.out.println("PASS author research IDs and reactor construction entry");
    }

    private static void research(Path assets) throws Exception {
        var files = new DataFiles(assets);
        Gdx.files = files;
        Research.load();
        check(Research.catalog.containsKey("rifle1") && Research.catalog.size() >= 40,
                "official research loaded from file");
        check(!Research.catalog.containsKey("escorts"), "no manufactured legacy project before an old save");

        var edited = new DataFiles(assets);
        edited.external.put("AoC2_Frontline/research.json", "{\"projects\":[" + project("rifle1", "已改名", 31) + "]}");
        Gdx.files = edited;
        Research.load();
        Object rifle = Research.catalog.get("rifle1");
        check(Research.catalog.size() == 1 && rifle != null && (Integer) field(rifle, "work") == 31, "edited research ID and work");
        Object node = field(rifle, "n");
        check(field(node, "name").equals("已改名"), "edited research name");

        Research.State saved = new Research.State();
        saved.done.add("escorts");
        saved.suspended = new java.util.ArrayList<String>();
        saved.suspended.add("other_author_project");
        saved.progress.put("other_author_project", 6.5);
        Research.State live = restored(saved);
        PolicyFixes.researchSlots(live, 1);
        check(live.done.contains("escorts") && Research.catalog.containsKey("escorts"), "old completion is retained");
        check(Research321.hidden((Research.Project) Research.catalog.get("escorts")), "import-only legacy is hidden");
        Research.State fresh = new Research.State();
        Research.grant(fresh, "escorts");
        check(!fresh.done.contains("escorts"), "historical bridge does not grant a new researched project");
        check(live.unavailableResearch.contains("other_author_project"), "unavailable paused ID retained");
        near((Double) live.progress.get("other_author_project"), 6.5, "unavailable progress retained");

        assertResearchError(edited, "{ invalid", "JSON");
        assertResearchError(edited, "{}", "projects 必须是数组");
        assertResearchError(edited, "{\"projects\":{}}", "projects 必须是数组");
        check(Research.catalog.get("rifle1") == rifle, "broken external doesn't replace research with official assets");

        edited.external.clear();
        edited.local.put("frontline/research.json", "{\"projects\":["
                + project("other_author_project", "找回的科研", 24) + "]}");
        ResearchSettlement.reloadCatalog();
        Research.load();
        PolicyFixes.researchSlots(live, 1);
        check("other_author_project".equals(live.running[0]), "restored ID resumes in available slot");
        near((Double) live.progress.get("other_author_project"), 6.5, "resumed project keeps original progress");
        System.out.println("PASS official research, edit by ID, old saved IDs and failed reload");
    }

    private static void assertResearchError(DataFiles files, String input, String detail) {
        files.external.put("AoC2_Frontline/research.json", input);
        var messages = new ByteArrayOutputStream();
        PrintStream original = System.err;
        try (var log = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
            System.setErr(log);
            ResearchSettlement.reloadCatalog();
            Research.load();
        } finally {
            System.setErr(original);
        }
        String diagnostic = messages.toString(StandardCharsets.UTF_8);
        check(diagnostic.lines().count() == 1
                        && diagnostic.contains("External AoC2_Frontline/research.json")
                        && diagnostic.contains(detail),
                "expected one research diagnostic with source and " + detail + ", got: " + diagnostic);
    }

    private static void eventResearch(Path assets) {
        var files = new DataFiles(assets);
        Gdx.files = files;
        files.external.put("AoC2_Frontline/research.json",
                "{\"projects\":[" + project("rifle1", "普通科技", 31) + "]}");
        CFG.eventsManager = new EventsManager();
        check(CFG.eventsManager.eventsGD.krContent398j == null, "new event data starts without scenario content");
        ResearchSettlement.reloadCatalog();
        Research.load();
        check(Research.catalog.size() == 1, "empty event data leaves authored research alone");

        CFG.eventsManager.eventsGD.krContent398j = "{\"guardResearchProjects\":{\"fixture_guard\":"
                + project("fixture_guard", "事件科研", 17) + "}}";
        ResearchSettlement.reloadCatalog();
        Research.load();
        check(Research.catalog.size() == 2 && Research.catalog.containsKey("fixture_guard"),
                "actual scenario event content extends the selected research catalog");

        CFG.eventsManager = null;
        ResearchSettlement.reloadCatalog();
        Research.load();
        check(Research.catalog.size() == 1 && !Research.catalog.containsKey("fixture_guard"),
                "clearing the scenario drops its research projects");
        System.out.println("PASS selected scenario event research and empty event data");
    }

    private static void rules(DataFiles files) {
        files.local.put("frontline/formation_rules.json",
                "{\"specialForcesMinBattalions\":19,\"specialForcesRatio\":0.24,\"heavyUpkeep\":0.33}");
        files.external.put("AoC2_Frontline/growth_rules.json",
                "{\"constructionSpeed\":2,\"population\":0.17,\"economy\":0.20,\"supplyLocal\":0.65}");
        Gdx.files = files;
        var formation = FormationConfig.rules();
        check(formation.specialForcesMinBattalions == 19, "formal formation consumes local source");
        near(formation.specialForcesRatio, 0.24, "edited formation ratio");
        near(formation.heavyUpkeep, 0.33, "edited formation consumption");
        near(GrowthRules292.factoryBuildRate(), 1.0, "edited construction speed");
        near(GrowthRules292.supplyLocal(), 0.65, "edited local supply");
        System.out.println("PASS original formation and growth getters consume edited file");
    }

    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args[1]);
        if (args[0].equals("baseline")) {
            Generals.loadFromJson(generals(10));
            check(Generals.maxDivisions == 24, "original DEX silently restored 24");
            near(ArmyLimit389.efficiency(12), 1, "original DEX did not honor edited cap");
            System.out.println("PASS baseline reproduces hardcoded 24");
            return;
        }
        var files = new DataFiles(assets);
        Gdx.files = files;
        assertResearchError(files, "null", "预期为 JSON 对象");
        check(Research.catalog.isEmpty() && Research.branch(new Research.State()).isEmpty(),
                "cold invalid override shows an empty research state instead of injecting a catalog");
        files.external.clear();
        ResearchSettlement.reloadCatalog();
        command(files);
        otherRosters(files);
        rules(files);
        research(assets);
        reactor(assets);
        eventResearch(assets);
    }
}

/** Desktop fixture supplies no active world or UI. Catalogs, files, and game calculations come from the DEX. */
final class CFG {
    static Game game;
    static AoCMap map;
    static EventsManager eventsManager;

    static String extraRandomTag() {
        return "catalog_fixture_event";
    }
}
