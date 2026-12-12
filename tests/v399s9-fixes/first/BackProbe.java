package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class BackProbe {
    private static final Unsafe UNSAFE;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static void put(Object bean, String name, Object value) throws Exception {
        Field f = bean instanceof Class<?> type ? type.getDeclaredField(name) : bean.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(bean, value);
    }

    public static void main(String[] args) throws Exception {
        Gdx.app = (Application) Proxy.newProxyInstance(Application.class.getClassLoader(),
                new Class<?>[] {Application.class}, (proxy, method, values) -> {
                    if (method.getName().equals("getType")) return Application.ApplicationType.Android;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    return null;
                });
        MenuManager manager = (MenuManager) UNSAFE.allocateInstance(MenuManager.class);
        SliderMenu keyboard = new SliderMenu();
        keyboard.setVisible(false);
        SliderMenu dialog = new SliderMenu();
        dialog.setVisible(false);
        put(manager, "keyboard", keyboard);
        put(manager, "dialogMenu", dialog);
        put(manager, "viewID", 1);
        put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard))));
        CFG.menuManager = manager;
        CFG.editorManager = new EditorManager();
        Field render = CFG.class.getDeclaredField("renderUpdate_3");
        render.setAccessible(true);
        render.set(null, Proxy.newProxyInstance(render.getType().getClassLoader(),
                new Class<?>[] {render.getType()}, (proxy, method, values) -> null));
        AoCGame game = new AoCGame(null);

        for (Class<?> type : List.of(PartyPanel399s9.class, SpiritPanel399s9.class, IntelPanel399s9.class)) {
            SliderMenu target = (SliderMenu) UNSAFE.allocateInstance(type);
            put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard, target))));
            target.setVisible(true);
            ModalGuard399s9.activate(manager, target, 30);
            if (!ModalGuard399s9.isAnyOpen(manager)) throw new AssertionError();
            boolean down = game.keyDown(4);
            boolean up = game.keyUp(4);
            System.out.printf("%s Android BACK down=%s up=%s modalStillOpen=%s visible=%s%n",
                type.getSimpleName(), down, up, ModalGuard399s9.isAnyOpen(manager),target.getVisible());
            ModalGuard399s9.closeAll();
        }
    }
}
