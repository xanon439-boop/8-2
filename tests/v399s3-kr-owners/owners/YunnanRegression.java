package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipFile;

class YunnanRegression {
    static final int SIZE = 6596, CUT = 4397, YUN = 74, TEST_OLD = 4373, TEST_TAIL = 5468;
    static final String TARGET_MAP = "Earth/", OTHER_MAP = "other6596/";
    static final String TARGET = "kaissreich", OTHER = "different";
    static final Field OWNER = field(Save_Provinces_GameData.class, "iTrueOwnerOfProvince");
    static final List<String> sources = new ArrayList<>();
    static int checks;
    static List<Integer> donor;
    static List<String> donorTags;
    static final String MATCH_SHAPE = "afe27708bf02fd6", OTHER_SHAPE = "334f2fdc239896c8";

    static final class FixtureHandle extends FileHandle {
        final String logicalPath;
        final File realFile;

        FixtureHandle(String logicalPath, File realFile, Files.FileType type) {
            super(logicalPath, type);
            this.logicalPath = logicalPath;
            this.realFile = realFile;
        }

        @Override
        public String path() {
            return logicalPath;
        }

        @Override
        public File file() {
            return realFile;
        }

        @Override
        public boolean exists() {
            return realFile.exists();
        }

        @Override
        public InputStream read() {
            return new FileHandle(realFile).read();
        }
    }

    static boolean candidate;
    static boolean fileAuthority;

    record Source(Path dir, String kind) {}

    static Field field(Class<?> type, String name) {
        try {
            var f = type.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException err) {
            throw new AssertionError(err);
        }
    }

    static void set(Object obj, String f, Object v) throws Exception {
        field(obj.getClass(), f).set(obj, v);
    }

    static <T> T allocate(Class<T> type) throws Exception {
        var f = field(sun.misc.Unsafe.class, "theUnsafe");
        return type.cast(((sun.misc.Unsafe) f.get(null)).allocateInstance(type));
    }

    static String relative(String map, String tag) {
        return "map/" + map + "scenarios/" + tag + "/" + tag;
    }

    static void install(Path zip, Source dest, String map, String tag) throws Exception {
        String relative = relative(map, tag);
        java.nio.file.Files.createDirectories(dest.dir.resolve(relative).getParent());
        try (var archive = new ZipFile(zip.toFile())) {
            for (String suffix : new String[] {"", "_PD", "_Zetvl", "_C", "_W", "_INFO.json"}) {
                try (var input =
                        archive.getInputStream(archive.getEntry(TARGET + "/" + TARGET + suffix))) {
                    java.nio.file.Files.write(
                            dest.dir.resolve(relative + suffix), input.readAllBytes());
                }
            }
        }
    }

    static Object read(Source source, String map, String tag, String suffix) throws Exception {
        return CFG.deserialize(
                java.nio.file.Files.readAllBytes(source.dir.resolve(relative(map, tag) + suffix)));
    }

    static List<Integer> owners(Source source, String map, String tag) throws Exception {
        return ((Scenario_GameData_Province2) read(source, map, tag, "_PD")).getProvinceOwners();
    }

    static void editOwners(Source source, String map, String tag) throws Exception {
        var obj = (Scenario_GameData_Province2) read(source, map, tag, "_PD");
        var values = new ArrayList<>(obj.getProvinceOwners());
        if (source.kind.equals("old") || source.kind.equals("reordered")) {
            values.subList(CUT, values.size()).clear();
            values.set(1822, 0);
            if (source.kind.equals("reordered")) {
                var main = (Scenario_GameData) read(source, map, tag, "");
                @SuppressWarnings("unchecked")
                var tags = (List<String>) field(Scenario_GameData.class, "lCivsTags").get(main);
                Collections.swap(tags, 73, 126);
                for (int i = 0; i < values.size(); i++) {
                    if (values.get(i) == 74) values.set(i, 127);
                    else if (values.get(i) == 127) values.set(i, 74);
                }
                try (var os =
                        new ObjectOutputStream(
                                java.nio.file.Files.newOutputStream(
                                        source.dir.resolve(relative(map, tag))))) {
                    os.writeObject(main);
                }
            }
        } else if (source.kind.equals("partial")) {
            values.set(1822, 0);
            values.set(5097, 0);
            for (int i = CUT; i < SIZE; i++) if (i != TEST_TAIL) values.set(i, 0);
            // A player's altered border in an appended province.
            values.set(TEST_TAIL, 127);
            // A player's altered border in a pre-existing province.
            values.set(TEST_OLD, 1);
            // A player's deliberate earlier neutral tile.
            values.set(4379, 0);
        } else if (source.kind.equals("redirect")) {
            values.set(TEST_TAIL, 1);
        }
        set(obj, "lProvinceOwners", values);
        try (var os =
                new ObjectOutputStream(
                        java.nio.file.Files.newOutputStream(
                                source.dir.resolve(relative(map, tag) + "_PD")))) {
            os.writeObject(obj);
        }
    }

