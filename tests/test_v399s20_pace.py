"""Exercise the production pace filter, then replay its hooks on a --smali tree."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s20_pace as pace

SMALI = None
JAVA = ROOT / "src/v399s20-gameplay/Pace399s20.java"
FIXTURE = """
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

class Game_Calendar { static int TURN_ID; }
class CountryControl {
    static boolean player;
    static boolean human(int civ) { return player; }
}
class AiWarfareConfig399s11 {
    static boolean landEnabled = true;
    static void ensureLoaded() {}
}
class WarfareNavalConfig399s14 {
    static boolean landEnabled = true;
    static void ensureLoaded() {}
}
class ArmyTransit {
    static boolean mission;
    static boolean onMission() { return mission; }
}
class PlanOrders {
    static BattlePlans$Plan plan;
    static BattlePlans$Plan issuing398u() { return plan; }
}
class BattlePlans$Plan {
    boolean marine, aiLanding, fallback;
    long marshalGroup389, armySlot;
    List<Integer> front = Arrays.asList(10);
    List<Long> units = Arrays.asList(1L);
}
class DivisionModel$State {
    Map<Long, DivisionModel$Division> units = new HashMap<>();
    List<DivisionModel$Order> orders = new ArrayList<>();
}
class DivisionModel$Division {
    int men = 10, province, retreatPort, lastAdvanceTurn, advanceStreak, ferryCoast;
    long id, marchTarget, staged180, stagingRoute180, retreatLanding;
    boolean moving, pending, exercising;
    int retreatTurn = Integer.MIN_VALUE;
    int[] rail398t;
    int railStep398t;
    DivisionModel$Division(int civ, long id, int source) {
        this.id = id;
        province = source;
        DivisionRuntime.state(civ).units.put(id, this);
    }
}
class DivisionModel$Order {
    boolean combatSuspended;
    int from = 9, to = 10;
    List<Long> divisions = Arrays.asList(2L);
}
class DivisionRuntime {
    static Map<Integer, DivisionModel$State> states = new HashMap<>();
    static boolean active(int civ) { return states.containsKey(civ); }
    static DivisionModel$State state(int civ) { return states.get(civ); }
}
class DivisionModel {
    static DivisionModel$Division find(DivisionModel$State state, long id) { return state.units.get(id); }
}
class ArmyIndex371 {
    static int scans;
    static Collection<DivisionModel$Division> candidates(DivisionModel$State s, int where) {
        scans++;
        // Index fallback can include other provinces.
        return s.units.values();
    }
}
class Land397l {
    static boolean pending(DivisionModel$Division d) { return d.pending; }
    static boolean friendly(int civ, int other) { return other == 4 || other == civ; }
}
class Province {
    int[] civs;
    int army;
    Province(int... cs) { civs = cs; }
    int getCivsSize() { return civs.length; }
    int getCivID(int i) { return civs[i]; }
    int getArmy(int index) { return army; }
}
class FrontlineRules {
    static Province origin = new Province(1,4), empty = new Province(2,3), defended = new Province(2);
    static boolean valid(int civ) { return civ >= 1 && civ <= 5; }
    static Province province(int id) { return id == 10 ? origin : id == 11 ? empty : defended; }
}
class CFG {
    static CFG game = new CFG();
    boolean getCivsAtWar(int civ, int enemy) { return enemy == 2 || enemy == 3; }
}
class BattlePlans {
    static boolean own(int civ, int from) { return from == 10; }
    static boolean enemy(int civ, int target, int owner) { return target == 11 || target == 12; }
    static boolean adjacent(int from, int target) { return true; }
    static boolean land = true;
    static boolean openLandEdge399q(int civ, int from, int target) { return land; }
}

