"""Run the real Java dispatcher against isolated UI doubles and check the exported hooks."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s19_hud as hud

JAVA = ROOT / "src/v399s19-gameplay/TopMetrics399s19.java"
SMALI = None

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;

class CFG {
    static MenuManager menuManager = new MenuManager();
    static Game game = new Game();
    static int GAME_HEIGHT = 720;
}
class AoCGame { static int RIGHT = 21; }
class Game {}
class FrontRoster { static int me = 8; static int country() { return me; } }
class DivisionTouch { static boolean input = true; static boolean inputReady() { return input; } }
class ModalGuard399s9 { static boolean modal; static boolean isAnyOpen(MenuManager m) { return modal; } }
class Touch {
    static int x = 47, y = 88;
    static int getMousePosX() { return x; }
    static int getMousePosY() { return y; }
}
class MenuManager {
    SliderMenu bar = new SliderMenu();
    SliderMenu getInGame() { return bar; }
    void rebuildInGame_EconomyLaw() { Probe.hit(5); }
}
class SliderMenu {
    boolean visible = true;
    boolean getVisible() { return visible; }
    int getMenuPosX() { return 7; }
    int getMenuPosY() { return 8; }
}
class MenuElement {
    boolean visible = true;
    boolean getVisible() { return visible; }
    int getPosX() { return 40; }
    int getPosY() { return 80; }
    int getWidth() { return 50; }
    int getHeight() { return 20; }
}
class Menu_InGame$9 extends MenuElement {}
class Menu_InGame$10 extends MenuElement {}
class StabilityTop extends MenuElement {}
class AdaptiveUi$WarTop extends MenuElement {}
class ManpowerSupport$ManpowerTop extends MenuElement {}
class IndustryUi$Top extends MenuElement {}
class FuelHud$Top extends MenuElement {}
class Dept314 { static void open(int tab) { Probe.hit(tab); } }
class DomesticDesk {
    static void openChild(Game g, int me, int id, Runnable action) {
        assert id == 5 && g == CFG.game && me == 8;
        action.run();
    }
}
class BoardData400 {
    static void openConscription(Game g, int me) {
        assert g == CFG.game && me == 8;
        Probe.hit(6);
    }
}
class TradeDesk400 {
    static int tab = 4, subpage = 3, figurePage = 2;
    static boolean open, pendingReturn;
}
class Top397w {
    static int part, outcome;
    static int segment(IndustryUi$Top t, int x) { assert x == Touch.x; return part; }
    static void industry(int i, boolean priority) { assert !priority; Probe.hit(i); }
    static void trade(boolean back) {
        assert !back && TradeDesk400.tab == 1 && TradeDesk400.subpage == 0 && TradeDesk400.figurePage == 0;
        Probe.hit(20);
        if (outcome == 1) throw new IllegalStateException();
        TradeDesk400.open = outcome >= 2;
        TradeDesk400.pendingReturn = outcome == 2;
    }
}
class Probe {
    static int destination;
    static SliderMenu bar = CFG.menuManager.bar;
    static void hit(int id) { assert destination == -1; destination = id; }
    static void expect(MenuElement cell, int down, int target) {
        destination = -1;
        TopMetrics399s19.tap(bar, cell, down);
        assert destination == target : destination;
    }
    public static void main(String[] args) {
        MenuElement power = new Menu_InGame$9();
        expect(power, -1, 18);
        expect(new Menu_InGame$10(), -1, 12);
        expect(new StabilityTop(), -1, 10);
        expect(new AdaptiveUi$WarTop(), -1, 5);
        expect(new ManpowerSupport$ManpowerTop(), -1, 6);
        expect(new MenuElement(), -1, -1);
        for (int i = -1; i <= 3; ++i) {
            Top397w.part = i;
            for (int down = -1; down <= 3; ++down)
                expect(new IndustryUi$Top(), down, i == down && i >= 0 && i <= 2 ? i : -1);
        }
        DivisionTouch.input = false;
        expect(power, -1, -1);
        DivisionTouch.input = true;
        ModalGuard399s9.modal = true;
        expect(power, -1, -1);
        ModalGuard399s9.modal = false;
        FrontRoster.me = 0;
        expect(power, -1, -1);
        FrontRoster.me = 8;
        bar.visible = false;
        expect(power, -1, -1);
        bar.visible = true;
        power.visible = false;
        expect(power, -1, -1);
        power.visible = true;
        CFG.menuManager.bar = new SliderMenu();
        expect(power, -1, -1);
        CFG.menuManager.bar = bar;
        for (int x : new int[]{46,47,96,97}) for (int y : new int[]{87,88,107,108}) {
            Touch.x = x; Touch.y = y;
            expect(power, -1, x >= 47 && x < 97 && y >= 88 && y < 108 ? 18 : -1);
        }
        Touch.x = 96; Touch.y = 107;
        FuelHud$Top oil = new FuelHud$Top();
        for (int i = 0; i < 3; ++i) {
            Top397w.outcome = i;
            try { expect(oil, -1, 20); assert i != 1; }
            catch (IllegalStateException expected) { assert i == 1; }
            assert TradeDesk400.tab == 4 && TradeDesk400.subpage == 3 && TradeDesk400.figurePage == 2;
            TradeDesk400.open = TradeDesk400.pendingReturn = false;
        }
        Top397w.outcome = 3;
        expect(oil, -1, 20);
        assert TradeDesk400.tab == 1 && TradeDesk400.subpage == 0 && TradeDesk400.figurePage == 0;
        expect(oil, -1, -1);
        assert TopMetrics399s19.badgeSpace(0, 50) == 0;
        assert TopMetrics399s19.badgeSpace(76, 50) == 126;
        assert TopMetrics399s19.badgeSpace(76, 100) == 165;
        AoCGame.RIGHT = -5;
        assert TopMetrics399s19.badgeSpace(76, 20) == 76;
    }
}
"""


