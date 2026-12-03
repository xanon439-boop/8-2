package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.util.List;

final class CampaignIdentity399s {
    static final int UNKNOWN = 0;
    static final int INTERNAL = 1;
    static final int LOCAL = 2;
    private static final String LOG = "CampaignIdentity399s";

    private CampaignIdentity399s() {}

    static final class Identity {
        final String map;
        final String tag;
        final int source;
        final int openingDate;
        final boolean restored;

        Identity(String map, String tag, int source, int openingDate, boolean restored) {
            this.map = map;
            this.tag = tag;
            this.source = source;
            this.openingDate = openingDate;
            this.restored = restored;
        }
    }

    static void restore(Game game, Save_GameData data) throws IOException {
        restore(game, data.sActiveScenarioTag, data.scenarioMap399s, data.scenarioSource399s, data.scenarioOpening399s);
    }

    static void restore(Game game, Save_GameData_1 data) throws IOException {
        restore(game, data.sActiveScenarioTag, data.scenarioMap399s, data.scenarioSource399s, data.scenarioOpening399s);
    }

    private static void restore(Game game, String savedTag, String savedMap, int savedSource, int savedOpening)
            throws IOException {
        String map = mapPath();
        if (savedMap != null && !savedMap.isEmpty() && !savedMap.equals(map)) {
            throw new IOException("存档地图为 " + savedMap + "，当前地图为 " + map);
        }
        String tag = ScenarioIndex399s.isTag(savedTag) ? savedTag : "";
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = findRow(scenarios, tag);
        int source = savedSource == INTERNAL || savedSource == LOCAL ? savedSource : UNKNOWN;
        int opening = validDate(savedOpening) ? savedOpening : 0;
        if (tag.isEmpty()) {
            source = UNKNOWN;
            opening = 0;
            report("存档未记录可用的剧本标签，使用存档日期推算开局时间");
        } else if (source == UNKNOWN) {
            source = detectSource(map, tag);
            if (source == UNKNOWN) {
                report("无法唯一确定存档剧本的来源 " + map + tag);
            } else if (opening == 0) {
                opening = readOpening(map, tag, source);
            }
        } else if (opening == 0) {
            opening = readOpening(map, tag, source);
        }
        if (!tag.isEmpty() && row < 0) {
            report("当前目录缺少存档剧本 " + map + tag + "，沿用存档中的剧本身份");
        }

        // The list row is for UI selection. An override may hide the saved origin.
        // Campaign rules use the independent identity and the saved opening date.
        game.setScenarioID(row);
        scenarios.sActiveScenarioTag = tag;
        game.campaignIdentity399s = new Identity(map, tag, source, opening, true);
        Pick368.loaded = false;
        Pick368.cacheCiv = -1;
        PartyElections.resetCalendar399s();
    }

    static void recordStart(Game game) {
        game.campaignIdentity399s = selected(game);
        PartyElections.resetCalendar399s();
    }

    static void capture(Save_GameData data) {
        Identity identity = current(CFG.game);
        data.sActiveScenarioTag = identity.tag;
        data.scenarioMap399s = identity.map;
        data.scenarioSource399s = identity.source;
        data.scenarioOpening399s = identity.openingDate;
    }

    static void capture(Save_GameData_1 data) {
        Identity identity = current(CFG.game);
        data.sActiveScenarioTag = identity.tag;
        data.scenarioMap399s = identity.map;
        data.scenarioSource399s = identity.source;
        data.scenarioOpening399s = identity.openingDate;
    }

    static String tag(Game game) {
        Identity identity = active(game);
        if (identity != null) return identity.tag;
        return game == null ? "" : selectedTag(game.getGameScenarios(), game.getScenarioID());
    }

    static int openingDate(Game game) {
        return current(game).openingDate;
    }

    static String provinceBuffTag() {
        Identity identity = active(CFG.game);
        return identity != null && identity.restored && !PBManager.bEditorActive ? identity.tag : null;
    }

