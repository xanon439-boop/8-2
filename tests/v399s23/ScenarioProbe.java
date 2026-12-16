package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.g2d.BitmapFont;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

// Host only the world and platform. Menu actions, index getters, page dispatch,
// Pick368, Kr373, configuration and the scenario renderer run from the DEX.
class CFG {
    static int GAME_WIDTH = 1280, GAME_HEIGHT = 588, TEXT_HEIGHT = 16, PADDING = 4;
    static int FOG_OF_WAR, active;
    static boolean SPECTATOR_MODE, SANDBOX_MODE, RANDOM_PLACMENT, RANDOM_FILL;
    static Dialog dialogType;
    static void dialog_True() { throw new AssertionError("Use the DEX CFG for confirmations"); }
    static Game game;
    static AoCMap map;
    static MenuManager menuManager = new MenuManager();
    static BitmapFont fontMain;
    static SettingsManager settingsManager;
    static LanguageManager langManager = new LanguageManager();
    static int frontTextWidth(String s) { return ScenarioRender.width(s); }
    static int getActiveCivInfo() { return active; }
    static void setActiveCivInfo(int id) { active = id; }
    static void updateActiveCivInfo_CreateNewGame() {}
}
class LanguageManager {
    static String presentLanguage = "zh";
    String get(String s) { return s; }
    String getLoading(String s) { return ""; }
}
class PBEditSafety {
    static int warnings;
    static void toast(String text) { assert text.contains("1936"); warnings++; }
}
class StartupMusic399s10 { static int clicks; static void playClick() { clicks++; } }
class Game_Calendar {
    static int currentYear, currentMonth, currentDay;
    static float GAME_SPEED, AI_AGGRESSIVNESS;
}
class AoCMap {
    int id;
    String path = "Earth/";
    int getActiveMapID() { return id; }
    int getNumOfMaps() { return 2; }
    String getFile_ActiveMap_Path() { return path; }
    Map_Coordinates getMapCoordinates() { return new Map_Coordinates(); }
}
class Map_Coordinates { void centerToProvinceID(int id) { assert id == CFG.game.capital; } }
class UnionFlagsToGenerate_Manager {}
class Game_Render_Province {
    static int renders;
    static void updateDrawProvinces() { renders++; }
}
class SaveManager { static boolean gameCanBeContinued; }
class Player {
    boolean initialized;
    void initMetProvince(boolean value) { initialized = value; }
    int civ;
    void setCivID(int id) { civ = id; }
    int getCivID() { return civ; }
}
class Civilization {
    int id;
    Civilization(int id) { this.id = id; }
    int getCapitalProvinceID() { return id * 10; }
    String getCivTag() { return new String[]{"", "fra", "rus", "ger", "can"}[id]; }
    String getCivName() { return getCivTag(); }
    int getNumOfProvinces() { return 3; }
    boolean getFlag_IsNull() { return true; }
}
class Game {
    int provinces = 6596, scenario, capital, selections, loads, inits;
    boolean loadOK = true;
    String scenarioMapLoadedPath, scenarioMapLoadedTag;
    int scenarioMapLoadedSource, scenarioMapLoadedProvinces;
    CampaignIdentity399s.Identity scenarioMapLoadedIdentity;
    Game_Scenarios rows = new Game_Scenarios();
    Player player = new Player();
    Game_Scenarios getGameScenarios() { return rows; }
    int getProvincesSize() { return provinces; }
    int getScenarioID() { return scenario; }
    void setScenarioID(int id) { scenario = id; selections++; }
    boolean tryLoadScenario(boolean editor) {
        assert !editor && "kaissreich".equals(rows.getScenarioTag(scenario));
        loads++;
        return loadOK;
    }
    void initPlayers() { assert loadOK && loads == 1; inits++; }
    int getCivsSize() { return 5; }
    Civilization getCiv(int id) { return new Civilization(id); }
    int getPlayersSize() { return 1; }
    Player getPlayer(int id) { assert id == 0; return player; }
    void setActiveProvinceID(int id) { capital = id; }
    void disableDrawCivlizationsRegions_Players() {}
    void enableDrawCivlizationsRegions_Players() {}
    void enableDrawCivilizationRegions_ActiveProvince() {}
    void enableDrawCivilizationRegions(int id, int mode) {}
}
class ColorPicker_AoC {
    static class PickerAction {}
    boolean getVisible() { return false; }
    void setVisible(boolean visible, PickerAction action) { assert !visible; }
}
class MenuManager {
    int CREATE_NEW_GAME, loadOrder, views;
    Menu view;
    List<List<SliderMenu>> menus;
    boolean options, back;
    boolean getInCreateNewGame() { return view == Menu.eCREATE_NEW_GAME; }
    boolean getVisible_CreateNewGame_Options_Scenarios() { return false; }
    boolean getVisible_CreateNewGame_Options_Pallets() { return false; }
    boolean getVisible_CreateNewGame_Options() { return options; }
    void setVisible_CreateNewGame_Options(boolean value) { options = value; }
    void setVisible_CreateNewGame_CivInfo(boolean value) { assert value; }
    void rebuildCivilizations_Info_Players() {}
    void setBackAnimation(boolean value) { back = value; }
    SliderMenu getDialogMenu() { return null; }
    SliderMenu getKeyboard() { return null; }
    ColorPicker_AoC getColorPicker() { return new ColorPicker_AoC(); }
    void setViewID(Menu value) { view = value; views++; }
    void setOrderOfMenu_LoadGame() { assert view == Menu.eLOADGAME; loadOrder++; }
}

