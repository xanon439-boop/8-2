"""Run the exported flag panel and touch dispatcher with --jar whole21.jar --gdx gdx.jar."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
PROBE = ROOT / "tests/v399s21/ScrollProbe.java"
JAR = GDX = None

# JVM verification resolves these references in FrontRoster's unused Android dialog methods.
ANDROID = {
    "Activity": "package android.app; public class Activity extends android.content.Context {}",
    "Context": "package android.content; public class Context {}",
    "DialogInterface": "package android.content; public interface DialogInterface { interface OnClickListener {} }",
}


class NativeScroll(unittest.TestCase):
    def test_touch_scroll(self):
        if not (JAR and GDX):
            self.skipTest("Supply --jar (full dex2jar export) and --gdx")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as tmp:
            sources = [PROBE]
            for name, source in ANDROID.items():
                path = Path(tmp) / (name + ".java")
                path.write_text(source, encoding="utf-8")
                sources.append(path)
            cp = os.pathsep.join(map(str, (JAR, GDX)))
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", cp, "-d", tmp, *sources], check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-ea", "-Xverify:all",
                            "-cp", tmp + os.pathsep + cp, "age.of.civilizations2.jakowski.lukasz.ScrollProbe"],
                           check=True, timeout=60)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, required=True)
    parser.add_argument("--gdx", type=Path, required=True)
    args, rest = parser.parse_known_args()
    JAR, GDX = args.jar, args.gdx
    unittest.main(argv=[sys.argv[0], *rest])
