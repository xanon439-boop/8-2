package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MapLineageRegression {
    private static final String MAP = "mapA";
    private static final String TAG = "layout";
    private static final String RECORD = "map/" + MAP + "/data/studio-map-layout.json";

    private static final class RootFile extends FileHandle {
        final File physical;

        RootFile(String path, Files.FileType type, File physical) {
            super(path, type);
            this.physical = physical;
        }

        @Override public File file() { return physical; }
        @Override public boolean exists() { return physical.exists(); }
        @Override public boolean isDirectory() { return physical.isDirectory(); }
        @Override public long length() { return physical.length(); }
        @Override public InputStream read() { return new FileHandle(physical).read(); }
    }

    private static void mount(Path work) {
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (proxy, method, args) -> {
                    return switch (method.getName()) {
                        case "local" -> new RootFile((String) args[0], Files.FileType.Local,
                                work.resolve("local").resolve((String) args[0]).toFile());
                        case "internal" -> new RootFile((String) args[0], Files.FileType.Internal,
                                work.resolve("apk").resolve((String) args[0]).toFile());
                        default -> throw new AssertionError(method);
                    };
                });
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[]{Application.class}, (proxy, method, args) -> null);
        CFG.map.select(MAP);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Game world() throws Exception {
        Game game = CFG.game;
        List<Province> provinces = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Province province = CFG.allocate(Province.class);
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.wastelandLevel = -1;
            Province_Army army = CFG.allocate(Province_Army.class);
            army.setCivID(1);
            province.saveProvinceData.lArmies.add(army);
            set(province, "iProvinceID", i);
            set(province, "iPointsSize", 3);
            set(province, "lPointsX", List.of((short) (4 * i), (short) (4 * i + 3), (short) (4 * i + 1)));
            set(province, "lPointsY", List.of((short) 0, (short) 0, (short) 3));
            provinces.add(province);
        }
        set(game, "iProvincesSize", provinces.size());
        set(game, "lProvinces", provinces);
        set(game, "isProvinceLoading", new AtomicBoolean());
        set(game, "isProvinceLoading2", new AtomicBoolean());
        Game_Scenarios rows = new Game_Scenarios();
        set(rows, "lScenarios_TagsList", new ArrayList<>(List.of(TAG)));
        set(rows, "isInternal", new ArrayList<>(List.of(true)));
        set(game, "gameScenarios", rows);
        game.setScenarioID(0);
        return game;
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private static void write(Path path, byte[] bytes) throws Exception {
        java.nio.file.Files.createDirectories(path.getParent());
        java.nio.file.Files.write(path, bytes);
    }

    private static void writeRecord(Path path, String map, int count, String shape, String... old) throws Exception {
        var values = new java.util.StringJoiner(",");
        for (String item : old) values.add("\"" + item + "\"");
        write(path, ("{\"version\":1,\"map\":\"" + map + "\",\"provinces\":" + count + ",\"shape\":\"" + shape
                + "\",\"previous\":[" + values + "]}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void preflight(Game game, boolean expected, String description) throws Exception {
        try {
            ScenarioMapFiles.FillData selected = ScenarioMapFiles.loadStartupSelected(game, game.getGameScenarios());
            check(expected && selected.owners.equals(List.of(0, 1, 0)), description);
        } catch (IllegalStateException failure) {
            if (expected) throw failure;
            check(failure.getMessage().contains("地图布局与当前地图不符"), description + " " + failure.getMessage());
        }
    }

    private static int steel(Game game, int province) {
        int[] row = ResourceDeposits.data(game).get(province);
        return row == null ? 0 : row[0];
    }

    private static void resource(Game game, Scenario_GameData data, String old, boolean works) {
        ResourceDeposits.clearForScenario(game);
        ResourceDeposits.survey(game).shape = old;
        ResourceDeposits.restoreScenario(data);
        ResourceDeposits.seed(game);
        check(steel(game, 2) == (works ? 73 : 0), "mine migrated without evidence or valid mine lost");
        check(steel(game, 1) == 0, "manual ore deletion was lost");
    }

    private static void installRealGeometry(Game game, Path source, int count) throws Exception {
        Class<?> format = Class.forName("age.of.civilizations2.jakowski.lukasz.EarthAlignment386$Table");
        var constructor = format.getDeclaredConstructor(FileHandle.class, FileHandle.class);
        constructor.setAccessible(true);
        String indexPath = source.toString().replaceFirst("\\.dat$", ".idx");
        Object table = constructor.newInstance(new FileHandle(indexPath), new FileHandle(source.toFile()));
        var original = format.getDeclaredMethod("original", int.class);
        original.setAccessible(true);
        List<Province> provinces = new ArrayList<>(count);
        for (int id = 0; id < count; id++) {
            Province_GameData2 sourceProvince = (Province_GameData2) original.invoke(table, id);
            Province province = CFG.allocate(Province.class);
            province.saveProvinceData = new Save_Provinces_GameData();
            province.saveProvinceData.wastelandLevel = -1;
            var x = new ArrayList<>(sourceProvince.getPointsX());
            var y = new ArrayList<>(sourceProvince.getPointsY());
            // The production Province constructor appends its last vertex once more.
            x.add(x.getLast());
            y.add(y.getLast());
            set(province, "iProvinceID", id);
            set(province, "iPointsSize", x.size());
            set(province, "lPointsX", x);
            set(province, "lPointsY", y);
            set(province, "seaProvince", sourceProvince.getLevelOfPort() < -1);
            provinces.add(province);
        }
        set(game, "lProvinces", provinces);
        set(game, "iProvincesSize", count);
        ResourceGeometryCache.invalidate();
    }

    private static void installOwnership(Game game, List<Integer> owners) throws Exception {
        for (int id = 0; id < owners.size(); id++) {
            Province_Army army = CFG.allocate(Province_Army.class);
            army.setCivID(owners.get(id));
            game.getProvince(id).saveProvinceData.lArmies.add(army);
        }
    }

    private static void realMap(Path work, Game game, String[] args, boolean legacy) throws Exception {
        var record = new com.badlogic.gdx.utils.JsonReader().parse(java.nio.file.Files.readString(Path.of(args[4])));
        String map = record.getString("map");
        CFG.map.select(map);
        int count = record.getInt("provinces");
        set(game.getGameScenarios(), "lScenarios_TagsList", new ArrayList<>(List.of("kaissreich")));
        game.setScenarioID(0);
        Path source = work.resolve("apk/map/" + map + "/scenarios/kaissreich");
        try (var archive = new java.util.zip.ZipFile(args[5])) {
            for (String name : List.of("kaissreich", "kaissreich_PD")) {
                try (var input = archive.getInputStream(archive.getEntry("kaissreich/" + name))) {
                    write(source.resolve(name), input.readAllBytes());
                }
            }
        }
        installRealGeometry(game, Path.of(args[2]), count);
        String original = ResourceDeposits.stableGeometry(game);
        check(original.equals(record.get("previous").getString(0)), "real original shape " + original);
        var old = ScenarioMapFiles.loadStartupSelected(game, game.getGameScenarios());
        installOwnership(game, old.owners);
        ResourceDeposits.clearForScenario(game);
        ResourceDeposits.restoreScenario(old.main);
        ResourceDeposits.seed(game);
        var minerals = new LinkedHashMap<Integer, int[]>();
        ResourceDeposits.data(game).forEach((id, values) -> minerals.put(id, values.clone()));
        check(!minerals.isEmpty(), "actual author resource fixture is empty");
        installRealGeometry(game, Path.of(args[3]), count);
        String current = ResourceDeposits.stableGeometry(game);
        check(current.equals(record.getString("shape")), "real modified shape " + current);
        try {
            ScenarioMapFiles.loadStartupSelected(game, game.getGameScenarios());
            throw new AssertionError("real changed map worked without its layout record");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("地图布局与当前地图不符"), expected.getMessage());
        }
        if (legacy) return;
        write(work.resolve("apk/map/" + map + "/data/studio-map-layout.json"),
                java.nio.file.Files.readAllBytes(Path.of(args[4])));
        var restored = ScenarioMapFiles.loadStartupSelected(game, game.getGameScenarios());
        check(restored.owners.equals(old.owners), "actual author owners changed after shifting native province boundary");
        installOwnership(game, restored.owners);
        ResourceDeposits.clearForScenario(game);
        ResourceDeposits.restoreScenario(restored.main);
        ResourceDeposits.seed(game);
        Map<Integer, int[]> updated = ResourceDeposits.data(game);
        check(updated.keySet().equals(minerals.keySet()) && minerals.entrySet().stream()
                .allMatch(row -> Arrays.equals(row.getValue(), updated.get(row.getKey()))), "actual mineral rows changed");
        System.out.println("PASS indexed original/edited geometry " + original + " → " + current
                + ", " + count + " native ownership slots and " + minerals.size() + " mineral rows");
    }

    public static void main(String[] args) throws Exception {
        boolean legacy = args[0].equals("baseline");
        Path work = Path.of(args[1]);
        mount(work);
        Game game = world();
        String old = ResourceDeposits.computeStableGeometry(game);
        String oldOne = ResourceDeposits.depositShape(game, 1);
        String oldTwo = ResourceDeposits.depositShape(game, 2);
        String authored = MAP + ":3:shape-" + old;
        var data = new Scenario_GameData();
        set(data, "lCivsTags", new ArrayList<>(List.of("fixture")));
        data.depositsMapKey = authored;
        data.resourceDeposits = new LinkedHashMap<>();
        data.resourceDeposits.put(1, new int[]{42, 0, 0, 0, 0, 0});
        data.resourceDeposits.put(2, new int[]{73, 0, 0, 0, 0, 0});
        data.resourceEdits148 = new LinkedHashMap<>(Map.of(1, new int[]{ResourceDeposits.override(0), 0, 0, 0, 0, 0}));
        data.resourceSurvey162 = new ResourceDeposits.Survey();
        data.resourceSurvey162.shape = old;
        data.resourceSurvey162.shapes.put(1, oldOne);
        data.fuelTanks234 = new LinkedHashMap<>(Map.of(2, 3));
        data.fuelGeometry235 = new LinkedHashMap<>(Map.of(2, oldTwo));
        var owners = new Scenario_GameData_Province2();
        set(owners, "lProvinceOwners", new ArrayList<>(List.of(0, 1, 0)));
        Path base = work.resolve("apk/map/" + MAP + "/scenarios/" + TAG);
        write(base.resolve(TAG), CFG.serialize(data));
        write(base.resolve(TAG + "_PD"), CFG.serialize(owners));
        preflight(game, true, "same-layout legacy default");

        for (int id : List.of(1, 2)) set(game.getProvince(id), "lPointsY", Arrays.asList((short) 0, (short) 0, (short) 4));
        ResourceGeometryCache.invalidate();
        String current = ResourceDeposits.stableGeometry(game);
        check(!old.equals(current), "fixture did not alter the native map geometry");
        preflight(game, false, "unproven map must be rejected");
        Path record = work.resolve("apk").resolve(RECORD);
        writeRecord(work.resolve("local").resolve(RECORD), MAP, 3, current, old);
        preflight(game, false, "unauthorised Local sidecar used");
        writeRecord(record, "differentMap", 3, current, old);
        preflight(game, false, "mismatched map name accepted");
        writeRecord(record, MAP, 4, current, old);
        preflight(game, false, "mismatched province count accepted");
        writeRecord(record, MAP, 3, "abc", old);
        preflight(game, false, "stale destination shape accepted");
        writeRecord(record, MAP, 3, current, old, old);
        preflight(game, false, "duplicate previous shape accepted");
        resource(game, data, old, false);
        FuelStorage.restoreScenario(data);
        check(game.getProvince(2).saveProvinceData.fuelTanks232 == 0, "unproven tank shape was accepted");

        writeRecord(record, MAP, 3, current, old);
        preflight(game, !legacy, "trusted prior map owners");
        if (!legacy) {
            var validate = ScenarioStudioData.class.getDeclaredMethod("validateLayout", String.class, int.class);
            validate.setAccessible(true);
            validate.invoke(null, authored, 3);
        }
        resource(game, data, old, !legacy);
        FuelStorage.restoreScenario(data);
        check(game.getProvince(2).saveProvinceData.fuelTanks232 == (legacy ? 0 : 3),
                "proved scenario tank state did not match the province id");
        if (legacy) {
            System.out.println("REPRO unpatched DEX rejected same-ID geometry, hid mines and reset scenario tanks");
        } else {
            System.out.println("PASS actual owners, ores, manual ore clear and tanks follow same-ID map; all unsafe layouts rejected");
        }
        if (args.length == 6) realMap(work, game, args, legacy);
    }
}
