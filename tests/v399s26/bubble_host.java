package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.List;

// No OpenGL context. Native BattleArt397q and Markers397r take their texture-free
// paths. Observe labels and deliberately leave the batch tinted at the fill boundary.
class BubbleBatch extends SpriteBatch {
    boolean drawing;
    Color tint;
    public boolean isDrawing() { return drawing; }
    public Color getColor() { return tint; }
    public void setColor(Color c) { tint.set(c); }
}
class UiLayout {
    static final List<String> labels = new ArrayList<String>();
    static int failAt;
    static void label(SpriteBatch sb, String s, int x, int y, Color color, float scale) {
        labels.add(s);
        if (labels.size() == failAt) throw new IllegalStateException("font unavailable");
    }
}
class WarRoomTheme {
    static final Color PANEL = Color.BLACK;
    static void fill(SpriteBatch sb, int x, int y, int w, int h, Color color) { sb.setColor(color); }
}
class UiPolish399b {
    static void combatBar(SpriteBatch sb, int x, int y, int size, int pct, boolean active) {}
}

class Game_Calendar {
    static int TURN_ID = 42;
    static int currentTurn() { return TURN_ID; }
}
class CFG {
    static int GAME_WIDTH = 1280, GAME_HEIGHT = 720, TEXT_HEIGHT = 20;
    static boolean SPECTATOR_MODE, brushTool;
    static Game game = new Game();
    static AoCMap map = new AoCMap();
    static MenuManager menuManager = new MenuManager();
    static int frontTextWidth(String s) { return s.length() * 16; }
}
class Game {
    Civilization current;
    int hoverCalls;
    int setProvinceID_HoverAProvince(int x, int y) {
        assert x == 270 && y == 150;
        hoverCalls++;
        return -1;
    }
    Civilization getCurrentCiv() { return current; }
    int getCivsSize() { return 6; }
    Civilization getCiv(int id) { return new Civilization(id); }
}
class Save_Civ_GameData {}
class Civilization {
    final int id;
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    Civilization(int id) { this.id = id; }
    int getCivID() { return id; }
    String getCivName() { return "Civ" + id; }
}
class AoCMap {
    final Map_Scale scale = new Map_Scale();
    final Map_Coordinates pos = new Map_Coordinates();
    Map_Scale getMapScale() { return scale; }
    Map_Coordinates getMapCoordinates() { return pos; }
}
class Map_Coordinates {
    int x, y;
    int getPosX() { return x; }
    int getPosY() { return y; }
}
class Map_Scale {
    float value = 2f;
    float getCurrentScale() { return value; }
}
class Province {
    final int id;
    Province(int id) { this.id = id; }
    String getName() { return "Town" + id; }
}
class FrontlineRules {
    static Province province(int id) { return id < 0 ? null : new Province(id); }
    static boolean visible(int id) { return !CFG.SPECTATOR_MODE; }
}
class SeaMap {
    static int x(Province p, float scale) { return (int)((p.id * 30 + CFG.map.pos.x) * scale); }
    static int y(Province p, float scale) { return (int)((150 + CFG.map.pos.y) * scale); }
    static boolean controlsMap() { return CFG.menuManager.block == 8; }
}
class FieldTouch { static Object editor; static SeaMap sea; }
class SeaAreas { static boolean targeting; }
class OccMap340 {
    static boolean occupied;
    static boolean active() { return occupied; }
}
class ResourceMap { static boolean active() { return CFG.menuManager.block == 7; } }
class Land397l { static boolean friendly(int a, int b) { return a == b; } }
class FrontRoster { static int country() { return -1; } }

// Retain OrderMenu.show, wrapping, close and back dispatch. Supply the surrounding
// view stack and observe the notice rows instead of constructing a mobile layout.
class SliderMenu {
    boolean visible;
    void setVisible(boolean value) { visible = value; }
}
class MenuManager {
    int block, view;
    boolean getInGameView() { return block != 1; }
    boolean getVisible_InGame() { return block != 2; }
    boolean getVisible_InGame_FlagAction() { return block == 3; }
    boolean getVisible_InGame_FlagAction_Console() { return block == 4; }
    boolean getInGameView_Options() { return block == 5; }
    boolean getInGameView_EndOfGame() { return block == 6; }
    boolean uiCanTopTouch() { return block != 9; }
    int getViewID() { return view; }
    int pbufOpenPanel(SliderMenu p) { return view = 1; }
    void pbufReopen(int group, SliderMenu p) { view = group; }
    void pbufRestoreView(int v) { view = v; }
}
class ModalGuard399s9 {
    static boolean isAnyOpen(MenuManager m) { return m.block == 10 || OrderMenu.active != null; }
    static void closeAll() { assert !isAnyOpen(CFG.menuManager); }
}
class PolicyCards {
    static class Page {
        int w = 640, pad = 8;
        final List<String> lines = new ArrayList<String>();
        Page(SliderMenu m, Runnable close) {}
        void notice(String s) { lines.add(s); }
    }
}
class Hi341 { static List<?> prepare(List<?> rows) { assert rows.isEmpty(); return rows; } }
class Quick398t { static void layout(PolicyCards.Page page, List<?> rows) {} }
class Direct397z { static void quantities(OrderMenu m, PolicyCards.Page page) {} }
class MapRail { static void followFleetPage(OrderMenu m) {} }
class CampaignWindow {
    static String notices;
    static void prepareOrder(OrderMenu m, PolicyCards.Page p, String title, List<?> rows) {
        assert rows.isEmpty();
        notices = title + "\n" + String.join("\n", p.lines);
    }
    static void attachOrder(OrderMenu m) {}
}
class Touch397s {
    static int origin(MenuManager m, int view) { return view; }
    static void layout(PolicyCards.Page page, List<?> a, List<?> b) {}
    static void opened(OrderMenu m, String s, List<?> a, List<?> b) { assert s.equals(CampaignWindow.notices); }
    static void closing(OrderMenu m) {}
}
