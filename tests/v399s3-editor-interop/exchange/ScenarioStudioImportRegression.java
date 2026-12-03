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
        require(Arrays.equals(Files.readAllBytes(selected.resolve(FOCUS)), bytes("{\"trees\":{}}")), "focus alias");
        require(readEvents(selected).lEvents.get(0).getEventName().equals(NEW_EVENT), "native event import");
        catalog(selected, 1);
        Map<String, String> imported = snapshot(selected);
        for (var old : snapshot(source).entrySet()) {
            String name = old.getKey();
            if (!List.of(EVENT, FOCUS, INFO).contains(name)) {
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
        rejected(method, local, Map.of(ZIP_SCENARIO + TAG + "_D", editedOwners), "不支持的剧本改件");
        rejected(method, local, Map.of("../" + TAG, editedOwners), "无效、重复或过多");
        rejected(method, local, Map.of("assets/frontline/focuses.json", bytes("{\"trees\":{}}"),
                ZIP_SCENARIO + FOCUS, bytes("{\"trees\":{}}")), "多个改件");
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
            Files.delete(local.resolve(INDEX));
            try (var files = Files.walk(selected)) {
                for (Path path : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
            Path delta = Path.of(args[index]);
            apply(method, true, Files.readAllBytes(delta));
            require(original.equals(snapshot(internal)), "real workbench import modified the packaged original");
            checkRealPatch(delta, source, selected);
            System.out.println("PASS actual workbench file " + args[index]);
        }
        require(original.equals(snapshot(internal)), "packaged source changed late");
        System.out.println("PASS workbench import baseline conflicts, explicit empty events, metadata, legacy cores, original file preservation");
    }
}
