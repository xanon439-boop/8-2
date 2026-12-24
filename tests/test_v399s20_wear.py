"""Exercise the daily charge. Optionally replay --smali and the s19 --whole-jar."""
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
import v399s20_wear as wear

SMALI = API = WHOLE = LIB = None
JAVA = ROOT / "src/v399s20-gameplay/CombatWear399s20.java"

HOST = """
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
import java.lang.reflect.*;

class LandingCombat { static boolean land(int cell) { return cell == 1; } }
class WarfareNavalConfig399s14 {
    static boolean landEnabled = true;
    static void ensureLoaded() {}
}
"""

UNIT = """
class Daily398t { static ThreadLocal<Daily398t$Battle> current = new ThreadLocal<>(); }
class CommanderLedger399s15 {
    static int legacy;
    static long men;
    static double heavy;
    static void recordLandCasualties(int civ, DivisionCombat$Force f) { legacy++; }
    static void recordLandCasualties(int civ, int enemy, int count, double loss, boolean armor) {
        assert civ == 1 && enemy == -1;
        men += count;
        if (armor) heavy += loss;
    }
}
class DivisionModel$Template {
    double armorShare() { return .2; }
    double share(int id) { assert id == 2; return .3; }
}
class Daily398t$Hit { boolean landing; }
class Daily398t$Battle { Daily398t$Hit atk = new Daily398t$Hit(); int days = 1, cell = 1; }
class DivisionModel$Division {
    DivisionModel$Template template = new DivisionModel$Template();
    int men = 9900;
    double stability = 100, gear, equipmentMark;
    double[] equipment = {990, 0, .01, 20, 50, 33};
    double[] rifles350 = {200, 0, 100, 500, 200};
    double cap() { return gear / 20; }
}
class DivisionCombat$Force {
    int c = 1, lost = 100;
    double initialGear = 1100;
    DivisionModel$Division d = new DivisionModel$Division();
}
class RifleLots {
    static double total(double[] data) {
        double sum = 0;
        for (double x : data) sum += x;
        return sum;
    }
    static double[] fit(double[] data, double target, int base) {
        double factor = target / total(data);
        for (int i = 0; i < data.length; i++) data[i] *= factor;
        return data;
    }
}
class Equipment {
    static final int SUPPLY = 5;
    static int syncs;
    static void sync(DivisionModel$Division d) { syncs++; }
    static void commit(DivisionModel$Division d) { d.gear = d.equipmentMark = RifleLots.total(d.equipment); }
}
class Probe {
    public static void main(String[] args) {
        Daily398t$Battle b = new Daily398t$Battle();
        DivisionCombat$Force a = new DivisionCombat$Force(), d = new DivisionCombat$Force();
        DivisionCombat$Force alias = new DivisionCombat$Force(), dead = new DivisionCombat$Force();
        alias.d = a.d;
        dead.d.men = 0;
        d.d.rifles350 = null;
        d.d.stability = 0;
        List<DivisionCombat$Force> front = Arrays.asList(a, alias, dead), defense = Arrays.asList(d, alias);
        double[] original = a.d.equipment.clone();
        CombatWear399s20.casualties(1, a);
        Daily398t.current.set(b);
        b.atk.landing = true;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.wear(b, front, defense);
        b.atk.landing = false;
        b.cell = 0;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.wear(b, front, defense);
        b.cell = 1;
        WarfareNavalConfig399s14.landEnabled = false;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.wear(b, front, defense);
        WarfareNavalConfig399s14.landEnabled = true;
        CombatWear399s20.wear(b, front, Collections.emptyList());
        CombatWear399s20.wear(b, Collections.emptyList(), defense);
        assert Equipment.syncs == 0 && CommanderLedger399s15.legacy == 4;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.casualties(1, dead);
        assert CommanderLedger399s15.men == 200 && CommanderLedger399s15.heavy == 0;
        CombatWear399s20.wear(b, front, defense);
        CombatWear399s20.wear(b, front, defense);
        assert Equipment.syncs == 2;
        assert Math.abs(CommanderLedger399s15.heavy - (2200 - a.d.gear) * .5) < 1e-9;
        for (int i = 0; i < 6; i++) {
            assert Math.abs(a.d.equipment[i] - original[i] * (i == 5 ? 1 : .9665)) < 1e-10;
            assert Math.abs(d.d.equipment[i] - original[i] * (i == 5 ? 1 : .9865)) < 1e-10;
        }
        assert a.d.stability == a.d.cap() && d.d.stability == 0;
        assert a.d.gear == a.d.equipmentMark && a.d.gear == RifleLots.total(a.d.equipment);
        assert d.d.rifles350 == null && Math.abs(a.d.rifles350[3] - a.d.equipment[0] / 2) < 1e-10;
        assert a.lost == 100 && a.d.men == 9900;
        b.days = 2;
        a.lost = d.lost = 0;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.wear(b, front, defense);
        b.days = 3;
        a.lost = d.lost = Integer.MAX_VALUE;
        CombatWear399s20.casualties(1, a);
        CombatWear399s20.wear(b, front, defense);
        assert Math.abs(a.d.equipment[0] - 990 * .9665 * .978 * .95) < 1e-9;
        assert Math.abs(d.d.equipment[0] - 990 * .9865 * .9925 * .976) < 1e-9;
        assert Equipment.syncs == 6;
        assert Math.abs(CommanderLedger399s15.heavy - (2200 - a.d.gear) * .5) < 1e-9;
        assert CommanderLedger399s15.men == 200L + Integer.MAX_VALUE;
        assert a.initialGear == 1100 && a.lost == Integer.MAX_VALUE;
        assert Arrays.equals(dead.d.equipment, original);
    }
}
"""

