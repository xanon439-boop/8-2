package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class OwnerRecovery399s {
    private static final String SUFFIX = "_PD";
    private static final String MANIFEST_SUFFIX = "_OWNER_RECOVERY.json";
    private static final String BACKUP_DIR = ".owner-recovery";

    private OwnerRecovery399s() {}

    static Set<String> bundledTags(String directory, Set<String> original) {
        FileHandle extra = Gdx.files.internal(directory + "Age_of_Civilizations.owner-recovery");
        if (!extra.exists()) return original;
        Set<String> result = new LinkedHashSet<>(original);
        for (Object entry : ScenarioIndex399s.indexTags(directory, extra.readString("UTF-8"), true, original)) {
            String tag = (String) entry;
            if (ScenarioIndex399s.isTag(tag)
                    && Gdx.files.internal(directory + tag + "/" + tag + MANIFEST_SUFFIX).exists()) {
                result.add(tag);
            }
        }
        return result;
    }

    static Object read(Game game, FileHandle file, Scenario_GameData main, boolean startup)
            throws IOException, ClassNotFoundException {
        byte[] bytes = file.readBytes();
        Object value = CFG.deserialize(bytes);
        if (startup && file.type().name().equals("Local") && value instanceof Scenario_GameData_Province2) {
            Scenario_GameData_Province2 owners = (Scenario_GameData_Province2) value;
            List<Integer> rows = owners.getProvinceOwners();
            if (rows != null && rows.size() < game.getProvincesSize()) recover(game, file, main, owners, bytes);
        }
        return value;
    }

    private static synchronized void recover(Game game, FileHandle file, Scenario_GameData main,
            Scenario_GameData_Province2 owners, byte[] bytes) throws IOException, ClassNotFoundException {
        String map = "map/" + CFG.map.getFile_ActiveMap_Path();
        String directory = map + "scenarios/";
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        String tag = scenarios.getScenarioTag(row);
        if (!ScenarioIndex399s.isTag(tag) || scenarios.getScenarioIsInternal(row)) return;
        String root = directory + tag + "/";
        String base = root + tag;
        if (!file.path().equals(base + SUFFIX)) return;
        FileHandle manifestFile = Gdx.files.internal(base + MANIFEST_SUFFIX);
        if (!manifestFile.exists()) return;
        Manifest manifest = new Manifest(manifestFile, tag);
        List<Integer> original = owners.getProvinceOwners();
        if (original.size() != manifest.sourceCount) return;

        String liveShape = ResourceDeposits.stableGeometry(game);
        String liveMap = ResourceDeposits.mapKey(game);
        if (liveShape == null || liveMap == null || !manifest.targetLayout.equals(liveMap + ":shape-" + liveShape)
                || manifest.targetCount != game.getProvincesSize()) {
            throw invalid("恢复清单与当前地图几何不符 " + manifestFile.path());
        }
        String sourceLayout = layout(main.depositsMapKey);
        boolean archive = sourceLayout.equals(manifest.legacyLayout)
                || (sourceLayout.isEmpty() && manifest.archiveUnmarked);
        if (!archive && !sourceLayout.equals(manifest.targetLayout)) {
            throw invalid("无法证明本地主档的地图布局 " + sourceLayout + " · " + base);
        }
        roster(main, Collections.<String, String>emptyMap(), base);
        checkOwners(original, main.getCivSize(), base + SUFFIX);

        if (!ScenarioIndex399s.bundledTags(directory).contains(tag)) {
            throw invalid("内置剧本尚未在原生索引登记 Internal " + directory + "Age_of_Civilizations · " + tag);
        }
        Donor donor = new Donor(manifest, directory, tag, root, base);
        File mapDirectory = Gdx.files.local(map).file().getCanonicalFile();
        File scenariosDirectory = new File(mapDirectory, "scenarios");
        File localScenario = new File(scenariosDirectory, tag);
        File localMain = new File(localScenario, tag);
        File localOwners = new File(localScenario, tag + SUFFIX);
        if (!scenariosDirectory.equals(scenariosDirectory.getCanonicalFile())
                || !localScenario.equals(localScenario.getCanonicalFile())
                || !localMain.equals(localMain.getCanonicalFile()) || !localMain.isFile()
                || !localOwners.equals(file.file().getCanonicalFile()) || !localOwners.isFile()) {
            throw invalid("无法确认真实本地归属文件 " + file.path());
        }
        requireUnchanged(localOwners, bytes);
        requireSameMain(localMain, main);

        if (archive) {
            File backup = reserveBackup(mapDirectory, tag);
            File archived = new File(backup, tag);
            requireSameMain(localMain, main);
            requireUnchanged(localOwners, bytes);
            if (archived.exists() || !localScenario.renameTo(archived)) {
                throw invalid("无法原子保全本地剧本 " + localScenario + " · " + archived);
            }
            try {
                syncMove(backup, scenariosDirectory);
            } catch (IOException failure) {
                throw new IOException("本地旧剧本已保全。目录同步失败，请核对备份并重启 · " + archived, failure);
            }
            throw invalid("本地旧剧本已保全，请重启一次读取内置剧本。备份 · " + archived);
        }

        int[] slots = slots(main, donor.main, donor.owners, manifest.aliases, base);
        List<Integer> tail = new ArrayList<>(manifest.targetCount - original.size());
        for (int id = original.size(); id < manifest.targetCount; id++) tail.add(slots[donor.owners.get(id)]);
        original.addAll(tail);
        checkOwners(original, main.getCivSize(), base + SUFFIX);
        byte[] extended = CFG.serialize(owners);
        Object check = CFG.deserialize(extended);
        if (!(check instanceof Scenario_GameData_Province2)
                || !original.equals(((Scenario_GameData_Province2) check).getProvinceOwners())) {
            throw invalid("无法验证新归属表 " + base + SUFFIX);
        }

        File backup = reserveBackup(mapDirectory, tag);
        File saved = new File(backup, tag + SUFFIX);
        if (!saved.createNewFile()) throw invalid("无法独占创建原归属备份 " + saved);
        writeDurable(saved, bytes);
        DirectorySync399s.sync(backup);
        try {
            replace(localOwners, bytes, extended, localMain, main);
        } catch (IOException | ClassNotFoundException | RuntimeException failure) {
            throw new IOException("未能完成归属恢复。原归属表备份 · " + saved + " · " + failure.getMessage(), failure);
        }
        ScenarioMapFiles.report("已恢复 " + tail.size() + " 个地块，本地原归属表备份 " + saved);
    }

    private static void checkOwners(List<?> owners, int civs, String path) throws IOException {
        int id = 0;
        for (Object owner : owners) {
            if (!(owner instanceof Integer) || (Integer) owner < 0 || (Integer) owner > civs) {
                throw invalid("归属表的地块 " + id + " 指向无效国家槽位 · " + path);
            }
            id++;
        }
    }

    private static int[] slots(Scenario_GameData local, Scenario_GameData donor, List<Integer> owners, Map<String, String> aliases,
            String path) throws IOException {
        Map<String, Integer> localSlots = roster(local, aliases, path);
        Map<String, Integer> donorSlots = roster(donor, aliases, "Internal " + path);
        java.util.Set<Integer> used = new java.util.HashSet<>(owners);
        int[] result = new int[donorSlots.size() + 1];
        for (Map.Entry<String, Integer> entry : donorSlots.entrySet()) {
            Integer target = localSlots.get(entry.getKey());
            if (target == null && used.contains(entry.getValue())) {
                throw invalid("本地主档没有供体地块正在使用的国家标签 " + entry.getKey() + " · " + path);
            }
            if (target != null) result[entry.getValue()] = target;
        }
        return result;
    }

    private static Map<String, Integer> roster(Scenario_GameData data, Map<String, String> aliases, String path)
            throws IOException {
        Map<String, Integer> slots = new HashMap<>();
        for (int id = 0; id < data.getCivSize(); id++) {
            String tag = data.getCivTag(id);
            if (tag == null || tag.isEmpty()) throw invalid("国家标签为空 · " + path);
            String canonical = aliases.containsKey(tag) ? aliases.get(tag) : tag;
            if (slots.put(canonical, id + 1) != null) throw invalid("国家标签或别名重复 " + tag + " · " + path);
        }
        if (slots.isEmpty()) throw invalid("缺少国家标签 · " + path);
        return slots;
    }

    private static String layout(String key) {
        if (key == null) return "";
        int divider = key.indexOf('|');
        return divider < 0 ? key : key.substring(0, divider);
    }

    private static File reserveBackup(File map, String tag) throws IOException {
        File parent = new File(map, BACKUP_DIR);
        if (!parent.equals(parent.getCanonicalFile())) throw invalid("恢复备份目录指向其他位置 " + parent);
        DirectorySync399s.mkdirs(parent);
        File backup = new File(parent, tag + "-" + UUID.randomUUID());
        if (!backup.mkdir()) throw invalid("无法独占创建恢复备份目录 " + backup);
        DirectorySync399s.sync(parent);
        return backup;
    }

    private static void requireUnchanged(File target, byte[] original) throws IOException {
        if (!Arrays.equals(original, new FileHandle(target).readBytes())) {
            throw invalid("读取后本地归属表已改变，请关闭其他编辑并重试 " + target);
        }
    }

    private static void requireSameMain(File file, Scenario_GameData selected) throws IOException, ClassNotFoundException {
        Object value = CFG.deserialize(new FileHandle(file).readBytes());
        if (!(value instanceof Scenario_GameData)) throw invalid("本地主档格式已改变 " + file);
        Scenario_GameData current = (Scenario_GameData) value;
        if (!layout(current.depositsMapKey).equals(layout(selected.depositsMapKey))
                || current.getCivSize() != selected.getCivSize()) {
            throw invalid("本地主档地图布局或国家槽已改变 " + file);
        }
        for (int slot = 0; slot < current.getCivSize(); slot++) {
            if (!selected.getCivTag(slot).equals(current.getCivTag(slot))) {
                throw invalid("本地主档国家槽位顺序已改变 " + file);
            }
        }
    }

    private static void writeDurable(File target, byte[] bytes) throws IOException {
        try (FileOutputStream output = new FileOutputStream(target)) {
            output.write(bytes);
            output.getFD().sync();
        }
    }

    private static void syncMove(File destination, File source) throws IOException {
        DirectorySync399s.sync(destination);
        DirectorySync399s.sync(source);
    }

    private static void replace(File target, byte[] original, byte[] extended, File main, Scenario_GameData selected)
            throws IOException, ClassNotFoundException {
        File parent = target.getParentFile();
        File stage = File.createTempFile(".owner-recovery-", ".tmp", parent);
        try {
            writeDurable(stage, extended);
            requireSameMain(main, selected);
            requireUnchanged(target, original);
            if (!stage.renameTo(target)) throw invalid("无法原子替换本地归属表 " + target);
            DirectorySync399s.sync(parent);
        } catch (IOException | ClassNotFoundException | RuntimeException failure) {
            if (stage.exists() && !stage.delete()) failure.addSuppressed(invalid("无法移除临时文件 " + stage));
            throw failure;
        }
    }

    private static IOException invalid(String message) {
        return new IOException(message);
    }

    private static final class Donor {
        final Scenario_GameData main;
        final List<Integer> owners;

        Donor(Manifest manifest, String directory, String tag, String root, String base)
                throws IOException, ClassNotFoundException {
            ScenarioIndex399s.readInfo(directory, tag, true);
            byte[] primary = null;
            byte[] province = null;
            for (Map.Entry<?, ?> entry : manifest.hashes.entrySet()) {
                String name = (String) entry.getKey();
                FileHandle file = Gdx.files.internal(root + name);
                if (!file.exists()) throw invalid("缺少已登记的内置供体文件 Internal " + file.path());
                byte[] data = file.readBytes();
                if (!sha256(data).equals(entry.getValue())) throw invalid("内置供体文件校验不符 Internal " + file.path());
                if (name.equals(tag)) primary = data;
                if (name.equals(tag + SUFFIX)) province = data;
            }
            Object data = CFG.deserialize(primary);
            if (!(data instanceof Scenario_GameData)) throw invalid("内置供体主档格式无效 Internal " + base);
            main = (Scenario_GameData) data;
            if (!manifest.targetLayout.equals(layout(main.depositsMapKey))) {
                throw invalid("内置供体布局与恢复清单不符 Internal " + base);
            }
            roster(main, manifest.aliases, "Internal " + base);
            data = CFG.deserialize(province);
            if (!(data instanceof Scenario_GameData_Province2)) throw invalid("内置供体归属格式无效 Internal " + base + SUFFIX);
            owners = ((Scenario_GameData_Province2) data).getProvinceOwners();
            if (owners == null || owners.size() != manifest.targetCount) {
                throw invalid("内置供体归属表长度不符 Internal " + base + SUFFIX);
            }
            checkOwners(owners, main.getCivSize(), "Internal " + base + SUFFIX);
        }
    }

    private static String sha256(byte[] data) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder result = new StringBuilder(64);
            for (byte value : hash) {
                result.append(Character.forDigit((value >>> 4) & 0xf, 16));
                result.append(Character.forDigit(value & 0xf, 16));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("无法校验 SHA-256", failure);
        }
    }

    private static final class Manifest {
        final int sourceCount;
        final int targetCount;
        final String targetLayout;
        final String legacyLayout;
        final boolean archiveUnmarked;
        final Map<String, String> aliases = new HashMap<>();
        final Map<?, ?> hashes;

        Manifest(FileHandle file, String tag) throws IOException {
            String path = "Internal " + file.path();
            Object value = PolicyFixes.parse(file.readString("UTF-8"));
            if (!(value instanceof Map)) throw invalid("恢复清单须为 JSON 对象 · " + path);
            Map<?, ?> data = (Map<?, ?>) value;
            if (number(data.get("version"), path) != 1 || !tag.equals(data.get("tag"))) {
                throw invalid("恢复清单版本或剧本标签无效 · " + path);
            }
            sourceCount = number(data.get("sourceCount"), path);
            targetLayout = geometry(data.get("targetLayout"), path);
            legacyLayout = geometry(data.get("legacyLayout"), path);
            targetCount = count(targetLayout);
            if (sourceCount <= 0 || sourceCount >= targetCount || count(legacyLayout) != sourceCount
                    || !targetLayout.split(":")[0].equals(legacyLayout.split(":")[0])) {
                throw invalid("恢复清单的地图大小不一致 · " + path);
            }
            value = data.get("archiveUnmarked");
            if (!(value instanceof Boolean)) throw invalid("恢复清单须明确未标记主档的保全选择 · " + path);
            archiveUnmarked = (Boolean) value;

            value = data.get("aliases");
            if (!(value instanceof List)) throw invalid("国家标签别名须为数组 · " + path);
            Set<String> seen = new HashSet<>();
            for (Object record : (List<?>) value) {
                if (!(record instanceof List) || ((List<?>) record).size() != 2) throw invalid("国家标签别名无效 · " + path);
                Object a = ((List<?>) record).get(0);
                Object b = ((List<?>) record).get(1);
                if (!(a instanceof String) || !(b instanceof String) || ((String) a).isEmpty() || ((String) b).isEmpty()
                        || !seen.add((String) a) || !seen.add((String) b)) {
                    throw invalid("国家标签别名重复或为空 · " + path);
                }
                aliases.put((String) b, (String) a);
            }

            value = data.get("donorSha256");
            if (!(value instanceof Map)) throw invalid("内置供体校验表无效 · " + path);
            hashes = (Map<?, ?>) value;
            for (Map.Entry<?, ?> entry : hashes.entrySet()) {
                if (!(entry.getKey() instanceof String) || !(entry.getValue() instanceof String)
                        || !((String) entry.getKey()).matches("[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*")
                        || Arrays.asList(((String) entry.getKey()).split("/")).contains("..")
                        || Arrays.asList(((String) entry.getKey()).split("/")).contains(".")
                        || !((String) entry.getValue()).matches("[0-9a-f]{64}")) {
                    throw invalid("内置供体校验条目无效 · " + path);
                }
            }
            for (String suffix : new String[]{"", SUFFIX, "_A", "_C", "_D", "_INFO.json", "_W"}) {
                if (!hashes.containsKey(tag + suffix)) throw invalid("恢复清单缺少内置供体 " + tag + suffix + " · " + path);
            }
        }

        private static String geometry(Object value, String path) throws IOException {
            if (!(value instanceof String) || !((String) value).matches("[^:|]+:[1-9][0-9]{0,7}:shape-[0-9a-f]{1,16}")) {
                throw invalid("恢复清单的地图几何标记无效 · " + path);
            }
            return (String) value;
        }

        private static int count(String geometry) {
            return Integer.parseInt(geometry.split(":")[1]);
        }

        private static int number(Object value, String path) throws IOException {
            if (!(value instanceof Number) || ((Number) value).doubleValue() != ((Number) value).intValue()) {
                throw invalid("恢复清单需要整数 · " + path);
            }
            return ((Number) value).intValue();
        }
    }
}
