package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class ExitProbe {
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
        for (int xUp : new int[] {450,650}) {
            MapPinch385.clear();
            System.out.println("modal x=[100,600) releaseX="+xUp);
            for (int pointer : new int[]{0,1}) {
                game.touchDown(415,380,pointer,0);
                System.out.println("DOWN pointer="+pointer+" contacts="+contacts.getInt(null));
            }
            game.touchDragged(xUp,381,1);
            game.touchUp(xUp,381,1,0);
            System.out.println("UP pointer=1 contacts="+contacts.getInt(null));
            game.touchUp(420,390,0,0);
            System.out.println("UP pointer=0 contacts="+contacts.getInt(null));
        }
        ModalGuard399s9.closeAll();
        System.out.println("after modal close contacts="+contacts.getInt(null));
        MapPinch385.down(200,180,0,0); MapPinch385.mapDown();
        System.out.println("next single finger DOWN contacts="+contacts.getInt(null));
    }
}
