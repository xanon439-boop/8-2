package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class ScenarioStudioProvinceStats {
    private static final String SUFFIX = "_PROVINCES.json";
    private static final long MAX_SIZE = 16L * 1024 * 1024;
    private static final String[] KEYS = {
            "economy", "population", "development", "happiness", "fort", "port", "farm", "workshop", "populationScale"
    };
    private static final int[] MAXIMUM = {100000, 100000000, 100, 100, 20, 20, 20, 20, 100000};
    private static Edit current;

    private ScenarioStudioProvinceStats() {}

    static void validate(File file, int provinces) throws IOException {
        Map<Integer, Map<Integer, Double>> settings = parse(new FileHandle(file), provinces);
        Game game = CFG.game;
        if (game != null && game.getProvincesSize() == provinces) {
            for (int id : settings.keySet()) {
                Province province;
                try {
                    province = game.getProvince(id);
                } catch (NullPointerException | IndexOutOfBoundsException unavailableGeometry) {
                    break;
                }
                if (province != null && province.getSeaProvince()) throw error("设置指向海区 #" + id);
            }
        }
    }

    static synchronized void load(Game game) {
        current = null;
        String directory = directory();
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        if (directory == null || Gdx.files == null || scenarios == null || row < 0
                || row >= scenarios.lScenarios_TagsList.size()) return;
        String tag = scenarios.getScenarioTag(row);
        if (!ScenarioIndex399s.isTag(tag)) return;
        String path = path(directory, tag);
        FileHandle file = scenarios.getScenarioIsInternal(row) ? Gdx.files.internal(path) : Gdx.files.local(path);
        try {
            if (!file.exists()) return;
            Map<Integer, Map<Integer, Double>> values = parse(file, game.getProvincesSize());
            for (Map.Entry<Integer, Map<Integer, Double>> entry : values.entrySet()) {
                Province province = game.getProvince(entry.getKey());
                if (province == null || province.getSeaProvince()) throw error("设置指向海区或不存在省份 #" + entry.getKey());
            }
            for (Map.Entry<Integer, Map<Integer, Double>> entry : values.entrySet()) {
                Province province = game.getProvince(entry.getKey());
                for (Map.Entry<Integer, Double> field : entry.getValue().entrySet()) {
                    // 国家倍率已在开局阶段计入。同省绝对人口优先，结果不依赖 JSON 的键顺序。
                    if (field.getKey() == 8 && entry.getValue().containsKey(1)) continue;
                    apply(province, field.getKey(), field.getValue());
                }
            }
        } catch (IOException | RuntimeException failure) {
            if (Gdx.app != null) Gdx.app.error("ScenarioStudioProvinceStats", "省份开局值读取失败 · " + path, failure);
            if (CFG.toast != null) CFG.toast.setInView("无法加载省份开局值 · " + failure.getMessage());
        }
    }

    static synchronized void record(Province province, boolean editor, int type, double value) {
        if (!editor || province == null || province.getSeaProvince()) return;
        Game game = CFG.game;
        String directory = directory();
        String tag = CFG.CREATE_SCENARIO_GAME_DATA_TAG;
        int id = province.getProvinceID();
        if (game == null || directory == null || !ScenarioIndex399s.isTag(tag) || id < 0
                || id >= game.getProvincesSize() || game.getProvince(id) != province) return;
        if (!valid(type, value)) {
            if (CFG.toast != null) CFG.toast.setInView("省份开局值超出允许范围");
            return;
        }
        if (current == null || !current.matches(game, directory, tag)) current = new Edit(game, directory, tag);
        Map<Integer, Double> settings = current.fields.get(id);
        if (settings == null) {
            settings = new LinkedHashMap<>();
            current.fields.put(id, settings);
        }
        settings.put(type, value);
    }

    static synchronized void writeEditor() throws IOException {
        Game game = CFG.game;
        String directory = directory();
        String tag = CFG.CREATE_SCENARIO_GAME_DATA_TAG;
        if (current == null || game == null || !current.matches(game, directory, tag)) return;

        FileHandle staged = ScenarioGeneration399s.editorStagePart(tag + SUFFIX);
        Map<Integer, Map<Integer, Double>> rows = staged == null
                ? new LinkedHashMap<Integer, Map<Integer, Double>>() : parse(staged, game.getProvincesSize());
        for (Map.Entry<Integer, Map<Integer, Double>> update : current.fields.entrySet()) {
            Map<Integer, Double> previous = rows.get(update.getKey());
            if (previous == null) {
                previous = new LinkedHashMap<>();
                rows.put(update.getKey(), previous);
            }
            previous.putAll(update.getValue());
        }

        JsonValue root = new JsonValue(JsonValue.ValueType.object);
        JsonValue provinces = new JsonValue(JsonValue.ValueType.object);
        root.addChild("version", new JsonValue(1L));
        root.addChild("provinces", provinces);
        for (Map.Entry<Integer, Map<Integer, Double>> entry : rows.entrySet()) {
            JsonValue province = new JsonValue(JsonValue.ValueType.object);
            provinces.addChild(String.valueOf(entry.getKey()), province);
            for (Map.Entry<Integer, Double> field : entry.getValue().entrySet()) {
                double amount = field.getValue();
                province.addChild(KEYS[field.getKey()], amount == Math.rint(amount)
                        ? new JsonValue((long) amount) : new JsonValue(amount));
            }
        }
        byte[] bytes = root.prettyPrint(JsonWriter.OutputType.json, 0).getBytes(StandardCharsets.UTF_8);
        ScenarioGeneration399s.writeBytes(Gdx.files.local(path(directory, tag)), bytes, false);
    }

    static synchronized void saved(boolean success) {
        if (success && current != null && current.matches(
                CFG.game, directory(), CFG.CREATE_SCENARIO_GAME_DATA_TAG)) {
            current = null;
        }
    }

    private static String path(String directory, String tag) {
        return directory + tag + "/" + tag + SUFFIX;
    }

    private static String directory() {
        return CFG.map == null || CFG.map.getFile_ActiveMap_Path() == null ? null
                : "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/";
    }

    private static Map<Integer, Map<Integer, Double>> parse(FileHandle file, int provinces) throws IOException {
        if (file.length() <= 0 || file.length() > MAX_SIZE) throw error("文件为空或过大");
        final JsonValue root;
        try {
            root = new JsonReader().parse(file.readString("UTF-8"));
        } catch (RuntimeException failure) {
            throw new IOException("省份开局值 JSON 无法读取 " + file.path(), failure);
        }
        if (root == null || !root.isObject() || root.size != 2) throw error("预期 version 与 provinces");
        JsonValue version = root.get("version");
        JsonValue fields = root.get("provinces");
        if (version == null || !"version".equals(version.name) || !version.isLong() || version.asLong() != 1L
                || fields == null || !"provinces".equals(fields.name) || !fields.isObject()) {
            throw error("版本或省份表无效");
        }
        Map<Integer, Map<Integer, Double>> result = new LinkedHashMap<>();
        Set<Integer> seen = new HashSet<>();
        for (JsonValue province = fields.child; province != null; province = province.next) {
            String name = province.name;
            if (name == null || !name.matches("0|[1-9][0-9]{0,9}")) throw error("省份编号无效 " + name);
            long parsed = Long.parseLong(name);
            if (parsed >= provinces || !province.isObject() || !seen.add((int) parsed)) {
                throw error("省份越界、无效或重复 #" + name);
            }
            Map<Integer, Double> values = new LinkedHashMap<>();
            for (JsonValue field = province.child; field != null; field = field.next) {
                int type = Arrays.asList(KEYS).indexOf(field.name);
                if (!field.isNumber() || !valid(type, field.asDouble()) || values.containsKey(type)) {
                    throw error("省份 #" + name + " 的字段无效或重复 " + field.name);
                }
                values.put(type, field.asDouble());
            }
            if (!values.isEmpty()) result.put((int) parsed, values);
        }
        return result;
    }

    private static boolean valid(int type, double value) {
        return type >= 0 && type < KEYS.length && value >= 0 && value <= MAXIMUM[type]
                && (type == 2 || type == 8 || value == Math.rint(value));
    }

    private static void apply(Province province, int type, double value) {
        switch (type) {
            case 0: province.setEconomy((int) value); break;
            case 1: ProvinceTotals399s9b.set(province, (int) value); break;
            case 2: province.setDevelopmentLevel((float) value); break;
            case 3: province.setHappiness((float) (value / 100)); break;
            case 4: province.setLevelOfFort((int) value); break;
            case 5: province.setLevelOfPort((int) value); break;
            case 6: province.setLevelOfFarm((int) value); break;
            case 7: province.setLevelOfWorkshop((int) value); break;
            case 8:
                long total = Math.round(province.getPopulationData().getPopulation() * value / 100d);
                ProvinceTotals399s9b.set(province, (int) Math.min(100000000L, total));
                break;
            default: throw new IllegalArgumentException(String.valueOf(type));
        }
    }

    private static IOException error(String reason) {
        return new IOException("省份开局值 · " + reason);
    }

    private static final class Edit {
        final WeakReference<Game> game;
        final String directory;
        final String tag;
        final Map<Integer, Map<Integer, Double>> fields = new LinkedHashMap<>();

        Edit(Game game, String directory, String tag) {
            this.game = new WeakReference<>(game);
            this.directory = directory;
            this.tag = tag;
        }

        boolean matches(Game game, String directory, String tag) {
            return this.game.get() == game && this.directory.equals(directory) && this.tag.equals(tag);
        }
    }
}