# Compile with the generated api.jar, run the actual s19 battleLoss, equipment
# synchronization, readiness and replenish methods against a finite stock.
NATIVE = """
class Probe implements InvocationHandler {
    double stock;
    public Object invoke(Object proxy, Method m, Object[] args) {
        switch (m.getName()) {
            case "takeGear":
                double n = Math.min(stock, (Double)args[0]);
                stock -= n;
                return n;
            case "connected": case "supplied": return true;
            case "manpower": return 0L;
            case "reinforceLimit": return 0;
            default: throw new AssertionError(m);
        }
    }
    static DivisionModel$Division create(boolean mixed) {
        DivisionModel$Division d = new DivisionModel$Division();
        d.template = new DivisionModel$Template();
        for (int i = 0; i < 10; i++) d.template.line[i] = mixed ? i : 0;
        Arrays.fill(d.template.support, mixed);
        d.men = d.template.manpower();
        d.armorScale229 = true;
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.stability = d.cap();
        return d;
    }
    static void day(Daily398t$Battle b, DivisionCombat$Force a, DivisionCombat$Force d) {
        for (DivisionCombat$Force f : Arrays.asList(a,d)) {
            f.lost = DivisionModel.battleLoss(f.d, f.d.men / 100, 0, 0, 1);
        }
        CombatWear399s20.wear(b, Arrays.asList(a), Arrays.asList(d));
    }
    public static void main(String[] args) {
        DivisionModel$Division a = create(false), d = create(false);
        a.rifles350 = new double[]{400,0,600,0,0};
        d.equipment = null; // legacy save with only aggregate gear
        for (int round = 1; round <= 3; round++) {
            Daily398t$Battle b = new Daily398t$Battle();
            b.cell = 1;
            b.atk = new Daily398t$Hit(1,2,3,1,1,1,1,false);
            DivisionCombat$Force fa = new DivisionCombat$Force(1,a);
            DivisionCombat$Force fd = new DivisionCombat$Force(2,d);
            for (b.days = 1; b.days <= 3; b.days++) {
                day(b,fa,fd);
                assert Math.abs(a.gear - RifleLots.total(a.rifles350)) < 1e-8;
                assert d.rifles350 == null && d.gear == d.equipmentMark;
                assert a.stability <= a.cap() && d.stability <= d.cap();
                if (b.days == 1 && round == 1) assert Math.abs(a.gear - 956.835) < 1e-8;
            }
            assert fa.initialGear - a.gear > fd.initialGear - d.gear;
            System.out.printf(Locale.ROOT, "Round %d equipped %.4f / %.4f%n", round,a.equipped(),d.equipped());
        }
        assert a.equipped() < .75 && d.equipped() > .87;
        Probe stores = new Probe();
        DivisionModel$Resources r = (DivisionModel$Resources) Proxy.newProxyInstance(
            Probe.class.getClassLoader(), new Class[]{DivisionModel$Resources.class}, stores);
        double low = a.gear;
        Equipment.replenish(a,r);
        assert low == a.gear;
        stores.stock = 1000;
        Equipment.replenish(a,r);
        assert a.gear > low && a.equipped() < 1;
        Equipment.replenish(a,r);
        assert Math.abs(a.equipped() - 1) < 1e-8;
        assert Math.abs(1000 - stores.stock - (a.gear - low)) < 1e-8;
        System.out.printf(Locale.ROOT, "Stock used %.3f%n", 1000 - stores.stock);
        Daily398t$Battle b = new Daily398t$Battle();
        b.cell = b.days = 1;
        b.atk = new Daily398t$Hit(1,2,3,1,1,1,1,false);
        DivisionModel$Division mix = create(true);
        double[] before = mix.equipment.clone();
        CombatWear399s20.wear(b, Arrays.asList(new DivisionCombat$Force(1,mix)),
                              Arrays.asList(new DivisionCombat$Force(2,d)));
        Equipment.sync(mix);
        for (int i = 0; i < 5; i++) {
            assert before[i] > 0 && Math.abs(before[i] * .978 - mix.equipment[i]) < 1e-8;
        }
    }
}
"""


