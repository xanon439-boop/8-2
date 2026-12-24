package age.of.civilizations2.jakowski.lukasz;

import static age.of.civilizations2.jakowski.lukasz.GlobalInstallProbe.*;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.io.ObjectStreamClass;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RuntimeRegression {
    private static final String SCENARIOS = "map/Earth/scenarios/";
    private static final String SLOT = "saves/games/Earth/";

    private static String checksum(String value) throws Exception {
        return value == null ? "null" : "\"" + sha(value) + "\"";
    }

    private static String change(String path, String before, String after) throws Exception {
        return "{\"path\":\"" + path + "\",\"before\":" + checksum(before) + ",\"after\":" + checksum(after) + "}";
    }

    private static void global(Path root) throws Exception {
        Path local = root.resolve("local");
        Path internal = root.resolve("internal");
        String civFolder = "game/civilizations_editor/new";
        String civilization = civFolder + "/new";
        String pending = WORK + "/pending/";
        String manifest = "{\"version\":1,\"files\":[" + change(CITY, "old city", "new city") + ","
                + change(civilization, null, "new civilization") + "]}";
        write(local, CITY, "old city");
        write(local, civFolder, "obstruction");
        write(internal, CITY, "new city");
        write(internal, civilization, "new civilization");
        write(internal, MANIFEST, manifest);
        for (int attempt = 0; attempt < 2; attempt++) {
            expectInstallFailure(internal, local);
            check(read(local, CITY).equals("old city") && read(local, civFolder).equals("obstruction"),
                    "blocked batch modified either target");
            check(!has(local, pending), "blocked batch started a transaction");
        }

        // Reproduce a v1 journal left by the old installer after publishing its first row.
        write(local, CITY, "new city");
        write(local, pending + "0.old", "old city");
        write(local, pending + "1.next", "new civilization");
        write(local, pending + "journal.json", manifest);
        Path stock = root.resolve("stock");
        expectInstallFailure(stock, local);
        check(!GlobalStudioInstall.install(mount(stock, local)), "manifestless second launch activated installer");
        check(read(local, CITY).equals("old city") && !has(local, civilization) && !has(local, pending),
                "manifestless launch left a partial generation");

        java.nio.file.Files.delete(local.resolve(civFolder));
        check(GlobalStudioInstall.install(mount(internal, local)), "unblocked batch did not install");
        check(read(local, CITY).equals("new city") && read(local, civilization).equals("new civilization"),
                "valid batch did not publish both resources");
        System.out.println("PASS P1-01 two blocked launches, manifestless recovery, and complete retry");
    }

    private static void expectInstallFailure(Path internal, Path local) throws Exception {
        try {
            GlobalStudioInstall.install(mount(internal, local));
            throw new AssertionError("obstructed asset install succeeded");
        } catch (IOException failure) {
            check(failure.getMessage().contains("资源父路径不是目录"), failure.toString());
        }
    }

    private static void scenarioTree(Path local, String tag, int damage) throws Exception {
        String target = SCENARIOS + tag + "/";
        String index = SCENARIOS + "Age_of_Civilizations";
        String transactionRoot = "map/Earth/.scenario-editor-399s/";
        String work = transactionRoot + "pending/" + tag + "/";
        String stage = work + "new/";
        String focus = "focus/subtree/" + tag + "_FOCUSES.json";
        write(local, target + tag, "main");
        write(local, target + tag + "_PD", "owners");
        write(local, target + tag + "_INFO.json",
                "{\"Data_Scenario_Info\":[{\"Name\":\"Test\",\"Author\":\"\",\"Wiki\":\"\",\"Year\":1,\"Month\":1,\"Day\":1}]}");
        write(local, target + focus, "old focus");
        write(local, target + "obsolete", "old sidecar");
        write(local, index, "another;" + tag + ";");

        Class<?> type = Class.forName(ScenarioGeneration399s.class.getName() + "$Transaction");
        var constructor = type.getDeclaredConstructor(String.class, String.class);
        constructor.setAccessible(true);
        Object transaction = constructor.newInstance(SCENARIOS, tag);
        call(transaction, "begin", new Class<?>[]{boolean.class}, false);
        write(local, stage + focus, "new focus");
        write(local, stage + "empty", "");
        java.nio.file.Files.delete(local.resolve(stage + "obsolete"));
        call(transaction, "recordImport", new Class<?>[0]);
        call(transaction, "syncStage", new Class<?>[0]);
        field(type, "hadIndex").setBoolean(transaction, true);
        write(local, work + "index.before", "another;" + tag + ";");
        call(transaction, "writeIntent", new Class<?>[0]);
        java.nio.file.Files.move(local.resolve(target), local.resolve(work + "old"));
        java.nio.file.Files.move(local.resolve(stage), local.resolve(target));
        if (damage == 1) write(local, target + focus, "bad focus");
        if (damage == 2) write(local, target + "obsolete", "stale sidecar");
        if (damage == 3) java.nio.file.Files.delete(local.resolve(target + "empty"));
        if (damage == 4) write(local, target + "unlisted", "unexpected sidecar");

        ScenarioGeneration399s.recover(SCENARIOS);
        ScenarioGeneration399s.recover(SCENARIOS);
        check(!has(local, work) && read(local, index).equals("another;" + tag + ";"), "recovery left the journal or changed the list");
        if (damage == 0) {
            check(read(local, target + focus).equals("new focus") && !has(local, target + "obsolete")
                    && read(local, target + "empty").isEmpty(), "verified candidate did not publish");
            check(read(local, transactionRoot + "previous/" + tag + "/" + focus).equals("old focus"),
                    "previous generation was not archived");
        } else {
            check(read(local, target + focus).equals("old focus") && read(local, target + "obsolete").equals("old sidecar")
                    && !has(local, target + "empty") && !has(local, target + "unlisted"), "damaged candidate was published");
        }
    }

    private static void selection(Path local) throws Exception {
        Game game = game(0, 1, 2);
        set(game, "iCivsSize", 3);
        set(game, "lCivs", Arrays.asList(civ("neutral"), civ("AAA"), civ("BBB")));
        Game_Scenarios rows = game.getGameScenarios();
        rows(rows, Arrays.asList("existing", "broken"), Arrays.asList(false, false));
        createSelection(local, "existing", "AAA", "BBB");
        createSelection(local, "inserted", "BBB", "AAA");
        game.setScenarioID(0);
        check(ScenarioMapFiles.loadFill(game, rows) != null, "matching live slots failed preflight");
        CampaignIdentity399s.Identity loaded = new CampaignIdentity399s.Identity("Earth/", "existing",
                CampaignIdentity399s.LOCAL, 19360101, false);
        game.campaignIdentity399s = loaded;
        ScenarioMapFiles.rememberLoaded(game);

        rows(rows, Arrays.asList("inserted", "existing", "existing", "broken"),
                Arrays.asList(false, true, false, false));
        game.setScenarioID(3);
        check(!game.tryLoadScenario(false), "broken scenario loaded");
        check(game.getScenarioID() == 2 && rows.sActiveScenarioTag.equals("existing")
                && game.campaignIdentity399s == loaded, "wrong tag, source, or campaign identity after list insertion");

        game.setScenarioID(0);
        List<Save_Provinces_GameData> before = new ArrayList<>();
        for (int i = 0; i < 3; i++) before.add(game.getProvince(i).saveProvinceData);
        check(ScenarioMapFiles.loadFill(game, rows) == null, "reordered civilization slots accepted");
        rows.enableFillTheMap();
        for (int i = 0; i < 3; i++) {
            check(game.getProvince(i).saveProvinceData == before.get(i), "fill changed a live province");
        }
        rows(rows, Arrays.asList("inserted", "existing", "broken"), Arrays.asList(false, true, false));
        game.setScenarioID(2);
        check(!game.tryLoadScenario(false) && game.getScenarioID() == -1 && rows.sActiveScenarioTag.equals("existing")
                && game.campaignIdentity399s == loaded, "a same-tag source substituted for the missing loaded row");
        System.out.println("PASS P1-03 failed selection restores tag/source/identity and fill rejects reordered slots");
    }

    private static void createSelection(Path local, String tag, String first, String second) throws Exception {
        Scenario_GameData scenario = new Scenario_GameData();
        set(scenario, "lCivsTags", Arrays.asList(first, second));
        Scenario_GameData_Province2 provinces = new Scenario_GameData_Province2();
        set(provinces, "lProvinceOwners", Arrays.asList(0, 1, 2));
        bytes(local, SCENARIOS + tag + "/" + tag, scenario);
        bytes(local, SCENARIOS + tag + "/" + tag + "_PD", provinces);
    }

    private static Civilization civ(String tag) throws Exception {
        Civilization civ = allocate(Civilization.class);
        civ.civGameData = allocate(Save_Civ_GameData.class);
        civ.civGameData.sCivTag = tag;
        return civ;
    }

    private static void campaign(Path local, Path internal) throws Exception {
        check(ObjectStreamClass.lookup(Save_GameData.class).getSerialVersionUID() == 0
                && ObjectStreamClass.lookup(Save_GameData_1.class).getSerialVersionUID() == 0,
                "save serialization version changed");
        Game game = game(0, 1);
        Game_Scenarios rows = game.getGameScenarios();
        rows(rows, Arrays.asList("current", "fixture"), Arrays.asList(false, false));
        Save_GameData monolith = new Save_GameData();
        Save_GameData_1 header = new Save_GameData_1();
        Save_GameData_4 data = new Save_GameData_4();
        monolith.lProvincesData.addAll(Arrays.asList(provinceData(111), provinceData(222)));
        data.lProvincesData.addAll(monolith.lProvincesData);
        CampaignIdentity399s.Identity identity = new CampaignIdentity399s.Identity("Earth/", "fixture",
                CampaignIdentity399s.LOCAL, 19360101, true);
        game.campaignIdentity399s = identity;
        CampaignIdentity399s.capture(monolith);
        CampaignIdentity399s.capture(header);
        String signature = (String) field(monolith.getClass(), "scenarioLayout399s").get(monolith);
        check(signature != null && signature.equals(field(header.getClass(), "scenarioLayout399s").get(header)),
                "capture did not store matching shapes");
        check(field(header.getClass(), "scenarioProvinceCount399s").getInt(header) == 2, "capture did not store province count");
        CampaignIdentity399s.restore(game, monolith);
        bytes(local, SLOT + "slot/slot_1", header);
        bytes(local, SLOT + "slot/slot_4", data);
        check(checkedSplit(game, header, local).lProvincesData.size() == 2, "valid split preflight failed");

        bytes(local, SLOT + "old/old", monolith);
        write(local, SLOT + "Age_of_Civilizations", "old;slot;");
        List<Path> onDisk = Arrays.asList(local.resolve(SLOT + "old/old"), local.resolve(SLOT + "slot/slot_1"),
                local.resolve(SLOT + "slot/slot_4"));
        List<byte[]> originals = new ArrayList<>();
        for (Path path : onDisk) originals.add(java.nio.file.Files.readAllBytes(path));
        rejectLoad(game(1, 0), false, 0, "省号布局");
        rejectLoad(game(1, 0), false, 1, "省号布局");
        rejectLoad(game(1, 0), true, 1, "省号布局");
        rejectLoad(game(0), false, 0, "省份数");
        rejectLoad(game(0, 1, 2), true, 1, "省份数");
        for (int i = 0; i < onDisk.size(); i++) {
            check(Arrays.equals(originals.get(i), java.nio.file.Files.readAllBytes(onDisk.get(i))), "read changed a save file");
        }

        Game updated = game(0, 2);
        rows(updated.getGameScenarios(), Arrays.asList("current", "fixture"), Arrays.asList(false, false));
        String updatedShape = ResourceDeposits.stableGeometry(updated);
        write(internal, "map/Earth/data/studio-map-layout.json",
                "{\"version\":1,\"map\":\"Earth\",\"provinces\":2,\"shape\":\"" + updatedShape
                        + "\",\"previous\":[\"" + signature + "\"]}");
        CampaignIdentity399s.restore(updated, monolith);
        check(checkedSplit(updated, header, local).lProvincesData.size() == 2, "compatible lineage rejected");

        for (Object save : Arrays.asList(monolith, header)) {
            field(save.getClass(), "scenarioLayout399s").set(save, null);
            field(save.getClass(), "scenarioProvinceCount399s").setInt(save, 0);
        }
        CampaignIdentity399s.restore(game, monolith);
        check(checkedSplit(game, header, local).lProvincesData.size() == 2, "old save without shape was rejected");
        bytes(local, SLOT + "old/old", monolith);
        bytes(local, SLOT + "slot/slot_1", header);
        Game incomplete = game(0);
        set(incomplete, "iProvincesSize", 2);
        rejectLoad(incomplete, false, 0, "当前地图缺少省份");
        data.lProvincesData.set(1, null);
        bytes(local, SLOT + "slot/slot_4", data);
        rejectLoad(game(0, 1), true, 1, "省份状态");
        bytes(local, SLOT + "slot/slot_4", "broken fragment");
        rejectLoad(game(0, 1), true, 1, "省份分卷");
        java.nio.file.Files.delete(local.resolve(SLOT + "slot/slot_4"));
        rejectLoad(game(0, 1), true, 1, "省份分卷");
        System.out.println("PASS P1-04 both save formats preflight province data, phase state, lineage, and file integrity");
    }

    private static Save_GameData_4 checkedSplit(Game game, Save_GameData_1 header, Path local) throws Exception {
        Method restore = CampaignIdentity399s.class.getDeclaredMethod("restore", Game.class, Save_GameData_1.class,
                FileHandle.class);
        return (Save_GameData_4) restore.invoke(null, game, header, new FileHandle(local.resolve(SLOT + "slot/slot_1").toFile()));
    }

    @SuppressWarnings("unchecked")
    private static void rejectLoad(Game game, boolean split, int index, String reason) throws Exception {
        Game_Scenarios rows = game.getGameScenarios();
        rows(rows, Arrays.asList("current", "fixture"), Arrays.asList(false, false));
        game.setScenarioID(0);
        CampaignIdentity399s.Identity current = new CampaignIdentity399s.Identity("Earth/", "current",
                CampaignIdentity399s.LOCAL, 20010101, true);
        game.campaignIdentity399s = current;
        SaveManager.saveTag = "active-slot";
        CFG.toast.message = null;
        Field phase = field(PhaseSettlement.class, "session");
        phase.set(null, game);
        List<Province> loaded = (List<Province>) field(Game.class, "lProvinces").get(game);
        List<Save_Provinces_GameData> before = new ArrayList<>();
        for (Province province : loaded) before.add(province.saveProvinceData);
        if (split) game.loadSavedGame_NEW(index);
        else game.loadSavedGame(index);
        check(SaveSafe.loadFailed() && CFG.toast.message != null && CFG.toast.message.contains(reason),
                "formal game entry failed to identify " + reason + ": " + CFG.toast.message);
        check(game.getScenarioID() == 0 && "current".equals(rows.sActiveScenarioTag)
                && game.campaignIdentity399s == current && SaveManager.saveTag.equals("active-slot") && phase.get(null) == game,
                "preflight changed the active save identity");
        for (int i = 0; i < loaded.size(); i++) {
            check(game.getProvince(i).saveProvinceData == before.get(i), "preflight replaced live province data");
        }
    }

    static Game game(int... geometry) throws Exception {
        Game game = allocate(Game.class);
        CFG.game = game;
        set(game, "gameScenarios", allocate(Game_Scenarios.class));
        set(game, "isProvinceLoading", new AtomicBoolean());
        set(game, "isProvinceLoading2", new AtomicBoolean());
        List<Province> provinces = new ArrayList<>();
        for (int id = 0; id < geometry.length; id++) {
            Province province = allocate(Province.class);
            short x = (short) (geometry[id] * 100);
            set(province, "iProvinceID", id);
            set(province, "iPointsSize", 3);
            set(province, "lPointsX", Arrays.asList(x, (short) (x + 5), x));
            set(province, "lPointsY", Arrays.asList((short) 0, (short) 0, (short) 5));
            province.saveProvinceData = provinceData(900 + id);
            provinces.add(province);
        }
        set(game, "lProvinces", provinces);
        set(game, "iProvincesSize", provinces.size());
        return game;
    }

    private static Save_Provinces_GameData provinceData(int economy) {
        Save_Provinces_GameData value = new Save_Provinces_GameData();
        value.iEconomy = economy;
        return value;
    }

    static void rows(Game_Scenarios rows, List<String> tags, List<Boolean> internal) throws Exception {
        set(rows, "lScenarios_TagsList", tags);
        set(rows, "isInternal", internal);
        rows.sActiveScenarioTag = tags.get(0);
    }

    private static void bytes(Path local, String relative, Object value) throws Exception {
        Path path = local.resolve(relative);
        java.nio.file.Files.createDirectories(path.getParent());
        java.nio.file.Files.write(path, CFG.serialize(value));
    }

    private static Object call(Object receiver, String name, Class<?>[] types, Object... args) throws Exception {
        Method method = receiver.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(receiver, args);
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void set(Object receiver, String name, Object value) throws Exception {
        field(receiver.getClass(), name).set(receiver, value);
    }

    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> allocator = Class.forName("sun.misc.Unsafe");
        for (Field field : allocator.getDeclaredFields()) {
            if (field.getType() == allocator && Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                return type.cast(allocator.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
            }
        }
        throw new IllegalStateException("test allocator is unavailable");
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[0]);
        global(root.resolve("global"));
        Path local = root.resolve("local");
        Path internal = root.resolve("internal");
        Gdx.files = (Files) Proxy.newProxyInstance(Files.class.getClassLoader(), new Class<?>[]{Files.class},
                (instance, method, input) -> new FileHandle((method.getName().equals("internal") ? internal : local)
                        .resolve((String) input[0]).toFile()));
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(), new Class<?>[]{Application.class},
                (instance, method, input) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getName().equals("error") && input.length == 3) {
                        System.out.println(input[1] + " · " + input[2]);
                    }
                    return null;
                });
        for (int damage = 0; damage <= 4; damage++) scenarioTree(local, "tree" + damage, damage);
        System.out.println("PASS P1-02 full tree recovers valid files and rolls back changed, missing, deleted, or extra files");
        selection(local);
        campaign(local, internal);
    }
}
