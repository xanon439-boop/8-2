package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.util.List;
import java.util.Map;

final class ScenarioMapFiles {
    private ScenarioMapFiles() {}

    private static Object decode(FileHandle file) throws IOException, ClassNotFoundException {
        return CFG.deserialize(file.readBytes());
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> loadProvinceFile(Game game, FileHandle file, Scenario_GameData scenario, boolean startup)
            throws IOException, ClassNotFoundException {
        Pick368.cacheCiv = -1;
        Object value = OwnerRecovery399s.read(game, file, scenario, startup);
        if (!(value instanceof Scenario_GameData_Province2)) {
            throw new IOException("文件格式不是剧本归属表");
        }
        List<Integer> owners = ((Scenario_GameData_Province2) value).getProvinceOwners();
        int actual = owners == null ? -1 : owners.size();
        if (actual != game.getProvincesSize()) {
            throw new IOException("归属表长度 " + actual + "，当前地图地块数 " + game.getProvincesSize()
                    + "。请使用对应版本的完整归属表，或离线迁移旧表");
        }
        if (!matchesLayout(game, scenario.depositsMapKey)) {
            throw new IOException("剧本主档的地图布局与当前地图不符 " + layout(scenario.depositsMapKey));
        }
        int civCount = scenario.getCivSize();
        int id = 0;
        for (Object owner : owners) {
            if (!(owner instanceof Integer) || (Integer) owner < 0 || (Integer) owner > civCount) {
                throw new IOException("归属表的地块 " + id + " 指向无效国家槽位");
            }
            ++id;
        }
        return owners;
    }

    static FillData loadSelected(Game game, Game_Scenarios scenarios) {
        return loadSelected(game, scenarios, false);
    }

    static FillData loadStartupSelected(Game game, Game_Scenarios scenarios) {
        return loadSelected(game, scenarios, true);
    }

    private static FillData loadSelected(Game game, Game_Scenarios scenarios, boolean startup) {
        FileHandle file = null;
        String requested = "当前剧本";
        try {
            int row = game.getScenarioID();
            String tag = scenarios.getScenarioTag(row);
            String base = "map/" + CFG.map.getFile_ActiveMap_Path() + "scenarios/" + tag + "/" + tag;
            boolean internal = scenarios.getScenarioIsInternal(row);
            String location = internal ? "Internal " : "Local ";
            requested = location + base;
            file = internal ? Gdx.files.internal(base) : Gdx.files.local(base);
            Object value = decode(file);
            if (!(value instanceof Scenario_GameData)) throw new IOException("文件格式不是剧本主档");
            Scenario_GameData data = (Scenario_GameData) value;
            requested = location + base + "_PD";
            file = internal ? Gdx.files.internal(base + "_PD") : Gdx.files.local(base + "_PD");
            return new FillData(data, loadProvinceFile(game, file, data, startup));
        } catch (IOException | ClassNotFoundException | RuntimeException failure) {
            if (startup) {
                throw new IllegalStateException("无法载入剧本 · " + requested + " · " + failure.getMessage(),
                        failure);
            }
            String source = file == null ? "当前剧本" : file.type() + " " + file.path();
            report(source + " " + failure);
            if (CFG.toast != null) CFG.toast.setInView("无法载入剧本 · " + failure.getMessage());
            return null;
        }
    }

    static FillData loadFill(Game game, Game_Scenarios scenarios) {
        FillData data = loadSelected(game, scenarios);
        if (data == null || matchesCivSlots(game, data.main)) return data;
        String message = "剧本国家槽位已改变，请重新选择剧本后填满地图";
        report(message);
        if (CFG.toast != null) CFG.toast.setInView(message);
        return null;
    }

    private static boolean matchesCivSlots(Game game, Scenario_GameData scenario) {
        if (scenario.getCivSize() + 1 != game.getCivsSize()) return false;
        for (int i = 1; i < game.getCivsSize(); i++) {
            String expected = scenario.getCivTag(i - 1);
            if (expected == null || !expected.equals(game.getCiv(i).getCivTag())) return false;
        }
        return true;
    }

    static void rememberLoaded(Game game) {
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        CampaignIdentity399s.Identity identity = game.campaignIdentity399s;
        game.scenarioMapLoadedPath = CFG.map.getFile_ActiveMap_Path();
        game.scenarioMapLoadedProvinces = game.getProvincesSize();
        if (identity != null && identity.restored) {
            game.scenarioMapLoadedTag = identity.tag;
            game.scenarioMapLoadedSource = identity.source;
        } else if (row >= 0 && row < scenarios.lScenarios_TagsList.size()) {
            game.scenarioMapLoadedTag = scenarios.getScenarioTag(row);
            game.scenarioMapLoadedSource = source(scenarios, row);
        } else {
            game.scenarioMapLoadedTag = scenarios.sActiveScenarioTag;
            game.scenarioMapLoadedSource = CampaignIdentity399s.UNKNOWN;
        }
        game.scenarioMapLoadedIdentity = identity;
    }

    static void restoreSelectedRow(Game game) {
        String path = game.scenarioMapLoadedPath;
        if (path == null || !path.equals(CFG.map.getFile_ActiveMap_Path())
                || game.scenarioMapLoadedProvinces != game.getProvincesSize()) return;
        Game_Scenarios scenarios = game.getGameScenarios();
        String tag = game.scenarioMapLoadedTag;
        int row = -1;
        for (int i = 0; tag != null && i < scenarios.lScenarios_TagsList.size(); i++) {
            if (tag.equals(scenarios.getScenarioTag(i))
                    && game.scenarioMapLoadedSource == source(scenarios, i)) {
                row = i;
                break;
            }
        }
        game.setScenarioID(row);
        if (tag != null) scenarios.sActiveScenarioTag = tag;
        game.campaignIdentity399s = game.scenarioMapLoadedIdentity;
    }

    private static int source(Game_Scenarios scenarios, int row) {
        return scenarios.getScenarioIsInternal(row) ? CampaignIdentity399s.INTERNAL : CampaignIdentity399s.LOCAL;
    }

    static void returnToMainMenu() {
        if (CFG.menuManager != null) CFG.menuManager.setViewID(Menu.eMAINMENU);
    }

    static Map<Integer, int[]> hubs(Game game, Scenario_GameData scenario) {
        if (scenario.supplyHubs == null || matchesLayout(game, scenario.depositsMapKey)) return scenario.supplyHubs;
        report("剧本补给枢纽的地图布局与当前地图不符 " + layout(scenario.depositsMapKey));
        return null;
    }

    static String resourceSignature(Game game, String signature) {
        if (signature != null && !signature.isEmpty()) return signature;
        String map = ResourceDeposits.mapKey(game);
        String shape = ResourceDeposits.stableGeometry(game);
        return map == null || shape == null ? null : map + ":shape-" + shape;
    }

    private static boolean matchesLayout(Game game, String signature) {
        if (signature == null || signature.isEmpty()) return true;
        String key = layout(signature);
        int shape = key.lastIndexOf(":shape-");
        String map = ResourceDeposits.mapKey(game);
        if (shape < 0) {
            int first = key.indexOf(':');
            if (first < 0) return true;
            int extra = key.indexOf(':', first + 1);
            return (extra < 0 ? key : key.substring(0, extra)).equals(map);
        }
        if (!key.substring(0, shape).equals(map)) return false;
        return ScenarioStudioMapLayout.keepsProvinceIds(game, key.substring(shape + 7),
                ResourceDeposits.stableGeometry(game));
    }

    private static String layout(String signature) {
        int divider = signature.indexOf('|');
        return divider < 0 ? signature : signature.substring(0, divider);
    }

    static void report(String message) {
        if (Gdx.app != null) Gdx.app.log("ScenarioMapFiles", message);
    }

    static final class FillData {
        final Scenario_GameData main;
        final List<Integer> owners;

        FillData(Scenario_GameData main, List<Integer> owners) {
            this.main = main;
            this.owners = owners;
        }
    }
}
