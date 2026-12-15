"""Exercise build and packaging guards, optionally checking exported v399s19 files."""
import argparse
import hashlib
import re
from pathlib import Path
import struct
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
import zlib

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS = ROOT / "scripts"
sys.path.insert(0, str(SCRIPTS))
import build_v399s19 as build
import package_v399s18 as previous
from package_v399s19 import GameplayDex

OLD = ROOT / "release/v399s18"


def cli(script, *args):
    return subprocess.run([sys.executable, "-B", SCRIPTS / script, *args],
                          capture_output=True, text=True)


def invoke(owner):
    return f"invoke-static {{}}, {build.P}{owner};->run()V"


class BuildTests(unittest.TestCase):
    def test_release_guards(self):
        for version in ("v399s9", "v399s15", "v399s18"):
            dest = ROOT / "release" / version
            self.assertTrue(build.base.historical_release(dest / "classes.dex", "v399s19"))
            result = cli("package_v399s19.py", "--verify", "--output", dest)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Refusing a different release directory", result.stderr)
        dest = ROOT / "release/v399s19/classes.dex"
        self.assertFalse(build.base.historical_release(dest, "v399s19"))
        self.assertTrue(build.base.historical_release(dest))

    def test_legacy_release(self):
        result = cli("package_v399s18.py", "--verify")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(len(previous.ASSETS), 22)
        with self.assertRaisesRegex(ValueError, "Missing v399s19 class definitions") as error:
            previous.inputs(OLD, GameplayDex)
        for owner in build.OWNERS:
            self.assertIn(owner, str(error.exception))

    def test_reference_without_definition(self):
        check_definition(OLD / "classes.dex", previous.VisualDex, "Panel399s18")

    def test_static_chain(self):
        with TemporaryDirectory() as temp:
            root = Path(temp) / build.PKG
            root.mkdir(parents=True)

            def write(owner, body="", visibility="public"):
                (root / (owner + ".smali")).write_text(
                    f".class public {build.P}{owner};\n.super Ljava/lang/Object;\n"
                    f".method {visibility} static run()V\n    .registers 0\n"
                    f"    {body}\n    return-void\n.end method\n", encoding="utf-8")

            for caller, target in zip(("Game",) + build.OWNERS, build.OWNERS):
                write(caller, invoke(target))
            write(build.OWNERS[-1])
            build.check_gameplay_calls(Path(temp))
            first = build.OWNERS[0]
            write("Game", "# " + invoke(first))
            with self.assertRaisesRegex(ValueError, "No reachable gameplay hook"):
                build.check_gameplay_calls(Path(temp))
            write("Game", invoke(first).replace("()V", "(I)V"))
            with self.assertRaisesRegex(ValueError, "missing accessible static"):
                build.check_gameplay_calls(Path(temp))
            write("Game", invoke(first))
            write(first, visibility="private")
            with self.assertRaisesRegex(ValueError, "missing accessible static"):
                build.check_gameplay_calls(Path(temp))


def check_definition(path, dex_type, name):
    dex = dex_type(path)
    # Keep all type and method IDs, removing just one class_def from the table.
    owner = build.P + name + ";"
    data = dex.b
    for index in range(dex.cds):
        offset = dex.coff + index * 32
        if dex.type(struct.unpack_from("<I", data, offset)[0]) == owner:
            end = dex.coff + dex.cds * 32
            data[offset:end - 32] = data[offset + 32:end]
            struct.pack_into("<I", data, 0x60, dex.cds - 1)
            break
    else:
        raise AssertionError(owner)
    data[12:32] = hashlib.sha1(data[32:]).digest()
    struct.pack_into("<I", data, 8, zlib.adler32(data[12:]))
    with TemporaryDirectory() as temp:
        broken = Path(temp) / "classes.dex"
        broken.write_bytes(data)
        if dex_type is GameplayDex:
            previous.VisualDex(broken)
        message = f"Missing {dex_type.version} class definitions.*{re.escape(owner)}"
        with unittest.TestCase().assertRaisesRegex(ValueError, message):
            dex_type(broken)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        suite.addTest(unittest.FunctionTestCase(lambda: build.base.check_visual_calls(args.smali)))
        suite.addTest(unittest.FunctionTestCase(lambda: build.check_gameplay_calls(args.smali)))
    if args.dex:
        for name in (build.OWNERS[0], "AllyRelief399s19$Route", "AllyRelief399s19$Candidate",
                     "TopMetrics399s19$1"):
            suite.addTest(unittest.FunctionTestCase(
                lambda name=name: check_definition(args.dex, GameplayDex, name),
                description=f"Reject missing class definition for {name}"))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
