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
        final CampaignRules399s rules;

        Identity(String map, String tag, int source, int openingDate, boolean restored) {
            this(map, tag, source, openingDate, restored, null);
        }

        private Identity(String map, String tag, int source, int openingDate, boolean restored, CampaignRules399s rules) {
            this.map = map;
            this.tag = tag;
            this.source = source;
            this.openingDate = openingDate;
            this.restored = restored;
            this.rules = rules;
        }
    }

    static void restore(Game game, Save_GameData data) throws IOException {
        install(game, prepare(game, data));
    }

    static Identity prepare(Game game, Save_GameData data) throws IOException {
        validateMap(game, data.scenarioMap399s, data.scenarioProvinceCount399s, data.scenarioLayout399s,
                data.lProvincesData);
        return resolve(game, data.sActiveScenarioTag, data.scenarioSource399s, data.scenarioOpening399s,
                data.scenarioRules399s);
    }

    static Save_GameData_4 restore(Game game, Save_GameData_1 data, FileHandle header) throws IOException {
        Save_GameData_4 provinces;
        try {
            String name = header.name();
            FileHandle file = header.sibling(name.substring(0, name.length() - 2) + "_4");
            Object value = CFG.deserialize(file.readBytes());
            if (!(value instanceof Save_GameData_4)) throw new IOException("省份分卷格式错误");
            provinces = (Save_GameData_4) value;
        } catch (Exception failure) {
            throw new MapMismatch("无法读取存档的省份分卷 · " + failure.getMessage(), failure);
        }
        install(game, prepare(game, data, provinces));
        return provinces;
    }

    static Identity prepare(Game game, Save_GameData_1 data, Save_GameData_4 provinces) throws IOException {
        validateMap(game, data.scenarioMap399s, data.scenarioProvinceCount399s, data.scenarioLayout399s,
                provinces.lProvincesData);
        return resolve(game, data.sActiveScenarioTag, data.scenarioSource399s, data.scenarioOpening399s,
                data.scenarioRules399s);
    }

    private static void validateMap(Game game, String savedMap, int savedCount, String savedLayout, List<?> provinces)
            throws MapMismatch {
        String map = mapPath();
        if (savedMap != null && !savedMap.isEmpty() && !savedMap.equals(map)) {
            throw new MapMismatch("存档地图为 " + savedMap + "，当前地图为 " + map, null);
        }
        int current = game.getProvincesSize();
        int count = provinces == null ? -1 : provinces.size();
        if (current <= 0 || count != current) {
            throw new MapMismatch("存档省份数为 " + count + "，当前地图省份数为 " + current, null);
        }
        if (savedCount != 0 && savedCount != count) {
            throw new MapMismatch("存档标记的省份数为 " + savedCount + "，实际省份数为 " + count, null);
        }
        int index = 0;
        for (Object province : provinces) {
            if (!(province instanceof Save_Provinces_GameData)) {
                throw new MapMismatch("存档缺少有效的省份状态 " + index, null);
            }
            try {
                if (game.getProvince(index) == null) {
                    throw new MapMismatch("当前地图缺少省份 " + index + "，请在地图载入后重试", null);
                }
            } catch (IndexOutOfBoundsException failure) {
                throw new MapMismatch("当前地图缺少省份 " + index + "，请在地图载入后重试", failure);
            }
            index++;
        }
        if (savedCount == 0 && savedLayout == null) {
            String warning = "旧存档只能核对省份数，无法验证省号是否重排。若地图曾重排，请使用存档原地图";
            report(warning);
            PBEditSafety.toast(warning);
        } else if (savedCount != count || !ScenarioStudioMapLayout.keepsProvinceIds(game, savedLayout,
                ResourceDeposits.stableGeometry(game))) {
            throw new MapMismatch("存档地图的省号布局与当前地图不兼容，请使用存档原地图", null);
        }
    }

    static boolean reportLoadFailure(Throwable failure) {
        if (failure instanceof MapMismatch) {
            SaveSafe.lastLoadFailed = true;
            CFG.exceptionStack(failure);
            PBEditSafety.toast("无法读档 · " + failure.getMessage());
            return true;
        }
        SaveSafe.loadError(failure);
        return false;
    }

    private static final class MapMismatch extends IOException {
        private static final long serialVersionUID = 1L;

        MapMismatch(String message, Throwable failure) {
            super(message, failure);
        }
    }

    private static Identity resolve(Game game, String savedTag, int savedSource, int savedOpening,
                                    CampaignRules399s rules) throws IOException {
        String map = mapPath();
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

        if (rules != null) {
            rules.validate(map, tag, source);
        } else {
            rules = CampaignRules399s.capture(map, tag, source);
            if (rules != null) {
                String warning = "旧存档未包含剧本规则快照，已沿用并锁定当前剧本的规则";
                report(warning);
                PBEditSafety.toast(warning);
            }
        }
        return new Identity(map, tag, source, opening, true, rules);
    }

    static void install(Game game, Identity identity) {
        // The visible row can point to a different copy of the saved scenario.
        PhaseSettlement.reset();
        EditorMapPicker.reset();
        DiplomaticIntel.reset();
        DivisionFeedback.clearPreview();
        Game_Scenarios scenarios = game.getGameScenarios();
        game.setScenarioID(findRow(scenarios, identity.tag));
        scenarios.sActiveScenarioTag = identity.tag;
        game.campaignIdentity399s = identity;
        Pick368.loaded = false;
        Pick368.cacheCiv = -1;
        PartyElections.resetCalendar399s();
    }

    static boolean recordStart(Game game) {
        try {
            start(game);
            return true;
        } catch (IOException | RuntimeException error) {
            CFG.exceptionStack(error);
            PBEditSafety.toast("无法开始剧本 · " + error.getMessage());
            return false;
        }
    }

    static void start(Game game) throws IOException {
        Identity identity = selected(game);
        CampaignRules399s rules = CampaignRules399s.capture(identity.map, identity.tag, identity.source);
        game.campaignIdentity399s = new Identity(identity.map, identity.tag, identity.source, identity.openingDate, false, rules);
        PartyElections.resetCalendar399s();
    }

    static void capture(Save_GameData data) {
        Identity identity = current(CFG.game);
        data.sActiveScenarioTag = identity.tag;
        data.scenarioMap399s = identity.map;
        data.scenarioSource399s = identity.source;
        data.scenarioOpening399s = identity.openingDate;
        data.scenarioProvinceCount399s = CFG.game.getProvincesSize();
        data.scenarioLayout399s = ResourceDeposits.stableGeometry(CFG.game);
        data.scenarioRules399s = identity.rules;
    }

    static void capture(Save_GameData_1 data) {
        Identity identity = current(CFG.game);
        data.sActiveScenarioTag = identity.tag;
        data.scenarioMap399s = identity.map;
        data.scenarioSource399s = identity.source;
        data.scenarioOpening399s = identity.openingDate;
        data.scenarioProvinceCount399s = CFG.game.getProvincesSize();
        data.scenarioLayout399s = ResourceDeposits.stableGeometry(CFG.game);
        data.scenarioRules399s = identity.rules;
    }

    static String tag(Game game) {
        Identity identity = active(game);
        if (identity != null) return identity.tag;
        return game == null ? "" : selectedTag(game.getGameScenarios(), game.getScenarioID());
    }

    static int openingDate(Game game) {
        return current(game).openingDate;
    }

    static CampaignRules399s rules(Game game) {
        Identity identity = active(game);
        return identity == null ? null : identity.rules;
    }

    static String provinceBuffTag() {
        Identity identity = active(CFG.game);
        return identity != null && identity.restored && !PBManager.bEditorActive ? identity.tag : null;
    }

    static FileHandle provinceBuffFile(String path) throws IOException {
        Identity identity = active(CFG.game);
        if (identity != null && identity.restored && !PBManager.bEditorActive) {
            if (identity.source == INTERNAL) return Gdx.files.internal(path);
            if (identity.source == LOCAL && CFG.readLocalFiles()) return Gdx.files.local(path);
            return null;
        }
        return ScenarioGeneration399s.selectedBuffSource(path);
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
