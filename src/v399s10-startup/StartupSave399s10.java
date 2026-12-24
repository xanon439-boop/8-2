package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture$TextureFilter;
import com.badlogic.gdx.utils.Json;
import java.util.ArrayList;

public final class StartupSave399s10 {
    public static volatile boolean pendingNewGameDispatch = false;

    public static final class SavePreview {
        public boolean available;
        public boolean inMemory;
        public String civTag;
        public String civName;
        public String gameDate;
        public String saveKey;
        public int turn;
        public Image flagImage;
        private boolean ownsFlag;

        private SavePreview() {}
    }

    public static final SavePreview CURRENT = new SavePreview();
    private static AoCMap cachedMap;
    private static int cachedMapId;
    private static Civilization cachedCiv;
    private static boolean cachedContinuable;
    private static boolean refreshed;

    private StartupSave399s10() {}

    public static void disposeOwnedFlag() {
        if (!CURRENT.ownsFlag) return;
        Image flag = CURRENT.flagImage;
        CURRENT.ownsFlag = false;
        CURRENT.flagImage = null;
        refreshed = false;
        if (flag != null) flag.dispose();
    }

    public static void invalidate() {
        refreshed = false;
        cachedMap = null;
        cachedCiv = null;
        disposeOwnedFlag();
        CURRENT.available = false;
        CURRENT.inMemory = false;
        CURRENT.civTag = null;
        CURRENT.civName = null;
        CURRENT.gameDate = null;
        CURRENT.saveKey = null;
        CURRENT.turn = 0;
        CURRENT.flagImage = null;
    }

    private static Civilization currentPlayer() {
        Game game = CFG.game;
        if (game == null || game.getCivsSize() <= 1 || CFG.PLAYER_TURNID < 0
                || CFG.PLAYER_TURNID >= game.getPlayersSize()) return null;
        Player player = game.getPlayer(CFG.PLAYER_TURNID);
        if (player == null) return null;
        int id = player.getCivID();
        if (id <= 0 || id >= game.getCivsSize()) return null;
        Civilization civ = game.getCiv(id);
        return civ != null && civ.getCivID() == id ? civ : null;
    }

    public static void refresh(boolean force) {
        // getFile_ActiveMap_Path() builds a string, even on an unchanged map.
        AoCMap map = CFG.map;
        int mapId = map == null ? -1 : map.getActiveMapID();
        boolean continuable = SaveManager.gameCanBeContinued;
        Civilization civ = continuable ? currentPlayer() : null;
        if (!force && refreshed && cachedMap == map && cachedMapId == mapId
                && cachedContinuable == continuable && cachedCiv == civ
                && (civ == null || CURRENT.turn == Game_Calendar.TURN_ID)) return;

        invalidate();
        cachedMap = map;
        cachedMapId = mapId;
        cachedContinuable = continuable;
        cachedCiv = civ;
        if (civ != null) {
            CURRENT.civTag = civ.getCivTag();
            CURRENT.civName = civ.getCivName();
            CURRENT.gameDate = Game_Calendar.getCurrentDate();
            CURRENT.turn = Game_Calendar.TURN_ID;
            CURRENT.flagImage = civ.getFlag();
            CURRENT.inMemory = true;
            CURRENT.available = true;
        } else if (map != null && mapId >= 0) {
            try {
                readLatest(map.getFile_ActiveMap_Path());
            } catch (RuntimeException ex) {
                CFG.exceptionStack(ex);
            }
        }
        refreshed = true;
    }

