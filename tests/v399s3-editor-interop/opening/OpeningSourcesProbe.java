package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class OpeningSourcesProbe {
    private static void set(Object object, String name, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Path member(Path root, boolean internal, String suffix) throws Exception {
        Path scenario = root.resolve((internal ? "internal" : "local") + "/map/mapA/scenarios/builtin");
        Files.createDirectories(scenario);
        return scenario.resolve("builtin" + suffix);
    }

    private static Province province(int neighbor) throws Exception {
        Province province = CFG.allocate(Province.class);
        province.saveProvinceData = new Save_Provinces_GameData();
        set(province, "lNeighboringProvinces", new ArrayList<>(List.of((short) neighbor)));
        set(province, "iNeighboringProvincesSize", 1);
        return province;
    }

    private static void crossing(Province province, int level) {
        check(Arrays.equals(province.saveProvinceData.rail361, new int[] {1, level}),
                "铁路等级应为 " + level + "，实际 " + Arrays.toString(province.saveProvinceData.rail361));
    }

    private static void network(Path file, int level) throws Exception {
        Files.writeString(file, "{\"hubs\":[{\"p\":0,\"l\":1},{\"p\":1,\"l\":1}],"
                + "\"rails\":[{\"l\":" + level + ",\"path\":[0,1]}]}");
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        boolean baseline = args.length > 1 && args[1].equals("baseline");
        Class<?> fixtureType = Class.forName(ScenarioIndexRegression.class.getName() + "$Fixture");
        var constructor = fixtureType.getDeclaredConstructor(Path.class);
        constructor.setAccessible(true);
        Object fixture = constructor.newInstance(root);
        Method builtin = fixtureType.getDeclaredMethod("builtin");
        builtin.setAccessible(true);
        builtin.invoke(fixture);
        CFG.map.defaultTag = "builtin";
        CFG.game.initGameScenarios();
        Province province = province(1);
        set(CFG.game, "lProvinces", new ArrayList<>(List.of(province, province(0))));
        set(CFG.game, "iProvincesSize", 2);

        Path internalRail = member(root, true, "_RAIL.json");
        Path localRail = member(root, false, "_RAIL.json");
        network(internalRail, 2);
        network(localRail, 4);
        Scenario_GameData fresh = CFG.allocate(Scenario_GameData.class);
        Rail361.scenario(fresh);
        crossing(province, 2);

        Game_Scenarios rows = CFG.game.getGameScenarios();
        int index = CFG.game.getScenarioID();
        rows.isInternal.set(index, false);
        Rail361.scenario(fresh);
        crossing(province, baseline ? 2 : 4);

        Path localBookmark = member(root, false, "_BOOKMARK.json");
        Files.writeString(localBookmark, "{\"name\":\"A\"}");
        FileTime time = Files.getLastModifiedTime(localBookmark);
        ScenarioOpeningFiles old = new ScenarioOpeningFiles(CFG.game, index, "_BOOKMARK.json");
        check(old.read().getString("name").equals("A"), "本地选国文件未读到 A");
        Files.writeString(localBookmark, "{\"name\":\"B\"}");
        Files.setLastModifiedTime(localBookmark, time);
        check(old.matches(CFG.game, index), "保存的长度与时间应和快照相同");
        CFG.game.setScenarioID(index);
        check(old.matches(CFG.game, index) == baseline, "同标签重选后仍使用旧文件快照");
        if (baseline) {
            System.out.println("REPRO archived DEX preferred Internal railway and reused same-size cache on explicit reselection");
            return;
        }
        ScenarioOpeningFiles latest = new ScenarioOpeningFiles(CFG.game, index, "_BOOKMARK.json");
        check(latest.read().getString("name").equals("B"), "重选应看到 B");
        network(localRail, 3);
        Rail361.scenario(fresh);
        crossing(province, 3);
        Rail361.scenario(null);
        crossing(province, 3);

        Files.writeString(localRail, "{\"rails\":[]}");
        Rail361.scenario(fresh);
        check(province.saveProvinceData.rail361 == null, "显式空列表应清除铁路");
        network(localRail, 1);
        Rail361.scenario(fresh);
        crossing(province, 1);
        Files.delete(localRail);
        Rail361.scenario(fresh);
        check(province.saveProvinceData.rail361 == null, "缺少选中来源文件时不可读取内置线路");
        rows.isInternal.set(index, true);
        Rail361.scenario(fresh);
        crossing(province, 2);
        System.out.println("PASS selected Local/Internal rail, reselect, reopening, empty and absent rail, and saved state");
    }
}
