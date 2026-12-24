package age.of.civilizations2.jakowski.lukasz;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import sun.misc.Unsafe;

public final class HudCancelProbe {
    private static Field field(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static void set(MenuManager manager, String name, Object value) throws Exception {
        field(MenuManager.class, name).set(manager, value);
    }

    private static int mask(String name) throws Exception {
        return field(HudInput399s.class, name).getInt(null);
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    public static void main(String[] args) throws Exception {
        boolean baseline = args[0].equals("baseline");
        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        Field update = field(CFG.class, "renderUpdate_3");
        update.set(null, Proxy.newProxyInstance(update.getType().getClassLoader(), new Class<?>[]{update.getType()},
                (object, method, parameters) -> null));
        CFG.GAME_WIDTH = 1280;
        CFG.GAME_HEIGHT = 720;
        CFG.TEXT_HEIGHT = 28;
        CFG.PADDING = 5;
        CFG.game = (Game) unsafe.allocateInstance(Game.class);
        CFG.viewsManager = (ViewsManager) unsafe.allocateInstance(ViewsManager.class);
        CFG.gameAction = (Game_Action) unsafe.allocateInstance(Game_Action.class);
        CFG.gameAction.activeTurnAction = Game_Action.TurnStates.INPUT_ORDERS;
        MenuManager manager = (MenuManager) unsafe.allocateInstance(MenuManager.class);
        CFG.menuManager = manager;
        Menu_InGame_MapModes panel = (Menu_InGame_MapModes) unsafe.allocateInstance(Menu_InGame_MapModes.class);
        MenuElement row = (MenuElement) unsafe.allocateInstance(MenuElement.class);
        panel.initMenu(null, 1010, 440, 254, 225, List.of(row), false, true);
        set(manager, "viewID", 0);
        set(manager, "fromViewID", -1);
        set(manager, "menus", List.of(List.of(panel)));
        set(manager, "orderOfMenu", List.of(List.of(0)));
        SliderMenu none = new SliderMenu();
        none.initMenu(null, 0, 0, 1, 1, List.of(), false, false);
        none.setVisible(false);
        set(manager, "keyboard", none);
        set(manager, "dialogMenu", none);
        set(manager, "colorPicker", unsafe.allocateInstance(ColorPicker_AoC.class));

        panel.setVisible(true);
        HudInput399s.setModes(manager, true);
        require(HudInput399s.route(0, 50, 50, 0) && mask("outside") == 1, "capture actual outside gesture");
        Gesture379a.systemCancel();
        System.out.printf("Android cancellation captured=%d outside=%d%n", mask("captured"), mask("outside"));
        require(mask("captured") == (baseline ? 1 : 0) && mask("outside") == (baseline ? 1 : 0), "clear canceled pointer masks");
        require(HudInput399s.route(0, 1080, 500, 0), "capture fresh inside gesture");
        require(HudInput399s.route(2, 1080, 500, 0) && panel.getVisible() != baseline, "inside UP keeps the panel open");
        System.out.println("panel remains visible after next indoor tap=" + panel.getVisible());

        panel.setVisible(true);
        HudInput399s.setModes(manager, true);
        require(HudInput399s.route(0, 50, 50, 1), "secondary outside pointer");
        require(HudInput399s.route(0, 50, 50, 0), "primary outside pointer");
        require(HudInput399s.route(0, 1080, 500, 0), "replace primary with fresh indoor pointer");
        require(mask("outside") == (baseline ? 3 : 2), "new DOWN replaces just its own bit");
        Gesture379a.systemCancel();
        panel.setVisible(true);
        HudInput399s.setModes(manager, true);
        require(HudInput399s.route(0, 50, 50, 0) && HudInput399s.route(2, 50, 50, 0)
                && !panel.getVisible(), "ordinary outside tap still closes the panel");
    }
}
