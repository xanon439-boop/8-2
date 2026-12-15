"""Test land pressure bounds and replay the s20 patch on a saved s19 or s20 tree."""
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
import v399s20_balance as balance

SMALI = None

# Exercise the production helper with a small map and a counting stand-in for
# s14. Verify the two call sites separately against the complete method hashes.
HOST = r"""
package age.of.civilizations2.jakowski.lukasz;
import java.util.*;
class DivisionModel$Division {
    int province, men = 100, ferryCoast, supplyShortage;
    long staged180, stagingRoute180, retreatLanding;
    double planning = 30.0, stability = 100.0;
    boolean valid = true;
}
class DivisionCombat$Force {
    DivisionModel$Division d = new DivisionModel$Division();
    DivisionCombat$Force(int source) { d.province = source; }
}
class DivisionCombat$CombatEstimate {
    double aPressure = 10.0, dPressure;
}
class Province { boolean supplied = true; }
class FrontlineRules {
    static Province[] map = {new Province(), new Province(), new Province()};
    static Province province(int id) { return map[id]; }
}
class SupplyRules { static boolean isSupplied(Province p) { return p.supplied; } }
class LandingCombat { static boolean land(int id) { return id >= 0 && id < 3; } }
class AiWarfareConfig399s11 { static boolean landEnabled = true; static void ensureLoaded() {} }
class WarfareNavalConfig399s14 { static boolean landEnabled = true; static void ensureLoaded() {} }
class LandWarfare399s14 {
    static int calls;
    static double multiplier = 1.65;
    static double scaleDefenderOrgPressure(double value, boolean defender) {
        if (!defender) throw new AssertionError();
        calls++;
        return value * multiplier;
    }
}
class Army398t {
    static boolean usesPlan(DivisionCombat$Force f, int target) { return f.d.valid && target == 2; }
}
class CombatWidth {
    static int count = 2;
    static int directions(List<?> a, int target) { return count; }
}
class BattleAssessment {
    static boolean fighting(DivisionModel$Division d, boolean attack, int target) {
        return !attack && d.province == target && d.men > 0 && d.stability > 0;
    }
    static double org(DivisionModel$Division d) { return d.stability / 100.0; }
}

public class BalanceCases {
    static DivisionCombat$Force a = new DivisionCombat$Force(0);
    static DivisionCombat$Force b = new DivisionCombat$Force(1);
    static DivisionCombat$Force d = new DivisionCombat$Force(2);
    static List<DivisionCombat$Force> front = Arrays.asList(a,b);
    static List<DivisionCombat$Force> defense = new ArrayList<DivisionCombat$Force>(Arrays.asList(d));
    static void close(double expected, double result) {
        if (!(Math.abs(expected - result) < 1e-9)) throw new AssertionError(expected + " vs " + result);
    }
    static void check(double ratio, double expected) {
        DivisionCombat$CombatEstimate e = new DivisionCombat$CombatEstimate();
        e.dPressure = ratio * e.aPressure;
        int calls = LandWarfare399s14.calls;
        LandBalance399s20.adjust(e,front,defense,2);
        close(10.0 * (1.0 - expected), e.aPressure);
        close(10.0 * ratio, e.dPressure);
        assert LandWarfare399s14.calls == calls;
    }
    static void special() {
        assert !LandBalance399s20.aiEnabled(front,2);
        assert !LandBalance399s20.ordinary(front,2);
        check(0.8,0);
    }
    public static void main(String[] args) {
        assert LandBalance399s20.aiEnabled(front,2);
        assert LandBalance399s20.ordinary(front,2);
        close(0.81,LandBalance399s20.predicted(0.81,false));
        close(1.3365,LandBalance399s20.predicted(0.81,true));
        LandWarfare399s14.multiplier = 1.25;
        close(1.0125,LandBalance399s20.predicted(0.81,true));
        assert LandWarfare399s14.calls == 2;
        AiWarfareConfig399s11.landEnabled = false;
        assert !LandBalance399s20.aiEnabled(front,2) && LandBalance399s20.ordinary(front,2);
        AiWarfareConfig399s11.landEnabled = true;
        WarfareNavalConfig399s14.landEnabled = false;
        special();
        WarfareNavalConfig399s14.landEnabled = true;
        for (double ratio : new double[]{0.1,0.45,1.15,3.0}) check(ratio,0);
        for (double ratio : new double[]{0.65,0.81,0.85}) check(ratio,0.09);
        check(0.55,0.045);
        check(1.0,0.045);
        a.d.stability = b.d.stability = 60;
        check(0.8,0);
        a.d.stability = b.d.stability = 72.5;
        check(0.8,0.045);
        a.d.stability = b.d.stability = 100;
        b.d.planning = 1000;
        check(0.8,0.09);
        b.d.planning = 30;
        b.d.valid = false;
        b.d.men = 300;
        check(0.8,0.045);
        b.d.men = 100;
        a.d.planning = 0;
        check(0.8,0.03);
        CombatWidth.count = 1;
        check(0.8,0);
        a.d.planning = 30;
        b.d.valid = true;
        check(0.8,0.06);
        CombatWidth.count = 2;
        b.d.province = 0;
        check(0.8,0.06);
        b.d.province = 3;
        special();
        b.d.province = 1;
        a.d.ferryCoast = 1;
        special();
        a.d.ferryCoast = 0;
        b.d.staged180 = 1;
        special();
        b.d.staged180 = 0;
        b.d.supplyShortage = 1;
        check(0.8,0);
        b.d.supplyShortage = 0;
        FrontlineRules.map[1].supplied = false;
        check(0.8,0);
        FrontlineRules.map[1].supplied = true;
        d.d.men = 0;
        check(0.8,0);
        defense.clear();
        check(0.8,0);
        assert !LandBalance399s20.ordinary(front,3);
    }
}
"""


