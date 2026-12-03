package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class Probe {
    private static final String RELATIVE = "map/Earth/scenarios/kaissreich/events/kaissreich_E";

    public static void main(String[] args) throws Exception {
        Path original = Paths.get(args[0]);
        Path imported = Paths.get(args[1]);
        Path folder = Paths.get(args[2]);
        Path local = folder.resolve("local").resolve(RELATIVE);
        Path internal = folder.resolve("internal").resolve(RELATIVE);
        Files.createDirectories(local.getParent());
        Files.createDirectories(internal.getParent());
        Files.copy(original, local);
        Files.copy(imported, internal);
        Gdx.files = (com.badlogic.gdx.Files) Proxy.newProxyInstance(Probe.class.getClassLoader(),
                new Class<?>[] {com.badlogic.gdx.Files.class}, (object, method, argv) -> {
                    return new FileHandle(folder.resolve(method.getName()).resolve((String) argv[0]).toFile());
                });
        Gdx.app = (com.badlogic.gdx.Application) Proxy.newProxyInstance(Probe.class.getClassLoader(),
                new Class<?>[] {com.badlogic.gdx.Application.class}, (object, method, argv) -> null);
        CFG.eventsManager = new EventsManager();
        Game_Scenarios scenarios = new Game_Scenarios();

        ScenarioEvents399s.load(scenarios);
        Record399e.editor();
        check(CFG.eventsManager.eventsGD.iEventsSize == 0, "原作者空分片和本地优先");
        check(Kr398g.table("events").isEmpty(), "冷启动事件表");
        ScenarioEvents399s.requireWritable();

        scenarios.internal = true;
        ScenarioEvents399s.load(scenarios);
        Record399e.editor();
        Events_GameData data = CFG.eventsManager.eventsGD;
        check(data.iEventsSize == 32, "显式导入 32 项及运行时反序列化");
        check(Results399f.installed(data), "编辑器事件结果确认标记");
        Event_GameData first = Record399e.find(CFG.eventsManager, "krdef:russia_events.256");
        check(first != null && first.lDecisions.stream().anyMatch(Results399f::immediate), "事件到达效果");
        Event_GameData after = Record399e.find(CFG.eventsManager, "krdef:russia_events.503");
        check(after != null && after.lDecisions.stream().anyMatch(Results399f::after), "选项结算后效果");

        scenarios.internal = false;
        first.setEventName("本地编辑");
        first.setWasFired(true);
        data.ordinaryEventsCheckedThrough = 987654L;
        data.lEvents.remove(after);
        write(local, data);
        ScenarioEvents399s.load(scenarios);
        Record399e.editor();
        first = Record399e.find(CFG.eventsManager, "krdef:russia_events.256");
        check(first != null && first.getEventName().equals("本地编辑"), "保留本地标题");
        check(first.getWasFired(), "保留历史触发状态");
        check(CFG.eventsManager.eventsGD.ordinaryEventsCheckedThrough == 987654L, "保留日历进度");
        check(Record399e.find(CFG.eventsManager, "krdef:russia_events.503") == null, "删除条目不重建");
        data = CFG.eventsManager.eventsGD;
        data.lEvents.clear();
        write(local, data);
        ScenarioEvents399s.load(scenarios);
        Record399e.editor();
        check(CFG.eventsManager.eventsGD.iEventsSize == 0, "编辑器清空列表后重开");
        ScenarioEvents399s.requireWritable();

        Files.delete(local);
        ScenarioEvents399s.load(scenarios);
        try {
            ScenarioEvents399s.requireWritable();
            throw new AssertionError("分片缺失不能覆盖保存");
        } catch (IOException expected) {
            check(!expected.getMessage().isEmpty(), "缺失提示");
        }
        Files.copy(original, local, StandardCopyOption.REPLACE_EXISTING);

        if (Boolean.parseBoolean(args[3])) verifyConfigDrivenHooks();
        System.out.println("事件冷加载、显式导入、本地优先、空表、删除、旧战役状态与缺文件保护通过");
    }

    private static void verifyConfigDrivenHooks() throws Exception {
        Events_GameData data = CFG.eventsManager.eventsGD;
        String olderConfig = "{\"nativeRecords399e\":true,\"events\":{},\"spec\":{}}";
        data.krContent398j = olderConfig;
        Record399e.editor();
        check(data.krContent398j.equals(olderConfig) && data.lEvents.isEmpty(), "老版标记的空表无 DEX 修订");
        Method leader = Leaders399h.class.getDeclaredMethod("rememberParties", String.class);
        leader.setAccessible(true);
        Method mission = Flow399g.class.getDeclaredMethod("completeMission", int.class, String.class, int.class);
        mission.setAccessible(true);
        data.krContent398j = "{\"leaderPartyBindings399h\":{\"L_\":\"甲\",\"L_*\":\"乙\",\"L_V_*\":\"丙\","
                + "\"L_V_S_*\":\"丁\",\"L_V_user\":\"\",\"X_*\":\"戊\"},"
                + "\"events\":{\"local_event\":[]},"
                + "\"missionCompletion399g\":{\"test\":[[[\"always\",false],\"never\"],"
                + "[[\"always\",true],\"local_event\"]]}}";
        check(leader.invoke(null, "L_V_user").equals(""), "明确清空党派映射优先");
        check(leader.invoke(null, "L_V_player").equals("丙"), "最长匹配玩家自定义前缀");
        check(leader.invoke(null, "L_").equals("甲"), "精确键先于前缀");
        check(leader.invoke(null, "RUS_vasily_maklakov") == null, "无编译映射兜底");
        mission.invoke(null, 1, "test", 42);
        check(KrCalendar398i.lastEvent.equals("local_event") && KrCalendar398i.lastDate == 42,
                "玩家完成事件映射按条件排序");
        data.krContent398j = "{\"events\":{},\"missionCompletion399g\":{\"test\":[[[\"always\",true],\"local_event\"]]}}";
        KrCalendar398i.lastEvent = null;
        mission.invoke(null, 1, "test", 42);
        check(KrCalendar398i.lastEvent == null, "删除脚本事件后任务无分派");
        check(leader.invoke(null, "L_") == null, "删除映射后空表生效");

        List<Map<String, Object>> base = new ArrayList<>();
        data.krContent398j = "{\"guardResearchProjects\":{\"custom_research\":{\"name\":\"本地科研\"}}}";
        List<?> extended = GuardResearch398n.extend(base);
        check(extended.size() == 1 && ((Map<?, ?>) extended.get(0)).get("id").equals("custom_research"),
                "无预设剧本标签时仍使用本地科研表");
        data.krContent398j = "{\"guardResearchProjects\":{}}";
        check(GuardResearch398n.extend(base) == base, "清空研究表后无补回");
    }

    private static void write(Path path, Events_GameData data) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(path))) {
            out.writeObject(data);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

final class CFG {
    static final AoCMap map = new AoCMap();
    static final Game game = new Game();
    static EventsManager eventsManager;

    static String extraRandomTag() { return ""; }

    static Object deserialize(byte[] raw) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(raw))) {
            return in.readObject();
        }
    }

    static void exceptionStack(Throwable thrown) {
        throw new AssertionError(thrown);
    }
}

final class AoCMap {
    String getFile_ActiveMap_Path() { return "Earth/"; }
}

final class Game {
    int getScenarioID() { return 0; }
}

final class Game_Scenarios {
    boolean internal;
    String getScenarioTag(int ignored) { return "kaissreich"; }
    boolean getScenarioIsInternal(int ignored) { return internal; }
    int getScenarioEvents(int ignored) { return 76; }
}

final class AoCGame {
    static LinkHandler mLinkHandler;
}

final class KrCalendar398i {
    static String lastEvent;
    static int lastDate;

    static void plan(int civ, String name, int date) {
        lastEvent = name;
        lastDate = date;
    }
}
