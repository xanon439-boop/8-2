"""Exercise the real panel against a read-only game double and optional exported smali."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s20_spectator as hooks

SMALI = API = WHOLE_JAR = GDX = None
JAVA = ROOT / "src/v399s20-gameplay/Spectator399s20.java"

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import java.util.*;

class CFG {
    static boolean SPECTATOR_MODE;
    static Game game = new Game();
    static MenuManager menuManager = new MenuManager();
    static int PLAYER_TURNID, ACTIVE_PROVINCE_INFO = 1;
    static int GAME_WIDTH = 720, GAME_HEIGHT = 360, PADDING = 4, TEXT_HEIGHT = 16;
    static int getActiveCivInfo() { return 4; }
    static int frontTextWidth(String text) { return text.codePointCount(0, text.length()) * TEXT_HEIGHT; }
    static void setRender_3(boolean render) {}
}
class Game {
    Civilization[] civs = new Civilization[312];
    int active;
    Game() {
        for (int i = 1; i < civs.length; i++) if (i != 2) civs[i] = new Civilization(i);
    }
    int getCivsSize() { return civs.length; }
    Civilization getCiv(int i) { assert i > 0; return civs[i]; }
    int getPlayersSize() { return 1; }
    Player getPlayer(int i) { assert i == 0; return new Player(); }
    int getActiveProvinceID() { return active; }
    int getProvincesSize() { return 2; }
    Province getProvince(int i) { assert i == 0 || i == 1; return new Province(i); }
}
class Player { int getCivID() { return 1; } }
class Province {
    int id;
    Province(int i) { id = i; }
    int getCivID() { return id == 0 ? 3 : 5; }
}
class Civilization_Diplomacy_GameData { Object messageBox = new Object(); }
class Civilization {
    int id;
    Civilization_Diplomacy_GameData diplomacy = new Civilization_Diplomacy_GameData();
    Civilization_Diplomacy_GameData getCivilization_Diplomacy_GameData() { return diplomacy; }
    Object civGameData;
    Civilization(int i) { id = i; if (id != 8) civGameData = this; }
    String getCivName() { assert civGameData != null; return "国家" + id; }
    int getNumOfProvinces() { return id == 3 ? 0 : 2; }
}
class MenuManager {
    boolean inGame = true;
    int top, moves, hoverResets;
    void uiResetHover() { hoverResets++; }
    List<SliderMenu> menus = new ArrayList<SliderMenu>();
    List<?> getActiveMenu() { return menus; }
    boolean getInGameView() { return inGame; }
    int getViewID() { return 7; }
    void pbufAddPanel(int view, SliderMenu panel) { assert view == 7; menus.add(panel); }
    int getActiveOrder(int at) { assert at == 0; return top; }
    void setOrderOfMenu(int index) { assert index == 0 && menus.size() == 1; top = index; moves++; }
}
class SliderMenu {
    int x, y, w, h;
    List<MenuElement> buttons;
    boolean visible;
    int getPosX() { return x; }
    int getPosY() { return y; }
    int getWidth() { return w; }
    int getHeight() { return h; }
    boolean getVisible() { return visible; }
    void setVisible(boolean value) { visible = value; }
    void initMenu(Object header, int a, int b, int c, int d, List<MenuElement> list, boolean show, boolean close) {
        x = a; y = b; w = c; h = d; buttons = list; visible = show;
    }
    void actionElement(int index) {}
    void actionClose() {}
    public void onBackPressed() {}
    void draw(SpriteBatch batch, int ox, int oy, boolean active) {}
}
enum MenuElement$TypeOfElement { BUTTON }
class MenuElement {
    MenuElement$TypeOfElement typeOfElement;
    int x, y, w, h;
    boolean visible, enabled, inView;
    void setPosX(int v) { x = v; }
    void setPosY(int v) { y = v; }
    void setWidth(int v) { w = v; }
    void setHeight(int v) { h = v; }
    int getPosX() { return x; }
    int getPosY() { return y; }
    int getWidth() { return w; }
    int getHeight() { return h; }
    boolean getIsHovered() { return false; }
    boolean getVisible() { return visible; }
    void setVisible(boolean v) { visible = v; }
    void setClickable(boolean v) { enabled = v; }
    void setIsInView(boolean v) { inView = v; }
    void draw(SpriteBatch batch, int x, int y, boolean active, boolean scroll) {}
}
class ModalGuard399s9 {
    static SliderMenu panel;
    static boolean isAnyOpen(MenuManager m) { return panel != null && panel.getVisible(); }
    static SliderMenu backTarget(MenuManager m) { return panel; }
    static void activate(MenuManager m, SliderMenu p, int h) { assert p.getVisible(); panel = p; }
    static void deactivate(SliderMenu p) { assert !p.getVisible(); panel = null; }
}
class Touch399s6b { static int dp(int v) { return v; } }
class UiLayout {
    static String fit(String s, int w, float scale) {
        return s.substring(0, Math.min(s.length(), (int)(w / (CFG.TEXT_HEIGHT * scale))));
    }
}
class AdaptiveUi$Theme {
    static void rect(SpriteBatch b, int x, int y, int w, int h, Color c) {
        assert x >= 0 && y >= 0 && w > 0 && h > 0;
        assert x + w <= CFG.GAME_WIDTH && y + h <= CFG.GAME_HEIGHT;
        b.setPackedColor(0.6f);
    }
}
class GameUiPolish399s9 {
    static String normalizeGlyphs(String s) { return s; }
    static void drawBoundedText(SpriteBatch b, String s, int x, int y, int w, int h, Color c, boolean centered) {
        assert s != null && w > 0 && h > 0;
        assert x >= 0 && y >= 0 && x + w <= CFG.GAME_WIDTH && y + h <= CFG.GAME_HEIGHT;
        if (centered) Probe.labels.add(s);
        else {
            assert !s.isEmpty() && CFG.frontTextWidth(s) <= w;
            assert !Character.isLowSurrogate(s.charAt(0)) && !Character.isHighSurrogate(s.charAt(s.length()-1));
            Probe.body.append(s);
        }
    }
}
class Game_Calendar { static int currentTurn() { return 79; } }
class ObserverCountry399s20 {
    static void rows(int c, int t, List<String> rows) { assert t >= 0 && t <= 2; Probe.hit(c, t, rows); }
}
class ObserverEconomy399s20 {
    static void rows(int c, int t, List<String> rows) { assert t == 3 || t == 4; Probe.hit(c, t, rows); }
}
class ObserverForces399s20 {
    static void rows(int c, int t, List<String> rows) { assert t == 5 || t == 6; Probe.hit(c, t, rows); }
}
class Probe {
    static int calls, civ, tab;
    static final StringBuilder body = new StringBuilder();
    static final List<String> labels = new ArrayList<String>();
    static String detail;
    static void hit(int c, int t, List<String> rows) {
        assert c > 0 && c < 312 && c != 2 && CFG.SPECTATOR_MODE;
        calls++; civ = c; tab = t;
        rows.add("【标题】\n" + detail);
    }
    static void paint(SliderMenu p) {
        labels.clear();
        SpriteBatch b = new SpriteBatch();
        p.draw(b, 0, 0, true);
        assert b.getPackedColor() == 0.25f;
        for (MenuElement e : p.buttons) if (e.getVisible()) {
            assert e.typeOfElement.ordinal() == MenuElement$TypeOfElement.BUTTON.ordinal();
            assert e.inView && e.x >= 0 && e.y >= 0 && e.w > 0 && e.h > 0;
            assert e.x + e.w <= p.w && e.y + e.h <= p.h;
            for (MenuElement f : p.buttons) if (f != e && f.getVisible())
                assert e.x + e.w <= f.x || f.x + f.w <= e.x || e.y + e.h <= f.y || f.y + f.h <= e.y;
        }
    }
    public static void main(String[] args) {
        StringBuilder data = new StringBuilder();
        for (int i = 0; i < 170; i++) data.append("单位").append(i).append(" 𠀀资源与交易 ");
        detail = data.toString().trim();
        Spectator399s20.openFlag();
        Spectator399s20.openProvince();
        Spectator399s20.openIntel();
        Spectator399s20.openFocus(4);
        Spectator399s20.openCurrentFocus();
        assert !Spectator399s20.openForCiv(3) && CFG.menuManager.menus.isEmpty() && calls == 0;

        assert CFG.menuManager.hoverResets == 0;
        CFG.SPECTATOR_MODE = true;
        assert !Spectator399s20.openForCiv(0) && !Spectator399s20.openForCiv(312);
        Spectator399s20.openFlag();
        SliderMenu p = ModalGuard399s9.panel;
        assert p != null && calls == 1 && civ == 1 && tab == 0;
        assert Spectator399s20.hasMessageBox();
        CFG.game.getCiv(1).diplomacy.messageBox = null;
        assert !Spectator399s20.hasMessageBox();
        MenuManager manager = CFG.menuManager;
        assert Spectator399s20.hasSnapshot(manager) && !Spectator399s20.hasSnapshot(new MenuManager());
        manager.top = 2;
        int previous = manager.moves;
        Spectator399s20.beforeDraw(manager, 6);
        assert manager.moves == previous;
        Spectator399s20.beforeDraw(manager, 7);
        Spectator399s20.beforeDraw(manager, 7);
        assert manager.moves == previous + 1 && manager.top == 0;
        do {
            paint(p);
            if (!p.buttons.get(14).enabled) break;
            p.actionElement(14);
        } while (body.length() < detail.length() + 100);
        assert calls == 1 && body.toString().equals("【标题】" + detail);
        assert CFG.menuManager.hoverResets == 1;
        p.actionElement(1);
        assert calls == 2;
        p.actionElement(16);
        assert civ == 3;
        p.actionElement(0);
        paint(p);
        assert labels.contains("3  国家3  无领土");
        p.actionElement(16);
        paint(p);
        assert labels.contains("311  国家311");
        p.actionElement(10);
        p.actionElement(18);
        assert civ == 3 && tab == 0;
        p.actionElement(10);
        assert civ == 1;
        for (int i = 0; i <= 6; i++) {
            p.actionElement(3 + i);
            assert civ == 1 && tab == i;
        }
        Spectator399s20.openProvince();
        assert civ == 3 && tab == 0;
        CFG.game.active = -1;
        Spectator399s20.openProvince();
        assert civ == 5;
        Spectator399s20.openIntel();
        assert civ == 4;
        Spectator399s20.openCurrentFocus();
        assert civ == 1 && tab == 2;
        Spectator399s20.openFocus(3);
        assert civ == 3 && tab == 2;
        assert Spectator399s20.openForCiv(311) && civ == 311 && tab == 0;
        assert CFG.game.getPlayer(0).getCivID() == 1;
        int n = calls;
        for (int[] dims : new int[][]{{360, 640, 16}, {640, 320, 20}, {2340, 1080, 32}, {800, 480, 28}}) {
            CFG.GAME_WIDTH = dims[0]; CFG.GAME_HEIGHT = dims[1]; CFG.TEXT_HEIGHT = dims[2];
            paint(p);
            p.actionElement(15); paint(p);
            p.actionElement(11); paint(p);
        }
        assert calls == n;
        p.onBackPressed();
        assert !p.getVisible() && ModalGuard399s9.panel == null;
        CFG.PLAYER_TURNID = -1;
        assert !Spectator399s20.hasSnapshot(manager) && !Spectator399s20.hasMessageBox();
        Spectator399s20.openFlag();
        assert p.getVisible() && calls == n;
        p.actionElement(17);
        assert civ == 1;
        p.actionElement(2);
        assert !p.getVisible() && ModalGuard399s9.panel == null;
        Spectator399s20.openIntel();
        CFG.SPECTATOR_MODE = false;
        n = calls;
        p.actionElement(1);
        assert !p.getVisible() && n == calls;
        CFG.SPECTATOR_MODE = true;
        CFG.game = new Game();
        assert !p.getVisible();
        CFG.menuManager.inGame = false;
        assert !Spectator399s20.openForCiv(3);
    }
}
"""



