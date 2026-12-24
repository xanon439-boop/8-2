package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

// Reuse the s26 batch, projection, map tools and view stack. Supply stable
// country data so the actual desk can resolve orders and enumerate both sides.
class CFG {
    static int GAME_WIDTH = 1280, GAME_HEIGHT = 720, TEXT_HEIGHT = 20, BUTTON_HEIGHT = 52, PADDING = 4;
    static boolean SPECTATOR_MODE, brushTool;
    static float DENSITY = 1f;
    static Game game = new Game();
    static AoCMap map = new AoCMap();
    static MenuManager menuManager = new MenuManager();
    static TerrainTypesManager terrainTypesManager;
    static int frontTextWidth(String s) { return s.length() * 16; }
}
class Game {
    Civilization current;
    final Civilization[] countries = new Civilization[6];
    Game() {
        for (int i = 0; i < countries.length; i++) countries[i] = new Civilization(i);
    }
    Civilization getCurrentCiv() { return current; }
    int getCivsSize() { return countries.length; }
    Civilization getCiv(int id) { return countries[id]; }
    boolean getCivsAtWar(int a, int b) { return a == 1 && b == 2 || a == 2 && b == 1; }
    boolean isAlly(int a, int b) { return a == b; }
    int getPlayerID_ByCivID(int id) { return -1; }
}
class Save_Civ_GameData { DivisionModel.State divisionState; }
class Civilization {
    final int id;
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    Civilization(int id) { this.id = id; }
    int getCivID() { return id; }
    String getCivName() { return "Civ" + id; }
    Image getFlag() { return null; }
}
class Province {
    final int id;
    Province(int id) { this.id = id; }
    String getName() { return "Town" + id; }
    int getCivsSize() { return 1; }
    int getCivID(int i) { return 2; }
    int getCivID() { return 2; }
    int getArmy(int i) { return 6000; }
    int getIsNotSuppliedForXTurns() { return 0; }
    boolean getSeaProvince() { return false; }
    int getTerrainTypeID() { return 0; }
    int getNeighboringProvincesSize() { return 0; }
}
class FrontlineRules {
    static boolean fog;
    static Province province(int id) { return id < 0 ? null : new Province(id); }
    static boolean visible(int id) { return !fog && !CFG.SPECTATOR_MODE; }
    static boolean valid(int id) { return id > 0 && id < CFG.game.getCivsSize(); }
}
class FieldTouch {
    static Object editor;
    static SeaMap sea;
    static boolean armyTarget;
    static int civ;
    static Set<Long> units = Collections.emptySet();
    static String firstLine(String s) { return s; }
    static void secondLine(PolicyCards.Page page, String s, Runnable r, int i) {}
}

// The game still constructs CombatPanel397q.Tile objects and binds the real
// runnable callbacks. Leave fonts, texture lookups and mobile scrolling out.
class SliderMenu {
    boolean visible;
    List<?> elements;
    void setVisible(boolean value) { visible = value; }
    void initMenu(SliderMenuTitle title, int x, int y, int w, int h, List<?> rows, boolean a, boolean b) {
        BubbleProbe.verifyRoute(true);
        elements = rows;
    }
    void updateMenuElements_IsInView() {}
    int getMenuElementsSize() { return elements.size(); }
    MenuElement getMenuElement(int i) { return (MenuElement)elements.get(i); }
}
class MenuElement {
    boolean clickable;
    boolean getClickable() { return clickable; }
    void setClickable(boolean value) { clickable = value; }
    void actionElement(int i) {}
}
class EventEditorUi {
    static class Row extends MenuElement {
        final String label;
        final Runnable action;
        Row(String s, int x, int y, int w, int h, Runnable r) { label = s; action = r; }
        void actionElement(int i) { action.run(); }
    }
}
class ModalGuard399s9 {
    static boolean isAnyOpen(MenuManager m) {
        return m.block == 10 || OrderMenu.active != null || CombatPanel397q.active != null;
    }
    static void closeAll() { assert !isAnyOpen(CFG.menuManager); }
}
class PolicyCards {
    static class Page {
        int w = 640, pad = 8, y, rh = 48;
        final List<String> lines = new ArrayList<String>();
        final List<MenuElement> rows = new ArrayList<MenuElement>();
        Page(SliderMenu m, Runnable close) { m.elements = rows; }
        void notice(String s) { lines.add(s); }
    }
}
class Hi341 { static List<?> prepare(List<?> rows) { return rows; } }
class AdmiralCatalog { static void decorate(EventEditorUi.Row r, String s, String t) {} }
class ArmySlotPortraits { static void decorate(EventEditorUi.Row r, String s) {} }
class CampaignWindow {
    static String notices;
    static void prepareOrder(OrderMenu m, PolicyCards.Page p, String title, List<?> rows) {
        BubbleProbe.verifyRoute(false);
        notices = title + "\n" + String.join("\n", p.lines);
    }
    static void attachOrder(OrderMenu m) {}
}

// The full roster references Android activities. Model its input-orders phase.
class FrontRoster {
    static int country() {
        return CFG.SPECTATOR_MODE || CFG.game.current == null ? -1 : CFG.game.current.id;
    }
    static String name(int id) { return FrontlineRules.province(id).getName(); }
}

// No supply network or simulation in the UI fixture. Feed a fixed share to
// the real Land397l.restoreBattles when it rebuilds records after load.
class SupplyRules {
    static long localCapacity(int cell) { return 20000; }
    static long localTroops(int cell) { return 6000; }
    static boolean isSupplied(Province p) { return true; }
    static boolean canReceiveReinforcements(Province p) { return true; }
}
class CombatPreview399q {
    double attackerPercent = 63.6;
    static CombatPreview399q planned(List<?> attack, List<?> defense, int cell) {
        assert attack.size() == 1 && defense.size() == 1 && cell == 10;
        return new CombatPreview399q();
    }
}
class Map_Scale {
    float value = 2f;
    boolean scaling;
    float getCurrentScale() { return value; }
    boolean getScaleMode() { return scaling; }
}
class HubSupply {
    static boolean tap(int x, int y) { throw new AssertionError("Tap fell through to another overlay"); }
}
// Collect native column headings and unit names without a font or textures.
class UiLayout {
    static final List<String> labels = new ArrayList<String>();
    static void label(SpriteBatch sb, String s, int x, int y, Color color, float scale) { labels.add(s); }
    static void text(SpriteBatch sb, String s, int x, int y, int w, int h, Color color, boolean centered) {
        labels.add(s);
    }
}
class GameUiPolish399s9 {
    static void drawBattleCardChrome(SpriteBatch sb, int x, int y, int w, int h, int side) {}
}
