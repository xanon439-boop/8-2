package age.of.civilizations2.jakowski.lukasz;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

final class FocusImportGuard400s6i {
    private static final String LEGACY_FOCUS = "assets/frontline/focuses.json";

    private FocusImportGuard400s6i() {}

    static Map filterArchive(Map archive, String map, String tag) {
        if (archive == null || map == null || tag == null) return archive;
        String prefix = "assets/map/" + map + "/scenarios/" + tag + "/";
        String canonical = prefix + tag + "_FOCUSES.json";
        String mirror = prefix + "focuses.json";
        boolean hasCanonical = archive.containsKey(canonical);
        boolean hasMirror = archive.containsKey(mirror);
        boolean skipLegacy = (hasCanonical || hasMirror) && archive.containsKey(LEGACY_FOCUS);
        boolean skipMirror = hasCanonical && hasMirror
                && samePartBytes(archive.get(canonical), archive.get(mirror));
        if (!skipLegacy && !skipMirror) return archive;
        Map filtered = new LinkedHashMap();
        for (Object entryObj : archive.entrySet()) {
            Map.Entry entry = (Map.Entry) entryObj;
            Object key = entry.getKey();
            if (skipLegacy && LEGACY_FOCUS.equals(key)) continue;
            if (skipMirror && mirror.equals(key)) continue;
            filtered.put(key, entry.getValue());
        }
        return filtered;
    }

    private static boolean samePartBytes(Object a, Object b) {
        if (!(a instanceof ScenarioStudioImport$Part) || !(b instanceof ScenarioStudioImport$Part)) return false;
        try {
            byte[] left = readAll(((ScenarioStudioImport$Part) a).file);
            byte[] right = readAll(((ScenarioStudioImport$Part) b).file);
            return Arrays.equals(left, right);
        } catch (IOException | RuntimeException ignored) {
            return false;
        }
    }

    private static byte[] readAll(File file) throws IOException {
        InputStream input = new FileInputStream(file);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) >= 0) output.write(buffer, 0, count);
            return output.toByteArray();
        } finally {
            input.close();
        }
    }

    static void dropLegacyFocusIfScenarioHasOwn(File stage, String tag, Map parts) throws IOException {
        if (stage == null || tag == null || parts == null) return;
        String focusName = tag + "_FOCUSES.json";
        Object raw = parts.get(focusName);
        if (!(raw instanceof ScenarioStudioImport$Part)) return;
        ScenarioStudioImport$Part part = (ScenarioStudioImport$Part) raw;
        if (!LEGACY_FOCUS.equals(part.archivePath)) return;
        File canonical = ScenarioStudioImport.child(stage, focusName);
        File mirror = ScenarioStudioImport.child(stage, "focuses.json");
        if (canonical.isFile() || mirror.isFile()) {
            parts.remove(focusName);
        }
    }

    static boolean isIgnoredBaselineEntry(String name, String tag) {
        if (name == null) return false;
        if (LEGACY_FOCUS.equals(name)) return true;
        if (tag == null) return false;
        return name.startsWith("assets/map/") && name.endsWith("/scenarios/" + tag + "/focuses.json");
    }
}
