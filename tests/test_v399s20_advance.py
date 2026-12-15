"""Player land advance policy and the unmodified v19 order paths it feeds."""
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
import v399s20_advance as advance

SMALI = None
JAVA = ROOT / "src/v399s20-gameplay/PlayerAdvance399s20.java"

PROBE = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;

class BattlePlans$Plan {
    long id = 7, marshalGroup389, armySlot = 3;
    boolean enabled = true, aiLanding, marine, fallback;
    int stance;
    List<Long> units = new ArrayList<>(Arrays.asList(1L));
    List<Integer> front = new ArrayList<>(Arrays.asList(10));
    List<Integer> goals = new ArrayList<>(Arrays.asList(20));
    Map<Long,Integer> relief = new HashMap<>();
    Set<Long> pausedUnits = new HashSet<>();
}
class DivisionModel$State {
    List<DivisionModel$Division> divisions = new ArrayList<>();
    List<BattlePlans$Plan> battlePlans = new ArrayList<>();
    List<DivisionModel$Order> orders = new ArrayList<>();
}
class DivisionModel$Order {
    long id, planSource;
    int from, to;
    List<Long> divisions = new ArrayList<>();
}
class DivisionModel {
    static int denied, pending;
    static DivisionModel$Division find(DivisionModel$State state, long id) {
        for (DivisionModel$Division d : state.divisions) if (d.id == id) return d;
        throw new AssertionError();
    }
    static DivisionModel$Order order(DivisionModel$State s, List<Long> ids, int to, DivisionRuntime$World w) {
        if (to == denied) throw new IllegalArgumentException();
        DivisionModel$Order o = new DivisionModel$Order();
        o.id = 100 + s.orders.size(); o.to = to; o.divisions.addAll(ids);
        for (Long id : ids) {
            DivisionModel$Division d = find(s,id);
            assert !d.moving;
            o.from = d.province; d.moving = true;
        }
        s.orders.add(o); pending++;
        return o;
    }
    static void cancelOrder(DivisionModel$State s, long id, DivisionRuntime$World w) {
        for (DivisionModel$Order o : s.orders) {
            if (o.id != id) continue;
            for (Long d : o.divisions) find(s,d).moving = false;
            s.orders.remove(o); pending--;
            return;
        }
        throw new AssertionError();
    }
}
class FrontPreparation399q {
    static void stamp(int c, DivisionModel$Order order) { order.planSource = Probe.p.id; }
}
class AiEncirclement {
    static boolean flanksClear(int civ, int from, int target) { return false; }
}
class LandMarch {
    static boolean landStep(DivisionRuntime$World w, int from, int to) {
        return BattlePlans.openLandEdge399q(1,from,to);
    }
}
class Land397l {
    static boolean fit(DivisionModel$Division d) { return d.men > 0; }
}
class DivisionModel$Division {
    int province, men = 10000, supplyShortage, ferryCoast, readyProvince398t = 10;
    long id, readyPlan398t = 7, staged180, stagingRoute180, retreatLanding;
    double planning = 30;
    boolean moving, busy;
    DivisionModel$Division(long id, int cell) { this.id = id; this.province = cell; }
}
class DivisionCombat$Force {
    int c;
    DivisionModel$Division d;
    DivisionCombat$Force(int c, DivisionModel$Division d) { this.c = c; this.d = d; }
}
class DivisionAi {
    static double odds;
    static double organizationRatio(int c, List<?> group, int target) { return odds; }
}
class Game_Calendar { static int TURN_ID = 42; }
class DivisionRuntime {
    static DivisionModel$State state(int c) { return Probe.s; }
}
class DivisionRuntime$World { DivisionRuntime$World(int c) { assert c == 1; } }
class PlanOrders { static BattlePlans$Plan issuing398u() { return Probe.p; } }
class WarfareNavalConfig399s14 {
    static boolean landEnabled;
    static void ensureLoaded() {}
}
class ArmyTransit {
    static boolean mission;
    static boolean onMission() { return mission; }
}
class Advance397t {
    static boolean priority(int c, BattlePlans$Plan p, boolean ai) {
        return !ai && c == 1 && p.armySlot > 0 && p.enabled && !p.marine && !p.fallback
                && !p.goals.isEmpty() && CFG.game.war;
    }
    static double odds(int stance) { return stance == 1 ? 1.35 : stance == 2 ? 0.8 : 1.0; }
}
class Province {
    int owner, men;
    int[] neighbors;
    Province(int owner, int men, int... neighbors) {
        this.owner = owner; this.men = men; this.neighbors = neighbors;
    }
    int getCivID() { return owner; }
    int getCivID(int i) { return owner; }
    int getCivsSize() { return 1; }
    int getArmy(int i) { return men; }
    int getNeighboringProvincesSize() { return neighbors.length; }
    int getNeighboringProvinces(int i) { return neighbors[i]; }
}
class Game {
    boolean war = true;
    boolean getCivsAtWar(int c, int o) { return war && o == 2; }
}
class CFG { static Game game = new Game(); }
class ArmyIndex371 {
    static List<?> candidates(DivisionModel$State s, int cell) { return s.divisions; }
}
class ArmyStrategy {
    static boolean hostile(int c, Province n) { return n != null && CFG.game.getCivsAtWar(c, n.owner); }
}
class FrontlineRules {
    static boolean valid(int o) { return o > 0 && o <= 2; }
    static Province province(int cell) { return Probe.map[cell]; }
    static boolean enemyAt(Province n, int c) { return ArmyStrategy.hostile(c,n) && n.men > 0; }
    static boolean safe(int c, int cell) { return province(cell).owner == c; }
}
class BattlePlans {
    static int blocked, border;
    static boolean border(int c, int from, int ignored) { return from == border; }
    static boolean issue(int civ, int from, int to, List<Long> ids) {
        if (to == DivisionModel.denied) return false;
        DivisionModel$Order order = DivisionModel.order(Probe.s, ids, to, new DivisionRuntime$World(civ));
        FrontPreparation399q.stamp(civ, order);
        return true;
    }
    static boolean openLandEdge399q(int c, int from, int to) { return blocked != from && blocked != to; }
    static boolean ready(int c, DivisionModel$Division d, boolean full) {
        assert full;
        return !d.busy && !d.moving && d.supplyShortage == 0;
    }
}
class Pace399s20 {
    static int calls;
    static boolean allow(int c, int from, int to, List<Long> ids) {
        assert c == 1 && from == 10 && ids.size() == 1 && ids.get(0) == 1L;
        calls++;
        return to != 20;
    }
}
class MobileReserve {
    static int blocked;
    static boolean canMarch(List<DivisionModel$Division> ds, DivisionRuntime$World w, int from, int to) {
        if (from == blocked) return false;
        for (DivisionModel$Division d : ds) assert d.province == from && !d.moving;
        return ds.size() <= 1;
    }
}
class Probe {
    static BattlePlans$Plan p;
    static DivisionModel$State s;
    static DivisionModel$Division unit, guard;
    static Province[] map = new Province[50];
    static Map<Integer,Integer> posts;
    static Map<Integer,List<Long>> wave;
    static void reset() {
        CFG.game.war = WarfareNavalConfig399s14.landEnabled = true;
        ArmyTransit.mission = false; BattlePlans.blocked = Pace399s20.calls = 0;
        MobileReserve.blocked = DivisionModel.denied = DivisionModel.pending = BattlePlans.border = 0;
        p = new BattlePlans$Plan(); s = new DivisionModel$State(); p.units.add(2L);
        s.battlePlans.add(p);
        s.divisions.add(unit = new DivisionModel$Division(1L,10));
        s.divisions.add(guard = new DivisionModel$Division(2L,40));
        map[10] = new Province(1,10000,20,30,31,40);
        map[20] = new Province(2,10000,10,11,12);
        map[30] = new Province(2,1000,10);
        map[31] = new Province(2,0,10);
        map[40] = new Province(1,10000,10,11);
        posts = new HashMap<>(); wave = new HashMap<>();
        posts.put(10,1); posts.put(40,1);
    }
    static boolean covered() { return PlayerAdvance399s20.covered(1,unit,20,posts,wave); }

