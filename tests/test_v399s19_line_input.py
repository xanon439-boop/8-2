"""Headless gesture/command tests. Add --smali with build_v399s19's --keep-smali tree."""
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
import v399s19_line_input as hooks

SMALI = None
JAVA = ROOT / "src/v399s19-gameplay/LineInput399s19.java"

# Only native API calls are stubbed. Selection, command lookup, state validation,
# click dispatch, menu generation and post-commit decisions are production Java.
PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

interface OrderMenu$Pick { void choose(int i); }
class Game {}
class DivisionUi$Panel {}
class Game_Calendar { static int TURN_ID = 9; }
class CFG { static Game game = new Game(); static void setRender_3(boolean x) {} }
class BattlePlans$Plan {
    long armySlot = 1, id = 7, marshalGroup389;
    boolean marine, fallback, enabled, holdUntilWar;
    List<Integer> front = new ArrayList<Integer>(Arrays.asList(10));
    List<Integer> goals = new ArrayList<Integer>();
    List<Long> units = new ArrayList<Long>();
}
class DivisionModel$State {
    Map<Long,String> armySlots = Collections.singletonMap(1L, "army");
    List<BattlePlans$Plan> battlePlans = new ArrayList<BattlePlans$Plan>();
}
class DivisionRuntime {
    static DivisionModel$State live;
    static DivisionModel$State state(int c) { return live; }
}
class ArmyAllocation { static void cancel() {} }
class FieldTouch {
    static Set<Long> units = Collections.emptySet();
    static void frontRoster(BattlePlans$Plan p, Set<Long> editing) {
        assert p == ArmyDesk.line && p != null && editing instanceof LinkedHashSet;
        assert new ArrayList<Long>(editing).equals(p.units);
        editing.clear();
        editing.add(42L);
        ArmyDesk.log = "roster";
    }
}
class FrontRoster { static int country() { return 4; } }
class LineDesk397u {
    static boolean undo;
    static boolean undoShown() { return undo; }
    static void restore() { ArmyDesk.log = "restore"; }
}
class LandPlanTouch273 {
    static int armyStatus(DivisionModel$State s, long slot) { return 1; }
    static String armyLabel() { return "全军进攻"; }
    static void armyCommand() { ArmyDesk.log = "army"; }
    static boolean openFront(BattlePlans$Plan p, Set<Long> picks) {
        assert p != null && p == ArmyDesk.line && picks == FieldTouch.units;
        ArmyDesk.log = "popup";
        return true;
    }
}
class SlotStrip {
    static void leave() { ArmyDesk.log = "leave"; }
    static void newFront() { ArmyDesk.line = null; ArmyDesk.explicitSelection = true; ArmyDesk.start(1); }
    static void stance(BattlePlans$Plan p) { assert p == ArmyDesk.line; ArmyDesk.log = "stance"; }
}
class ArmyDesk {
    static Game game;
    static DivisionUi$Panel panel;
    static DivisionModel$State s, undoState;
    static BattlePlans$Plan line, undoDest;
    static Set<Long> picks = Collections.emptySet();
    static int c = 4, mode, turn, draftTurn, undoTurn, held, downX, width = 900;
    static long slot;
    static boolean createdByTransfer, idle, roster, pan, redrawing, explicitSelection;
    static String log;
    static List<String> items;
    static OrderMenu$Pick callback;
    static int change, commits, executions;
    static Object general(long id) { return null; }
    static void start(int m) { mode = m; draftTurn = turn; log = "start" + m; }
    static void select(long id, BattlePlans$Plan p) { assert slot == id; line = p; log = "select"; }
    static void chooseLine(boolean transfer) { assert !transfer; log = "switch"; }
    static void generals() { log = "general"; }
    static void more() { log = "more"; }
    static void remove() { log = "confirmRemove"; }
    static void confirmUndo() { log = "confirmUndo"; }
    static void clearMode() { mode = 0; }
    static void note(String s) {}
    static int w() { return width; }
    static int buttons() { return LineInput399s19.count() + 1; }
    static String action(int i) {
        int insert = buttons() - 2;
        if (i == insert) return "解散集团军";
        return LineInput399s19.label(i > insert ? i - 1 : i);
    }
    static void execute(boolean start, BattlePlans$Plan p) {
        assert p != null && line == p && s.battlePlans.contains(p);
        assert !start || !p.goals.isEmpty() && !p.units.isEmpty() && !p.front.isEmpty();
        log = start ? "execute" : "pause";
        p.enabled = start;
        executions++;
    }
    static void menu(String name, List<String> list, OrderMenu$Pick pick) {
        items = list; callback = pick;
    }
    static void commit() {
        commits++;
        if (change == 1 || !explicitSelection && mode == 1) return;
        if (mode == 1) {
            line = new BattlePlans$Plan();
            undoDest = line; undoState = s; undoTurn = turn; createdByTransfer = true;
            s.battlePlans.add(line);
        } else line.goals.add(21);
        mode = 0;
        switch (change) {
            case 2: game = CFG.game = new Game(); break;
            case 3: turn++; Game_Calendar.TURN_ID++; break;
            case 4: s = DivisionRuntime.live = new DivisionModel$State(); break;
            case 5: panel = new DivisionUi$Panel(); break;
            case 6: s.battlePlans.add(new BattlePlans$Plan()); break;
            case 7: slot++; break;
            case 8: line.front.clear(); break;
            case 9: line.marshalGroup389 = 8; break;
            case 10: line.fallback = true; break;
            case 11: line.marine = true; break;
            case 12: line = new BattlePlans$Plan(); break;
            case 13: line.enabled = true; break;
        }
    }
}
class Layout {
    static int selectedX, detailBottom, bh = 34, room;
    static int[] bx = new int[16], by = new int[16], bw = new int[16];
    static int pad() { return 4; }
    static long gap(int top, int bottom, boolean avoid) { return 8L << 32 | room; }
    // ORIGINAL_LAYOUT
    // ORIGINAL_INSIDE
    static void verify(List<String> strip) {
        int n = strip.size() + 1;
        for (int i = 0; i < n; i++) {
            String label = i == 0 ? "详情" : i == n - 1 ? "返回" : strip.get(i - 1);
            bw[i] = Math.max(bh, label.length() * 18 + 4 * pad());
        }
        int attempts = 0;
        for (int w : new int[] {304, 380, 540, 840, 1264}) {
            room = w;
            for (int anchor : new int[] {-1, 8, w / 2, w + 50}) {
                selectedX = anchor;
                int rows = 1;
                while (rows <= 3 && !layout(480, n, rows)) rows++;
                assert rows <= 3 : strip;
                attempts |= 1 << rows;
                for (int i = 0; i < n; i++) {
                    assert bx[i] >= 8 && bx[i] + bw[i] <= room + 8;
                    assert by[i] >= detailBottom && by[i] + bh <= 480;
                    for (int j = 0; j < n; j++) {
                        boolean hit = inside(bx[i] + bw[i] / 2, by[i] + bh / 2, bx[j], by[j], bw[j], bh);
                        assert hit == (i == j);
                        assert !inside(bx[j] + bw[j], by[j], bx[j], by[j], bw[j], bh);
                    }
                }
            }
        }
        if (n == 9) assert attempts == 14 : attempts;
    }
}
class Probe extends ArmyDesk {
    static void reset() {
        panel = new DivisionUi$Panel(); game = CFG.game = new Game();
        s = DivisionRuntime.live = new DivisionModel$State(); slot = 1;
        line = undoDest = null; undoState = null;
        turn = draftTurn = Game_Calendar.TURN_ID = 9;
        LineDesk397u.undo = createdByTransfer = explicitSelection = false;
        log = ""; mode = held = change = commits = executions = 0;
    }
    static BattlePlans$Plan add() {
        BattlePlans$Plan p = new BattlePlans$Plan();
        p.id += s.battlePlans.size();
        s.battlePlans.add(p);
        return p;
    }
    static List<String> labels() {
        List<String> out = new ArrayList<String>();
        int lit = 0;
        int total = LineInput399s19.count();
        assert total > 0 && total < 16;
        for (int i = 0; i < total; i++) {
            String label = LineInput399s19.label(i);
            assert !label.isEmpty() && !out.contains(label);
            out.add(label);
            if (LineInput399s19.primary(i)) lit++;
            // Displayed position i + 1, after the leading Details button.
            int k = i < total - 1 ? i : i + 1;
            assert action(k).equals(label);
        }
        assert lit == 1 && out.get(total - 1).equals("返回地图") : out;
        assert action(total - 1).equals("解散集团军");
        Layout.verify(out);
        return out;
    }
    static void tap(String title, String expected) {
        int index = labels().indexOf(title);
        assert index >= 0 : title + labels();
        log = "";
        LineInput399s19.tap(index);
        assert log.equals(expected) : title + log;
    }
    static void option(String title, String expected) {
        int index = items.indexOf(title);
        assert index >= 0 : items;
        log = "";
        callback.choose(index);
        assert log.equals(expected) : title + log;
    }
    static void chain() {
        reset();
        tap("画前线", "start1");
        LineInput399s19.commitStroke();
        assert mode == 2 && commits == 1 && !line.enabled && executions == 0;
        assert LineInput399s19.cancelLabel().equals("只留前线");
        BattlePlans$Plan p = line;
        clearMode();
        assert s.battlePlans.size() == 1 && line == p && p.goals.isEmpty();
        tap("撤销建线", "confirmUndo");
        DivisionUi$Panel original = panel;
        tap("配兵", "roster");
        assert panel == original && line == p && undoDest == p && p.units.isEmpty();
        p.units.addAll(Arrays.asList(5L, 1L));
        tap("配兵", "roster");
        assert p.units.equals(Arrays.asList(5L, 1L));
        p.units.clear();
        log = "";
        LineInput399s19.roster(new BattlePlans$Plan());
        turn--;
        LineInput399s19.roster(p);
        turn++;
        assert log.isEmpty();
        tap("画进攻线", "start2");
        LineInput399s19.commitStroke();
        assert line == p && !p.enabled && mode == 0 && executions == 0;
        assert log.equals("popup") && !labels().contains("执行本线");
        p.units.add(3L);
        tap("本线计划", "popup");
        tap("执行本线", "execute");
        assert p.enabled && executions == 1;
        tap("暂停本线", "pause");
        assert !p.enabled && executions == 2;
        LineDesk397u.undo = true;
        tap("撤销绘制", "restore");
        tap("追加阶段", "start4");
        clearMode();
        tap("改进攻线", "start2");
        assert LineInput399s19.cancelLabel().equals("取消");
        clearMode();
        tap("返回地图", "leave");
    }
    static void multiple() {
        reset();
        BattlePlans$Plan p = add(), q = add();
        tap("选战线", "switch");
        tap("画进攻线", "start2");
        assert line == null;
        clearMode();
        line = q;
        q.goals.add(5); q.units.add(9L);
        tap("执行本线", "execute");
        assert !p.enabled && q.enabled;
        tap("暂停本线", "pause");
        tap("调整", "");
        option("任命将领", "general");
        option("切换战线", "switch");
        option("调整前线端点或重画闭合线", "start5");
        clearMode();
        option("本线进攻倾向", "stance");
        option("全军进攻", "army");
        option("后撤、登陆与其他命令", "more");
        option("删除本线", "confirmRemove");
        line = p;
        option("删除本线", "");
        line = q;
        q.front.clear();
        assert !labels().contains("执行本线");
        tap("重画本线", "start5");
        clearMode();
        s.battlePlans.remove(q);
        assert !labels().contains("执行本线");
        option("删除本线", "");
        tap("选战线", "select");
        assert line == null;
        tap("选战线", "switch");
        line = p;
        p.enabled = true;
        assert LineInput399s19.hint().contains("暂停");
        assert labels().contains("暂停本线");
        p.armySlot++;
        tap("画前线", "select");
        assert line == null;
    }
    static void stale() {
        for (int i = 1; i <= 13; i++) {
            reset(); change = i;
            tap("画前线", "start1");
            LineInput399s19.commitStroke();
            assert mode != 2 && commits == 1 && executions == 0 : i;
            reset(); change = i;
            line = add(); mode = 2;
            LineInput399s19.commitStroke();
            assert !log.equals("popup") && executions == 0 : i;
        }
        reset(); line = add(); mode = 2; draftTurn--;
        LineInput399s19.commitStroke();
        assert commits == 0 && mode == 0;
        reset(); line = add(); mode = 2; line.enabled = true;
        LineInput399s19.commitStroke();
        assert commits == 0 && mode == 2;
        for (int i = 0; i < 4; i++) {
            reset(); mode = 1;
            if (i != 0) {
                mode = 2; line = add();
                line.marine = i == 1; line.fallback = i == 2;
                line.marshalGroup389 = i == 3 ? 12 : 0;
                assert !labels().contains("执行本线");
            }
            LineInput399s19.commitStroke();
            assert commits == 1 && !log.equals("popup") && executions == 0;
        }
    }
    static void gesture() {
        reset(); line = add(); BattlePlans$Plan p = line;
        p.goals.add(8); p.units.add(9L); held = 1;
        downX = (labels().indexOf("执行本线") * 2 + 1) * width / (buttons() * 2);
        LineInput399s19.beginGesture(downX);
        assert LineInput399s19.validGesture();
        p.enabled = true; assert !LineInput399s19.validGesture();
        p.enabled = false; line = add(); assert !LineInput399s19.validGesture();
        line = p; slot++; assert !LineInput399s19.validGesture();
        slot--; mode = 2; held = -2;
        LineInput399s19.beginGesture(10); assert LineInput399s19.validGesture();
        draftTurn--; assert !LineInput399s19.validGesture();
    }
    public static void main(String[] args) { chain(); multiple(); stale(); gesture(); }
}
"""


class LineInput(unittest.TestCase):
    def test_java8(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp, "Probe.java")
            # Exercise the measured row and hit math from the original Java
            # with synthetic 18-pixel glyphs and several available screen gaps.
            bar = (ROOT / "src/java" / hooks.PKG / "Army378.java").read_text(encoding="utf-8")
            probe = PROBE
            for method in ("layout", "inside"):
                start = bar.index("    private static boolean " + method + "(")
                end = bar.index("\n    }", start) + 6
                probe = probe.replace("    // ORIGINAL_" + method.upper(), bar[start:end])
            path.write_text(probe, encoding="utf-8")
            bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
            bins += [str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin")]
            bins.append(os.environ["PATH"])

            def tool(name):
                return shutil.which(name, path=os.pathsep.join(bins)) or name

            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, path], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            hooks.PKG.replace("/", ".") + ".Probe"], check=True)


class Hooks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if SMALI is None:
            raise unittest.SkipTest("provide --smali for hook checks")
        cls.files = {owner: (SMALI / hooks.PKG / (owner + ".smali")).read_text(encoding="utf-8")
                     for owner in (*hooks.TARGETS, "LineInput399s19", "FieldTouch", "ArmySlotMenu")}

    def body(self, owner, name):
        return hooks._method(self.files[owner], name)

    def test_touch_bounds(self):
        for owner, name in (("ArmyDesk", "down"), ("ArmyDesk", "move"), ("ArmyDesk", "up"),
                            ("LineDesk397u", "handleDown")):
            self.assertEqual(self.body(owner, name).count(hooks.BOTTOM), 1)
        edge = self.body("Army378", "strokeBottom399s19")
        self.assertLess(edge.index("->toolY()I"), edge.index("->detailBottom:I"))
        self.assertIn("if-gez v0", edge)
        down = self.body("ArmyDesk", "down")
        self.assertLess(down.index(hooks.BOTTOM), down.index("->sample(II)V"))
        self.assertEqual(down.count(hooks.INPUT + "beginGesture"), 2)
        move = self.body("ArmyDesk", "move")
        self.assertLess(move.index(hooks.BOTTOM), move.index("SeaBattle;->stroke(II)V"))
        up = self.body("ArmyDesk", "up")
        self.assertLess(up.index("->validGesture()"), up.index("->finishStroke()"))
        self.assertIn("->cancelTouch()V", up[up.index(":cancel_399s19"):])
        for name in ("current", "down", "release"):
            self.assertIn("->line399s19:", self.body("Army378Input", name))
        for reference in ("->hit(II)", "->actionKey(I)", "->actionLabel(I)", "->tap(I)"):
            self.assertIn(reference, self.body("Army378Input", "up"))

    def test_dispatch(self):
        self.assertEqual(self.body("Army378", "prepareDesk").count("->layout(III)"), 3)
        self.assertIn("->actionKey(I)", self.body("Army378", "prepareDesk"))
        self.assertIn("->actionKey(I)", self.body("Army378", "tap"))
        for name in ("count", "label", "tap"):
            self.assertIn(hooks.INPUT + name, self.body("SlotStrip", name))
        for name in ("label", "tap"):
            self.assertIn("SlotStrip;->" + name, self.body("ArmyDesk", "slot" + name))
        finish = self.body("SlotStrip", "finishStroke")
        for ref in ("->dragged:", "->redrawing:", "->draft:", "->before:", "->editingActiveAttack()"):
            self.assertLess(finish.index(ref), finish.index(hooks.INPUT + "commitStroke()"))
        callback = self.body("LineInput399s19", "commitStroke")
        self.assertLess(callback.rindex("->commit()V"), callback.index("->start(I)"))
        self.assertNotIn("->execute", callback)
        compiled = self.files["LineInput399s19"]
        self.assertNotIn("PlanOrders;", compiled)
        self.assertNotIn("->executeConfirmed", compiled)
        self.assertIn("->confirmRemove(", self.body("ArmyDesk", "remove"))
        for name in ("hint", "strip", "label", "count", "primary", "key", "land", "member"):
            self.assertNotRegex(self.body("LineInput399s19", name), r"new-(instance|array)|->iterator\(")

    def test_roster_preserves_desk(self):
        entry = hooks.INPUT + "roster(" + hooks.PLAN + ")V"
        for owner, method in (("LineInput399s19", "tap"), ("LineDesk397u", "up")):
            source = self.body(owner, method)
            self.assertIn(entry, source)
            self.assertNotIn("FrontRoster;->open(", source)
        roster = self.body("LineInput399s19", "roster")
        self.assertIn("LinkedHashSet;-><init>", roster)
        self.assertIn("FieldTouch;->frontRoster(", roster)
        self.assertNotIn("FrontRoster;->open(", roster)
        menu = self.body("FieldTouch", "frontRoster")
        self.assertIn("ArmyDesk;->menu(", menu)
        self.assertNotIn("OrderMenu;->show(", menu)
        self.assertIn("ArmySlotMenu;->show(", self.body("ArmyDesk", "menu"))
        show = self.body("ArmySlotMenu", "show")
        self.assertLess(show.rindex("OrderMenu;->show("), show.index("ArmySlotMenu;->child:"))
        active = self.body("ArmyDesk", "active")
        self.assertLess(active.index("ArmySlotMenu;->modal("), active.index("->getViewID("))

    def test_replay_and_drift(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for owner in hooks.TARGETS:
                (root / (owner + ".smali")).write_bytes(self.files[owner].replace("\n", "\r\n").encode())
            before = {p: p.read_bytes() for p in root.iterdir()}
            hooks.patch_all(root)
            self.assertEqual(before, {p: p.read_bytes() for p in root.iterdir()})
            for path, data in before.items():
                with self.subTest(owner=path.name):
                    path.write_bytes(data + b"\n# drift")
                    with self.assertRaises(ValueError):
                        hooks.patch_all(root)
                    path.write_bytes(data)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
