package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.utils.Timer;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

// Compile separately against the s29 export and libGDX. Keep native touch,
// menu hit tests, tile constructors, timer, wrapping and release handling.
class CFG {
    static MenuManager menuManager;
    static Game game;
    static AoCMap map;
    static EditorManager editorManager;
    static ViewsManager viewsManager;
    static BitmapFont fontMain;
    static int TEXT_HEIGHT = 20, PADDING = 5, GAME_WIDTH = 1280, GAME_HEIGHT = 720, CIV_INFO_MENU_WIDTH = 480;
    static float DENSITY = 1;
    static boolean LOGS, SPECTATOR_MODE;
    static boolean isDesktop() { return false; }
    static boolean isAndroid() { return true; }
    static void exceptionStack(Throwable t) { throw new AssertionError(t); }
    static void updateRender(boolean b) {}
    static void setRender_3(boolean b) {}
    static int frontTextWidth(String text) { return text.length() * 16; }
}

public final class HoldProbe implements InvocationHandler {
    private static final BlockingQueue<Runnable> posted = new LinkedBlockingQueue<Runnable>();
    private static final String[] sides = {"进攻方", "防守方"};
    private static boolean touching;
    private static AoCGame game;
    private static CombatPanel397q panel;

    public Object invoke(Object obj, Method method, Object[] args) {
        if ("postRunnable".equals(method.getName())) posted.add((Runnable) args[0]);
        if ("isTouched".equals(method.getName())) return touching && (Integer) args[0] == 0;
        return null;
    }

    // Bypass the full world, textures and menu boot sequence on the host JVM.
    private static <T> T allocate(Class<T> type) throws Exception {
        Class<?> c = Class.forName("sun.misc.Unsafe");
        Field f = c.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return type.cast(c.getMethod("allocateInstance", Class.class).invoke(f.get(null), type));
    }

    private static Field field(Class<?> c, String key) throws Exception {
        Field f = c.getDeclaredField(key);
        f.setAccessible(true);
        return f;
    }

    private static void set(Object o, String key, Object value) throws Exception {
        field(o.getClass(), key).set(o, value);
    }

    private static void setup() throws Exception {
        ClassLoader loader = HoldProbe.class.getClassLoader();
        Gdx.app = (Application) Proxy.newProxyInstance(loader, new Class<?>[]{Application.class}, new HoldProbe());
        Gdx.input = (Input) Proxy.newProxyInstance(loader, new Class<?>[]{Input.class}, new HoldProbe());
        CFG.game = allocate(Game.class);
        CFG.map = allocate(AoCMap.class);
        set(CFG.map, "mapScale", allocate(Map_Scale.class));
        set(CFG.map, "mapScroll", allocate(Map_Scroll.class));
        set(CFG.map, "mapTouchManager", allocate(Map_TouchManager.class));
        set(CFG.map, "mapCoordinates", allocate(Map_Coordinates.class));
        CFG.editorManager = allocate(EditorManager.class);
        set(CFG.editorManager, "inUseID", -1);
        game = allocate(AoCGame.class);
        set(game, "touch", new Touch());

        MenuManager m = CFG.menuManager = allocate(MenuManager.class);
        panel = CombatPanel397q.active = allocate(CombatPanel397q.class);
        CombatPanel397q.owner = m;
        CombatPanel397q.group = 1;
        set(m, "viewID", 1);
        set(m, "dialogMenu", allocate(SliderMenu.class));
        set(m, "keyboard", allocate(SliderMenu.class));
        set(m, "colorPicker", allocate(ColorPicker_AoC.class));
        set(m, "fromViewID", -1);
        set(m, "hoverActiveSliderMenuID", -1);
        set(m, "hoverActiveMenuElementID", -1);
        set(m, "orderOfMenu", Arrays.asList(Arrays.asList(0), Arrays.asList(0)));
        set(m, "menus", Arrays.asList(Arrays.asList(m.getDialogMenu()), Arrays.asList(panel)));
        List<MenuElement> rows = new ArrayList<MenuElement>();
        set(panel, "rows", rows);
        for (int i = 0; i < 2; i++) {
            BattleFigures399s29 data = allocate(BattleFigures399s29.class);
            set(data, "detail", sides[i] + "\n详情");
            BattleCard399s29 card = new BattleCard399s29(data, i == 1);
            rows.add(new CombatPanel397q.Tile(40 + i * 200, 40, 200, 120, card, null));
        }
        rows.add(new CombatPanel397q.Tile(440, 40, 100, 120, null, null));
        panel.initMenu(null, 0, 0, 600, 300, rows, true, false);
        panel.setVisible(true);
        CFG.LOGS = true;
        CFG.map.getMapTouchManager().update_ExtraAction();
    }