public final class ScenarioProbe {
    static final String TITLE = "世界大战的遗产";
    static final MenuManager manager = CFG.menuManager;

    // Reproduce the game's parallel index, with a namesake in row zero.
    static Game world() throws Exception {
        manager.view = null;
        manager.views = 0;
        CFG.map = new AoCMap();
        Game game = CFG.game = new Game();
        Game_Scenarios rows = game.rows;
        rows.lScenarios_TagsList.addAll(Arrays.asList("other", "kaissreich", "kaissreich2"));
        rows.isInternal.addAll(Arrays.asList(true, false, true));
        Game_Scenarios.SCENARIOS_SIZE = 3;
        for (String column : Arrays.asList("Year", "Month", "Day", "Names")) {
            Field f = Game_Scenarios.class.getDeclaredField("lScenarios_" + column);
            f.setAccessible(true);
            Object value = column.equals("Names") ? TITLE : column.equals("Year") ? 1936 : 1;
            f.set(rows, new ArrayList<Object>(Collections.nCopies(3, value)));
        }
        return game;
    }

    static void reject(Game g) {
        int before = PBEditSafety.warnings;
        Menu_Games.clickNewGame();
        assert !StartupScenario399s10.prepareNewGame(true);
        assert PBEditSafety.warnings == before + 2;
        assert g.selections == 0 && g.loads == 0 && g.inits == 0 && manager.views == 0;
    }

