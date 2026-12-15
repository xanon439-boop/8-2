package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.*;
import java.lang.reflect.*;
import java.util.*;

// Headless environment only. CFG, Commands, MenuManager, Keyboard, Menu_Dialog,
// the flag and options menus and all buttons under test come from the converted DEX.
class UnionFlagsToGenerate_Manager {}
class SoundsManager {
    static int SOUND_CLICK, SOUND_CLICK2, SOUND_CLICK3;
    static boolean isPlayingConsoleMusic;
    void playSound(int i) {}
}
class LanguageManager { String get(String s) { return s; } }
class Game_Render { static void updateRenderer() {} }
class Game_Action {
    enum TurnStates { INPUT_ORDERS, LOADING_NEXT_TURN }
    TurnStates getActiveTurnState() { return TurnStates.INPUT_ORDERS; }
    void hideAllViews() {}
}
class Game {
    Player player = new Player();
    int province;
    int getActiveProvinceID() { return province; }
    Province getProvince(int id) { return new Province(id); }
    int getPlayersSize() { return 1; }
    Player getPlayer(int id) { assert id == 0; return player; }
    int getCivsSize() { return 5; }
    Civilization getCiv(int id) { return new Civilization(id); }
    Civilization getCurrentCiv() { return getCiv(player.id); }
    void resetChooseProvinceData() {}
    void checkProvinceActionMenu() {}
}
class Province {
    int id;
    Province(int n) { id = n; }
    int getCivID() { return id + 2; }
}
class Player {
    int id = 1, flag;
    int getCivID() { return id; }
    void setCivID(int n) { id = n; }
    void loadPlayersFlag() { flag = id; }
}
class AtTextureLoad extends Error {}
class Civilization {
    int id;
    long iBudget;
    Save_Civ_GameData civGameData;
    Civilization(int n) { id = n; }
    int getRankPosition() { return id; }
    int getNumOfProvinces() { return 1; }
    String getCivName() { return "Country " + id; }
    String getCivTag() { throw new AtTextureLoad(); }
}
class Game_NextTurnUpdate {
    int last, calls;
    void updateSpendingsOfCiv(int id, long budget) { last = id; calls++; }
}
class ViewsManager { int getActiveViewID() { return -1; } }
class AoCGame {
    static LinkHandler mLinkHandler = new LinkHandler() {
        public void keyboard(boolean value) { visible = value; }
    };
    static boolean visible, drawFPS;
    static int LEFT;
    static void resetTypeNumber() {}
}
class AoCMap {
    Map_Scale getMapScale() { return new Map_Scale(); }
    Map_BG getMapBG() { return new Map_BG(); }
}
class Map_Scale { static int SCALE_ANIMATION_TIME; void setNewCurrentScaleByButton2(float f) {} }
class Map_BG { void updateWorldMap_Shaders() {} }
class Image { int getWidth() { return 64; } int getHeight() { return 40; } }
class ImageManager { static Image getImage(int id) { return new Image(); } }
class RTS {
    static boolean PAUSE;
    static int updates;
    static boolean isEnabled() { return true; }
    static void updateTimePast_AfterAction(float time) { assert time == 0.4f; updates++; }
}
class Touch {
    static int x, y;
    static void setMousePosXY(int a, int b) { x = a; y = b; }
    static int getMousePosX() { return x; }
    static int getMousePosY() { return y; }
    static void resetAllModes() {}
}
class Menu_InGame_GraphManager { static int iActiveGraphID; static void setActiveGraphID(int i) {} }
class Menu_InGame_FlagAction_Bot_Left extends SliderMenu {}
class Menu_InGame_FlagAction_Bot_Right_Right extends SliderMenu {}
class Menu_InGame_FlagAction_Bot_Right_Left extends SliderMenu {}
class Menu_InGame_FlagAction_Stats extends SliderMenu {}

class FrontRoster { static int country() { return 0; } }
class TextMetrics {
    static final GlyphLayout metrics = new GlyphLayout() {
        public void setText(BitmapFont font, CharSequence text) {
            height = 16;
            width = text.length() * 8;
        }
    };
    static GlyphLayout layout() { return metrics; }
}
class Toast {
    void setInView(String s, com.badlogic.gdx.graphics.Color c) { assert "GameWillBeSavedInNextTurn".equals(s); }
    void setTimeInView(int t) {}
}
class Menu_InGame_CurrentWars extends SliderMenu {}
class Zetvl { static Zetvl_Configuration Configuration; static void error(String m, Throwable t) { throw new AssertionError(t); } }
class Menu_InGame_CurrentWars_Info extends SliderMenu {}
class AtMainMenu extends Error {}
class StartupMenu399s10 { static void onEnter() { throw new AtMainMenu(); } }
interface LinkHandler { void keyboard(boolean value); }

