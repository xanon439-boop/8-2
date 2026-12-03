package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter$OutputType;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class ScenarioStudioImport {
    private static final String LEGACY_FOCUS = "assets/frontline/focuses.json";
    private static final String BASELINE = "studio-base.json";
    private static final String MEDIA = "studio-assets/";
    private static final long ENTRY_LIMIT = 64L * 1024 * 1024;
    private static final long TOTAL_LIMIT = 160L * 1024 * 1024;
    private static final int MAX_ENTRIES = 4096;
    private static final int BUFFER_SIZE = 32768;

    private ScenarioStudioImport() {}

    static void apply(String directory, String tag, boolean internal, InputStream source) throws IOException {
        if (source == null || directory == null || !directory.startsWith("map/")
                || !directory.endsWith("/scenarios/") || !ScenarioIndex399s.isTag(tag)
                || !safePath(tag) || tag.indexOf('/') >= 0) {
            throw invalid("未选中有效的剧本");
        }
        String map = directory.substring(4, directory.length() - "/scenarios/".length());
        if (!safePath(map) || map.indexOf('/') >= 0) throw invalid("无效的地图目录 " + directory);
        ScenarioGeneration399s.importSelected(directory, tag, internal,
                stage -> applyToStage(stage, map, tag, source));
        ScenarioStudioMedia.changed();
    }

    private static void applyToStage(File stage, String map, String tag, InputStream source) throws IOException {
        Map<String, Part> parts = new LinkedHashMap<>();
        try {
            read(source, stage.getParentFile(), "assets/map/" + map + "/scenarios/" + tag + "/", tag, parts);
            if (parts.isEmpty() || (parts.size() == 1 && parts.containsKey(BASELINE))) {
                throw invalid("修改包没有剧本改件");
            }
            Part baseline = parts.get(BASELINE);
            if (baseline != null) checkBaseline(json(baseline.file), map, tag, stage, parts);
            Part focus = parts.get(tag + "_FOCUSES.json");
            if (focus != null) validateFocus(json(focus.file));
            for (Part part : parts.values()) {
                if (part.target.startsWith(MEDIA + "game/leaders/")) {
                    Leader_GameData leader = ScenarioStudioData.decode(part.file, Leader_GameData.class);
                    if (leader.getLeaderOfCiv() == null) throw invalid("人物档案缺少人物 " + part.archivePath);
                }
            }
            int events = ScenarioStudioData.validate(stage, tag, parts);
            if (events >= 0) updateEventCount(stage, tag, events);
            for (Part part : parts.values()) {
                if (!part.target.equals(BASELINE)) write(stage, part);
            }
        } catch (RuntimeException failure) {
            throw new IOException("无法导入工作台修改 · " + failure.getMessage(), failure);
        } finally {
            for (Part part : parts.values()) part.file.delete();
        }
    }

    private static void read(InputStream source, File work, String prefix, String tag, Map<String, Part> parts)
            throws IOException {
        Set<String> paths = new HashSet<>();
        long total = 0;
        byte[] buffer = new byte[BUFFER_SIZE];
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(source))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String path = entry.getName();
                String normalized = entry.isDirectory() ? path.substring(0, path.length() - 1) : path;
                if (!safePath(normalized) || !paths.add(normalized) || paths.size() > MAX_ENTRIES) {
                    throw invalid("无效、重复或过多的 ZIP 路径 " + path);
                }
                if (entry.isDirectory()) {
                    if (zip.read() != -1) throw invalid("无效的 ZIP 目录 " + path);
                    zip.closeEntry();
                    continue;
                }
                String target = target(path, prefix, tag);
                if (parts.containsKey(target)) throw invalid("同一剧本文件存在多个改件 " + path);
                File temporary = File.createTempFile("studio-", ".part", work);
                Part part = new Part(path, target, temporary);
                parts.put(target, part);
                long size = 0;
                try (FileOutputStream out = new FileOutputStream(temporary)) {
                    int length;
                    while ((length = zip.read(buffer)) != -1) {
                        size += length;
                        total += length;
                        if (size > ENTRY_LIMIT || total > TOTAL_LIMIT) throw invalid("修改包展开过大 " + path);
                        out.write(buffer, 0, length);
                    }
                    out.flush();
                    out.getFD().sync();
                }
                if (size == 0) throw invalid("修改文件为空 " + path);
                zip.closeEntry();
            }
        }
    }

    private static String target(String path, String prefix, String tag) throws IOException {
        if (path.equals(BASELINE)) return BASELINE;
        if (path.equals(LEGACY_FOCUS)) return tag + "_FOCUSES.json";
        if (path.startsWith(prefix)) {
            String name = path.substring(prefix.length());
            if (name.equals("focuses.json")) return tag + "_FOCUSES.json";
            if (name.equals(tag) || name.equals(tag + "_PD") || name.equals(tag + "_C")
                    || name.equals(tag + "_A") || name.equals(tag + "_FOCUSES.json")
                    || name.equals("events/" + tag + "_E")) return name;
            if (picture(name)) return name;
            if (name.startsWith(MEDIA + "game/leaders/")
                    && name.indexOf('/', (MEDIA + "game/leaders/").length()) < 0) return name;
            throw invalid("不支持的剧本改件 " + path);
        }
        if (path.startsWith("assets/map/")) throw invalid("修改包和所选地图或剧本不一致 " + path);

        if (path.startsWith("assets/frontline/focuses/scenario/") && picture(path)) {
            return path.substring("assets/frontline/focuses/scenario/".length());
        }
        if (path.startsWith("assets/game/leaders/")
                && path.indexOf('/', "assets/game/leaders/".length()) < 0) {
            return MEDIA + path.substring("assets/".length());
        }
        if ((path.startsWith("assets/frontline/focuses/") || path.startsWith("assets/frontline/focus392/")
                || path.startsWith("assets/game/leadersIMG/")
                || path.startsWith("assets/gfx/events/") || path.startsWith("assets/UI/events/")) && picture(path)) {
            return MEDIA + path.substring("assets/".length());
        }
        throw invalid("不支持的修改包路径 " + path);
    }

    private static boolean picture(String path) {
        if (path.lastIndexOf('.') <= path.lastIndexOf('/')) return false;
        String extension = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return extension.equals("png") || extension.equals("jpg") || extension.equals("jpeg")
                || extension.equals("bmp") || extension.equals("gif") || extension.equals("webp");
    }

    private static boolean safePath(String path) {
        if (path.isEmpty() || path.length() > 1024) return false;
        for (String part : path.split("/", -1)) {
            if (part.isEmpty() || part.length() > 255 || part.equals(".") || part.equals("..")
                    || part.indexOf('\\') >= 0 || part.indexOf(':') >= 0) return false;
            for (int index = 0; index < part.length(); index++) {
                if (Character.isISOControl(part.charAt(index))) return false;
            }
        }
        return true;
    }

    private static void checkBaseline(JsonValue baseline, String map, String tag, File stage,
                                      Map<String, Part> parts) throws IOException {
        JsonValue version = baseline.get("version");
        JsonValue targetMap = baseline.get("map");
        JsonValue targetTag = baseline.get("tag");
        JsonValue files = baseline.get("files");
        if (!baseline.isObject() || version == null || !version.isLong() || version.asLong() != 1
                || targetMap == null || !targetMap.isString() || !map.equals(targetMap.asString())
                || targetTag == null || !targetTag.isString() || !tag.equals(targetTag.asString())
                || files == null || !files.isObject()) {
            throw invalid("修改包的来源记录无效或不属于所选剧本");
        }
        Map<String, Part> byPath = new LinkedHashMap<>();
        for (Part part : parts.values()) {
            if (!part.target.equals(BASELINE)) byPath.put(part.archivePath, part);
        }
        Set<String> seen = new HashSet<>();
        for (JsonValue entry = files.child; entry != null; entry = entry.next) {
            Part part = byPath.get(entry.name);
            if (part == null || !seen.add(entry.name)
                    || !(entry.isNull() || entry.isString() && entry.asString().matches("[a-f0-9]{64}"))) {
                throw invalid("修改包的原始校验值无效 " + entry.name);
            }
            File current = child(stage, part.target);
            if (current.exists() && !current.isFile()) throw invalid("目标不是文件 " + part.target);
            String existing = current.isFile() ? digest(current) : null;
            String original = entry.isNull() ? null : entry.asString();
            if (!java.util.Objects.equals(existing, original) && !java.util.Objects.equals(existing, digest(part.file))) {
                throw invalid("剧本文件自导出后已改变 " + part.target + "，请重新导出后合并修改");
            }
        }
    }

    private static JsonValue json(File file) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonValue value = new JsonReader().parse(reader);
            if (value == null || !value.isObject()) throw invalid("JSON 根节点必须为对象");
            return value;
        } catch (RuntimeException failure) {
            throw new IOException("修改包 JSON 无法读取 · " + failure.getMessage(), failure);
        }
    }

    private static void validateFocus(JsonValue focus) throws IOException {
        JsonValue trees = focus.get("trees");
        if (trees == null || !trees.isObject()) throw invalid("国策文件缺少 trees 对象");
        Map<String, Object> definitions = new LinkedHashMap<>();
        Map<String, List<FocusTrees$Node>> parsed = new LinkedHashMap<>();
        for (JsonValue tree = trees.child; tree != null; tree = tree.next) {
            String country = tree.name == null ? "" : tree.name.trim().toLowerCase(Locale.ROOT);
            if (country.isEmpty() || definitions.containsKey(country) || !tree.isArray()) {
                throw invalid("国策树无效或重复 " + tree.name);
            }
            Set<String> ids = new HashSet<>();
            for (JsonValue node = tree.child; node != null; node = node.next) {
                JsonValue id = node.isObject() ? node.get("id") : null;
                if (id == null || !id.isString() || id.asString().trim().isEmpty() || !ids.add(id.asString())) {
                    throw invalid("国策树含有无效或重复的国策 " + tree.name);
                }
            }
            definitions.put(country, FocusSource399s.value(tree));
        }
        FocusTrees.build399s(definitions, parsed);
        ScenarioFocusAuthority.prepareLegacy(focus, parsed);
    }

    private static void updateEventCount(File stage, String tag, int events) throws IOException {
        String name = tag + "_INFO.json";
        JsonValue metadata = json(child(stage, name));
        JsonValue list = metadata.get("Data_Scenario_Info");
        JsonValue first = list != null && list.isArray() ? list.child : null;
        if (first == null || !first.isObject()) throw invalid("剧本 _INFO 缺少有效标题记录");
        JsonValue count = first.get("iEventSize");
        if (count != null && count.isLong() && count.asLong() == events) return;
        if (count == null) first.addChild("iEventSize", new JsonValue((long) events));
        else count.set(events, String.valueOf(events));
        File temporary = File.createTempFile("studio-info-", ".part", stage.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(temporary)) {
                out.write(metadata.prettyPrint(JsonWriter$OutputType.json, 0).getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.getFD().sync();
            }
            write(stage, new Part(name, name, temporary));
        } finally {
            temporary.delete();
        }
    }

    private static String digest(File file) throws IOException {
        MessageDigest hash;
        try {
            hash = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IOException(failure);
        }
        byte[] buffer = new byte[BUFFER_SIZE];
        try (FileInputStream in = new FileInputStream(file)) {
            int length;
            while ((length = in.read(buffer)) != -1) hash.update(buffer, 0, length);
        }
        byte[] sum = hash.digest();
        StringBuilder hex = new StringBuilder(sum.length * 2);
        for (byte value : sum) {
            hex.append(Character.forDigit((value & 0xff) >>> 4, 16));
            hex.append(Character.forDigit(value & 15, 16));
        }
        return hex.toString();
    }

    private static void write(File stage, Part part) throws IOException {
        File destination = child(stage, part.target);
        DirectorySync399s.mkdirs(destination.getParentFile());
        if (destination.exists() && !destination.isFile()) throw invalid("目标不是文件 " + part.target);
        if (!part.file.renameTo(destination)) throw invalid("无法落盘 " + part.target);
        DirectorySync399s.sync(destination.getParentFile());
    }

    static File child(File stage, String path) throws IOException {
        File child = new File(stage, path);
        if (!child.equals(child.getCanonicalFile())) throw invalid("剧本路径包含重定向 " + path);
        return child;
    }

    static IOException invalid(String message) {
        return new IOException("工作台导入 · " + message);
    }

    static final class Part {
        final String archivePath;
        final String target;
        final File file;

        Part(String archivePath, String target, File file) {
            this.archivePath = archivePath;
            this.target = target;
            this.file = file;
        }
    }
}
