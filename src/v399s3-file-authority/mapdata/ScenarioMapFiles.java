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
    private static List<Integer> loadProvinceFile(Game game, FileHandle file, Scenario_GameData scenario)
            throws IOException, ClassNotFoundException {
        Pick368.cacheCiv = -1;
        Object value = decode(file);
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
            return new FillData(data, loadProvinceFile(game, file, data));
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
        if (data == null || data.main.getCivSize() + 1 == game.getCivsSize()) return data;
        String message = "剧本国家数量已改变，请重新选择剧本后填满地图";
        report(message);
        if (CFG.toast != null) CFG.toast.setInView(message);
        return null;
    }

    static void rememberLoaded(Game game) {
        game.scenarioMapLoadedPath = CFG.map.getFile_ActiveMap_Path();
        game.scenarioMapLoadedProvinces = game.getProvincesSize();
        game.scenarioMapLoadedRow = game.getScenarioID();
        game.scenarioMapLoadedTag = game.getGameScenarios().sActiveScenarioTag;
        game.scenarioMapLoadedIdentity = game.campaignIdentity399s;
    }

    static void restoreSelectedRow(Game game) {
        String path = game.scenarioMapLoadedPath;
        if (path == null || !path.equals(CFG.map.getFile_ActiveMap_Path())
                || game.scenarioMapLoadedProvinces != game.getProvincesSize()) return;
        if (game.getScenarioID() != game.scenarioMapLoadedRow) game.setScenarioID(game.scenarioMapLoadedRow);
        if (game.scenarioMapLoadedTag != null) game.getGameScenarios().sActiveScenarioTag = game.scenarioMapLoadedTag;
        game.campaignIdentity399s = game.scenarioMapLoadedIdentity;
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
        return key.substring(shape + 7).equals(ResourceDeposits.stableGeometry(game));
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
