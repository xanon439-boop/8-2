package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.util.Arrays;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;

// No Android window, map input, sound, bitmap assets or live world required.
class CFG {
    static boolean LOGS = true, SPECTATOR_MODE = true, LANDSCAPE = true;
    static Game game = new Game();
    static Game_Action gameAction = new Game_Action();
    static AoCMap map = new AoCMap();
    static SoundsManager soundsManager = new SoundsManager();
    static MenuManager menuManager;
    static BitmapFont fontMain;
    static int GAME_WIDTH = 720, GAME_HEIGHT = 360, PADDING = 4, TEXT_HEIGHT = 16, BUTTON_HEIGHT = 48;
    static int PLAYER_TURNID, ACTIVE_PROVINCE_INFO = 1, slidePosX, slidePosY;
    static float GUI_SCALE = 1f, DENSITY = 1f;
    static int frontTextWidth(String s) { return s.codePointCount(0, s.length()) * TEXT_HEIGHT; }
    static void setRender_3(boolean b) {}
    static boolean isAndroid() { return true; }
    static boolean isIOS() { return false; }
    static void exceptionStack(Throwable t) { throw new AssertionError(t); }
}
class ImageManager { static Image getImage(int i) { return new Image(); } }
class Image { int getHeight() { return 32; } }
class AoCGame { static int LEFT; }
class AoCMap {
    Map_BG getMapBG() { return new Map_BG(); }
    Map_TouchManager getMapTouchManager() { return new Map_TouchManager(); }
    Map_Scale getMapScale() { return new Map_Scale(); }
    Map_Scroll getMapScroll() { return new Map_Scroll(); }
}
class Map_TouchManager { void setActionMap(boolean active) { assert !active; } }
class Map_Scale { void resetScaleInfo() {} }
class Map_Scroll { void resetScrollInfo() {} }
class Map_BG { int getMinimapHeight() { return 80; } }

class Game {
    final Civilization[] civs = new Civilization[315];
    int size = civs.length;
    Game() {
        for (int i = 1; i < size; i++) civs[i] = new Civilization(i);
    }
    int active = 88;
    int getCivsSize() { return size; }
    Civilization getCiv(int i) { assert i > 0 && i < size; return civs[i]; }
    Civilization getCurrentCiv() { return getCiv(active); }
    int getPlayersSize() { return 1; }
    Player getPlayer(int i) { return new Player(); }
}
class Player { int getCivID() { return CFG.game.active; } }
class Civilization {
    Save_Civ_GameData civGameData = new Save_Civ_GameData();
    final int id;
    Civilization(int i) {
        id = i;
        if (i == 88) {
            civGameData.mpInitialized = true;
            civGameData.iManPower = 234;
            civGameData.divisionState = new DivisionModel.State();
            DivisionModel.Division div = new DivisionModel.Division();
            div.men = 456;
            civGameData.divisionState.divisions.add(div);
        }
    }
    int getCivID() { return id; }
    int getNumOfProvinces() { return id == 314 ? 0 : 2; }
    String getCivName() {
        if (id == 88) return "Gold Coast";
        if (id == 314) return "贷款共和国";
        return "国" + id;
    }
    long countPopulation() { return 1000 + id; }
}
class SoundsManager {
    static int SOUND_CLICK;
    void playSound(int n) { throw new AssertionError("unexpected click sound"); }
}

public class ScrollProbe {
    // Used only for the extra callback check. NoMoney291.ui needs the exact class name.
    static class Observed extends Menu_InGame_FlagAction_Bot_Left {
        protected void actionElement(int index) { throw new AssertionError("click " + index); }
    }
    // A press not consumed by the list would activate this underlying button.
    static class Behind extends SliderMenu {
        Behind() {
            MenuElement button = new MenuElement();
            button.typeOfElement = MenuElement.TypeOfElement.BUTTON;
            button.setClickable(true);
            button.setWidth(CFG.GAME_WIDTH);
            button.setHeight(CFG.GAME_HEIGHT);
            initMenu(null, 0, 0, CFG.GAME_WIDTH, CFG.GAME_HEIGHT, Arrays.asList(button), true, false);
        }
        protected void actionElement(int index) { throw new AssertionError("underlying click"); }
    }

    static MenuManager manager;
    static SliderMenu panel;
    static void set(String name, Object value) throws Exception {
        Field f = MenuManager.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(manager, value);
    }

