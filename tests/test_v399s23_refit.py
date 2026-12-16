"""Replay refit hooks and run the same country through two complete DEX exports."""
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
import v399s23_refit as refit

ARGS = None


class Refit(unittest.TestCase):
    def setUp(self):
        if ARGS is None:
            self.skipTest("Supply the two smali trees, DEX exports and gdx")

    def test_replay(self):
        package = Path(refit.PKG)
        owners = ("Ai318", "DivisionAi")

        def read(tree):
            return {name: (tree / package / (name + ".smali")).read_bytes() for name in owners}

        old, new = read(ARGS.baseline), read(ARGS.smali)
        with tempfile.TemporaryDirectory() as temp:
            tree = Path(temp)
            (tree / package).mkdir(parents=True)

            def write(files):
                for name, content in files.items():
                    (tree / package / (name + ".smali")).write_bytes(content)

            for ending in (b"\n", b"\r\n"):
                write({k: v.replace(b"\r\n", b"\n").replace(b"\n", ending) for k, v in old.items()})
                refit.patch_all(tree)
                patched = read(tree)
                for name in owners:
                    self.assertEqual(patched[name].replace(b"\r\n", b"\n"),
                                     new[name].replace(b"\r\n", b"\n"))
                    self.assertEqual(patched[name].count(b"AiRefit399s23;->"), 1)
                refit.patch_all(tree)
                self.assertEqual(read(tree), patched)

            # Mixed versions, altered registers and stray hooks must all fail before writing.
            for name, anchor in (("Ai318", b"invoke-static {p0}, " + refit.P.encode() + b"Ai318;->refitBody"),
                                 ("DivisionAi", b"div-double v1, v27, v1")):
                self.assertEqual(old[name].count(anchor), 1)
                for base, changed in (
                    (old, new[name]),
                    (old, old[name].replace(anchor, anchor.replace(b"p0", b"v0").replace(b"v27", b"v25"))),
                    (new, new[name].replace(b"AiRefit399s23;", b"AiRefit399s22;")),
                    (new, new[name] + b"\n" + refit.HOOK.encode()),
                ):
                    invalid = {**base, name: changed}
                    write(invalid)
                    with self.assertRaises(ValueError):
                        refit.patch_all(tree)
                    self.assertEqual(read(tree), invalid)

    def test_exports(self):
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        java = shutil.which("java", path=str(jdk)) or "java"
        src = ROOT / "tests/v399s23"
        economy = ROOT / "assets/map/Earth/scenarios/kaissreich/kaissreich_ECONOMY.json"
        # Never put compiler stubs or both exports together on the runtime class path.
        with tempfile.TemporaryDirectory() as temp:
            compile_libs = [ARGS.jar, ARGS.gdx]
            if ARGS.api:
                compile_libs.append(ARGS.api)
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-cp",
                            os.pathsep.join(map(str, compile_libs)), "-d", temp,
                            src / "refit_host.java", src / "RefitProbe.java"], check=True)
            for label, jar in (("22", ARGS.baseline_jar), ("23", ARGS.jar)):
                cp = os.pathsep.join(map(str, (temp, jar, ARGS.gdx)))
                subprocess.run([java, "-Xverify:all", "-ea", "-Dfile.encoding=UTF-8", "-cp", cp,
                                refit.PKG.replace("/", ".") + ".RefitProbe", label, economy],
                               check=True, timeout=90)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline", "smali", "jar", "baseline-jar", "gdx"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--api", type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
