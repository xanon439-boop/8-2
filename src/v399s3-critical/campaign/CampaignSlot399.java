package age.of.civilizations2.jakowski.lukasz;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class CampaignSlot399 {
    private static final String INDEX = "Age_of_Civilizations";
    private static final String INTENT = "generation";
    private static final String IDENTITY = "identity";
    private static final String PREVIOUS = "previous";
    private static final String OLD_INDEX = "previous-index";
    private static final String ABORT = "rollback";
    private static final String BLOCKED = "blocked";
    private static final String OWNER = ".aoc2-save-transaction-014e032e";
    private static final String RETIRED = ".aoc2-save-done-";
    private static final String ISOLATED = ".aoc2-save-isolated-";
    private static final int LEGACY = 0x53415631;
    private static final int MAGIC = 0x53415632;
    private static final byte[] EMPTY = new byte[0];

    private final String tag;
    private final boolean hadSlot;
    private final boolean writesIndex;
    private final boolean hadIndex;
    private final byte[] oldIndexHash;

    private CampaignSlot399(String tag, boolean hadSlot, boolean writesIndex, boolean hadIndex, byte[] oldIndexHash) {
        this.tag = tag;
        this.hadSlot = hadSlot;
        this.writesIndex = writesIndex;
        this.hadIndex = hadIndex;
        this.oldIndexHash = oldIndexHash;
    }

    private static File child(File root, String name) throws IOException {
        return SaveDisk399s.child(root, name);
    }

    private static File[] children(File dir) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) throw new IOException("无法列出存档目录 " + dir);
        return files;
    }

    private static void move(File from, File to) throws IOException {
        SaveDisk399s.replace(from, to);
        DirectorySync399s.sync(to.getParentFile());
        if (!from.getParentFile().equals(to.getParentFile())) DirectorySync399s.sync(from.getParentFile());
    }

    private static void write(File file, File source, byte[] bytes) throws IOException {
        SaveDisk399s.write(file, source, bytes);
        DirectorySync399s.sync(file.getParentFile());
    }

    private static DataInputStream open(File file) throws IOException {
        return new DataInputStream(new BufferedInputStream(new FileInputStream(file)));
    }

    private void header(DataOutputStream out) throws IOException {
        out.writeInt(MAGIC);
        out.writeUTF(tag);
        out.writeBoolean(hadSlot);
        out.writeBoolean(writesIndex);
        out.writeBoolean(hadIndex);
        out.write(oldIndexHash);
    }

    private static CampaignSlot399 header(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) throw new IOException("战役事务标识损坏");
        String tag = in.readUTF();
        if (!SaveDisk399s.validTag(tag)) throw new IOException("战役事务槽名损坏");
        boolean hadSlot = in.readBoolean();
        boolean writesIndex = in.readBoolean();
        boolean hadIndex = in.readBoolean();
        byte[] digest = writesIndex && hadIndex ? new byte[32] : EMPTY;
        in.readFully(digest);
        return new CampaignSlot399(tag, hadSlot, writesIndex, hadIndex, digest);
    }

    private static void finish(DataInputStream in) throws IOException {
        if (in.read() != -1) throw new IOException("战役事务记录含多余数据");
    }

    private static CampaignSlot399 readIntent(File file) throws IOException {
        try (DataInputStream in = open(file)) {
            CampaignSlot399 plan = header(in);
            finish(in);
            return plan;
        }
    }

    // Preserve prior timelapses, sidecars and empty folders that this save did not rewrite.
    private static void inherit(File origin, File next) throws IOException {
        for (File entry : children(origin)) {
            File old = child(origin, entry.getName());
            File staged = child(next, entry.getName());
            if (old.isDirectory()) {
                SaveDisk399s.mkdir(staged);
                inherit(old, staged);
            } else if (!old.isFile() || staged.exists() && !staged.isFile()) {
                throw new IOException("存档分片类型冲突 " + old);
            } else if (!staged.exists()) {
                SaveDisk399s.write(staged, old, EMPTY);
            }
        }
    }

    private static void inventory(File dir, String prefix, Map<String, File> files, boolean sync) throws IOException {
        if (!dir.isDirectory()) throw new IOException("缺少战役目录 " + dir);
        for (File entry : children(dir)) {
            File file = child(dir, entry.getName());
            String name = prefix + "/" + entry.getName();
            if (file.isDirectory()) inventory(file, name, files, sync);
            else if (file.isFile()) files.put(name, file);
            else throw new IOException("无法读取存档分片 " + file);
        }
        if (sync) DirectorySync399s.sync(dir);
    }

    static void prepare(SaveDisk399s disk, String tag, Map<String, Long> lengths,
                        Map<String, byte[]> hashes) throws IOException {
        if (!SaveDisk399s.validTag(tag) || lengths.isEmpty()) throw new IOException("缺少有效战役槽或分片");
        ensureAvailable(disk.root, tag);
        File live = child(disk.root, tag);
        File next = child(disk.stage, tag);
        if (!next.isDirectory()) throw new IOException("保存没有写入战役主体 " + tag);
        File index = child(disk.root, INDEX);
        boolean writesIndex = lengths.containsKey(INDEX);
        if (live.exists() && !live.isDirectory() || writesIndex && index.exists() && !index.isFile()) {
            throw new IOException("战役槽或索引类型错误 " + tag);
        }
        boolean hadIndex = index.isFile();
        byte[] oldIndexHash = writesIndex && hadIndex ? SaveDisk399s.digestFile(index) : EMPTY;
        CampaignSlot399 plan = new CampaignSlot399(tag, live.isDirectory(), writesIndex, hadIndex, oldIndexHash);
        SaveDisk399s.mkdir(child(disk.journal, PREVIOUS));
        File identity = child(disk.journal, IDENTITY);
        SaveDisk399s.mkdir(identity);
        write(child(identity, tag), null, EMPTY);
        write(child(disk.journal, "abort-reserve"), null, EMPTY);
        if (plan.hadSlot) inherit(live, next);
        Map<String, File> files = new LinkedHashMap<String, File>();
        inventory(next, tag, files, true);
        if (writesIndex) {
            files.put(INDEX, child(disk.stage, INDEX));
            if (plan.hadIndex) write(child(disk.journal, OLD_INDEX), index, EMPTY);
        }
        if (!files.keySet().containsAll(lengths.keySet())) throw new IOException("缺少待保存的战役分片 " + tag);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        plan.header(out);
        out.flush();
        write(child(disk.journal, INTENT), null, bytes.toByteArray());
        out.writeInt(files.size());
        for (Map.Entry<String, File> entry : files.entrySet()) {
            String name = entry.getKey();
            File file = entry.getValue();
            long length = file.length();
            byte[] digest = SaveDisk399s.digestFile(file);
            if (lengths.containsKey(name) && (lengths.get(name).longValue() != length
                    || !MessageDigest.isEqual(hashes.get(name), digest))) {
                throw new IOException("待保存分片校验失败 " + name);
            }
            out.writeUTF(name);
            out.writeLong(length);
            out.write(digest);
        }
        out.flush();
        DirectorySync399s.sync(disk.stage);
        DirectorySync399s.sync(disk.root);
        write(disk.ready, null, bytes.toByteArray());
    }

    private void verify(SaveDisk399s disk, File slot) throws IOException {
        Map<String, File> pending = new LinkedHashMap<String, File>();
        inventory(slot, tag, pending, false);
        if (writesIndex) {
            File index = child(disk.stage, INDEX);
            pending.put(INDEX, index.exists() ? index : child(disk.root, INDEX));
        }
        try (DataInputStream in = open(disk.ready)) {
            CampaignSlot399 other = header(in);
            if (!tag.equals(other.tag) || hadSlot != other.hadSlot || writesIndex != other.writesIndex
                    || hadIndex != other.hadIndex || !Arrays.equals(oldIndexHash, other.oldIndexHash)
                    || in.readInt() != pending.size() || pending.isEmpty()) {
                throw new IOException("战役整代清单不匹配 " + tag);
            }
            byte[] digest = new byte[32];
            while (!pending.isEmpty()) {
                String path = in.readUTF();
                File file = pending.remove(path);
                long length = in.readLong();
                in.readFully(digest);
                if (file == null || !file.isFile() || file.length() != length
                        || !MessageDigest.isEqual(digest, SaveDisk399s.digestFile(file))) {
                    throw new IOException("战役分片校验失败 " + path);
                }
            }
            finish(in);
        }
    }

    private void publish(SaveDisk399s disk) throws IOException {
        File live = child(disk.root, tag);
        File staged = child(disk.stage, tag);
        File old = child(disk.journal, PREVIOUS + "/" + tag);
        verify(disk, staged.exists() ? staged : live);
        if (staged.exists()) {
            if (hadSlot && !old.exists()) move(live, old);
            if (live.exists()) throw new IOException("战役槽在提交期间已被占用 " + tag);
            move(staged, live);
        }
        if (writesIndex) {
            File index = child(disk.stage, INDEX);
            if (index.exists()) move(index, child(disk.root, INDEX));
        }
    }

    private void rollback(SaveDisk399s disk) throws IOException {
        File live = child(disk.root, tag);
        File old = child(disk.journal, PREVIOUS + "/" + tag);
        if (old.isDirectory() || !hadSlot) {
            if (live.exists()) move(live, child(disk.journal, "rejected-slot"));
            if (hadSlot) move(old, live);
        } else if (!live.isDirectory()) {
            throw new IOException("无法找到上一代战役 " + tag);
        }
        if (writesIndex) {
            File index = child(disk.root, INDEX);
            if (hadIndex) {
                File backup = child(disk.journal, OLD_INDEX);
                if (index.isFile() && MessageDigest.isEqual(SaveDisk399s.digestFile(index), oldIndexHash)) return;
                if (!backup.isFile() || !MessageDigest.isEqual(SaveDisk399s.digestFile(backup), oldIndexHash)) {
                    throw new IOException("上一代战役索引校验失败 " + tag);
                }
                write(index, backup, EMPTY);
            } else if (index.exists()) move(index, child(disk.journal, "rejected-index"));
        }
    }

    private static boolean generated(String name, String prefix) {
        if (!name.startsWith(prefix) || name.length() != prefix.length() + 36) return false;
        String id = name.substring(prefix.length());
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (i == 8 || i == 13 || i == 18 || i == 23) {
                if (c != '-') return false;
            } else if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    private static void clean(File dir) throws IOException {
        File marker = child(dir, OWNER);
        if (!marker.isFile()) return;
        for (File part : children(dir)) {
            if (!part.equals(marker)) SaveDisk399s.removeTree(part);
        }
        if (!marker.delete() || !dir.delete()) throw new IOException("未能清理已提交的战役事务 " + dir);
    }

    private static void collect(File root) throws IOException {
        if (!root.exists()) return;
        for (File entry : children(root)) {
            if (generated(entry.getName(), RETIRED)) {
                try {
                    clean(child(root, entry.getName()));
                } catch (IOException failure) {
                    // The active slot no longer refers to a retired generation.
                    CFG.exceptionStack(failure);
                }
            }
        }
    }

    private static void retire(SaveDisk399s disk) throws IOException {
        File retired = child(disk.root, RETIRED + UUID.randomUUID());
        move(disk.journal, retired);
        try {
            clean(retired);
        } catch (IOException failure) {
            CFG.exceptionStack(failure);
        }
    }

    private static void addStagedNames(Set<String> tags, File parent) throws IOException {
        if (!parent.isDirectory()) return;
        for (File entry : children(parent)) {
            if (entry.isDirectory() && SaveDisk399s.validTag(entry.getName())) tags.add(entry.getName());
        }
    }

    private static Set<String> candidates(SaveDisk399s disk) throws IOException {
        Set<String> tags = new LinkedHashSet<String>();
        File identity = child(disk.journal, IDENTITY);
        if (identity.isDirectory()) {
            for (File entry : children(identity)) {
                if (entry.isFile() && SaveDisk399s.validTag(entry.getName())) tags.add(entry.getName());
            }
        }
        addStagedNames(tags, disk.stage);
        addStagedNames(tags, child(disk.journal, PREVIOUS));
        if (disk.ready.isFile()) {
            try (DataInputStream in = open(disk.ready)) {
                int magic = in.readInt();
                if (magic == LEGACY || magic == MAGIC) {
                    String name = in.readUTF();
                    if (SaveDisk399s.validTag(name)) tags.add(name);
                }
            } catch (IOException failure) {
                CFG.exceptionStack(failure);
            }
        }
        return tags;
    }

    // v1 moved each staged file by rename. If every named source is still present, no live shard was published.
    private static boolean legacyUnpublished(SaveDisk399s disk) throws IOException {
        try (DataInputStream in = open(disk.ready)) {
            if (in.readInt() != LEGACY) return false;
            String tag = in.readUTF();
            int count = in.readInt();
            if (!SaveDisk399s.validTag(tag) || count < 1 || count > 100000) return false;
            Set<String> paths = new LinkedHashSet<String>();
            byte[] hash = new byte[32];
            for (int i = 0; i < count; i++) {
                String path = in.readUTF();
                if ((!INDEX.equals(path) && !path.startsWith(tag + "/")) || !paths.add(path)
                        || in.readLong() < 0 || !child(disk.stage, path).isFile()) return false;
                in.readFully(hash);
            }
            return in.read() == -1;
        }
    }

    private static void isolate(SaveDisk399s disk, Set<String> tags) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(tags.size());
        for (String name : tags) out.writeUTF(name);
        out.flush();
        write(child(disk.journal, BLOCKED), null, bytes.toByteArray());
        String prefix = ISOLATED + UUID.randomUUID() + "-";
        File archive = null;
        for (String tag : tags) {
            File marker = child(disk.root, prefix + tagId(tag));
            if (archive == null) archive = marker;
            else write(marker, null, EMPTY);
        }
        if (archive == null) archive = child(disk.root, prefix + "unknown");
        move(disk.journal, archive);
    }

    private static String tagId(String tag) throws IOException {
        byte[] bytes = SaveDisk399s.sha256().digest(tag.getBytes("UTF-8"));
        char[] hex = "0123456789abcdef".toCharArray();
        char[] buffer = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            buffer[2 * i] = hex[(bytes[i] & 255) >>> 4];
            buffer[2 * i + 1] = hex[bytes[i] & 15];
        }
        return new String(buffer);
    }

    private static Set<String> blocked(File root) throws IOException {
        Set<String> ids = new LinkedHashSet<String>();
        if (!root.exists()) return ids;
        int idAt = ISOLATED.length() + 36;
        for (File entry : children(root)) {
            String name = entry.getName();
            if (name.length() == idAt + 65 && name.charAt(idAt) == '-'
                    && generated(name.substring(0, idAt), ISOLATED)) {
                ids.add(name.substring(idAt + 1));
            }
        }
        return ids;
    }

    static void ensureAvailable(File root, String tag) throws IOException {
        Set<String> ids = blocked(root);
        if (!ids.isEmpty() && ids.contains(tagId(tag))) throw new IOException("此存档已隔离，原文件已保留 " + tag);
    }

    static String[] browse(SaveDisk399s disk) throws IOException {
        Set<String> uncertain = new LinkedHashSet<String>();
        try {
            recover(disk, false);
        } catch (IOException failure) {
            if (!disk.owner.isFile()) throw failure;
            uncertain.addAll(candidates(disk));
            if (uncertain.isEmpty()) throw failure;
            // With read-only storage rollback may have to wait; healthy slots are still readable.
            report(failure, "战役事务待恢复 " + uncertain + "，其余存档可读取。", false);
        }
        String index = SaveStore399s.raw();
        DeleteDisk399s.recover(disk.root, index);
        return rows(disk, index, uncertain);
    }

    private static String[] rows(SaveDisk399s disk, String index, Set<String> uncertain) throws IOException {
        String[] rows = index.isEmpty() ? new String[0] : index.split(";");
        Set<String> ids = blocked(disk.root);
        if (ids.isEmpty() && uncertain.isEmpty()) return rows;
        Set<String> hidden = new LinkedHashSet<String>();
        // Game.loadSavedGame indexes the unfiltered catalogue. Keep each healthy row's true index.
        for (int i = 0; i < rows.length; i++) {
            if (uncertain.contains(rows[i])) {
                rows[i] = "";
            } else if (ids.contains(tagId(rows[i]))) {
                hidden.add(rows[i]);
                rows[i] = "";
            }
        }
        if (!hidden.isEmpty()) PBEditSafety.toast("已隔离的存档 " + hidden + "，原文件已保留。");
        return rows;
    }

    private static void report(IOException error, String text, boolean committing) throws IOException {
        CFG.exceptionStack(error);
        PBEditSafety.toast(text);
        if (committing) throw new IOException(text, error);
    }

    static void recover(SaveDisk399s disk, boolean committing) throws IOException {
        collect(disk.root);
        if (!disk.journal.exists()) return;
        if (!disk.owner.isFile()) {
            disk.recoverLegacy();
            return;
        }
        File intent = child(disk.journal, INTENT);
        File abort = child(disk.journal, ABORT);
        File previous = child(disk.journal, PREVIOUS);
        if (!intent.exists() && !disk.ready.exists() && !abort.exists()
                && (!previous.isDirectory() || children(previous).length == 0)) {
            boolean unstarted = true;
            File identity = child(disk.journal, IDENTITY);
            if (identity.isDirectory()) {
                for (File record : children(identity)) {
                    if (!child(disk.stage, record.getName()).isDirectory()) unstarted = false;
                }
            }
            if (unstarted) {
                disk.recoverLegacy();
                return;
            }
        }
        if (!intent.exists() && !child(disk.journal, IDENTITY).isDirectory() && !previous.isDirectory()) {
            try {
                if (!disk.ready.isFile()) throw new IOException("旧版存档缺少有效的事务清单");
                disk.recoverLegacy();
                return;
            } catch (IOException failure) {
                if (!disk.ready.exists()) throw failure;
                Set<String> names = candidates(disk);
                boolean intact = false;
                try {
                    intact = legacyUnpublished(disk);
                } catch (IOException unreadable) {
                    failure.addSuppressed(unreadable);
                }
                if (intact) {
                    retire(disk);
                    report(failure, "旧版待写分片损坏，保留原存档 " + names, committing);
                    return;
                }
                isolate(disk, names);
                report(failure, "旧存档事务损坏，已隔离 " + names + "。其他存档可继续使用。", committing);
                return;
            }
        }
        CampaignSlot399 plan;
        try {
            plan = readIntent(intent);
        } catch (IOException failure) {
            if (disk.ready.isFile()) {
                try (DataInputStream in = open(disk.ready)) {
                    plan = header(in);
                } catch (IOException unreadable) {
                    failure.addSuppressed(unreadable);
                    Set<String> names = candidates(disk);
                    isolate(disk, names);
                    report(failure, "无法识别完整代，已隔离战役 " + names, committing);
                    return;
                }
            } else {
                Set<String> names = candidates(disk);
                isolate(disk, names);
                report(failure, "事务标记损坏，已保留战役资料 " + names, committing);
                return;
            }
        }
        IOException failure;
        if (abort.exists() || !disk.ready.exists()) {
            failure = new IOException("战役提交中断 " + plan.tag);
        } else {
            try {
                plan.publish(disk);
            } catch (IOException problem) {
                failure = problem;
                File reserve = child(disk.journal, "abort-reserve");
                if (reserve.isFile()) move(reserve, abort);
                else write(abort, null, EMPTY);
                plan.abort(disk, failure, committing);
                return;
            }
            retire(disk);
            return;
        }
        plan.abort(disk, failure, committing);
    }

    private void abort(SaveDisk399s disk, IOException failure, boolean committing) throws IOException {
        try {
            rollback(disk);
        } catch (IOException problem) {
            failure.addSuppressed(problem);
            isolate(disk, java.util.Collections.singleton(tag));
            report(failure, "无法恢复完整战役，已隔离 " + tag + "。其他存档可继续使用。", committing);
            return;
        }
        retire(disk);
        report(failure, (hadSlot ? "已恢复上一代存档 " : "未提交新存档 ") + tag, committing);
    }
}