    private static Timer.Task current() throws Exception {
        return (Timer.Task) field(PartyHold.class, "current").get(null);
    }

    private static Timer.Task down(int i) throws Exception {
        touching = true;
        long before = System.nanoTime() / 1000000;
        game.touchDown(100 + 200 * i, 80, 0, 0);
        long after = System.nanoTime() / 1000000;
        assert CFG.menuManager.getActiveMenuElementID() == i;
        assert !panel.getMenuElement(i).getClickable();
        Timer.Task task = current();
        if (i == 2) {
            assert task == null;
        } else {
            assert task != null && task.isScheduled();
            long due = task.getExecuteTimeMillis();
            assert due >= before + 450 && due <= after + 450 : due - before;
            assert field(task.getClass(), "lines").get(task) == null;
        }
        return task;
    }

    private static void up(int x) throws Exception {
        touching = false;
        game.touchUp(x, 80, 0, 0);
        assert current() == null;
        assert CombatPanel397q.active == panel && panel.getVisible();
    }

    private static void hold(int i) throws Exception {
        Timer.Task task = down(i);
        int x = 100 + 200 * i;
        game.touchDragged(x + 1, 80, 0);
        Runnable callback = posted.poll(3, TimeUnit.SECONDS);
        assert callback != null;
        callback.run();
        assert current() == task;
        assert Arrays.asList(sides[i], "详情").equals(field(task.getClass(), "lines").get(task));
        assert field(PartyHold.class, "swallowRelease").getBoolean(null);
        up(x);
        assert !field(PartyHold.class, "swallowRelease").getBoolean(null);
    }

    // Simulate a timer callback that was already queued before cancellation.
    private static void cancelled(Timer.Task task) throws Exception {
        task.run();
        assert current() == null && !task.isScheduled();
        assert field(task.getClass(), "lines").get(task) == null;
        assert !field(PartyHold.class, "swallowRelease").getBoolean(null);
    }

    public static void main(String[] args) throws Exception {
        setup();
        hold(0);
        CFG.SPECTATOR_MODE = true;
        hold(1);
        down(2);
        up(500);
        Timer.Task task = down(0);
        up(100);
        cancelled(task);
        task = down(0);
        game.touchDragged(160, 80, 0);
        cancelled(task);
        up(160);
        task = down(0);
        touching = false;
        cancelled(task);
        up(100);
        task = down(0);
        set(CFG.menuManager, "activeMenuElementID", 1);
        cancelled(task);
        up(100);
        task = down(0);
        set(CFG.menuManager, "viewID", 0);
        cancelled(task);
        set(CFG.menuManager, "viewID", 1);
        up(100);
        task = down(0);
        field(Game_Calendar.class, "TURN_ID").setInt(null, Game_Calendar.currentTurn() + 1);
        cancelled(task);
        up(100);
        task = down(0);
        CombatPanel397q.active = null;
        cancelled(task);
        CombatPanel397q.active = panel;
        up(100);
        task = down(1);
        panel.setVisible(false);
        cancelled(task);
        System.out.println("Native card holds passed for player and spectator, including cancellation");
    }
}
