package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class NativeStatsProbe {
    static final String DIR = "map/Earth/scenarios/";
    static final String TAG = "kaissreich";
    static final String RELATIVE = TAG + "_PROVINCES.json";
    static final String PREFIX = "age.of.civilizations2.jakowski.lukasz.";
    static final int WORKBENCH_ID = 1537;
    static final int EDITOR_ID = 1822;
    static final int PROVINCES = 6596;

    static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static Method method(Class<?> type, String name, Class<?>... args) throws Exception {
        Method method = type.getDeclaredMethod(name, args);
        method.setAccessible(true);
        return method;
    }

    static void callback(int i, Province province, boolean editor, double value) throws Exception {
        Class<?> panel = Class.forName(PREFIX + "IndustryUi$Panel");
        Object host = CFG.allocate(panel);
        field(panel, "editor").setBoolean(host, editor);
        field(panel, "country").setInt(host, 0);
        Class<?> target = Class.forName(PREFIX + "IndustryUi$Panel$" + (52 + i));
        var ctor = target.getDeclaredConstructor(panel, Province.class);
        ctor.setAccessible(true);
        method(target, "set", double.class).invoke(ctor.newInstance(host, province), value);
    }

    static void reject(Path root, String data) throws Exception {
        Files.writeString(root, data);
        try {
            ScenarioStudioProvinceStats.validate(root.toFile(), 3);
            throw new AssertionError("accepted invalid sidecar " + data);
        } catch (IOException expected) {
            System.out.println("REJECT " + expected.getMessage());
        }
    }

    static Province nativeProvince(int id) throws Exception {
        Province result = CFG.allocate(Province.class);
        field(Province.class, "iProvinceID").setInt(result, id);
        field(Province.class, "iCivRegionID").setInt(result, -1);
        result.saveProvinceData = new Save_Provinces_GameData();
        result.setPopulationData(new Province_Population());
        result.getPopulationData().setPopulationOfCivID(0, 650);
        result.setEconomy(15);
        result.setDevelopmentLevel(1.2f);
        result.setHappiness(.55f);
        result.setLevelOfFort(2);
        result.setLevelOfPort(2);
        result.setLevelOfFarm(2);
        result.setLevelOfWorkshop(2);
        return result;
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path official = Path.of(args[1]);
        var fixture = Class.forName(PREFIX + "ScenarioIndexRegression$Fixture");
        var start = fixture.getDeclaredConstructor(Path.class);
        start.setAccessible(true);
        start.newInstance(root);
        CFG.map.select("Earth");
        var scenarios = new Game_Scenarios();
        field(Game.class, "gameScenarios").set(CFG.game, scenarios);
        field(Game_Scenarios.class, "lScenarios_TagsList").set(scenarios, new ArrayList<>(List.of(TAG)));
        field(Game_Scenarios.class, "isInternal").set(scenarios, new ArrayList<>(List.of(false)));
        CFG.game.setScenarioID(0);
        var provinces = new ArrayList<Province>(Collections.nCopies(PROVINCES, null));
        for (int id : new int[]{2, WORKBENCH_ID, EDITOR_ID}) provinces.set(id, nativeProvince(id));
        field(Game.class, "lProvinces").set(CFG.game, provinces);
        Field size = field(Game.class, "iProvincesSize");
        CFG.CREATE_SCENARIO_GAME_DATA_TAG = TAG;
        Path scoped = Files.createDirectories(root.resolve("local/" + DIR + TAG));
        Path selected = scoped.resolve(RELATIVE);
        Path wrong = root.resolve("bad.json");
        reject(wrong, "{\"version\":2,\"provinces\":{}}");
        reject(wrong, "{\"version\":1,\"provinces\":{\"3\":{\"farm\":0}}}");
        reject(wrong, "{\"version\":1,\"provinces\":{\"1\":{\"farm\":0,\"farm\":1}}}");
        reject(wrong, "{\"version\":1,\"provinces\":{\"1\":{\"farm\":\"0\"}}}");
        reject(wrong, "{\"version\":1,\"provinces\":{\"1\":{\"farm\":21}}}");
        for (String suffix : List.of("", "_PD", "_W", "_INFO.json")) {
            Files.copy(official.resolve(TAG + suffix), scoped.resolve(TAG + suffix));
        }
        // The supplied land provinces model only the callbacks and display values. The archive itself supplies the real owner table.
        try (var patch = Files.newInputStream(Path.of(args[2]))) {
            check(TAG.equals(ScenarioStudioImport.apply(DIR, TAG, false, patch)), "wrong import target");
        }
        size.setInt(CFG.game, PROVINCES);
        ScenarioStudioProvinceStats.load(CFG.game);
        assertReopened(provinces.get(WORKBENCH_ID), 1.25f);
        check(provinces.get(EDITOR_ID).getLevelOfFort() == 2, "untouched starting fort level");
        System.out.println("PASS workbench ZIP imports into official scenario and opens with zeros in the actual province loader");

        for (int i = 0; i < 8; i++) callback(i, provinces.get(EDITOR_ID), true, i == 2 ? 0.75 : 0);
        callback(4, provinces.get(2), false, 7);
        check(provinces.get(2).getLevelOfFort() == 7, "fixture used actual callback");
        ScenarioStudioProvinceStats.saved(false);
        Class<?> transaction = Class.forName(PREFIX + "ScenarioGeneration399s$Transaction");
        var constructor = transaction.getDeclaredConstructor(String.class, String.class);
        constructor.setAccessible(true);
        Object write = constructor.newInstance(DIR, TAG);
        method(transaction, "begin", boolean.class).invoke(write, false);
        ThreadLocal<Object> writing = (ThreadLocal<Object>) field(ScenarioGeneration399s.class, "WRITING").get(null);
        String original = Files.readString(selected);
        String result;
        writing.set(write);
        try {
            ScenarioStudioProvinceStats.writeEditor();
            result = ScenarioGeneration399s.editorStagePart(RELATIVE).readString("UTF-8");
            check(Files.readString(selected).equals(original), "staged write changed source");
            method(transaction, "recordImport").invoke(write);
            method(transaction, "commit").invoke(write);
        } finally {
            writing.remove();
        }
        ScenarioStudioProvinceStats.saved(true);
        check(Files.readString(selected).equals(result), "committed sidecar bytes changed");
        var parsed = new JsonReader().parse(result).get("provinces");
        check(parsed.get("1537").getInt("fort") == 0 && parsed.get("2") == null, "native source merge");
        var row = parsed.get("1822");
        check(row.size == 8 && row.getDouble("development") == .75 && row.getInt("economy") == 0
                && row.getInt("population") == 0 && row.getInt("happiness") == 0, "native authorship and explicit zero");
        for (String key : List.of("fort", "port", "farm", "workshop")) {
            check(row.getInt(key) == 0, "missing explicit zero " + key);
        }
        System.out.println("PASS eight native callbacks recorded only scenario edits, staged original sibling values and explicit zero");
        provinces.set(EDITOR_ID, nativeProvince(EDITOR_ID));
        ScenarioStudioProvinceStats.load(CFG.game);
        assertReopened(provinces.get(EDITOR_ID), .75f);
        assertReopened(provinces.get(WORKBENCH_ID), 1.25f);
        check(provinces.get(2).getLevelOfFort() == 7, "reopen touched unrelated province");
        Files.copy(selected, Path.of(args[3]));
        System.out.println("PASS fresh native province application uses stored values, preserves defaults, and honors engine economy/population minimum");
    }

    private static void assertReopened(Province replayed, float development) {
        check(replayed.getEconomy() == 1 && replayed.getPopulationData().getPopulation() == 10
                && replayed.getDevelopmentLevel() == development && replayed.getHappiness() == 0
                && replayed.getLevelOfFort() == 0 && replayed.getLevelOfPort() == 0
                && replayed.getLevelOfFarm() == 0 && replayed.getLevelOfWorkshop() == 0, "reopen uses engine normalization");
    }
}
