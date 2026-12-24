package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 校验 KR 规则修复补件能被游戏内导入器正确处理。 */
public final class KrRulesFixProbe {
    private static final String TAG = "kaissreich";
    private static final String DIRECTORY = "map/Earth/scenarios/";
    private static final String ZIP_SCENARIO = "assets/" + DIRECTORY + TAG + "/";
    private static final String INDEX = "Age_of_Civilizations";
    private static final String RULES = TAG + "_RULES.json";
    private static final String EVENT = "events/" + TAG + "_E";
    private static final String FOCUS = TAG + "_FOCUSES.json";
    private static final String FOCUS_V399S3 = "release/v399s3-file-authority/kaissreich_6596_文件化完整剧本.zip";
    private static final List<String> NAMES = List.of(TAG, TAG + "_INFO.json",
            TAG + "_OWNER_RECOVERY.json", RULES, EVENT);

    private static Path root;
    private static Path fixDir;
    private static Path fullZip;
    private static Map<String, byte[]> good = new TreeMap<>();
    private static Map<String, byte[]> bad = new TreeMap<>();
    private static int caseNumber = 0;

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static String digest(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    private static Map<String, String> snapshot(Path directory) throws Exception {
        Map<String, String> files = new TreeMap<>();
        if (!Files.isDirectory(directory)) return files;
        try (var paths = Files.walk(directory)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                files.put(directory.relativize(file).toString(), digest(Files.readAllBytes(file)));
            }
        }
        return files;
    }

    private static byte[] entry(Path archive, String name) throws Exception {
        try (var zip = new ZipFile(archive.toFile())) {
            ZipEntry item = zip.getEntry(name);
            require(item != null, archive.getFileName() + " lacks " + name);
            try (var in = zip.getInputStream(item)) { return in.readAllBytes(); }
        }
    }

    private static Method entryPoint() throws Exception {
        var owner = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport");
        var method = owner.getDeclaredMethod("apply", String.class, String.class, boolean.class, java.io.InputStream.class);
        method.setAccessible(true);
        return method;
    }