class TopMetrics(unittest.TestCase):
    def test_java8(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"

        def tool(name):
            return shutil.which(name, path=str(jdk)) or name

        with tempfile.TemporaryDirectory() as temp:
            probe = Path(temp) / "Probe.java"
            probe.write_text(PROBE, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", temp, JAVA, probe], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", temp, hud.PKG.replace("/", ".") + ".Probe"],
                           check=True)

    def test_smali(self):
        if SMALI is None:
            self.skipTest("provide --smali to check compiled hooks")
        root = SMALI / hud.PKG

        def read(name):
            return (root / (name + ".smali")).read_text(encoding="utf-8")

        with tempfile.TemporaryDirectory() as temp:
            work = Path(temp)
            for name in ("Top397w", "HudPlacement", "Top353"):
                shutil.copyfile(root / (name + ".smali"), work / (name + ".smali"))

            def snapshot():
                return {p.name: p.read_bytes() for p in work.iterdir()}

            before = snapshot()
            hud.patch_all(work)
            hud.patch_all(work)
            self.assertEqual(before, snapshot())
            for name, old in (("Top397w", "->tap("), ("HudPlacement", "->badgeSpace("),
                              ("Top353", "->tensionW:")):
                path = work / (name + ".smali")
                raw = path.read_bytes()
                path.write_bytes(raw.replace(old.encode(), b"->drift(", 1))
                drift = snapshot()
                with self.assertRaises(ValueError):
                    hud.patch_all(work)
                self.assertEqual(drift, snapshot())
                path.write_bytes(raw)

        top = read("Top397w")
        click = re.search(r"(?ms)^\.method static click\(.*?^\.end method", top).group()
        self.assertIn(".registers 8", click)
        self.assertIn("if-ne v0, p1,", click)
        self.assertIn("->shown:Z", click)
        self.assertIn("->moved:Z", click)
        self.assertIn("0x1ad27480", click)
        self.assertIn("->frame(", click)
        self.assertNotIn("openMetricShortcutMenu", click)
        self.assertEqual(click.count(hud.HOOK + "tap("), 1)
        self.assertEqual(top.count(hud.HOOK + "ready()Z"), 1)
        self.assertIn("invoke-static {v0, v11}, " + hud.HOOK + "badgeSpace(II)I", read("HudPlacement"))
        menu = read("Menu_InGame")
        self.assertLess(menu.index("Top397w;->click("), menu.index("Desk348;->hudClick("))
        self.assertIn("PoliticalPower;->topHoverElement(", read("Menu_InGame$9"))
        for name in ("press", "drag", "end"):
            self.assertIn("Top397w;->" + name + "(", read("AoCGame"))
        dispatch = read("TopMetrics399s19")
        self.assertIn("DivisionTouch;->inputReady()Z", dispatch)
        self.assertIn("ModalGuard399s9;->isAnyOpen(", dispatch)
        metric = re.search(r"(?ms)^\.method private static metric\(.*?^\.end method", top).group()
        for name in ("Menu_InGame$9", "Menu_InGame$10", "AdaptiveUi$WarTop", "StabilityTop",
                     "ManpowerSupport$ManpowerTop", "IndustryUi$Top", "FuelHud$Top"):
            self.assertIn(hud.P + name + ";", metric)
            self.assertIn(hud.P + name + ";", dispatch)
        self.assertIn("->rebuildInGame_EconomyLaw()V", read("TopMetrics399s19$1"))
        self.assertIn("OIL:I = 0x1", read("Res340"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    args, remaining = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0], *remaining])