class PaceScenarios {
    static final List<Long> lone = Arrays.asList(1L);
    static DivisionModel$Division d;
    static void check(boolean allowed) {
        assert Pace399s20.candidate(1, 11, d) == allowed;
        assert Pace399s20.allow(1, 10, 11, lone) == allowed;
        List<Long> filtered = Pace399s20.filter(1, 10, 11, lone);
        assert allowed ? filtered == lone : filtered.isEmpty();
        assert lone.equals(Arrays.asList(1L));
    }
    public static void main(String[] args) {
        for (int i = 1; i <= 4; i++) DivisionRuntime.states.put(i, new DivisionModel$State());
        d = new DivisionModel$Division(1, 1, 10);
        check(true); // turn zero, no capture
        Game_Calendar.TURN_ID = 7;
        d.lastAdvanceTurn = 6;
        d.advanceStreak = 1;
        check(true);
        assert ArmyIndex371.scans == 0;
        d.lastAdvanceTurn = 7;
        check(false);
        assert !Pace399s20.allow(1, 10, 11, Arrays.asList(1L, 1L, null, 99L));
        assert Pace399s20.allow(1, 10, 8, lone); // friendly or neutral move
        d.advanceStreak = 5;
        check(false);
        Game_Calendar.TURN_ID++;
        check(true);
        Game_Calendar.TURN_ID--;
        d.advanceStreak = 0;
        check(true);
        d.advanceStreak = 1;
        FrontlineRules.defended.army = 1;
        assert !Pace399s20.candidate(1, 11, d) && Pace399s20.candidate(1, 12, d);
        assert Pace399s20.allow(1, 10, 12, lone);
        DivisionModel$Division defender = new DivisionModel$Division(3, 4, 11);
        check(true);
        defender.men = 0;
        check(false);
        DivisionModel$Division ally = new DivisionModel$Division(4, 1, 10);
        check(true); // same ID in another country
        ally.moving = true;
        check(false);
        DivisionModel$Division guard = new DivisionModel$Division(1, 2, 10);
        guard.advanceStreak = 1;
        guard.lastAdvanceTurn = 7;
        check(true);
        List<Long> pair = Arrays.asList(1L, 2L);
        assert Pace399s20.filter(1, 10, 11, pair) == pair;
        guard.pending = true;
        check(false);
        guard.pending = false;
        guard.moving = true;
        guard.province = 9;
        DivisionModel$Order relief = new DivisionModel$Order();
        DivisionRuntime.state(1).orders.add(relief);
        check(true);
        relief.to = 11;
        check(true);
        relief.combatSuspended = true;
        check(false);
        relief.combatSuspended = false;
        guard.men = 0;
        check(false);
        d.pending = true;
        check(true);
        d.pending = false;
        d.retreatTurn = 7;
        check(true);
        d.retreatTurn = Integer.MIN_VALUE;
        d.rail398t = new int[]{10, 8};
        check(true);
        d.rail398t = null;
        d.marchTarget = 44;
        check(true);
        d.marchTarget = 0;
        d.staged180 = 1;
        check(true);
        d.staged180 = 0;
        ArmyTransit.mission = true;
        check(true);
        ArmyTransit.mission = false;
        BattlePlans.land = false;
        check(true);
        BattlePlans.land = true;
        BattlePlans$Plan p = PlanOrders.plan = new BattlePlans$Plan();
        check(false); // AI fallback
        CountryControl.player = true;
        PlanOrders.plan = null;
        check(true); // manual
        PlanOrders.plan = p;
        p.armySlot = 1;
        check(false);
        p.marine = true;
        check(true);
        p.marine = false;
        p.fallback = true;
        check(true);
        p.fallback = false;
        p.marshalGroup389 = 1;
        check(true);
        p.marshalGroup389 = 0;
        AiWarfareConfig399s11.landEnabled = false;
        check(true);
        AiWarfareConfig399s11.landEnabled = true;
        WarfareNavalConfig399s14.landEnabled = false;
        check(true);
        WarfareNavalConfig399s14.landEnabled = true;
        check(false);

        // Rail398t advances to 10 using its own turn stamp and an old streak.
        d.rail398t = new int[]{40, 10};
        d.railStep398t = 1;
        Pace399s20.railStep(d);
        d.rail398t = null;
        check(true);
        assert d.lastAdvanceTurn == 7 && d.advanceStreak == 1 && d.railStep398t == 1;
        // An undone rail step restores the old province. No ID-wide exception.
        d.province = 40;
        Pace399s20.railStep(d);
        d.province = 10;
        check(false);
        Pace399s20.railStep(d);
        check(true);
        // A deserialized instance with the same ID must retain the capture gate.
        d = new DivisionModel$Division(1, 1, 10);
        d.railStep398t = 1;
        d.advanceStreak = 1;
        d.lastAdvanceTurn = 7;
        check(false);
        Pace399s20.railStep(d);
        CFG.game = new CFG();
        check(false);
        Pace399s20.railStep(d);
        check(true);
        // A later genuine capture is still subject to consolidation.
        d.lastAdvanceTurn = ++Game_Calendar.TURN_ID;
        d.advanceStreak = 2;
        check(false);
        Game_Calendar.TURN_ID++;
        check(true);
    }
}
"""


class Pace(unittest.TestCase):
    def test_turns(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        with tempfile.TemporaryDirectory() as tmp:
            fixture = Path(tmp) / "PaceScenarios.java"
            fixture.write_text(FIXTURE, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, fixture], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            pace.PKG.replace("/", ".") + ".PaceScenarios"], check=True)

    def test_hooks(self):
        if SMALI is None:
            self.skipTest("pass --smali to replay the hooks")
        src = SMALI / pace.PKG if (SMALI / pace.PKG).is_dir() else SMALI
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / pace.PKG
            root.mkdir(parents=True)
            clean, installed = {}, {}
            for owner, _, _, anchor, hook in pace.TARGETS:
                path = root / (owner + ".smali")
                text = (src / path.name).read_text(encoding="utf-8")
                self.assertEqual(text.count(anchor + hook), 1)
                installed[path] = text
                clean[path] = text.replace(hook, "")
                path.write_text(clean[path], encoding="utf-8")
            pace.patch_all(Path(tmp))
            for path, expected in installed.items():
                self.assertEqual(path.read_text(encoding="utf-8"), expected)
            scoring = installed[root / "AiAssault288.smali"]
            self.assertLess(scoring.index("AiSupplyPlanner399s13;->evaluateAssaultTarget"),
                            scoring.index(pace.SKIP))
            self.assertIn(pace.SKIP + "    move-wide/from16 v19, v2", scoring)
            with patch.object(Path, "write_bytes", side_effect=AssertionError("repeated write")):
                pace.patch_all(root)

            def reject(path, text):
                path.write_text(text, encoding="utf-8")
                with patch.object(Path, "write_bytes", side_effect=AssertionError("partial write")):
                    with self.assertRaises(ValueError):
                        pace.patch_all(root)
                path.write_text(installed[path], encoding="utf-8")

            for owner, _, _, anchor, hook in pace.TARGETS:
                path = root / (owner + ".smali")
                reject(path, clean[path])
                reject(path, installed[path].replace(hook, hook + hook))
                reject(path, installed[path].replace(anchor + hook, hook + anchor))
                reject(path, installed[path].replace(anchor, anchor + "    nop\n"))
            for path, text in clean.items():
                path.write_text(text, encoding="utf-8")
            reject(root / "AiAssault288.smali", scoring.replace(pace.SKIP, "    nop\n"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
