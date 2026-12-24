package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.SerializationException;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class ScenarioIndex399s {
    private static final String INDEX = "Age_of_Civilizations";
    private static final String UTF8 = "UTF-8";

    private ScenarioIndex399s() {}

    private static String directory() {
        return "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/";
    }

    // 与 LocalIndex 共用的方法采用包可见性，避免 Java 8 在 DEX 中生成访问桥。
    static boolean isTag(String tag) {
        return tag != null && !tag.isEmpty() && !tag.equals(".") && !tag.equals("..")
                && !tag.equals(INDEX) && tag.indexOf(';') < 0 && tag.indexOf('/') < 0
                && tag.indexOf('\\') < 0 && tag.indexOf('\0') < 0;
    }

    private static Set<String> bundledTags(String directory) {
        if (CFG.isDesktop()) {
            Set<String> tags = new LinkedHashSet<>();
            for (Object entry : CFG.getFileNames(directory)) tags.add((String) entry);
            tags.remove(INDEX);
            return tags;
        }
        FileHandle source = Gdx.files.internal(directory + INDEX);
        Set<String> empty = Collections.emptySet();
        return source.exists() ? indexTags(directory, source.readString(UTF8), true, empty) : empty;
    }

    static Set<String> indexTags(String directory, String text, boolean internal, Set<String> bundled) {
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String entry : text.split(";")) {
            String tag = entry.trim();
            if (!entry.equals(tag) && isTag(entry)) {
                String path = directory + entry;
                if (internal) {
                    if (Gdx.files.internal(path + "/" + entry + "_INFO.json").exists()) tag = entry;
                } else {
                    try {
                        if (localExists(Gdx.files.local(path)) || (bundled.contains(entry)
                                && (!isTag(tag) || !localExists(Gdx.files.local(directory + tag))))) {
                            tag = entry;
                        }
                    } catch (IOException failure) {
                        report("保留无法核对的本地剧本索引项 " + path, failure);
                        tag = entry;
                    }
                }
            }
            if (!tag.isEmpty()) tags.add(tag);
        }
        return tags;
    }

    static synchronized Rows read() {
        String directory = directory();
        Set<String> internalTags = bundledTags(directory);
        LinkedHashMap<String, Row> rows = new LinkedHashMap<>();
        for (String tag : internalTags) rows.put(tag, row(directory, tag, true, false));
        if (CFG.readLocalFiles()) {
            try {
                LocalIndex index = new LocalIndex(directory, internalTags);
                index.removeCopies(directory, internalTags);
                for (String tag : index.tags) {
                    Row local = row(directory, tag, false, internalTags.contains(tag));
                    if (local != null) rows.put(tag, local);
                }
                try {
                    index.writeIfChanged();
                } catch (GdxRuntimeException failure) {
                    report("无法更新本地剧本索引 " + index.file.path(), failure);
                }
            } catch (IOException | GdxRuntimeException failure) {
                report("无法读取本地剧本索引 " + directory + INDEX, failure);
            }
        }
        return new Rows(rows.values());
    }

    static synchronized void updateIndex() throws IOException {
        String directory = directory();
        String tag = CFG.CREATE_SCENARIO_GAME_DATA_TAG;
        if (!isTag(tag)) throw new IOException("无效的剧本标签 " + tag);
        readInfo(directory, tag, false);
        Set<String> bundled = bundledTags(directory);
        if (bundled.contains(tag)) requireOverrideParts(directory, tag);
        LocalIndex index = new LocalIndex(directory, bundled);
        index.removeCopies(directory, bundled);
        index.tags.add(tag);
        index.writeIfChanged();
    }

    private static Row row(String directory, String tag, boolean internal, boolean verifyOverride) {
        try {
            if (!isTag(tag)) throw new IOException("无效的剧本标签 " + tag);
            CFG$Data_Scenario_Info info = readInfo(directory, tag, internal);
            if (verifyOverride) requireOverrideParts(directory, tag);
            return new Row(tag, internal, info);
        } catch (IOException | GdxRuntimeException failure) {
            report((internal ? "内置" : "本地") + "剧本记录无效 " + directory + tag, failure);
            return null;
        }
    }

    private static void requireOverrideParts(String directory, String tag) throws IOException {
        String base = directory + tag + "/" + tag;
        readableLocalFile(Gdx.files.local(base));
        readableLocalFile(Gdx.files.local(base + "_PD"));
        readableLocalFile(Gdx.files.local(base + "_W"));
    }

    static File readableLocalFile(FileHandle handle) throws IOException {
        File file = handle.file();
        if (!file.isFile() || !file.canRead()) throw new IOException("无法读取本地剧本文件 " + handle.path());
        return file;
    }

    @SuppressWarnings("unchecked")
    private static CFG$Data_Scenario_Info readInfo(String directory, String tag, boolean internal) throws IOException {
        String path = directory + tag + "/" + tag + "_INFO.json";
        FileHandle file = internal ? Gdx.files.internal(path) : new FileHandle(readableLocalFile(Gdx.files.local(path)));
        Json json = new Json();
        json.setElementType(CFG$ConfigScenarioInfo.class, "Data_Scenario_Info", CFG$Data_Scenario_Info.class);
        Object parsed;
        try {
            // JsonReader 负责在读取完成或失败后关闭 reader。
            parsed = json.fromJson(CFG$ConfigScenarioInfo.class, file.reader(UTF8));
        } catch (GdxRuntimeException | SerializationException failure) {
            throw new IOException("无法解析剧本元数据 " + path, failure);
        }
        if (!(parsed instanceof CFG$ConfigScenarioInfo)) throw new IOException("无效的剧本元数据 " + path);
        CFG$ConfigScenarioInfo config = (CFG$ConfigScenarioInfo) parsed;
        if (config.Data_Scenario_Info == null || config.Data_Scenario_Info.size() != 1) {
            throw new IOException("剧本元数据必须有一条记录 " + path);
        }
        Object entry = config.Data_Scenario_Info.get(0);
        if (!(entry instanceof CFG$Data_Scenario_Info)) throw new IOException("无效的剧本记录 " + path);
        CFG$Data_Scenario_Info info = (CFG$Data_Scenario_Info) entry;
        if (info.Name == null || info.Author == null || info.Wiki == null) {
            throw new IOException("剧本元数据不完整 " + path);
        }
        return info;
    }

    static boolean localExists(FileHandle handle) throws IOException {
        File file = handle.file().getAbsoluteFile();
        if (file.exists()) return true;
        File parent = file.getParentFile();
        while (parent != null && !parent.exists()) {
            file = parent;
            parent = file.getParentFile();
        }
        if (parent != null && parent.isDirectory() && parent.canExecute()) {
            String[] entries = parent.list();
            if (entries != null && !Arrays.asList(entries).contains(file.getName())) return false;
        }
        throw new IOException("无法确认本地剧本路径 " + handle.path());
    }

    static void report(String message, Exception failure) {
        Gdx.app.error("AoC2", message, failure);
    }

    static String selected(Game_Scenarios scenarios, boolean mapDefault) {
        int index = CFG.game.getScenarioID();
        return !mapDefault && index >= 0 && index < scenarios.lScenarios_TagsList.size()
                ? scenarios.getScenarioTag(index) : null;
    }

    static void select(Game_Scenarios scenarios, boolean mapDefault, String previous, Rows rows) {
        List<?> tags = scenarios.lScenarios_TagsList;
        int index = tags.indexOf(previous);
        if (index < 0) index = tags.indexOf(rows.first);
        CFG.game.setScenarioID(index);
        if (mapDefault) {
            if (index < 0) throw new GdxRuntimeException("当前地图没有可读取的剧本，请检查 " + directory());
            CFG.game.updateDaultScenarioID_ForMap();
        }
    }

    private static final class LocalIndex {
        final FileHandle file;
        final String original;
        final Set<String> tags;

        LocalIndex(String directory, Set<String> bundled) throws IOException {
            file = Gdx.files.local(directory + INDEX);
            original = localExists(file) ? new FileHandle(readableLocalFile(file)).readString(UTF8) : null;
            tags = original == null ? new LinkedHashSet<String>() : indexTags(directory, original, false, bundled);
        }

        void removeCopies(String directory, Set<String> bundled) {
            for (String tag : bundled) {
                if (!isTag(tag) || !tags.contains(tag)) continue;
                try {
                    if (!localExists(Gdx.files.local(directory + tag))) tags.remove(tag);
                } catch (IOException failure) {
                    report("保留无法核对的本地剧本索引项 " + directory + tag, failure);
                }
            }
        }

        void writeIfChanged() {
            StringBuilder clean = new StringBuilder();
            for (String tag : tags) clean.append(tag).append(';');
            String text = clean.toString();
            if (original == null ? !text.isEmpty() : !original.equals(text)) {
                SaveSafe.writeString(file, text, false, UTF8);
            }
        }
    }

    private static final class Row implements Comparable<Row> {
        final String tag;
        final boolean internal;
        final CFG$Data_Scenario_Info info;

        Row(String tag, boolean internal, CFG$Data_Scenario_Info info) {
            this.tag = tag;
            this.internal = internal;
            this.info = info;
        }

        @Override public int compareTo(Row other) {
            return Integer.compare(other.info.Year, info.Year);
        }
    }

    static final class Rows {
        final List<String> tags = new ArrayList<>();
        final List<Boolean> internal = new ArrayList<>();
        final List<Integer> civs = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        final List<String> authors = new ArrayList<>();
        final List<String> wikis = new ArrayList<>();
        final List<Integer> ages = new ArrayList<>();
        final List<Integer> years = new ArrayList<>();
        final List<Integer> months = new ArrayList<>();
        final List<Integer> days = new ArrayList<>();
        final List<Integer> events = new ArrayList<>();
        final String first;

        Rows(Iterable<Row> entries) {
            List<Row> ordered = new ArrayList<>();
            for (Row row : entries) if (row != null) ordered.add(row);
            first = ordered.isEmpty() ? null : ordered.get(0).tag;
            // 原生按年份降序，同年保留收集顺序。
            Collections.sort(ordered);
            for (Row row : ordered) {
                tags.add(row.tag);
                internal.add(row.internal);
                civs.add(row.info.Civs);
                names.add(row.info.Name);
                authors.add(row.info.Author);
                wikis.add(row.info.Wiki);
                ages.add(row.info.Age);
                years.add(row.info.Year);
                months.add(row.info.Month);
                days.add(row.info.Day);
                events.add(row.info.iEventSize);
            }
        }
    }
}
