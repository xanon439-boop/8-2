package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonValue$ValueType;
import com.badlogic.gdx.utils.JsonWriter$OutputType;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

final class GlobalStudioInstall {
    private static final String MANIFEST = "studio-global-install.json";
    private static final String WORK = ".studio-global-install";
    private static final String CUSTOM_CIV = "game/civilizations_editor/";
    private static final String CUSTOM_INDEX = CUSTOM_CIV + "Age_of_Civilizations";
    private static final long MAX_MANIFEST = 16L * 1024 * 1024;
    private static final long MAX_ASSET = 256L * 1024 * 1024;
    private static final int MAX_ENTRIES = 12000;
    private static final int MAX_HISTORY = 96;
    private static final Set<String> GAME_FOLDERS = new HashSet<>(Arrays.asList(
            "civilizations_editor", "civilizations", "flags", "flagsH", "leaders", "leadersIMG",
            "pallets_of_civs_colors"));
    private static volatile boolean active;

    private GlobalStudioInstall() {}

    static void startup() {
        Files files = Gdx.files;
        if (files == null) return;
        try {
            active = install(files);
        } catch (IOException | RuntimeException failure) {
            active = false;
            String message = "制作台全局资源未能同步 · " + failure.getMessage();
            if (Gdx.app != null) Gdx.app.error("GlobalStudioInstall", message, failure);
            LinkHandler links = AoCGame.mLinkHandler;
            if (links != null) links.toast(message);
            if (files.local(WORK + "/pending/journal.json").file().exists()) {
                throw new IllegalStateException("全局资源恢复尚未完成", failure);
            }
        }
    }

    static FileHandle customCivilization(Files files, String path) {
        FileHandle local = files.local(path);
        return active && path.startsWith(CUSTOM_CIV) && !local.exists() ? files.internal(path) : local;
    }

    static synchronized boolean install(Files files) throws IOException {
        FileHandle manifest = files.internal(MANIFEST);
        File root = files.local(MANIFEST).file().getAbsoluteFile().getParentFile().getCanonicalFile();
        File work = child(root, WORK);
        File pending = child(work, "pending");
        File finished = child(work, "finished");
        boolean packaged = manifest.exists();
        if (!packaged && !pending.exists() && !finished.exists()) return false;

        DirectorySync399s.mkdirs(work);
        File lockFile = child(work, "install.lock");
        try (RandomAccessFile lock = new RandomAccessFile(lockFile, "rw");
             FileLock acquired = lock.getChannel().tryLock()) {
            if (acquired == null) throw fail("另一项资源更新正在进行");
            removeTree(finished);
            recover(root, pending, finished);
            if (packaged) prepare(files, root, pending, finished, read(manifest));
        }
        return packaged;
    }

    private static void prepare(Files files, File root, File pending, File finished, List<Change> manifest)
            throws IOException {
        List<Change> effective = new ArrayList<>();
        byte[] mergedIndex = null;
        for (Change change : manifest) {
            File target = child(root, change.path);
            checkParents(root, target);
            String present = fileHash(target);
            FileHandle asset = files.internal(change.path);
            if (change.after == null) {
                if (asset.exists()) throw fail("安装包仍含拟删除资源 " + change.path);
            } else if (!asset.exists() || asset.isDirectory() || !change.after.equals(hash(asset.read(), null))) {
                throw fail("安装包资源校验不符 " + change.path);
            }
            if (Objects.equals(present, change.after)) continue;
            if (present == null && !change.path.startsWith(CUSTOM_CIV)) continue;
            String next = change.after;
            if (present != null && !present.equals(change.before) && !change.previous.contains(present)) {
                if (!CUSTOM_INDEX.equals(change.path) || next == null) {
                    throw fail("本地已有自行修改的版本，已保留原文件 " + change.path);
                }
                mergedIndex = mergeCivIndex(files, root, manifest, target, asset);
                next = hash(new ByteArrayInputStream(mergedIndex), null);
            }
            if (!Objects.equals(present, next)) effective.add(new Change(change.path, present, next, new HashSet<String>()));
        }
        if (effective.isEmpty()) return;

        if (!pending.mkdir()) throw fail("无法创建资源暂存目录");
        DirectorySync399s.sync(pending.getParentFile());
        boolean ready = false;
        try {
            for (int index = 0; index < effective.size(); index++) {
                Change change = effective.get(index);
                if (change.after != null) {
                    InputStream contents = CUSTOM_INDEX.equals(change.path) && mergedIndex != null
                            ? new ByteArrayInputStream(mergedIndex) : files.internal(change.path).read();
                    String copied = hash(contents, part(pending, index, "next"));
                    if (!change.after.equals(copied)) throw fail("暂存文件校验不符 " + change.path);
                }
            }
            File journal = child(pending, "journal.json");
            File prepared = child(pending, "journal.tmp");
            try (FileOutputStream output = new FileOutputStream(prepared)) {
                output.write(encode(effective));
                output.getFD().sync();
            }
            move(prepared, journal);
            ready = true;
            recover(root, pending, finished);
        } finally {
            if (!ready && !child(pending, "journal.json").exists()) removeTree(pending);
        }
    }

