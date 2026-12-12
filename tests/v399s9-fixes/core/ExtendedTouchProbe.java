package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class ExtendedTouchProbe {
    private static final class Overlay extends SliderMenu {
        public void onBackPressed() { setVisible(false); }
    }
    private static void ok(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
        System.out.println(what+" PASS");
    }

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
        SliderMenu keyboard = new Overlay();
        keyboard.setVisible(false);
        SliderMenu dialog = new Overlay();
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

        CFG.map=(AoCMap)UNSAFE.allocateInstance(AoCMap.class);
        put(CFG.map,"mapScale",UNSAFE.allocateInstance(Map_Scale.class));
        put(CFG.map,"mapTouchManager",UNSAFE.allocateInstance(Map_TouchManager.class));
        put(CFG.map,"mapScroll",UNSAFE.allocateInstance(Map_Scroll.class));
        put(manager,"activeSliderMenuID",-1);
        put(manager,"activeMenuElementID",-1);
        put(manager,"INGAME",1);
        SliderMenu target=(SliderMenu)UNSAFE.allocateInstance(IntelPanel399s9.class);
        put(manager, "menus", new ArrayList<>(List.of(List.of(dialog), List.of(keyboard, target))));
        target.setVisible(true);
        target.setPosX(100);
        target.setPosY(100);
        for (String name : List.of("iWidth","iHeight")) {
            Field size=SliderMenu.class.getDeclaredField(name);
            size.setAccessible(true);
            size.setInt(target,500);
        }
        ModalGuard399s9.activate(manager,target,30);
        if(!ModalGuard399s9.isAnyOpen(manager)) throw new AssertionError();
        Field contacts = MapPinch385.class.getDeclaredField("contacts");
        contacts.setAccessible(true);

        keyboard.setVisible(true);
        dialog.setVisible(true);
        game.keyDown(4); game.keyDown(4); game.keyUp(4);
        ok(!dialog.getVisible() && keyboard.getVisible() && target.getVisible(), "repeat BACK closes top dialog");
        game.keyDown(111); game.keyUp(111);
        ok(!keyboard.getVisible() && target.getVisible(), "Esc closes keyboard only");
        game.keyDown(4); dialog.setVisible(true); game.keyUp(4);
        ok(dialog.getVisible() && target.getVisible(), "changed top-level layer does not close");
        dialog.setVisible(false);
        MapPinch385.clear();
        for(int order=0;order<2;order++) {
          for(int p=0;p<2;p++) game.touchDown(415,380,p,0);
          game.touchDragged(650,381,0);
          game.touchUp(650,381,order,0);
          game.touchUp(650,381,1-order,0);
          ok(contacts.getInt(null)==0 && target.getVisible(), "release outside order="+order);
        }
        game.touchDown(650,380,0,0);
        game.touchDragged(720,381,0);
        game.touchUp(720,381,0,0);
        ok(contacts.getInt(null)==0 && target.getVisible(), "outside drag");
        game.touchDown(650,380,0,0);
        game.touchUp(650,380,0,0);
        ok(contacts.getInt(null)==0 && !target.getVisible(), "outside tap");
        target.setVisible(true);
        ModalGuard399s9.activate(manager,target,30);
        game.touchDown(415,380,0,0);
        game.touchDown(415,380,1,0);
        game.keyDown(4); game.keyUp(4);
        game.touchUp(650,381,0,0);
        game.touchUp(650,381,1,0);
        ok(contacts.getInt(null)==0 && !target.getVisible(), "back before two pointers up");
    }
}
