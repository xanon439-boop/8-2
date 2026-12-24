package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class ScenarioFocusAuthority {
    private static final String EMPTY = "{\"trees\":{}}";
    private static final String SCENARIO_IMAGE = "frontline/focuses/scenario/";
    private static final String SHARED_IMAGE = "frontline/focuses/";

    private static Game game;
    private static Game_Scenarios scenarios;
    private static Files files;
    private static String mapPath;
    private static String tag;
    private static volatile boolean internal;
    private static volatile boolean invalidated = true;
    private static volatile FileHandle selected;
    private static FileHandle declaration;
    private static volatile boolean authoritative;
    static volatile Map<String, FocusTrees$Node> legacy = Collections.emptyMap();

    private ScenarioFocusAuthority() {}

    static void invalidate() {
        invalidated = true;
    }

    // Called under the FocusTrees monitor.
    static boolean refreshSelection() {
        Game nextGame = CFG.game;
        Files nextFiles = Gdx.files;
        String nextMapPath = CFG.map == null ? null : CFG.map.getFile_ActiveMap_Path();
        Game_Scenarios nextScenarios = nextGame == null ? null : nextGame.getGameScenarios();
        String nextTag = null;
        boolean nextInternal = false;
        if (nextScenarios != null && nextScenarios.lScenarios_TagsList != null) {
            int index = nextGame.getScenarioID();
            if (index >= 0 && index < nextScenarios.lScenarios_TagsList.size()) {
                nextTag = nextScenarios.getScenarioTag(index);
                nextInternal = nextScenarios.getScenarioIsInternal(index);
            }
        }
        boolean sameSource = game == nextGame && scenarios == nextScenarios && files == nextFiles
                && internal == nextInternal && Objects.equals(mapPath, nextMapPath)
                && Objects.equals(tag, nextTag);
        if (!invalidated && sameSource) return false;

        invalidated = false;
        boolean previousAuthority = authoritative;
        game = nextGame;
        scenarios = nextScenarios;
        files = nextFiles;
        mapPath = nextMapPath;
        tag = nextTag;
        internal = nextInternal;
        selected = null;
        declaration = null;
        authoritative = false;
        if (nextFiles != null && nextTag != null && !nextTag.isEmpty() && nextMapPath != null
                && !nextMapPath.isEmpty()) {
            String prefix = "map/" + nextMapPath + "scenarios/" + nextTag + "/" + nextTag;
            selected = nextInternal ? nextFiles.internal(prefix + "_FOCUSES.json")
                    : nextFiles.local(prefix + "_FOCUSES.json");
            declaration = nextInternal ? nextFiles.internal(prefix + "_CONTENT.json")
                    : nextFiles.local(prefix + "_CONTENT.json");
        }
        return !sameSource || previousAuthority
                || (selected != null && (selected.exists() || declaration.exists()));
    }

    private static boolean requiresFile(FileHandle content) {
        if (!content.exists()) return false;
        JsonValue manifest;
        try {
            manifest = new JsonReader().parse(content.readString("UTF-8"));
        } catch (RuntimeException failure) {
            throw fileError(content, "剧本内容清单 JSON 读取或格式错误", failure);
        }
        if (manifest == null || !manifest.isObject()) {
            throw fileError(content, "剧本内容清单根节点必须为对象", null);
        }
        JsonValue focuses = manifest.get("focuses");
        if (focuses == null) return false;
        if (!focuses.isBoolean()) {
            throw fileError(content, "剧本内容清单的 focuses 字段必须为布尔值", null);
        }
        return focuses.asBoolean();
    }

    private static IllegalArgumentException fileError(FileHandle file, String message, RuntimeException failure) {
        String source = internal ? "内置" : "本地";
        String detail = failure != null && failure.getMessage() != null ? "，" + failure.getMessage() : "";
        return new IllegalArgumentException(source + " " + file.path() + "：" + message + detail, failure);
    }

    static boolean authoritative() {
        return authoritative;
    }

    static FileHandle focusFile() {
        return selected;
    }

    static String read() {
        String warning = FocusSource399s.warning;
        if (warning != null) throw new IllegalArgumentException(warning);
        return FocusRecovery400s6i.resolveReadFile(selected).readString("UTF-8");
    }

    static boolean load() {
        FileHandle file = FocusRecovery400s6i.resolveReadFile(selected);
        authoritative = false;
        if (file == null || !file.exists()) return false;
        try {
            requiresFile(declaration);
            try {
                String text = file.readString("UTF-8");
                JsonValue root = new JsonReader().parse(FocusSource399s.parseText(text));
                JsonValue trees = root == null ? null : root.get("trees");
                if (trees != null && trees.isObject()) {
                    JsonValue tree = trees.child;
                    // Leave malformed entries to the original installer for diagnostics.
                    while (tree != null && tree.isArray() && tree.size == 0) tree = tree.next;
                    if (tree == null) return false;
                }
                FocusSource399s.install(text);
            } catch (RuntimeException failure) {
                throw fileError(file, "剧本国策文件读取或格式错误", failure);
            }
            FocusSource399s.warning = null;
        } catch (IllegalArgumentException failure) {
            FocusSource399s.install(EMPTY);
            FocusSource399s.warning = failure.getMessage();
        }
        authoritative = true;
        return true;
    }

    static FileHandle editableFile() {
        if (!authoritative) return FocusSource399s.source(0);
        return internal ? null : selected;
    }

    static FileHandle imageFile(String path) {
        if (path.startsWith(SCENARIO_IMAGE)) {
            FileHandle file = selected;
            return authoritative && file != null
                    ? file.parent().child(path.substring(SCENARIO_IMAGE.length())) : null;
        }
        Files available = Gdx.files;
        if (available == null) return null;
        FileHandle file = available.internal(path);
        if (!path.startsWith(SHARED_IMAGE + "atlas")) return file;
        FileHandle atlas = available.internal("frontline/focus392/" + path.substring(SHARED_IMAGE.length()));
        return (authoritative && atlas.exists()) || !file.exists() ? atlas : file;
    }

    static Map<String, FocusTrees$Node> legacyNodes() {
        return legacy;
    }

    static Map<String, FocusTrees$Node> prepareLegacy(JsonValue root, Map<String, List<FocusTrees$Node>> trees) {
        JsonValue authored = root.get("legacyFocuses");
        if (authored == null) return indexLegacy(trees.get("__v147_generic"));
        if (!authored.isArray()) throw new IllegalArgumentException("legacyFocuses 必须为国策列表");

        Map<String, Object> definitions = Collections.singletonMap("__v147_generic", FocusSource399s.value(authored));
        Map<String, List<FocusTrees$Node>> parsed = new LinkedHashMap<>();
        FocusTrees.build399s(definitions, parsed);
        Map<String, FocusTrees$Node> nodes = indexLegacy(parsed.get("__v147_generic"));
        HashSet<String> seen = new HashSet<>();
        int row = 0;
        for (JsonValue entry = authored.child; entry != null; entry = entry.next) {
            String id = entry.isObject() ? entry.getString("id", null) : null;
            FocusTrees$Node node = nodes.get(id);
            if (node == null || !seen.add(id)) {
                throw new IllegalArgumentException("legacyFocuses[" + row + "] 国策无效或 ID 重复：" + id);
            }
            node.autoCol = entry.getInt("autoCol", node.autoCol);
            node.autoRow = entry.getInt("autoRow", node.autoRow);
            JsonValue result = entry.get("resultText");
            if (result != null) node.resultText = result.isNull() ? null : result.asString();
            row++;
        }
        return nodes;
    }

    private static Map<String, FocusTrees$Node> indexLegacy(List<FocusTrees$Node> definitions) {
        if (definitions == null || definitions.isEmpty()) return Collections.emptyMap();
        Map<String, FocusTrees$Node> nodes = new LinkedHashMap<>();
        for (FocusTrees$Node node : definitions) nodes.put(node.id, node);
        return nodes;
    }
}
