package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class ScenarioSaveRegression {
    private static final String MAP = "mapA";
    private static final String TAG = "custom";
    private static final String INDEX = "Age_of_Civilizations";
    private static final int INTERRUPTED = 77;
    private static final List<String> REQUIRED =
            List.of("", "_A", "_C", "_D", "_HRE", "_PD", "_W", "_Zetvl", "_PB", "_INFO.json");
    private static final Class<?> FIXTURE = fixtureClass();

    private enum Fault {
        NONE,
        CORE_IO,
        PB_IO,
        INDEX_IO,
        KILL_AFTER_EVENT,
        KILL_OLD_MOVED,
        KILL_NEW_MOVED,
        KILL_INDEXED,
        BLOCK_A_ROLLBACK
    }

    private static Fault fault = Fault.NONE;
    private static String activeTag = TAG;
    private static Path local;
    private static Path packaged;

    private static Class<?> fixtureClass() {
        try {
            return Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture");
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(failure);
        }
    }

    private static Object setup(Path root, boolean initialise) throws Exception {
        Constructor<?> constructor = FIXTURE.getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        Object fixture = constructor.newInstance(root);
        local = root.resolve("local/map/" + MAP + "/scenarios");
        packaged = root.resolve("internal/map/" + MAP + "/scenarios");
        CFG.map.defaultTag = "builtin";
        if (initialise) {
            Method builtin = FIXTURE.getDeclaredMethod("builtin");
            builtin.setAccessible(true);
            builtin.invoke(fixture);
            CFG.game.initGameScenarios();
            Method seed = ScenarioIndexRegression.class.getDeclaredMethod("seedMap");
            seed.setAccessible(true);
            seed.invoke(null);
        }
        return fixture;
    }

    private static void require(boolean success, String failure) {
        if (!success) throw new AssertionError(failure);
    }

    private static void prepare(String tag, String name) throws Exception {
        activeTag = tag;
        CFG.CREATE_SCENARIO_GAME_DATA_TAG = tag;
        CFG.CREATE_SCENARIO_NAME = name;
        CFG.CREATE_SCENARIO_AUTHOR = "作者";
        CFG.CREATE_SCENARIO_WIKI = "测试";
        Game_Calendar.currentYear = 2000;
        Game_Calendar.currentMonth = 6;
        Game_Calendar.currentDay = 24;
        Event_GameData event = new Event_GameData();
        event.setEventName(name);
        CFG.eventsManager.eventsGD.lEvents.clear();
        CFG.eventsManager.eventsGD.lEvents.add(event);
        CFG.diagnostics.clear();
    }

    private static void save(String tag, String name) throws Exception {
        prepare(tag, name);
        require(
                CFG.game.saveScenarioResult399s(),
                "native editor returned false " + CFG.diagnostics);
    }

    private static Path pending(String tag) {
        return local.getParent().resolve(".scenario-editor-399s/pending").resolve(tag);
    }

    private static Path previous(String tag) {
        return local.getParent().resolve(".scenario-editor-399s/previous").resolve(tag);
    }

    // This hook runs just before the real native persistence operation.
    public static void beforeWrite(FileHandle handle) {
        File file = handle.file();
        String name = file.getName();
        if (fault == Fault.KILL_AFTER_EVENT && name.equals(activeTag))
            Runtime.getRuntime().halt(INTERRUPTED);
        boolean core = fault == Fault.CORE_IO && name.equals(activeTag);
        boolean pb = fault == Fault.PB_IO && name.equals(activeTag + "_PB");
        boolean index = fault == Fault.INDEX_IO && name.equals(INDEX);
        if (core || pb || index) {
            fault = Fault.NONE;
            throw new GdxRuntimeException("fixture I/O at " + name, new IOException("disk full"));
        }
    }

    public static void beforeDirectorySync(File directory) {
        if (fault == Fault.KILL_INDEXED) {
            try {
                Path index = local.resolve(INDEX);
                if (Files.isRegularFile(index)
                        && Files.readString(index).contains(activeTag + ";")
                        && Files.isRegularFile(pending(activeTag).resolve("intent"))) {
                    Runtime.getRuntime().halt(INTERRUPTED);
                }
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
        }

        if (fault != Fault.KILL_OLD_MOVED && fault != Fault.KILL_NEW_MOVED) return;
        Path pending = pending(activeTag);
        boolean old = Files.isDirectory(pending.resolve("old"));
        boolean stage = Files.isDirectory(pending.resolve("new"));
        boolean live = Files.isDirectory(local.resolve(activeTag));
        if ((fault == Fault.KILL_OLD_MOVED && old && stage && !live)
                || (fault == Fault.KILL_NEW_MOVED
                        && !stage
                        && live
                        && Files.isRegularFile(pending.resolve("intent")))) {
            Runtime.getRuntime().halt(INTERRUPTED);
        }
    }

    public static void beforeMove(File source, File target) throws IOException {
        if (fault == Fault.BLOCK_A_ROLLBACK
                && source.toPath().equals(local.resolve(TAG))
                && target.toPath().equals(pending(TAG).resolve("new"))) {
            throw new IOException("fixture blocks only the damaged generation rollback");
        }
    }

    private static Map<String, String> snapshot(Path dir) throws Exception {
        Map<String, String> data = new TreeMap<>();
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                byte[] bytes = Files.readAllBytes(file);
                data.put(
                        dir.relativize(file).toString(),
                        HexFormat.of()
                                .formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
            }
        }
        return data;
    }

    private static String eventName(Path generation, String tag) throws Exception {
        Path file = generation.resolve("events").resolve(tag + "_E");
        Events_GameData events = (Events_GameData) CFG.deserialize(Files.readAllBytes(file));
        require(events.lEvents.size() == 1, "one event expected in " + file);
        return events.lEvents.get(0).getEventName();
    }

    private static void checkGeneration(String tag, String name) throws Exception {
        Path target = local.resolve(tag);
        for (String suffix : REQUIRED)
            require(Files.size(target.resolve(tag + suffix)) > 0, "missing " + suffix);
        require(eventName(target, tag).equals(name), "unexpected event generation at " + target);
        require(
                Files.readString(target.resolve(tag + "_INFO.json")).contains(name),
                "metadata generation differs");
        var owners =
                (Scenario_GameData_Province2)
                        CFG.deserialize(Files.readAllBytes(target.resolve(tag + "_PD")));
        require(owners.getProvinceOwners().equals(List.of(1)), "native province owners");
        require(
                CFG.deserialize(Files.readAllBytes(target.resolve(tag + "_PB")))
                        instanceof ProvinceBuffs_GameData,
                "native PB payload");
        Game_Scenarios catalogue = CFG.game.getGameScenarios();
        int row = catalogue.lScenarios_TagsList.indexOf(tag);
        require(
                row >= 0 && !catalogue.getScenarioIsInternal(row),
                "scenario registered as selected local generation");
        require(
                new ArrayList<>(catalogue.lScenarios_TagsList).stream().filter(tag::equals).count()
                        == 1,
                "duplicate catalogue entry for " + tag);
    }

    private static void testIo(Path root, boolean candidate) throws Exception {
        setup(root, true);
        save(TAG, "first generation");
        Path live = local.resolve(TAG);
        Files.writeString(live.resolve("preview.png"), "custom preview");
        Map<String, String> before = snapshot(live);
        byte[] index = Files.readAllBytes(local.resolve(INDEX));
        for (Fault item :
                candidate ? List.of(Fault.CORE_IO, Fault.PB_IO) : List.of(Fault.CORE_IO)) {
            prepare(TAG, "failed " + item);
            fault = item;
            require(!CFG.game.saveScenarioResult399s(), "I/O failure reported success " + item);
            require(
                    CFG.diagnostics.stream().anyMatch(msg -> msg.contains("剧本保存失败")),
                    "missing save feedback");
            require(
                    java.util.Arrays.equals(index, Files.readAllBytes(local.resolve(INDEX))),
                    "index changed " + item);
            if (candidate) {
                require(
                        before.equals(snapshot(live)),
                        "transaction changed old generation " + item);
                require(!Files.exists(pending(TAG)), "rollback left active transaction " + item);
                CFG.game.initGameScenarios();
                checkGeneration(TAG, "first generation");
            } else {
                require(
                        eventName(live, TAG).equals("failed CORE_IO"),
                        "baseline failed to reproduce event replaced before core I/O");
                require(
                        Files.readString(live.resolve(TAG + "_INFO.json"))
                                .contains("first generation"),
                        "baseline metadata changed too early");
            }
        }
        if (candidate) {
            prepare("index-first-save", "must remain unpublished");
            fault = Fault.INDEX_IO;
            require(!CFG.game.saveScenarioResult399s(), "index write failure reported success");
            require(
                    !Files.exists(local.resolve("index-first-save")),
                    "failed index left first save published");
            require(
                    java.util.Arrays.equals(index, Files.readAllBytes(local.resolve(INDEX))),
                    "failed index changed original index");
            require(
                    before.equals(snapshot(live)),
                    "another healthy scenario changed after index failure");
            save(TAG, "successful retry");
            checkGeneration(TAG, "successful retry");
            require(
                    before.equals(snapshot(previous(TAG))),
                    "previous complete generation was not kept");
            require(
                    Files.readString(live.resolve("preview.png")).equals("custom preview"),
                    "unrelated local extra removed");
            byte[] builtIn = Files.readAllBytes(packaged.resolve("builtin/builtin_INFO.json"));
            save("builtin", "local override");
            checkGeneration("builtin", "local override");
            require(
                    java.util.Arrays.equals(
                            builtIn,
                            Files.readAllBytes(packaged.resolve("builtin/builtin_INFO.json"))),
                    "built-in scenario was modified");
            require(
                    Files.readString(local.resolve(INDEX)).equals("custom;builtin;"),
                    "index affected another row");
            prepare(TAG, "standalone buff edit");
            Field loadedTag = PBManager.class.getDeclaredField("sLoadedTag");
            loadedTag.setAccessible(true);
            loadedTag.set(null, TAG);
            PBManager.gameData = new ProvinceBuffs_GameData();
            Path buff = live.resolve(TAG + "_PB");
            byte[] oldBuff = Files.readAllBytes(buff);
            fault = Fault.PB_IO;
            require(
                    !PBManager.saveSelectionIdentity(),
                    "standalone Buff write failure returned success");
            require(
                    java.util.Arrays.equals(oldBuff, Files.readAllBytes(buff)),
                    "single-file failure changed Buff");
            require(PBManager.saveSelectionIdentity(), "standalone Buff retry failed");
            require(
                    eventName(live, TAG).equals("successful retry"),
                    "standalone Buff path changed events");
        }
        System.out.println(
                "PASS native saves, controlled disk failures, retry and source precedence");
    }

    private static void interrupt(Path root, Fault when, boolean newScenario) throws Exception {
        setup(root, true);
        if (!newScenario) save(TAG, "before crash");
        prepare(TAG, "after crash");
        fault = when;
        CFG.game.saveScenarioResult399s();
        throw new AssertionError("expected process interruption " + when);
    }

    private static void restart(
            Path root, String expected, boolean previousExpected, boolean corrupted)
            throws Exception {
        setup(root, false);
        if (corrupted)
            Files.writeString(local.resolve(TAG).resolve(TAG + "_PD"), "bad pending data");
        CFG.game.initGameScenarios();
        checkGeneration(TAG, expected);
        require(!Files.exists(pending(TAG)), "startup did not retire recovered transaction");
        require(
                Files.exists(previous(TAG)) == previousExpected,
                "unexpected previous generation after restart");
        if (previousExpected)
            require(
                    eventName(previous(TAG), TAG).equals("before crash"),
                    "incorrect archived generation");
        if (corrupted)
            require(
                    CFG.diagnostics.stream().anyMatch(msg -> msg.contains("无法恢复剧本")),
                    "corruption was not diagnosed");
        System.out.println(
                "PASS cold startup recovered " + expected + (corrupted ? " after corruption" : ""));
    }

    private static void restartMissingRecord(Path root, boolean corrupt) throws Exception {
        setup(root, false);
        Path intent = pending(TAG).resolve("intent");
        if (corrupt) Files.writeString(intent, "bad recovery record");
        else Files.delete(intent);
        CFG.game.initGameScenarios();
        checkGeneration(TAG, "before crash");
        require(!Files.exists(pending(TAG)), "startup did not retire broken recovery record");
        require(
                CFG.diagnostics.stream().anyMatch(msg -> msg.contains("无法恢复剧本")),
                "broken record diagnostic");
        System.out.println(
                "PASS old generation recovered despite "
                        + (corrupt ? "corrupt" : "missing")
                        + " record");
    }

    private static void otherSaveBeforeRecovery(Path root) throws Exception {
        setup(root, false);
        Files.writeString(local.resolve(TAG).resolve(TAG + "_PD"), "damaged active candidate");
        fault = Fault.BLOCK_A_ROLLBACK;
        CFG.game.initGameScenarios();
        require(
                !CFG.game.getGameScenarios().lScenarios_TagsList.contains(TAG),
                "unverified candidate was listed");
        Method seed = ScenarioIndexRegression.class.getDeclaredMethod("seedMap");
        seed.setAccessible(true);
        seed.invoke(null);
        save("healthy", "healthy scenario");
        checkGeneration("healthy", "healthy scenario");
        require(
                Files.readString(local.resolve(INDEX)).equals("custom;healthy;"),
                "first transaction no longer pending");
    }

    private static void otherSaveReopen(Path root) throws Exception {
        setup(root, false);
        CFG.game.initGameScenarios();
        checkGeneration("healthy", "healthy scenario");
        require(
                !CFG.game.getGameScenarios().lScenarios_TagsList.contains(TAG),
                "damaged first save was listed");
        require(!Files.exists(local.resolve(TAG)), "damaged first save was left exposed");
        require(!Files.exists(pending(TAG)), "damaged first save was left pending");
        require(
                Files.readString(local.resolve(INDEX)).equals("healthy;"),
                "rollback overwrote the other scenario index row");
        System.out.println(
                "PASS corrupt pending first save is isolated and rollback preserves a healthy save"
                        + " on the same map");
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        switch (args[0]) {
            case "baseline", "candidate" -> testIo(root, args[0].equals("candidate"));
            case "interrupt" ->
                    interrupt(root, Fault.valueOf(args[2]), Boolean.parseBoolean(args[3]));
            case "restart" ->
                    restart(
                            root,
                            args[2],
                            Boolean.parseBoolean(args[3]),
                            Boolean.parseBoolean(args[4]));
            case "record" -> restartMissingRecord(root, Boolean.parseBoolean(args[2]));
            case "save-other" -> otherSaveBeforeRecovery(root);
            case "reopen-other" -> otherSaveReopen(root);
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
