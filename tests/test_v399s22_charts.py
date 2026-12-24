"""Render the native flag panel using an exported DEX and Noto Sans CJK SC.

python -B tests/test_v399s22_charts.py --jar whole22.jar --api api.jar --gdx gdx.jar --output render
"""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

if __package__:
    from .test_v399s21_scroll import ANDROID, ROOT
else:
    from test_v399s21_scroll import ANDROID, ROOT

PROBE = ROOT / "tests/v399s22/Overview.java"
ARGS = None


class NativeCharts(unittest.TestCase):
    def test_render(self):
        if ARGS is None:
            self.skipTest("Supply --jar (full dex2jar export), --api, --gdx and --output")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        ARGS.output.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="charts22-", dir=ARGS.output) as tmp:
            sources = [PROBE]
            for name, source in ANDROID.items():
                path = Path(tmp) / (name + ".java")
                path.write_text(source, encoding="utf-8")
                sources.append(path)
            # api.jar gives javac the DEX nested class names. Only the full export runs.
            compile_cp = os.pathsep.join(map(str, (ARGS.gdx, ARGS.api, ARGS.jar)))
            run_cp = os.pathsep.join(map(str, (tmp, ARGS.jar, ARGS.gdx)))
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", compile_cp, "-d", tmp, *sources], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-ea", "-Xverify:all",
                            "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-cp", run_cp,
                            "age.of.civilizations2.jakowski.lukasz.Overview", tmp],
                           check=True, timeout=90)
            # Keep incomplete captures from a failed probe out of the preview directory.
            images = list(Path(tmp).glob("*.png"))
            self.assertEqual({p.stem for p in images}, {"1440-full"} | {
                f"{width}-{position}" for width in (480, 720, 1024, 1440, 2400) for position in range(3)})
            for image in images:
                image.replace(ARGS.output / image.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("jar", "api", "gdx", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
