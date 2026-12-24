"""Check branch budget patch replay, rejection and actual DEX exports."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s23_research as research

ARGS = None


class Research(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Provide the s22/s23 smali trees, exported JARs and gdx")

    def test_patch(self):
        relative = Path(research.PKG) / research.TARGET
        original = (ARGS.baseline / relative).read_bytes()
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / relative
            path.parent.mkdir(parents=True)
            path.write_bytes(original)
            research.patch_all(Path(tmp))
            patched = path.read_bytes()
            self.assertNotEqual(original, patched)
            self.assertEqual(patched, (ARGS.smali / relative).read_bytes())
            research.patch_all(Path(tmp))
            self.assertEqual(patched, path.read_bytes())
            for invalid in (original + b"# drift", patched + b"# drift",
                            patched.replace(b"if-eqz p1, :s23", b"if-nez p1, :s23"),
                            patched.replace(b":s23_branches", b":s23_broken", 1)):
                path.write_bytes(invalid)
                with self.assertRaises(ValueError):
                    research.patch_all(Path(tmp))
                self.assertEqual(path.read_bytes(), invalid)

    def test_exports(self):
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-d", tmp, ROOT / "tests/v399s23/ResearchProbe.java"],
                           check=True)
            subprocess.run([shutil.which("java", path=str(jdk)) or "java", "-Xverify:all", "-ea",
                            "-cp", tmp + os.pathsep + str(ARGS.gdx), "ResearchProbe",
                            ARGS.baseline_jar, ARGS.jar], check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline-jar", "jar", "gdx", "baseline", "smali"):
        parser.add_argument("--" + name, required=True, type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