    private static byte[] mergeCivIndex(Files files, File root, List<Change> manifest,
                                        File local, FileHandle packaged) throws IOException {
        FileHandle localIndex = new FileHandle(local);
        if (localIndex.length() > MAX_MANIFEST || packaged.length() > MAX_MANIFEST) throw fail("自定义文明索引过大");
        String original = localIndex.readString("UTF-8");
        Set<String> existing = civilizationTags(original);
        Set<String> bundled = civilizationTags(packaged.readString("UTF-8"));
        Set<String> changed = new HashSet<>();
        for (Change change : manifest) changed.add(change.path);
        StringBuilder append = new StringBuilder(original);
        for (String tag : bundled) {
            String main = CUSTOM_CIV + tag + "/" + tag;
            FileHandle data = files.internal(main);
            if (!data.exists() || data.isDirectory()) throw fail("安装包的自定义文明记录缺失 " + tag);
            // A package can register an already-bundled civilization without editing its binary files.
            for (String tail : new String[]{"", "_NM", "_FD", "_FL.png", "_FLH.png"}) {
                String path = main + tail;
                if (changed.contains(path)) continue;
                String present = fileHash(child(root, path));
                if (present == null) continue;
                FileHandle bundledPart = files.internal(path);
                if (!bundledPart.exists() || bundledPart.isDirectory()
                        || !present.equals(hash(bundledPart.read(), null))) {
                    throw fail("本地已有自行修改的版本，已保留原文件 " + path);
                }
            }
            if (existing.contains(tag)) continue;
            if (append.length() > 0 && append.charAt(append.length() - 1) != ';') append.append(';');
            append.append(tag).append(';');
        }
        byte[] result = append.toString().getBytes(StandardCharsets.UTF_8);
        if (result.length > MAX_MANIFEST) throw fail("合并后的自定义文明索引过大");
        return result;
    }

    private static Set<String> civilizationTags(String index) throws IOException {
        Set<String> tags = new LinkedHashSet<>();
        for (String entry : index.split(";")) {
            if (entry.isEmpty()) continue;
            if (!entry.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,99}")) throw fail("自定义文明索引中有无效标签 " + entry);
            tags.add(entry);
        }
        return tags;
    }

