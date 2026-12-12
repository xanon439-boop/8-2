package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class CancelProbe {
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

        for (Class<?> type : List.of(PartyPanel399s9.class, SpiritPanel399s9.class)) {
            SliderMenu target = (SliderMenu) UNSAFE.allocateInstance(type);
            put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard, target))));
            target.setVisible(true);
            ModalGuard399s9.activate(manager, target, 30);
            if (!ModalGuard399s9.isAnyOpen(manager)) throw new AssertionError();

            for (String name : List.of("iWidth","iHeight")) {
                Field size = SliderMenu.class.getDeclaredField(name);
                size.setAccessible(true);
                size.setInt(target,500);
            }
            put(target,"dragPointer",-1);
            put(target,"detailClipX",80);
            put(target,"detailClipY",80);
            put(target,"detailClipW",200);
            put(target,"detailClipH",200);
            put(target,"detailLineStep",20);
            put(target,"maxDetailScroll",20);
            Field drag = type.getDeclaredField("dragPointer");
            drag.setAccessible(true);
            int taken = ModalGuard399s9.routeTouch(0,130,140,0);
            if(taken!=1 || drag.getInt(target)!=0) throw new AssertionError();
            Gesture379a.systemCancel();
            int afterCancel = drag.getInt(target);
            int nextDown = ModalGuard399s9.routeTouch(0,420,440,0);
            int nextUp = ModalGuard399s9.routeTouch(2,420,440,0);
            int retryDown = ModalGuard399s9.routeTouch(0,420,440,0);
            System.out.printf("%s dragOwnerAfterCancel=%d nextDown=%d nextUp=%d retryDown=%d (1=swallowed, 0=deliver to menu)%n",type.getSimpleName(),afterCancel,nextDown,nextUp,retryDown);
            ModalGuard399s9.closeAll();
        }
    }
}