    static Game_Scenarios setup(String map, String tag, boolean internal) throws Exception {
        CFG.map.activePath = map;
        CFG.game = new Game();
        for (int i = 0; i < SIZE; i++) {
            var p = allocate(Province.class);
            var data = allocate(Save_Provinces_GameData.class);
            set(data, "lArmies", new ArrayList<>(List.of(allocate(Province_Army.class))));
            set(p, "saveProvinceData", data);
            set(p, "iProvinceID", i);
            set(p, "lProvinceBordersLandByLand", new ArrayList<>());
            CFG.game.provinces.add(p);
        }
        var scenario = new Game_Scenarios();
        set(scenario, "isInternal", new ArrayList<>(List.of(internal)));
        set(scenario, "lScenarios_TagsList", new ArrayList<>(List.of(tag)));
        set(scenario, "lScenarios_Age", new ArrayList<>(List.of(8)));
        CFG.game.scenario = scenario;
        return scenario;
    }

    static List<Integer> expected(Source source, String map, String tag, boolean migrate)
            throws Exception {
        var o = new ArrayList<>(owners(source, map, tag));
        while (o.size() < SIZE) o.add(0);
        if (migrate) {
            var main = (Scenario_GameData) read(source, map, tag, "");
            var matching = new HashMap<String, Integer>();
            for (int i = 0; i < main.getCivSize(); i++) matching.put(main.getCivTag(i), i + 1);
            if (o.get(1822) == 0) o.set(1822, matching.get(donorTags.get(donor.get(1822) - 1)));
            for (int p = CUT; p < SIZE; p++)
                if (o.get(p) == 0) o.set(p, matching.get(donorTags.get(donor.get(p) - 1)));
        }
        return o;
    }

    static void check(String label, List<Integer> expected, boolean checkCivList) throws Exception {
        int yunnan = 0, extra = 0;
        int yunSlot = YUN;
        for (int i = 1; i < CFG.game.getCivsSize(); i++)
            if (CFG.game.getCiv(i).tag.equals("YUN_家")) yunSlot = i;
        for (int i = 0; i < SIZE; i++) {
            var p = CFG.game.getProvince(i);
            int got = p.getCivID(),
                    truth = OWNER.getInt(p.saveProvinceData),
                    need = expected.get(i);
            if (got != need || truth != need)
                throw new AssertionError(
                        label
                                + " province="
                                + i
                                + " current/true="
                                + got
                                + "/"
                                + truth
                                + " want "
                                + need);
            if (got == yunSlot) yunnan++;
            if (i >= CUT && got > 0) extra++;
        }
        if (checkCivList && CFG.game.getCiv(yunSlot).getNumOfProvinces() != yunnan)
            throw new AssertionError(label + " Yunnan list mismatches painted provinces");
        checks++;
        System.out.printf(
                "%s Yunnan=%d tail=%d 1822=%d 4373=%d 5468=%d 5097=%d 5101=%d fileIO=%s%n",
                label,
                yunnan,
                extra,
                expected.get(1822),
                expected.get(TEST_OLD),
                expected.get(TEST_TAIL),
                expected.get(5097),
                expected.get(5101),
                sources);
    }

    static void mount(Source local, Source internal) {
        Gdx.files =
                (Files)
                        Proxy.newProxyInstance(
                                Files.class.getClassLoader(),
                                new Class<?>[] {Files.class},
                                (proxy, method, params) -> {
                                    String kind = method.getName(), path = (String) params[0];
                                    if (path.startsWith("map/")) sources.add(kind + ":" + path);
                                    return new FixtureHandle(
                                            path,
                                            (kind.equals("internal") ? internal : local)
                                                    .dir
                                                    .resolve(path)
                                                    .toFile(),
                                            kind.equals("internal")
                                                    ? Files.FileType.Internal
                                                    : Files.FileType.Local);
                                });
    }

