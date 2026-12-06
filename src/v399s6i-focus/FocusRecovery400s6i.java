package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

final class FocusRecovery400s6i {
    private static final String SHARED_FOCUS = "frontline/focuses.json";

    private FocusRecovery400s6i() {}

    static FileHandle resolveReadFile(FileHandle file) {
        if (file == null || !file.exists()) return file;
        if (file.type() == null || !"Local".equals(file.type().name())) return file;
        String path = file.path();
        if (path == null || !path.startsWith("map/") || !path.endsWith("_FOCUSES.json")) return file;
        Files gdxFiles = Gdx.files;
        if (gdxFiles == null) return file;
        FileHandle builtinScenario = gdxFiles.internal(path);
        if (builtinScenario == null || !builtinScenario.exists()) return file;
        FileHandle shared = gdxFiles.internal(SHARED_FOCUS);
        if (shared == null || !shared.exists()) return file;
        try {
            byte[] localBytes = file.readBytes();
            byte[] sharedBytes = shared.readBytes();
            if (Arrays.equals(localBytes, sharedBytes) || sameRootObject(localBytes, sharedBytes)) {
                logRecovery(path);
                return builtinScenario;
            }
        } catch (RuntimeException ignored) {
            return file;
        }
        return file;
    }

    private static boolean sameRootObject(byte[] localBytes, byte[] sharedBytes) {
        JsonValue localRoot = new JsonReader().parse(new String(localBytes, StandardCharsets.UTF_8));
        JsonValue sharedRoot = new JsonReader().parse(new String(sharedBytes, StandardCharsets.UTF_8));
        if (localRoot == null || !localRoot.isObject() || sharedRoot == null || !sharedRoot.isObject()) {
            return false;
        }
        return jsonEquals(localRoot, sharedRoot);
    }

    private static boolean jsonEquals(JsonValue a, JsonValue b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (a.type() != b.type()) return false;
        if (a.isObject()) {
            if (a.size != b.size) return false;
            for (JsonValue child = a.child; child != null; child = child.next) {
                if (!jsonEquals(child, b.get(child.name))) return false;
            }
            return true;
        }
        if (a.isArray()) {
            if (a.size != b.size) return false;
            JsonValue ac = a.child;
            JsonValue bc = b.child;
            while (ac != null && bc != null) {
                if (!jsonEquals(ac, bc)) return false;
                ac = ac.next;
                bc = bc.next;
            }
            return ac == null && bc == null;
        }
        if (a.isString()) return Objects.equals(a.asString(), b.asString());
        if (a.isBoolean()) return a.asBoolean() == b.asBoolean();
        if (a.isLong()) return a.asLong() == b.asLong();
        if (a.isDouble()) return Double.compare(a.asDouble(), b.asDouble()) == 0;
        if (a.isNull()) return true;
        return Objects.equals(a.asString(), b.asString());
    }

    private static void logRecovery(String path) {
        String message = "本地 " + path + " 与内置共享国策表相同，改读内置剧本国策";
        if (Gdx.app != null) {
            Gdx.app.log("ScenarioFocusAuthority", message);
        } else {
            System.err.println("[ScenarioFocusAuthority] " + message);
        }
    }
}