# Only the rendering, game data and unrelated HUD collaborators are doubled here.
# MenuManager, ModalGuard, SliderMenu, MenuElement and the panel come from the DEX.
HOST = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.lang.reflect.Field;
import java.util.*;

class CFG {
    static boolean LOGS = true, SPECTATOR_MODE = true;
    static Game_Action gameAction = new Game_Action();
    static int GAME_WIDTH = 720, GAME_HEIGHT = 360, PADDING = 4, TEXT_HEIGHT = 16;
    static int PLAYER_TURNID, ACTIVE_PROVINCE_INFO;
    static float GUI_SCALE = 1f;
    static SoundsManager soundsManager = new SoundsManager();
    static Game game = new Game();
    static MenuManager menuManager;
    static int frontTextWidth(String s) { return s.codePointCount(0, s.length()) * TEXT_HEIGHT; }
    static void setRender_3(boolean value) {}
    static boolean isAndroid() { return true; }
    static void exceptionStack(Throwable t) { throw new AssertionError("Host caught an error", t); }
}
class Game {
    int getPlayersSize() { return 1; }
    Player getPlayer(int id) { assert id == 0; return new Player(); }
    int getCivsSize() { return 320; }
    Civilization getCiv(int id) { return new Civilization(); }
    int getActiveProvinceID() { return 0; }
    int getProvincesSize() { return 2; }
    Province getProvince(int index) { return new Province(); }
}
class Province { int getCivID() { return 3; } }
class Game_Action {
    Game_Action$TurnStates getActiveTurnState() { return Game_Action$TurnStates.INPUT_ORDERS; }
}
class Player { int getCivID() { return 1; } }
class Civilization {
    Save_Civ_GameData civGameData;
    int getNumOfProvinces() { return 0; }
    String getCivName() { return "国家"; }
}
class Game_Calendar { static int currentTurn() { return 12; } }
class SoundsManager { static int SOUND_CLICK; void playSound(int n) {} }
class Touch399s6b {
    static boolean passing() { return false; }
    static int dp(int d) { return d; }
    static int slop(int n) { return n; }
    static void cancelPointer(int pointer) {}
}
class StartupFlow399s10 {
    static boolean interceptMenuDown(int x, int y) { return false; }
    static boolean interceptMenuUp(int x, int y) { return false; }
}
class MapPinch385 { static void clear() {} }
class UiControls397p { static void clear() {} }
class Touch { static void setMousePosXY(int x, int y) {} static void resetAllModes() {} }
class FieldTouch { static int slop() { return 10; } }
class HoverLifecycle { static void prepare(MenuElement el) {} }
class AdaptiveUi { static void syncDock() {} }
class CountryPanelTabs399s9 { static void syncLowerPanel(MenuManager m) {} }
class ObserverCountry399s20 {
    static void rows(int c, int t, List<String> rows) {
        HostTouch.civ = c;
        HostTouch.tab = t;
        for (int i = 0; i < 200; i++) rows.add("记录" + i);
    }
}
class ObserverForces399s20 extends ObserverCountry399s20 {}
class ObserverEconomy399s20 extends ObserverCountry399s20 {}