    private static void recover(File root, File pending, File finished) throws IOException {
        if (!pending.exists()) return;
        File journal = child(pending, "journal.json");
        if (!journal.exists()) {
            removeTree(pending);
            return;
        }
        List<Change> changes = read(new FileHandle(journal));
        File rollingBack = child(pending, "rollback");
        if (rollingBack.exists()) {
            rollback(root, pending, changes);
            finish(pending, finished);
            return;
        }
        try {
            for (int index = 0; index < changes.size(); index++) {
                Change change = changes.get(index);
                checkParents(root, child(root, change.path));
                verify(root, pending, index, change);
            }
            for (int index = 0; index < changes.size(); index++) {
                Change change = changes.get(index);
                File target = child(root, change.path);
                if (!verify(root, pending, index, change)) continue;
                if (target.exists()) move(target, part(pending, index, "old"));
                if (change.after != null) {
                    DirectorySync399s.mkdirs(target.getParentFile());
                    move(part(pending, index, "next"), target);
                    if (!change.after.equals(fileHash(target))) throw fail("迁移后校验不符 " + change.path);
                }
            }
        } catch (IOException | RuntimeException failure) {
            try {
                if (!rollingBack.createNewFile()) throw fail("无法记录全局资源回滚");
                DirectorySync399s.sync(pending);
                rollback(root, pending, changes);
                finish(pending, finished);
            } catch (IOException | RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
        finish(pending, finished);
    }

    private static void finish(File pending, File finished) throws IOException {
        move(pending, finished);
        removeTree(finished);
    }

    private static void checkParents(File root, File target) throws IOException {
        for (File parent = target.getParentFile(); !root.equals(parent); parent = parent.getParentFile()) {
            if (parent.exists() && !parent.isDirectory()) throw fail("资源父路径不是目录 " + parent);
        }
    }

    private static void rollback(File root, File pending, List<Change> changes) throws IOException {
        IOException failure = null;
        for (int index = changes.size() - 1; index >= 0; index--) {
            Change change = changes.get(index);
            try {
                File old = part(pending, index, "old");
                File next = part(pending, index, "next");
                // An unmoved staged replacement or addition has no published file to undo.
                boolean backedUp = old.exists();
                if (!backedUp && next.exists()) continue;
                File target = child(root, change.path);
                String present = fileHash(target);
                if (!backedUp && change.before != null) {
                    if (change.before.equals(present)) continue;
                    throw fail("无法找到全局资源备份 " + change.path);
                }
                if (backedUp && !Objects.equals(fileHash(old), change.before)) {
                    throw fail("恢复备份与清单不符 " + change.path);
                }
                if (present != null) {
                    if (!present.equals(change.after)) throw fail("回滚时本地文件已被其他编辑修改 " + change.path);
                    if (!target.delete()) throw fail("无法撤回全局文件 " + target);
                    DirectorySync399s.sync(target.getParentFile());
                }
                if (backedUp) move(old, target);
            } catch (IOException rowFailure) {
                if (failure == null) failure = rowFailure;
                else failure.addSuppressed(rowFailure);
            }
        }
        if (failure != null) throw failure;
    }

    private static boolean verify(File root, File pending, int index, Change change) throws IOException {
        File target = child(root, change.path);
        String present = fileHash(target);
        String saved = fileHash(part(pending, index, "old"));
        if (Objects.equals(present, change.after)) {
            if (!Objects.equals(saved, change.before)) throw fail("恢复备份与清单不符 " + change.path);
            return false;
        }
        if (present == null && saved != null) {
            if (!saved.equals(change.before)) throw fail("恢复备份与清单不符 " + change.path);
        } else if (!Objects.equals(present, change.before) || saved != null) {
            throw fail("恢复时本地文件已被其他编辑修改 " + change.path);
        }
        if (change.after != null && !change.after.equals(fileHash(part(pending, index, "next")))) {
            throw fail("恢复暂存文件校验不符 " + change.path);
        }
        return true;
    }

    private static List<Change> read(FileHandle file) throws IOException {
        if (file.length() <= 0 || file.length() > MAX_MANIFEST) throw fail("清单缺失、为空或过大");
        JsonValue root = new JsonReader().parse(file.readString("UTF-8"));
        JsonValue version = root != null && root.isObject() && root.size == 2 ? root.get("version") : null;
        JsonValue manifest = root == null ? null : root.get("files");
        if (version == null || !"version".equals(version.name) || !version.isLong() || version.asLong() != 1L
                || manifest == null || !"files".equals(manifest.name) || !manifest.isArray()
                || manifest.size > MAX_ENTRIES) throw fail("清单格式或版本无效");
        Set<String> exact = new HashSet<>();
        List<Change> changes = new ArrayList<>();
        for (JsonValue row = manifest.child; row != null; row = row.next) {
            JsonValue path = row.isObject() && (row.size == 3 || row.size == 4) ? row.get("path") : null;
            if (path == null || !"path".equals(path.name) || !path.isString() || !allowed(path.asString())
                    || !exact.add(path.asString())) throw fail("清单中有重复或不支持的资源路径");
            String before = checksum(row, "before");
            String after = checksum(row, "after");
            Set<String> previous = new HashSet<>();
            JsonValue history = row.get("previous");
            if (row.size == 4) {
                if (history == null || !"previous".equals(history.name) || !history.isArray() || history.size > MAX_HISTORY) {
                    throw fail("资源历史版本记录无效 " + path.asString());
                }
                for (JsonValue item = history.child; item != null; item = item.next) {
                    String digest = digestValue(item, "previous");
                    if (Objects.equals(digest, before) || Objects.equals(digest, after) || !previous.add(digest)) {
                        throw fail("资源历史版本重复 " + path.asString());
                    }
                }
            }
            changes.add(new Change(path.asString(), before, after, previous));
        }
        for (String path : exact) {
            int slash = path.indexOf('/');
            while (slash >= 0) {
                if (exact.contains(path.substring(0, slash))) throw fail("清单文件路径相互冲突 " + path);
                slash = path.indexOf('/', slash + 1);
            }
        }
        return changes;
    }

    private static String checksum(JsonValue row, String key) throws IOException {
        JsonValue value = row.get(key);
        if (value == null || !key.equals(value.name)) throw fail("资源校验值缺失 " + key);
        return digestValue(value, key);
    }

    private static String digestValue(JsonValue value, String key) throws IOException {
        if (!(value.isNull() || value.isString() && value.asString().matches("[a-f0-9]{64}"))) {
            throw fail("资源校验值无效 " + key);
        }
        return value.isNull() ? null : value.asString();
    }

    static boolean allowed(String path) {
        if (path.length() > 1024 || path.indexOf('\\') >= 0 || path.indexOf(':') >= 0) return false;
        String[] parts = path.split("/", -1);
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 255 || part.startsWith(".")
                    || "scenarios".equalsIgnoreCase(part) || "saves".equalsIgnoreCase(part)) return false;
            for (int i = 0; i < part.length(); i++) if (Character.isISOControl(part.charAt(i))) return false;
        }
        if (parts.length < 3) return false;
        if (parts[0].equals("game")) return GAME_FOLDERS.contains(parts[1]);
        if (!parts[0].equals("map") || "data".equals(parts[1]) || parts.length < 4) return false;
        if ("formable_civs".equals(parts[2]) || "army_boxes".equals(parts[2])) return parts.length == 4;
        return parts.length == 5 && "data".equals(parts[2])
                && ("cities".equals(parts[3]) || "wasteland_maps".equals(parts[3]));
    }

