"""Replay assault decisions on two DEX exports. JDK 17 counts calls in a separate JVM."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
HERE = ROOT / "tests/v399s24"
JDK = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
JAVA = shutil.which("java", path=str(JDK)) or "java"
JAVAC = shutil.which("javac", path=str(JDK)) or "javac"
ASM = "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"
PROBE = "age.of.civilizations2.jakowski.lukasz.AssaultProbe"
CASES = ["large", "deep", "ordinary", "empty", "low", "isolated_short", "isolated_full",
         "mixed", "nan", "infinite", "rollback", "retry"]
METRICS = ["queuedForces", "budget", "pendingFuel", "World", "marchCost", "potentialWidth"]
ARGS = None


def classpath(*paths):
    return os.pathsep.join(map(str, paths))


def map_host(root):
    """Add route outages to a temporary copy of the shared s20 host."""
    source = (ROOT / "tests/v399s20/ai_host.java").read_text(encoding="utf-8")
    hook = "static boolean routeHasSupply(DivisionRuntime.World w, int id) { return true; }"
    if source.count(hook) != 1:
        raise AssertionError("Unexpected s20 route hook")
    path = root / "ai_host.java"
    path.write_text(source.replace(hook, hook.replace("true", "!AssaultProbe.cut.get(id)")), encoding="utf-8")
    return path


def replay(paths, mode):
    result = subprocess.run([JAVA, "-ea", "-Xverify:all", "-cp", classpath(*paths), PROBE, mode],
                            stdout=subprocess.PIPE, text=True, check=True, timeout=120)
    decisions, counts = [], {}
    for line in result.stdout.splitlines():
        if line.startswith("RESULT "):
            decisions.append(line)
        elif line.startswith("COUNT "):
            _, case, values = line.split(" ", 2)
            counts[case] = dict(zip(METRICS, json.loads(values), strict=True))
        elif line.startswith("TIME "):
            print(line)
    return decisions, counts


class Assault(unittest.TestCase):
    def compare(self, root, jar, label):
        print(label, flush=True)
        libs = (root, jar, ARGS.gdx)
        plain, zeros = replay(libs, "plain")
        self.assertEqual([s.split()[1] for s in plain], CASES)
        self.assertEqual(list(zeros), CASES)
        self.assertTrue(all(not any(row.values()) for row in zeros.values()))
        overlay = root / label
        subprocess.run([JAVA, ASM, "-cp", root, "AssaultHost", jar, overlay], check=True)
        instrumented, counts = replay((overlay, *libs), "count")
        self.assertEqual(plain, instrumented)
        self.assertEqual(list(counts), CASES)
        for case in CASES:
            print(case, counts[case])
        return plain, counts

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        with tempfile.TemporaryDirectory(prefix="assault24-") as tmp:
            root = Path(tmp)
            subprocess.run([JAVAC, "--release", "8", "-encoding", "UTF-8", "-cp",
                            classpath(ARGS.baseline_jar, ARGS.gdx), "-d", root,
                            map_host(root), HERE / "AssaultProbe.java"], check=True)
            subprocess.run([JAVAC, ASM, "-encoding", "UTF-8", "-d", root,
                            HERE / "assault_host.java"], check=True)
            old, baseline = self.compare(root, ARGS.baseline_jar, "baseline")
            new, candidate = self.compare(root, ARGS.jar, "candidate")
            self.assertEqual(old, new)
            # Timings are informational. Bound only deterministic work in attack().
            for case in CASES:
                for metric in METRICS:
                    with self.subTest(case=case, metric=metric):
                        self.assertLessEqual(candidate[case][metric], baseline[case][metric])
            for case in ("large", "deep", "ordinary"):
                for metric in ("budget", "pendingFuel", "marchCost"):
                    self.assertLess(candidate[case][metric] * 2, baseline[case][metric])
                self.assertLess(candidate[case]["World"], baseline[case]["World"])
            self.assertLess(candidate["large"]["queuedForces"] * 2, baseline["large"]["queuedForces"])
            # One shared coordinated budget and six ordinary origins plus their initial budget.
            self.assertLessEqual(candidate["deep"]["budget"], 1)
            self.assertLessEqual(candidate["ordinary"]["budget"], 7)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
