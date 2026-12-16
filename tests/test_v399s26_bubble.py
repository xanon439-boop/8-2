"""Compare land battle markers in whole s25/s26 DEX exports on JDK 17."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "tests/v399s26"
ARGS = None


class Bubble(unittest.TestCase):
    def test_observer(self):
        if ARGS is None:
            self.skipTest("Provide exported s25 and s26 jars and libGDX")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        java = shutil.which("java", path=str(jdk)) or "java"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-d", tmp,
                            "-cp", os.pathsep.join(map(str, (ARGS.jar, ARGS.gdx))),
                            SRC / "bubble_host.java", SRC / "BubbleProbe.java"], check=True, timeout=60)
            for version, jar in (("25", ARGS.baseline_jar), ("26", ARGS.jar)):
                cp = os.pathsep.join(map(str, (tmp, jar, ARGS.gdx)))
                subprocess.run([java, "-ea", "-Xverify:all", "-cp", cp,
                                "age.of.civilizations2.jakowski.lukasz.BubbleProbe", version],
                               check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
