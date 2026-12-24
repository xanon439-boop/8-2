"""Verify both stock hooks. Pass --smali for the build tree and --jar plus
--gdx to run the orders and replenishment from the translated s20 DEX.
"""
import argparse
from hashlib import sha256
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
import v399s20_stock as stock

SMALI = JAR = GDX = None
JAVA = ROOT / "src/v399s20-gameplay/ArmyStock399s20.java"


class Hooks(unittest.TestCase):
    def test_source(self):
        source = JAVA.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?")
        self.assertNotRegex(source, r"Equipment\.(needs|forecast|take|issue|add|set|replenish)\(")
        self.assertNotIn("state.divisions", source)
        self.assertIn("synchronized (country)", source)

    def replay(self, originals):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp) / stock.PKG
            directory.mkdir(parents=True)
            paths = [directory / (row[0] + ".smali") for row in stock.TARGETS]
            patched = [src.replace(anchor, anchor + hook, 1)
                       for src, (_, _, _, anchor, hook) in zip(originals, stock.TARGETS)]

            def install(contents, newline="\n"):
                for path, data in zip(paths, contents):
                    path.write_bytes(data.replace("\n", newline).encode())

            for nl in ("\n", "\r\n"):
                install(originals, nl)
                stock.patch_all(Path(tmp))
                for path, expected in zip(paths, patched):
                    self.assertEqual(path.read_bytes(), expected.replace("\n", nl).encode())
                with patch.object(Path, "write_bytes", side_effect=AssertionError("second write")):
                    stock.patch_all(directory)

            for i, (_, signature, _, anchor, hook) in enumerate(stock.TARGETS):
                for content in (originals, patched):
                    source = content[i]
                    for drift in (source.replace(signature, signature + "X"),
                                  source.replace(".registers ", ".registers 1"),
                                  source.replace(anchor, ""),
                                  source.replace(anchor, anchor + hook),
                                  source + hook, source + source,
                                  originals[i].replace(anchor, hook + anchor)):
                        changed = content.copy()
                        changed[i] = drift
                        install(changed)
                        with self.assertRaises(ValueError), patch.object(
                                Path, "write_bytes", side_effect=AssertionError("partial write")):
                            stock.patch_all(directory)

    def test_parser(self):
        originals, targets = [], []
        for owner, signature, _, anchor, hook in stock.TARGETS:
            method = f".method static {signature}\n    .registers 14\n{anchor}    return v0\n.end method"
            originals.append(f".class final {stock.P}{owner};\n\n{method}\n")
            targets.append((owner, signature, sha256(method.encode()).hexdigest(), anchor, hook))
        with patch.object(stock, "TARGETS", targets):
            self.replay(originals)

    def test_tree(self):
        if SMALI is None:
            self.skipTest("pass --smali to replay real methods")
        root = SMALI / stock.PKG if (SMALI / stock.PKG).is_dir() else SMALI
        originals = []
        helper = root / "ArmyStock399s20.smali"
        for owner, _, _, anchor, hook in stock.TARGETS:
            source = (root / (owner + ".smali")).read_text(encoding="utf-8")
            if helper.exists():
                self.assertEqual(source.count(anchor + hook), 1)
                signature = hook.split("->", 1)[1].splitlines()[0]
                self.assertIn(".method public static " + signature, helper.read_text(encoding="utf-8"))
            originals.append(source.replace(anchor + hook, anchor))
        self.replay(originals)

    def test_orders(self):
        if JAR is None:
            self.skipTest("pass --jar and --gdx for the real s20 methods")
        self.assertIsNotNone(GDX)
        cp = os.pathsep.join(map(str, (JAR, GDX)))
        bins = [str(Path(os.environ["JAVA_HOME"]) / "bin")] if os.getenv("JAVA_HOME") else []
        bins.extend(str(p) for p in (ROOT.parent / "aoc2_tools").glob("jdk-*/bin"))
        bins.append(os.environ["PATH"])

        def tool(name):
            return shutil.which(name, path=os.pathsep.join(bins)) or name

        with tempfile.TemporaryDirectory() as tmp:
            source = Path(tmp) / "StockProbe.java"
            source.write_text(PROBE, encoding="utf-8")
            host = ROOT / "tests/v399s20/ai_host.java"
            subprocess.run([tool("javac"), "--release", "8", "-encoding", "UTF-8",
                            "-cp", cp, "-d", tmp, source, host], check=True)
            subprocess.run([tool("java"), "-ea", "-cp", tmp + os.pathsep + cp,
                            stock.PKG.replace("/", ".") + ".StockProbe"], check=True)


