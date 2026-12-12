package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import sun.misc.Unsafe;

public final class ModalTouchProbe {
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
        Field f = bean instanceof Class<?> ? ((Class<?>)bean).getDeclaredField(name) : bean.getClass().getDeclaredField(name);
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
        put(CFG.map,"mapCoordinates",UNSAFE.allocateInstance(Map_Coordinates.class));
        put(CFG.map,"mapTouchManager",new Map_TouchManager());
        put(CFG.map,"mapScroll",UNSAFE.allocateInstance(Map_Scroll.class));
        put(manager,"activeSliderMenuID",-1);
        put(manager,"activeMenuElementID",-1);
        put(manager,"INGAME",1);
        put(manager,"fromViewID",-1);
        put(manager,"colorPicker", UNSAFE.allocateInstance(ColorPicker_AoC.class));
        CFG.GAME_WIDTH=1280; CFG.GAME_HEIGHT=720; CFG.TEXT_HEIGHT=16; CFG.PADDING=6; Touch399s6b.densityOverride=1;
        CFG.fontMain = new com.badlogic.gdx.graphics.g2d.BitmapFont(new com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData(), new com.badlogic.gdx.graphics.g2d.TextureRegion(), false);
        Gdx.files=(com.badlogic.gdx.Files)Proxy.newProxyInstance(com.badlogic.gdx.Files.class.getClassLoader(),new Class<?>[]{com.badlogic.gdx.Files.class}, (p,m,a) -> new com.badlogic.gdx.files.FileHandle("nosound"));
        CFG.soundsManager=(SoundsManager)UNSAFE.allocateInstance(SoundsManager.class);
        put(CFG.soundsManager,"lSounds",new ArrayList<>());
        CFG.game=(Game)UNSAFE.allocateInstance(Game.class);
        Civilization nation=(Civilization)UNSAFE.allocateInstance(Civilization.class);
        nation.civGameData=(Save_Civ_GameData)UNSAFE.allocateInstance(Save_Civ_GameData.class);
        CivBonus_GameData spirit=new CivBonus_GameData();
        spirit.BONUS_TYPE=CivBonus_Type.BONUS;
        put(nation.civGameData,"lBonuses",new ArrayList<>(java.util.Collections.nCopies(20,spirit)));
        put(CFG.game,"iCivsSize",2);
        put(CFG.game,"lCivs",new ArrayList<>(List.of(UNSAFE.allocateInstance(Civilization.class),nation)));
        put(CFG.class,"activeCivInfo",1);
        SliderMenu root=new SliderMenu(), stats=new SliderMenu();
        root.setVisible(true); stats.setVisible(true);
        CountrySpirits.View src=new CountrySpirits.View();
        put(src,"country",nation);
        src.root=root;src.parent=stats;src.anchored=true;
        Button_Transparent icon=new Button_Transparent(0,0,45,45,true);
        src.initMenu(null,80,300,300,60,new ArrayList<>(List.of(icon)),false,true);
        src.setVisible(true); icon.setIsInView(true); icon.setClickable(true);icon.setVisible(true);
        var menus=new ArrayList<>(List.of(root,stats,src));
        put(manager,"menus",new ArrayList<>(List.of(List.of(dialog),menus)));
        put(manager,"orderOfMenu",new ArrayList<>(List.of(List.of(0),new ArrayList<>(List.of(2,1,0)))));
        put(manager,"INGAME_CIV_INFO2",1);
        put(manager,"INGAME_CIV_INFO",0);
        Field contacts=MapPinch385.class.getDeclaredField("contacts");contacts.setAccessible(true);
        int x=100,y=320;
        for (int transition : new int[]{0, -1}) {
            for (int count : new int[]{1, 2, 3}) {
                put(manager, "fromViewID", transition);
                game.touchDown(x, y, 0, 0);
                if (count > 1) game.touchDown(290, 350, 1, 0);
                if (count == 3) game.touchUp(290, 350, 1, 0);
                game.touchUp(x, y, 0, 0);
                if (count == 2) game.touchUp(290, 350, 1, 0);
                if (count == 1) ok(ModalGuard399s9.isAnyOpen(manager), "图标单击开板");
                if (ModalGuard399s9.isAnyOpen(manager)) {
                    game.keyDown(4);
                    game.keyUp(4);
                }
                ok(contacts.getInt(null) == 0, "切页状态 " + transition + " 松手顺序 " + count);
                game.touchDown(500, 480, 0, 0);
                ok(contacts.getInt(null) == 1, "下一次地图单指");
                game.touchCancelled(500, 480, 0, 0);
            }
        }
        SpiritPanel399s9.open(1, 0);
        SpiritPanel399s9 panel = (SpiritPanel399s9) menus.get(3);
        int lx = panel.getPosX() + 45;
        int ly = panel.getPosY() + 80;
        game.touchDown(lx, ly, 0, 0);
        game.touchDragged(lx + 2, ly + 2, 0);
        game.touchUp(lx + 2, ly + 2, 0, 0);
        ok(selected(panel) == 1, "轻微抖动可以点选");
        game.touchDown(lx, ly + 150, 0, 0);
        for (int j = 1; j <= 5; j++) {
            game.touchDragged(lx, ly + 150 - j * 28, 0);
            manager.update();
        }
        game.touchUp(lx, ly + 10, 0, 0);
        ok(selected(panel) == 1 && offset(panel) == 140, "T1 单向滑动不选中");
        game.touchDown(lx, ly + 10, 0, 0);
        game.touchUp(lx, ly + 10, 0, 0);
        ok(selected(panel) == 4, "滑动后按可见行点选");
        int rx = panel.getPosX() + 600;
        for (int dy : new int[]{19, 300}) {
            int sy = panel.getPosY() + dy;
            game.touchDown(rx, sy, 0, 0);
            game.touchDragged(rx, sy + 33, 0);
            manager.update();
            game.touchUp(rx, sy + 33, 0, 0);
            ok(offset(panel) == 140 && !panel.getScrollModeY(), "T2 右栏滑动不影响左栏 " + dy);
        }
        // 模拟绘制后已测得的长详情裁剪区，保留正式的手势处理与滚动步长。
        put(panel, "detailClipX", rx - 40);
        put(panel, "detailClipY", panel.getPosY() + 130);
        put(panel, "detailClipW", 200);
        put(panel, "detailClipH", 250);
        put(panel, "detailLineStep", 20);
        put(panel, "maxDetailScroll", 12);
        int detailY = panel.getPosY() + 260;
        game.touchDown(rx, detailY, 0, 0);
        game.touchDragged(lx, detailY - 60, 0);
        game.touchUp(lx, detailY - 60, 0, 0);
        ok(offset(panel) == 140 && number(panel, "detailScrollLine") == 3,
                "T2 详情拖动跨至列表只滚动正文");
        int rowY = panel.getPosY() + 190;
        game.touchDown(lx, rowY, 0, 0);
        game.touchDragged(rx, rowY - 90, 0);
        manager.update();
        ok(offset(panel) == 230, "T2 从列表跨到详情保留起手归属");
        game.touchDragged(lx, rowY, 0);
        manager.update();
        game.touchUp(lx, rowY, 0, 0);
        ok(offset(panel) == 140 && selected(panel) == 4, "T1 往返 90px 不选行");
        MenuElement close = panel.getMenuElement(20);
        int cx = panel.getMenuPosX() + close.getPosX() + close.getWidth() / 2;
        int cy = panel.getMenuPosY() + close.getPosY() + close.getHeight() / 2;
        game.touchDown(cx, cy, 0, 0);
        game.touchDragged(cx, cy - 134, 0);
        manager.update();
        ok(offset(panel) == 140, "T2 固定按钮拖动不驱动列表");
        game.touchDragged(cx, cy, 0);
        game.touchUp(cx, cy, 0, 0);
        ok(panel.getVisible(), "T1 往返 134px 不关闭");
        game.touchDown(cx, cy, 0, 0);
        game.touchUp(cx, cy, 0, 0);
        ok(!panel.getVisible(), "单击关闭仍然有效");