    private static void readLatest(String mapPath) {
        String[] rows = SaveStore399s.rows();
        if (rows == null || rows.length == 0) return;
        Json json = new Json();
        json.setElementType(SaveManager$ConfigSaveInfo.class, "Data_Save_Info",
                SaveManager$Data_Save_Info.class);
        long newest = Long.MIN_VALUE;
        String latestTag = null;
        SaveManager$Data_Save_Info info = null;
        for (int i = 0; i < rows.length; i++) {
            String tag = rows[i];
            if (!SaveDisk399s.validTag(tag)) continue;
            try {
                FileHandle file = Gdx.files.local("saves/games/" + mapPath + tag + "/" + tag + ".json");
                long modified = file.lastModified();
                if (modified < newest) continue;
                SaveManager$ConfigSaveInfo config = (SaveManager$ConfigSaveInfo) json.fromJson(
                        SaveManager$ConfigSaveInfo.class, file.readString("UTF-8"));
                if (config == null || config.Data_Save_Info == null || config.Data_Save_Info.isEmpty()) continue;
                SaveManager$Data_Save_Info candidate = (SaveManager$Data_Save_Info) config.Data_Save_Info.get(0);
                if (candidate == null || candidate.PLAYER_TAG == null || candidate.PLAYER_TAG.isEmpty()) continue;
                // Only a parsed row advances the timestamp. Later rows win ties.
                newest = modified;
                latestTag = tag;
                info = candidate;
            } catch (RuntimeException ex) {
                CFG.exceptionStack(ex);
            }
        }
        if (info == null) return;
        CURRENT.saveKey = SaveStore399s.key(latestTag);
        CURRENT.civTag = info.PLAYER_TAG;
        CURRENT.civName = CFG.langManager.getCiv(info.PLAYER_TAG);
        CURRENT.gameDate = info.GameDate;
        CURRENT.turn = info.Turn;
        CURRENT.flagImage = loadFlag(info.PLAYER_TAG);
        CURRENT.ownsFlag = CURRENT.flagImage != null;
        CURRENT.available = true;
    }

    private static Image loadFlag(String tag) {
        Texture texture = null;
        try {
            FileHandle file = Gdx.files.internal("game/flags/" + tag + ".png");
            if (!file.exists()) {
                String base = CFG.ideologiesManager.getRealTag(tag);
                file = Gdx.files.internal("game/flags/" + base + ".png");
                if (!file.exists()) {
                    String path = "game/civilizations_editor/" + base + "/" + base + "_FL.png";
                    file = CFG.isAndroid() ? Gdx.files.local(path) : Gdx.files.internal(path);
                    if (!file.exists()) return null;
                }
            }
            texture = new Texture(file);
            return new Image(texture, Texture$TextureFilter.Nearest);
        } catch (RuntimeException ex) {
            if (texture != null) texture.dispose();
            return null;
        }
    }

    public static boolean continueLatest() {
        if (!CURRENT.available) return false;
        pendingNewGameDispatch = false;
        if (CURRENT.inMemory) {
            CFG.menuManager.setViewID(Menu.eINGAME);
            CFG.menuManager.setVisible_InGame_Options(false);
            try {
                if (!CFG.SPECTATOR_MODE) {
                    int capital = CFG.game.getCurrentCiv().getCapitalProvinceID();
                    if (capital >= 0) {
                        CFG.map.getMapCoordinates().centerToProvinceID(capital);
                        CFG.game.setActiveProvinceID(capital);
                    }
                }
            } catch (IndexOutOfBoundsException ignored) {
                // Menu_Games keeps the in-game view if centering fails.
            }
            return true;
        }

        ArrayList<String> keys = new ArrayList<String>(1);
        keys.add(CURRENT.saveKey);
        try {
            if (!SaveStore399s.load(keys, 0, CFG.gameNewGame)) {
                invalidate();
                return false;
            }
        } catch (RuntimeException ex) {
            CFG.exceptionStack(ex);
            invalidate();
            return false;
        }
        RTS.reset();
        CFG.game.disableDrawCivlizationsRegions_Players();
        CFG.viewsManager.disableAllViews();
        if (CFG.map.getMapScale().getCurrentScale() < Map_Scale.STANDARD_SCALE) {
            CFG.map.getMapScale().setCurrentScale(Map_Scale.STANDARD_SCALE);
        }
        CFG.EDITOR_ACTIVE_GAMEDATA_TAG = CFG.langManager.get("SavedGame");
        CFG.startTheGameData = new Start_The_Game_Data(false);
        CFG.menuManager.setViewIDWithoutAnimation(Menu.eSTART_THE_GAME);
        return true;
    }
}