PROBE = """
package age.of.civilizations2.jakowski.lukasz;

import java.util.*;
import java.lang.reflect.*;

public class StockProbe {
    static DivisionModel.State s;
    static double[] stock;
    static DivisionModel.Division enemy;

    static void start() {
        Game g = CFG.game = new Game();
        DivisionRuntime.game = g;
        IndustryRules.indexedGame = g;
        SupplyRules.cap = 100000L;
        FuelLogistics.limit = 100000d;
        AiWarfareConfig399s11.reload();
        WarfareNavalConfig399s14.reload();
        s = DivisionRuntime.state(1);
        stock = Equipment.ensure(1).equipmentStock;
        Arrays.fill(stock, 0.0);
        new Province(10, 1, 20, 11, 12, 14);
        new Province(11, 1, 20, 10);
        new Province(12, 0, 10);
        new Province(14, 2, 10) { boolean getSeaProvince() { return true; } };
        new Province(20, 2, 10, 11);
        enemy = unit(20, false);
    }

    static DivisionModel.Division unit(int cell, boolean mixed) {
        Province p = CFG.game.getProvince(cell);
        DivisionModel.State state = DivisionRuntime.state(p.owner);
        DivisionModel.Division d = new DivisionModel.Division();
        d.id = state.next();
        d.province = cell;
        d.template = new DivisionModel.Template();
        for (int i = 0; i < 10; i++) d.template.line[i] = mixed ? i : 0;
        d.men = d.maximum();
        d.equipment = Equipment.recipe(d.template, d.men);
        Equipment.commit(d);
        d.supplies = 100.0;
        d.stability = d.cap();
        p.men += d.men;
        state.divisions.add(d);
        return d;
    }

    static boolean allowed(DivisionModel.Division d, int target) {
        try {
            ArmyStock399s20.guard(s, Arrays.asList(d), d.province, target, new DivisionRuntime.World(1));
            return true;
        } catch (IllegalArgumentException low) {
            return false;
        }
    }

    static boolean issue(DivisionModel.Division d) {
        return BattlePlans.issue(1, d.province, 20, Arrays.asList(d.id));
    }

    static boolean hold(DivisionCombat.Job job) {
        return Rules397k.hold(job, Collections.emptyList(),
                Arrays.asList(new DivisionCombat.Force(2, enemy)), 20);
    }

    static void equip(DivisionModel.Division d, int slot, double amount) {
        d.equipment[slot] = amount;
        Equipment.commit(d);
    }

    static void thresholds() throws Exception {
        start();
        DivisionModel.Division d = unit(10, false);
        assert d.equipment[0] == 1000;
        assert ArmyStock399s20.ready(d) && !ArmyStock399s20.ready(null);
        assert !DivisionRuntime.nativeSelection(1, 10, 20, d.men).isEmpty();
        assert !DivisionRuntime.order(10, 20, d.men, 1);
        assert !issue(d) && !d.moving && s.orders.isEmpty();
        stock[0] = 279.99;
        assert !issue(d);
        stock[0] = 280;
        assert issue(d) && d.moving && stock[0] == 280 && s.orders.size() == 1;
        DivisionModel.Order o = s.orders.get(0);
        DivisionCombat.Job job = new DivisionCombat.Job(1, o);
        stock[0] = 139.99;
        assert !hold(job) && o.battleDays397k == 0;
        stock[0] = 140;
        assert hold(job) && o.battleDays397k == 3;
        equip(d, 0, 700);
        stock[0] = 439.99;
        assert !hold(job);
        stock[0] = 440;
        assert hold(job) && stock[0] == 440;
        equip(d, 0, 699);
        stock[0] = 1000;
        assert !hold(job);
        Method finish = DivisionCombat.class.getDeclaredMethod("finishJob", DivisionCombat.Job.class);
        finish.setAccessible(true);
        finish.invoke(null, job);
        assert !d.moving && s.orders.isEmpty();
        equip(d, 0, 849);
        assert !ArmyStock399s20.ready(d) && !issue(d);
        equip(d, 0, 850);
        stock[0] = 429.99;
        assert ArmyStock399s20.ready(d) && !issue(d);
        stock[0] = 430;
        assert issue(d) && stock[0] == 430;
    }

    // Test native stock deductions with working logistics and no manpower changes.
    static void refill() {
        start();
        IndustryRules.Country country = Equipment.ensure(1);
        country.rifleLegacy350a = new double[]{1, 0, 0, 0, 0};
        country.rifleBase350 = 1;
        country.rifleStock350 = new double[5];
        DivisionModel.Division d = unit(10, false);
        equip(d, 0, 700);
        d.rifles350 = new double[]{0, 700, 0, 0, 0};
        Equipment.add(1, 0, 580);
        DivisionRuntime.World world = new DivisionRuntime.World(1);
        Equipment.replenish(d, world);
        assert d.equipment[0] == 825 && stock[0] == 455 && !issue(d);
        Equipment.replenish(d, world);
        assert d.equipment[0] == 950 && stock[0] == 330 && issue(d);
        assert stock[0] == 330 && country.rifleStock350[0] == 330;
        assert d.rifles350[0] == 250 && d.rifles350[1] == 700;
    }

    static void slots() {
        start();
        DivisionModel.Division d = unit(10, true);
        double[] full = Equipment.mainRecipe(d.template, d.men);
        int categories = 0;
        for (int i = 0; i < 5; i++) stock[i] = 0.28 * full[i];
        assert allowed(d, 20);
        for (int i = 0; i < 5; i++) {
            if (full[i] == 0) continue;
            categories++;
            stock[i] -= 0.01;
            assert ArmyStock399s20.ready(d) && !allowed(d, 20);
            stock[i] = 100000;
            equip(d, i, 0.84 * full[i]);
            assert !ArmyStock399s20.ready(d) && !allowed(d, 20);
            equip(d, i, full[i]);
        }
        assert categories == 4 && stock[5] == 0;
        Arrays.fill(d.template.support, true);
        d.men = d.maximum();
        d.equipment = Equipment.mainRecipe(d.template, d.men);
        Equipment.commit(d);
        assert Equipment.recipe(d.template, d.men)[4] > d.equipment[4];
        assert stock[4] == 0 && allowed(d, 20);
        DivisionModel.Division second = unit(10, false);
        equip(second, 0, 800);
        assert !BattlePlans.issue(1, 10, 20, Arrays.asList(d.id, second.id));
        assert !d.moving && !second.moving && s.orders.isEmpty();
        Arrays.fill(stock, 0);
        stock[0] = 280;
        second.equipment = null;
        second.gear = 1000;
        assert allowed(second, 20) && second.equipment[0] == 1000;
    }

    static void queued() {
        start();
        DivisionModel.Division first = unit(10, false), second = unit(11, false);
        stock[0] = 280;
        assert issue(first) && !issue(second);
        DivisionModel.Order o = s.orders.get(0);
        o.divisions.add(first.id);
        o.divisions.add(-42L);
        stock[0] = 560;
        assert allowed(second, 20);
        equip(first, 0, 900);
        assert !allowed(second, 20);
        stock[0] = 660;
        assert allowed(second, 20);
        stock[0] = 280;
        first.moving = false;
        assert allowed(second, 20);
        first.moving = true;
        first.province = 11;
        assert allowed(second, 20);
        first.province = 10;
        o.combatSuspended = true;
        assert allowed(second, 20);
        o.combatSuspended = false;
        o.to = 11;
        assert allowed(second, 20);
        o.to = 20;
        assert !allowed(second, 20);
        stock[0] = 660;
        assert issue(second);
        DivisionCombat.Job job = new DivisionCombat.Job(1, o);
        stock[0] = 379.99;
        assert !hold(job);
        stock[0] = 380;
        assert hold(job);
        DivisionModel.stop(s, o);
        assert !first.moving && second.moving;
        stock[0] = 140;
        assert hold(new DivisionCombat.Job(1, s.orders.get(0)));

        start();
        first = unit(10, true);
        second = unit(11, false);
        Arrays.fill(stock, 0, 5, 10000);
        assert issue(first);
        Arrays.fill(stock, 0);
        stock[0] = 0.28 * (1000 + first.equipment[0]);
        assert allowed(second, 20);
        stock[0] -= 0.01;
        assert !allowed(second, 20);
    }

    static void rollback() {
        start();
        DivisionModel.Division a = unit(10, false), b = unit(11, false);
        Map<Integer, Integer> stationed = new TreeMap<>();
        stationed.put(10, 2);
        stationed.put(11, 2);
        Set<Long> units = new HashSet<>(Arrays.asList(a.id, b.id));
        ArmyTransit.attempts = 0;
        stock[0] = 559;
        assert BattlePlans.coordinated(1, 20, stationed.keySet(), units, stationed, 0) == 0;
        assert ArmyTransit.attempts == 1 && s.orders.isEmpty() && !a.moving && !b.moving;
        assert stock[0] == 559 && stationed.get(10) == 2;
        stock[0] = 560;
        assert BattlePlans.coordinated(1, 20, stationed.keySet(), units, stationed, 0) == 2;
        assert stock[0] == 560 && s.orders.size() == 2;
    }

    static void priority() {
        start();
        DivisionModel.Division d = unit(10, false);
        DivisionModel.Recruit q = new DivisionModel.Recruit();
        q.template = d.template;
        q.id = s.next();
        q.paidMen398p = d.men;
        q.province = 10;
        s.recruits.add(q);
        stock[0] = 280;
        assert allowed(d, 20);
        Equipment.promote(1, 1);
        assert RecruitStock380a.claims(1, 0)[0] == 0;
        assert !issue(d) && stock[0] == 280;
        stock[0] = 1280;
        assert issue(d) && stock[0] == 1280;
        DivisionCombat.Job job = new DivisionCombat.Job(1, s.orders.get(0));
        stock[0] = 1139.99;
        assert !hold(job);
        stock[0] = 1140;
        assert hold(job) && stock[0] == 1140;

        start();
        d = unit(10, false);
        Equipment.promote(1, 2);
        Equipment.promote(1, 2);
        stock[0] = 100000;
        double reserved = stock[0] - RecruitStock380a.claims(1, 0)[0];
        assert reserved > 0;
        ArmyDesign398s.scans = 0;
        stock[0] = reserved + 279.99;
        assert !issue(d) && ArmyDesign398s.scans == 1;
        stock[0] = reserved + 280;
        assert issue(d) && ArmyDesign398s.scans == 2;
    }

    // None of these markers exempts an actual hostile land order.
    static void flags() {
        for (int flag = 0; flag < 9; flag++) {
            start();
            DivisionModel.Division d = unit(10, false);
            switch (flag) {
            case 0: d.exercising = true; break;
            case 1: d.retreatTurn = Game_Calendar.TURN_ID; break;
            case 2: d.ferryCoast = 10; break;
            case 3: d.retreatLanding = 1; break;
            case 4: d.staged180 = 1; break;
            case 5: d.stagingRoute180 = 1; break;
            case 6: d.marchTarget = 20; break;
            case 7: d.retreatPort = 10; break;
            case 8: d.rail398t = new int[]{1, 2}; break;
            }
            assert !issue(d) && !DivisionRuntime.order(10, 20, d.men, 1) : flag;
            enemy.stability = 0.1;
            AiFront399s19.prepareAttack(1, s.divisions);
            assert s.orders.isEmpty() && !d.moving : flag;
            stock[0] = 280;
            DivisionModel.Order order = DivisionModel.order(s, Arrays.asList(d.id), 20, new DivisionRuntime.World(1));
            stock[0] = 0;
            assert !hold(new DivisionCombat.Job(1, order)) : flag;
            stock[0] = 280;
            assert !allowed(unit(11, false), 20) : flag;
        }
    }

    @SuppressWarnings("unchecked")
    static void exclusions() throws Exception {
        start();
        DivisionModel.Division d = unit(10, false);
        assert !allowed(d, 20);
        assert allowed(d, 11) && allowed(d, 12) && allowed(d, 14);
        d.exercising = true;
        assert allowed(d, 11);
        d.exercising = false;
        d.retreatPort = 10;
        assert allowed(d, 11);
        d.retreatPort = 0;
        CFG.game.war = false;
        assert allowed(d, 20);
        CFG.game.war = true;
        AiWarfareConfig399s11.landEnabled = false;
        assert allowed(d, 20);
        AiWarfareConfig399s11.landEnabled = true;
        WarfareNavalConfig399s14.landEnabled = false;
        assert allowed(d, 20);
        WarfareNavalConfig399s14.landEnabled = true;
        Field field = PlanOrders.class.getDeclaredField("source");
        field.setAccessible(true);
        ThreadLocal<BattlePlans.Plan> source = (ThreadLocal<BattlePlans.Plan>) field.get(null);
        BattlePlans.Plan plan = new BattlePlans.Plan();
        source.set(plan);
        assert !allowed(d, 20);
        plan.id = 42;
        assert allowed(d, 20);
        source.remove();
        CFG.game.player = true;
        DivisionModel.Order manual = DivisionModel.order(s, Arrays.asList(d.id), 20, new DivisionRuntime.World(1));
        assert d.moving && hold(new DivisionCombat.Job(1, manual));
    }

    public static void main(String[] args) throws Exception {
        thresholds();
        refill();
        slots();
        queued();
        rollback();
        priority();
        flags();
        exclusions();
    }
}

class FrontRoster { static String lastRefusal; }
class CampaignReadout { static void rejectedBecause(String reason) {} }
class SupplyReplenishment {
    static double forDivision(DivisionModel.Resources r, DivisionModel.Division d) { return 1.0; }
    static boolean cutoff(int civ, int province) { return false; }
}
class Manpower321 {
    static long refillAvailable(DivisionModel.Resources r, DivisionModel.Division d) { return 0; }
}
// Keep the test templates fixed and count the native stage-2 reserve scans.
class ArmyDesign398s {
    static int scans;
    static boolean refresh(int civ, DivisionModel.State state) { scans++; return false; }
}
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--gdx", type=Path)
    args, rest = parser.parse_known_args()
    SMALI, JAR, GDX = args.smali, args.jar, args.gdx
    unittest.main(argv=[sys.argv[0]] + rest)
