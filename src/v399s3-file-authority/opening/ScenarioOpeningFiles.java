package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.List;
import java.util.Objects;

final class ScenarioOpeningFiles {
    private final Files files;
    private final String mapPath;
    private final String tag;
    private final Boolean internal;
    private final FileHandle file;
    private final long modified;
    private final long length;

    ScenarioOpeningFiles(Game game, int scenario, String suffix) {
        files = Gdx.files;
        mapPath = activeMapPath();
        Game_Scenarios rows = rows(game);
        tag = selectedTag(rows, scenario);
        internal = tag == null ? null : selectedSource(rows, scenario);
        if (files == null || mapPath == null || internal == null) {
            file = null;
        } else {
            String path = "map/" + mapPath + "scenarios/" + tag + "/" + tag + suffix;
            file = internal ? files.internal(path) : files.local(path);
        }
        modified = file == null || internal ? 0L : file.lastModified();
        length = file == null || internal ? 0L : file.length();
    }

    private static String activeMapPath() {
        AoCMap map = CFG.map;
        if (map == null) return null;
        int active = map.getActiveMapID();
        return active >= 0 && active < map.getNumOfMaps() ? map.getFile_ActiveMap_Path() : null;
    }

    private static Game_Scenarios rows(Game game) {
        return game == null ? null : game.getGameScenarios();
    }

    private static String selectedTag(Game_Scenarios rows, int scenario) {
        if (rows == null) return null;
        List<?> tags = rows.lScenarios_TagsList;
        List<?> sources = rows.isInternal;
        if (tags == null || sources == null || tags.size() != sources.size()) {
            throw new IllegalStateException("剧本标签表与来源表不同步");
        }
        if (scenario < 0 || scenario >= tags.size()) return null;
        String tag = rows.getScenarioTag(scenario);
        if (tag == null || tag.isEmpty()) throw new IllegalStateException("选中的剧本行缺少标签：" + scenario);
        return tag;
    }

    private static Boolean selectedSource(Game_Scenarios rows, int scenario) {
        if (rows.isInternal.get(scenario) == null) {
            throw new IllegalStateException("选中的剧本行缺少来源：" + scenario);
        }
        return rows.getScenarioIsInternal(scenario);
    }

    boolean matches(Game game, int scenario) {
        if (files != Gdx.files || !Objects.equals(mapPath, activeMapPath())) return false;
        Game_Scenarios rows = rows(game);
        String currentTag = selectedTag(rows, scenario);
        Boolean currentSource = currentTag == null ? null : selectedSource(rows, scenario);
        return Objects.equals(tag, currentTag) && Objects.equals(internal, currentSource)
                && (file == null || internal || modified == file.lastModified() && length == file.length());
    }

    JsonValue read() {
        return file == null || !file.exists() ? null : new JsonReader().parse(file.readString("UTF-8"));
    }
}
