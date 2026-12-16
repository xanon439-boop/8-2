"""Exercise player and spectator battle windows against s26/s27 DEX exports."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "tests/v399s27"
PACKAGE = "age.of.civilizations2.jakowski.lukasz"
ARGS = None


class Bubble(unittest.TestCase):
    def test_native_windows(self):
        if ARGS is None:
            self.skipTest("Provide exported s26 and s27 jars and libGDX")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        java = shutil.which("java", path=str(jdk)) or "java"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        with tempfile.TemporaryDirectory() as tmp:
            work = Path(tmp)
            cp = os.pathsep.join(map(str, (work, ARGS.baseline_jar, ARGS.gdx)))
            compile_host = [javac, "--release", "8", "-encoding", "UTF-8", "-cp", cp, "-d", work]
            # Keep only the shared renderer, map and view fixtures. In particular
            # use native Land397l and Direct397z from each game's own export.
            subprocess.run([*compile_host, ROOT / "tests/v399s26/bubble_host.java"], check=True, timeout=60)
            keep = {"BubbleBatch", "WarRoomTheme", "UiPolish399b", "Game_Calendar",
                    "AoCMap", "Map_Coordinates", "SeaMap", "SeaAreas", "OccMap340", "ResourceMap",
                    "MenuManager", "Quick398t", "MapRail", "Touch397s"}
            for path in work.rglob("*.class"):
                if path.stem not in keep:
                    path.unlink()
            subprocess.run([*compile_host, SRC / "bubble_host.java", SRC / "BubbleProbe.java"],
                           check=True, timeout=60)
            for version, jar in (("26", ARGS.baseline_jar), ("27", ARGS.jar)):
                cp = os.pathsep.join(map(str, (work, jar, ARGS.gdx)))
                subprocess.run([java, "-ea", "-Xverify:all", "-cp", cp, PACKAGE + ".BubbleProbe", version],
                               check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
