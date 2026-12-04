package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class CampaignSaveRead399s {
    private static final ThreadLocal<CampaignSaveRead399s> ACTIVE = new ThreadLocal<>();

    private final String tag;
    private final FileHandle root;
    private final boolean split;
    private final Map<String, Object> parts = new HashMap<>();
    private CampaignIdentity399s.Identity identity;
    private float aggressiveness;

    private CampaignSaveRead399s(String tag, FileHandle root, boolean split) {
        this.tag = tag;
        this.root = root;
        this.split = split;
    }

    private static CampaignSaveRead399s prepare(Game game, int index, boolean requireSplit) {
        SaveSafe.beginLoad();
        try {
            boolean local = CFG.readLocalFiles();
            String directory = "saves/games/" + CFG.map.getFile_ActiveMap_Path();
            String[] tags = file(directory + "Age_of_Civilizations", local).readString("UTF-8").split(";");
            if (index < 0 || index >= tags.length || !SaveDisk399s.validTag(tags[index])) {
                throw new IOException("找不到所选存档槽");
            }
            String tag = tags[index];
            String path = directory + tag;
            boolean split = requireSplit || file(path + "/" + tag + "_1", true).exists()
                    || file(path + "/" + tag + "_1", false).exists();
            CampaignSaveRead399s prepared = new CampaignSaveRead399s(tag, file(path, local), split);
            if (split) prepared.readSplit(game);
            else prepared.readLegacy(game);
            return prepared;
        } catch (IOException | RuntimeException error) {
            SaveSafe.lastLoadFailed = true;
            CFG.exceptionStack(error);
            PBEditSafety.toast("无法读档 · " + error.getMessage());
            return null;
        }
    }

    static void open(Game_NewGame menu, int index) {
        CampaignSaveRead399s prepared = prepare(CFG.game, index, false);
        if (prepared == null) return;
        ACTIVE.set(prepared);
        try {
            menu.applyLoadedGame399s(index);
        } finally {
            ACTIVE.remove();
        }
    }

    static void load(Game game, int index, boolean requireSplit) {
        CampaignSaveRead399s prepared = ACTIVE.get();
        if (prepared != null) {
            prepared.apply(game);
            return;
        }
        prepared = prepare(game, index, requireSplit);
        if (prepared == null) return;
        ACTIVE.set(prepared);
        try {
            prepared.apply(game);
        } finally {
            ACTIVE.remove();
        }
    }

    private void apply(Game game) {
        if (split) game.applySplitSave399s(0);
        else game.applyLegacySave399s(0);
    }

    static String[] tags() {
        return new String[] {ACTIVE.get().tag};
    }

    static Object take(FileHandle file) {
        return ACTIVE.get().parts.remove(file.name());
    }

    static Save_GameData_4 takeProvinces() {
        CampaignSaveRead399s prepared = ACTIVE.get();
        return (Save_GameData_4) prepared.parts.remove(prepared.tag + "_4");
    }

    static void installIdentity(Game game) {
        CampaignIdentity399s.install(game, ACTIVE.get().identity);
    }

    static boolean applyAggressiveness(FileHandle unusedFile, boolean unusedRequired) {
        Game_Calendar.AI_AGGRESSIVNESS = ACTIVE.get().aggressiveness;
        return true;
    }

    private void readLegacy(Game game) throws IOException {
        Save_GameData data = required("", Save_GameData.class);
        identity = CampaignIdentity399s.prepare(game, data);
        validateCivilizations(data.lCivsData, data.lCivsDiploData, tag);
        if (data.lCivsFocusData == null || data.lCivsFocusData.isEmpty()) {
            data.lCivsFocusData = emptyFocus(data.lCivsData);
        } else {
            validateFocus(data.lCivsFocusData, data.lCivsData.size(), tag);
        }
        validateList(data.lPlayers, Save_Player_GameData.class, tag);
        validateList(data.lAlliances, Alliance.class, tag);
        validateList(data.lWars, War_GameData.class, tag);
        validateList(data.lPeaceTreaties, PeaceTreaty_GameData_MessageData.class, tag);
        validateList(data.lPlagues_INGAME, Plague_GameData.class, tag);
        readTimelapse();
        readAggressiveness(false);
    }

    private void readSplit(Game game) throws IOException {
        Save_GameData_1 header = required("_1", Save_GameData_1.class);
        Save_GameData_4 provinces;
        try {
            provinces = required("_4", Save_GameData_4.class);
        } catch (IOException error) {
            throw new IOException("无法读取存档的省份分卷 · " + error.getMessage(), error);
        }
        identity = CampaignIdentity399s.prepare(game, header, provinces);
        Save_GameData_2 civilizations = required("_2X", Save_GameData_2.class);
        Save_GameData_3 diplomacy = required("_3", Save_GameData_3.class);
        validateCivilizations(civilizations.lCivsData, diplomacy.lCivsDiploData, tag + "_2X / _3");
        Save_Game_Zetvl focus;
        FileHandle focusFile = root.child(tag + "_Zetvl");
        if (currentExists(focusFile)) {
            focus = read(focusFile, Save_Game_Zetvl.class);
            validateFocus(focus.lCivsFocusData, civilizations.lCivsData.size(), focusFile.name());
        } else {
            focus = new Save_Game_Zetvl();
            focus.lCivsFocusData = emptyFocus(civilizations.lCivsData);
            parts.put(focusFile.name(), focus);
        }
        validateList(required("_5", Save_GameData_5.class).lPlayers, Save_Player_GameData.class, tag + "_5");
        validateList(required("_6", Save_GameData_6.class).lAlliances, Alliance.class, tag + "_6");
        validateList(required("_7", Save_GameData_7.class).lWars, War_GameData.class, tag + "_7");
        validateList(required("_8", Save_GameData_8.class).lPeaceTreaties,
                PeaceTreaty_GameData_MessageData.class, tag + "_8");
        validateList(required("_9", Save_GameData_9.class).lPlagues_INGAME, Plague_GameData.class, tag + "_9");
        required("_10", Save_GameData_10.class);
        required("_11", Save_GameData_11.class);
        readTimelapse();
        readAggressiveness(true);
    }

    private void readTimelapse() throws IOException {
        FileHandle timelapse = root.child("TS");
        read(timelapse.child(tag + "_O"), Timelapse_Owners_GameData.class);
        read(timelapse.child(tag + "_T"), Timelapse_GameData.class);
        read(timelapse.child(tag + "_S"), Timelapse_Stats_GameData.class);
    }

    private <T> T required(String suffix, Class<T> type) throws IOException {
        return read(root.child(tag + suffix), type);
    }

    private <T> T read(FileHandle handle, Class<T> type) throws IOException {
        try {
            if (!currentExists(handle)) throw new IOException("缺少文件");
            FileHandle source = handle.type() == com.badlogic.gdx.Files$FileType.Local
                    ? new FileHandle(ScenarioIndex399s.readableLocalFile(handle)) : handle;
            Object value = CFG.deserialize(source.readBytes());
            if (!type.isInstance(value)) throw new IOException("预期为 " + type.getSimpleName());
            parts.put(handle.name(), value);
            return type.cast(value);
        } catch (Exception error) {
            throw new IOException(handle.name() + " · " + error.getMessage(), error);
        }
    }

    private void readAggressiveness(boolean required) throws IOException {
        FileHandle handle = root.child(tag + "_2");
        if (!required && !currentExists(handle)) return;
        float value = read(handle, Save_GameData2.class).AI_AGGRESSIVNESS;
        if (Float.isNaN(value) || Float.isInfinite(value)) throw new IOException(handle.name() + " · AI 好战度无效");
        aggressiveness = value;
    }

    private static boolean currentExists(FileHandle handle) throws IOException {
        return handle.type() == com.badlogic.gdx.Files$FileType.Local
                ? ScenarioIndex399s.localExists(handle) : handle.exists();
    }

    private static FileHandle file(String path, boolean local) {
        return local ? Gdx.files.local(path) : Gdx.files.internal(path);
    }

    private static void validateCivilizations(List<?> civs, List<?> diplomacy, String file) throws IOException {
        validateList(civs, Save_Civ_GameData.class, file);
        validateList(diplomacy, Save_CivDiplo_GameData.class, file);
        if (civs.size() != diplomacy.size()) throw new IOException(file + " · 文明与外交分卷行数不一致");
        for (Object row : diplomacy) {
            Save_CivDiplo_GameData state = (Save_CivDiplo_GameData) row;
            validateList(state.lNonAggressionPacts, Save_CivDiploInfo_GameData.class, file);
            validateList(state.lDefensivePact, Save_CivDiploInfo_GameData.class, file);
            validateList(state.lGuarantee, Save_CivDiploInfo_GameData.class, file);
            validateList(state.lMilitirayAccess, Save_CivDiploInfo_GameData.class, file);
        }
    }

    private static void validateFocus(List<?> focus, int civs, String file) throws IOException {
        validateList(focus, Save_Game_CivFocus.class, file);
        if (focus.size() != civs) throw new IOException(file + " · 文明与国策分卷行数不一致");
    }

    private static void validateList(List<?> values, Class<?> type, String file) throws IOException {
        if (values == null) throw new IOException(file + " · 缺少 " + type.getSimpleName() + " 列表");
        for (Object value : values) {
            if (!type.isInstance(value)) throw new IOException(file + " · 无效的 " + type.getSimpleName() + " 记录");
        }
    }

    private static List<Save_Game_CivFocus> emptyFocus(List<?> civs) {
        List<Save_Game_CivFocus> result = new ArrayList<>(civs.size());
        for (int i = 0; i < civs.size(); i++) {
            Save_Game_CivFocus focus = new Save_Game_CivFocus(i + 1);
            focus.loadCivFocus(((Save_Civ_GameData) civs.get(i)).sCivTag);
            result.add(focus);
        }
        return result;
    }
}
