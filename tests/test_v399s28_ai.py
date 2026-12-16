"""Replay the s27 AI maps against both s27 and s28 DEX exports."""
import argparse
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_v399s27_ai as previous
from test_v399s27_ai import assault, fixture

ARGS = None


def map_host(root):
    # BattlePlans.issue reports rejected orders through Android UI classes.
    # Keep the reason visible to the probe, as in the s20 stock host.
    return fixture(root, assault.map_host(root), [
        ('class CFG {', 'class FrontRoster { static String lastRefusal; }\n'
         'class CampaignReadout { static void rejectedBecause(String reason) {\n'
         '    assert reason != null && reason.equals(FrontRoster.lastRefusal) : reason;\n'
         '} }\nclass CFG {'),
    ])


def sources(root, version):
    offensive, large, front, decision = previous.sources(root, 27)
    # Keep the direct assault probe. Replay the same map a second time through
    # the real vacancy allocator, with all fort guards and prior orders intact.
    ordinary = 'new AssaultProbe(2, 3, 9, 0, 1, true)'
    large = fixture(root, large, [
        (ordinary + '.run("ordinary", 6, 9);',
         ordinary + '.run("ordinary", 6, 9);\n        ' + ordinary + '.run("full", 6, 9);'),
        ('int issued = AiBreakthrough399s20.attack(1, pool);',
         'int issued;\n'
         '        if ("full".equals(name)) {\n'
         '            Set<Long> protectedIds = AiFront399s19.prepareAttack(1, pool);\n'
         '            issued = state.orders.size() - start;\n'
         '            for (DivisionModel.Order o : state.orders.subList(start, state.orders.size()))\n'
         '                assert protectedIds.containsAll(o.divisions);\n'
         '        } else issued = AiBreakthrough399s20.attack(1, pool);'),
    ])
    if version == 28:
        # The DMZ at 22 remains closed. An overloaded node no longer blocks
        # a second one-division march into an otherwise vacant province.
        decision = fixture(root, decision, [
            ('"only passable gap", new int[]{24, 20}, 24);',
             '"passable gaps", new int[]{24, 20}, 24, 23);\n        assert sent(23) == 1;'),
        ])
        # The defended front still receives all eight divisions.
        front = fixture(root, front, [
            ('"ordinary follow-up", false, 20, 20, 22, 22, 22, 23, 23, 23',
             '"ordinary follow-up", false, 20, 20, 22, 22, 22, 23'),
            ('DivisionAi.queuedForces(1, 23).size() == 4', 'DivisionAi.queuedForces(1, 23).size() == 1'),
        ])
        # Two empty targets, each with three fortified origins and an allied order.
        large = fixture(root, large, [
            # Bypassing prepareAttack submits oversized groups, rejected by the order guard.
            ('run("ordinary", 6, 9)', 'run("ordinary", 0, 0)'),
            ('int issued;', 'double fuel = 0;\n'
             '        double[] supplyBefore = new double[targets];\n'
             '        if ("ordinary".equals(name)) {\n'
             '            FrontRoster.lastRefusal = null;\n'
             '            fuel = DivisionAi.budget(1);\n'
             '            for (int t = 0; t < targets; t++)\n'
             '                supplyBefore[t] = AiSupplyBudget399s13.projectedRatio(60 + t, 0);\n'
             '        }\n        int issued;'),
            ('assert issued == expected', 'if ("ordinary".equals(name)) {\n'
             '            assert "空地只需一个师进占".equals(FrontRoster.lastRefusal) : FrontRoster.lastRefusal;\n'
             '            assert fuel == DivisionAi.budget(1);\n'
             '            for (int t = 0; t < targets; t++)\n'
             '                assert supplyBefore[t] == AiSupplyBudget399s13.projectedRatio(60 + t, 0);\n'
             '            assert before.equals(widths());\n'
             '        }\n        assert issued == expected'),
            ('run("full", 6, 9)', 'run("full", 2, 1)'),
            ('assert o.from == 10 + i && o.to == 60 + i / routes',
             'int leg = targets == 2 ? i * routes : i;\n'
             '            assert o.from == 10 + leg && o.to == 60 + leg / routes'),
        ])
        offensive = fixture(root, offensive, [
            # Combat continues below 70%. Cancellation and reissue still
            # exercise the original 80% opening check against a defender.
            ('keep == (ratio >= .70 && (newer || reserve > 0))', 'keep'),
            ('!ArmyStock399s20.continueAttack(job, state), "one item below 70%"',
             'ArmyStock399s20.continueAttack(job, state), "one item below 70%"'),
            ('!ArmyStock399s20.continueAttack(job, state), "automatic continuation allowed"',
             'ArmyStock399s20.continueAttack(job, state), "automatic continuation blocked"'),
            ('"undefended", 2, 2', '"undefended", 1, 1'),
            # One division per empty target, including the overloaded node.
            ('int fit = newer ? (count == 1 ? 0 : 2) : count;', 'int fit = 1;'),
            ('!newer || AiSupplyBudget399s13.projectedRatio(20, 0)\n'
             '                    <= AiSupplyConfig399s13.assaultHardSupplyRatio, "empty target overloaded"',
             '(AiSupplyBudget399s13.projectedRatio(20, 0) > AiSupplyConfig399s13.assaultHardSupplyRatio)'
             ' == (count == 1), "unexpected empty target load"'),
            ('"empty first width", newer ? 0 : 1, newer ? 0 : 1', '"empty first width", 1, 1'),
            ('"empty s13 disabled", 1, 2', '"empty s13 disabled", 1, 1'),
            ('(o.to == 20 || o.to == 22) && o.divisions.size() == 2',
             '(o.to == 20 || o.to == 22) && o.divisions.size() == 1'),
            ('projectedRatio(o.to, 0) - 4.0 / 3.0', 'projectedRatio(o.to, 0) - 2.0 / 3.0'),
        ])
    return offensive, large, front, decision