    private static void apply(Method method, boolean internal, Path archive) throws Exception {
        try {
            method.invoke(null, DIRECTORY, TAG, internal,
                    new ByteArrayInputStream(Files.readAllBytes(archive)));
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof Exception cause) throw cause;
            throw failure;
        }
    }

    private static String rejection(Method method, boolean internal, Path archive) throws Exception {
        try {
            apply(method, internal, archive);
        } catch (IOException expected) {
            return String.valueOf(expected.getMessage());
        }
        throw new AssertionError("accepted " + archive.getFileName());
    }

    private static void extract(Path archive, Path target) throws Exception {
        try (var zip = new ZipFile(archive.toFile())) {
            for (ZipEntry item : zip.stream().filter(e -> !e.isDirectory()).toList()) {
                require(item.getName().startsWith(TAG + "/"), "unexpected fixture path " + item.getName());
                Path file = target.resolve(item.getName()).normalize();
                require(file.startsWith(target), "fixture path escaped");
                Files.createDirectories(file.getParent());
                try (var in = zip.getInputStream(item)) { Files.copy(in, file); }
            }
        }
    }

    private static final class Env {
        Path internal;
        Path local;
        Method method;
    }

    /** 新建独立 work 目录，解压完整剧本，可选把 internal 的 5 个文件换成坏版本。 */
    private static Env setup(boolean internalBad) throws Exception {
        Path work = fixDirWork(++caseNumber);
        var fixture = Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture");
        var constructor = fixture.getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        constructor.newInstance(work);
        CFG.map.select("Earth");
        var field = CFG.gameAges.getClass().getDeclaredField("iAgesSize");
        field.setAccessible(true);
        field.set(CFG.gameAges, 12);
        Env env = new Env();
        env.internal = Files.createDirectories(work.resolve("internal").resolve(DIRECTORY));
        env.local = work.resolve("local").resolve(DIRECTORY);
        extract(fullZip, env.internal);
        Files.writeString(env.internal.resolve(INDEX), TAG + ";");
        if (internalBad) {
            for (String name : NAMES) {
                Files.write(env.internal.resolve(TAG).resolve(name), bad.get(name));
            }
            Files.write(env.internal.resolve(TAG).resolve(FOCUS), bad.get(FOCUS));
        }
        CFG.game.initGameScenarios();
        env.method = entryPoint();
        return env;
    }

    private static Path workRoot;

    private static Path fixDirWork(int number) throws Exception {
        return workRoot.resolve("case" + number);
    }

    private static final String OWNER_RECOVERY = TAG + "_OWNER_RECOVERY.json";
    private static final String RULES_PACKAGE = "KR修复_仅规则导入包.zip";

    private static void checkRules(Path scenario) throws Exception {
        require(Arrays.equals(Files.readAllBytes(scenario.resolve(RULES)), good.get(RULES)), "RULES not correct");
    }

    /** 现场拼包：正确文件加 studio-base.json，基线为对应坏文件的 sha256。 */
    private static Path buildPackage(String file, List<String> names) throws Exception {
        Map<String, byte[]> files = new TreeMap<>();
        StringBuilder manifest = new StringBuilder("{\"version\":1,\"map\":\"Earth\",\"tag\":\"" + TAG + "\",\"files\":{");
        boolean first = true;
        for (String name : names) {
            files.put(ZIP_SCENARIO + name, good.get(name));
            manifest.append(first ? "" : ",").append("\"").append(ZIP_SCENARIO + name).append("\":\"")
                    .append(digest(bad.get(name))).append("\"");
            first = false;
        }
        files.put("studio-base.json", manifest.append("}}").toString().getBytes(StandardCharsets.UTF_8));
        Path path = workRoot.resolve(file);
        Files.createDirectories(workRoot);
        try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(path))) {
            for (var item : files.entrySet()) {
                out.putNextEntry(new ZipEntry(item.getKey()));
                out.write(item.getValue());
                out.closeEntry();
            }
        }
        return path;
    }

    private static void caseA() throws Exception {
        Env env = setup(true);
        Map<String, String> internal = snapshot(env.internal);
        apply(env.method, true, fixDir.resolve(RULES_PACKAGE));
        Path local = env.local.resolve(TAG);
        checkRules(local);
        for (String name : List.of(TAG, TAG + "_INFO.json", EVENT)) {
            require(Arrays.equals(Files.readAllBytes(local.resolve(name)), bad.get(name)),
                    "A " + name + " differs from old internal");
        }
        require(internal.equals(snapshot(env.internal)), "A internal changed");
        System.out.println("PASS A internal bad, rules-only package: local RULES correct, main/_E/INFO equal old internal");
        // B
        Map<String, String> before = snapshot(env.local);
        apply(env.method, false, fixDir.resolve(RULES_PACKAGE));
        require(before.equals(snapshot(env.local)), "B local snapshot changed");
        checkRules(local);
        System.out.println("PASS B second rules-only import on local scenario is idempotent");
        // C
        Files.write(local.resolve(RULES), "{\"catalogs\":{}}".getBytes(StandardCharsets.UTF_8));
        Map<String, String> edited = snapshot(env.local);
        String message = rejection(env.method, false, fixDir.resolve(RULES_PACKAGE));
        require(message.contains("已改变"), "C rejection message: " + message);
        require(edited.equals(snapshot(env.local)), "C local changed by rejected import");
        System.out.println("PASS C rules-only package rejected after local RULES edited (" + message + ")");
    }

    private static void caseA2A3() throws Exception {
        Env env = setup(true);
        Map<String, String> internal = snapshot(env.internal);
        String message = rejection(env.method, true, buildPackage("a2.zip", List.of(TAG)));
        require(message.contains("国家槽数量"), "A2 rejection message: " + message);
        require(internal.equals(snapshot(env.internal)) && !Files.exists(env.local.resolve(TAG)), "A2 files changed");
        System.out.println("PASS A2 package with correct main rejected on old internal main (" + message + ")");
        String events = rejection(env.method, true, buildPackage("a3.zip", List.of(EVENT)));
        require(events.contains("国家槽"), "A3 rejection message: " + events);
        require(internal.equals(snapshot(env.internal)) && !Files.exists(env.local.resolve(TAG)), "A3 files changed");
        System.out.println("PASS A3 package with correct _E rejected on old internal main (" + events + ")");
    }

    private static void caseGHI() throws Exception {
        Env env = setup(true);
        Path shipped = fixDir.resolve("KR修复_国策导入包.zip");
        require(Arrays.equals(entry(shipped, ZIP_SCENARIO + FOCUS), good.get(FOCUS)), "shipped focus package content");
        // 同构测试包：基线为 v399s3 原版国策（671559 字节）的 sha256
        Path test = buildPackage("g.zip", List.of(FOCUS));
        Map<String, String> internal = snapshot(env.internal);
        apply(env.method, true, test);
        Path local = env.local.resolve(TAG);
        require(Arrays.equals(Files.readAllBytes(local.resolve(FOCUS)), good.get(FOCUS)), "G focus not correct");
        require(Arrays.equals(Files.readAllBytes(local.resolve(TAG)), bad.get(TAG)), "G main must stay old");
        require(internal.equals(snapshot(env.internal)), "G internal changed");
        System.out.println("PASS G internal bad (v399s3 focuses), focus package: local FOCUSES correct, main still old");
        Map<String, String> before = snapshot(env.local);
        apply(env.method, false, test);
        require(before.equals(snapshot(env.local)), "H local changed");
        System.out.println("PASS H second focus import is idempotent");
        apply(env.method, false, fixDir.resolve(RULES_PACKAGE));
        checkRules(local);
        require(Arrays.equals(Files.readAllBytes(local.resolve(FOCUS)), good.get(FOCUS)), "I focus lost");
        System.out.println("PASS I rules-only package imports after the focus package, both correct");
    }

    private static void caseD() throws Exception {
        Env env = setup(false);
        // 完整剧本 ZIP 里的规则与国策还是旧树名，这里换成仓库当前的正确版本
        Files.write(env.internal.resolve(TAG).resolve(RULES), good.get(RULES));
        Files.write(env.internal.resolve(TAG).resolve(FOCUS), good.get(FOCUS));
        apply(env.method, true, fixDir.resolve(RULES_PACKAGE));
        checkRules(env.local.resolve(TAG));
        System.out.println("PASS D internal correct, rules-only package import");
    }

    /** 模拟当前 DEX 的回退：小写标签精确匹配，再取下划线前部分，最后 any。 */
    private static String treeFor(JsonValue trees, String tag) {
        String lower = tag.toLowerCase(java.util.Locale.ROOT);
        if (trees.get(lower) != null) return lower;
        int cut = lower.indexOf('_');
        if (cut > 0 && trees.get(lower.substring(0, cut)) != null) return lower.substring(0, cut);
        return "any";
    }

    private static void caseJ() throws Exception {
        for (Path archive : List.of(fixDir.resolve("KR修复_国策导入包.zip"), fixDir.resolve("KR修复_APK覆盖包.zip"))) {
            String text = new String(entry(archive, ZIP_SCENARIO + FOCUS), StandardCharsets.UTF_8);
            JsonValue trees = new JsonReader().parse(text).get("trees");
            require(trees.get("rus1") != null && trees.get("rus1").size == 450, "J rus1 size in " + archive.getFileName());
            require(trees.get("cangv") != null && trees.get("cangv").size == 104, "J cangv size in " + archive.getFileName());
            require(trees.get("rus") == null && trees.get("can") == null, "J old tree names in " + archive.getFileName());
            Map<String, String> expected = new java.util.LinkedHashMap<>();
            expected.put("RUS1_国", "rus1");
            expected.put("RUS1_社", "rus1");
            expected.put("CANGV_贸", "cangv");
            expected.put("GER_保", "ger");
            expected.put("JAP_保", "jap");
            for (var item : expected.entrySet()) {
                require(treeFor(trees, item.getKey()).equals(item.getValue()),
                        "J " + item.getKey() + " resolves to " + treeFor(trees, item.getKey()));
            }
        }
        System.out.println("PASS J focus package and APK package have rus1/cangv trees, labels RUS1_国 RUS1_社 CANGV_贸 GER_保 JAP_保 resolve to dedicated trees");
    }

    private static void caseE() throws Exception {
        JsonValue rules = new JsonReader().parse(new String(good.get(RULES), StandardCharsets.UTF_8));
        require(rules.get("canonicalTags") != null && "RUS".equals(rules.get("canonicalTags").getString("RUS1")),
                "E canonicalTags.RUS1");
        require(rules.get("focusTrees") != null
                && "rus1".equals(rules.get("focusTrees").get("RUS").get(0).getString("tree")), "E focusTrees.RUS[0].tree");
        require("cangv".equals(rules.get("focusTrees").get("CAN").get(0).getString("tree")), "E focusTrees.CAN[0].tree");
        JsonValue old = new JsonReader().parse(new String(bad.get(RULES), StandardCharsets.UTF_8));
        require(old.get("canonicalTags") == null && old.get("focusTrees") == null, "E old rules have new keys");
        System.out.println("PASS E correct RULES has canonicalTags/focusTrees, legacy RULES has neither");
    }

    private static void caseF() throws Exception {
        Env env = setup(false);
        Map<String, String> before = snapshot(env.internal);
        Map<String, String> localBefore = snapshot(env.local);
        Path old = root.resolve("release/v399s5-party-legacy/KR-Old-Earth-Party-Import.zip");
        String message = rejection(env.method, true, old);
        require(before.equals(snapshot(env.internal)) && localBefore.equals(snapshot(env.local)),
                "F files changed after rejection");
        System.out.println("PASS F legacy 72-byte rules package rejected (" + message + ")");
    }

    public static void main(String[] args) throws Exception {
        require(args.length == 4, "usage work full.zip fixDir repoRoot");
        workRoot = Path.of(args[0]);
        fullZip = Path.of(args[1]);
        fixDir = Path.of(args[2]);
        root = Path.of(args[3]);
        Path game = root.resolve("release/v399s6/AoC2-v399s6-Game.zip");
        Path s3 = root.resolve("release/v399s3-local-owner-recovery/AoC2_v399s3_本地4397归属恢复.zip");
        Path oldParty = root.resolve("release/v399s5-party-legacy/KR-Old-Earth-Party-Import.zip");
        for (String name : NAMES) {
            good.put(name, entry(game, ZIP_SCENARIO + name));
            bad.put(name, name.equals(RULES) ? entry(oldParty, ZIP_SCENARIO + name) : entry(s3, ZIP_SCENARIO + name));
        }
        bad.put(FOCUS, entry(root.resolve(FOCUS_V399S3), TAG + "/" + FOCUS));
        // 国策与规则已把树名改为 rus1/cangv，正确版本取仓库当前文件，不再等于 v399s6 Game 包
        good.put(FOCUS, Files.readAllBytes(root.resolve("assets/" + DIRECTORY + TAG + "/" + FOCUS)));
        good.put(RULES, Files.readAllBytes(root.resolve("assets/" + DIRECTORY + TAG + "/" + RULES)));
        require(bad.get(FOCUS).length == 671559, "v399s3 focuses must be 671559 bytes");
        require(bad.get(RULES).length == 72, "legacy RULES must be 72 bytes");
        caseE();
        caseJ();
        caseA();
        caseA2A3();
        caseGHI();
        caseD();
        caseF();
        System.out.println("ALL PASS");
    }
}