    static void mirrorCivLists() {
        for (int p = 0; p < SIZE; p++) {
            int i = CFG.game.getProvince(p).getCivID();
            if (i > 0) CFG.game.getCiv(i).addProvince_Just(p);
        }
    }

    static void markCapitalsForDisable() throws Exception {
        for (int i = 1; i < CFG.game.getCivsSize(); i++) {
            var c = CFG.game.getCiv(i);
            if (c.cap < 0) c.cap = 0;
            else set(CFG.game.getProvince(c.cap).saveProvinceData, "isCapital", true);
        }
    }

    static void run(
            Source local,
            Source internal,
            String map,
            String tag,
            boolean useInternal,
            boolean editor)
            throws Exception {
        mount(local, internal);
        var scenario = setup(map, tag, useInternal);
        if (fileAuthority) {
            checkSelectedFiles(scenario, useInternal ? internal : local, map, tag, useInternal, editor);
            return;
        }
        boolean migrate =
                candidate
                        && map.equals(TARGET_MAP)
                        && tag.equals(TARGET)
                        && MATCH_SHAPE.equals(CFG.map.shape)
                        && !selectedKindFuture(local, internal, useInternal);
        Source selected = useInternal ? internal : local;
        String label =
                map
                        + tag
                        + " shape="
                        + CFG.map.shape
                        + " local="
                        + local.kind
                        + " internal="
                        + internal.kind
                        + " selected="
                        + (useInternal ? "internal" : "local")
                        + " editor="
                        + editor;
        sources.clear();
        var cacheCiv = field(Pick368.class, "cacheCiv");
        if (candidate) cacheCiv.setInt(null, 74);
        CFG.game.civilizations = scenario.loadCivilizations(editor);
        boolean cacheInvalidated = candidate && cacheCiv.getInt(null) == -1;
        boolean targetFile = map.equals(TARGET_MAP) && tag.equals(TARGET);
        if (candidate && cacheInvalidated != targetFile)
            throw new AssertionError("unexpected load cache state: " + label);
        checkSources(label + " load", map, tag, useInternal);
        // Mirror Game.loadScenario's positive-owner province-list publication.
        mirrorCivLists();
        check(label + " load", expected(selected, map, tag, migrate), true);
        markCapitalsForDisable();
        scenario.disableFillTheMap();
        sources.clear();
        if (candidate) cacheCiv.setInt(null, 74);
        scenario.enableFillTheMap();
        if (candidate && (cacheCiv.getInt(null) == -1) != targetFile)
            throw new AssertionError("unexpected refill cache state: " + label);
        boolean refillInternal = !candidate || useInternal || !targetFile;
        checkSources(label + " refill", map, tag, refillInternal);
        List<Integer> want = expected(refillInternal ? internal : local, map, tag, migrate);
        check(label + " refill", want, true);
    }

    static void checkSelectedFiles(Game_Scenarios scenario, Source selected, String map, String tag,
                                   boolean internal, boolean editor) throws Exception {
        String label = "file-authority " + map + tag + " " + selected.kind + " editor=" + editor;
        var expected = owners(selected, map, tag);
        boolean valid = expected.size() == SIZE && MATCH_SHAPE.equals(CFG.map.shape) && map.equals(TARGET_MAP);
        sources.clear();
        var cache = field(Pick368.class, "cacheCiv");
        cache.setInt(null, 74);
        if (!valid) {
            // A wrong layout or a short file has to fail before writing any province.
            CFG.game.getProvince(5097).setCivID_LoadScenario(1);
            var actual = scenario.loadCivilizations(editor);
            if (!actual.isEmpty()) throw new AssertionError(label + " left a selectable roster");
            checkSources(label + " rejected load", map, tag, internal);
            if (CFG.game.getProvince(5097).getCivID() != 1) throw new AssertionError(label + " changed current world");
            sources.clear();
            scenario.enableFillTheMap();
            checkSources(label + " rejected refill", map, tag, internal);
            if (CFG.game.getProvince(5097).getCivID() != 1) throw new AssertionError(label + " changed current world on refill");
            checks += 2;
            return;
        }
        CFG.game.civilizations = scenario.loadCivilizations(editor);
        if (cache.getInt(null) != -1) throw new AssertionError(label + " left stale picker data");
        checkSources(label + " load", map, tag, internal);
        mirrorCivLists();
        check(label + " load", expected, true);
        markCapitalsForDisable();
        scenario.disableFillTheMap();
        sources.clear();
        cache.setInt(null, 74);
        scenario.enableFillTheMap();
        if (cache.getInt(null) != -1) throw new AssertionError(label + " left stale picker data on refill");
        checkSources(label + " refill", map, tag, internal);
        check(label + " refill", expected, true);
    }

