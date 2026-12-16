"""Replay s23 readiness and s24 assault probes, then exercise simultaneous AI attacks."""
import argparse
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import test_v399s24_assault as assault

ARGS = None
OFFENSIVE = HERE / "v399s23/OffensiveProbe.java"
ASSAULT = HERE / "v399s24/AssaultProbe.java"
PROBE = HERE / "v399s25/FrontAIProbe.java"


def fixture(root, original, edits):
    """Require each expectation to match once. Leave all old releases untouched."""
    text = original.read_text(encoding="utf-8")
    for old, new in edits:
        if text.count(old) != 1:
            raise AssertionError(f"{original.name} fixture changed at {old}")
        text = text.replace(old, new)
    path = root / original.name
    path.write_text(text, encoding="utf-8")
    return path


def sources(root, candidate):
    # Share the s23 map builders with both exports.
    edits = [("private static " + sig, "static " + sig) for sig in (
        "DivisionModel.Division unit(", "void map(int depth,", "void equip(")]
    if not candidate:
        return [fixture(root, OFFENSIVE, edits), ASSAULT, PROBE]
    # Both changed cases keep the original primary attack.
    edits.extend([
        ('run("prefer favorable single", 1, 2, 23, state.divisions);',
         'FrontAIProbe.opening("prefer favorable single", 2, 2); cases++;'),
        ('run("choose just one low target " + hard + " / " + easier, newer ? 1 : 0, newer ? 1 : 0, 23, state.divisions);',
         'FrontAIProbe.opening("low targets", 1, 1); cases++;'),
    ])
    # Apply to warmup, timed trials and instrumented runs as well as the reported run.
    large = [
        ("assert issued == expected", "if (targets == 12) expected = 26;\n        assert issued == expected"),
        ("assert o.from == 10 + i",
         "if (targets == 12 && i >= 4) FrontAIProbe.pin(o, i - 4);\n            else assert o.from == 10 + i"),
    ]
    return [fixture(root, OFFENSIVE, edits), fixture(root, ASSAULT, large), PROBE]


def orders(line):
    return line.split(" orders=", 1)[1].split(" fuel=", 1)[0]


class FrontAI(unittest.TestCase):
    def test_probe_copies(self):
        with tempfile.TemporaryDirectory(prefix="probes25-") as tmp:
            root = Path(tmp)
            original = [OFFENSIVE.read_bytes(), ASSAULT.read_bytes()]
            copies = [path.read_bytes() for path in sources(root, True)]
            self.assertEqual(original, [OFFENSIVE.read_bytes(), ASSAULT.read_bytes()])
            for old, new in zip(original, copies[:2], strict=True):
                self.assertNotEqual(old, new)

    def run_export(self, root, jar, candidate):
        label = "s25" if candidate else "s24"
        root.mkdir()
        libs = (root, jar, ARGS.gdx)
        subprocess.run([assault.JAVAC, "--release", "8", "-encoding", "UTF-8",
                        "-cp", assault.classpath(jar, ARGS.gdx), "-d", root,
                        assault.map_host(root), *sources(root, candidate)], check=True)
        java = [assault.JAVA, "-ea", "-Xverify:all", "-cp", assault.classpath(*libs)]
        package = assault.PROBE.rpartition(".")[0] + "."
        log = subprocess.check_output([*java, package + "OffensiveProbe", "23"], text=True, timeout=120)
        scenarios = log.splitlines()
        self.assertEqual(scenarios[-1], "Passed 111 scenarios")
        changed = ("prefer favorable single ", "low targets " if candidate else "choose just one low target ")
        self.assertEqual(sum(line.startswith(changed) for line in scenarios), 2)
        print(label, scenarios[-1], flush=True)
        subprocess.run([*java, package + "FrontAIProbe", label], check=True, timeout=120)
        plain, zeros = assault.replay(libs, "plain")
        self.assertEqual([line.split()[1] for line in plain], assault.CASES)
        self.assertEqual(list(zeros), assault.CASES)
        self.assertTrue(all(not any(row.values()) for row in zeros.values()))
        overlay = root / "counts"
        subprocess.run([assault.JAVAC, assault.ASM, "-encoding", "UTF-8", "-d", root,
                        assault.HERE / "assault_host.java"], check=True)
        subprocess.run([assault.JAVA, assault.ASM, "-cp", root, "AssaultHost", jar, overlay], check=True)
        instrumented, counts = assault.replay((overlay, *libs), "count")
        self.assertEqual(plain, instrumented)
        self.assertEqual(list(counts), assault.CASES)
        destinations = {int(o.split("/")[2]) for o in orders(plain[0]).split("]") if o}
        self.assertEqual(destinations, set(range(60, 72)) if candidate else {60})
        print(label, "12 x 4", plain[0].split(" sequence=")[0], "targets", len(destinations))
        for case in ("large", "deep", "ordinary"):
            print(label, case, counts[case])
        return plain, counts, [line for line in scenarios if not line.startswith(changed)]

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        with tempfile.TemporaryDirectory(prefix="ai25-") as tmp:
            old, baseline, previous = self.run_export(Path(tmp) / "baseline", ARGS.baseline_jar, False)
            new, candidate, current = self.run_export(Path(tmp) / "candidate", ARGS.jar, True)
            # Same first four orders, including IDs and metadata.
            self.assertEqual(previous, current)
            self.assertTrue(orders(new[0]).startswith(orders(old[0])))
            self.assertEqual(old[1:], new[1:])
            # With identical orders allow up to 10% extra work (rounded up).
            # The changed 12-target case and all wall-clock timings are diagnostic.
            for case in ("deep", "ordinary"):
                for metric, calls in baseline[case].items():
                    with self.subTest(case=case, metric=metric):
                        self.assertLessEqual(candidate[case][metric], calls + (calls + 9) // 10)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
