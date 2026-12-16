"""Render the v399s24/25 DEX command strips with JDK 17, libGDX and Noto Sans CJK SC."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s25_commandbar as skin

PROBES = ROOT / "tests/v399s25"
ARGS = None


def java(tool):
    jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2"))
    return shutil.which(tool, path=str(jdk / "bin")) or tool


class CommandBar(unittest.TestCase):
    def test_native(self):
        if ARGS is None:
            self.skipTest("Supply both smali trees, whole DEX exports, libGDX and an output directory")
        # Require the exact s24 bytecode outside the two drawing edits.
        for owner in skin.TARGETS:
            path = Path(skin.PKG) / (owner + ".smali")
            old = (ARGS.baseline / path).read_text(encoding="utf-8")
            new = (ARGS.smali / path).read_text(encoding="utf-8")
            self.assertTrue(skin.restore(owner, new) == old, owner)
        ARGS.output.mkdir(parents=True, exist_ok=True)
        with TemporaryDirectory(prefix="bar-", dir=ARGS.output) as temp:
            work = Path(temp)
            subprocess.run([java("javac"), "--release", "8", "-encoding", "UTF-8", "-d", work,
                            "-cp", os.pathsep.join(map(str, (ARGS.jar, ARGS.gdx))),
                            PROBES / "bar_host.java", PROBES / "CommandBarProbe.java"], check=True)
            logs = []
            for version, jar in ((24, ARGS.baseline_jar), (25, ARGS.jar)):
                cp = os.pathsep.join(map(str, (work, jar, ARGS.gdx)))
                result = subprocess.run([java("java"), "-ea", "-Xverify:all", "-Dfile.encoding=UTF-8",
                                         "-Djava.awt.headless=true", "-cp", cp,
                                         skin.PKG.replace("/", ".") + ".CommandBarProbe", work, str(version)],
                                        check=True, stdout=subprocess.PIPE, encoding="utf-8", timeout=90)
                logs.append(result.stdout.splitlines())
            self.assertEqual(len(logs[0]), 30)
            self.assertListEqual(*logs)
            images = sorted(work.glob("*.png"))
            self.assertEqual({p.name for p in images}, {f"commandbar-s{version}-{width}.png"
                             for version in (24, 25) for width in (1280, 720, 640)})
            for image in images:
                image.replace(ARGS.output / image.name)
        print("PASS 21 floating + 9 fallback DEX pairs, labels, wrapping, hit edges, pressed state and fault recovery")
        print(ARGS.output / "commandbar-s25-1280.png")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "baseline-jar", "jar", "gdx", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
