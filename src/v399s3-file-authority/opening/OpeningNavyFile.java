package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.Locale;
import java.util.Map;

final class OpeningNavyFile {
    private static final String NAME = "opening_navy.json";

    private OpeningNavyFile() {}

    static boolean load(Map<String, JsonValue> countries) {
        Files files = Gdx.files;
        if (files == null) return false;
        FileHandle selected = null;
        try {
            selected = CatalogFilesAuthority.source(files, NAME);
            if (selected == null || !selected.exists()) return true;
            JsonValue root = new JsonReader().parse(selected.readString("UTF-8"));
            JsonValue list = root == null || !root.isObject() ? null : root.get("countries");
            if (list == null || !list.isObject()) throw new IllegalArgumentException("countries 必须为 JSON 对象");
            for (JsonValue country = list.child(); country != null; country = country.next()) {
                String tag = country.name();
                if (tag == null || tag.isEmpty() || !country.isObject()) {
                    throw new IllegalArgumentException("无效的国家配置：" + tag);
                }
                checkCounts(country.get("ships"), tag, "ships");
                JsonValue lines = country.get("lines");
                if (lines != null) checkCounts(lines, tag, "lines");
                JsonValue dockyards = country.get("dockyards");
                if (dockyards != null) dockyards.asInt();
                countries.put(tag.toUpperCase(Locale.ROOT), country);
            }
        } catch (RuntimeException error) {
            countries.clear();
            CatalogFilesAuthority.report(NAME, selected, error);
        }
        return true;
    }

    private static void checkCounts(JsonValue values, String tag, String field) {
        if (values == null || !values.isArray() || values.size != 4) {
            throw new IllegalArgumentException(tag + " 的 " + field + " 必须填写四项");
        }
        for (int i = 0; i < 4; i++) values.getInt(i);
    }
}