    static FileHandle provinceBuffFile(String path) {
        Identity identity = active(CFG.game);
        if (identity != null && identity.restored && !PBManager.bEditorActive) {
            if (identity.source == INTERNAL) return Gdx.files.internal(path);
            if (identity.source == LOCAL && CFG.readLocalFiles()) return Gdx.files.local(path);
            return null;
        }
        FileHandle local = Gdx.files.local(path);
        return local.exists() ? local : Gdx.files.internal(path);
    }

    private static Identity current(Game game) {
        Identity identity = active(game);
        return identity == null ? selected(game) : identity;
    }

    private static Identity active(Game game) {
        if (game == null) return null;
        Identity identity = game.campaignIdentity399s;
        return identity != null && identity.map.equals(mapPath()) ? identity : null;
    }

    private static Identity selected(Game game) {
        String map = mapPath();
        if (game == null) return new Identity(map, "", UNKNOWN, 0, false);
        Game_Scenarios scenarios = game.getGameScenarios();
        int row = game.getScenarioID();
        String tag = selectedTag(scenarios, row);
        if (tag.isEmpty()) return new Identity(map, "", UNKNOWN, 0, false);
        int source = scenarios.getScenarioIsInternal(row) ? INTERNAL : LOCAL;
        int opening = packDate(scenarios.getScenarioYear(row), scenarios.getScenarioMonth(row),
                scenarios.getScenarioDay(row));
        return new Identity(map, tag, source, opening, false);
    }

    private static String selectedTag(Game_Scenarios scenarios, int row) {
        if (scenarios == null || row < 0 || row >= scenarios.lScenarios_TagsList.size()) return "";
        String tag = scenarios.getScenarioTag(row);
        return ScenarioIndex399s.isTag(tag) ? tag : "";
    }

    private static int findRow(Game_Scenarios scenarios, String tag) {
        if (tag.isEmpty()) return -1;
        List<?> tags = scenarios.lScenarios_TagsList;
        return tags.indexOf(tag);
    }

    private static int detectSource(String map, String tag) {
        if (map.isEmpty() || Gdx.files == null) return UNKNOWN;
        String path = directory(map) + tag + "/" + tag;
        try {
            boolean internal = Gdx.files.internal(path).exists();
            boolean local = CFG.readLocalFiles() && Gdx.files.local(path).file().isFile();
            if (internal == local) return UNKNOWN;
            return internal ? INTERNAL : LOCAL;
        } catch (RuntimeException failure) {
            report("无法核对存档剧本的来源 " + path + " " + failure);
            return UNKNOWN;
        }
    }

    private static int readOpening(String map, String tag, int source) {
        if (map.isEmpty() || Gdx.files == null) return 0;
        try {
            CFG$Data_Scenario_Info info = ScenarioIndex399s.readInfo(directory(map), tag, source == INTERNAL);
            return packDate(info.Year, info.Month, info.Day);
        } catch (Exception failure) {
            report("无法读取存档剧本的开局日期 " + map + tag + " " + failure);
            return 0;
        }
    }

    private static String mapPath() {
        return CFG.map == null ? "" : CFG.map.getFile_ActiveMap_Path();
    }

    private static String directory(String map) {
        return "map/" + map + "scenarios/";
    }

    private static int packDate(int year, int month, int day) {
        if (year < -200000 || year > 200000 || month < 1 || month > 12 || day < 1 || day > 31) return 0;
        return PartyElections.date(year, month, day);
    }

    private static boolean validDate(int date) {
        int monthAndDay = Math.floorMod(date, 10000);
        int month = monthAndDay / 100;
        int day = monthAndDay % 100;
        return month >= 1 && month <= 12 && day >= 1 && day <= 31;
    }

    private static void report(String message) {
        if (Gdx.app != null) Gdx.app.log(LOG, message);
    }
}