    static void setup() throws Exception {
        // Keep the real dispatcher without creating every game screen and its textures.
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u = f.get(null);
        manager = (MenuManager)u.getClass().getMethod("allocateInstance", Class.class).invoke(u, MenuManager.class);
        CFG.menuManager = manager;
        SliderMenu empty = new SliderMenu();
        empty.setVisible(false);
        set("keyboard", empty);
        set("dialogMenu", empty);
        set("viewID", 0);
        set("INGAME", 0);
        set("MAINMENU", -1);
        set("menus", Arrays.asList(Arrays.asList(empty, new Behind())));
        set("orderOfMenu", Arrays.asList(Arrays.asList(0, 1)));
        for (String key : new String[]{"activeMenuElementID", "activeSliderMenuID",
                "hoverActiveMenuElementID", "hoverActiveSliderMenuID"})
            set(key, -1);
    }

    static void open(SliderMenu menu) {
        panel = menu;
        manager.resetMobileHover();
        manager.getActiveMenu().set(0, panel);
        panel.setVisible(true);
        // Only test legacy card layout on the country list. Fallback decision cards need assets.
        if (panel.getMenuElementsSize() > 1) Panel307.sync(panel);
        NoMoney291.ui(panel);
        assert !panel.getScrollableX();
        assert panel.getMenuPosY() == panel.getPosY();
        System.out.println("panel=" + panel.getWidth() + "x" + panel.getHeight()
                + " rows=" + panel.getMenuElementsSize() + " first=" + text(0));
    }

    static String text(int index) {
        return panel.getMenuElement(index).getText();
    }

    static boolean inView(int index) {
        MenuElement row = panel.getMenuElement(index);
        int top = panel.getMenuPosY() + row.getPosY() - panel.getPosY();
        return row.getIsInView() && top >= 0 && top + row.getHeight() <= panel.getHeight();
    }

    static void gesture(int direction) {
        int x = panel.getPosX() + panel.getWidth() / 2;
        int y = panel.getPosY() + panel.getHeight() / 2 - direction * (panel.getHeight() / 3);
        gestureAt(x, y, direction, panel.getHeight() / 9);
    }

    static void gestureAt(int x, int y, int direction, int step) {
        Touch.resetAllModes();
        manager.resetMobileHover();
        assert manager.actionDown(x, y) : "missed " + x + "," + y;
        assert manager.getActiveMenuElementID() >= 0;
        assert manager.getSliderMenuMode() == panel.getScrollableY();
        assert manager.getActiveSliderMenuID() == 0 : "passed through at " + x + "," + y;
        if (direction != 0) {
            for (int i = 0; i < 6; i++) {
                y += direction * step;
                assert manager.actionMove(x, y);
                panel.update();
            }
        }
        // A false release would be forwarded to the map, even if the menu consumed the press.
        assert manager.actionUp(x, y) : "release passed through at " + x + "," + y;
        panel.update();
        assert panel.getVisible() && manager.getActiveMenu().get(0) == panel;
    }

    // Cover taps and drags where the old layout left a six-pixel gap between rows.
    static void boundaries() {
        int left = panel.getPosX(), top = panel.getPosY();
        int center = left + panel.getWidth() / 2;
        int boundary = top + panel.getMenuElement(5).getPosY();
        for (int x : new int[]{left + 1, center, left + panel.getWidth() - 1}) {
            gestureAt(x, top + 1, 0, 0);
            gestureAt(x, top + panel.getHeight() - 1, 0, 0);
            for (int dy = -3; dy <= 3; dy++) gestureAt(x, boundary + dy, 0, 0);
        }
        assert panel.getMenuPosY() == top;
        gestureAt(center, boundary - 3, -1, 15);
        assert panel.getMenuPosY() < top;
        gesture(1);
        assert panel.getMenuPosY() == top;
        // Start inside the panel and release above it, still within the screen.
        gestureAt(center, top + 60, -1, 15);
        assert panel.getMenuPosY() < top;
        gesture(1);
        assert panel.getMenuPosY() == top;
    }