public class MenuProbe {
    static MenuManager manager;
    static SliderMenu hud, actions, options, stats, dialog, keyboard;
    static List<SliderMenu> menus = new ArrayList<SliderMenu>();
    static List<Integer> order = new ArrayList<Integer>();
    static <T> T blank(Class<T> type) throws Exception {
        Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Object u = f.get(null);
        return type.cast(u.getClass().getMethod("allocateInstance", Class.class).invoke(u, type));
    }
    static void set(String name, Object value) throws Exception {
        Field f = MenuManager.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(manager, value);
    }
    static void add(String name, SliderMenu menu) throws Exception {
        if (name != null) set("INGAME_" + name, menus.size());
        order.add(menus.size());
        menus.add(menu);
    }
    static SliderMenu empty() {
        SliderMenu menu = new SliderMenu();
        menu.setVisible(false);
        return menu;
    }
    static void setup(boolean spectator) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(MenuProbe.class.getClassLoader(), new Class[]{Application.class},
            new InvocationHandler() {
                public Object invoke(Object proxy, Method method, Object[] args) {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getName().equals("log")) return null;
                    throw new AssertionError(method);
                }
            });
        CFG.SPECTATOR_MODE = spectator;
        Field render = CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, new CFG.RenderUpdate() { public void update(boolean b) {} });
        CFG.GAME_WIDTH = 1280;
        CFG.GAME_HEIGHT = 720;
        CFG.PADDING = 4;
        CFG.TEXT_HEIGHT = 16;
        CFG.BUTTON_HEIGHT = 48;
        CFG.BUTTON_WIDTH = 100;
        CFG.CIV_INFO_MENU_WIDTH = 400;
        CFG.GUI_SCALE = 1;
        CFG.PLAYER_TURNID = 0;
        CFG.game = new Game();
        CFG.gameAction = new Game_Action();
        CFG.game_NextTurnUpdate = new Game_NextTurnUpdate();
        CFG.map = new AoCMap();
        CFG.toast = new Toast();
        CFG.langManager = new LanguageManager();
        CFG.soundsManager = new SoundsManager();
        CFG.viewsManager = new ViewsManager();
        CFG.menuManager = manager = blank(MenuManager.class);
        Touch399s6b.densityOverride = 1;
        // Keep in-game distinct from the default zero IDs of editor views.
        set("viewID", 1);
        set("INGAME", 1);
        set("GAMES", 2);
        set("menus", Arrays.asList(null, menus));
        set("orderOfMenu", Arrays.asList(null, order));
        set("keyboard", keyboard = new Keyboard());
        set("dialogMenu", dialog = new Menu_Dialog());
        for (String name : new String[]{"activeMenuElementID", "activeSliderMenuID",
                "hoverActiveMenuElementID", "hoverActiveSliderMenuID"}) set(name, -1);
        // The HUD flag is the original anonymous button at index 7. Leave the
        // other HUD slots blank. The native submenus build their own buttons.
        Menu_InGame bar = blank(Menu_InGame.class);
        List<MenuElement> buttons = new ArrayList<MenuElement>();
        for (int i = 0; i < 7; i++) buttons.add(new MenuElement());
        buttons.add(new Menu_InGame$4(bar, 8, 8, true));
        bar.initMenu(null, 0, 0, 1280, 56, buttons, true, false);
        add(null, hud = bar);
        add("FLAG_ACTION", actions = new Menu_InGame_FlagAction());
        add("OPTIONS", options = new Menu_InGame_Options());
        add("OUTLINER", stats = empty());
        for (String name : new String[]{"CURRENT_WARS", "CURRENT_WARS_INFO", "CIV_INFO",
             "FLAG_ACTION_BOT", "FLAG_ACTION_BOT_LEFT", "FLAG_ACTION_BOT_RIGHT_LEFT",
             "FLAG_ACTION_BOT_RIGHT_RIGHT", "FLAG_ACTION_STATS", "FLAG_ACTION_GRAPH_MODES", "FLAG_ACTION_CONSOLE",
             "FLAG_ACTION_FocusTree", "PROVINCE_RECRUIT_ARMY", "PROVINCE_RECRUIT_ARMY_INSTANTLY",
             "PROVINCE_DISBAND_ARMY", "ACTION_INFO_CHOOSE_PROVINCE"}) add(name, empty());
    }
    static void click(SliderMenu menu, int index) {
        MenuElement button = menu.getMenuElement(index);
        int x = menu.getMenuPosX() + button.getPosX() + button.getWidth() / 2;
        int y = menu.getMenuPosY() + button.getPosY() + button.getHeight() / 2;
        assert x >= 0 && y >= 0 && x < CFG.GAME_WIDTH && y < CFG.GAME_HEIGHT;
        assert button.getWidth() > 0 && button.getHeight() > 0;
        assert menu.getVisible() && button.getVisible() && button.getClickable();
        Touch.setMousePosXY(x, y);
        assert manager.actionDown(x, y);
        assert manager.getActiveMenuElementID() == index : manager.getActiveMenuElementID();
        if (menu != keyboard && menu != dialog) assert menus.get(manager.getActiveSliderMenuID()) == menu;
        assert manager.actionUp(x, y);
    }
    static boolean legacy;

    static void open() {
        int updates = RTS.updates;
        int spending = CFG.game_NextTurnUpdate.calls;
        assert !actions.getVisible();
        click(hud, 7);
        assert actions.getVisible() : "native flag menu did not open";
        assert RTS.updates == updates + 1;
        if (CFG.SPECTATOR_MODE && !legacy) {
            assert CFG.game_NextTurnUpdate.calls == spending : "spectator spending update";
        } else {
            assert CFG.game_NextTurnUpdate.calls == spending + 1;
            assert CFG.game_NextTurnUpdate.last == CFG.game.player.id;
        }
    }

    static void switchCountry(int province, int owner) {
        CFG.game.province = province;
        try {
            new Map_TouchManager$11(null).extraAction(0, 0);
            throw new AssertionError("missing country switch");
        } catch (AtTextureLoad reached) {
            // CFG.setActiveCivInfo has assigned the owner and now needs a flag texture.
            assert CFG.getActiveCivInfo() == owner;
            assert CFG.game.player.flag == owner && CFG.game.player.id == owner;
        }
    }

    static void command() {
        open();
        assert actions.getMenuElement(1) instanceof Button_Chatbox;
        click(actions, 1);
        assert keyboard.getVisible() && AoCGame.visible;
        assert CFG.keyboardMessage.isEmpty() && !AoCGame.drawFPS;
        click(keyboard, 13);
        click(keyboard, 9);
        click(keyboard, 11);
        assert CFG.keyboardMessage.equals("fps");
        click(keyboard, 32);
        assert AoCGame.drawFPS && CFG.keyboardMessage.isEmpty();
    }

    static void options() {
        open();
        click(actions, 2);
        assert !actions.getVisible() && options.getVisible();
        assert options.getMenuElement(6).getClickable() != CFG.SPECTATOR_MODE;
    }

    static void save(Dialog expected) {
        assert dialog.getVisible() && CFG.dialogType == expected;
        assert !SaveManager.saveRequest;
        click(dialog, 1);
        assert SaveManager.saveRequest && !options.getVisible();
        SaveManager.saveRequest = false;
        dialog.setVisible(false); // Skip the GL close animation.
    }

    static void menus() {
        open();
        click(hud, 7);
        assert !actions.getVisible();
        open();
        click(actions, 3);
        save(Dialog.SAVE_THE_GAME);
        open();
        click(actions, 4);
        assert !actions.getVisible() && stats.getVisible();
        assert menus.get(manager.getActiveOrder(0)) == stats;
        stats.setVisible(false);
        options();
        click(options, 2);
        save(Dialog.SAVE_THE_GAME_OPTIONS);
        options();
        assert "ExitToMainMenu".equals(options.getMenuElement(7).getText());
        click(options, 7);
        assert dialog.getVisible() && CFG.dialogType == Dialog.PAUSE_GAME;
        try {
            click(dialog, 1);
            throw new AssertionError("missing main menu transition");
        } catch (AtMainMenu reached) {
            // Stop at StartupMenu399s10.onEnter before loading the main menu assets.
            assert !dialog.getMenuElement(1).getClickable();
        }
    }

    public static void main(String[] args) throws Exception {
        if (!MenuProbe.class.desiredAssertionStatus()) throw new IllegalStateException("use -ea");
        legacy = Boolean.parseBoolean(args[0]);
        setup(Boolean.parseBoolean(args[1]));
        if (CFG.SPECTATOR_MODE) {
            switchCountry(0, 2);
            switchCountry(1, 3);
        }
        int player = CFG.game.player.id;
        if ("command".equals(args[2])) command();
        else menus();
        assert CFG.game.player.id == player;
        System.out.println("PASS " + args[2] + " spectator=" + CFG.SPECTATOR_MODE + " country=" + player);
    }
}