    static void flank() {
        reset();
        assert covered();
        List<DivisionCombat$Force> group = new ArrayList<>();
        assert PlayerAdvance399s20.needed(1,unit,20,posts,group);
        group.add(new DivisionCombat$Force(1,new DivisionModel$Division(7L,10)));
        DivisionAi.odds = 1.0;
        assert !PlayerAdvance399s20.needed(1,unit,20,posts,group);
        p.stance = 1;
        assert PlayerAdvance399s20.needed(1,unit,20,posts,group);
        p.stance = 2; DivisionAi.odds = 0.8;
        assert !PlayerAdvance399s20.needed(1,unit,20,posts,group);
        for (int i = 0; i < 23; i++) {
            reset();
            switch (i) {
                case 0: unit.planning = 0; break;
                case 1: unit.readyPlan398t++; break;
                case 2: unit.readyProvince398t++; break;
                case 3: unit.supplyShortage++; break;
                case 4: guard.men = 1000; break;
                case 5: guard.moving = true; break;
                case 6: guard.busy = true; break;
                case 7: guard.supplyShortage = 1; break;
                case 8: s.divisions.remove(guard); break;
                case 9: map[31].men = 9000; break;
                case 10: map[40].owner = 2; break;
                case 11: BattlePlans.blocked = 40; break;
                case 12: p.front.add(40); break;
                case 13: p.relief.put(2L,10); break;
                case 14: p.pausedUnits.add(2L); break;
                case 15: guard.staged180 = 1L; break;
                case 16: unit.ferryCoast = 40; break;
                case 17: posts.put(40,0); break;
                case 18: p.units.remove(2L); break;
                case 19: MobileReserve.blocked = 40; break;
                case 20: BattlePlans.border = 40; break;
                case 21: s.orders.add(new DivisionModel$Order()); s.orders.get(0).divisions.add(2L); break;
                case 22: s.orders.add(new DivisionModel$Order()); s.orders.get(0).from = 40;
                         s.orders.get(0).to = 10; break;
            }
            assert !covered() : i;
        }
    }

