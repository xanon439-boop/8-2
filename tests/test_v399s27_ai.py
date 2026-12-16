"""Compile independent s26/s27 AI hosts and replay real orders on both DEX exports."""
import argparse
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import test_v399s26_ai as old

ARGS = None
assault = old.assault
fixture = old.previous.fixture
DECISION = HERE / "v399s27/DecisionProbe.java"


def readiness(root, offensive):
    # The same below-threshold openings now have to leave the queue untouched.
    # Keep positive orders for each unavailable-unit case and the one-slot cap.
    return fixture(root, offensive, [
        ('"low single " + single, newer ? 1 : 0, newer ? 1 : 0', '"low single " + single, 0, 0'),
        ('"low joint " + joint, newer ? 2 : 0, newer ? 2 : 0', '"low joint " + joint, 0, 0'),
        ('FrontAIProbe.opening("prefer favorable single", 2, 2); cases++;',
         'run("prefer favorable single", 1, 2, 23, state.divisions);'),
        ('FrontAIProbe.opening("low targets", 1, 1); cases++;', 'run("low targets", 0, 0);'),
        ('run("unavailable " + test, newer ? 1 : 0, newer ? 1 : 0);',
         'unit(11); run("unavailable " + test, 1, 2);'),
        ('map(1, 1);\n        SupplyRules.cap = 15000;\n        run("one fits supply"',
         'map(0, 1); unit(10, 3); unit(11, 3);\n        SupplyRules.cap = 15000;\n        run("one fits supply"'),
    ])


def assaults(root, large):
    # Keep the original 12 x 4 with its 128 prior orders and two allied units per
    # target. Demand full waves with adequate odds on all twelve independent fronts.
    # For the remaining fuel/width tests, reduce defenders enough for the original
    # positive orders to be viable, retaining all order, cost and depth assertions.
    return fixture(root, large, [
        ("if (targets == 12) expected = 26;", "if (targets == 12) expected = 48;"),
        ("if (targets == 12 && i >= 4) FrontAIProbe.pin(o, i - 4);\n            else assert o.from",
         "if (targets == 12 && i % routes == 0) {\n"
         "                List<DivisionCombat.Force> forces = DivisionAi.queuedForces(1, o.to);\n"
         "                assert forces.size() == 14;\n"
         "                assert Ai318.pocket(Ai318.plan(1), 1, o.to);\n"
         "                assert DivisionAi.organizationRatio(1, forces, o.to) >= GrowthRules292.aiPocket();\n"
         "            }\n            assert o.from"),
        ("1, 2, 3, 6, 0, false", "1, 2, 3, 4, 0, false"),
        ("1, 3, 4, 5, 3, true", "1, 3, 4, 3, 3, true"),
        ("1, 2, 3, 10, 3, true", "1, 2, 3, 6, 3, true"),
        ("1, 3, 3, 10, 3, true", "1, 3, 3, 6, 3, true"),
    ])


def flanks(root, front):
    # Keep the main attack intact against strong flanks. Exercise positive pins
    # against smaller forces so width, fuel and rollback still determine the result.
    single_slots = ("\n        AiSupplyBudget399s13.reserveSpawn(22, 140000L);"
                    "\n        AiSupplyBudget399s13.reserveSpawn(23, 140000L);")
    return fixture(root, front, [
        ('candidate ? new int[]{20, 20, 22} : new int[]{20, 20}', '20, 20'),
        ('mainForce(20, candidate ? 3 : 4);', 'mainForce(20, 4);'),
        ('defended(22, 5, 10, 12);', 'defended(22, 1, 10, 12);'),
        ('defended(23, 5, 11, 13);', 'defended(23, 1, 11, 13);' + single_slots),
        ('run("limited shared", true, 20, 22);\n        mainForce(20, 2);',
         'run("limited shared", true, 20);\n        mainForce(20, 3);'),
        ('run("shared", false, 22, 20, 23);\n        mainForce(22, 3);',
         'run("shared", false, 22, 20);\n        mainForce(22, 4);'),
        ('defended(22, 4, 12, 13);\n        defended(23, 4, 12);',
         'defended(22, 1, 12, 13);\n        defended(23, 1, 12);' + single_slots),
        ('defended(22, 5, 12, 13);\n        defended(23, 5, 12, 13);',
         'defended(22, 1, 12, 13);\n        defended(23, 1, 12, 13);' + single_slots),
        ('run("prefer open", false, 22, 20);', 'run("prefer open", false, 22);'),
        ('"ordinary follow-up", false, 20, 20, 22, 22, 23, 23, 23',
         '"ordinary follow-up", false, 20, 20, 22, 22, 22, 23, 23, 23'),
        ('assert army().orders.get(2).divisions.size() == 1 && army().orders.get(3).divisions.size() == 1;',
         'assert DivisionAi.queuedForces(1, 22).size() == 8 && DivisionAi.queuedForces(1, 23).size() == 4;'),
        # The isolated targets must be viable for this positive supply test.
        ('defended(60 + i, 2, i + 1);', 'defended(60 + i, 1, i + 1);'),
        ('defended(22, 4, 12, 13);\n        defended(23, 4, 14, 15);',
         'defended(22, 2, 12, 13);\n        defended(23, 2, 14, 15);'),
        ('defended(22, 4, 12);\n        source(13, 1, 23);',
         'defended(22, 1, 12);\n        source(13, 1, 23);'),
        ('defended(23, 4, 13);\n        DivisionModel.Division wide',
         'defended(23, 1, 13);\n        DivisionModel.Division wide'),
        ('"refused second leg", false, 20, 20, 23, 23', '"refused second leg", false, 23, 23, 20, 20'),
        ('defended(from + 10, 4, from);', 'defended(from + 10, 1, from);'),
        ('defended(22, 4, 12);\n        equip(', 'defended(22, 1, 12);\n        equip('),
        *[(f'defended({i+10}, 4, {i});', f'defended({i+10}, 1, {i});') for i in range(13, 18)],
    ])