    static void traverse() {
        int size = panel.getMenuElementsSize();
        assert panel.getScrollableY() && size == 943;
        assert text(0).contains("314 国") && text(1).startsWith("Gold Coast ");
        assert text(0).contains("上下滑动");
        assert text(2).contains("人口 1088") && text(2).contains("人力 234");
        assert text(3).contains("陆军 1 师") && text(3).contains("兵力 456");
        assert text(940).startsWith("贷款共和国 ") && text(940).contains("无领土");
        assert text(942).contains("兵力");
        assert inView(0) && inView(3) && !inView(size - 1);
        int end = 0;
        for (int i = 0; i < size; i++) {
            MenuElement row = panel.getMenuElement(i);
            assert row.getVisible() && !row.getClickable() : i;
            assert row.getTypeOfElement() == MenuElement.TypeOfElement.TEXT;
            assert row.getPosY() == end && row.getHeight() > 0;
            assert row.getPosX() == 0 && row.getWidth() == panel.getWidth();
            end = row.getPosY() + row.getHeight();
        }
        for (int i = 1; i < 314; i++) {
            int id = i < 88 ? i : i + 1;
            assert text(1 + 3 * i).startsWith(CFG.game.civs[id].getCivName() + " ") : i;
        }
        assert end > panel.getHeight();
        gesture(0);
        assert panel.getMenuPosY() == panel.getPosY();
        int seen = 0, up = 0, down = 0;
        while (true) {
            while (seen < size && inView(seen)) seen++;
            if (seen == size) break;
            int old = panel.getMenuPosY();
            gesture(-1);
            up++;
            assert panel.getMenuPosY() < old && up <= size : "stalled at row " + seen;
        }
        assert !inView(0) && inView(size - 3) && inView(size - 1);
        int distance = panel.getPosY() - panel.getMenuPosY();
        assert distance == end - panel.getHeight();
        gestureAt(panel.getPosX() + 1, panel.getPosY() + panel.getHeight() - 1, 0, 0);
        gesture(-1);
        assert panel.getPosY() - panel.getMenuPosY() == distance;
        while (panel.getMenuPosY() < panel.getPosY()) {
            int old = panel.getMenuPosY();
            gesture(1);
            down++;
            assert panel.getMenuPosY() > old && down <= size;
        }
        assert panel.getMenuPosY() == panel.getPosY() && inView(0) && inView(3);
        gesture(1);
        assert panel.getMenuPosY() == panel.getPosY();
        assert panel.getMenuElementsSize() == size && CFG.game.active == 88;
        Save_Civ_GameData data = CFG.game.getCurrentCiv().civGameData;
        assert data.mpInitialized && data.iManPower == 234;
        assert data.divisionState.divisions.size() == 1 && data.divisionState.divisions.get(0).men == 456;
        assert CFG.game.civs[314].civGameData.divisionState == null;
        System.out.println("seen=" + seen + " px=" + distance + " up=" + up + " down=" + down);
    }

    static void shortList() {
        CFG.game.size = 2;
        CFG.game.active = 1;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert panel.getMenuElementsSize() == 4 && !panel.getScrollableY();
        assert !text(0).contains("上下滑动");
        assert text(1).startsWith("国1 ");
        gestureAt(panel.getPosX() + panel.getWidth() / 2, panel.getPosY() + panel.getHeight() - 1, 0, 0);
        assert panel.getMenuPosY() == panel.getPosY() && CFG.game.active == 1;
    }

    // Keep the native release result on an unrelated read-only text item in the same view.
    static void otherMenu() {
        MenuElement label = new MenuElement();
        label.typeOfElement = MenuElement.TypeOfElement.TEXT;
        label.setClickable(false);
        label.setWidth(100);
        label.setHeight(100);
        SliderMenu other = new SliderMenu();
        other.initMenu(null, 0, 0, 100, 100, Arrays.asList(label), true, false);
        manager.resetMobileHover();
        manager.getActiveMenu().set(0, other);
        Touch.resetAllModes();
        manager.resetMobileHover();
        assert manager.actionDown(50, 50);
        assert manager.getActiveSliderMenuID() == 0;
        assert !manager.actionUp(50, 50);
    }

    public static void main(String[] args) throws Exception {
        setup();
        open(new Menu_InGame_FlagAction_Bot_Left());
        boundaries();
        traverse();
        CFG.GAME_WIDTH = 640;
        CFG.GAME_HEIGHT = 320;
        open(new Menu_InGame_FlagAction_Bot_Left());
        boundaries();
        traverse();

        open(new Observed());
        gesture(0);
        gesture(-1);
        gesture(1);
        CFG.game.active = 314;
        Decide358.refresh();
        assert text(1).startsWith("贷款共和国 ");
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert text(1).startsWith("贷款共和国 ") && text(1).contains("无领土");
        otherMenu();
        shortList();
        CFG.game.size = 1;
        CFG.game.active = 0;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert !panel.getScrollableY() && text(0).contains("没有可操作的国家");
        CFG.SPECTATOR_MODE = false;
        CFG.game.active = 88;
        CFG.game.size = 315;
        Menu_InGame_CivilizationView.iCivID = 2;
        open(new Menu_InGame_FlagAction_Bot_Left());
        assert text(0).contains("决议只对本国可用");
        otherMenu();
    }
}

class TextMetrics {
    static GlyphLayout layout() {
        return new GlyphLayout() {
            public void setText(BitmapFont font, CharSequence text) {}
        };
    }
}