    static void commitments() {
        reset();
        posts.put(11,1);
        wave.put(11,Arrays.asList(3L));
        assert !covered();
        posts.put(11,2);
        assert covered();
        posts.put(11,1); posts.put(40,2);
        assert !covered();
        p.units.add(4L); s.divisions.add(new DivisionModel$Division(4L,40));
        assert covered();
        BattlePlans$Plan second = new BattlePlans$Plan();
        second.units.add(4L); s.battlePlans.add(second);
        assert !covered();
        List<DivisionCombat$Force> forces = Arrays.asList(new DivisionCombat$Force(1,unit));
        DivisionAi.odds = 1.5;
        assert !PlayerAdvance399s20.jointEnough(1,20,forces,wave);
        wave.put(12,Arrays.asList(4L));
        assert PlayerAdvance399s20.jointEnough(1,20,forces,wave);
        DivisionAi.odds = 0.7;
        assert !PlayerAdvance399s20.jointEnough(1,20,forces,wave);
        assert s.orders.isEmpty() && DivisionModel.pending == 0 && !guard.moving;
    }

    static void transactions() {
        List<Long> ids = Arrays.asList(1L);
        for (int denied : new int[]{10,20,0}) {
            reset();
            DivisionModel$Order manual = new DivisionModel$Order();
            s.orders.add(manual);
            DivisionModel.denied = denied;
            assert PlayerAdvance399s20.paired(1,10,20,ids,posts) == (denied == 0);
            assert s.orders.get(0) == manual;
            if (denied == 0) {
                assert s.orders.size() == 3 && s.orders.get(1).to == 10 && s.orders.get(2).to == 20;
                assert s.orders.get(1).planSource == p.id && guard.moving && unit.moving;
            } else {
                assert s.orders.size() == 1 && !guard.moving && !unit.moving && DivisionModel.pending == 0;
            }
        }

        for (int denied : new int[]{11,0}) {
            reset();
            DivisionRuntime$World world = new DivisionRuntime$World(1);
            p.units.add(3L); p.units.add(4L); p.front.add(11);
            DivisionModel$Division wing = new DivisionModel$Division(3L,11);
            wing.readyProvince398t = 11;
            DivisionModel$Division backup = new DivisionModel$Division(4L,41);
            s.divisions.add(wing); s.divisions.add(backup);
            posts.put(11,1); posts.put(41,1);
            map[11] = new Province(1,10000,20,30,41); map[41] = new Province(1,10000,11);
            List<DivisionModel$Order> attacks = Arrays.asList(
                DivisionModel.order(s,ids,20,world), DivisionModel.order(s,Arrays.asList(3L),20,world));
            DivisionModel.denied = denied;
            try {
                PlayerAdvance399s20.secure(1,20,posts,attacks,world);
                assert denied == 0;
                assert s.orders.size() == 4 && guard.moving && backup.moving;
                assert s.orders.get(2).to == 10 && s.orders.get(3).to == 11;
            } catch (IllegalArgumentException refused) {
                assert denied == 11 && s.orders.equals(attacks) && !guard.moving && !backup.moving;
                // Native coordinated's catch still owns both original attacks.
                for (DivisionModel$Order o : attacks) DivisionModel.cancelOrder(s,o.id,world);
                assert s.orders.isEmpty() && !unit.moving && !wing.moving && DivisionModel.pending == 0;
            }
        }
    }

