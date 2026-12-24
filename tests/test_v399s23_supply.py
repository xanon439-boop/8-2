"""Compare AI supply reservations and cache refreshes on two full DEX exports."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
PROBE = ROOT / "tests/v399s23/SupplyProbe.java"
SOURCE = ROOT / "src/v399s23-gameplay/AiSupplyBudget399s13.java"
ARGS = None


class SupplyCache(unittest.TestCase):
    def test_source(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertNotRegex(source, r"->|::|\ufffd|\?\?")
        refresh = source.split("void refreshCapacitySnapshot() {", 1)[1].split("\n    }", 1)[0]
        self.assertNotRegex(refresh, r"nodes\.\w+|\b(for|while)\s*\(")
        self.assertEqual(refresh.count("epoch++;"), 1)

    def test_dex(self):
        if ARGS is None:
            self.skipTest("Supply --baseline-jar, --jar and --gdx")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        java = shutil.which("java", path=str(jdk)) or "java"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        with tempfile.TemporaryDirectory(prefix="supply23-") as tmp:
            cp = os.pathsep.join(map(str, (ARGS.baseline_jar, ARGS.gdx)))
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                            "-d", tmp, PROBE], check=True)

            def simulate(label, jar):
                runtime = os.pathsep.join(map(str, (tmp, jar, ARGS.gdx)))
                result = subprocess.run([java, "-ea", "-Xverify:all", "-cp", runtime,
                                         "age.of.civilizations2.jakowski.lukasz.SupplyProbe", label],
                                        stdout=subprocess.PIPE, text=True, check=True, timeout=90)
                print(label, result.stdout.strip())
                return result.stdout.splitlines()

            baseline = simulate("baseline", ARGS.baseline_jar)
            candidate = simulate("candidate", ARGS.jar)
            self.assertEqual(baseline[0], candidate[0])
            self.assertEqual(baseline[1], "nodeChanges=262144 epochChanges=0 capacityReads=266240")
            self.assertEqual(candidate[1], "nodeChanges=0 epochChanges=64 capacityReads=266240")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