def run_probe(code, compile_path=None, runtime=()):
    bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
    bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
    bins.append(os.environ["PATH"])

    def tool(name):
        return shutil.which(name, path=os.pathsep.join(bins)) or name

    with tempfile.TemporaryDirectory() as tmp:
        fixture = Path(tmp) / "Probe.java"
        fixture.write_text(HOST + code, encoding="utf-8")
        subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8", "-cp",
                        compile_path or tmp, "-d", tmp, JAVA, fixture], check=True)
        subprocess.run([tool("java"), "-ea", "-cp", os.pathsep.join([tmp, *map(str, runtime)]),
                        wear.PKG.replace("/", ".") + ".Probe"], check=True)


class Wear(unittest.TestCase):
    def test_daily(self):
        self.assertNotRegex(JAVA.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        run_probe(UNIT)

    def test_real_ledger(self):
        if not WHOLE:
            self.skipTest("pass --api and --whole-jar to run the s19 equipment ledger")
        run_probe(NATIVE, API, [WHOLE, LIB / "*"] if LIB else [WHOLE])

    def test_hook(self):
        if not SMALI:
            self.skipTest("pass --smali to replay the daily hook")
        source = SMALI / wear.PKG if (SMALI / wear.PKG).is_dir() else SMALI
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / wear.PKG
            root.mkdir(parents=True)
            before, after = {}, {}
            for name, _, _, old, new in wear.TARGETS:
                path = root / (name + ".smali")
                data = (source / path.name).read_text(encoding="utf-8")
                before[path] = data.replace(new, old)
                after[path] = before[path].replace(old, new)
                self.assertEqual(before[path].count(old), 1)
                self.assertEqual(after[path].count(new), 1)
                self.assertIn(data, (before[path], after[path]))
                path.write_bytes(before[path].encode())
            wear.patch_all(Path(tmp))
            for path in after:
                self.assertEqual(path.read_bytes(), after[path].encode())
            with patch.object(Path, "write_bytes", side_effect=AssertionError("repeated write")):
                wear.patch_all(root)

            def reject(path, data):
                path.write_bytes(data.encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("partial write")):
                    with self.assertRaises(ValueError):
                        wear.patch_all(root)
                self.assertEqual(path.read_bytes(), data.encode())
                path.write_bytes(after[path].encode())

            for name, _, _, old, new in wear.TARGETS:
                path = root / (name + ".smali")
                reject(path, before[path])
                reject(path, after[path] + new)
                reject(path, after[path].replace(new, new * 2))
                reject(path, after[path].replace(new, new.replace("v0,", "v1,")))
                reject(path, after[path].replace(new, "    nop\n" + new))
            daily = root / "Daily398t.smali"
            reject(daily, after[daily].replace(wear.ANCHOR + wear.HOOK, wear.HOOK + wear.ANCHOR))
            reject(daily, before[daily].replace(".registers 30", ".registers 29"))
            daily.write_bytes(before[daily].encode())
            combat = root / "DivisionCombat.smali"
            reject(combat, before[combat].replace(".registers 33", ".registers 32"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    for option in ("smali", "api", "whole-jar", "lib"):
        parser.add_argument("--" + option, type=Path)
    args, rest = parser.parse_known_args()
    SMALI, API, WHOLE, LIB = args.smali, args.api, args.whole_jar, args.lib
    if WHOLE and not API:
        parser.error("--whole-jar requires --api")
    unittest.main(argv=[sys.argv[0]] + rest)