    static void orders() {
        reset();
        List<DivisionCombat$Force> batch = new ArrayList<>();
        batch.add(new DivisionCombat$Force(2,new DivisionModel$Division(3L,10)));
        batch.add(new DivisionCombat$Force(1,new DivisionModel$Division(4L,11)));
        DivisionModel$Division moving = new DivisionModel$Division(5L,10);
        moving.moving = true; batch.add(new DivisionCombat$Force(1,moving));
        assert PlayerAdvance399s20.canMarch(1,unit,20,batch);
        batch.add(new DivisionCombat$Force(1,new DivisionModel$Division(6L,10)));
        assert !PlayerAdvance399s20.canMarch(1,unit,20,batch);
        assert batch.size() == 4 && s.orders.isEmpty() && !unit.moving;
        List<Long> ids = Arrays.asList(1L);
        assert PlayerAdvance399s20.route(1,10,20,ids) < 0;
        assert PlayerAdvance399s20.route(1,10,21,ids) == 0;
        assert Pace399s20.calls == 2;
        ids = Collections.emptyList();
        p.front.add(11);
        assert PlayerAdvance399s20.route(1,10,20,ids) < 0;
        p.front.add(12);
        assert PlayerAdvance399s20.route(1,10,20,ids) > 0;
        BattlePlans.blocked = 12;
        assert PlayerAdvance399s20.route(1,10,20,ids) < 0;
        BattlePlans.blocked = 0; map[20].men = 0;
        assert PlayerAdvance399s20.route(1,10,20,ids) < 0;
        assert Pace399s20.calls == 2;
    }

    static void exclusions() {
        for (int i = 0; i < 13; i++) {
            reset();
            p.front.addAll(Arrays.asList(11,12));
            int civ = 1;
            switch (i) {
                case 0: p.id = -1; break;
                case 1: p.marshalGroup389 = 1; break;
                case 2: p.aiLanding = true; break;
                case 3: p.marine = true; break;
                case 4: p.fallback = true; break;
                case 5: p.armySlot = 0; break;
                case 6: p.enabled = false; break;
                case 7: p.goals.clear(); break;
                case 8: CFG.game.war = false; break;
                case 9: civ = 2; break;
                case 10: p = null; break;
                case 11: ArmyTransit.mission = true; break;
                case 12: WarfareNavalConfig399s14.landEnabled = false; break;
            }
            assert !PlayerAdvance399s20.covered(civ,unit,20,posts,wave) : i;
            assert PlayerAdvance399s20.route(civ,10,20,Arrays.asList(1L)) == 0;
            assert PlayerAdvance399s20.route(civ,10,20,Collections.<Long>emptyList()) < 0;
            assert PlayerAdvance399s20.canMarch(civ,unit,20,Arrays.asList(new DivisionCombat$Force(1,unit)));
            assert Pace399s20.calls == 0;
        }
    }

