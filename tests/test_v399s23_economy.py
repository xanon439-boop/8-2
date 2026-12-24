"""Replay the s22 economy edits and compare both exported game JARs."""
import argparse
from hashlib import sha256
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
PROBE = ROOT / "tests/v399s23/EconomyProbe.java"
sys.path.insert(0, str(ROOT / "scripts"))
import v399s23_economy as economy

ARGS = None
FILES = [Path(economy.PKG) / (target[0] + ".smali") for target in economy.TARGETS]


def read_classes(root):
    return [(root / path).read_bytes() for path in FILES]


def write_classes(root, data):
    for path, source in zip(FILES, data):
        (root / path).write_bytes(source)


class Economy(unittest.TestCase):
    def test_source(self):
        self.assertNotRegex(PROBE.read_text(encoding="utf-8"), r"->|::|\ufffd|\?\?")

    def test_replay(self):
        if ARGS is None:
            self.skipTest("Pass the s22 and s23 smali trees")
        original = read_classes(ARGS.baseline)
        expected = read_classes(ARGS.smali)
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            package = root / economy.PKG
            package.mkdir(parents=True)
            for newline in (b"\n", b"\r\n"):
                before = [s.replace(b"\r\n", b"\n").replace(b"\n", newline) for s in original]
                after = [s.replace(b"\r\n", b"\n").replace(b"\n", newline) for s in expected]
                write_classes(root, before)
                economy.patch_all(root)
                self.assertEqual(read_classes(root), after)
                economy.patch_all(package)
                self.assertEqual(read_classes(root), after)

            def reject(data):
                write_classes(root, data)
                with self.assertRaises(ValueError):
                    economy.patch_all(root)
                self.assertEqual(read_classes(root), data)

            for i, (old, new) in enumerate(zip(original, expected)):
                self.assertNotEqual(old, new)
                for state, replacement in ((original, new), (expected, old),
                                           (original, old + b"# drift"), (expected, new + b"# drift")):
                    reject(state[:i] + [replacement] + state[i + 1:])

            # Corrupt an operand in each edited method. Also leave the last
            # file only partially patched while the first two are untouched.
            for i, (anchor, bad) in enumerate((
                (b"{p0, p1, v1, p2, v2}", b"{p0, p1, v1, p2, v3}"),
                (b"if-nez v0, :goto_2f", b"if-eqz v0, :goto_2f"),
                (b"aput-wide v8, v10, v4", b"aput-wide v8, v2, v4"),
            )):
                self.assertEqual(expected[i].count(anchor), 1)
                invalid = expected[i].replace(anchor, bad)
                reject(expected[:i] + [invalid] + expected[i + 1:])
            reject(original[:2] + [expected[2].replace(b"aput-wide v8, v10, v4", b"")])

    def test_exports(self):
        if ARGS is None:
            self.skipTest("Pass both translated JARs and gdx")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        java = shutil.which("java", path=str(jdk)) or "java"
        javac = shutil.which("javac", path=str(jdk)) or "javac"
        with tempfile.TemporaryDirectory() as tmp:
            libs = [ARGS.baseline_jar, ARGS.gdx]
            if ARGS.api:
                libs.append(ARGS.api)
            subprocess.run([javac, "--release", "8", "-encoding", "UTF-8", "-d", tmp, "-cp",
                            os.pathsep.join(map(str, libs)), PROBE], check=True)

            def run(jar, version):
                cp = os.pathsep.join(map(str, (tmp, jar, ARGS.gdx)))
                return subprocess.check_output([java, "-ea", "-Xverify:all", "-cp", cp,
                                                economy.PKG.replace("/", ".") + ".EconomyProbe",
                                                version], timeout=90)

            base = run(ARGS.baseline_jar, "22")
            candidate = run(ARGS.jar, "23")
            record = (7 + 6) * 8
            self.assertEqual(len(base), record * 4108)
            self.assertEqual(len(candidate), len(base))
            if base != candidate:
                offset = next(i for i in range(len(base)) if base[i] != candidate[i])
                self.fail(f"Raw double changed in case {offset // record}, slot {offset % record // 8}")
            print(f"4108 identical rate/used records, SHA256 {sha256(base).hexdigest()}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("baseline-jar", "jar", "gdx", "baseline", "smali"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--api", type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
