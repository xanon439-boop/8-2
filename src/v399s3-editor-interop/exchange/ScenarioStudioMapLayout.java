package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.HashSet;
import java.util.Set;

final class ScenarioStudioMapLayout {
    private static final String RECORD = "data/studio-map-layout.json";

    private ScenarioStudioMapLayout() {}

    static boolean changedScenarioGeometry(Game game, Scenario_GameData scenario) {
        String entry = ScenarioStudioData.layout(scenario.depositsMapKey);
        if (entry == null) return false;
        int marker = entry.lastIndexOf(":shape-");
        if (marker < 0 || !entry.substring(0, marker).equals(ResourceDeposits.mapKey(game))) return false;
        String previous = entry.substring(marker + 7);
        String current = ResourceDeposits.stableGeometry(game);
        return !previous.equals(current) && keepsProvinceIds(game, previous, current);
    }

    static boolean keepsProvinceIds(Game game, String previous, String current) {
        if (current != null && current.equals(previous)) return true;
        if (game == null || CFG.map == null || Gdx.files == null || !isShape(previous) || !isShape(current)) return false;
        int provinces = game.getProvincesSize();
        if (provinces <= 0) return false;
        String path = CFG.map.getFile_ActiveMap_Path();
        if (path == null || !ScenarioIndex399s.isTag(path.endsWith("/") ? path.substring(0, path.length() - 1) : "")) {
            return false;
        }
        String location = "map/" + path + RECORD;
        try {
            // Only the APK which supplied this map can declare a compatible geometry lineage.
            FileHandle file = Gdx.files.internal(location);
            if (!file.exists()) return false;
            if (file.isDirectory() || file.length() <= 0 || file.length() > 8192) {
                throw new IllegalArgumentException("地图版本记录缺失或大小无效");
            }
            JsonValue record = new JsonReader().parse(file.readString("UTF-8"));
            JsonValue version = record.get("version"), map = record.get("map"), count = record.get("provinces");
            JsonValue shape = record.get("shape"), history = record.get("previous");
            if (!record.isObject() || record.size != 5 || version == null || !version.isLong() || version.asLong() != 1
                    || map == null || !map.isString() || count == null || !count.isLong()
                    || shape == null || !shape.isString() || !isShape(shape.asString())
                    || history == null || !history.isArray() || history.size > 96) {
                throw new IllegalArgumentException("地图版本记录格式无效");
            }
            if (count.asLong() != provinces || !current.equals(shape.asString())
                    || !(map.asString() + ":" + provinces).equals(ResourceDeposits.mapKey(game))) return false;
            Set<String> accepted = new HashSet<>();
            accepted.add(current);
            for (JsonValue row = history.child; row != null; row = row.next) {
                if (!row.isString() || !isShape(row.asString()) || !accepted.add(row.asString())) {
                    throw new IllegalArgumentException("地图版本历史有无效或重复的签名");
                }
            }
            return accepted.contains(previous);
        } catch (RuntimeException failure) {
            if (Gdx.app != null) Gdx.app.error("ScenarioStudioMapLayout", "不能确认地图编号兼容 " + location, failure);
            return false;
        }
    }

    private static boolean isShape(String shape) {
        if (shape == null || shape.isEmpty() || shape.length() > 16) return false;
        for (int i = 0; i < shape.length(); i++) {
            char ch = shape.charAt(i);
            if ((ch < '0' || ch > '9') && (ch < 'a' || ch > 'f')) return false;
        }
        return true;
    }
}
