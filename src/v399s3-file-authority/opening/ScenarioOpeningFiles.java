package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.List;
import java.util.Objects;

final class ScenarioOpeningFiles {
    private static volatile Object selection;
    private final Object selectionAtLoad = selection;
    private final boolean useCampaign;
    private final Files files;

    static void refreshSelection() {
        selection = new Object();
    }
    private final String mapPath;
    private final String tag;
    private final Boolean internal;
    private final FileHandle file;
    private final long modified;
    private final long length;
    private final boolean usesRulesSnapshot;
    private final CampaignRules399s rulesSnapshot;

    ScenarioOpeningFiles(Game game, int scenario, String suffix) {
        this(game, scenario, suffix, false);
    }

    ScenarioOpeningFiles(Game game, int scenario, String suffix, boolean useCampaign) {
        this.useCampaign = useCampaign;
        usesRulesSnapshot = useCampaign && "_RULES.json".equals(suffix);
        rulesSnapshot = usesRulesSnapshot ? CampaignIdentity399s.rules(game) : null;
        files = Gdx.files;
        mapPath = activeMapPath();
        Game_Scenarios rows = rows(game);
        boolean saved = campaign(game);
        tag = saved ? game.campaignIdentity399s.tag : selectedTag(rows, scenario);
        internal = saved ? campaignSource(game) : tag == null ? null : selectedSource(rows, scenario);
        if (rulesSnapshot != null || files == null || mapPath == null || internal == null) {
            file = null;
        } else {
            String path = "map/" + mapPath + "scenarios/" + tag + "/" + tag + suffix;
            file = internal ? files.internal(path) : files.local(path);
        }
        modified = file == null || internal ? 0L : file.lastModified();
        length = file == null || internal ? 0L : file.length();
    }

    private static String activeMapPath() {
        AoCMap map = CFG.map;
        if (map == null) return null;
        int active = map.getActiveMapID();
        return active >= 0 && active < map.getNumOfMaps() ? map.getFile_ActiveMap_Path() : null;
    }

    private static Game_Scenarios rows(Game game) {
        return game == null ? null : game.getGameScenarios();
    }

    private static String selectedTag(Game_Scenarios rows, int scenario) {
        if (rows == null) return null;
        List<?> tags = rows.lScenarios_TagsList;
        List<?> sources = rows.isInternal;
        if (tags == null || sources == null || tags.size() != sources.size()) {
            throw new IllegalStateException("剧本标签表与来源表不同步");
        }
        if (scenario < 0 || scenario >= tags.size()) return null;
        String tag = rows.getScenarioTag(scenario);
        if (tag == null || tag.isEmpty()) throw new IllegalStateException("选中的剧本行缺少标签：" + scenario);
        return tag;
    }

    private static Boolean selectedSource(Game_Scenarios rows, int scenario) {
        if (rows.isInternal.get(scenario) == null) {
            throw new IllegalStateException("选中的剧本行缺少来源：" + scenario);
        }
        return rows.getScenarioIsInternal(scenario);
    }

    static int openingDate(Game game) {
        if (game != null && game.campaignIdentity399s != null && game.campaignIdentity399s.restored
                && Objects.equals(activeMapPath(), game.campaignIdentity399s.map)) {
            return game.campaignIdentity399s.openingDate;
        }
        Game_Scenarios rows = rows(game);
        int row = game == null ? -1 : game.getScenarioID();
        if (rows == null || row < 0 || row >= rows.lScenarios_TagsList.size()) return 0;
        return PartyElections.date(rows.getScenarioYear(row), rows.getScenarioMonth(row), rows.getScenarioDay(row));
    }

    private boolean campaign(Game game) {
        return useCampaign && game != null && game.campaignIdentity399s != null && game.campaignIdentity399s.restored
                && Objects.equals(mapPath, game.campaignIdentity399s.map);
    }

    private static Boolean campaignSource(Game game) {
        int source = game.campaignIdentity399s.source;
        return source == CampaignIdentity399s.INTERNAL ? Boolean.TRUE
                : source == CampaignIdentity399s.LOCAL ? Boolean.FALSE : null;
    }

    boolean matches(Game game, int scenario) {
        if (selectionAtLoad != selection || files != Gdx.files || !Objects.equals(mapPath, activeMapPath())) return false;
        if (usesRulesSnapshot) {
            if (rulesSnapshot != CampaignIdentity399s.rules(game)) return false;
            if (rulesSnapshot != null) return true;
        }
        Game_Scenarios rows = rows(game);
        boolean saved = campaign(game);
        String currentTag = saved ? game.campaignIdentity399s.tag : selectedTag(rows, scenario);
        Boolean currentSource = saved ? campaignSource(game) : currentTag == null ? null : selectedSource(rows, scenario);
        return Objects.equals(tag, currentTag) && Objects.equals(internal, currentSource)
                && (file == null || internal || modified == file.lastModified() && length == file.length());
    }

    JsonValue read() {
        if (rulesSnapshot != null) return rulesSnapshot.rules == null ? null : new JsonReader().parse(rulesSnapshot.rules);
        return file == null || !file.exists() ? null : new JsonReader().parse(file.readString("UTF-8"));
    }
}