def sources(root, version):
    offensive, large, front = old.sources(root, 26)
    front = fixture(root, front, [("private static void run(", "static void run(")])
    if version == 27:
        offensive = readiness(root, offensive)
        large = assaults(root, large)
        front = flanks(root, front)
    return offensive, large, front, DECISION


class FrontAI(unittest.TestCase):
    def test_probe_copies(self):
        originals = (old.previous.OFFENSIVE, old.previous.ASSAULT, old.previous.PROBE)
        before = [p.read_bytes() for p in originals]
        with tempfile.TemporaryDirectory(prefix="probes27-") as tmp:
            for version in (26, 27):
                copies = sources(Path(tmp), version)
                self.assertTrue(all(p.parent == Path(tmp) for p in copies[:3]))
        self.assertEqual(before, [p.read_bytes() for p in originals])

    def run_export(self, root, version, jar):
        root.mkdir()
        libs = (root, jar, ARGS.gdx)
        subprocess.run([assault.JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp",
                        assault.classpath(jar, ARGS.gdx), "-d", root,
                        assault.map_host(root), *sources(root, version)], check=True)
        java = [assault.JAVA, "-ea", "-Xverify:all", "-cp", assault.classpath(*libs)]
        package = assault.PROBE.rpartition(".")[0] + "."
        print(f"s{version}", flush=True)
        subprocess.run([*java, package + "DecisionProbe", str(version)], check=True, timeout=120)
        log = subprocess.check_output([*java, package + "OffensiveProbe", "23"], text=True, timeout=120)
        scenarios = log.splitlines()
        self.assertEqual(scenarios[-1], "Passed 111 scenarios")
        for name in ("prefer favorable single ", "low targets "):
            self.assertEqual(sum(line.startswith(name) for line in scenarios), 1)
        print(scenarios[-1], flush=True)
        subprocess.run([*java, package + "FrontAIProbe", "s25"], check=True, timeout=120)
        decisions, _ = assault.replay(libs, "plain")
        self.assertEqual([line.split()[1] for line in decisions], assault.CASES)
        orders = old.previous.orders(decisions[0]).split("]")
        destinations = [int(order.split("/")[2]) for order in orders if order]
        legs = 2 if version == 26 else 4
        self.assertEqual(destinations, [60] * 4 + [i for i in range(61, 72) for _ in range(legs)])
        print(f"s{version} 12 x 4: {len(destinations)} orders, {len(set(destinations))} targets", flush=True)
        # Preserve exact order metadata for the original main wave and the
        # unchanged ordinary, invalid-fuel, refusal and retry scenarios.
        unchanged = {"ordinary", "nan", "infinite", "rollback", "retry"}
        return orders[:4], [line for line in decisions if line.split()[1] in unchanged]

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        with tempfile.TemporaryDirectory(prefix="ai27-") as tmp:
            before = self.run_export(Path(tmp) / "26", 26, ARGS.baseline_jar)
            after = self.run_export(Path(tmp) / "27", 27, ARGS.jar)
            self.assertEqual(before, after)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
