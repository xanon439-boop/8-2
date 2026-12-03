package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ScenarioIndexRegression {
    private static final String INDEX = "Age_of_Civilizations";
    private static final String[] PARALLEL_FIELDS = {
        "isInternal", "lScenarios_Age", "lScenarios_Authors", "lScenarios_CivNum", "lScenarios_Day",
        "lScenarios_Events", "lScenarios_Month", "lScenarios_Names", "lScenarios_TagsList",
        "lScenarios_Wikis", "lScenarios_Year"
    };
    private static final Row BUILTIN = new Row("builtin", "内置", 1800, 4, 22, 1, 12, 2, true);
    private static final Row CUSTOM = new Row("custom", "自建", 2000, 6, 24, 3, 44, 8, false);
    private static final Row OLD = new Row("unrelated", "旧自建", 1700, 3, 19, 7, 13, 5, false);
    private static final Row OVERRIDE = new Row("builtin", "本地覆盖", 1950, 5, 23, 4, 77, 11, false);
    private static final Row BETA = new Row("beta", "第二张地图", 2200, 9, 15, 5, 71, 19, false);
    private static final Row BETA_BUILTIN = new Row("builtin", "第二张地图内置", 1900, 2, 5, 6, 15, 12, true);

    private record Row(String tag, String name, int year, int month, int day,
                       int age, int civs, int events, boolean internal) {
        String author() { return name + "作者"; }
        String wiki() { return name + "Wiki"; }

        String json() {
            return """
                {"Data_Scenario_Info":[
                  {"Name":"%s","Author":"%s","Wiki":"%s","Year":%d,"Month":%d,
                   "Day":%d,"Age":%d,"Civs":%d,"iEventSize":%d}
                ]}
                """.formatted(name, author(), wiki(), year, month, day, age, civs, events);
        }
    }

    private static final class RootHandle extends FileHandle {
        private final Path root;
        private final String relative;
        private final Path packaged;
        private final Set<String> classpathFallbacks;

        RootHandle(Path root, String relative, com.badlogic.gdx.Files.FileType type,
                   Path packaged, Set<String> classpathFallbacks) {
            super(relative, type);
            this.root = root;
            this.relative = relative;
            this.packaged = packaged;
            this.classpathFallbacks = classpathFallbacks;
        }

        @Override public java.io.File file() { return root.resolve(relative).toFile(); }

        private boolean classpathFallback() {
            return type() == com.badlogic.gdx.Files.FileType.Local
                && !file().exists() && classpathFallbacks.contains(relative);
        }

        @Override public boolean exists() { return super.exists() || classpathFallback(); }

        @Override public InputStream read() {
            return classpathFallback()
                ? new FileHandle(packaged.resolve(relative).toFile()).read()
                : super.read();
        }

        @Override public FileHandle child(String child) {
            return new RootHandle(root, Path.of(relative).resolve(child).toString(), type(), packaged, classpathFallbacks);
        }

        @Override public FileHandle parent() {
            Path parent = Path.of(relative).getParent();
            return new RootHandle(root, parent == null ? "" : parent.toString(), type(), packaged, classpathFallbacks);
        }
    }

    private static final class Fixture {
        final Path internal;
        final Path local;
        final Set<String> classpathFallbacks = new HashSet<>();

        Fixture(Path root) throws Exception {
            internal = Files.createDirectories(root.resolve("internal"));
            local = Files.createDirectories(root.resolve("local"));
            Path external = Files.createDirectories(root.resolve("external"));
            String officialAssets = System.getenv("AOC2_FIXTURE_ASSETS");
            if (officialAssets != null) {
                Path bundledConfig = Files.createDirectories(internal.resolve("frontline"));
                Path research = bundledConfig.resolve("research.json");
                if (!Files.exists(research)) Files.copy(Path.of(officialAssets, "frontline", "research.json"), research);
            }
            Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(
                com.badlogic.gdx.Files.class.getClassLoader(),
                new Class<?>[]{com.badlogic.gdx.Files.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "internal" -> new RootHandle(internal, (String) arguments[0], com.badlogic.gdx.Files.FileType.Internal, internal, classpathFallbacks);
                    case "local" -> new RootHandle(local, (String) arguments[0], com.badlogic.gdx.Files.FileType.Local, internal, classpathFallbacks);
                    case "external" -> new RootHandle(external, (String) arguments[0], com.badlogic.gdx.Files.FileType.External, internal, classpathFallbacks);
                    case "getLocalStoragePath" -> local.toString() + "/";
                    case "isLocalStorageAvailable" -> true;
                    default -> throw new AssertionError("Unexpected Files call " + method.getName());
                });
            Gdx.app = (Application) Proxy.newProxyInstance(
                Application.class.getClassLoader(), new Class<?>[]{Application.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getType" -> CFG.desktop ? Application.ApplicationType.Desktop : Application.ApplicationType.Android;
                    case "error", "log" -> { diagnostic(arguments); yield null; }
                    case "debug" -> null;
                    default -> throw new AssertionError("Unexpected Application call " + method.getName());
                });
            AoCGame.mLinkHandler = (LinkHandler) Proxy.newProxyInstance(
                LinkHandler.class.getClassLoader(), new Class<?>[]{LinkHandler.class},
                (proxy, method, arguments) -> {
                    if (!method.getName().equals("toast")) {
                        throw new AssertionError("Unexpected LinkHandler call " + method.getName());
                    }
                    diagnostic(arguments);
                    return null;
                });
            CFG.map.select("mapA");
            CFG.map.defaultTag = "";
            CFG.desktop = false;
            CFG.diagnostics.clear();
        }

        Path scenarioRoot(boolean bundled, String map) {
            return (bundled ? internal : local).resolve("map").resolve(map).resolve("scenarios");
        }

        Path index(boolean bundled, String map) { return scenarioRoot(bundled, map).resolve(INDEX); }

        Path metadata(boolean bundled, String map, String tag) {
            return scenarioRoot(bundled, map).resolve(tag).resolve(tag + "_INFO.json");
        }

        void index(boolean bundled, String map, String contents) throws Exception {
            Path path = index(bundled, map);
            Files.createDirectories(path.getParent());
            Files.writeString(path, contents);
        }

        void row(String map, Row row) throws Exception {
            info(map, row);
            shards(map, row);
        }

        void info(String map, Row row) throws Exception {
            Path metadata = metadata(row.internal(), map, row.tag());
            Files.createDirectories(metadata.getParent());
            Files.writeString(metadata, row.json());
        }

        void shards(String map, Row row) throws Exception {
            Path directory = metadata(row.internal(), map, row.tag()).getParent();
            Files.createDirectories(directory);
            for (String suffix : List.of("", "_PD", "_W")) {
                Files.writeString(directory.resolve(row.tag() + suffix), "existence fixture for " + row.name());
            }
        }

        void builtin() throws Exception {
            index(true, "mapA", "builtin;");
            row("mapA", BUILTIN);
        }

        Game_Scenarios load(boolean cold) throws Exception {
            Game_Scenarios scenarios = new Game_Scenarios();
            bind(scenarios);
            scenarios.loadGame_Scenarios(cold);
            return scenarios;
        }

        void register(String tag) throws Exception {
            CFG.CREATE_SCENARIO_GAME_DATA_TAG = tag;
            ScenarioEvents399s.updateIndex();
        }
    }

    private static void bind(Game_Scenarios scenarios) throws Exception {
        // The editor refreshes an existing catalogue. Start each independent fixture with its own catalogue.
        var field = Game.class.getDeclaredField("gameScenarios");
        field.setAccessible(true);
        field.set(CFG.game, scenarios);
        CFG.game.setScenarioID(-1);
    }

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[1]);
        if (args[0].equals("baseline")) {
            baseline(new Fixture(work.resolve("baseline")));
            return;
        }
        require(args[0].equals("candidate"), "mode must be baseline or candidate");
        firstSave(new Fixture(work.resolve("first-save")));
        repair(new Fixture(work.resolve("repair")));
        override(new Fixture(work.resolve("override")));
        damagedOverride(new Fixture(work.resolve("partial-override")));
        androidPhysicalLocal(new Fixture(work.resolve("physical-local")));
        desktopDirectories(new Fixture(work.resolve("desktop")));
        emptyAndInternal(new Fixture(work.resolve("empty")));
        separateMaps(new Fixture(work.resolve("map-isolation")));
        damagedEntries(new Fixture(work.resolve("damage")));
        damagedIndex(new Fixture(work.resolve("damaged-index")));
        activeSelection(new Fixture(work.resolve("selection")));
        migrationWriteFailure(new Fixture(work.resolve("read-only")));
        paddedTags(new Fixture(work.resolve("literal-tags")));
        fullEditorSave(new Fixture(work.resolve("full-save")));
    }

    private static void fullEditorSave(Fixture f) throws Exception {
        f.builtin();
        CFG.map.defaultTag = BUILTIN.tag();
        CFG.game.initGameScenarios();
        rows(CFG.game.getGameScenarios(), BUILTIN);
        seedMap();

        for (String name : List.of("编辑保存", "再次编辑")) {
            Row saved = new Row("custom", name, 2000, 6, 24, 0, 1, 1, false);
            CFG.CREATE_SCENARIO_GAME_DATA_TAG = saved.tag();
            CFG.CREATE_SCENARIO_NAME = saved.name();
            CFG.CREATE_SCENARIO_AUTHOR = saved.author();
            CFG.CREATE_SCENARIO_WIKI = saved.wiki();
            Game_Calendar.currentYear = saved.year();
            Game_Calendar.currentMonth = saved.month();
            Game_Calendar.currentDay = saved.day();
            var event = new Event_GameData();
            event.setEventName(name);
            CFG.eventsManager.eventsGD.lEvents.clear();
            CFG.eventsManager.eventsGD.lEvents.add(event);

            require(CFG.game.saveScenarioResult399s(), "Game save returned false " + CFG.diagnostics);
            require(CFG.diagnostics.isEmpty(), "unexpected save diagnostics " + CFG.diagnostics);
            diskTags(f.index(false, "mapA"), saved.tag());
            diskTags(f.index(true, "mapA"), BUILTIN.tag());
            Path directory = f.metadata(false, "mapA", saved.tag()).getParent();
            for (String suffix : List.of("", "_A", "_C", "_D", "_HRE", "_PD", "_W", "_Zetvl", "_INFO.json")) {
                require(Files.size(directory.resolve(saved.tag() + suffix)) > 0, "empty scenario shard " + suffix);
            }

            var provinces = (Scenario_GameData_Province2) CFG.deserialize(Files.readAllBytes(directory.resolve(saved.tag() + "_PD")));
            require(provinces.getProvinceOwners().equals(List.of(1)), "saved province owner differs");
            Path eventFile = directory.resolve("events/" + saved.tag() + "_E");
            var events = (Events_GameData) CFG.deserialize(Files.readAllBytes(eventFile));
            require(events.lEvents.size() == 1 && events.lEvents.get(0).getEventName().equals(name), "saved event differs");

            CFG.game.initGameScenarios();
            rows(CFG.game.getGameScenarios(), saved, BUILTIN);
        }
        System.out.println("PASS actual Game editor save, repeated save, disk shards and catalogue reload");
    }

    private static void seedMap() throws Exception {
        var province = CFG.allocate(Province.class);
        province.saveProvinceData = new Save_Provinces_GameData();
        var garrison = CFG.allocate(Province_Army.class);
        setField(garrison, "iCivID", 1);
        province.saveProvinceData.lArmies.add(garrison);
        var neutral = CFG.allocate(Civilization.class);
        neutral.civGameData = new Save_Civ_GameData();
        var owner = CFG.allocate(Civilization.class);
        owner.civGameData = new Save_Civ_GameData();
        owner.civGameData.sCivTag = "fixture";
        owner.civGameData.iCapitalProvinceID = 0;
        setField(owner, "iCivID", 1);
        setField(owner, "lProvinces", new ArrayList<>(List.of(0)));
        setField(owner, "iNumOfProvinces", 1);
        setField(CFG.game, "lProvinces", new ArrayList<>(List.of(province)));
        setField(CFG.game, "iProvincesSize", 1);
        setField(CFG.game, "lCivs", new ArrayList<>(List.of(neutral, owner)));
        setField(CFG.game, "iCivsSize", 2);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void baseline(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        rows(f.load(true), BUILTIN);
        f.register(CUSTOM.tag());
        require(Files.readString(f.index(false, "mapA")).equals("builtin;custom;"), "baseline did not replicate defect");
        for (boolean cold : new boolean[]{false, true}) {
            try {
                f.load(cold);
                throw new AssertionError("baseline loaded broken index, cold=" + cold);
            } catch (IndexOutOfBoundsException expected) {
                System.out.println("Baseline cold=" + cold + " reproduced defect " + expected);
            }
        }
    }

    private static void firstSave(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        rows(f.load(true), BUILTIN);
        f.register(CUSTOM.tag());
        diskTags(f.index(false, "mapA"), CUSTOM.tag());
        rows(f.load(false), CUSTOM, BUILTIN);
        rows(f.load(true), CUSTOM, BUILTIN);
        require(Files.readString(f.index(true, "mapA")).equals("builtin;"), "internal index changed by save");
        System.out.println("PASS first save, editor reread, cold reread");
    }

    private static void repair(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        f.row("mapA", OLD);
        byte[] oldInfo = Files.readAllBytes(f.metadata(false, "mapA", OLD.tag()));
        f.index(false, "mapA", "builtin;;custom;unrelated;custom;builtin;;");
        rows(f.load(true), CUSTOM, BUILTIN, OLD);
        Path localIndex = f.index(false, "mapA");
        diskTags(localIndex, CUSTOM.tag(), OLD.tag());
        byte[] first = Files.readAllBytes(localIndex);
        Files.setLastModifiedTime(localIndex, FileTime.fromMillis(1_000_000));
        FileTime beforeReload = Files.getLastModifiedTime(localIndex);
        rows(f.load(false), CUSTOM, BUILTIN, OLD);
        require(Arrays.equals(first, Files.readAllBytes(localIndex)), "second read changed repaired index bytes");
        require(Files.getLastModifiedTime(localIndex).equals(beforeReload), "second read rewrote the repaired index");
        require(Arrays.equals(oldInfo, Files.readAllBytes(f.metadata(false, "mapA", OLD.tag()))), "unrelated custom metadata changed");
        require(Files.readString(f.index(true, "mapA")).equals("builtin;"), "repair changed internal index");
        f.index(false, "mapA", "builtin;unrelated;unrelated;");
        f.register(CUSTOM.tag());
        require(Files.readString(localIndex).equals("unrelated;custom;"), "first editor write retained bundled-only tags");
        rows(f.load(false), CUSTOM, BUILTIN, OLD);
        System.out.println("PASS repair on disk, duplicate pruning, idempotence, unrelated scenario preserved");
    }

    private static void override(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", OVERRIDE);
        f.row("mapA", CUSTOM);
        f.row("mapA", OLD);
        f.index(false, "mapA", "builtin;custom;unrelated;builtin;");
        rows(f.load(true), CUSTOM, OVERRIDE, OLD);
        rows(f.load(false), CUSTOM, OVERRIDE, OLD);
        diskTags(f.index(false, "mapA"), OVERRIDE.tag(), CUSTOM.tag(), OLD.tag());
        System.out.println("PASS same-tag local override, descending years and synchronized source metadata");
    }

    private static void damagedOverride(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", OLD);
        f.info("mapA", OVERRIDE);
        f.index(false, "mapA", "builtin;unrelated;");
        Path index = f.index(false, "mapA");
        byte[] before = Files.readAllBytes(index);
        Path info = f.metadata(false, "mapA", OVERRIDE.tag());
        for (String condition : List.of("metadata only", "missing metadata", "malformed metadata")) {
            if (condition.equals("missing metadata")) {
                f.shards("mapA", OVERRIDE);
                Files.delete(info);
            } else if (condition.equals("malformed metadata")) {
                Files.writeString(info, "{{not JSON");
            }
            CFG.diagnostics.clear();
            rows(f.load(true), BUILTIN, OLD);
            require(!CFG.diagnostics.isEmpty(), condition + " override produced no diagnostic");
            require(Arrays.equals(before, Files.readAllBytes(index)), condition + " override changed the index");
        }
        f.info("mapA", OVERRIDE);
        rows(f.load(false), OVERRIDE, OLD);
        require(Arrays.equals(before, Files.readAllBytes(index)), "healthy repaired override unexpectedly rewrote index");
        System.out.println("PASS incomplete local override diagnosed and retained, with internal fallback until repaired");
    }

    private static void androidPhysicalLocal(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        f.classpathFallbacks.add("map/mapA/scenarios/" + INDEX);
        f.classpathFallbacks.add("map/mapA/scenarios/builtin/builtin_INFO.json");
        for (String suffix : List.of("", "_PD", "_W")) {
            f.classpathFallbacks.add("map/mapA/scenarios/builtin/builtin" + suffix);
        }
        FileHandle localIndex = Gdx.files.local("map/mapA/scenarios/" + INDEX);
        require(localIndex.exists() && !localIndex.file().exists(), "classpath fallback was not injected");
        rows(f.load(true), BUILTIN);
        require(!Files.exists(f.index(false, "mapA")), "false-positive Local.exists created a physical index");
        f.register(CUSTOM.tag());
        diskTags(f.index(false, "mapA"), CUSTOM.tag());
        rows(f.load(false), CUSTOM, BUILTIN);
        f.shards("mapA", OVERRIDE);
        f.index(false, "mapA", "builtin;custom;");
        Path overrideInfo = f.metadata(false, "mapA", OVERRIDE.tag());
        require(!Files.exists(overrideInfo), "unexpected physical local metadata");
        require(Gdx.files.local("map/mapA/scenarios/builtin/builtin_INFO.json").exists(),
            "fallback metadata was not injected");
        CFG.diagnostics.clear();
        rows(f.load(false), CUSTOM, BUILTIN);
        require(!CFG.diagnostics.isEmpty(), "missing physical INFO behind classpath fallback was not diagnosed");
        diskTags(f.index(false, "mapA"), BUILTIN.tag(), CUSTOM.tag());
        System.out.println("PASS Android local physical file precedence despite classpath-style fallback");
    }

    private static void desktopDirectories(Fixture f) throws Exception {
        CFG.desktop = true;
        Row later = new Row("later", "桌面内置", 2100, 8, 29, 9, 95, 17, true);
        f.row("mapA", BUILTIN);
        f.row("mapA", later);
        f.row("mapA", CUSTOM);
        f.index(true, "mapA", "phantom;");
        f.index(false, "mapA", "custom;");
        rows(f.load(true), later, BUILTIN);
        rows(f.load(false), later, BUILTIN);
        require(Files.readString(f.index(false, "mapA")).equals("custom;"), "desktop discovery changed local index");
        System.out.println("PASS desktop file discovery retains directory semantics");
    }

    private static void emptyAndInternal(Fixture f) throws Exception {
        f.builtin();
        rows(f.load(true), BUILTIN);
        require(!Files.exists(f.index(false, "mapA")), "read created a local index for internal-only map");
        f.index(false, "mapA", "");
        rows(f.load(true), BUILTIN);
        f.index(false, "mapA", ";;;");
        rows(f.load(false), BUILTIN);
        f.index(true, "mapA", "builtin;;builtin;");
        rows(f.load(true), BUILTIN);
        require(Files.readString(f.index(true, "mapA")).equals("builtin;;builtin;"), "read changed duplicate internal index");
        f.index(false, "mapA", "builtin;builtin;");
        rows(f.load(true), BUILTIN);
        Path localIndex = f.index(false, "mapA");
        if (Files.exists(localIndex)) diskTags(localIndex);
        f.index(true, "mapB", "");
        CFG.map.select("mapB");
        Game_Scenarios editor = new Game_Scenarios();
        bind(editor);
        CFG.game.setScenarioID(17);
        editor.loadGame_Scenarios(false);
        rows(editor);
        require(CFG.game.getScenarioID() == -1, "empty editor catalog kept a stale scenario ID");

        Game_Scenarios startup = new Game_Scenarios();
        bind(startup);
        CFG.game.setScenarioID(17);
        try {
            startup.loadGame_Scenarios(true);
            throw new AssertionError("startup/map switch accepted an empty catalog");
        } catch (GdxRuntimeException expected) {
            String message = expected.getMessage();
            require(message != null && message.contains("当前地图没有可读取的剧本")
                && message.contains("map/mapB/scenarios"), "missing map-specific startup diagnostic: " + message);
            rows(startup);
            require(CFG.game.getScenarioID() == -1, "empty startup catalog kept a stale scenario ID");
        }
        System.out.println("PASS empty editor catalog, startup/map-switch failure, duplicate and internal-only catalogs");
    }

    private static void separateMaps(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        f.index(false, "mapA", "builtin;custom;");
        f.index(true, "mapB", "builtin;");
        f.row("mapB", BETA_BUILTIN);
        f.row("mapB", BETA);
        f.index(false, "mapB", "beta;");
        byte[] betaBefore = Files.readAllBytes(f.index(false, "mapB"));
        rows(f.load(true), CUSTOM, BUILTIN);
        require(Arrays.equals(betaBefore, Files.readAllBytes(f.index(false, "mapB"))), "map A repair wrote map B");
        byte[] alphaBefore = Files.readAllBytes(f.index(false, "mapA"));
        CFG.map.select("mapB");
        rows(f.load(true), BETA, BETA_BUILTIN);
        f.register(BETA.tag());
        require(Arrays.equals(alphaBefore, Files.readAllBytes(f.index(false, "mapA"))), "map B save wrote map A");
        CFG.map.select("mapA");
        rows(f.load(false), CUSTOM, BUILTIN);
        System.out.println("PASS map-root isolation and fresh source flags");
    }

    private static void damagedEntries(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        Path unreadable = f.metadata(false, "mapA", "unreadable");
        Path invalid = f.metadata(false, "mapA", "invalid");
        Path noRow = f.metadata(false, "mapA", "norow");
        Files.createDirectories(f.metadata(false, "mapA", "missing").getParent());
        Files.createDirectories(unreadable);  // Directory at file path makes I/O fail even under root.
        Files.createDirectories(invalid.getParent());
        Files.writeString(invalid, "{{{not a scenario JSON");
        Files.createDirectories(noRow.getParent());
        Files.writeString(noRow, "{\"Data_Scenario_Info\":[]}");
        Path twoRows = f.metadata(false, "mapA", "two-rows");
        Files.createDirectories(twoRows.getParent());
        Files.writeString(twoRows, "{\"Data_Scenario_Info\":[{},{}]}");
        Path blankField = f.metadata(false, "mapA", "null-wiki");
        Files.createDirectories(blankField.getParent());
        Files.writeString(blankField, "{\"Data_Scenario_Info\":[{\"Wiki\":null}]}");
        f.index(false, "mapA", "unreadable;missing;invalid;norow;two-rows;null-wiki;custom;");
        CFG.diagnostics.clear();
        byte[] indexed = Files.readAllBytes(f.index(false, "mapA"));
        rows(f.load(true), CUSTOM, BUILTIN);
        require(!CFG.diagnostics.isEmpty(), "bad scenario rows produced no diagnostics");
        diskTags(f.index(false, "mapA"), "unreadable", "missing", "invalid", "norow", "two-rows", "null-wiki", "custom");
        require(Arrays.equals(indexed, Files.readAllBytes(f.index(false, "mapA"))), "quarantined entries were erased from persisted index");
        byte[] before = Files.readAllBytes(f.index(false, "mapA"));
        CFG.diagnostics.clear();
        try {
            f.register("not-written");
        } catch (Exception expected) {
            CFG.exceptionStack(expected);
        }
        require(!CFG.diagnostics.isEmpty(), "missing new metadata produced no diagnostic");
        require(Arrays.equals(before, Files.readAllBytes(f.index(false, "mapA"))), "missing metadata was allowed to change the index");
        rows(f.load(false), CUSTOM, BUILTIN);
        System.out.println("PASS malformed, empty, absent and unreadable metadata report without half-registration");
    }

    private static void damagedIndex(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        Files.createDirectories(f.index(false, "mapA"));
        Game_Scenarios scenarios = new Game_Scenarios();
        bind(scenarios);
        CFG.diagnostics.clear();
        try {
            scenarios.loadGame_Scenarios(true);
            rows(scenarios, BUILTIN);
        } catch (Exception expected) {
            CFG.exceptionStack(expected);
            lengths(scenarios, scenarios.lScenarios_TagsList.size());
            require(scenarios.lScenarios_TagsList.isEmpty()
                || scenarios.lScenarios_TagsList.equals(List.of(BUILTIN.tag())), "inconsistent rows from unreadable index");
        }
        require(!CFG.diagnostics.isEmpty(), "unreadable index produced no diagnostic");
        require(Files.isDirectory(f.index(false, "mapA")), "unreadable original index was overwritten");
        CFG.diagnostics.clear();
        try {
            f.register(CUSTOM.tag());
        } catch (Exception expected) {
            CFG.exceptionStack(expected);
        }
        require(!CFG.diagnostics.isEmpty(), "registration did not report unreadable existing index");
        require(Files.isDirectory(f.index(false, "mapA")), "registration replaced damaged index");
        System.out.println("PASS unreadable local index reports without partial catalog writes");
    }

    private static void activeSelection(Fixture f) throws Exception {
        Row tied = new Row("tied", "同年", BUILTIN.year(), 11, 2, 1, 2, 3, true);
        f.row("mapA", BUILTIN);
        f.row("mapA", tied);
        f.row("mapA", CUSTOM);
        f.index(true, "mapA", "builtin;tied;");
        f.index(false, "mapA", "custom;");
        CFG.map.defaultTag = tied.tag();

        // Exercise the unchanged cold-start owner and its real default-tag lookup.
        CFG.game.initGameScenarios();
        Game_Scenarios scenarios = CFG.game.getGameScenarios();
        rows(scenarios, CUSTOM, BUILTIN, tied);
        require(CFG.game.getScenarioID() == 2 && scenarios.sActiveScenarioTag.equals("tied"), "cold-start map default");

        CFG.game.setScenarioID(1);
        Row override = new Row("builtin", "新年份", 2200, 1, 2, 2, 3, 4, false);
        f.row("mapA", override);
        f.register(override.tag());
        scenarios.loadGame_Scenarios(false);
        rows(scenarios, override, CUSTOM, tied);
        require(CFG.game.getScenarioID() == 0 && scenarios.sActiveScenarioTag.equals("builtin"), "editor did not remap selected tag");

        // Switching maps uses the existing catalogue object and the new map's default.
        f.row("mapB", BETA_BUILTIN);
        f.row("mapB", BETA);
        f.index(true, "mapB", "builtin;");
        f.index(false, "mapB", "beta;");
        CFG.map.select("mapB");
        CFG.map.defaultTag = BETA_BUILTIN.tag();
        scenarios.loadGame_Scenarios(true);
        rows(scenarios, BETA, BETA_BUILTIN);
        require(CFG.game.getScenarioID() == 1 && scenarios.sActiveScenarioTag.equals("builtin"), "switch map default");

        CFG.diagnostics.clear();
        CFG.game.setScenarioID(-1);
        require(CFG.game.getScenarioID() == -1 && scenarios.sActiveScenarioTag.isEmpty(), "clear selection");
        require(CFG.diagnostics.isEmpty(), "clearing a selection raised an index error");
        System.out.println("PASS real Game startup, stable same-year order, remapped selection and map default");
    }

    private static void migrationWriteFailure(Fixture f) throws Exception {
        f.builtin();
        f.row("mapA", CUSTOM);
        f.index(false, "mapA", "builtin;custom;");
        Path index = f.index(false, "mapA");
        Path parent = index.getParent();
        var previous = Files.getPosixFilePermissions(parent);
        try {
            Files.setPosixFilePermissions(parent, java.nio.file.attribute.PosixFilePermissions.fromString("r-xr-xr-x"));
            if (Files.isWritable(parent)) {
                System.out.println("SKIP read-only directory experiment (this account can still write it)");
                return;
            }
            CFG.diagnostics.clear();
            rows(f.load(true), CUSTOM, BUILTIN);
            require(!CFG.diagnostics.isEmpty(), "migration write error went unreported");
            require(Files.readString(index).equals("builtin;custom;"), "migration changed source on write failure");
            try {
                f.register(CUSTOM.tag());
                throw new AssertionError("editor accepted a failed index write");
            } catch (GdxRuntimeException expected) {
                require(Files.readString(index).equals("builtin;custom;"), "editor replaced original on write failure");
            }
        } finally {
            Files.setPosixFilePermissions(parent, previous);
        }
        rows(f.load(false), CUSTOM, BUILTIN);
        require(Files.readString(index).equals("custom;"), "migration did not retry after write permission returned");
        System.out.println("PASS failed index migration preserves readable entries and source, explicit save fails, retry repairs it");
    }

    private static void paddedTags(Fixture f) throws Exception {
        Row padded = new Row(" custom ", "带空格的标签", 2010, 4, 5, 0, 1, 0, false);
        f.row("mapA", padded);
        f.row("mapA", CUSTOM);
        f.index(false, "mapA", " custom ;custom;custom;;");
        rows(f.load(true), padded, CUSTOM);
        require(Files.readString(f.index(false, "mapA")).equals(" custom ;custom;"), "lost literal tag or duplicate normalization");
        System.out.println("PASS exact directory names with surrounding spaces and local-only maps");
    }

    private static void rows(Game_Scenarios scenarios, Row... expected) throws Exception {
        lengths(scenarios, expected.length);
        require(Game_Scenarios.SCENARIOS_SIZE == expected.length, "wrong scenario count " + Game_Scenarios.SCENARIOS_SIZE);
        List<?> civs = list(scenarios, "lScenarios_CivNum");
        for (int index = 0; index < expected.length; index++) {
            Row row = expected[index];
            String label = "row " + index + " expected " + row.tag() + " ";
            require(scenarios.getScenarioTag(index).equals(row.tag()), label + "tag " + scenarios.lScenarios_TagsList);
            require(scenarios.getScenarioIsInternal(index) == row.internal(), label + "source");
            require(scenarios.getScenarioName(index).equals(row.name()), label + "name");
            require(scenarios.getScenarioAuthor(index).equals(row.author()), label + "author");
            require(scenarios.getScenarioWiki(index).equals(row.wiki()), label + "wiki");
            require(scenarios.getScenarioYear(index) == row.year(), label + "year");
            require(scenarios.getScenarioMonth(index) == row.month(), label + "month");
            require(scenarios.getScenarioDay(index) == row.day(), label + "day");
            require(scenarios.getScenarioAge(index) == row.age(), label + "age");
            require(scenarios.getScenarioEvents(index) == row.events(), label + "event count");
            require(civs.get(index).equals(row.civs()), label + "civilization count");
        }
    }

    private static void lengths(Game_Scenarios scenarios, int expected) throws Exception {
        for (String name : PARALLEL_FIELDS) {
            int actual = list(scenarios, name).size();
            require(actual == expected, name + " contains " + actual + " rows instead of " + expected);
        }
    }

    private static List<?> list(Game_Scenarios scenarios, String name) throws Exception {
        var field = Game_Scenarios.class.getDeclaredField(name);
        field.setAccessible(true);
        return (List<?>) field.get(scenarios);
    }

    private static void diskTags(Path path, String... wanted) throws Exception {
        String contents = Files.readString(path);
        List<String> actual = new ArrayList<>();
        for (String raw : contents.split(";", -1)) {
            if (!raw.isEmpty()) actual.add(raw);
        }
        List<String> expected = new ArrayList<>(List.of(wanted));
        actual.sort(String::compareTo);
        expected.sort(String::compareTo);
        require(actual.equals(expected), "on disk expected " + expected + " but got " + contents);
    }

    private static void diagnostic(Object[] arguments) {
        if (arguments != null) {
            for (Object argument : arguments) {
                if (argument instanceof Throwable error) CFG.exceptionStack(error);
                else if (argument != null) CFG.diagnostics.add(argument.toString());
            }
        }
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
