"""Exercise build and packaging guards, optionally checking exported v399s20 files."""
import argparse
import hashlib
from pathlib import Path
import re
import struct
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import zlib

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS = ROOT / "scripts"
sys.path.insert(0, str(SCRIPTS))
import build_v399s20 as build
import package_v399s18 as package
from package_v399s20 import GameplayDex, PreviousDex

OLD = ROOT / "release/v399s19"


def cli(script, *args):
    return subprocess.run([sys.executable, "-B", SCRIPTS / script, *args],
                          capture_output=True, text=True)


class BuildTests(unittest.TestCase):
    def test_build_order(self):
        with patch.object(build.previous.base, "main") as main:
            build.main()
        options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s20")
        self.assertEqual(options["extra_sources"], sorted(
            path for version in ("v399s19", "v399s20")
            for path in (ROOT / "src" / (version + "-gameplay")).glob("*.java")))
        steps = []
        with patch.object(build.previous, "patch_all", lambda _: steps.append("s19")), \
                patch.object(build, "patch_all", lambda _: steps.append("s20")):
            options["post_overlay"](None)
        self.assertEqual(steps, ["s19", "s20"])

    def test_release_guards(self):
        for version in ("v399s9", "v399s15", "v399s18", "v399s19"):
            dest = ROOT / "release" / version
            self.assertTrue(build.previous.base.historical_release(dest / "classes.dex", "v399s20"))
            result = cli("package_v399s20.py", "--verify", "--output", dest)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Refusing a different release directory", result.stderr)
        dest = ROOT / "release/v399s20/classes.dex"
        self.assertFalse(build.previous.base.historical_release(dest, "v399s20"))
        self.assertTrue(build.previous.base.historical_release(dest, "v399s19"))

    def test_legacy_release(self):
        result = cli("package_v399s19.py", "--verify")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(len(package.ASSETS), 22)
        with self.assertRaisesRegex(ValueError, "Missing v399s20 class definitions") as error:
            package.inputs(OLD, GameplayDex)
        for owner in build.OWNERS:
            self.assertIn(owner, str(error.exception))

    def test_array_reference(self):
        # The s20 compiler may not need any inner classes in a particular build.
        class WithArray(GameplayDex):
            def type(self, index):
                if index == 0:
                    return "[[" + build.P + "CombatWear399s20$Item;"
                return super().type(index)

        with self.assertRaisesRegex(ValueError, r"CombatWear399s20\$Item;"):
            WithArray(OLD / "classes.dex")

    def test_gameplay_chain(self):
        with TemporaryDirectory() as temp:
            root = Path(temp) / build.PKG
            root.mkdir(parents=True)

            def write(owner, body="", visibility="public", extra="", signature="run()V"):
                (root / (owner + ".smali")).write_text(
                    f".class public {build.P}{owner};\n.super Ljava/lang/Object;\n"
                    f".method {visibility} static {signature}\n    .registers 5\n"
                    f"    {body}\n    return-void\n.end method\n{extra}", encoding="utf-8")

            def invoke(owner):
                return f"invoke-static {{}}, {build.P}{owner};->run()V"

            hooks = tuple(owner for _, owner in build.HOOKS)
            first = hooks[0]
            for caller, target in zip(("Game",) + hooks, hooks):
                write(caller, invoke(target))
            spectator = "Spectator399s20"
            rows = "rows(IILjava/util/List;)V"
            for observer in build.OBSERVERS:
                write(observer, signature=rows)
            calls = [f"    invoke-static {{p1, p2, v0}}, {build.P}{owner};->{rows}\n"
                     for owner in build.OBSERVERS]
            direct = f"invoke-direct/range {{v0 .. v4}}, {build.P}{spectator};->load(IIZI)V"
            load = (".method private load(IIZI)V\n    .registers 6\n" + "".join(calls)
                    + "    return-void\n.end method\n")
            write(spectator, direct, extra=load)
            build.check_gameplay_calls(Path(temp))

            for owner, call in zip(build.OBSERVERS, calls):
                write(spectator, direct, extra=load.replace(call, "    # " + call))
                with self.assertRaisesRegex(ValueError, "No reachable gameplay hook.*" + owner):
                    build.check_gameplay_calls(Path(temp))
            write(spectator, extra=load)
            with self.assertRaisesRegex(ValueError, "No reachable gameplay hook.*Observer"):
                build.check_gameplay_calls(Path(temp))
            write(spectator, direct.replace("direct", "static"), extra=load)
            with self.assertRaisesRegex(ValueError, "missing accessible static.*load"):
                build.check_gameplay_calls(Path(temp))
            write(spectator, direct, extra=load.replace(rows, "rows()V", 1))
            with self.assertRaisesRegex(ValueError, "missing accessible static.*rows"):
                build.check_gameplay_calls(Path(temp))

            write(spectator, direct, extra=load)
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


def check_export(smali):
    build.previous.base.check_visual_calls(smali)
    build.previous.check_gameplay_calls(smali)
    build.check_gameplay_calls(smali)

    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Patch replay attempted to write {path}")

    with patch.object(Path, "write_bytes", reject_write), patch.object(Path, "write_text", reject_write):
        for _ in range(2):
            build.patch_all(smali)


def check_dex(path):
    dex = GameplayDex(path)
    targets = {build.P + name + ";" for name in (*build.OWNERS, "AllyRelief399s19$Route")}
    for index in range(dex.tids):
        descriptor = dex.type(index).lstrip("[")
        if descriptor.startswith(build.P) and "399s20" in descriptor:
            targets.add(descriptor)
    with TemporaryDirectory() as temp:
        broken = Path(temp) / "classes.dex"
        for index in range(dex.cds):
            offset = dex.coff + index * 32
            owner = dex.type(struct.unpack_from("<I", dex.b, offset)[0])
            if owner not in targets:
                continue
            targets.remove(owner)
            # Keep all references and signatures, removing only this class_def.
            data = dex.b.copy()
            end = dex.coff + dex.cds * 32
            data[offset:end - 32] = data[offset + 32:end]
            struct.pack_into("<I", data, 0x60, dex.cds - 1)
            data[12:32] = hashlib.sha1(data[32:]).digest()
            struct.pack_into("<I", data, 8, zlib.adler32(data[12:]))
            broken.write_bytes(data)
            if "399s20" in owner:
                PreviousDex(broken)
            message = f"Missing v399s20 class definitions.*{re.escape(owner)}"
            with unittest.TestCase().assertRaisesRegex(ValueError, message):
                GameplayDex(broken)
    unittest.TestCase().assertFalse(targets)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        suite.addTest(unittest.FunctionTestCase(lambda: check_export(args.smali),
                                                description="Check gameplay calls and replay s20 twice"))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_dex(args.dex),
                                                description="Reject missing gameplay class definitions"))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
