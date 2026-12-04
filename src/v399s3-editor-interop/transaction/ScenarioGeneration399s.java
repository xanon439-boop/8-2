package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ScenarioGeneration399s {
    private static final String INDEX = "Age_of_Civilizations";
    private static final String ROOT = ".scenario-editor-399s";
    private static final int MANIFEST = 0x53473931;
    private static final int IMPORT_MANIFEST = 0x53473932;
    private static final int PROVINCE_MANIFEST = 0x53473933;
    private static final ThreadLocal<Transaction> WRITING = new ThreadLocal<Transaction>();
    private static volatile EditorSource editorSource;

    private ScenarioGeneration399s() {}

    static boolean save(Game game) {
        synchronized (ScenarioIndex399s.class) {
            if (WRITING.get() != null) {
                ScenarioEvents399s.saveFailed(new IOException("剧本保存已经进行中"));
                return false;
            }
            Transaction transaction = null;
            try {
                ScenarioEvents399s.requireWritable();
                String directory = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/";
                String tag = CFG.CREATE_SCENARIO_GAME_DATA_TAG;
                if (!ScenarioIndex399s.isTag(tag)) throw new IOException("无效的剧本标签 " + tag);
                transaction = new Transaction(directory, tag);
                transaction.recover();
                transaction.begin(isEditingInternal(game, directory, tag));
                WRITING.set(transaction);
                game.saveScenarioFiles399s();
                transaction.commit();
            } catch (Exception failure) {
                if (transaction != null && transaction.abort(failure)) {
                    failure = new IOException("原本地剧本仍可读取 · " + failure.getMessage(), failure);
                }
                ScenarioEvents399s.saveFailed(failure);
                return false;
            } finally {
                WRITING.remove();
            }
            // The exact same catalogue refresh runs after the new generation is committed.
            try {
                game.getGameScenarios().loadGame_Scenarios(false);
            } catch (RuntimeException failure) {
                report("剧本已保存，列表暂时无法刷新", failure);
            }
            return true;
        }
    }

    static void rememberEditorSource(Game game) {
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        editorSource = new EditorSource(game, "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/",
                scenarios.getScenarioTag(row), game.getProvincesSize(), scenarios.getScenarioIsInternal(row));
    }

    private static boolean isEditingInternal(Game game, String directory, String tag) {
        EditorSource source = editorSource;
        if (source == null || source.game.get() != game || !source.internal || !directory.equals(source.directory)
                || !tag.equals(source.tag) || game.getProvincesSize() != source.provinces) return false;
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        return row >= 0 && row < scenarios.lScenarios_TagsList.size()
                && tag.equals(scenarios.getScenarioTag(row)) && scenarios.getScenarioIsInternal(row);
    }

    private static final class EditorSource {
        final WeakReference<Game> game;
        final String directory;
        final String tag;
        final int provinces;
        final boolean internal;

        EditorSource(Game game, String directory, String tag, int provinces, boolean internal) {
            this.game = new WeakReference<>(game);
            this.directory = directory;
            this.tag = tag;
            this.provinces = provinces;
            this.internal = internal;
        }
    }

    static void writeBytes(FileHandle handle, byte[] data, boolean append) throws IOException {
        Transaction transaction = WRITING.get();
        if (transaction == null) {
            SaveSafe.writeBytes(handle, data, append);
            return;
        }
        if (append || data == null || data.length == 0) throw new IOException("无效的剧本分片 " + handle.path());
        String part = transaction.part(handle.path());
        File file = transaction.partFile(part);
        SaveSafe.writeBytes(new FileHandle(file), data, false);
        transaction.record(part, file, data);
    }

    static void writeText(FileHandle handle, String data, boolean append, String encoding) throws IOException {
        Transaction transaction = WRITING.get();
        if (transaction == null) {
            SaveSafe.writeString(handle, data, append, encoding);
            return;
        }
        writeBytes(handle, data == null ? null : data.getBytes(encoding), append);
    }

    static FileHandle editorStagePart(String relative) throws IOException {
        Transaction transaction = WRITING.get();
        if (transaction == null) throw new IOException("没有进行中的剧本保存");
        String part = transaction.part(transaction.directory + transaction.tag + "/" + relative);
        File file = transaction.partFile(part);
        if (!exists(file)) return null;
        if (!file.isFile()) throw new IOException("无效的剧本文件 " + file);
        return new FileHandle(file);
    }

    static void writeBuffs() throws IOException, ClassNotFoundException {
        Transaction transaction = WRITING.get();
        if (transaction == null) throw new IOException("没有进行中的剧本保存");
        String tag = transaction.tag;
        String part = tag + "_PB";
        File staged = transaction.partFile(part);
        FileHandle target = Gdx.files.local(PBManager.scenarioFilePath(tag));
        byte[] bytes;
        if (exists(staged)) {
            if (!staged.isFile()) throw new IOException("无效的剧本 Buff 文件 " + staged);
            bytes = new FileHandle(staged).readBytes();
            if (!(CFG.deserialize(bytes) instanceof ProvinceBuffs_GameData)) {
                throw new IOException("无法读取所选剧本 Buff " + transaction.directory + tag + "/" + part);
            }
        } else {
            bytes = CFG.serialize(new ProvinceBuffs_GameData());
        }
        writeBytes(target, bytes, false);
    }

    static FileHandle selectedBuffSource(String path) throws IOException {
        FileHandle local = Gdx.files.local(path);
        Game game = CFG.game;
        if (game != null) {
            Game_Scenarios scenarios = game.getGameScenarios();
            int row = game.getScenarioID();
            if (scenarios != null && row >= 0 && row < scenarios.lScenarios_TagsList.size()) {
                String tag = scenarios.getScenarioTag(row);
                if (path.equals(PBManager.scenarioFilePath(tag)) && scenarios.getScenarioIsInternal(row)) {
                    boolean localEditor = PBManager.bEditorActive && tag.equals(PBManager.sPinnedEditorTag);
                    if (!localEditor || !ScenarioIndex399s.localExists(local)) return Gdx.files.internal(path);
                }
            }
        }
        return ScenarioIndex399s.localExists(local) ? new FileHandle(ScenarioIndex399s.readableLocalFile(local)) : null;
    }

    interface ImportEdits {
        void apply(File stage) throws IOException;
    }

    interface NewScenario {
        void apply(File stage, FileHandle template) throws IOException;
    }

    static void importSelected(String directory, String tag, boolean internal, ImportEdits edits) throws IOException {
        importScenario(directory, tag, tag, internal, edits, null);
    }

    static void importCopy(String directory, String source, String tag, boolean internal, ImportEdits edits)
            throws IOException {
        if (tag.equals(source)) throw new IOException("新剧本标签必须与原稿不同");
        importScenario(directory, source, tag, internal, edits, null);
    }

    static void importNew(String directory, String source, String tag, boolean internal, NewScenario creator)
            throws IOException {
        if (tag.equals(source)) throw new IOException("新剧本标签必须与地图模板不同");
        importScenario(directory, source, tag, internal, null, creator);
    }

    private static void importScenario(String directory, String source, String tag, boolean internal, ImportEdits edits,
                                       NewScenario creator) throws IOException {
        synchronized (ScenarioIndex399s.class) {
            if (WRITING.get() != null || !ScenarioIndex399s.isTag(tag) || !ScenarioIndex399s.isTag(source)
                    || !directory.equals("map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/")) {
                throw new IOException("不能导入修改到当前剧本 " + directory + tag);
            }
            Transaction transaction = new Transaction(directory, tag);
            try {
                transaction.recover();
                if (tag.equals(source)) {
                    transaction.begin(internal);
                } else {
                    Transaction original = new Transaction(directory, source);
                    original.recover();
                    if (exists(transaction.target) || ScenarioIndex399s.bundledTags(directory).contains(tag)
                            || exists(transaction.index) && transaction.hasIndexTag(transaction.readIndex(transaction.index))) {
                        throw new IOException("新剧本标签已存在 " + tag);
                    }
                    if (!internal && !exists(original.target)) {
                        throw new IOException("找不到用于复制的本地剧本 " + source);
                    }
                    transaction.begin(false);
                    if (creator != null) {
                        FileHandle template = internal ? Gdx.files.internal(directory + source)
                                : Gdx.files.local(directory + source);
                        creator.apply(transaction.stage, template);
                    } else {
                        if (internal) copyBundled(directory + source, transaction.target, transaction.stage);
                        else copy(original.target, transaction.stage);
                        renameScenario(transaction.stage, source, tag);
                    }
                }
                if (edits != null) edits.apply(transaction.stage);
                transaction.recordImport();
                transaction.commit();
            } catch (IOException | RuntimeException failure) {
                transaction.abort(failure);
                throw failure;
            }
        }
    }

    private static void renameScenario(File stage, String from, String to) throws IOException {
        for (File file : list(stage)) {
            String name = file.getName();
            if (name.equals(from) || name.startsWith(from + "_")) {
                move(child(stage, name), child(stage, to + name.substring(from.length())));
            }
        }
        File events = child(stage, "events");
        File sourceEvents = child(events, from + "_E");
        if (exists(sourceEvents)) move(sourceEvents, child(events, to + "_E"));
    }

    static void writeSingleBuff(FileHandle file, byte[] bytes, boolean append) throws IOException {
        synchronized (ScenarioIndex399s.class) {
            try {
                String directory = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/";
                String path = file.path();
                if (!path.startsWith(directory)) throw new IOException("无效的剧本 Buff 路径 " + path);
                int separator = path.indexOf('/', directory.length());
                if (separator < 0) throw new IOException("无效的剧本 Buff 路径 " + path);
                String tag = path.substring(directory.length(), separator);
                if (!ScenarioIndex399s.isTag(tag) || !path.equals(directory + tag + "/" + tag + "_PB")) {
                    throw new IOException("无效的剧本 Buff 路径 " + path);
                }
                new Transaction(directory, tag).recover();
                // Standalone editor saves already have a tag check in PBManager.
                SaveSafe.writeBytes(file, bytes, append);
            } catch (IOException | RuntimeException failure) {
                report("无法单独保存剧本 Buff " + file.path(), failure);
                throw failure;
            }
        }
    }

    static boolean allowRow(String directory, String tag, boolean internal) {
        if (internal && !CFG.isDesktop()) return true;
        if (!ScenarioIndex399s.isTag(tag)) return true;
        try {
            File pending = child(child(transactionRoot(directory), "pending"), tag);
            if (!exists(pending)) return true;
            Transaction transaction = new Transaction(directory, tag);
            if (internal && !transaction.target.equals(Gdx.files.internal(directory + tag).file().getCanonicalFile())) {
                return true;
            }
            if (!exists(transaction.work)) return true;
            // An interrupted draft has not touched the live generation. Once an old
            // generation was moved or a candidate was exposed, recover before using the row.
            return !exists(transaction.old)
                    && (!exists(transaction.intent) || exists(transaction.stage));
        } catch (IOException | RuntimeException failure) {
            report("无法确认可用的剧本版本 " + directory + tag, failure);
            return false;
        }
    }

    static void recover(String directory) {
        try {
            File root = transactionRoot(directory);
            File pending = child(root, "pending");
            if (!exists(pending)) return;
            for (File work : list(pending)) {
                if (!ScenarioIndex399s.isTag(work.getName())) continue;
                try {
                    new Transaction(directory, work.getName()).recover();
                } catch (IOException | RuntimeException failure) {
                    report("无法恢复剧本 " + directory + work.getName(), failure);
                }
            }
        } catch (IOException | RuntimeException failure) {
            report("无法检查剧本恢复目录 " + directory, failure);
        }
    }

    private static void report(String message, Exception failure) {
        if (Gdx.app != null) Gdx.app.error("AoC2", message, failure);
    }

    private static File scenarios(String directory) throws IOException {
        return Gdx.files.local(directory).file().getCanonicalFile();
    }

    private static File transactionRoot(String directory) throws IOException {
        return child(scenarios(directory).getParentFile(), ROOT);
    }

    private static boolean exists(File file) throws IOException {
        return ScenarioIndex399s.localExists(new FileHandle(file));
    }

    private static File child(File parent, String name) throws IOException {
        File file = new File(parent, name);
        if (!file.equals(file.getCanonicalFile())) {
            throw new IOException("剧本路径包含重定向 " + file);
        }
        return file;
    }

    private static File[] list(File directory) throws IOException {
        File[] files = directory.listFiles();
        if (files == null) throw new IOException("无法列出剧本目录 " + directory);
        return files;
    }

    private static void copy(File source, File target) throws IOException {
        if (source.isDirectory()) {
            DirectorySync399s.mkdirs(target);
            for (File entry : list(source)) copy(child(source, entry.getName()), child(target, entry.getName()));
            DirectorySync399s.sync(target);
            return;
        }
        if (!source.isFile()) throw new IOException("不是常规剧本文件 " + source);
        try (InputStream in = new FileInputStream(source)) {
            copyBytes(in, target);
        }
    }

    private static void copyBytes(InputStream in, File target) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[32768];
            int length;
            while ((length = in.read(buffer)) != -1) out.write(buffer, 0, length);
            out.getFD().sync();
        }
    }

    static void stageSelectedSource(String directory, String tag, boolean internal, File local, File stage)
            throws IOException {
        if (internal) copyBundled(directory + tag, local, stage);
        if (exists(local)) copy(local, stage);
    }

    private static void copyBundled(String path, File local, File stage) throws IOException {
        FileHandle source = Gdx.files.internal(path);
        if (CFG.isDesktop()) {
            File file = source.file().getAbsoluteFile();
            File root = child(file.getParentFile().getCanonicalFile(), file.getName());
            if (!root.isDirectory()) throw new IOException("找不到内置剧本目录 " + path);
            if (!root.equals(local)) copy(root, stage);
        } else {
            if (!source.isDirectory()) throw new IOException("找不到内置剧本目录 " + path);
            copyInternal(source, stage);
        }
    }

    private static void copyInternal(FileHandle source, File target) throws IOException {
        try {
            if (source.isDirectory()) {
                DirectorySync399s.mkdirs(target);
                FileHandle[] listed = source.list();
                if (listed == null || listed.length == 0) {
                    throw new IOException("无法完整列出内置剧本目录 " + source.path());
                }
                for (FileHandle entry : listed) {
                    String name = entry.name();
                    if (name.isEmpty() || name.equals(".") || name.equals("..")
                            || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
                        throw new IOException("内置剧本文件名无效 " + entry.path());
                    }
                    copyInternal(source.child(name), child(target, name));
                }
                DirectorySync399s.sync(target);
                return;
            }
            try (InputStream in = source.read()) {
                copyBytes(in, target);
            }
        } catch (RuntimeException failure) {
            throw new IOException("无法复制内置剧本分片 " + source.path(), failure);
        }
    }

    private static void delete(File file) throws IOException {
        if (!exists(file)) return;
        if (file.isDirectory()) {
            for (File child : list(file)) delete(child(file, child.getName()));
        }
        if (!file.delete()) throw new IOException("无法清理剧本暂存 " + file);
    }

    private static void move(File source, File target) throws IOException {
        if (exists(target) || !source.renameTo(target)) {
            throw new IOException("无法切换剧本目录 " + source + " -> " + target);
        }
        DirectorySync399s.sync(source.getParentFile());
        DirectorySync399s.sync(target.getParentFile());
    }

    private static byte[] digest(File file) throws IOException {
        if (!file.isFile() || file.length() <= 0) throw new IOException("剧本分片缺失或为空 " + file);
        java.security.MessageDigest digest = newDigest();
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[32768];
            int length;
            while ((length = in.read(buffer)) != -1) digest.update(buffer, 0, length);
        }
        return digest.digest();
    }

    private static void syncTree(File file) throws IOException {
        if (file.isDirectory()) {
            for (File entry : list(file)) syncTree(child(file, entry.getName()));
            DirectorySync399s.sync(file);
        } else {
            if (!file.isFile()) throw new IOException("不是常规剧本文件 " + file);
            try (FileInputStream in = new FileInputStream(file)) {
                in.getFD().sync();
            }
        }
    }

    private static java.security.MessageDigest newDigest() {
        try {
            return java.security.MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static final class Transaction {
        final String directory;
        final String tag;
        final File target;
        final File work;
        final File stage;
        final File old;
        final File intent;
        final File previous;
        final File index;
        final File oldIndex;
        final String[] required;

        final Map<String, byte[]> written = new HashMap<String, byte[]>();
        boolean started;
        boolean committed;
        boolean hadLocal;
        boolean hadIndex;
        boolean imported;
        boolean withProvinceStats;

        Transaction(String directory, String tag) throws IOException {
            this.directory = directory;
            this.tag = tag;
            File root = transactionRoot(directory);
            target = child(scenarios(directory), tag);
            work = child(child(root, "pending"), tag);
            stage = child(work, "new");
            old = child(work, "old");
            intent = child(work, "intent");
            previous = child(child(root, "previous"), tag);
            index = child(target.getParentFile(), INDEX);
            oldIndex = child(work, "index.before");
            required = new String[] {
                    "events/" + tag + "_E", tag, tag + "_PD", tag + "_D", tag + "_HRE",
                    tag + "_W", tag + "_C", tag + "_Zetvl", tag + "_A", tag + "_PB", tag + "_INFO.json"
            };
        }

        void begin(boolean internal) throws IOException {
            if (exists(work)) throw new IOException("有尚未恢复的剧本操作 " + work);
            hadLocal = exists(target);
            if (hadLocal && !target.isDirectory()) throw new IOException("无效的旧剧本目录 " + target);
            DirectorySync399s.mkdirs(target.getParentFile());
            DirectorySync399s.mkdirs(work);
            started = true;
            DirectorySync399s.mkdirs(stage);
            stageSelectedSource(directory, tag, internal, target, stage);
            DirectorySync399s.mkdirs(child(stage, "events"));
        }

        String part(String path) throws IOException {
            String prefix = directory + tag + "/";
            if (path.startsWith(prefix)) {
                String relative = path.substring(prefix.length());
                if (relative.equals(provinceStats())) return relative;
                for (String candidate : required) if (candidate.equals(relative)) return relative;
            }
            throw new IOException("剧本写入路径不属于本次保存 " + path);
        }

        File partFile(String part) throws IOException {
            return partFile(stage, part);
        }

        private File partFile(File root, String part) throws IOException {
            int split = part.indexOf('/');
            if (split < 0) return child(root, part);
            return child(child(root, part.substring(0, split)), part.substring(split + 1));
        }

        void record(String part, File file, byte[] data) throws IOException {
            if (file.length() != data.length) throw new IOException("剧本分片写入不完整 " + file);
            written.put(part, newDigest().digest(data));
        }

        private String provinceStats() {
            return tag + "_PROVINCES.json";
        }

        void recordImport() throws IOException {
            imported = true;
            for (String part : required) {
                File file = partFile(part);
                if (exists(file)) written.put(part, digest(file));
            }
            if (!written.containsKey(tag) || !written.containsKey(tag + "_PD")
                    || !written.containsKey(tag + "_INFO.json")) {
                throw new IOException("导入后的剧本缺少主档、归属表或元数据 " + target);
            }
        }

        private void validate(File generation) throws IOException {
            for (String part : required) {
                File file = partFile(generation, part);
                byte[] expected = written.get(part);
                if (imported && expected == null) {
                    if (exists(file)) throw new IOException("待提交的剧本分片已改变 " + file);
                } else if (!Arrays.equals(expected, digest(file))) {
                    throw new IOException("剧本分片校验失败 " + part);
                }
            }
            if (withProvinceStats) {
                File stats = partFile(generation, provinceStats());
                if (!Arrays.equals(written.get(provinceStats()), digest(stats))) {
                    throw new IOException("剧本分片校验失败 " + provinceStats());
                }
            }
        }

        void commit() throws IOException {
            File stats = partFile(provinceStats());
            if (exists(stats)) {
                withProvinceStats = true;
                if (!written.containsKey(provinceStats())) written.put(provinceStats(), digest(stats));
            }
            validate(stage);
            File info = child(stage, tag + "_INFO.json");
            ScenarioIndex399s.readInfoFile(info.getPath(), new FileHandle(info));
            if (exists(target) != hadLocal) throw new IOException("剧本目录在保存期间已改变 " + target);
            hadIndex = exists(index);
            if (hadIndex) {
                if (!index.isFile()) throw new IOException("无效的剧本索引 " + index);
                copy(index, oldIndex);
            }
            syncStage();
            writeIntent();
            if (hadLocal) move(target, old);
            move(stage, target);
            ScenarioIndex399s.registerIndex(directory, tag);
            DirectorySync399s.sync(index.getParentFile());
            committed = true;
            finish();
        }

        private void syncStage() throws IOException {
            if (imported) {
                syncTree(stage);
                return;
            }
            File events = child(stage, "events");
            DirectorySync399s.sync(events);
            DirectorySync399s.sync(stage);
        }

        private void writeIntent() throws IOException {
            File file = child(work, "intent.tmp");
            try (FileOutputStream stream = new FileOutputStream(file);
                 DataOutputStream data = new DataOutputStream(stream)) {
                data.writeInt(withProvinceStats ? PROVINCE_MANIFEST : imported ? IMPORT_MANIFEST : MANIFEST);
                data.writeBoolean(hadLocal);
                data.writeBoolean(hadIndex);
                if (withProvinceStats) data.writeBoolean(imported);
                for (String part : required) {
                    byte[] hash = written.get(part);
                    if (imported) data.writeBoolean(hash != null);
                    if (hash != null) data.write(hash);
                }
                if (withProvinceStats) data.write(written.get(provinceStats()));
                data.flush();
                stream.getFD().sync();
            }
            move(file, intent);
            DirectorySync399s.sync(work.getParentFile());
        }

        private void readIntent() throws IOException {
            if (!intent.isFile()) throw new IOException("缺少剧本保存记录 " + intent);
            try (DataInputStream data = new DataInputStream(new FileInputStream(intent))) {
                int format = data.readInt();
                if (format != MANIFEST && format != IMPORT_MANIFEST && format != PROVINCE_MANIFEST) {
                    throw new IOException("无效的剧本保存记录 " + intent);
                }
                hadLocal = data.readBoolean();
                hadIndex = data.readBoolean();
                withProvinceStats = format == PROVINCE_MANIFEST;
                imported = format == IMPORT_MANIFEST || withProvinceStats && data.readBoolean();
                written.clear();
                for (String part : required) {
                    if (imported && !data.readBoolean()) continue;
                    byte[] expected = new byte[32];
                    data.readFully(expected);
                    written.put(part, expected);
                }
                if (withProvinceStats) {
                    byte[] expected = new byte[32];
                    data.readFully(expected);
                    written.put(provinceStats(), expected);
                }
                if (imported && (!written.containsKey(tag) || !written.containsKey(tag + "_PD")
                        || !written.containsKey(tag + "_INFO.json"))) {
                    throw new IOException("导入记录缺少剧本主档、归属表或元数据 " + intent);
                }
                if (data.read() != -1) throw new IOException("剧本保存记录长度不符 " + intent);
            }
        }

        void recover() throws IOException {
            if (!exists(work)) return;
            if (!exists(intent)) {
                if (exists(old)) {
                    restoreBackupWithoutRecord();
                    throw new IOException("保存记录缺失，已恢复上一代剧本 " + target);
                }
                delete(work);
                return;
            }
            try {
                readIntent();
            } catch (IOException failure) {
                if (exists(old)) {
                    try {
                        restoreBackupWithoutRecord();
                    } catch (IOException | RuntimeException cleanup) {
                        failure.addSuppressed(cleanup);
                    }
                }
                throw failure;
            }
            if (!exists(stage) && exists(target)) {
                try {
                    validate(target);
                    ScenarioIndex399s.registerIndex(directory, tag);
                    DirectorySync399s.sync(index.getParentFile());
                } catch (IOException | RuntimeException failure) {
                    try {
                        rollback();
                    } catch (IOException | RuntimeException cleanup) {
                        failure.addSuppressed(cleanup);
                    }
                    throw failure;
                }
                committed = true;
                finish();
                return;
            }
            rollback();
        }

        private void restoreBackupWithoutRecord() throws IOException {
            hadLocal = true;
            hadIndex = exists(oldIndex);
            rollback();
        }

        boolean abort(Exception failure) {
            if (!started || committed) return false;
            try {
                if (exists(intent)) rollback();
                else delete(work);
                return hadLocal && target.isDirectory();
            } catch (IOException | RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
                return false;
            }
        }

        private void rollback() throws IOException {
            File restore = exists(old) ? old : null;
            if (!exists(stage) && exists(target)) {
                if (hadLocal && restore == null) {
                    if (!exists(previous)) throw new IOException("无法找到上一代剧本 " + target);
                    restore = previous;
                }
                move(target, stage);
            }
            if (restore != null) move(restore, target);
            else if (hadLocal && !exists(target)) throw new IOException("无法找到上一代剧本 " + target);
            restoreIndex();
            delete(work);
        }

        private void restoreIndex() throws IOException {
            String before = hadIndex ? readIndex(oldIndex) : "";
            boolean expected = hasIndexTag(before);
            boolean present = exists(index);
            String current = present ? readIndex(index) : "";
            if (hasIndexTag(current) == expected) return;
            String updated;
            if (expected) {
                updated = current + (current.isEmpty() || current.endsWith(";") ? "" : ";") + tag + ";";
            } else {
                List<String> retained = new ArrayList<String>();
                for (String item : current.split(";", -1)) {
                    if (!isIndexTag(item)) retained.add(item);
                }
                updated = joinIndex(retained);
            }
            if (!hadIndex && updated.trim().isEmpty()) {
                if (!index.delete()) throw new IOException("无法恢复剧本索引 " + index);
            } else {
                SaveSafe.writeString(new FileHandle(index), updated, false, "UTF-8");
            }
            DirectorySync399s.sync(index.getParentFile());
        }

        private String readIndex(File file) throws IOException {
            if (!file.isFile() || !file.canRead()) throw new IOException("无法读取剧本索引 " + file);
            return new FileHandle(file).readString("UTF-8");
        }

        private boolean isIndexTag(String item) throws IOException {
            return item.equals(tag) || (item.trim().equals(tag)
                    && !exists(child(target.getParentFile(), item)));
        }

        private boolean hasIndexTag(String text) throws IOException {
            for (String item : text.split(";", -1)) if (isIndexTag(item)) return true;
            return false;
        }

        private String joinIndex(List<String> entries) {
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < entries.size(); i++) {
                if (i > 0) result.append(';');
                result.append(entries.get(i));
            }
            return result.toString();
        }

        private void finish() {
            try {
                if (exists(old)) {
                    DirectorySync399s.mkdirs(previous.getParentFile());
                    delete(previous);
                    move(old, previous);
                }
                if (exists(intent) && !intent.delete()) throw new IOException("无法清理剧本提交记录 " + intent);
                delete(work);
            } catch (IOException | RuntimeException failure) {
                report("剧本已保存，旧代待归档 " + target, failure);
            }
        }
    }
}
