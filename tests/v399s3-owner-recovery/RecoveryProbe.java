package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.allocate;
import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.field;
import static age.of.civilizations2.jakowski.lukasz.ActualGameFailureProbe.set;

public final class RecoveryProbe {
    private static final String DIR = "map/Earth/scenarios/";
    private static final String TAG = "kaissreich";
    private static final String BASE = DIR + TAG + "/" + TAG;
    private static final String TARGET = "Earth:6596:shape-afe27708bf02fd6";
    private static final String LEGACY = "Earth:4397:shape-334f2fdc239896c8";
    private static final String HASH = "afe27708bf02fd6";
    private static final String SUPPLEMENT = DIR + "Age_of_Civilizations.owner-recovery";

    private static void check(boolean okay, String message) {
        if (!okay) throw new AssertionError(message);
    }

    private static byte[] read(Path path) throws IOException {
        return Files.readAllBytes(path);
    }

    private static void write(Path path, byte[] bytes) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, bytes);
    }

    private static Scenario_GameData main(Path file) throws Exception {
        return (Scenario_GameData) CFG.deserialize(read(file));
    }

    private static Scenario_GameData_Province2 owners(Path file) throws Exception {
        return (Scenario_GameData_Province2) CFG.deserialize(read(file));
    }

    private static final class World {
        final Path internal;
        final Path local;
        final Path localScenario;
        final Path localMain;
        final Path localOwners;
        final Game game;
        final Game_Scenarios selected;
        boolean supplemental = true;
        boolean manifest = true;
        boolean badDonor;
        byte[] original;
        List<Integer> prefix;

        World(Path internal, Path local, String layout, String hash, boolean complete) throws Exception {
            this.internal = internal;
            this.local = local;
            localScenario = local.resolve(DIR + TAG);
            localMain = local.resolve(BASE);
            localOwners = local.resolve(BASE + "_PD");
            var main = main(internal.resolve(BASE));
            main.depositsMapKey = layout;
            write(localMain, CFG.serialize(main));
            var owners = owners(internal.resolve(BASE + "_PD"));
            prefix = new ArrayList<>(owners.getProvinceOwners().subList(0, complete ? 6596 : 4397));
            prefix.set(0, 0);
            prefix.set(10, 1);
            set(owners, "lProvinceOwners", prefix);
            original = CFG.serialize(owners);
            write(localOwners, original);
            write(localScenario.resolve(TAG + "_W"), read(internal.resolve(BASE + "_W")));
            write(localScenario.resolve(TAG + "_INFO.json"), read(internal.resolve(BASE + "_INFO.json")));
            write(localScenario.resolve("events/custom.json"), new byte[] {32, 2, 91});
            write(local.resolve(DIR + "Age_of_Civilizations"), (TAG + ";").getBytes(java.nio.charset.StandardCharsets.UTF_8));

            game = allocate(Game.class);
            selected = allocate(Game_Scenarios.class);
            set(selected, "lScenarios_TagsList", new ArrayList<>(List.of(TAG)));
            set(selected, "isInternal", new ArrayList<>(List.of(false)));
            set(game, "gameScenarios", selected);
            set(game, "iProvincesSize", 6596);
            set(game, "isProvinceLoading", new AtomicBoolean(false));
            set(game, "isProvinceLoading2", new AtomicBoolean(false));
            game.setScenarioID(0);
            field(ResourceGeometryCache.class, "owner").set(null, new WeakReference<>(game));
            field(ResourceGeometryCache.class, "mapKey").set(null, "Earth:6596");
            field(ResourceGeometryCache.class, "hash").set(null, hash);
            CFG.game = game;
            CFG.toast.message = null;
        }

        void mount() {
            Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                    new Class<?>[]{Application.class}, (proxy, method, args) -> null);
            Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),
                    new Class<?>[]{com.badlogic.gdx.Files.class}, (proxy, method, args) -> {
                        String path = (String) args[0];
                        boolean bundled = method.getName().equals("internal");
                        if (!bundled && !method.getName().equals("local")) throw new AssertionError(method);
                        var type = bundled ? com.badlogic.gdx.Files.FileType.Internal : com.badlogic.gdx.Files.FileType.Local;
                        Path physical = (bundled ? internal : local).resolve(path);
                        return new FileHandle(path, type) {
                            @Override public java.io.File file() { return physical.toFile(); }
                            @Override public boolean exists() {
                                if (bundled && ((!supplemental && path.equals(SUPPLEMENT))
                                        || (!manifest && path.endsWith("_OWNER_RECOVERY.json")))) return false;
                                return Files.exists(physical);
                            }
                            @Override public java.io.InputStream read() {
                                if (bundled && badDonor && path.equals(BASE + "_PD")) {
                                    return new ByteArrayInputStream(new byte[] {4, 12});
                                }
                                return new FileHandle(physical.toFile()).read();
                            }
                        };
                    });
        }

        List<Integer> cold() {
            mount();
            return ScenarioMapFiles.loadStartupSelected(game, selected).owners;
        }

        void rejected(String detail) throws Exception {
            try {
                cold();
                throw new AssertionError("expected refusal: " + detail);
            } catch (IllegalStateException error) {
                check(error.getMessage().contains(detail), "diagnostic " + error);
            }
            check(Arrays.equals(original, read(localOwners)), "rejection changed local owners");
            check(!Files.exists(local.resolve("map/Earth/.owner-recovery")), "invalid recovery created a backup");
        }

        Path backup() throws Exception {
            try (var entries = Files.list(local.resolve("map/Earth/.owner-recovery"))) {
                var paths = entries.toList();
                check(paths.size() == 1, "exactly one backup created: " + paths);
                return paths.get(0);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void extend(Path assets, Path root) throws Exception {
        World world = new World(assets, root, TARGET, HASH, false);
        var edited = main(world.localMain);
        List<String> tags = (List<String>) field(Scenario_GameData.class, "lCivsTags").get(edited);
        Collections.reverse(tags);
        int changed = 0;
        for (int i = 0; i < tags.size(); i++) {
            String tag = tags.get(i);
            if ("BEL_保".equals(tag)) { tags.set(i, "BEL_威"); changed++; }
            if ("BEL_威".equals(tag)) { tags.set(i, "BEL_保"); changed++; }
        }
        check(changed == 1, "real donor has the verified Belgium tag");
        byte[] unchangedMain = CFG.serialize(edited);
        write(world.localMain, unchangedMain);
        var expected = new ArrayList<>(world.prefix);
        var source = owners(assets.resolve(BASE + "_PD")).getProvinceOwners();
        for (int i = expected.size(); i < source.size(); i++) {
            int owner = source.get(i);
            expected.add(owner == 0 ? 0 : tags.size() + 1 - owner);
        }
        check(world.cold().equals(expected), "all owner IDs match the reorder and alias mapping");
        check(owners(world.localOwners).getProvinceOwners().equals(expected), "extends actual local table");
        check(Arrays.equals(read(world.localMain), unchangedMain), "local main remains byte-for-byte");
        Path backup = world.backup();
        check(Arrays.equals(world.original, read(backup.resolve(TAG + "_PD"))), "original backup bytes preserved");
        check(world.cold().equals(expected) && backup.equals(world.backup()), "subsequent complete cold load is idempotent");
        System.out.println("PASS actual target repair, reordered slots, verified alias, custom prefix, durable backup and retry");
    }

    private static void archive(Path assets, Path root, String layout) throws Exception {
        World world = new World(assets, root, layout, HASH, false);
        byte[] oldMain = read(world.localMain);
        try {
            world.cold();
            throw new AssertionError("expected restart after archive");
        } catch (IllegalStateException error) {
            check(error.getMessage().contains("本地旧剧本已保全，请重启一次"), "restart message " + error);
        }
        Path saved = world.backup().resolve(TAG);
        check(!Files.exists(world.localScenario), "old registered directory still active");
        check(Arrays.equals(oldMain, read(saved.resolve(TAG))), "archived main changed");
        check(Arrays.equals(world.original, read(saved.resolve(TAG + "_PD"))), "archived owners changed");
        check(Arrays.equals(new byte[] {32, 2, 91}, read(saved.resolve("events/custom.json"))), "custom event missing");
        check(Files.readString(root.resolve(DIR + "Age_of_Civilizations")).equals(TAG + ";"),
                "archive changed the original local index directly");
        world.mount();
        var after = ScenarioIndex399s.read();
        int tag = after.tags.indexOf(TAG);
        check(tag >= 0 && Boolean.TRUE.equals(after.internal.get(tag)), "native index did not switch to registered internal donor");
        set(world.selected, "isInternal", new ArrayList<>(List.of(true)));
        check(world.cold().size() == 6596, "subsequent cold load did not read complete internal donor");
        System.out.println("PASS full " + (layout == null ? "unmarked" : "legacy") + " archive and native restart");
    }

    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args[0]);
        Path test = Path.of(args[1]);
        extend(assets, test.resolve("target"));
        archive(assets, test.resolve("legacy"), LEGACY);
        archive(assets, test.resolve("unmarked"), null);
        World unregistered = new World(assets, test.resolve("unregistered"), LEGACY, HASH, false);
        unregistered.supplemental = false;
        unregistered.rejected("内置剧本尚未在原生索引登记");
        World wrongMap = new World(assets, test.resolve("wrong-map"), TARGET, "a34f", false);
        wrongMap.rejected("恢复清单与当前地图几何不符");
        World unknown = new World(assets, test.resolve("unknown"), "Earth:6596:shape-a34f", HASH, false);
        unknown.rejected("无法证明本地主档的地图布局");
        World invalidDonor = new World(assets, test.resolve("invalid-donor"), LEGACY, HASH, false);
        invalidDonor.badDonor = true;
        invalidDonor.rejected("内置供体文件校验不符");
        World absent = new World(assets, test.resolve("absent"), TARGET, HASH, false);
        absent.manifest = false;
        absent.rejected("归属表长度 4397");
        World warm = new World(assets, test.resolve("warm"), TARGET, HASH, false);
        warm.mount();
        check(ScenarioMapFiles.loadSelected(warm.game, warm.selected) == null
                        && Arrays.equals(warm.original, read(warm.localOwners))
                        && !Files.exists(warm.local.resolve("map/Earth/.owner-recovery")),
                "warm load was not strictly rejected without mutation");
        World full = new World(assets, test.resolve("full"), TARGET, HASH, true);
        full.badDonor = true;
        check(full.cold().equals(full.prefix) && Arrays.equals(full.original, read(full.localOwners)),
                "complete user table was rewritten");
        System.out.println("PASS layout, donor, registration and absent-manifest guards, warm and complete behavior");
    }
}

final class CFG {
    static Game game;
    static AoCMap map = new AoCMap();
    static Toast toast = new Toast();
    static MenuManager menuManager;
    static boolean LOGS;

    static boolean isDesktop() { return false; }
    static boolean readLocalFiles() { return true; }
    static void exceptionStack(Throwable error) { throw new AssertionError(error); }
    static Object deserialize(byte[] data) throws IOException, ClassNotFoundException {
        return new UTF8ObjectInputStream(new ByteArrayInputStream(data)).readObject();
    }
    static byte[] serialize(Object value) throws IOException {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var stream = new UTF8ObjectOutputStream(bytes)) {
            stream.writeObject(value);
        }
        return bytes.toByteArray();
    }
}

final class AoCMap {
    String path = "Earth/";
    String getFile_ActiveMap_Path() { return path; }
    int getActiveMapID() { return 0; }
    int getNumOfMaps() { return 1; }
    String getMapTag(int map) { return "Earth"; }
}

final class Toast {
    String message;
    public void setInView(String text) { message = text; }
}
