package age.of.civilizations2.jakowski.lukasz;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class EditorRoundTrip {
    private static final String TAG = "builtin";
    private static final String MAP = "map/mapA/scenarios/";
    private static final String BUFF = TAG + "_PB";
    private static final String NESTED = "focus/icons/night.png";

    private static void require(boolean success, String reason) {
        if (!success) throw new AssertionError(reason);
    }

    private static final class Fixture {
        final Path packaged;
        final Path local;
        final Path index;

        Fixture(Path root) throws Exception {
            callFixture("setup", new Class<?>[] {Path.class, boolean.class}, root, true);
            packaged = root.resolve("internal/" + MAP + TAG);
            local = root.resolve("local/" + MAP + TAG);
            index = local.getParent().resolve("Age_of_Civilizations");
            write(packaged.resolve(TAG + "_FOCUSES.json"), "{\"nodes\":[\"author-default\"]}");
            write(packaged.resolve(NESTED), "author icon");
            write(packaged.resolve("preview.png"), "author preview");
            write(packaged.resolve("events/future/event_extra.data"), "author event extension");
        }
    }

    private static Object callFixture(String name, Class<?>[] types, Object... args) throws Exception {
        Method method = ScenarioSaveRegression.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(null, args);
    }

    private static void selectInternal(boolean baseline) throws Exception {
        require(CFG.game.getGameScenarios().getScenarioIsInternal(CFG.game.getScenarioID()),
                "fixture must start from the registered internal row");
        if (!baseline) {
            Method capture = ScenarioGeneration399s.class.getDeclaredMethod("rememberEditorSource", Game.class);
            capture.setAccessible(true);
            capture.invoke(null, CFG.game);
        }
    }

    private static boolean save(String tag, String name) throws Exception {
        callFixture("prepare", new Class<?>[] {String.class, String.class}, tag, name);
        return CFG.game.saveScenarioResult399s();
    }

    private static void write(Path file, String contents) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, contents);
    }

    private static Map<String, String> snapshot(Path directory) throws IOException {
        Map<String, String> files = new TreeMap<>();
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                files.put(directory.relativize(path).toString(),
                        java.util.HexFormat.of().formatHex(Files.readAllBytes(path)));
            }
        }
        return files;
    }

    private static void first(Path root, boolean baseline, boolean partial) throws Exception {
        Fixture f = new Fixture(root);
        Path focus = f.local.resolve(TAG + "_FOCUSES.json");
        Path icon = f.local.resolve(NESTED);
        if (partial) write(focus, "local focus");
        Map<String, String> original = snapshot(f.packaged);
        selectInternal(baseline);
        require(save(TAG, "first edit"), "native editor save failed " + CFG.diagnostics);
        require(Files.exists(icon) != baseline, "baseline must lose or candidate must preserve the nested asset");
        if (!baseline) {
            require(Files.readString(icon).equals("author icon"), "first save lost nested file bytes");
            require(Files.readString(f.local.resolve("events/future/event_extra.data")).equals("author event extension"),
                    "arbitrary nested scenario part was not seeded");
            require(Files.readString(f.local.resolve("preview.png")).equals("author preview"), "preview lost");
            require(Files.readString(focus).equals(partial ? "local focus" : "{\"nodes\":[\"author-default\"]}"),
                    "preexisting local fragment precedence");
        }
        require(original.equals(snapshot(f.packaged)), "internal tree changed");
        require(Files.readString(f.index).equals(TAG + ";"), "local index should register exactly one tag");
        var selected = CFG.game.getGameScenarios();
        List<?> tags = selected.lScenarios_TagsList;
        require(tags.equals(List.of(TAG)) && !selected.getScenarioIsInternal(0), "native index did not select one Local row");
        require(CFG.game.getScenarioID() == 0, "native refresh changed selected row after saving");
        if (baseline) return;

        Files.delete(icon);
        write(focus, "workbench replacement");
        write(f.local.resolve("focus/workbench-added"), "workbench new file");
        require(save(TAG, "second edit"), "second native save failed " + CFG.diagnostics);
        require(!Files.exists(icon), "explicit removal of an internal icon was resurrected");
        require(Files.readString(focus).equals("workbench replacement"), "second save replaced workbench asset");
        require(Files.readString(f.local.resolve("focus/workbench-added")).equals("workbench new file"),
                "second save lost a newly added workbench asset");
    }

    private static void conflicts(Path root) throws Exception {
        Fixture f = new Fixture(root);
        selectInternal(false);
        write(f.local.resolve("focus/icons"), "local file conflicts with internal directory");
        Map<String, String> before = snapshot(f.local);
        require(!save(TAG, "conflict"), "type conflict accepted");
        require(before.equals(snapshot(f.local)) && !Files.exists(f.index), "failed copy changed original");
        Files.delete(f.local.resolve("focus/icons"));
        Path outside = root.resolve("external-pointer");
        write(outside, "untouched");
        Path link = f.local.resolve("focus/img");
        Files.createSymbolicLink(link, outside);
        require(!save(TAG, "link"), "symbolic link accepted");
        require(Files.isSymbolicLink(link) && Files.readString(outside).equals("untouched") && !Files.exists(f.index),
                "copy escaped the scenario directory");
        Files.delete(link);
        require(save(TAG, "retry") && Files.isRegularFile(f.local.resolve(NESTED)), "corrected retry failed");
    }

    private static void sources(Path root) throws Exception {
        Fixture f = new Fixture(root);
        selectInternal(false);
        require(save("new-scenario", "fresh scenario"), "new native scenario failed");
        Path fresh = f.local.getParent().resolve("new-scenario");
        require(!Files.exists(fresh.resolve(NESTED)) && !Files.exists(fresh.resolve("preview.png")),
                "a new tag inherited donor assets from the prior selection");

        CFG.map.select("mapB");
        Path other = root.resolve("internal/map/mapB/scenarios/" + TAG);
        write(other.resolve(NESTED), "other map icon");
        require(save(TAG, "different map"), "different map save failed " + CFG.diagnostics);
        require(!Files.exists(root.resolve("local/map/mapB/scenarios/" + TAG).resolve(NESTED)),
                "an abandoned editor selection seeded a different map");
    }

    private static void desktop(Path root) throws Exception {
        Fixture f = new Fixture(root);
        CFG.desktop = true;
        selectInternal(false);
        require(save(TAG, "desktop internal save"), "desktop native save failed " + CFG.diagnostics);
        require(Files.readString(f.local.resolve(NESTED)).equals("author icon"), "desktop inner directory was lost");
        CFG.desktop = false;
    }

    private static byte[] buffs(int count) throws IOException {
        ProvinceBuffs_GameData data = new ProvinceBuffs_GameData();
        for (int id = 0; id < count; id++) data.lBuffs.add(new ProvinceBuff_GameData());
        return CFG.serialize(data);
    }

    private static int buffCount(Path file) throws Exception {
        return ((ProvinceBuffs_GameData) CFG.deserialize(Files.readAllBytes(file))).lBuffs.size();
    }

    private static void buffs(Path root) throws Exception {
        Fixture f = new Fixture(root);
        selectInternal(false);
        Files.write(f.packaged.resolve(BUFF), buffs(1));
        require(save(TAG, "first Buff save") && buffCount(f.local.resolve(BUFF)) == 1, "selected internal Buff was lost");

        Files.delete(f.local.resolve(BUFF));
        PBManager.bEditorActive = false;
        PBManager.sPinnedEditorTag = null;
        PBManager.loadScenarioBuffs();
        require(PBManager.gameData.lBuffs.isEmpty(), "selected Local missing Buff fell back to APK");
        require(save(TAG, "missing Local Buff") && buffCount(f.local.resolve(BUFF)) == 0, "saving missing local Buff reused APK");
        Files.write(f.local.resolve(BUFF), buffs(2));
        require(save(TAG, "external local Buff") && buffCount(f.local.resolve(BUFF)) == 2,
                "reloaded external local Buff lost to old cache");
    }

    private static void partialBuff(Path root) throws Exception {
        Fixture f = new Fixture(root);
        selectInternal(false);
        Files.write(f.packaged.resolve(BUFF), buffs(1));
        Files.createDirectories(f.local);
        Files.write(f.local.resolve(BUFF), buffs(2));
        PBManager.sPinnedEditorTag = null;
        PBManager.bEditorActive = false;
        PBManager.loadScenarioBuffs();
        require(PBManager.gameData.lBuffs.size() == 1, "unselected Local editor data replaced the Internal scenario");
        PBManager.sPinnedEditorTag = TAG;
        PBManager.bEditorActive = true;
        CFG.CREATE_SCENARIO_GAME_DATA_TAG = TAG;
        PBManager.loadScenarioBuffs();
        require(PBManager.gameData.lBuffs.size() == 2, "pinned province-Buff editor lost its local write");
        require(save(TAG, "save editor Buff") && buffCount(f.local.resolve(BUFF)) == 2,
                "standalone local Buff not merged on first native save");
        PBManager.sPinnedEditorTag = null;
        PBManager.bEditorActive = false;
    }

    private static void importFiles(Path root) throws Exception {
        Fixture f = new Fixture(root);
        Class<?> edits = Class.forName(ScenarioGeneration399s.class.getName() + "$ImportEdits");
        Method apply = ScenarioGeneration399s.class.getDeclaredMethod("importSelected",
                String.class, String.class, boolean.class, edits);
        apply.setAccessible(true);
        Object callback = Proxy.newProxyInstance(edits.getClassLoader(), new Class<?>[] {edits},
                (proxy, method, incoming) -> {
                    Path stage = ((java.io.File) incoming[0]).toPath();
                    write(stage.resolve(TAG + "_FOCUSES.json"), "selected exchange changes");
                    return null;
                });
        apply.invoke(null, MAP, TAG, true, callback);
        require(!Files.exists(f.local.resolve(BUFF)), "optional source Buff was synthesized in import");
        require(Files.readString(f.local.resolve(NESTED)).equals("author icon"), "import lost untouched nested file");
        require(Files.readString(f.local.resolve(TAG + "_FOCUSES.json")).equals("selected exchange changes"), "exchange not applied");
        Map<String, String> before = snapshot(f.local);
        Object failed = Proxy.newProxyInstance(edits.getClassLoader(), new Class<?>[] {edits},
                (proxy, method, incoming) -> {
                    write(((java.io.File) incoming[0]).toPath().resolve(NESTED), "failed");
                    throw new IOException("controlled import failure");
                });
        try {
            apply.invoke(null, MAP, TAG, false, failed);
            throw new AssertionError("failing import callback returned success");
        } catch (InvocationTargetException error) {
            require(error.getCause().getMessage().equals("controlled import failure"), "wrong import diagnostic");
        }
        require(before.equals(snapshot(f.local)), "failed import touched live files");
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args[0].equals("baseline");
        Path root = Path.of(args[1]);
        first(root.resolve("first"), baseline, false);
        first(root.resolve("partial"), baseline, true);
        if (baseline) {
            System.out.println("PASS c85 reproduces lost bundled nested assets on first and partial native save");
            return;
        }
        conflicts(root.resolve("conflict"));
        sources(root.resolve("sources"));
        desktop(root.resolve("desktop"));
        buffs(root.resolve("buff-source"));
        partialBuff(root.resolve("partial-buff"));
        importFiles(root.resolve("exchange"));
        System.out.println("PASS native editor first save, partial overlay, repeated edit/deletion, single row, desktop and source rollback");
        System.out.println("PASS selected province Buff, standalone persisted edit and merge transaction with absent optional files");
    }
}