class FrontAI(unittest.TestCase):
    def test_probe_copies(self):
        inputs = previous.old.previous
        originals = (inputs.OFFENSIVE, inputs.ASSAULT, inputs.PROBE, previous.DECISION)
        before = [p.read_bytes() for p in originals]
        with tempfile.TemporaryDirectory(prefix="probes28-") as tmp:
            root = Path(tmp)
            for version in (27, 28):
                copies = sources(root, version)
                self.assertTrue(all(p.parent == root for p in copies[:3]))
                self.assertEqual(copies[3].parent == root, version == 28)
        self.assertEqual(before, [p.read_bytes() for p in originals])

    def run_export(self, root, version, jar):
        root.mkdir()
        libs = (root, jar, ARGS.gdx)
        subprocess.run([assault.JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp",
                        assault.classpath(jar, ARGS.gdx), "-d", root,
                        map_host(root), *sources(root, version)], check=True)
        java = [assault.JAVA, "-ea", "-Xverify:all", "-cp", assault.classpath(*libs)]
        package = assault.PROBE.rpartition(".")[0] + "."
        print(f"s{version}", flush=True)
        # Arguments select the inherited test expectations, not the jar version.
        def replay(name, arg):
            return subprocess.check_output([*java, package + name, arg], text=True, timeout=120).splitlines()

        selection = replay("DecisionProbe", "27")
        scenarios = replay("OffensiveProbe", "23")
        fronts = replay("FrontAIProbe", "s25")
        self.assertEqual(scenarios[-1], "Passed 111 scenarios")
        for name in ("prefer favorable single ", "low targets "):
            self.assertEqual(sum(line.startswith(name) for line in scenarios), 1)
        print(scenarios[-1], flush=True)
        for line in selection + fronts:
            if "passable gap" in line or line.startswith("ordinary follow-up "):
                print(line, flush=True)
        decisions, _ = assault.replay(libs, "plain")
        self.assertEqual([line.split()[1] for line in decisions], assault.CASES[:3] + ["full"] + assault.CASES[3:])
        orders = previous.old.previous.orders(decisions[0]).split("]")
        destinations = [int(order.split("/")[2]) for order in orders if order]
        self.assertEqual(destinations, [i for i in range(60, 72) for _ in range(4)])
        print(f"s{version} 12 x 4: {len(destinations)} orders, {len(set(destinations))} targets", flush=True)
        # Compare every reported field for all eleven non-vacancy assault maps.
        same = [line for line in decisions if line.split()[1] not in ("ordinary", "full")]
        return selection + scenarios + fronts, same

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        with tempfile.TemporaryDirectory(prefix="ai28-") as tmp:
            baseline, before = self.run_export(Path(tmp) / "27", 27, ARGS.baseline_jar)
            candidate, after = self.run_export(Path(tmp) / "28", 28, ARGS.jar)
            self.assertEqual(before, after)
            # The Java assertions check both outcomes. Also detect changes in
            # origins, unit IDs or force counts outside the intended cases.
            changed = [a for a, b in zip(baseline, candidate, strict=True) if a != b]
            allowed = ["only passable gap ", "issued=0.6999 stock=0 ", "issued=0.6999 stock=10000 ",
                       "undefended ", "ordinary empty cap 5000 ", "ordinary empty cap 15000 ",
                       "empty first width ", "empty s13 disabled ", "ordinary follow-up "]
            self.assertEqual(len(changed), len(allowed), changed)
            for line, prefix in zip(changed, allowed):
                self.assertTrue(line.startswith(prefix), line)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
