"""Run the s25 main attack, pinning and garrison checks on both DEX exports."""
import argparse
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_v399s25_ai as previous
from test_v399s25_ai import assault

ARGS = None


def sources(root, version):
    offensive, large, front = previous.sources(root, candidate=True)
    if version == 26:
        # Keep the absolute 45-width cap when three plains widths shrink from 240 to 210.
        # Use the same rounded float for both the AI and the probe preconditions.
        mult = "AiSupplyConfig399s13.assaultHardWidthMult"
        front = previous.fixture(root, front, [
            (".1875f;", "45f / (70 * 3);\n"
                        f"        assert Math.abs(CombatWidth.potentialWidth(1, 10, 20) * {mult} - 45) < 1e-5;\n"
                        f"        assert Math.abs(CombatWidth.potentialWidth(1, 12, 22) * {mult} - 45) < 1e-5;"),
            ("20) * .1875;", f"20) * {mult};"),
            ("22) * .1875;", f"22) * {mult};"),
        ])
    return offensive, large, front


class FrontAI(unittest.TestCase):
    def test_probe_copies(self):
        before = previous.PROBE.read_bytes()
        with tempfile.TemporaryDirectory(prefix="probes26-") as tmp:
            root = Path(tmp)
            baseline = sources(root, 25)[2].read_bytes()
            candidate = sources(root, 26)[2].read_bytes()
            self.assertEqual(before, baseline)
            self.assertNotIn(b".1875", candidate)
            self.assertIn(b"45f / (70 * 3)", candidate)
            self.assertEqual(before, previous.PROBE.read_bytes())

    def run_export(self, root, jar, version):
        root.mkdir()
        libs = (root, jar, ARGS.gdx)
        subprocess.run([assault.JAVAC, "--release", "8", "-encoding", "UTF-8",
                        "-cp", assault.classpath(jar, ARGS.gdx), "-d", root,
                        assault.map_host(root), *sources(root, version)], check=True)
        java = [assault.JAVA, "-ea", "-Xverify:all", "-cp", assault.classpath(*libs)]
        package = assault.PROBE.rpartition(".")[0] + "."
        log = subprocess.check_output([*java, package + "OffensiveProbe", "23"], text=True, timeout=120)
        scenarios = log.splitlines()
        self.assertEqual(scenarios[-1], "Passed 111 scenarios")
        for name in ("prefer favorable single ", "low targets "):
            self.assertEqual(sum(line.startswith(name) for line in scenarios), 1)
        print(f"s{version}", scenarios[-1], flush=True)
        # "s25" selects the full set of simultaneous attacks in the historical probe.
        subprocess.run([*java, package + "FrontAIProbe", "s25"], check=True, timeout=120)
        decisions, _ = assault.replay(libs, "plain")
        self.assertEqual([line.split()[1] for line in decisions], assault.CASES)
        orders = previous.orders(decisions[0]).split("]")
        destinations = [int(order.split("/")[2]) for order in orders if order]
        self.assertEqual(destinations, [60] * 4 + [i for i in range(61, 72) for _ in range(2)])
        print(f"s{version} 12 x 4: {len(destinations)} orders, {len(set(destinations))} targets")

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        with tempfile.TemporaryDirectory(prefix="ai26-") as tmp:
            for version, jar in ((25, ARGS.baseline_jar), (26, ARGS.jar)):
                with self.subTest(version=version):
                    self.run_export(Path(tmp) / str(version), jar, version)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
