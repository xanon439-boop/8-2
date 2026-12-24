package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipFile;

final class EditorRoundTrip {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Method setup = ScenarioSaveRegression.class.getDeclaredMethod("setup", Path.class, boolean.class);
        Method prepare = ScenarioSaveRegression.class.getDeclaredMethod("prepare", String.class, String.class);
        setup.setAccessible(true);
        prepare.setAccessible(true);
        setup.invoke(null, root, true);
        prepare.invoke(null, "custom", "工作台原生事件");

        try (ZipFile delta = new ZipFile(args[1])) {
            String name = "assets/map/Earth/scenarios/kaissreich/events/kaissreich_E";
            try (var stream = delta.getInputStream(delta.getEntry(name))) {
                CFG.eventsManager.eventsGD = (Events_GameData) CFG.deserialize(stream.readAllBytes());
            }
        }
        check(CFG.eventsManager.eventsGD.lEvents.size() == 1, "1.11 原生新建事件");
        check(CFG.game.saveScenarioResult399s(), "第一次真实编辑器保存 " + CFG.diagnostics);

        Path scenario = root.resolve("local/map/mapA/scenarios/custom");
        Path asset = scenario.resolve("studio-assets/frontline/focuses/author-icon.png");
        Files.createDirectories(asset.getParent());
        byte[] authored = {3, 17, 20, 4};
        Files.write(asset, authored);

        Game_Scenarios rows = CFG.game.getGameScenarios();
        CFG.game.setScenarioID(rows.lScenarios_TagsList.indexOf("custom"));
        ScenarioEvents399s.load(rows);
        Record399e.editor();
        Events_GameData data = CFG.eventsManager.eventsGD;
        check(data.lEvents.size() == 1 && data.krContent398j == null, "重读原生通道");
        data.lEvents.get(0).setEventName("游戏与工作台交替编辑");
        check(CFG.game.saveScenarioResult399s(), "同目录再次编辑保存 " + CFG.diagnostics);
        check(Arrays.equals(Files.readAllBytes(asset), authored), "覆盖保存保留场景素材");
        ScenarioEvents399s.load(CFG.game.getGameScenarios());
        check(CFG.eventsManager.eventsGD.lEvents.get(0).getEventName().equals("游戏与工作台交替编辑"),
                "覆盖后原生事件重新加载");
        System.out.println("通过 1.11 原生事件的真实 Game.saveScenarioResult399s 两次保存和素材留存。");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
