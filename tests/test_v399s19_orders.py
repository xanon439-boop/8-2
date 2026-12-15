"""Front menu regression checks. Use --smali with the v399s19 --keep-smali tree."""
import argparse
import json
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
import v399s19_orders as orders

SMALI = None
JAVA = ROOT / "src/v399s19-gameplay/PlanReadout399s19.java"

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
class BattlePlans$Plan {
    long armySlot = 12, id = 7, marshalGroup389;
    boolean marine, fallback, enabled;
    int ready398t;
    List<Integer> front = Arrays.asList(1), goals, stages;
    List<Long> units = Collections.emptyList();
}
class DivisionModel$State {
    Map<Long,Integer> armyNumbers;
}
class Probe {
    public static void main(String[] args) {
        BattlePlans$Plan p = new BattlePlans$Plan();
        DivisionModel$State s = new DivisionModel$State();
        assert PlanReadout399s19.rosterFirst(p);
        assert !PlanReadout399s19.canAppend(p);
        String text = PlanReadout399s19.title(p, s, "守线");
        assert text.equals("前线 #7\n0 师 · 待分配部队") : text;
        s.armyNumbers = Collections.singletonMap(12L, 3);
        p.goals = Arrays.asList(2);
        p.ready398t = -1;
        assert PlanReadout399s19.canAppend(p);
        assert PlanReadout399s19.title(p, s, null).endsWith("0% / 30% · 后续 0 阶段");
        p.stages = Arrays.asList(3, 4);
        p.units = Arrays.asList(5L, 8L);
        p.ready398t = 17;
        assert !PlanReadout399s19.rosterFirst(p);
        text = PlanReadout399s19.title(p, s, "等待执行");
        assert text.equals("第3集团军 · 前线 #7\n2 师 · 等待执行\n准备加成 17% / 30% · 后续 2 阶段") : text;
        p.enabled = true;
        p.ready398t = 99;
        text = PlanReadout399s19.title(p, null, "执行中\n12345678901234567890");
        assert text.contains("执行中 ") && text.contains("…\n准备加成 30% / 30%") : text;
        assert text.split("\n").length == 3 && !text.contains("null");
        assert p.ready398t == 99 && p.stages.size() == 2 && p.units.size() == 2;
        p.units = Collections.emptyList();
        for (int i = 0; i < 4; i++) {
            p.marine = i == 0;
            p.fallback = i == 1;
            p.marshalGroup389 = i == 2 ? 1 : 0;
            if (i == 3) p.front = Collections.emptyList();
            assert !PlanReadout399s19.canAppend(p) && !PlanReadout399s19.rosterFirst(p);
            assert !PlanReadout399s19.title(p, s, null).contains("准备加成");
        }
    }
}
"""


class Readout(unittest.TestCase):
    def test_java8(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?")
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "Probe.java"
            path.write_text(PROBE, encoding="utf-8")
            bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
            bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
            bins.append(os.environ["PATH"])

            def tool(name):
                return shutil.which(name, path=os.pathsep.join(bins)) or name

            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, path], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            orders.PKG.replace("/", ".") + ".Probe"], check=True)


class Orders(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if not SMALI:
            raise unittest.SkipTest("provide --smali to check hooks")
        root = SMALI / orders.PKG
        cls.files = {owner: (root / (owner + ".smali")).read_text(encoding="utf-8")
                     for owner in (orders.CONTEXT, orders.CHOOSE, orders.DESK, "PlanReadout399s19")}

    def body(self, owner, name):
        return orders._method(self.files[owner], name).group()

    def test_routes(self):
        menu = self.body(orders.CONTEXT, "open")
        self.assertEqual(re.findall("const/4 v3, 0x([0-6])", menu), list("50123465"))
        self.assertEqual(menu.count(json.dumps("分配部队与设置")), 2)
        self.assertIn("if-nez v6, :cond_a7", menu)
        self.assertIn("->access$0(", menu)
        self.assertLess(menu.index("->marshalGroup389:"), menu.index("->canAppend("))
        self.assertEqual(menu.count(orders.READOUT + "title("), 1)
        pick = self.body(orders.CHOOSE, "choose")
        self.assertLess(pick.index("->valid("), pick.index("->bind("))
        self.assertLess(pick.index("->bind("), pick.index("->canAppend("))
        self.assertIn("const/4 v0, 0x4\n\n    goto :pswitch_51", pick)
        self.assertIn("if-ne p1, v2, :orders_switch_399s19", pick)
        for call in ("ArmyDesk;->start(I)", "ArmyDesk;->executeConfirmed(",
                     "FieldTouch;->frontRoster(", "ArmyAllocation;->apply("):
            self.assertEqual(pick.count(call), 1)
        toggle = self.body(orders.DESK, "toggle")
        self.assertLess(toggle.index("->enabled:"), toggle.index("->goals:"))
        self.assertLess(toggle.index("->goals:"), toggle.index("->units:"))
        self.assertIn(json.dumps("分配部队"), toggle)
        up = self.body(orders.DESK, "up")
        roster = "invoke-static {v3}, " + orders.P + "LineInput399s19;->roster(" + orders.PLAN + ")V"
        self.assertEqual(up.count(roster), 1)
        self.assertNotIn("FrontRoster;->open(", up)
        self.assertLess(up.index("->units:"), up.index(roster))
        self.assertIn(roster + "\n\n    return v4", up)
        self.assertEqual(up.count("ArmyDesk;->execute("), 1)
        self.assertNotRegex(self.files["PlanReadout399s19"], r"\b[is]put\b")

    def test_replay_and_reject_drift(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for owner in (orders.CONTEXT, orders.CHOOSE, orders.DESK):
                (root / (owner + ".smali")).write_bytes(self.files[owner].encode())
            before = {p: p.read_bytes() for p in root.iterdir()}
            orders.patch_all(root)
            self.assertEqual(before, {p: p.read_bytes() for p in root.iterdir()})
            menu = root / (orders.CONTEXT + ".smali")
            menu.write_bytes(before[menu] + orders.READOUT.encode())
            with self.assertRaises(ValueError):
                orders.patch_all(root)
            menu.write_bytes(before[menu])
            for owner, name, *_ in orders.TARGETS:
                path = root / (owner + ".smali")
                body = self.body(owner, name)
                for bad in (re.sub(r"\.registers [0-9]+", ".registers 1", body), body + "\n" + body):
                    with self.subTest(owner=owner, name=name):
                        path.write_bytes(self.files[owner].replace(body, bad).encode())
                        with self.assertRaises(ValueError):
                            orders.patch_all(root)
                        path.write_bytes(before[path])


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