    static void openings() throws Exception {
        Game g = world();
        g.rows.lScenarios_TagsList.set(1, "Kaissreich");
        reject(g);
        g = world(); g.rows = null; reject(g);
        g = world(); g.rows.isInternal.remove(0); reject(g);
        g = world(); g.rows.isInternal.set(1, null); reject(g);
        g = world(); g.rows.setScenarioYear(1, 1935); reject(g);
        g = world(); g.rows.setScenarioMonth(1, 2); reject(g);
        g = world(); g.rows.setScenarioDay(1, 2); reject(g);
        g = world(); g.provinces--; reject(g);
        g = world(); CFG.map.path = "EarthOld/"; reject(g);
        g = world(); CFG.map.id = -1; reject(g);
        g = world(); CFG.map.id = 2; reject(g);
        g = world(); CFG.map = null; reject(g);

        g = world();
        g.loadOK = false;
        Menu_Games.clickNewGame();
        assert g.scenario == 1 && g.loads == 1 && g.inits == 0 && manager.views == 0;
        g = world();
        assert StartupScenario399s10.prepareNewGame(true);
        assert g.scenario == 1 && g.selections == 1 && g.loads == 0 && g.inits == 0;

        for (int i = 0; i < 3; i++) {
            g = world();
            Collections.swap(g.rows.lScenarios_TagsList, i, 1);
            Collections.swap(g.rows.isInternal, i, 1);
            List<?> tags = new ArrayList<Object>(g.rows.lScenarios_TagsList);
            List<?> internal = new ArrayList<Object>(g.rows.isInternal);
            Menu_Games.clickNewGame();
            assert g.scenario == i && g.selections == 1 && g.loads == 1 && g.inits == 1;
            assert manager.views == 1 && manager.getInCreateNewGame();
            assert tags.equals(g.rows.lScenarios_TagsList) && internal.equals(g.rows.isInternal);
            assert Game_Scenarios.SCENARIOS_SIZE == 3;
        }
        // Reuse only a clean opening. A restored save or stale identity must reload.
        for (int i = 0; i <= 10; i++) {
            g = world();
            g.scenario = i == 1 ? 0 : 1;
            g.scenarioMapLoadedPath = i == 2 ? "Old/" : "Earth/";
            g.scenarioMapLoadedProvinces = i == 3 ? 6000 : 6596;
            g.scenarioMapLoadedTag = i == 4 ? "other" : "kaissreich";
            g.scenarioMapLoadedSource = i == 5 ? 1 : 2;
            if (i != 6) g.scenarioMapLoadedIdentity =
                    new CampaignIdentity399s.Identity("Earth/", "kaissreich", 2, 19360101, i == 7);
            Game_Calendar.currentYear = i == 8 ? 1940 : 1936;
            Game_Calendar.currentMonth = i == 9 ? 2 : 1;
            Game_Calendar.currentDay = i == 10 ? 2 : 1;
            Menu_Games.clickNewGame();
            int reload = i == 0 ? 0 : 1;
            assert g.loads == reload && g.inits == reload && g.selections == reload : i;
            assert g.scenario == 1 && manager.views == 1 && manager.getInCreateNewGame();
        }
    }

    static void bypasses() throws Exception {
        Game g = world();
        Menu_CreateNewGame_Top.clickChooseScenario();
        Menu_CreateNewGame_Top top = ScenarioRender.blank(Menu_CreateNewGame_Top.class);
        for (int index : new int[]{0, 1, 4, 5}) top.actionElement(index);
        Menu_CreateNewGame_Options_v2 options = ScenarioRender.blank(Menu_CreateNewGame_Options_v2.class);
        options.actionElement(0);
        options.actionElement(3);
        assert g.selections == 0 && g.loads == 0 && manager.views == 0;
    }

    static void enter() {
        manager.view = Menu.eCREATE_NEW_GAME;
        manager.options = manager.back = false;
        CFG.active = CFG.game.player.civ = 0;
        Pick368.bookmark = true;
        StartupScenario399s10.onEnter();
        assert Kr373.currentPage() == 2;
    }

    static void tap(int x, int y) {
        int before = StartupMusic399s10.clicks;
        assert StartupFlow399s10.pickDown(x, y, 0);
        assert StartupFlow399s10.pickUp(x, y, 0);
        assert StartupMusic399s10.clicks == before + 1 : x + "," + y;
    }