    static void checkSources(String label, String map, String tag, boolean internal) {
        String root = (internal ? "internal" : "local") + ":" + relative(map, tag);
        if (!sources.equals(List.of(root, root + "_PD")))
            throw new AssertionError(label + " read paths " + sources);
    }

    static boolean selectedKindFuture(Source local, Source internal, boolean useInternal) {
        return (useInternal ? internal : local).kind.equals("future");
    }

    static Source saveWithIntent(Path zip, Path root) throws Exception {
        Source future = new Source(root.resolve("future"), "future");
        install(zip, future, TARGET_MAP, TARGET);
        var scenario = setup(TARGET_MAP, TARGET, false);
        mount(future, future);
        CFG.game.civilizations = scenario.loadCivilizations(false);
        for (int id : new int[] {1822, 5097, TEST_TAIL})
            CFG.game.getProvince(id).setCivID_LoadScenario(0);
        var pd = new Scenario_GameData_Province2();
        pd.buildProvinceOwners();
        if (candidate && !fileAuthority) {
            Class<?> repair =
                    Class.forName("age.of.civilizations2.jakowski.lukasz.KrScenarioOwners");
            Method mark =
                    repair.getDeclaredMethod(
                            "markEdited", FileHandle.class, Scenario_GameData_Province2.class);
            mark.setAccessible(true);
            mark.invoke(null, Gdx.files.local(relative(TARGET_MAP, TARGET) + "_PD"), pd);
            if (!field(Scenario_GameData_Province2.class, "krOwnersEdited").getBoolean(pd))
                throw new AssertionError("editor save marker was not set");
        }
        try (var os =
                new ObjectOutputStream(
                        java.nio.file.Files.newOutputStream(
                                future.dir.resolve(relative(TARGET_MAP, TARGET) + "_PD")))) {
            os.writeObject(pd);
        }
        return future;
    }

    public static void main(String[] args) throws Exception {
        Path zip = Path.of(args[0]), root = Path.of(args[1]);
        candidate = args[2].equals("candidate");
        try {
            Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioMapFiles");
            fileAuthority = true;
        } catch (ClassNotFoundException historical) {
            fileAuthority = false;
        }
        var fixed = new Source(root.resolve("fixed"), "fixed");
        var old = new Source(root.resolve("old"), "old");
        var partial = new Source(root.resolve("partial"), "partial");
        var redirect = new Source(root.resolve("redirect"), "redirect");
        var reordered = new Source(root.resolve("reordered"), "reordered");
        for (String map : List.of(TARGET_MAP, OTHER_MAP))
            for (String tag : List.of(TARGET, OTHER))
                for (Source s : List.of(old, fixed, partial, redirect, reordered)) {
                    install(zip, s, map, tag);
                    editOwners(s, map, tag);
                }
        donor = owners(fixed, TARGET_MAP, TARGET);
        donorTags = new ArrayList<>();
        var donorMain = (Scenario_GameData) read(fixed, TARGET_MAP, TARGET, "");
        for (int i = 0; i < donorMain.getCivSize(); i++) donorTags.add(donorMain.getCivTag(i));
        var future = saveWithIntent(zip, root);
        for (boolean editor : new boolean[] {false, true}) {
            CFG.map.shape = MATCH_SHAPE;
            run(old, fixed, TARGET_MAP, TARGET, false, editor);
            run(fixed, old, TARGET_MAP, TARGET, false, editor);
            run(old, old, TARGET_MAP, TARGET, false, editor);
            run(old, old, TARGET_MAP, TARGET, true, editor);
            run(reordered, reordered, TARGET_MAP, TARGET, false, editor);
            run(partial, redirect, TARGET_MAP, TARGET, false, editor);
            run(redirect, partial, TARGET_MAP, TARGET, true, editor);
            run(old, old, TARGET_MAP, OTHER, false, editor);
            run(old, old, OTHER_MAP, TARGET, false, editor);
            run(future, future, TARGET_MAP, TARGET, false, editor);
            CFG.map.shape = OTHER_SHAPE;
            run(old, old, TARGET_MAP, TARGET, false, editor);
        }
        if (checks != 44)
            throw new AssertionError("expected 44 ownership comparisons, got " + checks);
        System.out.printf(
                "PASS %s: %d comparisons covering all %d provinces each%n", args[2], checks, SIZE);
    }
}
