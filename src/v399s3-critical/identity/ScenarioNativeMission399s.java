package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;

final class ScenarioNativeMission399s {
    private ScenarioNativeMission399s() {}

    static void restore(int expectedCiv, String eventId) {
        Game game = CFG.game;
        EventsManager events = CFG.eventsManager;
        if (game == null || events == null || eventId == null || eventId.isEmpty()
                || expectedCiv <= 0 || expectedCiv >= game.getCivsSize()) {
            throw new IllegalArgumentException("无法核对到期事件接收国 " + eventId);
        }
        Event_GameData existing = null;
        for (int index = 0; index < events.getEventsSize(); index++) {
            Event_GameData event = events.getEvent(index);
            if (event == null || !eventId.equals(event.getEventTag())) continue;
            if (existing != null || event.getCivID() != expectedCiv) {
                throw new IllegalArgumentException("当前战役的到期事件 ID 或接收国冲突 " + eventId);
            }
            existing = event;
        }
        if (existing != null) return;

        CampaignIdentity399s.Identity identity = game.campaignIdentity399s;
        if (identity == null || !identity.restored || identity.source == CampaignIdentity399s.UNKNOWN
                || !identity.map.equals(CFG.map.getFile_ActiveMap_Path()) || !ScenarioIndex399s.isTag(identity.tag)
                || identity.source == CampaignIdentity399s.LOCAL && !CFG.readLocalFiles()) {
            throw new IllegalArgumentException("无法确定存档的剧本来源，无法恢复到期事件 " + eventId);
        }
        boolean internal = identity.source == CampaignIdentity399s.INTERNAL;
        String base = "map/" + identity.map + "scenarios/" + identity.tag + "/";
        try {
            Scenario_GameData scenario = read(base + identity.tag, internal, Scenario_GameData.class);
            checkSlots(game, scenario, expectedCiv);
            Events_GameData source = read(base + "events/" + identity.tag + "_E", internal, Events_GameData.class);
            Event_GameData selected = null;
            if (source.lEvents == null || source.iEventsSize != source.lEvents.size()) {
                throw new IOException("剧本事件表计数不一致");
            }
            for (Object row : source.lEvents) {
                if (!(row instanceof Event_GameData)) throw new IOException("剧本事件表含有无效记录");
                Event_GameData event = (Event_GameData) row;
                if (!eventId.equals(event.getEventTag())) continue;
                if (selected != null || event.getCivID() != expectedCiv) throw new IOException("剧本事件 ID 或接收国冲突");
                selected = event;
            }
            if (selected == null) throw new IOException("剧本事件表缺少所需事件");
            if (selected.getWasFired() || selected.getWasTriedToRunOnce() || selected.lDecisions == null
                    || selected.lDecisions.isEmpty()) throw new IOException("剧本事件含有不完整或已运行的状态");
            events.addEvent(selected);
        } catch (IOException | ClassNotFoundException | RuntimeException error) {
            throw new IllegalArgumentException("无法从 " + (internal ? "内置 " : "本地 ") + base
                    + " 恢复到期事件 " + eventId + " · " + error.getMessage(), error);
        }
    }

    private static void checkSlots(Game game, Scenario_GameData scenario, int expectedCiv) throws IOException {
        int count = scenario.getCivSize();
        if (count >= game.getCivsSize() || expectedCiv > count) throw new IOException("剧本与存档国家槽不一致");
        for (int id = 1; id <= count; id++) {
            String expected = ScenarioRules399s.base(scenario.getCivTag(id - 1));
            String actual = ScenarioRules399s.base(game.getCiv(id).getCivTag());
            if (expected.isEmpty() || !expected.equals(actual)) throw new IOException("国家槽 " + id + " 不一致");
        }
    }

    private static <T> T read(String path, boolean internal, Class<T> type) throws IOException, ClassNotFoundException {
        FileHandle file = internal ? Gdx.files.internal(path) : Gdx.files.local(path);
        if (!internal) file = new FileHandle(ScenarioIndex399s.readableLocalFile(file));
        Object result = CFG.deserialize(file.readBytes());
        if (!type.isInstance(result)) throw new IOException(path + " 格式不符");
        return type.cast(result);
    }
}