    public static void main(String[] args) { flank(); commitments(); transactions(); orders(); exclusions(); }
}
"""


class Admission(unittest.TestCase):
    def test_java_policy(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        paths = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        paths.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        paths.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(paths)) or name

        with tempfile.TemporaryDirectory() as tmp:
            probe = Path(tmp) / "Probe.java"
            probe.write_text(PROBE, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-d", tmp, JAVA, probe], check=True)
            subprocess.run([tool("java"), "-ea", "-Xverify:all", "-cp", tmp,
                            advance.PKG.replace("/", ".") + ".Probe"], check=True)


class Hooks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if SMALI is None:
            raise unittest.SkipTest("provide --smali to check v19 or v20 hooks")
        root = SMALI / advance.PKG
        path = (root if root.is_dir() else SMALI) / "BattlePlans.smali"
        source = path.read_text(encoding="utf-8")
        with tempfile.TemporaryDirectory() as tmp:
            dest = Path(tmp) / path.name
            dest.write_bytes(source.encode())
            advance.patch_all(dest.parent)
            cls.updated = dest.read_text(encoding="utf-8")
        cls.original = cls.updated
        for items in advance.INSERTIONS.values():
            for _, hook, _ in items:
                cls.original = cls.original.replace(hook, "")

    def test_native_order_paths(self):
        single = advance._method(self.updated, "executeCore")
        joint = advance._method(self.updated, "coordinated")
        self.assertIn(".registers 36", single)
        self.assertIn(".registers 22", joint)

        def sequence(body, *items):
            pos = 0
            for item in items:
                pos = body.index(item, pos) + len(item)

        sequence(single, "->priority(", "->gather(", "->holdUnits(", "->reserveRelief(",
                 "->objectiveDistances(", "->odds(I)D", advance.ROUTE,
                 "->organizationRatio(", advance.PAIRED, "->issue(", ":goto_3f9\n    move-object", "->coordinated(")
        sequence(single, "->isBusy399c(", "->stable(", "->yellow(", "->supplied(",
                 advance.SINGLE_COVER, "->guard()", "->canJoin(", advance.SINGLE_MARCH,
                 "Ljava/lang/Long;->valueOf(", "invoke-interface {v15, v1}, Ljava/util/List;->add(")
        sequence(joint, "->organizationRatio(", ":try_start_46", advance.SECURE, ":try_end_52",
                 ":catch_cf", "->recordOrder(", "->order(", "->stamp(", "->cancelOrder(",
                 "->openLandEdge399q(", "->hasOrder(", "->coordReady(", advance.JOINT_COVER,
                 "->canJoin(", advance.JOINT_MARCH)
        self.assertEqual(self.updated.count(advance.HOOK), 8)
        self.assertEqual(advance._method(self.original, "coordReady"),
                         advance._method(self.updated, "coordReady"))

    def test_install_replay(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            dest = root / advance.PKG / "BattlePlans.smali"
            dest.parent.mkdir(parents=True)
            for eol in ("\n", "\r\n"):
                dest.write_bytes(self.original.replace("\n", eol).encode())
                advance.patch_all(root)
                self.assertEqual(dest.read_bytes(), self.updated.replace("\n", eol).encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("replay wrote data")):
                    advance.patch_all(root)
                    advance.patch_all(dest.parent)

    def test_drift(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            dest = root / "BattlePlans.smali"

            def reject(source):
                dest.write_bytes(source.encode())
                with self.assertRaises(ValueError):
                    advance.patch_all(root)
                self.assertEqual(dest.read_bytes(), source.encode())

            reject(self.original + "\n" + advance.ROUTE)
            reject(self.updated.replace(".class final", ".class public final", 1))
            for method, items in advance.INSERTIONS.items():
                body = advance._method(self.original, method)
                reject(self.original.replace(body, body.replace(".registers", ".locals")))
                reject(self.original + "\n" + body)
                reject(self.updated.replace(advance._method(self.updated, method), body))
                for left, hook, right in items:
                    reject(self.updated.replace(hook, ""))
                    reject(self.updated.replace(hook, hook + hook))
                    reject(self.updated.replace(left + hook + right, hook + left + right))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
