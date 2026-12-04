package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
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
import java.util.UUID;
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

    static String apply(String directory, String tag, boolean internal, InputStream source) throws IOException {
        if (source == null || directory == null || !directory.startsWith("map/")
                || !directory.endsWith("/scenarios/") || !ScenarioIndex399s.isTag(tag)
                || !safePath(tag) || tag.indexOf('/') >= 0) {
            throw invalid("未选中有效的剧本");
        }
        String map = directory.substring(4, directory.length() - "/scenarios/".length());
        if (!safePath(map) || map.indexOf('/') >= 0) throw invalid("无效的地图目录 " + directory);
        File temporary = Gdx.files.local("temp/scenario-studio/" + UUID.randomUUID()).file().getCanonicalFile();
        DirectorySync399s.mkdirs(temporary);
        Map<String, Part> archive = new LinkedHashMap<>();
        try {
            read(source, temporary, archive);
            Part descriptor = archive.get(BASELINE);
            JsonValue manifest = descriptor == null ? null : json(descriptor.file);
            String targetTag = importTag(manifest, map, tag);
            boolean copying = !tag.equals(targetTag);
            String mode = manifest == null ? null : string(manifest.get("mode"));
            if (copying && "new".equals(mode)) {
                JsonValue files = manifest.get("files");
                if (archive.size() != 1 || files == null || !files.isObject() || files.size != 0) {
                    throw invalid("新建空白剧本包应仅含初始化说明");
                }
                ScenarioGeneration399s.importNew(directory, tag, targetTag, internal,
                        (stage, template) -> ScenarioStudioNew.create(stage, template, tag, targetTag, manifest.get("scenario")));
            } else if ("new-edited".equals(mode)) {
                Map<String, Part> parts = targetParts(archive, map, targetTag);
                boolean stampLayout = checkNewFiles(manifest, targetTag, parts);
                ScenarioGeneration399s.importNew(directory, tag, targetTag, internal, (stage, template) -> {
                    if (stampLayout) checkTemplate(template, tag, manifest.get("scenario").get("template"));
                    ScenarioStudioNew.create(stage, template, tag, targetTag, manifest.get("scenario"));
                    applyToStage(stage, map, targetTag, manifest, parts, false, true, stampLayout);
                });
            } else {
                Map<String, Part> parts = targetParts(archive, map, targetTag);
                if (copying) {
                    ScenarioGeneration399s.importCopy(directory, tag, targetTag, internal,
                            stage -> applyToStage(stage, map, targetTag, manifest, parts, true, false, false));
                } else {
                    ScenarioGeneration399s.importSelected(directory, tag, internal,
                            stage -> applyToStage(stage, map, tag, manifest, parts, false, false, false));
                }
            }
            ScenarioStudioMedia.changed();
            return targetTag;
        } finally {
            for (Part part : archive.values()) part.file.delete();
            temporary.delete();
        }
    }

    private static String importTag(JsonValue manifest, String map, String selected) throws IOException {
        if (manifest == null) return selected;
        JsonValue version = manifest.get("version");
        if (version == null || !version.isLong()) throw invalid("修改包缺少有效的协议版本");
        if (version.asLong() == 1) return selected;
        String target = string(manifest.get("tag"));
        String mode = string(manifest.get("mode"));
        if (version.asLong() != 2 || !("copy".equals(mode) || "new".equals(mode) || "new-edited".equals(mode))
                || !map.equals(string(manifest.get("map"))) || !selected.equals(string(manifest.get("sourceTag")))
                || target == null || selected.equals(target) || !ScenarioIndex399s.isTag(target)
                || !safePath(target) || target.indexOf('/') >= 0) {
            throw invalid("新剧本包与当前所选地图模板或新剧本标签不符");
        }
        return target;
    }

    private static String string(JsonValue value) {
        return value != null && value.isString() ? value.asString() : null;
    }

    private static Map<String, Part> targetParts(Map<String, Part> archive, String map, String tag)
            throws IOException {
        Map<String, Part> parts = new LinkedHashMap<>();
        String prefix = "assets/map/" + map + "/scenarios/" + tag + "/";
        for (Part part : archive.values()) {
            String target = target(part.archivePath, prefix, tag);
            if (parts.containsKey(target)) throw invalid("同一剧本文件存在多个改件 " + part.archivePath);
            parts.put(target, new Part(part.archivePath, target, part.file));
        }
        return parts;
    }

    private static void applyToStage(File stage, String map, String tag, JsonValue baseline,
                                     Map<String, Part> parts, boolean copying, boolean fresh, boolean stampLayout)
            throws IOException {
        try {
            if (parts.isEmpty() || (!copying && parts.size() == 1 && parts.containsKey(BASELINE))) {
                throw invalid("修改包没有剧本改件");
            }
            if (baseline != null && !fresh) checkBaseline(baseline, map, tag, stage, parts, copying);
            Part focus = parts.get(tag + "_FOCUSES.json");
            if (focus != null) validateFocus(json(focus.file));
            boolean updateFocusMirror = focus != null && sameFocusMirror(stage, focus.target);
            for (Part part : parts.values()) {
                if (part.target.endsWith(".json") && !part.target.equals(BASELINE)) {
                    JsonValue document = jsonValue(part.file);
                    if (!document.isObject() && !document.isArray()) throw invalid("修改件 JSON 必须为对象或数组 " + part.archivePath);
                }
                if (part.target.startsWith(MEDIA + "game/leaders/")) {
                    Leader_GameData leader = ScenarioStudioData.decode(part.file, Leader_GameData.class);
                    if (leader.getLeaderOfCiv() == null) throw invalid("人物档案缺少人物 " + part.archivePath);
                }
            }
            ScenarioStudioData.Validation validation = ScenarioStudioData.validate(stage, tag, parts,
                    baseline == null ? null : baseline.get("countrySlots"), fresh, stampLayout);
            for (Part part : parts.values()) {
                if (stampLayout && part.target.equals(tag)) writeStampedMain(stage, part, validation.stampedMain);
                else if (!part.target.equals(BASELINE)) write(stage, part);
            }
            if (updateFocusMirror) copyFocusMirror(stage, focus.target);
            if (validation.events >= 0 || validation.civs >= 0) updateCounts(stage, tag, validation);
        } catch (RuntimeException failure) {
            throw new IOException("无法导入工作台修改 · " + failure.getMessage(), failure);
        }
    }

    private static boolean sameFocusMirror(File stage, String name) throws IOException {
        File canonical = child(stage, name);
        File mirror = child(stage, "focuses.json");
        return canonical.isFile() && mirror.isFile() && canonical.length() == mirror.length()
                && digest(canonical).equals(digest(mirror));
    }

    private static void copyFocusMirror(File stage, String name) throws IOException {
        File copy = File.createTempFile("focus-mirror-", ".tmp", stage);
        try {
            try (InputStream in = new FileInputStream(child(stage, name));
                 FileOutputStream out = new FileOutputStream(copy)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int length;
                while ((length = in.read(buffer)) != -1) out.write(buffer, 0, length);
                out.getFD().sync();
            }
            write(stage, new Part("focuses.json", "focuses.json", copy));
        } finally {
            copy.delete();
        }
    }

    static boolean replaceReviewedFocus(File replacement, File destination, String original) throws IOException {
        if (!ScenarioFocusAuthority.authoritative()) return replacement.renameTo(destination);
        FileHandle selected = ScenarioFocusAuthority.editableFile();
        if (selected == null || !selected.file().getCanonicalFile().equals(destination.getCanonicalFile())) {
            throw invalid("剧本国策来源已变化，请重新打开局势审阅");
        }
        String path = selected.path();
        String name = selected.name();
        String suffix = "_FOCUSES.json";
        if (!name.endsWith(suffix)) throw invalid("不是剧本国策文件 " + path);
        String tag = name.substring(0, name.length() - suffix.length());
        String relative = tag + "/" + name;
        if (!ScenarioIndex399s.isTag(tag) || !path.startsWith("map/") || !path.endsWith("/scenarios/" + relative)) {
            throw invalid("无效的剧本国策路径 " + path);
        }
        String directory = path.substring(0, path.length() - relative.length());
        byte[] updated = new FileHandle(replacement).readBytes();
        // The editor creates this temporary file beside the live source. Remove it before cloning the tree.
        if (!replacement.delete()) throw invalid("无法清理局势审阅临时文件");
        ScenarioGeneration399s.importSelected(directory, tag, false, stage -> {
            File canonical = child(stage, name);
            if (!canonical.isFile() || !new FileHandle(canonical).readString("UTF-8").equals(original)) {
                throw invalid("国策文件已变化，请重新检查");
            }
            boolean updateMirror = sameFocusMirror(stage, name);
            File staged = File.createTempFile("review-focus-", ".tmp", stage);
            try {
                try (FileOutputStream out = new FileOutputStream(staged)) {
                    out.write(updated);
                    out.getFD().sync();
                }
                write(stage, new Part(name, name, staged));
                if (updateMirror) copyFocusMirror(stage, name);
            } finally {
                staged.delete();
            }
        });
        return true;
    }

    private static boolean checkNewFiles(JsonValue manifest, String tag, Map<String, Part> parts) throws IOException {
        JsonValue files = manifest.get("files");
        JsonValue metadata = manifest.get("scenario");
        if (!parts.containsKey(tag) || !parts.containsKey(tag + "_PD") || files == null || !files.isObject()
                || files.size != parts.size() - 1 || metadata == null || !metadata.isObject()
                || metadata.get("provinces") == null || !metadata.get("provinces").isLong()) {
            throw invalid("已编辑的空白剧本需要模板、省份数量、主档、归属表和完整改件校验");
        }
        String layout = string(metadata.get("layout"));
        JsonValue template = metadata.get("template");
        boolean legacy = metadata.get("layout") == null;
        if (legacy ? template == null || !template.isObject() || !isDigest(template.get("main"))
                || !isDigest(template.get("owners")) : layout == null || !layout.matches("[^:|]+:[1-9][0-9]{0,7}:shape-[0-9a-f]{1,16}")) {
            throw invalid("空白剧本需要有效的地图布局，或旧模板的主档和省份归属校验");
        }
        Map<String, Part> remaining = new LinkedHashMap<>();
        for (Part part : parts.values()) if (!BASELINE.equals(part.target)) remaining.put(part.archivePath, part);
        for (JsonValue entry = files.child; entry != null; entry = entry.next) {
            Part part = remaining.remove(entry.name);
            if (part == null || !isDigest(entry)) {
                throw invalid("空白剧本改件校验格式无效 " + entry.name);
            }
            if (!digest(part.file).equals(entry.asString())) throw invalid("空白剧本改件校验不符 " + entry.name);
        }
        return legacy;
    }

    private static boolean isDigest(JsonValue value) {
        return value != null && value.isString() && value.asString().matches("[a-f0-9]{64}");
    }

    private static void checkTemplate(FileHandle template, String tag, JsonValue identity) throws IOException {
        for (String name : new String[]{tag, tag + "_PD"}) {
            FileHandle part = template.child(name);
            if (part.type().name().equals("Local")) {
                if (!ScenarioIndex399s.localExists(part)) throw invalid("所选旧模板缺少 " + name);
                part = new FileHandle(ScenarioIndex399s.readableLocalFile(part));
            }
            if (!part.exists() || part.isDirectory()) throw invalid("所选旧模板缺少 " + name);
            String expected = identity.getString(name.equals(tag) ? "main" : "owners");
            if (!digest(part.read()).equals(expected)) throw invalid("所选旧模板的原始校验不符 " + name);
        }
    }

    private static void writeStampedMain(File stage, Part part, Scenario_GameData main) throws IOException {
        File encoded = File.createTempFile("studio-main-", ".part", stage.getParentFile());
        try {
            try (UTF8ObjectOutputStream output = new UTF8ObjectOutputStream(new FileOutputStream(encoded))) {
                output.writeObject(main);
            }
            write(stage, new Part(part.archivePath, part.target, encoded));
        } finally {
            encoded.delete();
        }
    }

    private static void read(InputStream source, File work, Map<String, Part> parts)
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
                File temporary = File.createTempFile("studio-", ".part", work);
                parts.put(path, new Part(path, path, temporary));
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
            if (name.equals(tag) || name.equals(tag + "_PD") || name.equals(tag + "_C") || name.equals(tag + "_A")
                    || name.equals(tag + "_D") || name.equals(tag + "_W") || name.equals(tag + "_HRE")
                    || name.equals(tag + "_Zetvl") || name.equals(tag + "_PB") || name.equals(tag + "_INFO.json")
                    || name.equals(tag + "_FOCUSES.json") || name.equals(tag + "_PROVINCES.json")
                    || name.equals(tag + "_RAIL.json") || name.equals(tag + "_CONTENT.json")
                    || name.equals(tag + "_COMMANDERS.json") || name.equals(tag + "_BOOKMARK.json")
                    || name.equals(tag + "_NAVY.json") || name.equals(tag + "_ECONOMY.json")
                    || name.equals(tag + "_RESEARCH.json") || name.equals(tag + "_RULES.json") || name.equals(tag + "_COMPAT.json")
                    || name.startsWith("events/" + tag + "_") && name.endsWith(".json") && name.indexOf('/', 7) == -1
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
                                      Map<String, Part> parts, boolean copying) throws IOException {
        JsonValue version = baseline.get("version");
        JsonValue targetMap = baseline.get("map");
        JsonValue targetTag = baseline.get("tag");
        JsonValue files = baseline.get("files");
        if (!baseline.isObject() || version == null || !version.isLong() || version.asLong() != (copying ? 2 : 1)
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
            String eventPrefix = "events/" + tag;
            boolean legacyEventCopy = copying && original == null && part.target.startsWith(eventPrefix + "_")
                    && ScenarioGeneration399s.editableEventSidecar(part.target.substring(eventPrefix.length()));
            if (!java.util.Objects.equals(existing, original)
                    && (copying && !legacyEventCopy || !java.util.Objects.equals(existing, digest(part.file)))) {
                if (legacyEventCopy) {
                    throw invalid("旧副本包缺少原稿校验，事件文件与来源不同 " + part.target
                            + "，请在新版制作台重新打开原稿并合并修改");
                }
                throw invalid("剧本文件自导出后已改变 " + part.target + "，请重新导出后合并修改");
            }
        }
        if ((copying || baseline.get("countrySlots") != null) && seen.size() != byPath.size()) {
            throw invalid("修改包的改件缺少来源校验值");
        }
    }

    private static JsonValue json(File file) throws IOException {
        JsonValue value = jsonValue(file);
        if (!value.isObject()) throw invalid("JSON 根节点必须为对象");
        return value;
    }

    private static JsonValue jsonValue(File file) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            JsonValue value = new JsonReader().parse(reader);
            if (value == null) throw invalid("JSON 缺少根节点");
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

    private static void updateCounts(File stage, String tag, ScenarioStudioData.Validation validation) throws IOException {
        String name = tag + "_INFO.json";
        JsonValue metadata = json(child(stage, name));
        JsonValue list = metadata.get("Data_Scenario_Info");
        JsonValue first = list != null && list.isArray() ? list.child : null;
        if (first == null || !first.isObject()) throw invalid("剧本 _INFO 缺少有效标题记录");
        boolean changed = setCount(first, "iEventSize", validation.events);
        changed |= setCount(first, "Civs", validation.civs);
        if (!changed) return;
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

    private static boolean setCount(JsonValue record, String key, int value) {
        if (value < 0) return false;
        JsonValue count = record.get(key);
        if (count != null && count.isLong() && count.asLong() == value) return false;
        if (count == null) record.addChild(key, new JsonValue((long) value));
        else count.set(value, String.valueOf(value));
        return true;
    }

    private static String digest(File file) throws IOException {
        return digest(new FileInputStream(file));
    }

    private static String digest(InputStream input) throws IOException {
        MessageDigest hash;
        try {
            hash = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IOException(failure);
        }
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream in = input) {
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
