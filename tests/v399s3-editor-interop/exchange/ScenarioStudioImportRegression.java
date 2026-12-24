package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public final class ScenarioStudioImportRegression {
    private static final String TAG = "kaissreich";
    private static final String DIRECTORY = "map/Earth/scenarios/";
    private static final String ZIP_SCENARIO = "assets/" + DIRECTORY + TAG + "/";
    private static final String EVENT = "events/" + TAG + "_E";
    private static final String FOCUS = TAG + "_FOCUSES.json";
    private static final String OWNERS = TAG + "_PD";
    private static final String CORES = TAG + "_C";
    private static final String INFO = TAG + "_INFO.json";
    private static final String INDEX = "Age_of_Civilizations";
    private static final String NEW_EVENT = "测试补丁事件";

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Map<String, String> snapshot(Path directory) throws Exception {
        Map<String, String> files = new TreeMap<>();
        if (!Files.isDirectory(directory)) return files;
        try (var paths = Files.walk(directory)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                files.put(directory.relativize(file).toString(), digest(Files.readAllBytes(file)));
            }
        }
        return files;
    }

    private static String digest(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] zip(Map<String, byte[]> files) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(output)) {
            for (var file : files.entrySet()) {
                archive.putNextEntry(new ZipEntry(file.getKey()));
                archive.write(file.getValue());
                archive.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private static Method entryPoint() throws Exception {
        var owner = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport");
        var method = owner.getDeclaredMethod("apply", String.class, String.class, boolean.class, java.io.InputStream.class);
        method.setAccessible(true);
        return method;
    }

    private static void apply(Method method, boolean internal, byte[] archive) throws Exception {
        try {
            method.invoke(null, DIRECTORY, TAG, internal, new ByteArrayInputStream(archive));
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof Exception cause) throw cause;
            throw failure;
        }
    }

    private static void rejected(Method method, Path local, Map<String, byte[]> changes, String message)
            throws Exception {
        Map<String, String> before = snapshot(local);
        try {
            apply(method, false, zip(changes));
            throw new AssertionError("accepted " + message);
        } catch (IOException expected) {
            require(expected.getMessage().contains(message), expected.toString());
        }
        require(before.equals(snapshot(local)), "failed import modified published state " + message);
    }

    private static int eventCount(Path scenario) throws Exception {
        var info = new JsonReader().parse(Files.readString(scenario.resolve(INFO)));
        return info.get("Data_Scenario_Info").get(0).getInt("iEventSize");
    }

    private static Events_GameData readEvents(Path scenario) throws Exception {
        return (Events_GameData) CFG.deserialize(Files.readAllBytes(scenario.resolve(EVENT)));
    }

    private static void catalog(Path scenario, int events) throws Exception {
        CFG.game.getGameScenarios().loadGame_Scenarios(false);
        var rows = CFG.game.getGameScenarios();
        int row = rows.lScenarios_TagsList.indexOf(TAG);
        require(row >= 0 && !rows.getScenarioIsInternal(row), "local override absent from refreshed catalog");
        require(rows.lScenarios_TagsList.stream().filter(TAG::equals).count() == 1, "duplicate row");
        require(rows.getScenarioEvents(row) == events, "incorrect refreshed event count");
        require(eventCount(scenario) == events, "incorrect disk event count");
    }

    private static byte[] nativeEvent(boolean populated) throws Exception {
        Events_GameData root = new Events_GameData();
        if (populated) {
            Event_GameData event = new Event_GameData();
            event.setEventName(NEW_EVENT);
            root.lEvents.add(event);
            root.iEventsSize = 1;
        }
        return CFG.serialize(root);
    }

    private static Scenario_GameData_Province2 owners(Path file) throws Exception {
        return (Scenario_GameData_Province2) CFG.deserialize(Files.readAllBytes(file));
    }

    private static void extract(Path archive, Path root) throws Exception {
        try (var zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                require(entry.getName().startsWith(TAG + "/"), "unexpected fixture path " + entry.getName());
                Path target = root.resolve(entry.getName()).normalize();
                require(target.startsWith(root), "fixture path escaped");
                Files.createDirectories(target.getParent());
                try (var input = zip.getInputStream(entry)) {
                    Files.copy(input, target);
                }
            }
        }
    }

    private static void checkRealPatch(Path archive, Path source, Path selected) throws Exception {
        Map<String, String> expected = snapshot(source);
        boolean eventsChanged = false;
        try (var zip = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                String path = entry.getName();
                if (path.equals("studio-base.json")) continue;
                String name;
                if (path.equals("assets/frontline/focuses.json")) name = FOCUS;
                else if (path.startsWith(ZIP_SCENARIO)) name = path.substring(ZIP_SCENARIO.length());
                else if (path.startsWith("assets/")) name = "studio-assets/" + path.substring("assets/".length());
                else throw new AssertionError("unexpected workbench entry " + path);
                try (var input = zip.getInputStream(entry)) {
                    expected.put(name, digest(input.readAllBytes()));
                }
                eventsChanged |= name.equals(EVENT);
            }
        }
        Map<String, String> installed = snapshot(selected);
        if (eventsChanged) {
            expected.remove(INFO);
            installed.remove(INFO);
            catalog(selected, readEvents(selected).lEvents.size());
        }
        require(installed.equals(expected), "real workbench delta changed unexpected shards or lost bytes");
    }

    private static String sourceConfig(Path work) throws Exception {
        String configured = System.getenv("AOC2_FIXTURE_GAME_ZIP");
        if (configured == null) {
            // The original Game_Ages.loadAges fallback constructs twelve eras.
            set(CFG.gameAges, "iAgesSize", 12);
            return "";
        }
        try (var assets = new ZipFile(configured)) {
            for (String path : List.of("game/Ages.json", "game/Governments.json",
                    "game/civilizations/Age_of_Civilizations", "game/civilizations/GER")) {
                var entry = assets.getEntry(path);
                require(entry != null, "fixture game ZIP lacks " + path);
                Path target = work.resolve("internal").resolve(path);
                Files.createDirectories(target.getParent());
                try (var in = assets.getInputStream(entry)) { Files.copy(in, target); }
            }
        }
        var ages = new JsonReader().parse(Files.readString(work.resolve("internal/game/Ages.json"))).get("Age");
        require(ages.isArray() && ages.size > 0, "real game age table is empty");
        set(CFG.gameAges, "iAgesSize", ages.size);
        var rules = new JsonReader().parse(Files.readString(work.resolve("internal/game/Governments.json"))).get("Government");
        var loaded = new java.util.ArrayList<Ideology>();
        for (var row = rules.child; row != null; row = row.next) {
            String suffix = row.getString("Extra_Tag");
            var ideology = CFG.allocate(Ideology.class);
            set(ideology, "extraTag", suffix.isEmpty() ? suffix : "_" + suffix);
            loaded.add(ideology);
        }
        var manager = CFG.allocate(Ideologies_Manager.class);
        set(manager, "lIdeologies", loaded);
        CFG.ideologiesManager = manager;
        return " using " + ages.size + " actual game eras";
    }

    private static void checkBrowserBundle(Method method, Path delta, Path source, Path local) throws Exception {
        com.badlogic.gdx.utils.JsonValue manifest = null;
        try (var archive = new ZipFile(delta.toFile())) {
            var entry = archive.getEntry("studio-base.json");
            if (entry != null) {
                try (var input = archive.getInputStream(entry)) {
                    manifest = new JsonReader().parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        apply(method, true, Files.readAllBytes(delta));
        if (manifest == null || manifest.getInt("version") == 1) {
            checkRealPatch(delta, source, local.resolve(TAG));
            try (var archive = new ZipFile(delta.toFile())) {
                if (archive.getEntry(ZIP_SCENARIO + INFO) != null && archive.getEntry(ZIP_SCENARIO + EVENT) == null) {
                    require(eventCount(local.resolve(TAG)) == eventCount(source), "author change rewrote original iEventSize");
                }
            }
            return;
        }
        String name = manifest.getString("tag");
        Path installed = local.resolve(name);
        Path pd = installed.resolve(name + "_PD");
        require(Files.isRegularFile(pd) && !Files.exists(local.resolve(TAG)), "new tag wrote selected original");
        String mode = manifest.getString("mode");
        if (mode.equals("copy")) {
            require(Arrays.equals(Files.readAllBytes(pd), Files.readAllBytes(source.resolve(OWNERS))),
                    "actual browser copy lost original ownership");
            var info = new JsonReader().parse(Files.readString(installed.resolve(name + "_INFO.json")))
                    .get("Data_Scenario_Info").get(0);
            try (var archive = new ZipFile(delta.toFile())) {
                var entry = archive.getEntry("assets/" + DIRECTORY + name + "/" + name + "_INFO.json");
                if (entry != null) {
                    try (var input = archive.getInputStream(entry)) {
                        var changed = new JsonReader().parse(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                                .get("Data_Scenario_Info").get(0);
                        require(info.getInt("Age") == changed.getInt("Age")
                                && info.getString("Author").equals(changed.getString("Author")),
                                "actual browser copy lost metadata edits");
                    }
                }
                if (archive.getEntry("assets/" + DIRECTORY + name + "/events/" + name + "_E") == null) {
                    require(info.getInt("iEventSize") == eventCount(source), "copy rewrote the inherited event index count");
                }
            }
        } else {
            var configuration = manifest.get("scenario");
            int capital = configuration.getInt("capital");
            var main = (Scenario_GameData) CFG.deserialize(Files.readAllBytes(installed.resolve(name)));
            require(main.getCivSize() == 1 && main.getCivTag(0).equalsIgnoreCase(configuration.getString("civ"))
                    && main.getCivCapital(0) == capital && main.getStartingArmyInCapitals() == 0, "actual browser blank main");
            if (configuration.getString("civ").equals("ger")) {
                require(main.getCivTag(0).equals("GER"), "actual browser blank did not use the native case of GER");
            }
            var rows = owners(pd).getProvinceOwners();
            require(rows.size() == 6596 && rows.get(capital) == 1 && rows.stream().filter(id -> id != 0).count() == 1,
                    "actual browser blank ownership table");
        }
    }

    public static void main(String[] args) throws Exception {
        require(args.length >= 3, "usage mode work full.zip [real-workbench-delta.zip]");
        String mode = args[0];
        Path work = Path.of(args[1]);
        Path data = Path.of(args[2]);
        var fixture = Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture");
        var constructor = fixture.getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        constructor.newInstance(work);
        CFG.map.select("Earth");
        String realConfig = sourceConfig(work);
        Path internal = Files.createDirectories(work.resolve("internal").resolve(DIRECTORY));
        Path local = work.resolve("local").resolve(DIRECTORY);
        extract(data, internal);
        Files.writeString(internal.resolve(INDEX), TAG + ";");
        CFG.game.initGameScenarios();
        Path source = internal.resolve(TAG);
        Path selected = local.resolve(TAG);
        Map<String, String> original = snapshot(internal);
        if (mode.equals("baseline")) {
            try {
                entryPoint();
                throw new AssertionError("baseline already has a workbench ZIP importer");
            } catch (ClassNotFoundException expected) {
                require(original.equals(snapshot(internal)) && snapshot(local).isEmpty(), "baseline changed files");
                System.out.println("PASS baseline has no workbench ZIP import entry");
                return;
            }
        }

        Method method = entryPoint();
        Map<String, byte[]> first = new LinkedHashMap<>();
        first.put("assets/frontline/focuses.json", bytes("{\"trees\":{}}"));
        first.put(ZIP_SCENARIO + EVENT, nativeEvent(true));
        apply(method, true, zip(first));
        require(original.equals(snapshot(internal)), "internal source changed");
        require(Arrays.equals(Files.readAllBytes(selected.resolve(FOCUS)), Files.readAllBytes(source.resolve(FOCUS))),
                "shared focus table must not overwrite scenario focuses");
        require(readEvents(selected).lEvents.get(0).getEventName().equals(NEW_EVENT), "native event import");
        catalog(selected, 1);
        Map<String, String> imported = snapshot(selected);
        for (var old : snapshot(source).entrySet()) {
            String name = old.getKey();
            if (!List.of(EVENT, INFO).contains(name)) {
                require(old.getValue().equals(imported.get(name)), "unchanged shard differs " + name);
            }
        }
        apply(method, false, zip(Map.of(ZIP_SCENARIO + EVENT, nativeEvent(false))));
        require(readEvents(selected).lEvents.isEmpty(), "explicit empty event list restored old content");
        catalog(selected, 0);

        byte[] oldOwners = Files.readAllBytes(selected.resolve(OWNERS));
        var provinceData = owners(selected.resolve(OWNERS));
        List<Integer> provinceOwners = provinceData.getProvinceOwners();
        require(provinceOwners.size() == 6596 && provinceOwners.get(5097) != 0, "expected actor fixture");
        provinceOwners.set(5097, 0);
        byte[] editedOwners = CFG.serialize(provinceData);
        String manifest = "{\"version\":1,\"map\":\"Earth\",\"tag\":\"" + TAG + "\",\"files\":{\""
                + ZIP_SCENARIO + OWNERS + "\":\"" + digest(oldOwners) + "\"}}";
        Map<String, byte[]> ownerDelta = Map.of("studio-base.json", bytes(manifest), ZIP_SCENARIO + OWNERS, editedOwners);
        apply(method, false, zip(ownerDelta));
        require(owners(selected.resolve(OWNERS)).getProvinceOwners().equals(provinceOwners), "full owner rows differ");
        require(Files.readAllBytes(selected.resolve(INFO)).length > 0 && eventCount(selected) == 0, "owner edit changed event count");
        apply(method, false, zip(ownerDelta));
        require(Arrays.equals(Files.readAllBytes(selected.resolve(OWNERS)), editedOwners), "retry differs from committed patch");

        provinceOwners.set(5097, 1);
        rejected(method, local, Map.of("studio-base.json", bytes(manifest), ZIP_SCENARIO + OWNERS,
                CFG.serialize(provinceData)), "自导出后已改变");
        provinceOwners.set(5097, Integer.MAX_VALUE);
        rejected(method, local, Map.of(ZIP_SCENARIO + OWNERS, CFG.serialize(provinceData)), "国家槽无效");
        provinceOwners.removeLast();
        rejected(method, local, Map.of(ZIP_SCENARIO + OWNERS, CFG.serialize(provinceData)), "长度与原剧本不同");
        rejected(method, local, Map.of(ZIP_SCENARIO + OWNERS, nativeEvent(false)), "不是 Scenario_GameData_Province2");
        rejected(method, local, Map.of("assets/map/Mars/scenarios/" + TAG + "/" + OWNERS, editedOwners),
                "所选地图或剧本不一致");
        rejected(method, local, Map.of(ZIP_SCENARIO + TAG + "_D", editedOwners), "不是 Scenario_GameData_Diplomacy2");
        rejected(method, local, Map.of(ZIP_SCENARIO + TAG + "_UNKNOWN", editedOwners), "不支持的剧本改件");
        rejected(method, local, Map.of("../" + TAG, editedOwners), "无效、重复或过多");
        byte[] cur = Files.readAllBytes(selected.resolve(FOCUS));
        apply(method, false, zip(Map.of("assets/frontline/focuses.json", bytes("{\"trees\":{}}"),
                ZIP_SCENARIO + FOCUS, cur)));
        require(Arrays.equals(Files.readAllBytes(selected.resolve(FOCUS)), cur),
                "scenario focus file must win over shared focus table");
        rejected(method, local, Map.of(ZIP_SCENARIO + FOCUS, bytes("{\"trees\":{\"ger\":[null]}}"),
                ZIP_SCENARIO + EVENT, nativeEvent(true)), "无效或重复的国策");

        var cores = (Province_Cores_GameData) CFG.deserialize(Files.readAllBytes(selected.resolve(CORES)));
        Province_Cores_Civs_GameData oldCore = cores.lProvinces.stream()
                .flatMap(province -> province.lCores.stream()).filter(core -> core.Type == null).findFirst().orElseThrow();
        float originalShare = oldCore.fPercPop;
        oldCore.fPercPop = originalShare + .001f;
        rejected(method, local, Map.of(ZIP_SCENARIO + CORES, CFG.serialize(cores)), "新增核心记录缺少类型");
        oldCore.fPercPop = originalShare;
        oldCore.Type = Province_CoreType.CoreArea;
        byte[] editedCores = CFG.serialize(cores);
        apply(method, false, zip(Map.of(ZIP_SCENARIO + CORES, editedCores)));
        require(Arrays.equals(Files.readAllBytes(selected.resolve(CORES)), editedCores), "existing null cores lost");

        for (int index = 3; index < args.length; index++) {
            if (Files.isDirectory(local)) {
                try (var files = Files.walk(local)) {
                    for (Path path : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
            Path delta = Path.of(args[index]);
            checkBrowserBundle(method, delta, source, local);
            require(original.equals(snapshot(internal)), "real workbench import modified the packaged original");
            System.out.println("PASS actual workbench file " + args[index] + realConfig);
        }
        if (!Files.exists(selected.resolve(TAG))) {
            apply(method, true, zip(Map.of(ZIP_SCENARIO + EVENT, nativeEvent(false))));
        }
        require(original.equals(snapshot(internal)), "packaged source changed late");
        checkNativeFiles(method, source, selected);
        checkCopy(method, source, selected);
        checkCopyEventSidecars(method, selected);
        checkCountrySlots(method, work.resolve("country-slots"));
        checkNew(method, work.resolve("country-slots"));
        checkOpeningPoints();
        System.out.println("PASS workbench import baseline conflicts, explicit empty events, metadata, legacy cores, original file preservation");
    }

    private static void checkNativeFiles(Method method, Path source, Path selected) throws Exception {
        Map<String, byte[]> nativeFiles = new LinkedHashMap<>();
        for (String suffix : List.of("", "_D", "_W", "_HRE", "_Zetvl", "_PB")) {
            String name = TAG + suffix;
            if (Files.isRegularFile(source.resolve(name))) nativeFiles.put(ZIP_SCENARIO + name,
                    Files.readAllBytes(source.resolve(name)));
        }
        apply(method, false, zip(nativeFiles));
        for (var entry : nativeFiles.entrySet()) {
            require(Arrays.equals(Files.readAllBytes(selected.resolve(entry.getKey().substring(ZIP_SCENARIO.length()))),
                    entry.getValue()), "native shard changed on byte-for-byte roundtrip " + entry.getKey());
        }
        byte[] metadata = bytes("""
                {"Data_Scenario_Info":[{"Name":"改写的标题","Author":"作者","Wiki":"保留网址",
                "Year":-20,"Month":2,"Day":28,"Age":0,"Civs":0,"iEventSize":999}]}
                """);
        var emptyWasteland = new Scenario_WastelandProvinces_GameData(new java.util.ArrayList<>());
        var emptyDiplomacy = new Scenario_GameData_Diplomacy2();
        for (var field : Scenario_GameData_Diplomacy2.class.getDeclaredFields()) {
            if (!List.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            field.set(emptyDiplomacy, new java.util.ArrayList<>());
        }
        Map<String, byte[]> clear = Map.of(ZIP_SCENARIO + INFO, metadata, ZIP_SCENARIO + EVENT, nativeEvent(false),
                ZIP_SCENARIO + TAG + "_D", CFG.serialize(emptyDiplomacy),
                ZIP_SCENARIO + TAG + "_W", CFG.serialize(emptyWasteland),
                ZIP_SCENARIO + TAG + "_HRE", CFG.serialize(new HolyRomanEmpire_GameData()),
                ZIP_SCENARIO + TAG + "_Zetvl", CFG.serialize(new Save_Scenarios_Zetvl()),
                ZIP_SCENARIO + TAG + "_PB", CFG.serialize(new ProvinceBuffs_GameData()));
        apply(method, false, zip(clear));
        var info = new JsonReader().parse(Files.readString(selected.resolve(INFO))).get("Data_Scenario_Info").get(0);
        long owners = owners(selected.resolve(OWNERS)).getProvinceOwners().stream().filter(id -> id > 0).distinct().count();
        require(info.getString("Name").equals("改写的标题") && info.getString("Wiki").equals("保留网址")
                && info.getString("Author").equals("作者") && info.getInt("Year") == -20 && info.getInt("Civs") == owners
                && info.getInt("iEventSize") == 0, "metadata edits or derived counts were lost");
        for (var entry : clear.entrySet()) {
            String name = entry.getKey().substring(ZIP_SCENARIO.length());
            if (!name.equals(INFO)) require(Arrays.equals(Files.readAllBytes(selected.resolve(name)), entry.getValue()),
                    "native clear was replaced with assets " + name);
        }
        Path meta = selected.resolve(INFO);
        String old = Files.readString(meta);
        var stale = new JsonReader().parse(old);
        stale.get("Data_Scenario_Info").get(0).get("iEventSize").set(9L, "9");
        Files.writeString(meta, stale.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json));
        stale.get("Data_Scenario_Info").get(0).get("Author").set("仅改作者");
        stale.get("Data_Scenario_Info").get(0).get("iEventSize").set(999L, "999");
        apply(method, false, zip(Map.of(ZIP_SCENARIO + INFO,
                bytes(stale.toJson(com.badlogic.gdx.utils.JsonWriter.OutputType.json)))));
        require(eventCount(selected) == 9 && readEvents(selected).lEvents.isEmpty()
                && new JsonReader().parse(Files.readString(meta)).get("Data_Scenario_Info").get(0)
                        .getString("Author").equals("仅改作者"), "author-only edit rewrote the old event index count");
        Files.writeString(meta, old);
        rejected(method, selected.getParent(), Map.of(ZIP_SCENARIO + INFO,
                bytes(new String(metadata, StandardCharsets.UTF_8).replace("\"Day\":28", "\"Day\":31"))), "日期或纪元无效");
        rejected(method, selected.getParent(), Map.of(ZIP_SCENARIO + TAG + "_W",
                CFG.serialize(new Scenario_WastelandProvinces_GameData(new java.util.ArrayList<>(List.of(6596))))),
                "荒地引用无效");
        rejected(method, selected.getParent(), Map.of(ZIP_SCENARIO + "preview.png", bytes("invalid PNG")), "剧本预览");
        System.out.println("PASS actual main and native diplomacy, wasteland, empire, population, Buff byte-for-byte, clearing, coupled metadata");
    }

    private static void checkCopy(Method method, Path source, Path selected) throws Exception {
        String tag = "studio-copy";
        String target = "assets/" + DIRECTORY + tag + "/";
        String name = tag + "_INFO.json";
        String manifest = "{\"version\":2,\"mode\":\"copy\",\"map\":\"Earth\",\"sourceTag\":\"" + TAG
                + "\",\"tag\":\"" + tag + "\",\"files\":{\"" + target + name + "\":\""
                + digest(Files.readAllBytes(selected.resolve(INFO))) + "\"}}";
        Map<String, String> prior = snapshot(selected);
        byte[] info = bytes(Files.readString(selected.resolve(INFO)).replace("改写的标题", "复制后的标题"));
        Map<String, byte[]> archive = Map.of("studio-base.json", bytes(manifest), target + name, info);
        apply(method, false, zip(archive));
        Path copied = selected.getParent().resolve(tag);
        require(Files.isRegularFile(copied.resolve(tag)) && Files.isRegularFile(copied.resolve(tag + "_PD"))
                && Files.isRegularFile(copied.resolve("events/" + tag + "_E")), "native copied names were not based on the new tag");
        require(Arrays.equals(Files.readAllBytes(copied.resolve(tag + "_W")), Files.readAllBytes(selected.resolve(TAG + "_W"))),
                "copy dropped an untouched author shard");
        require(Files.readString(copied.resolve(name)).contains("复制后的标题"), "copy did not apply the new label");
        require(prior.equals(snapshot(selected)), "copy changed the source project");
        CFG.game.getGameScenarios().loadGame_Scenarios(false);
        var rows = CFG.game.getGameScenarios();
        require(rows.lScenarios_TagsList.stream().filter(tag::equals).count() == 1
                && rows.lScenarios_TagsList.stream().filter(TAG::equals).count() == 1, "copy was not registered independently");
        rejected(method, selected.getParent(), archive, "新剧本标签已存在");
        String other = "studio-conflict";
        String conflict = manifest.replace(tag, other).replace(digest(Files.readAllBytes(selected.resolve(INFO))),
                "0".repeat(64));
        rejected(method, selected.getParent(), Map.of("studio-base.json", bytes(conflict),
                target.replace(tag, other) + name.replace(tag, other), info), "自导出后已改变");
        require(!Files.exists(selected.getParent().resolve(other)) && Files.isRegularFile(source.resolve(TAG)),
                "conflict published a copy or removed the packaged scenario");
        System.out.println("PASS copy protocol source identity, isolated native names, one row per label, collisions and hash conflicts");
    }

    private static Map<String, byte[]> eventCopy(String tag, String suffix, String baseline, byte[] body) {
        String path = "assets/" + DIRECTORY + tag + "/events/" + tag + suffix;
        String manifest = "{\"version\":2,\"mode\":\"copy\",\"map\":\"Earth\",\"sourceTag\":\"" + TAG
                + "\",\"tag\":\"" + tag + "\",\"files\":{\"" + path + "\":" + baseline + "}}";
        return Map.of("studio-base.json", bytes(manifest), path, body);
    }

    private static void checkCopyEventSidecars(Method method, Path selected) throws Exception {
        String suffix = "_E.json";
        byte[] original = bytes("{\"events\":[]}");
        byte[] edited = bytes("{\"events\":[],\"author\":\"changed\"}");
        Path old = selected.resolve("events/" + TAG + suffix);
        Files.write(old, original);
        Path legacy = selected.getParent().resolve("event-legacy");
        apply(method, false, zip(eventCopy("event-legacy", suffix, "null", original)));
        require(!Files.exists(legacy.resolve("events/" + TAG + suffix))
                && Arrays.equals(original, Files.readAllBytes(legacy.resolve("events/event-legacy" + suffix))),
                "legacy identical sidecar did not reduce to a single destination name");
        rejected(method, selected.getParent(), eventCopy("event-unchecked", suffix, "null", edited), "事件文件与来源不同");
        String baseline = "\"" + digest(original) + "\"";
        apply(method, false, zip(eventCopy("event-edited", suffix, baseline, edited)));
        Path changed = selected.getParent().resolve("event-edited/events/event-edited" + suffix);
        require(Arrays.equals(edited, Files.readAllBytes(changed)) && Arrays.equals(original, Files.readAllBytes(old)),
                "checked event edit changed the original or did not publish");

        Path collision = selected.resolve("events/event-collision" + suffix);
        Files.write(collision, edited);
        rejected(method, selected.getParent(), eventCopy("event-collision", suffix, baseline, edited), "两份不同的事件文件");
        Files.write(collision, original);
        apply(method, false, zip(eventCopy("event-collision", suffix, baseline, edited)));
        require(!Files.exists(selected.getParent().resolve("event-collision/events/" + TAG + suffix)),
                "identical aliases were preserved inside the new copy");
        System.out.println("PASS v2 event sidecars rebase atomically, require author hashes for edits and reject conflicting aliases");
    }

    private static void set(Object object, String fieldName, Object value) throws Exception {
        var field = object.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static byte[] scenarioMain(String... tags) throws Exception {
        var data = new Scenario_GameData();
        set(data, "lCivsTags", new java.util.ArrayList<>(List.of(tags)));
        set(data, "lCivsCapitals", new java.util.ArrayList<>(java.util.Collections.nCopies(tags.length, 0)));
        for (String field : List.of("lHappiness", "lStartingMoney", "lTechnologyLevels")) {
            set(data, field, new java.util.ArrayList<>());
        }
        return CFG.serialize(data);
    }

    private static byte[] owners(Integer... ids) throws Exception {
        var data = new Scenario_GameData_Province2();
        set(data, "lProvinceOwners", new java.util.ArrayList<>(List.of(ids)));
        return CFG.serialize(data);
    }

    private static byte[] garrison(int country) throws Exception {
        var data = new Scenario_GameData_Armies();
        data.lArmies = new java.util.ArrayList<>(List.of(new Scenario_GameData_Army(2, country, 15)));
        return CFG.serialize(data);
    }

    private static Map<String, byte[]> countryPatch(Path source, String mapping, Map<String, byte[]> changes)
            throws Exception {
        var archive = new LinkedHashMap<String, byte[]>();
        var hashes = new java.util.StringJoiner(",", "{", "}");
        for (var part : changes.entrySet()) {
            Path old = source.resolve(part.getKey());
            String path = ZIP_SCENARIO + part.getKey();
            String hash = Files.isRegularFile(old) ? "\"" + digest(Files.readAllBytes(old)) + "\"" : "null";
            hashes.add("\"" + path + "\":" + hash);
            archive.put(path, part.getValue());
        }
        archive.put("studio-base.json", bytes("{\"version\":1,\"map\":\"Earth\",\"tag\":\"" + TAG
                + "\",\"countrySlots\":" + mapping + ",\"files\":" + hashes + "}"));
        return archive;
    }

    private static void checkCountrySlots(Method method, Path work) throws Exception {
        var constructor = Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture")
                .getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        constructor.newInstance(work);
        CFG.map.select("Earth");
        Ideologies_Manager governments = CFG.allocate(Ideologies_Manager.class);
        Ideology original = CFG.allocate(Ideology.class);
        Ideology variant = CFG.allocate(Ideology.class);
        set(original, "extraTag", "");
        set(variant, "extraTag", "_g");
        set(governments, "lIdeologies", new java.util.ArrayList<>(List.of(original, variant)));
        CFG.ideologiesManager = governments;
        Path local = work.resolve("local").resolve(DIRECTORY);
        Path source = Files.createDirectories(local.resolve(TAG));
        Files.writeString(local.resolve(INDEX), TAG + ";");
        Files.write(source.resolve(TAG), scenarioMain("alpha", "beta", "gamma"));
        Files.write(source.resolve(OWNERS), owners(1, 2, 3));
        Files.write(source.resolve(TAG + "_A"), garrison(3));
        Files.write(source.resolve(TAG + "_W"), CFG.serialize(new Scenario_WastelandProvinces_GameData(
                new java.util.ArrayList<>())));
        Files.writeString(source.resolve(INFO), """
                {"Data_Scenario_Info":[{"Name":"Country test","Author":"","Wiki":"","Year":1,"Month":1,
                "Day":1,"Age":0,"Civs":3,"iEventSize":0}]}
                """);
        CFG.game.initGameScenarios();
        Map<String, byte[]> changes = new LinkedHashMap<>();
        changes.put(TAG, scenarioMain("alpha", "gamma"));
        changes.put(OWNERS, owners(1, 0, 2));
        rejected(method, local, countryPatch(source, "[1,0,2]", changes), "无效的驻军");
        changes.put(TAG + "_A", garrison(2));
        rejected(method, local, countryPatch(source, "[2,0,1]", changes), "原顺序");
        changes.put(TAG, scenarioMain("gamma", "alpha"));
        rejected(method, local, countryPatch(source, "[1,0,2]", changes), "国家槽顺序");
        changes.put(TAG, scenarioMain("alpha", "gamma"));
        apply(method, false, zip(countryPatch(source, "[1,0,2]", changes)));

        var data = (Scenario_GameData) CFG.deserialize(Files.readAllBytes(source.resolve(TAG)));
        var armies = (Scenario_GameData_Armies) CFG.deserialize(Files.readAllBytes(source.resolve(TAG + "_A")));
        var info = new JsonReader().parse(Files.readString(source.resolve(INFO))).get("Data_Scenario_Info").get(0);
        require(data.getCivSize() == 2 && data.getCivTag(1).equals("gamma")
                && armies.lArmies.get(0).getCivID() == 2 && info.getInt("Civs") == 2
                && owners(source.resolve(OWNERS)).getProvinceOwners().equals(List.of(1, 0, 2)),
                "middle deletion changed a surviving country identity or left an old reference");

        apply(method, false, zip(Map.of(ZIP_SCENARIO + TAG, scenarioMain("alpha_g", "gamma"))));
        data = (Scenario_GameData) CFG.deserialize(Files.readAllBytes(source.resolve(TAG)));
        require(data.getCivTag(0).equals("alpha_g"), "native political suffix preserved no country slot");
        System.out.println("PASS actual arbitrary middle country deletion, checked remap and atomic authority");
    }

    private static Map<String, byte[]> blankScenario(String tag, String country, int capital) {
        String manifest = "{\"version\":2,\"mode\":\"new\",\"map\":\"Earth\",\"sourceTag\":\"" + TAG
                + "\",\"tag\":\"" + tag + "\",\"files\":{},\"scenario\":{\"name\":\"全新剧本\","
                + "\"author\":\"作者\",\"civ\":\"" + country + "\",\"capital\":" + capital + "}}";
        return Map.of("studio-base.json", bytes(manifest));
    }

    private static void checkNew(Method method, Path work) throws Exception {
        Path world = work.resolve("local").resolve(DIRECTORY);
        Path source = world.resolve(TAG);
        Path known = work.resolve("internal/game/civilizations/first");
        Files.createDirectories(known.getParent());
        Files.write(known, CFG.serialize(new Civilization_GameData3("first", 180, 50, 80)));
        Files.createDirectories(source.resolve("events"));
        Files.write(source.resolve(EVENT), nativeEvent(true));
        Files.write(source.resolve(FOCUS), bytes("{\"trees\":{}}"));
        Files.write(source.resolve("author-sidecar.txt"), bytes("author file"));
        Map<String, String> snapshot = snapshot(source);
        rejected(method, world, blankScenario("blank-invalid", "unknown", 1), "没有可用的国家");
        rejected(method, world, blankScenario("blank-outside", "first", 5), "数字超出范围 capital");
        Map<String, byte[]> patch = blankScenario("blank-scenario", "first_g", 1);
        apply(method, false, zip(patch));
        Path created = world.resolve("blank-scenario");
        var main = (Scenario_GameData) CFG.deserialize(Files.readAllBytes(created.resolve("blank-scenario")));
        require(main.getCivSize() == 1 && main.getCivTag(0).equals("first_g") && main.getCivCapital(0) == 1
                && main.getStartingArmyInCapitals() == 0 && main.getNeutralArmy() == 0
                && owners(created.resolve("blank-scenario_PD")).getProvinceOwners().equals(List.of(0, 1, 0)),
                "fresh world inherited author rule or owners");
        var event = (Events_GameData) CFG.deserialize(Files.readAllBytes(created.resolve("events/blank-scenario_E")));
        var armies = (Scenario_GameData_Armies) CFG.deserialize(Files.readAllBytes(created.resolve("blank-scenario_A")));
        var diplomacy = (Scenario_GameData_Diplomacy2) CFG.deserialize(Files.readAllBytes(created.resolve("blank-scenario_D")));
        require(event.lEvents.isEmpty() && armies.lArmies.isEmpty() && diplomacy.getRelations().isEmpty()
                && new JsonReader().parse(Files.readString(created.resolve("blank-scenario_FOCUSES.json")))
                        .get("trees").size == 0
                && !Files.exists(created.resolve("author-sidecar.txt")) && snapshot.equals(snapshot(source)),
                "new template cloned a source author asset or altered original");
        rejected(method, world, patch, "新剧本标签已存在");
        CFG.game.getGameScenarios().loadGame_Scenarios(false);
        require(CFG.game.getGameScenarios().lScenarios_TagsList.containsAll(List.of(TAG, "blank-scenario")),
                "new scenario was not in fresh native catalog");
        System.out.println("PASS native empty scene creation, one capital, clean generation, original intact and collision protection");
    }

    private static void checkOpeningPoints() throws Exception {
        Civilization civ = CFG.allocate(Civilization.class);
        civ.civGameData = new Save_Civ_GameData();
        Class<?> panelClass = Class.forName("age.of.civilizations2.jakowski.lukasz.IndustryUi$Panel");
        Object panel = CFG.allocate(panelClass);
        set(panel, "editor", true);
        Class<?> setter = Class.forName(panelClass.getName() + "$27");
        var panelAction = setter.getDeclaredConstructor(panelClass, Civilization.class);
        panelAction.setAccessible(true);
        Object action = panelAction.newInstance(panel, civ);
        Method set = setter.getDeclaredMethod("set", double.class);
        set.setAccessible(true);
        set.invoke(action, 0d);
        var stored = civ.civGameData.scenarioInitialSetup;
        var balance = stored.getClass().getDeclaredField("initialDiplomacyPoints");
        balance.setAccessible(true);
        require((Integer) balance.get(stored) == 0 && civ.getDiplomacyPoints() == 0, "native editor did not author explicit zero");
        set.invoke(action, 325d);
        require((Integer) balance.get(stored) == 325 && civ.getDiplomacyPoints() == 325, "legacy runtime cap changed editor value");
        var restored = CFG.deserialize(CFG.serialize(stored));
        require((Integer) balance.get(restored) == 325, "editor diplomacy did not serialize");
        Class<?> opening = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioCountryOpening");
        Method start = opening.getDeclaredMethod("startDiplomacy", Civilization.class, int.class);
        start.setAccessible(true);
        civ.setForceDiplomacyPoints(0);
        start.invoke(null, civ, 22);
        require(civ.getDiplomacyPoints() == 325, "start overwrote authored diplomacy");
        balance.set(stored, 0);
        start.invoke(null, civ, 22);
        require(civ.getDiplomacyPoints() == 0, "start replaced explicit zero with era default");
        set(civ, "iCivID", 1);
        set(CFG.game, "lCivs", new java.util.ArrayList<>(List.of(CFG.allocate(Civilization.class), civ)));
        set(CFG.game, "iCivsSize", 2);
        Class<?> industry = Class.forName("age.of.civilizations2.jakowski.lukasz.IndustryRules");
        Method liveCountry = industry.getDeclaredMethod("country", int.class);
        liveCountry.setAccessible(true);
        Object active = liveCountry.invoke(null, 1);
        set(active, "politicalPointsEncoded", 326);
        Method capture = industry.getDeclaredMethod("capture", Civilization.class, stored.getClass());
        capture.setAccessible(true);
        capture.invoke(null, civ, stored);
        var savedIndustry = stored.getClass().getDeclaredField("industry");
        savedIndustry.setAccessible(true);
        Object saved = savedIndustry.get(stored);
        var political = saved.getClass().getDeclaredField("politicalPointsEncoded");
        political.setAccessible(true);
        require(saved != active && political.getInt(saved) == 326, "native scenario capture discarded political points");
        System.out.println("PASS native editor diplomacy setter, persisted value and explicit zero");
    }
}