class Pressure(unittest.TestCase):
    def test_bounds_and_exclusions(self):
        helper = ROOT / "src/v399s20-gameplay/LandBalance399s20.java"
        self.assertNotRegex(helper.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        with tempfile.TemporaryDirectory() as tmp:
            host = Path(tmp) / "BalanceCases.java"
            host.write_text(HOST, encoding="utf-8")
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8", "-d", tmp,
                            helper, host], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp,
                            balance.PKG.replace("/", ".") + ".BalanceCases"], check=True)


class Hooks(unittest.TestCase):
    def setUp(self):
        if SMALI is None:
            self.skipTest("pass --smali for engine patch replay")
        folder = SMALI / balance.PKG
        if not folder.is_dir():
            folder = SMALI
        self.before, self.after = {}, {}
        installed = set()
        for owner, (_, _, edits) in balance.TARGETS.items():
            text = (folder / (owner + ".smali")).read_text(encoding="utf-8")
            installed.add(balance.HOOK in text)
            updated = balance.patch(owner, text)
            original = updated
            for old, new in edits:
                original = original.replace(new, old, 1)
            self.before[owner], self.after[owner] = original, updated
            self.assertEqual(balance.patch(owner, original), updated)
            self.assertEqual(balance.patch(owner, updated), updated)
        self.assertEqual(len(installed), 1)

    def body(self, owner):
        signature = balance.TARGETS[owner][0]
        return self.after[owner].split(" " + signature + "\n", 1)[1].split(".end method")[0]

    def test_fronts_and_multiplier(self):
        combat = self.after["DivisionCombat"]
        self.assertEqual(combat.count(balance.HOOK + "adjust("), 1)
        self.assertNotIn(balance.HOOK + "predicted(", combat)
        self.assertEqual(combat.count("LandWarfare399s14;->scaleCurrentOrgPressure(D)D"), 1)
        for owner in ("DivisionAi", "CombatPreview399q"):
            body = self.body(owner)
            self.assertEqual(body.count(balance.HOOK + "predicted(DZ)D"), 1)
            self.assertLess(body.index("->dPressure:D"), body.index(balance.HOOK + "predicted("))
            self.assertLess(body.index(balance.HOOK + "predicted("), body.index("DivisionTactics;->shock("))
        ai = self.body("DivisionAi")
        for site in ("CombatWidth;->battleWidth(", "BattleLineRepair;->fit(",
                     "BattleLineRepair;->defending(", balance.WIDTH, "Math;->sqrt(D)D"):
            self.assertEqual(ai.count(site), 1)
        self.assertIn("move-object v7, v10", ai)
        self.assertIn("invoke-static {v7}, " + balance.P + "DivisionCombat;->count(", ai)
        self.assertEqual(ai.count("DivisionAi;->green("), 2)

    def test_drift_and_partial_hooks(self):
        for owner, (signature, _, edits) in balance.TARGETS.items():
            old, new = edits[0]
            for bad in (self.before[owner].replace(signature, signature + "X"),
                        self.after[owner].replace(new, new + "\n" + new, 1),
                        self.after[owner].replace(new, new.replace("invoke-static", "invoke-virtual"), 1),
                        self.before[owner] + "\n" + new):
                with self.assertRaises(ValueError):
                    balance.patch(owner, bad)
            if len(edits) > 1:
                with self.assertRaises(ValueError):
                    balance.patch(owner, self.after[owner].replace(new, old, 1))

    def test_staging_and_no_write_replay(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / balance.PKG
            root.mkdir(parents=True)
            files = {name: root / (name + ".smali") for name in self.before}
            for name, path in files.items():
                path.write_bytes(self.before[name].replace("\n", "\r\n").encode())
            last = files["CombatPreview399q"]
            clean = last.read_bytes()
            for malformed in (self.after["CombatPreview399q"].encode(),
                              clean.replace(b".registers 15", b".registers 16")):
                last.write_bytes(malformed)
                with patch.object(Path, "write_bytes", side_effect=AssertionError("premature write")):
                    with self.assertRaises(ValueError):
                        balance.patch_all(Path(tmp))
            last.write_bytes(clean)
            balance.patch_all(Path(tmp))
            for name, path in files.items():
                self.assertEqual(path.read_bytes(), self.after[name].replace("\n", "\r\n").encode())
            with patch.object(Path, "write_bytes", side_effect=AssertionError("non-idempotent replay")):
                balance.patch_all(Path(tmp))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    args, rest = parser.parse_known_args()
    SMALI = args.smali
    unittest.main(argv=[sys.argv[0]] + rest)