    static void touches(File output) throws Exception {
        Game g = world();
        g.scenario = 1;
        manager.menus = Collections.singletonList(Collections.<SliderMenu>singletonList(
                ScenarioRender.blank(Menu_CreateNewGame.class)));
        StartupConfig399s10.ensureLoaded();
        assert "< 切换剧本".equals(StartupConfig399s10.lobbyBack);
        enter();
        assert "< 返回剧本".equals(StartupConfig399s10.lobbyBack);
        StartupConfig399s10.lobbyBack = "< 我的战史";
        enter();
        assert "< 我的战史".equals(StartupConfig399s10.lobbyBack);
        StartupConfig399s10.reload();
        // Probe the old card, library and sandbox positions before and after the first frame.
        for (boolean draw : new boolean[]{false, true}) {
            for (int x : new int[]{280, 640, 1000}) {
                enter();
                if (draw) ScenarioRender.draw();
                tap(x, 168);
                assert manager.getInCreateNewGame() && !Pick368.bookmark && Kr373.currentPage() == 3;
                assert "< 返回剧本".equals(StartupConfig399s10.lobbyBack);
                Pick368.act(8, 0);
                assert Pick368.bookmark && Kr373.currentPage() == 2 && g.scenario == 1;
            }
            enter();
            if (draw) ScenarioRender.draw();
            tap(940, 290);
            assert Pick368.bookmark && CFG.active == 0;
            tap(980, 508);
            assert !Pick368.bookmark && CFG.active == 3 && g.player.civ == 3 && g.capital == 30;
            enter();
            if (draw) ScenarioRender.draw();
            tap(220, 508);
            assert manager.view == Menu.eGAMES && manager.back;
            enter();
            int loads = manager.loadOrder;
            if (draw) ScenarioRender.draw();
            tap(460, 508);
            assert manager.view == Menu.eLOADGAME && manager.loadOrder == loads + 1;
        }
        enter();
        ScenarioRender.draw();
        ScenarioRender.save(output);
        int clicks = StartupMusic399s10.clicks;
        assert StartupFlow399s10.pickDown(300, 380, 0);
        assert StartupFlow399s10.pickMove(300, 288, 0);
        assert StartupFlow399s10.pickUp(300, 288, 0);
        ScenarioRender.scrolled();
        assert StartupFlow399s10.pickDown(640, 168, 0);
        assert StartupFlow399s10.pickDown(990, 168, 1);
        assert StartupFlow399s10.pickUp(990, 168, 1);
        assert StartupFlow399s10.pickUp(640, 168, 0);
        assert StartupFlow399s10.pickDown(640, 168, 0);
        assert StartupFlow399s10.pickUp(980, 508, 0);
        assert Pick368.bookmark && clicks == StartupMusic399s10.clicks;
        Pick368.bookmark = false;
        assert !StartupScenario399s10.isCapturing();
        assert !StartupScenario399s10.down(640, 168) && !StartupScenario399s10.up(640, 168);
        manager.view = Menu.eGAMES;
        assert !StartupFlow399s10.pickDown(640, 168, 0) && !StartupFlow399s10.pickUp(640, 168, 0);
        assert g.selections == 0 && g.loads == 0 && g.inits == 0 && g.scenario == 1;
    }

    public static void main(String[] args) throws Exception {
        ScenarioRender.setup(new File(args[1]));
        openings();
        bypasses();
        touches(new File(args[0]));
        System.out.println("PASS scenario index, reload guards, menu actions, native touch dispatch and preview");
    }
}

// Run in a fresh VM with the host CFG.class removed. The switch, confirmation,
// failure exit and post-load flow then all come from CFG.dialog_True in the JAR.
class ScenarioConfirmation {
    public static void main(String[] args) throws Exception {
        CFG.menuManager = new MenuManager();
        for (int mode = 0; mode < 3; mode++) {
            Game game = ScenarioProbe.world();
            if (mode == 0) game.rows.lScenarios_TagsList.clear();
            game.loadOK = mode == 2;
            SaveManager.gameCanBeContinued = true;
            CFG.dialogType = Dialog.ALL_NOT_SAVED_PROGRESS_WILL_BE_LOST;
            CFG.dialog_True();
            int expectedRow = mode == 0 ? 0 : 1;
            int completed = mode == 2 ? 1 : 0;
            assert game.scenario == expectedRow && game.selections == expectedRow && game.loads == expectedRow;
            assert game.player.initialized == (mode != 0);
            assert game.inits == completed && Game_Render_Province.renders == completed;
            assert SaveManager.gameCanBeContinued == (mode != 2);
            assert CFG.menuManager.views == completed && CFG.menuManager.getInCreateNewGame() == (mode == 2);
        }
        System.out.println("PASS CFG confirmation, failure exit and continuation flag");
    }
}
