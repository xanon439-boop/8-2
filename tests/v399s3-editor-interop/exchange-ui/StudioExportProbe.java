package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;

public final class StudioExportProbe {
    private static final String DIRECTORY = "map/Earth/scenarios/";
    private static final String TAG = "kaissreich";
    private static final String ROOT = "assets/" + DIRECTORY + TAG + "/";
    private static final String UNKNOWN = "events/mod-extra/nested/notes.txt";
    private static final String ICON = "art/local-icon.png";
    private static final String LEADER = "studio-assets/game/leaders/example.json";
    private static final String[] NATIVE = {
        "", "_A", "_C", "_D", "_HRE", "_INFO.json", "_PD", "_W", "_Zetvl"
    };
    private static byte[] lastExport;
    private static int exports;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void put(Path root, String relative, String data) throws Exception {
        Path file = root.resolve(relative);
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Files.writeString(file, data, StandardCharsets.UTF_8);
    }

    private static void seed(Path path, String label) throws Exception {
        for (String suffix : NATIVE) put(path, TAG + suffix, label + suffix);
        put(path, "events/" + TAG + "_E", label + ":original event");
        put(path, TAG + "_FOCUSES.json",
            "{\"trees\":{\"any\":[{\"icon\":\"focuses/scenario/art/local-icon.png#3\"}]}}");
        put(path, TAG + "_COMMANDERS.json", label + ":open commanders");
        put(path, "preview.png", label + ":preview image");
        put(path, UNKNOWN, label + ":unknown content");
        put(path, ICON, label + ":custom icon");
        put(path, LEADER, label + ":leader document");
        java.nio.file.Files.createDirectories(path.resolve("empty-directory"));
    }

