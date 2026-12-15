"""Run the Java player-plan adapter on a fixture graph and check the kept DEX sources."""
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
import v399s19_advance as advance

SMALI = None
JAVA = ROOT / "src/v399s19-gameplay/Advance399s19.java"

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

class BattlePlans$Plan {
    long armySlot = 1, marshalGroup389;
    boolean enabled = true, marine, aiLanding, fallback, holdUntilWar;
    int enemy = 2;
    String status = "start";
    List<Integer> front = new ArrayList<>(), goals = new ArrayList<>();
    List<List<Integer>> stages = new ArrayList<>();
    List<Long> units = new ArrayList<>(Arrays.asList(1L));
    Set<Long> pausedUnits = new HashSet<>();
    Map<Long,Integer> relief = new LinkedHashMap<>();
}
class DivisionModel$Division {
    long id;
    long marchTarget;
    int[] rail398t;
    int men = 100, province;
    DivisionModel$Division(long id, int province) { this.id = id; this.province = province; }
}
class DivisionModel$State {
    List<DivisionModel$Division> divisions = new ArrayList<>();
}
class Province {
    int owner;
    List<Integer> adj = new ArrayList<>();
    int getNeighboringProvincesSize() { return adj.size(); }
    int getNeighboringProvinces(int i) { return adj.get(i); }
}
class Game {
    boolean atWar = true, secondWar, player = true;
    boolean getCivsAtWar(int c, int foe) { return foe == 2 ? atWar : (foe == 4 || foe == 5) && secondWar; }
    boolean isAlly(int c, int ally) { return (c == 1 && ally == 3) || (c == 2 && ally == 4); }
}
class CFG { static Game game; }
class FrontlineRules {
    static boolean valid(int owner) { return owner > 0 && owner <= 5; }
    static Province province(int cell) { Probe.visits++; return Probe.map[cell]; }
}
class CountryControl { static boolean human(int c) { return CFG.game.player; } }
class WarDiplomacyRules {
    static int dmz;
    static boolean isDmzFor(int c, int cell) { return dmz == cell; }
}
class BattlePlans {
    static int crossing;
    static boolean openLandEdge399q(int c, int from, int to) {
        return !WarDiplomacyRules.isDmzFor(c, to) && crossing != from && crossing != to;
    }
    static boolean enemy(int c, int cell, int owner) { return CFG.game.getCivsAtWar(c, ArmySlots.owner(cell)); }
    static boolean objectiveOwner399q(int c, int foe, int owner) {
        return foe == owner || (CFG.game.getCivsAtWar(c, owner) && CFG.game.isAlly(foe, owner));
    }
    static List<Integer> orderChain(Set<Integer> line) { return new ArrayList<>(line); }
}
class ArmySlots {
    static int stages;
    static int owner(int cell) { return Probe.map[cell].owner; }
    static void advanceStages(int c, BattlePlans$Plan p) {
        stages++;
        while (!p.stages.isEmpty() && !p.goals.isEmpty()) {
            for (int k : p.goals) if (owner(k) != c && !CFG.game.isAlly(c, owner(k))) return;
            p.front.clear(); p.front.addAll(p.goals);
            p.goals.clear(); p.goals.addAll(p.stages.remove(0));
        }
    }
}
class Advance397t {
    static boolean priority(int c, BattlePlans$Plan p, boolean ai) {
        return !ai && p.armySlot > 0 && p.enabled && !p.marine && !p.fallback && !p.goals.isEmpty()
                && CountryControl.human(c) && FrontlineRules.valid(p.enemy) && CFG.game.getCivsAtWar(c, p.enemy);
    }
}
class PlanOrders {
    static String calls;
    static void execute(int c, BattlePlans$Plan p, boolean ai) {
        assert !ai && p.enabled && !p.front.isEmpty() && !p.goals.isEmpty();
        for (int k : p.front) assert ArmySlots.owner(k) == c;
        calls += "E";
    }
    static void reinforce(int c, BattlePlans$Plan p, DivisionModel$State s) {
        for (int k : p.front) assert ArmySlots.owner(k) == c;
        calls += "R";
    }
    static void gather(int c, BattlePlans$Plan p, DivisionModel$State s) { calls += "G"; }
}
class Probe {
    static BattlePlans$Plan p;
    static DivisionModel$State s;
    static DivisionModel$Division army;
    static Province[] map = new Province[512];
    static int visits;
    static void reset(int front, int goal) {
        for (int k = 0; k < map.length; k++) map[k] = new Province();
        CFG.game = new Game();
        p = new BattlePlans$Plan(); s = new DivisionModel$State();
        s.divisions.add(army = new DivisionModel$Division(1, front));
        p.front.add(front); p.goals.add(goal);
        map[front].owner = 1; map[goal].owner = 2;
        ArmySlots.stages = visits = 0;
        WarDiplomacyRules.dmz = BattlePlans.crossing = -1;
    }
    static void edge(int a, int b) { map[a].adj.add(b); map[b].adj.add(a); }
    static void step(boolean handled, String calls) {
        PlanOrders.calls = "";
        assert Advance399s19.before(1, p, s) == handled : p.status;
        assert PlanOrders.calls.equals(calls) : p.status + " " + PlanOrders.calls;
    }
    static void continuity() {
        reset(10, 13);
        edge(9, 10); edge(10, 11); edge(11, 12); edge(12, 13); edge(13, 14);
        map[9].owner = map[11].owner = map[12].owner = map[14].owner = 2;
        edge(10, 30); edge(30, 31); map[30].owner = 1; map[31].owner = 2;
        s.divisions.add(new DivisionModel$Division(2, 30));
        edge(10, 40); edge(40, 41); map[40].owner = 1; map[41].owner = 5;
        CFG.game.secondWar = true;
        p.units.add(3L); s.divisions.add(new DivisionModel$Division(3, 40));
        step(true, "E");
        assert p.front.equals(Arrays.asList(10));
        map[11].owner = 1; army.province = 11;
        step(true, "E");
        assert p.front.equals(Arrays.asList(10,11)) : p.front;
        p.units.add(2L); p.pausedUnits.add(2L);
        map[12].owner = 1;
        step(true, "E");
        assert p.front.equals(Arrays.asList(10,12)) : p.front;
        p.goals.add(15); map[15].owner = 3; map[13].owner = 1;
        step(true, "RG");
        assert p.front.equals(Arrays.asList(13)) && p.enabled && p.goals.equals(Arrays.asList(13,15));
        step(true, "RG");
        map[13].owner = 2;
        step(true, "E");
        assert p.front.equals(Arrays.asList(12)) && p.goals.size() == 2;
        p.enabled = false;
        step(false, "");
        assert !p.enabled && ArmySlots.stages == 0;
    }
    static void stages() {
        reset(1, 20); // Old front is disconnected from the completed objective.
        map[20].owner = 1; map[21].owner = 3; map[22].owner = 2;
        edge(20, 21); edge(20, 22);
        p.stages.add(Arrays.asList(21)); p.stages.add(Arrays.asList(22));
        step(true, "E");
        assert ArmySlots.stages == 1 && p.stages.isEmpty() && p.goals.equals(Arrays.asList(22));
        assert p.front.equals(Arrays.asList(20));
        map[22].owner = 3;
        step(true, "RG");
        assert p.front.equals(Arrays.asList(20)) && p.enabled;
        reset(1, 20); map[20].owner = 1; map[21].owner = 1;
        p.stages.add(Arrays.asList(21));
        step(true, "RG");
        assert ArmySlots.stages == 1 && p.front.equals(Arrays.asList(21)) && p.goals.equals(p.front);
    }
    static void reconnect() {
        for (int hops = 1; hops <= 6; hops++) {
            reset(0, hops + 1);
            for (int i = 1; i <= hops; i++) { map[i].owner = 1; edge(i-1, i); }
            edge(hops, hops + 1);
            step(true, hops <= 5 ? "E" : "");
            assert p.front.equals(Arrays.asList(hops <= 5 ? hops : 0)) && p.enabled;
        }
        reset(0, 3); map[1].owner = map[2].owner = 1;
        edge(0,1); edge(1,2); edge(2,3);
        BattlePlans.crossing = 1; step(true, "");
        BattlePlans.crossing = -1; WarDiplomacyRules.dmz = 2; step(true, "");
        WarDiplomacyRules.dmz = -1; map[1].owner = -1; step(true, "");
        map[1].owner = 1; map[3].owner = 4; step(true, "");
        CFG.game.secondWar = true; step(true, "E");
        reset(0, 401);
        for (int k = 1; k <= 300; k++) { map[k].owner = 1; edge(0, k); }
        edge(300, 401);
        step(true, "");
        assert visits <= 256 : visits;
        reset(0, 3); map[0].owner = 2; map[1].owner = 2; map[2].owner = 1;
        edge(0,1); edge(1,2); edge(0,3);
        step(true, "E");
        assert p.front.equals(Arrays.asList(2));
    }
    static void exclusions() {
        for (int i = 0; i < 13; i++) {
            reset(1, 2); map[2].owner = 1;
            switch (i) {
                case 0: p.aiLanding = true; break;
                case 1: p.marine = true; break;
                case 2: p.fallback = true; break;
                case 3: p.marshalGroup389 = 42; break;
                case 4: p.armySlot = 0; break;
                case 5: p.enabled = false; break;
                case 6: p.front.clear(); break;
                case 7: p.goals.clear(); break;
                case 8: p.units.clear(); break;
                case 9: army.men = 0; break;
                case 10: CFG.game.player = false; break;
                case 11: s.divisions.clear(); break;
                case 12: p.enemy = 0; break;
            }
            step(false, "");
            assert "start".equals(p.status);
        }
        reset(1, 2); edge(1, 2); p.pausedUnits.add(1L);
        p.stages.add(Arrays.asList(3)); map[2].owner = 1;
        step(true, "");
        assert p.goals.equals(Arrays.asList(2)) && ArmySlots.stages == 0;
        p.units.add(2L); s.divisions.add(new DivisionModel$Division(2, 1)); map[2].owner = 2;
        step(true, "E");
        assert p.pausedUnits.contains(1L);
    }
    static void relief() {
        for (int i = 0; i < 11; i++) {
            reset(1, 2); edge(1, 2);
            DivisionModel$Division other = new DivisionModel$Division(2, 3);
            p.units.add(2L); s.divisions.add(other);
            p.pausedUnits.add(1L);
            switch (i) {
                case 0: break;
                case 1: p.holdUntilWar = true; CFG.game.atWar = false; break;
                case 2: p.enabled = false; break;
                case 3: p.goals.clear(); p.enemy = 0; break;
                case 4: CFG.game.atWar = false; step(false, ""); assert !p.enabled; break;
                case 5: p.marine = true; break;
                case 6: p.aiLanding = true; break;
                case 7: p.marshalGroup389 = 9; break;
                case 8: p.fallback = true; break;
                case 9: CFG.game.player = false; break;
                case 10: p.armySlot = 0; break;
            }
            // LineTransfer adds division 2 to a map that still contains division 1.
            p.relief.put(1L, 1); p.relief.put(2L, 1);
            List<Long> march = new ArrayList<>();
            for (DivisionModel$Division d : s.divisions) {
                if (p.relief.containsKey(d.id) && !Advance399s19.skipRelief(1, p, d)) march.add(d.id);
            }
            assert march.equals(i < 5 ? Arrays.asList(2L) : Arrays.asList(1L, 2L));
            assert p.relief.size() == 2 && p.units.size() == 2;
            assert p.pausedUnits.remove(1L);
            assert !Advance399s19.skipRelief(1, p, army);
            army.marchTarget = 12;
            assert Advance399s19.skipRelief(1, p, army) == (i < 5);
            army.marchTarget = 0;
            army.rail398t = new int[] {3, 4};
            assert Advance399s19.skipRelief(1, p, army) == (i < 5);
            army.rail398t = null;
            assert !Advance399s19.skipRelief(1, p, army) && !Advance399s19.skipRelief(1, p, other);
        }
    }
    static void peace() {
        reset(1, 2); CFG.game.atWar = false; p.holdUntilWar = true;
        step(false, ""); assert p.holdUntilWar && p.enabled;
        CFG.game.atWar = true; edge(1,2); step(true, "E");
        assert !p.holdUntilWar;
        map[2].owner = 1; step(true, "RG");
        CFG.game.atWar = false; step(false, ""); assert !p.enabled;
        CFG.game.atWar = true; map[2].owner = 2; step(false, "");
        reset(1, 2); CFG.game.atWar = false; CFG.game.secondWar = true; map[2].owner = 4;
        step(false, ""); assert p.enabled;
        reset(1, 2); p.holdUntilWar = true; p.pausedUnits.add(1L);
        step(true, ""); assert !p.holdUntilWar && p.pausedUnits.contains(1L);
        CFG.game.atWar = false; step(false, ""); assert !p.enabled;
    }
    public static void main(String[] args) { continuity(); stages(); reconnect(); exclusions(); relief(); peace(); }
}
"""


class Advance(unittest.TestCase):
    def test_player_turns(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        paths = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        paths.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        paths.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(paths)) or name

        with tempfile.TemporaryDirectory() as tmp:
            fixture = Path(tmp) / "Probe.java"
            fixture.write_text(PROBE, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, fixture], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            advance.PKG.replace("/", ".") + ".Probe"], check=True)


class Hooks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if SMALI is None:
            raise unittest.SkipTest("provide --smali to check hooks")
        root = SMALI / advance.PKG
        cls.files = {owner: (root / (owner + ".smali")).read_text(encoding="utf-8")
                     for owner in ("ArmySlots", "FrontRoster", "Advance399s19", "BattlePlans",
                                   "PlanOrders", "Front397q", "ArmyTransit", "LineTransfer")}

    def body(self, owner, name):
        return advance._method(self.files[owner], name).group()

    def test_routes(self):
        player = self.body("BattlePlans", "player")
        self.assertLess(player.index("->lastTurn:"), player.index("ArmySlots;->step("))
        step = self.body("ArmySlots", "step")
        self.assertIn(".registers 8", step)
        self.assertLess(step.index("Marshal389;->step("), step.index("DivisionRuntime;->state("))
        self.assertIn("move-result-object p2\n\n    const/4 v0, 0x1\n\n" + advance.STEP, step)
        self.assertLess(step.index(advance.STEP), step.index("->refreshFront("))
        march = self.body("FrontRoster", "march")
        self.assertIn(".registers 15", march)
        self.assertIn("    :cond_b1\n" + advance.MARCH, march)
        for check in (":goto_4c", "->moving:Z", "->containsKey(", "->friendly(", "if-eqz v5, :cond_b1"):
            self.assertLess(march.index(check), march.index(advance.MARCH))
        self.assertLess(march.index(advance.MARCH), march.index("->issue("))
        self.assertIn("PlanOrders;->gather(", self.body("FrontRoster", "transfer"))
        self.assertIn("PlanOrders;->gather(", step)
        self.assertIn("FrontRoster;->march(", self.files["LineTransfer"])
        reinforce = self.body("ArmyTransit", "reinforce")
        self.assertIn(".registers 16", reinforce)
        self.assertIn(advance.REINFORCE, reinforce)
        self.assertLess(reinforce.index("->moving:Z"), reinforce.index(advance.REINFORCE))
        self.assertLess(reinforce.index(advance.REINFORCE), reinforce.index("->province:I"))
        skip = self.body("Advance399s19", "skipRelief")
        for call in ("->pausedUnits:", "CountryControl;->human(",
                     "->marchTarget:J", "->rail398t:[I"):
            self.assertIn(call, skip)
        self.assertNotRegex(skip + self.body("Advance399s19", "ordinary"),
                            r"->(?:issuing398u\(|priority\(|enabled:|goals:|holdUntilWar:|getCivsAtWar\()")

    def test_guard_and_execution(self):
        before = self.body("Advance399s19", "before")
        self.assertIn("Advance397t;->priority(", before)
        self.assertEqual(before.count("->advanceStages("), 1)
        self.assertEqual(before.count("PlanOrders;->execute("), 1)
        self.assertLess(before.index("->advanceStages("), before.index("->reconnect("))
        guard = self.body("Advance399s19", "guard")
        self.assertEqual(re.findall(r"PlanOrders;->(\w+)\(", guard), ["reinforce", "gather"])
        self.assertNotRegex(guard, r"->(?:execute|issue|reached|clear|cancelPlan)\(")
        self.assertIn("Front397q;->cover(", self.body("PlanOrders", "reinforce"))
        self.assertIn("BattlePlans;->own(", self.body("Front397q", "open"))
        self.assertIn("CampaignOps;->active(", self.body("Front397q", "cover"))
        self.assertIn("CampaignOps;->active(", self.body("ArmyTransit", "reinforce"))
        self.assertIn("FrontRoster;->march(", self.body("PlanOrders", "gather"))
        self.assertNotRegex(self.files["Advance399s19"], r"->(?:issue|executeCore|cancelPlan|reached)\(")

    def test_install_replay_drift(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            paths = {owner: root / (owner + ".smali") for owner, *_ in advance.TARGETS}

            def snapshot():
                return {owner: path.read_bytes() for owner, path in paths.items()}

            for eol in ("\n", "\r\n"):
                expected = {owner: self.files[owner].replace("\n", eol).encode() for owner in paths}
                for owner, _, _, _, hook in advance.TARGETS:
                    paths[owner].write_bytes(self.files[owner].replace(hook, "").replace("\n", eol).encode())
                for _ in range(2):
                    advance.patch_all(root)
                    self.assertEqual(snapshot(), expected)

            for owner, name, _, anchor, hook in advance.TARGETS:
                body = self.body(owner, name)
                for bad in (body.replace(hook, ""), body.replace(hook, hook + hook),
                            body.replace(hook, "").replace(anchor, anchor + hook, 1),
                            body.replace("    .registers ", "    .registers 2 # "),
                            body + "\n" + body):
                    with self.subTest(owner=owner, name=name):
                        paths[owner].write_bytes(self.files[owner].replace(body, bad).encode())
                        prior = snapshot()
                        with self.assertRaises(ValueError):
                            advance.patch_all(root)
                        self.assertEqual(snapshot(), prior)
                        paths[owner].write_bytes(expected[owner])


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("--smali", type=Path)
    parsed, rest = args.parse_known_args()
    SMALI = parsed.smali
    unittest.main(argv=[sys.argv[0]] + rest)