    private static byte[] encode(List<Change> changes) {
        JsonValue root = new JsonValue(JsonValue$ValueType.object);
        JsonValue rows = new JsonValue(JsonValue$ValueType.array);
        root.addChild("version", new JsonValue(1L));
        root.addChild("files", rows);
        for (Change change : changes) {
            JsonValue row = new JsonValue(JsonValue$ValueType.object);
            row.addChild("path", new JsonValue(change.path));
            row.addChild("before", change.before == null ? new JsonValue(JsonValue$ValueType.nullValue) : new JsonValue(change.before));
            row.addChild("after", change.after == null ? new JsonValue(JsonValue$ValueType.nullValue) : new JsonValue(change.after));
            rows.addChild(row);
        }
        return root.toJson(JsonWriter$OutputType.json).getBytes(StandardCharsets.UTF_8);
    }

    private static File part(File pending, int index, String kind) throws IOException {
        return child(pending, index + "." + kind);
    }

    private static File child(File root, String path) throws IOException {
        File file = new File(root, path);
        if (!file.equals(file.getCanonicalFile())) throw fail("资源路径包含重定向 " + path);
        return file;
    }

    private static String fileHash(File file) throws IOException {
        if (!file.exists()) return null;
        if (!file.isFile()) throw fail("资源路径不是文件 " + file);
        return hash(new FileInputStream(file), null);
    }

    private static String hash(InputStream input, File copy) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IOException(failure);
        }
        try (InputStream in = input;
             FileOutputStream output = copy == null ? null : new FileOutputStream(copy)) {
            long length = 0;
            byte[] buffer = new byte[32768];
            int read;
            while ((read = in.read(buffer)) >= 0) {
                length += read;
                if (length > MAX_ASSET) throw fail("全局资产超过 256 MiB");
                digest.update(buffer, 0, read);
                if (output != null) output.write(buffer, 0, read);
            }
            if (output != null) output.getFD().sync();
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hex.append(Character.forDigit((value & 255) >>> 4, 16)).append(Character.forDigit(value & 15, 16));
        }
        return hex.toString();
    }

    private static void move(File source, File target) throws IOException {
        if (target.exists() || !source.renameTo(target)) throw fail("无法切换全局文件 " + target);
        DirectorySync399s.sync(source.getParentFile());
        if (!source.getParentFile().equals(target.getParentFile())) DirectorySync399s.sync(target.getParentFile());
    }

    private static void removeTree(File directory) throws IOException {
        if (!directory.exists()) return;
        File[] children = directory.listFiles();
        if (children == null) throw fail("暂存位置不是目录 " + directory);
        for (File entry : children) {
            File file = child(directory, entry.getName());
            if (file.isDirectory() || !file.delete()) throw fail("无法清理全局资源暂存 " + file);
        }
        if (!directory.delete()) throw fail("无法清理全局资源暂存 " + directory);
        DirectorySync399s.sync(directory.getParentFile());
    }

    private static IOException fail(String message) {
        return new IOException(message);
    }

    private static final class Change {
        final String path;
        final String before;
        final String after;
        final Set<String> previous;
        Change(String path, String before, String after, Set<String> previous) {
            this.path = path;
            this.before = before;
            this.after = after;
            this.previous = previous;
        }
    }
}