    private static Menu_OutputFile_Scenarios setup(Path root) throws Exception {
        Path local = root.resolve("local");
        Path internal = root.resolve("internal");
        Path external = root.resolve("external");
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> {
                    String type = method.getName();
                    String path = (String) args[0];
                    if (type.equals("internal")) return new RootHandle(internal, path, Files.FileType.Internal);
                    if (type.equals("local")) return new RootHandle(local, path, Files.FileType.Local);
                    if (type.equals("external")) return new RootHandle(external, path, Files.FileType.External);
                    throw new AssertionError(method);
                });
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, (proxy, method, args) -> {
                    if (method.getName().equals("error")) System.out.println(Arrays.toString(args));
                    return null;
                });
        AoCGame.mLinkHandler = (LinkHandler) Proxy.newProxyInstance(LinkHandler.class.getClassLoader(),
                new Class<?>[]{LinkHandler.class}, (proxy, method, args) -> {
                    if (method.getName().equals("saveFileToDirectory")) {
                        lastExport = ((FileHandle) args[0]).readBytes();
                        ++exports;
                    }
                    return null;
                });
        seed(internal.resolve(DIRECTORY + TAG), "Internal");
        seed(local.resolve(DIRECTORY + TAG), "Local");

        CFG.game.rows.lScenarios_TagsList = new ArrayList<>(List.of(TAG, "campaign"));
        CFG.game.rows.isInternal = new ArrayList<>(List.of(true, false));
        CFG.game.setScenarioID(1);
        Menu_OutputFile_Scenarios.iPreviewScenarioID = 0;
        var unsafeMember = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeMember.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeMember.get(null);
        var menu = (Menu_OutputFile_Scenarios) unsafe.allocateInstance(Menu_OutputFile_Scenarios.class);
        var visible = SliderMenu.class.getDeclaredField("visible");
        visible.setAccessible(true);
        visible.setBoolean(menu, true);
        return menu;
    }

    private static Map<String, String> read(byte[] bytes) throws Exception {
        Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                check(!entries.containsKey(entry.getName()), "duplicate ZIP entry " + entry.getName());
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return entries;
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        java.nio.file.Files.createDirectories(root);
        var menu = setup(root);
        if ("baseline".equals(args[1])) {
            Menu_OutputFile_Scenarios.clickLoadScenario();
            check(exports == 1, "c85 original export did not invoke the output picker");
            Map<String, String> old = read(lastExport);
            check(old.keySet().stream().anyMatch(path -> path.endsWith(TAG + "_PD")), "old ZIP lacked ownership");
            check(old.keySet().stream().noneMatch(path -> path.endsWith(UNKNOWN) || path.endsWith("_FOCUSES.json")
                    || path.endsWith("preview.png")), "old ZIP unexpectedly included optional paths");
            check(CFG.game.getScenarioID() == 0, "c85 original route changed the live row as expected");
            System.out.println("REPRO c85 original output picker received only " + old.keySet());
            return;
        }

        ScenarioStudioUi.Selection selected = new ScenarioStudioUi.Selection(menu);
        ScenarioStudioUi.export(selected);
        Map<String, String> full = read(lastExport);
        check(full.get(ROOT + UNKNOWN).equals("Internal:unknown content"), "unknown subtrees were lost");
        check(full.containsKey(ROOT + "empty-directory/"), "empty directories were lost");
        check(full.get(ROOT + "preview.png").equals("Internal:preview image"), "preview lost");
        check(full.get(ROOT + "focuses.json").equals(full.get(ROOT + TAG + "_FOCUSES.json")),
                "studio 1.11 focus alias did not match canonical file");
        check(full.get(ROOT + ICON).equals(full.get("assets/frontline/focuses/scenario/art/local-icon.png")),
                "studio 1.11 scenario icon alias did not match canonical file");
        check(full.get(ROOT + LEADER).equals(full.get("assets/game/leaders/example.json")),
                "studio media alias did not match selected file");
        check(CFG.game.getScenarioID() == 1, "studio export changed the active campaign row");

        CFG.game.rows.isInternal.set(0, false);
        check(!selected.current(), "old source selection remained valid");
        ScenarioStudioUi.export(selected);
        check(exports == 1, "changed selection should be rejected");
        var local = new ScenarioStudioUi.Selection(menu);
        ScenarioStudioUi.export(local);
        check(read(lastExport).get(ROOT + UNKNOWN).equals("Local:unknown content"), "did not use Local data");

        put(root.resolve("local").resolve(DIRECTORY + TAG), "focuses.json", "conflicting local alias");
        ScenarioStudioUi.export(local);
        check(exports == 2, "focus alias conflict published the archive");
        check(!ScenarioStudioAndroid.handleResult(null, 1001, 0, null), "old export code intercepted");
        check(!ScenarioStudioAndroid.handleResult(null, 1002, 0, null), "old folder code intercepted");
        check(ScenarioStudioAndroid.handleResult(null, 0x6000, 0, null), "studio result escaped into old handler");
        check(ScenarioStudioAndroid.handleResult(null, 0x6000, -1, null), "repeated studio result escaped");
        testAndroidResultRoutes(local);
        if (args.length == 4) testOfficial(root, Path.of(args[2]), Path.of(args[3]));
        System.out.println("PASS selected-source recursive export, focus/media aliases, conflict rejection and result routing");
    }

    private static void testAndroidResultRoutes(ScenarioStudioUi.Selection selection) throws Exception {
        AndroidLinkHandler link = new AndroidLinkHandler(null);
        final var exporterField = AndroidLinkHandler.class.getDeclaredField("studioExport");
        exporterField.setAccessible(true);
        var exporter = (ScenarioStudioLegacyExport) exporterField.get(link);
        var reserve = ScenarioStudioLegacyExport.class.getDeclaredMethod(
            "reserve", FileHandle.class, Runnable.class, Runnable.class);
        reserve.setAccessible(true);
        var slot = ScenarioStudioLegacyExport.class.getDeclaredField("pending");
        slot.setAccessible(true);
        var source = new FileHandle("selected.zip");
        Object operation = reserve.invoke(exporter, source, null, null);
        for (int code : new int[] {1002, 1003, 0x6000}) {
            check(link.handleActivityResult(code, 0, null), "known code not consumed " + code);
            check(slot.get(exporter) == operation, "other handler cleared pending export " + code);
        }
        check(!link.handleActivityResult(23, 0, null), "unrelated result was consumed");
        check(slot.get(exporter) == operation, "unknown code cleared pending");
        check(link.handleActivityResult(1001, 0, null), "ordinary cancel not consumed");
        check(slot.get(exporter) == null, "ordinary cancel left pending");
        check(link.handleActivityResult(1001, -1, null), "duplicate old result escaped");

        var begin = ScenarioStudioAndroid.class.getDeclaredMethod(
                "begin", android.app.Activity.class, ScenarioStudioUi.Selection.class);
        begin.setAccessible(true);
        var first = begin.invoke(null, null, selection);
        var number = first.getClass().getDeclaredField("code");
        number.setAccessible(true);
        int former = number.getInt(first);
        check(link.handleActivityResult(former, 0, null), "studio cancellation escaped");
        var second = begin.invoke(null, null, selection);
        int current = number.getInt(second);
        check(current != former, "studio request code reused");
        check(link.handleActivityResult(former, -1, null), "old studio result escaped");
        check(link.handleActivityResult(current, 0, null), "second studio cancellation escaped");
    }

    private static void testOfficial(Path root, Path donor, Path gameAssets) throws Exception {
        Path target = root.resolve("official").resolve(DIRECTORY + TAG);
        try (var source = java.nio.file.Files.walk(donor)) {
            for (Path entry : (Iterable<Path>) source::iterator) {
                Path destination = target.resolve(donor.relativize(entry));
                if (java.nio.file.Files.isDirectory(entry)) java.nio.file.Files.createDirectories(destination);
                else java.nio.file.Files.copy(entry, destination);
            }
        }
        Path originalAtlas = gameAssets.resolve("frontline/focus392");
        Path mountedAtlas = root.resolve("internal/frontline/focus392");
        java.nio.file.Files.createDirectories(mountedAtlas);
        try (var atlases = java.nio.file.Files.newDirectoryStream(originalAtlas, "atlas*.png")) {
            for (Path atlas : atlases) java.nio.file.Files.copy(atlas, mountedAtlas.resolve(atlas.getFileName()));
        }
        Path path = root.resolve("official.zip");
        var scoped = new RootHandle(root.resolve("official"), DIRECTORY + TAG, Files.FileType.Internal);
        int absent = ScenarioStudioExport.write(scoped, DIRECTORY, TAG, java.nio.file.Files.newOutputStream(path));
        check(absent == 0, "official focus file has absent artwork: " + absent);
        int count = 0;
        try (var entries = new java.util.zip.ZipFile(path.toFile())) {
            var atlasFiles = entries.stream().filter(item -> item.getName().startsWith("assets/frontline/focus392/"))
                .toList();
            for (var item : atlasFiles) {
                String name = item.getName().substring("assets/frontline/focus392/".length());
                byte[] original = java.nio.file.Files.readAllBytes(originalAtlas.resolve(name));
                try (InputStream canonical = entries.getInputStream(item);
                     InputStream alias = entries.getInputStream(entries.getEntry("assets/frontline/focuses/" + name))) {
                    check(Arrays.equals(original, canonical.readAllBytes()), "official atlas was changed " + name);
                    check(Arrays.equals(original, alias.readAllBytes()), "secondary atlas path was changed " + name);
                }
                ++count;
            }
        }
        var config = new com.badlogic.gdx.utils.JsonReader().parse(scoped.child(TAG + "_FOCUSES.json"));
        var legacy = config.get("legacyFocuses");
        int nodes = legacy == null ? 0 : legacy.size;
        for (var group = config.get("trees").child; group != null; group = group.next) nodes += group.size;
        check(nodes == 1865 && count == 30, "unexpected official focus/atlas count " + nodes + "/" + count);
        System.out.println("PASS canonical " + nodes + " official focuses, " + count
            + " atlas images verified byte-for-byte at both SDK paths, none missing");
    }

    private static final class RootHandle extends FileHandle {
        final Path root;
        final String relative;

        RootHandle(Path root, String relative, Files.FileType type) {
            super(relative, type);
            this.root = root;
            this.relative = relative;
        }

        @Override public File file() { return root.resolve(relative).toFile(); }

        @Override public FileHandle child(String name) {
            return new RootHandle(root, Path.of(relative).resolve(name).toString(), type());
        }

        @Override public FileHandle parent() {
            Path parent = Path.of(relative).getParent();
            return new RootHandle(root, parent == null ? "" : parent.toString(), type());
        }

        @Override public boolean exists() { return file().exists(); }
        @Override public boolean isDirectory() { return file().isDirectory(); }
        @Override public InputStream read() { return new FileHandle(file()).read(); }

        @Override public FileHandle[] list() {
            String[] names = file().list();
            return names == null ? new FileHandle[0] : Arrays.stream(names).map(this::child).toArray(FileHandle[]::new);
        }
    }
}

class CFG {
    static final Game game = new Game();
    static final AoCMap map = new AoCMap();
    static final MenuManager menuManager = new MenuManager();
    static final ViewsManager viewsManager = new ViewsManager();
    static boolean isAndroid() { return true; }
    static boolean readLocalFiles() { return true; }
    static void exceptionStack(Throwable error) { throw new AssertionError(error); }
}

class AoCMap {
    String getFile_ActiveMap_Path() { return "Earth/"; }
}

class Game {
    final Game_Scenarios rows = new Game_Scenarios();
    int scenario;
    Game_Scenarios getGameScenarios() { return rows; }
    int getScenarioID() { return scenario; }
    void setScenarioID(int value) { scenario = value; }
    void setActiveProvinceID(int ignored) {}
}

class MenuManager {
    int getViewID() { return 4; }
}

class ViewsManager {
    void disableAllViews() {}
}

class AoCGame {
    static LinkHandler mLinkHandler;
}
