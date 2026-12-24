package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class FocusImportRecoveryProbe {
    private static final String TAG = "kaissreich";
    private static final String DIRECTORY = "map/Earth/scenarios/";
    private static final String ZIP_SCENARIO = "assets/" + DIRECTORY + TAG + "/";
    private static final String SHARED_ZIP = "assets/frontline/focuses.json";
    private static final String FOCUS = TAG + "_FOCUSES.json";
    private static final String INDEX = "Age_of_Civilizations";

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static String digest(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }

    private static byte[] zip(Map<String, byte[]> files) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(output)) {
            for (var file : files.entrySet()) {
                archive.putNextEntry(new ZipEntry(file.getKey()));
                archive.write(file.getValue());
                archive.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private static Method importEntryPoint() throws Exception {
        Class<?> owner = Class.forName("age.of.civilizations2.jakowski.lukasz.ScenarioStudioImport");
        Method method = owner.getDeclaredMethod("apply", String.class, String.class, boolean.class, java.io.InputStream.class);
        method.setAccessible(true);
        return method;
    }

    private static void applyImport(Method method, String tag, boolean internal, Map<String, byte[]> entries) throws Exception {
        try {
            method.invoke(null, DIRECTORY, tag, internal, new ByteArrayInputStream(zip(entries)));
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof Exception cause) throw cause;
            throw failure;
        }
    }

    private static void copyTree(Path source, Path destination) throws IOException {
        try (var stream = Files.walk(source)) {
            for (Path path : stream.toList()) {
                Path target = destination.resolve(source.relativize(path));
                if (Files.isDirectory(path)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(path, target);
                }
            }
        }
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void initFixture(Path work, Path assetsDir) throws Exception {
        var fixture = Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture");
        var constructor = fixture.getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        constructor.newInstance(work);
        CFG.map.select("Earth");
        setField(CFG.gameAges, "iAgesSize", 12);

        Path internalFrontline = Files.createDirectories(work.resolve("internal/frontline"));
        Files.copy(assetsDir.resolve("frontline/focuses.json"), internalFrontline.resolve("focuses.json"));

        Path internalScenarios = Files.createDirectories(work.resolve("internal").resolve(DIRECTORY));
        copyTree(assetsDir.resolve(DIRECTORY + TAG), internalScenarios.resolve(TAG));
        Files.writeString(internalScenarios.resolve(INDEX), TAG + ";");
        CFG.game.initGameScenarios();
    }

    public static void main(String[] args) throws Exception {
        require(args.length == 2, "usage: FocusImportRecoveryProbe WORK_DIR ASSETS_DIR");
        Path work = Path.of(args[0]);
        Path assetsDir = Path.of(args[1]);
        Path krFocusPath = assetsDir.resolve(DIRECTORY + TAG + "/" + FOCUS);
        Path sharedFocusPath = assetsDir.resolve("frontline/focuses.json");
        byte[] realKrFocus = Files.readAllBytes(krFocusPath);
        byte[] realSharedFocus = Files.readAllBytes(sharedFocusPath);
        require(!Arrays.equals(realKrFocus, realSharedFocus), "fixture KR focus equals shared focus");

        Method importMethod = importEntryPoint();

        // Case 1: 只含共享表的修改包导入到已有 kaissreich_FOCUSES.json 的副本（以及内置来源首次导入）
        Path work1 = work.resolve("case1-shared-only");
        initFixture(work1, assetsDir);
        Path local1 = work1.resolve("local").resolve(DIRECTORY).resolve(TAG);
        Map<String, byte[]> sharedOnly = new LinkedHashMap<>();
        sharedOnly.put(SHARED_ZIP, realSharedFocus);
        applyImport(importMethod, TAG, true, sharedOnly);
        require(Arrays.equals(Files.readAllBytes(local1.resolve(FOCUS)), realKrFocus),
                "Case 1a failed: shared focuses.json overwrote kaissreich_FOCUSES.json on first local import");
        JsonValue parsed1 = new JsonReader().parse(Files.readString(local1.resolve(FOCUS), StandardCharsets.UTF_8));
        require(parsed1.get("trees").get("rus1") != null && parsed1.get("trees").get("rus1").size > 100,
                "Case 1a failed: rus1 tree missing after import");

        // 再次带 studio-base.json 导入到已存在的本地副本
        String manifest1 = "{\"version\":1,\"map\":\"Earth\",\"tag\":\"" + TAG + "\",\"files\":{\""
                + SHARED_ZIP + "\":\"" + digest(realSharedFocus) + "\"}}";
        Map<String, byte[]> sharedWithBaseline = new LinkedHashMap<>();
        sharedWithBaseline.put("studio-base.json", manifest1.getBytes(StandardCharsets.UTF_8));
        sharedWithBaseline.put(SHARED_ZIP, realSharedFocus);
        applyImport(importMethod, TAG, false, sharedWithBaseline);
        require(Arrays.equals(Files.readAllBytes(local1.resolve(FOCUS)), realKrFocus),
                "Case 1b failed: shared focuses.json with baseline overwrote existing local kaissreich_FOCUSES.json");
        System.out.println("PASS case1: shared-only bundle preserves kaissreich_FOCUSES.json bytes and rus1 tree");

        // Case 2: 同时含 kaissreich_FOCUSES.json 与共享表（以及同时含 focuses.json 镜像）：以 kaissreich_FOCUSES.json 为准，不报重复改件
        Path work2 = work.resolve("case2-canonical-plus-shared");
        initFixture(work2, assetsDir);
        Path local2 = work2.resolve("local").resolve(DIRECTORY).resolve(TAG);
        byte[] customFocus = (new String(realKrFocus, StandardCharsets.UTF_8) + "\n").getBytes(StandardCharsets.UTF_8);
        Map<String, byte[]> both = new LinkedHashMap<>();
        both.put(SHARED_ZIP, realSharedFocus);
        both.put(ZIP_SCENARIO + FOCUS, customFocus);
        applyImport(importMethod, TAG, true, both);
        require(Arrays.equals(Files.readAllBytes(local2.resolve(FOCUS)), customFocus),
                "Case 2a failed: canonical kaissreich_FOCUSES.json did not win over shared table");

        Map<String, byte[]> allThree = new LinkedHashMap<>();
        allThree.put(SHARED_ZIP, realSharedFocus);
        allThree.put(ZIP_SCENARIO + "focuses.json", realKrFocus);
        allThree.put(ZIP_SCENARIO + FOCUS, realKrFocus);
        applyImport(importMethod, TAG, false, allThree);
        require(Arrays.equals(Files.readAllBytes(local2.resolve(FOCUS)), realKrFocus),
                "Case 2b failed: canonical kaissreich_FOCUSES.json did not win over scenario focuses.json mirror");

        // 2c: 镜像与 kaissreich_FOCUSES.json 内容不同时不得静默丢弃镜像，应报“多个改件”且文件不变
        byte[] beforeConflict = Files.readAllBytes(local2.resolve(FOCUS));
        Map<String, byte[]> conflict = new LinkedHashMap<>();
        conflict.put(ZIP_SCENARIO + "focuses.json", customFocus);
        conflict.put(ZIP_SCENARIO + FOCUS, realKrFocus);
        boolean conflictRejected = false;
        try {
            applyImport(importMethod, TAG, false, conflict);
        } catch (Exception failure) {
            conflictRejected = String.valueOf(failure.getMessage()).contains("多个改件");
        }
        require(conflictRejected, "Case 2c failed: differing mirror was not reported as multiple parts");
        require(Arrays.equals(Files.readAllBytes(local2.resolve(FOCUS)), beforeConflict),
                "Case 2c failed: local file changed after rejected import");
        System.out.println("PASS case2: canonical kaissreich_FOCUSES.json wins over shared and mirror without duplicate error");

        // Case 3: 剧本本身无国策文件、包里只有共享表：沿用旧映射
        Path work3 = work.resolve("case3-legacy-no-focus");
        initFixture(work3, assetsDir);
        String noFocusTag = "nofocus";
        Path srcKr = work3.resolve("internal").resolve(DIRECTORY).resolve(TAG);
        Path localScenarios3 = Files.createDirectories(work3.resolve("local").resolve(DIRECTORY));
        Path noFocusDir = Files.createDirectories(localScenarios3.resolve(noFocusTag));
        for (String suffix : List.of("", "_PD", "_W", "_INFO.json")) {
            Files.copy(srcKr.resolve(TAG + suffix), noFocusDir.resolve(noFocusTag + suffix));
        }
        Files.writeString(localScenarios3.resolve(INDEX), noFocusTag + ";");
        CFG.game.initGameScenarios();
        applyImport(importMethod, noFocusTag, false, Map.of(SHARED_ZIP, realSharedFocus));
        Path mappedFocus = noFocusDir.resolve(noFocusTag + "_FOCUSES.json");
        require(Files.isRegularFile(mappedFocus) && Arrays.equals(Files.readAllBytes(mappedFocus), realSharedFocus),
                "Case 3 failed: legacy shared-only mapping did not populate scenario without own focus file");
        System.out.println("PASS case3: scenario without own focus file retains legacy shared-table mapping");

        // Case 4: 本地 kaissreich_FOCUSES.json 已被共享表覆盖：加载时只读改读内置，FocusTrees 中出现 rus1 树，RUS1_国 选树得到 "rus1"
        Path work4 = work.resolve("case4-damaged-local-recovery");
        initFixture(work4, assetsDir);
        Path localScenarios4 = Files.createDirectories(work4.resolve("local").resolve(DIRECTORY));
        Path localKr4 = localScenarios4.resolve(TAG);
        copyTree(assetsDir.resolve(DIRECTORY + TAG), localKr4);
        Files.write(localKr4.resolve(FOCUS), realSharedFocus);
        Files.writeString(localScenarios4.resolve(INDEX), TAG + ";");
        CFG.game.initGameScenarios();
        Game_Scenarios scenarios4 = CFG.game.getGameScenarios();
        int krIndex = scenarios4.lScenarios_TagsList.indexOf(TAG);
        require(krIndex >= 0 && !scenarios4.getScenarioIsInternal(krIndex),
                "Case 4 setup failed: expected local override of kaissreich");
        CFG.game.setScenarioID(krIndex);

        // 准备 RUS1_国 文明对象
        Civilization neutral = CFG.allocate(Civilization.class);
        neutral.civGameData = new Save_Civ_GameData();
        Civilization rus = CFG.allocate(Civilization.class);
        rus.civGameData = new Save_Civ_GameData();
        rus.civGameData.sCivTag = "RUS1_国";
        setField(rus, "iCivID", 1);
        setField(CFG.game, "lCivs", new java.util.ArrayList<>(List.of(neutral, rus)));
        setField(CFG.game, "iCivsSize", 2);

        CFG.diagnostics.clear();
        FocusTrees.reload();
        FocusTrees.ensureLoaded();

        Field treesField = FocusTrees.class.getDeclaredField("TREES");
        treesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, List<?>> trees = (Map<String, List<?>>) treesField.get(null);
        List<?> rusTree = trees.get("rus1");
        require(rusTree != null && rusTree.size() > 100,
                "Case 4a failed: FocusTrees.TREES missing rus1 tree after loading damaged local copy (keys=" + trees.keySet() + ")");
        require(Arrays.equals(Files.readAllBytes(localKr4.resolve(FOCUS)), realSharedFocus),
                "Case 4b failed: recovery modified or deleted local kaissreich_FOCUSES.json");
        require(!CFG.diagnostics.isEmpty()
                        && CFG.diagnostics.stream().anyMatch(msg -> msg.contains("改读内置剧本国策")),
                "Case 4c failed: recovery did not emit log entry: " + CFG.diagnostics);

        String authorityText = ScenarioFocusAuthority.read();
        JsonValue authorityJson = new JsonReader().parse(authorityText);
        require(authorityJson.get("trees").get("rus1") != null && authorityJson.get("trees").get("rus1").size > 100,
                "Case 4d failed: ScenarioFocusAuthority.read() did not return built-in rus1 tree");

        String pickedTree = FocusClock391.nationalKey(1, "rus1_国");
        require("rus1".equals(pickedTree),
                "Case 4e failed: expected tree 'rus1' for RUS1_国, got '" + pickedTree + "'");

        // 4f: 格式化后字节不同但 trees 内容与共享表一致时也应恢复
        String reformattedShared = "\n  " + new String(realSharedFocus, StandardCharsets.UTF_8).trim() + "  \n";
        Files.writeString(localKr4.resolve(FOCUS), reformattedShared, StandardCharsets.UTF_8);
        CFG.diagnostics.clear();
        FocusTrees.reload();
        FocusTrees.ensureLoaded();
        @SuppressWarnings("unchecked")
        Map<String, List<?>> treesReformatted = (Map<String, List<?>>) treesField.get(null);
        require(treesReformatted.get("rus1") != null && treesReformatted.get("rus1").size() > 100,
                "Case 4f failed: reformatted shared table did not trigger recovery");
        require(Files.readString(localKr4.resolve(FOCUS), StandardCharsets.UTF_8).equals(reformattedShared),
                "Case 4f failed: recovery modified reformatted local file");

        // 4g: 本地为正常自定义国策（含自定义树）时不应被内置覆盖
        String customOnly = "{\"trees\":{\"custom_test\":[{\"id\":\"c1\",\"name\":\"测试\",\"col\":0,\"row\":0,\"turns\":10,\"effects\":[]}]}}";
        Files.writeString(localKr4.resolve(FOCUS), customOnly, StandardCharsets.UTF_8);
        FocusTrees.reload();
        FocusTrees.ensureLoaded();
        @SuppressWarnings("unchecked")
        Map<String, List<?>> treesCustom = (Map<String, List<?>>) treesField.get(null);
        require(treesCustom.containsKey("custom_test") && !treesCustom.containsKey("rus1"),
                "Case 4g failed: keys=" + treesCustom.keySet() + " warning=" + FocusSource399s.warning);

        // 4h: trees 与共享表相同但根对象多一个自定义字段时不得触发恢复
        String sharedText = new String(realSharedFocus, StandardCharsets.UTF_8).trim();
        require(sharedText.endsWith("}"), "Case 4h setup failed: shared table is not an object");
        String extraField = sharedText.substring(0, sharedText.length() - 1) + ",\"customField\":1}";
        Files.writeString(localKr4.resolve(FOCUS), extraField, StandardCharsets.UTF_8);
        CFG.diagnostics.clear();
        FocusTrees.reload();
        FocusTrees.ensureLoaded();
        require(CFG.diagnostics.stream().noneMatch(msg -> msg.contains("改读内置剧本国策")),
                "Case 4h failed: recovery triggered for root with extra field");
        require(Files.readString(localKr4.resolve(FOCUS), StandardCharsets.UTF_8).equals(extraField),
                "Case 4h failed: local file modified");

        // 4i: 与共享表字节完全相同时仍触发恢复并选出 rus1 树
        Files.write(localKr4.resolve(FOCUS), realSharedFocus);
        CFG.diagnostics.clear();
        FocusTrees.reload();
        FocusTrees.ensureLoaded();
        @SuppressWarnings("unchecked")
        Map<String, List<?>> treesIdentical = (Map<String, List<?>>) treesField.get(null);
        require(treesIdentical.get("rus1") != null && treesIdentical.get("rus1").size() > 100
                        && CFG.diagnostics.stream().anyMatch(msg -> msg.contains("改读内置剧本国策")),
                "Case 4i failed: byte-identical shared table did not recover rus1 tree");

        System.out.println("PASS case4: damaged local copy recovers built-in rus1 tree (" + rusTree.size()
                + " nodes), RUS1_国 -> \"" + pickedTree + "\", local file untouched, log emitted");
    }
}
