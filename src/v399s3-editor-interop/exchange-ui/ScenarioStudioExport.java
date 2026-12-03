package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class ScenarioStudioExport {
    private static final String FOCUS = "frontline/focuses/";
    private static final String SCENARIO_ICON = FOCUS + "scenario/";
    private static final String ATLAS = "frontline/focus392/";
    private static final String[] SHARED_MEDIA = {
        "gfx/events", "UI/events", "frontline/focuses", "frontline/focus392", "game/leaders", "game/leadersIMG"
    };

    private ScenarioStudioExport() {}

    static int write(FileHandle scenario, String directory, String tag, OutputStream target) throws IOException {
        if (!ScenarioIndex399s.isTag(tag) || !directory.startsWith("map/")
                || !directory.endsWith("/scenarios/")) {
            throw new IOException("无效的制作台剧本路径");
        }
        String map = directory.substring(4, directory.length() - "/scenarios/".length());
        requireName(map);
        requireName(tag);
        String root = "assets/" + directory + tag + "/";
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            if (scenario.type().name().equals("Local")) {
                requireLocalChild(scenario.parent(), scenario);
            }
            FileHandle[] entries = children(scenario);
            for (String name : new String[] {tag, tag + "_PD", tag + "_INFO.json"}) {
                FileHandle required = entry(entries, name);
                if (required == null || required.isDirectory()) {
                    throw new IOException("所选剧本缺少 " + name);
                }
            }
            FileHandle canonicalFocus = entry(entries, tag + "_FOCUSES.json");
            FileHandle legacyFocus = entry(entries, "focuses.json");
            if (canonicalFocus != null && legacyFocus != null
                    && (canonicalFocus.isDirectory() || legacyFocus.isDirectory()
                    || !Arrays.equals(canonicalFocus.readBytes(), legacyFocus.readBytes()))) {
                throw new IOException("制作台兼容路径 focuses.json 已存在且内容不同");
            }
            putDirectory(zip, root);
            copyChildren(zip, scenario, entries, root);
            if (canonicalFocus != null && legacyFocus == null) {
                if (canonicalFocus.isDirectory()) throw new IOException("剧本国策必须为文件");
                copyFile(zip, canonicalFocus, root + "focuses.json");
            }
            Map<String, FileHandle> compatibleMedia = new TreeMap<>();
            Set<String> missing = new HashSet<>();
            compatibleMedia(scenario, compatibleMedia);
            if (canonicalFocus != null && !canonicalFocus.isDirectory()) {
                JsonValue config = new JsonReader().parse(canonicalFocus.readString("UTF-8"));
                focusImages(scenario, config.get("trees"), compatibleMedia, missing);
                focusImages(scenario, config.get("legacyFocuses"), compatibleMedia, missing);
            }
            for (Map.Entry<String, FileHandle> media : compatibleMedia.entrySet()) {
                copyFile(zip, media.getValue(), "assets/" + media.getKey());
            }
            return missing.size();
        }
    }

    private static FileHandle entry(FileHandle[] children, String name) {
        for (FileHandle child : children) if (name.equals(child.name())) return child;
        return null;
    }

    private static FileHandle[] children(FileHandle directory) throws IOException {
        if (!directory.isDirectory()) throw new IOException("无法打开剧本目录 " + directory.path());
        FileHandle[] children = directory.list();
        Arrays.sort(children, (first, second) -> first.name().compareTo(second.name()));
        return children;
    }

    private static void copyChildren(ZipOutputStream zip, FileHandle parent, FileHandle[] children,
            String prefix) throws IOException {
        for (FileHandle child : children) {
            String name = child.name();
            requireName(name);
            requireLocalChild(parent, child);
            if (child.isDirectory()) {
                String directory = prefix + name + "/";
                putDirectory(zip, directory);
                copyChildren(zip, child, children(child), directory);
            } else {
                copyFile(zip, child, prefix + name);
            }
        }
    }

    private static void requireLocalChild(FileHandle parent, FileHandle child) throws IOException {
        if (parent.type().name().equals("Local")) {
            File expected = new File(parent.file().getCanonicalFile(), child.name());
            if (!expected.equals(child.file().getCanonicalFile())) {
                throw new IOException("剧本路径包含重定向 " + child.path());
            }
        }
    }

    private static void compatibleMedia(FileHandle scenario, Map<String, FileHandle> aliases) throws IOException {
        FileHandle studio = scenario.child("studio-assets");
        if (!studio.isDirectory()) return;
        for (String kind : SHARED_MEDIA) {
            FileHandle branch = studio.child(kind);
            if (branch.isDirectory()) collectMedia(branch, kind + "/", aliases);
        }
    }

    private static void collectMedia(FileHandle root, String prefix, Map<String, FileHandle> aliases)
            throws IOException {
        for (FileHandle child : children(root)) {
            requireName(child.name());
            requireLocalChild(root, child);
            String path = prefix + child.name();
            if (child.isDirectory()) {
                collectMedia(child, path + "/", aliases);
                continue;
            }
            addMedia(aliases, path, child);
        }
    }

    private static void focusImages(FileHandle scenario, JsonValue tree, Map<String, FileHandle> aliases,
            Set<String> missing) throws IOException {
        if (tree == null) return;
        for (JsonValue child = tree.child; child != null; child = child.next) {
            if (child.isString() && ("image".equals(child.name) || "icon".equals(child.name))) {
                focusImage(scenario, child.asString(), aliases, missing);
            } else if (child.isArray() || child.isObject()) {
                focusImages(scenario, child, aliases, missing);
            }
        }
    }

    private static void focusImage(FileHandle scenario, String reference, Map<String, FileHandle> aliases,
            Set<String> missing) throws IOException {
        FocusIcons399n icon = FocusIcons399n.parse(reference);
        if (icon == null) return;
        String path = icon.path;
        if (path.startsWith(SCENARIO_ICON)) {
            FileHandle image = scenario.child(path.substring(SCENARIO_ICON.length()));
            if (image.exists() && !image.isDirectory()) {
                addMedia(aliases, path, image);
            } else {
                missing.add(path);
            }
            return;
        }
        String atlas = path.startsWith(FOCUS + "atlas") ? ATLAS + path.substring(FOCUS.length()) : null;
        FileHandle image = aliases.get(path);
        if (image == null && atlas != null) image = aliases.get(atlas);
        if (image == null && atlas != null) {
            FileHandle bundled = Gdx.files.internal(atlas);
            if (bundled.exists() && !bundled.isDirectory()) image = bundled;
        }
        if (image == null) {
            FileHandle bundled = Gdx.files.internal(path);
            if (bundled.exists() && !bundled.isDirectory()) image = bundled;
        }
        if (image == null) {
            missing.add(path);
            return;
        }
        addMedia(aliases, path, image);
        if (atlas != null) addMedia(aliases, atlas, image);
    }

    private static void addMedia(Map<String, FileHandle> aliases, String path, FileHandle file) throws IOException {
        FileHandle prior = aliases.get(path);
        if (prior == null) {
            aliases.put(path, file);
        } else if ((prior.type() != file.type() || !prior.path().equals(file.path()))
                && !Arrays.equals(prior.readBytes(), file.readBytes())) {
            throw new IOException("制作台素材路径存在不同内容 " + path);
        }
    }

    private static void requireName(String name) throws IOException {
        if (name.isEmpty() || name.equals(".") || name.equals("..") || name.indexOf('/') >= 0
                || name.indexOf('\\') >= 0 || name.indexOf(0) >= 0) {
            throw new IOException("无效的剧本文件名 " + name);
        }
    }

    private static void putDirectory(ZipOutputStream zip, String name) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.closeEntry();
    }

    private static void copyFile(ZipOutputStream zip, FileHandle source, String name) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        try (InputStream input = source.read()) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = input.read(buffer)) != -1) zip.write(buffer, 0, count);
        }
        zip.closeEntry();
    }
}