        SpiritPanel399s9.open(1, 0);
        int start = panel.getPosY() + 300;
        game.touchDown(lx, start, 0, 0);
        for (int j = 1; j <= 4; j++) {
            game.touchDragged(lx, start - j * 36, 0);
            manager.update();
        }
        game.touchUp(lx, start - 144, 0, 0);
        ok(offset(panel) == 144 && panel.getScrollModeY(), "T3 正常滑动保持惯性");
        game.keyDown(4);
        game.keyUp(4);
        for (int j = 0; j < 3; j++) manager.update();
        game.touchDown(x, y, 0, 0);
        game.touchUp(x, y, 0, 0);
        ok(ModalGuard399s9.isAnyOpen(manager) && offset(panel) == 0 && !panel.getScrollModeY(),
                "T3 重开不继承旧惯性");
        for (int j = 0; j < 10; j++) manager.update();
        ok(offset(panel) == 0, "T3 连续 10 帧无自滚");
        ModalGuard399s9.closeAll();

        for (int which : new int[]{0, 9, 10, 19}) {
            SpiritPanel399s9.open(1, which);
            MenuElement row = panel.getMenuElement(which);
            ok(selected(panel) == which && row.getIsInView() && row.getClickable()
                    && row.getHeight() == 46, "T4 初始选中行完整可见 " + which);
            if (which <= 9) ok(offset(panel) == 0, "首屏已可见则不额外滚动");
            ModalGuard399s9.closeAll();
        }
        put(nation.civGameData, "lBonuses", new ArrayList<>());
        SpiritPanel399s9.open(1, 19);
        ok(selected(panel) == -1 && offset(panel) == 0 && !panel.getScrollableY(), "空名单可重开");
        ModalGuard399s9.closeAll();
        testParty(manager, game);
        ok(contacts.getInt(null) == 0, "所有手势释放后无地图触点");
    }

    private static void testParty(MenuManager manager, AoCGame game) throws Exception {
        CFG.SPECTATOR_MODE = true;
        put(CFG.map, "sMAP_TAGS", new ArrayList<>());
        String[] names = new String[20];
        int[] shares = new int[names.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = "test" + i;
            shares[i] = 50;
        }
        PartyPolitics.State state = new PartyPolitics.State(names, shares);
        state.incumbent = names[19];
        state.electionsPaused = true;
        var constructor = PartyPanel399s9.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        PartyPanel399s9 panel = constructor.newInstance();
        Method bind = PartyPanel399s9.class.getDeclaredMethod("bind", Game.class, int.class, PartyPolitics.State.class);
        bind.setAccessible(true);
        bind.invoke(panel, CFG.game, 1, state);
        int panelId = manager.pbufAddPanel(manager.getViewID(), panel);
        manager.setOrderOfMenu(panelId);
        ModalGuard399s9.activate(manager, panel, 34);
        ok(selected(panel) == 19 && panel.getMenuElement(19).getHeight() == 48, "T4 政党列表初始执政党可见");
        int left = panel.getPosX() + 30;
        int right = panel.getPosX() + panel.getWidth() - 50;
        int y = panel.getPosY() + 80;
        int original = offset(panel);
        game.touchDown(left, y, 0, 0);
        game.touchDragged(left, y + 100, 0);
        manager.update();
        game.touchUp(left, y + 100, 0, 0);
        ok(offset(panel) == original, "T2 政党左栏详情不影响右栏");
        game.touchDown(right, y, 0, 0);
        for (int i = 1; i <= 3; i++) {
            game.touchDragged(right, y + i * 30, 0);
            manager.update();
        }
        game.touchUp(right, y + 90, 0, 0);
        ok(offset(panel) == original - 90 && panel.getScrollModeY(), "T2 政党右栏可滑动");
        ModalGuard399s9.closeAll();
        state.incumbent = names[0];
        bind.invoke(panel, CFG.game, 1, state);
        manager.update();
        ok(!panel.getScrollModeY() && offset(panel) == 0, "T3 政党重绑后不继承尚未结束的惯性");
        panel.actionClose();
    }

    private static int selected(SliderMenu panel) throws Exception {
        return number(panel, "selected");
    }

    private static int number(SliderMenu panel, String key) throws Exception {
        Field f = panel.getClass().getDeclaredField(key);
        f.setAccessible(true);
        return f.getInt(panel);
    }

    private static int offset(SliderMenu panel) {
        return panel.getPosY() - panel.getMenuPosY();
    }
}
