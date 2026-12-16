"""Exercise the exported v399s22 chart with the native flag panel and touch dispatcher."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

if __package__:
    from .test_v399s21_scroll import ANDROID, PROBE, ROOT
else:
    from test_v399s21_scroll import ANDROID, PROBE, ROOT

CHART = ROOT / "tests/v399s22/ChartScrollProbe.java"
JAR = GDX = API = None


class NativeChartScroll(unittest.TestCase):
    def test_chart_scroll(self):
        if not (JAR and GDX):
            self.skipTest("Supply --jar (full dex2jar export) and --gdx")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        java = shutil.which("java", path=str(jdk)) or "java"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        with tempfile.TemporaryDirectory() as tmp:
            # Extend only the temporary copy of the s21 headless world.
            fixture = Path(tmp) / PROBE.name
            source = PROBE.read_text(encoding="utf-8")
            source = source.replace("class Game {", """class Game {
    final Province[] provinces = {new Province(0), new Province(1)};
    int getProvincesSize() { return provinces.length; }
    Province getProvince(int index) { return provinces[index]; }""", 1)
            source = source.replace("class Civilization {", """class Civilization {
    int getProvinceID(int index) { assert id == 88; return index; }""", 1)
            fixture.write_text(source, encoding="utf-8")
            sources = [fixture, CHART]
            for name, source in ANDROID.items():
                path = Path(tmp) / (name + ".java")
                path.write_text(source, encoding="utf-8")
                sources.append(path)
            # Keep the exported game ahead of optional compatibility classes.
            cp = os.pathsep.join(str(p) for p in (JAR, GDX, API) if p)
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                            "-d", tmp, *sources], check=True)
            subprocess.run([java, "-ea", "-Xverify:all", "-cp", tmp + os.pathsep + cp,
                            "age.of.civilizations2.jakowski.lukasz.ChartScrollProbe"],
                           check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--gdx", type=Path, required=True)
    parser.add_argument("--api", type=Path)
    args, rest = parser.parse_known_args()
    JAR, GDX, API = args.jar, args.gdx, args.api
    unittest.main(argv=[sys.argv[0], *rest])