public class HostTouch {
    static MenuManager m;
    static final List<SliderMenu> menus = new ArrayList<SliderMenu>();
    static SliderMenu panel;
    static int civ, tab;
    static void set(String key, Object value) throws Exception {
        Field f = MenuManager.class.getDeclaredField(key);
        f.setAccessible(true);
        f.set(m, value);
    }
    static int hover(String key) throws Exception {
        Field f = MenuManager.class.getDeclaredField(key);
        f.setAccessible(true);
        return f.getInt(m);
    }
    static void flag(Object allocator, Class<?> owner, int id) throws Exception {
        SliderMenu menu = (SliderMenu) allocator.getClass().getMethod("allocateInstance", Class.class)
                .invoke(allocator, owner);
        List<MenuElement> buttons = new ArrayList<MenuElement>();
        for (int i = 0; i < 8; i++) {
            MenuElement e = new MenuElement();
            e.typeOfElement = MenuElement$TypeOfElement.BUTTON;
            e.setWidth(50);
            e.setHeight(40);
            e.setPosX(i * 60);
            e.setPosY(10);
            buttons.add(e);
        }
        menu.initMenu(null, 0, 0, 720, 70, buttons, true, false);
        menus.set(0, menu);
        m.setOrderOfMenu(0);
        int x = id * 60 + 25;
        assert m.actionDown(x, 28);
        assert hover("hoverActiveMenuElementID") == id && buttons.get(id).getIsHovered();
        assert m.actionUp(x, 28);
        assert ModalGuard399s9.isAnyOpen(m);
        assert hover("hoverActiveMenuElementID") == -1 && hover("hoverActiveSliderMenuID") == -1;
        assert !buttons.get(id).getIsHovered();
    }
    static int page() throws Exception {
        Field f = panel.getClass().getDeclaredField("page");
        f.setAccessible(true);
        return f.getInt(panel);
    }
    static void click(int id) {
        MenuElement e = panel.getMenuElement(id);
        int x = panel.getMenuPosX() + e.getPosX() + e.getWidth() / 2;
        int y = panel.getMenuPosY() + e.getPosY() + e.getHeight() / 2;
        for (int phase : new int[]{0, 2}) {
            assert ModalGuard399s9.routeTouch(phase, x, y, 0) == 0;
            assert ModalGuard399s9.dispatchMenuTouch(phase, x, y);
        }
        assert e.getTypeOfElement() == MenuElement$TypeOfElement.BUTTON;
    }
    public static void main(String[] args) throws Exception {
        // Allocate the original manager without its Android window constructor.
        Field field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object allocator = field.get(null);
        m = (MenuManager) allocator.getClass().getMethod("allocateInstance", Class.class)
                .invoke(allocator, MenuManager.class);
        CFG.menuManager = m;
        SliderMenu hidden = new SliderMenu();
        hidden.setVisible(false);
        set("keyboard", hidden);
        set("dialogMenu", hidden);
        menus.add(hidden);
        set("menus", Collections.singletonList(menus));
        set("orderOfMenu", Arrays.asList(new ArrayList<Integer>(Arrays.asList(0))));
        for (String key : new String[]{"activeMenuElementID", "activeSliderMenuID",
                "hoverActiveMenuElementID", "hoverActiveSliderMenuID"}) set(key, -1);
        flag(allocator, Menu_InGame.class, 7);
        menus.set(0, hidden);
        panel = (SliderMenu) m.getActiveMenu().get(1);
        assert civ == 1 && tab == 0 && m.getActiveOrder(0) == 1;
        click(0);
        click(18);
        assert civ == 2;
        click(9);
        assert tab == 6;
        click(14);
        assert page() == 1;
        // Both engines call this during hideExtraViews. Menus restored on the
        // next turn can move ahead of the panel before the next frame.
        m.setVisible_InGame_CivInfo(false);
        assert panel.getVisible() && ModalGuard399s9.isAnyOpen(m) && page() == 1;
        m.setOrderOfMenu(0);
        Spectator399s20.beforeDraw(m, m.getViewID());
        assert m.getActiveOrder(0) == 1;
        click(15);
        assert page() == 11;
        click(16);
        assert civ == 3 && tab == 6 && page() == 0;
        click(2);
        assert !panel.getVisible() && !ModalGuard399s9.isAnyOpen(m);
        flag(allocator, Menu_InGame_ProvinceInfo.class, 2);
        assert civ == 3 && tab == 0;
        assert ModalGuard399s9.handleBack(m) && !panel.getVisible();
        Spectator399s20.openFlag();
        assert ModalGuard399s9.routeTouch(0, 0, 0, 0) == 1;
        assert ModalGuard399s9.routeTouch(2, 0, 0, 0) == 1;
        assert !panel.getVisible();
        Spectator399s20.openFlag();
        ModalGuard399s9.closeAll();
        assert !panel.getVisible() && !Spectator399s20.hasSnapshot(m);
    }
}
"""


class Spectator(unittest.TestCase):
    def test_panel(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?|setCivID\(|setActiveCiv|setActiveProvince|FrontRoster|DivisionTouch")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            (path / "Probe.java").write_text(PROBE, encoding="utf-8")
            (path / "Color.java").write_text("package com.badlogic.gdx.graphics; "
                                           "public class Color { public Color(int c) {} }", encoding="utf-8")
            (path / "SpriteBatch.java").write_text(
                "package com.badlogic.gdx.graphics.g2d; public class SpriteBatch {"
                "float packed = 0.25f; public float getPackedColor() { return packed; } "
                "public void setPackedColor(float p) { packed = p; } }", encoding="utf-8")
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-d", temp, JAVA, *path.glob("*.java")], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-ea", "-cp", temp,
                            hooks.PKG.replace("/", ".") + ".Probe"], check=True)

    def test_host_touch(self):
        if not (API and WHOLE_JAR and GDX):
            self.skipTest("supply --api, --whole-jar and --gdx for the actual menu touch dispatcher")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as temp:
            probe = Path(temp) / "HostTouch.java"
            probe.write_text(HOST, encoding="utf-8")
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", os.pathsep.join(map(str, (API, WHOLE_JAR))),
                            "-d", temp, probe], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-ea", "-Xverify:all", "-cp",
                            os.pathsep.join(map(str, (temp, WHOLE_JAR, GDX))),
                            hooks.PKG.replace("/", ".") + ".HostTouch"], check=True)

    def test_hooks(self):
        if SMALI is None:
            self.skipTest("supply --smali to validate the v399s19 input or v399s20 export")
        root = SMALI / hooks.PKG if (SMALI / hooks.PKG).is_dir() else SMALI
        before = {k: (root / (k + ".smali")).read_text(encoding="utf-8") for k in hooks.ORIGINAL}
        patched = hooks.transform(before)
        self.assertEqual(patched, hooks.transform(patched))
        for owner, signature, _, _, code in hooks.edits():
            method = patched[owner].split(".method " + signature + "\n")[1].split(".end method")[0]
            self.assertEqual(method.count(code), 1)
        messages = patched["Menu_InGame_Messages"].split(".method protected constructor <init>()V")[1]
        points = ["ArrayList;-><init>()V", "->hasMessageBox()Z", "if-eqz v0, :s20_layout",
                  "->removeMessage(I)V", "\n    :cond_85\n", "if-nez v1, :s20_layout",
                  "Button_Message;-><init>", "Alert352;->add", "\n    :s20_layout\n", "->topBox:",
                  "->initMenu(", "->setVisible(Z)V"]
        offsets = [messages.index(p) for p in points]
        self.assertEqual(offsets, sorted(offsets))
        manager = patched["MenuManager"]
        self.assertEqual(manager.count("ModalGuard399s9;->closeAll()V"), 3)
        hide = manager.split(".method protected final setVisible_InGame_CivInfo(Z)V")[1].split(".end method")[0]
        self.assertLess(hide.index("->hasSnapshot("), hide.index("->closeAll()V"))
        self.assertIn("invoke-static {p0, p2}, " + hooks.HOOK + "beforeDraw(", manager)
        flag = patched["Menu_InGame"].split("clickFlagAction()V")[1]
        self.assertLess(flag.index("->openFlag()V"), flag.index("->updateSpendingsOfCiv("))
        with tempfile.TemporaryDirectory() as temp:
            work = Path(temp)
            for name, text in before.items():
                (work / (name + ".smali")).write_bytes(text.replace("\n", "\r\n").encode("utf-8"))
            hooks.patch_all(work)
            hooks.patch_all(work)
            for name, text in patched.items():
                self.assertEqual((work / (name + ".smali")).read_bytes(), text.replace("\n", "\r\n").encode("utf-8"))
            for name, text in patched.items():
                broken = dict(patched)
                broken[name] = text.replace(hooks.MODE, "bad", 1)
                with self.assertRaises(ValueError):
                    hooks.transform(broken)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--api", type=Path)
    parser.add_argument("--whole-jar", type=Path)
    parser.add_argument("--gdx", type=Path)
    args, remaining = parser.parse_known_args()
    API, WHOLE_JAR, GDX = args.api, args.whole_jar, args.gdx
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0], *remaining])
