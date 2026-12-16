"""Test v399s25 source selection, s24 replay, actual DEX calls and the phone ZIP."""
import argparse
import hashlib
from io import BytesIO
from pathlib import Path
import shutil
import struct
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import warnings
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import build_v399s25 as build
import package_v399s25 as package
from test_v399s19_build import check_definition, cli

PKG = Path(build.PKG)
OLD = ROOT / "release/v399s24"
ADDED = {"FrontWave399s25", "CommandBar399s25", "Recovery399s25", "BlankTap399s25"}
COMPILED = {"AiBreakthrough399s20", "AiBreakthrough399s20$Wave", "AiBreakthrough399s20$Origin"}
PATCHED = {"BattlePlans", "Army378", "ArmyDesk", "DivisionModel", "DivisionManeuver", "FieldTouch"}
TEST = unittest.TestCase()


def paths(owners):
    return {PKG / (owner + ".smali") for owner in owners}


def check_boundary(baseline, smali):
    before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")}
                     for tree in (baseline, smali))
    TEST.assertTrue(paths(PATCHED | COMPILED | {"AoCGame", "WidthBatch399s24"}) <= before)
    TEST.assertEqual(after - before, paths(ADDED))
    TEST.assertFalse(before - after, "Removed smali files")
    changed = {p for p in before if (baseline / p).read_bytes() != (smali / p).read_bytes()}
    TEST.assertEqual(changed, paths(PATCHED | COMPILED))
    print(f"{len(before) - len(changed)} byte-identical smali files, "
          f"{len(changed)} changed, {len(after - before)} added")


def check_hooks(baseline, smali):
    with TemporaryDirectory() as temp:
        staging = Path(temp)
        (staging / PKG).mkdir(parents=True)
        native = paths(PATCHED)
        files = paths(PATCHED | COMPILED | ADDED | {"AiSupplyPlanner399s13", "SlotStrip"})
        for path in files:
            source = baseline if path in native else smali
            shutil.copyfile(source / path, staging / path)
        build.patch_all(staging)
        for path in files:
            TEST.assertTrue((staging / path).read_bytes() == (smali / path).read_bytes(), str(path))
        # Undo every installed edit exactly, and corrupt each target independently.
        for module in build.modules():
            for name in module.TARGETS:
                path = PKG / (name + ".smali")
                source = (staging / path).read_text(encoding="utf-8")
                original = (baseline / path).read_text(encoding="utf-8")
                TEST.assertTrue(module.restore(name, source) == original, name)
                damaged = source.replace("399s25;->", "399s24;->", 1)
                TEST.assertNotEqual(source, damaged, name)
                with TEST.assertRaises(ValueError, msg=name):
                    module.restore(name, damaged)
                (staging / path).write_text(damaged, encoding="utf-8")
                with TEST.assertRaises(ValueError, msg=name):
                    build.patch_all(staging)
                shutil.copyfile(smali / path, staging / path)

    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Unexpected replay write to {path}")

    with patch.object(Path, "write_text", reject_write), patch.object(Path, "write_bytes", reject_write):
        build.patch_all(smali)
    for _ in range(2):
        build.post_overlay(smali)
    build.base.check_visual_calls(smali)


def check_mutations(dex, target):
    # Keep the class definitions, method IDs, and both DEX checksums intact.
    # Change just a single static invoke to virtual at each expected edge.
    parsed = package.GameplayDex(dex)
    # Keep the code item and its argument width. Clear only ACC_STATIC on a
    # private AI helper, whose definition may legally have ACC_PRIVATE.
    owner, name, proto = build.PIN
    flags_at = parsed.direct_flags_offset((build.P + owner + ";", name, proto))
    TEST.assertEqual(parsed.b[flags_at] & 0x0a, 0x0a)
    parsed.b[flags_at] &= ~0x08
    parsed.save(target)
    with TEST.assertRaisesRegex(ValueError, "Missing static implementation.*pinFront399s25"):
        package.GameplayDex(target)
    parsed.b[flags_at] |= 0x08

    for caller, expected in build.CALLS.items():
        for (owner, name, proto), count in expected.items():
            method = (build.P + owner + ";", name, proto)
            sites = [at for at, op in parsed.instructions(caller) if op in (0x71, 0x77)
                     and parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0]) == method]
            TEST.assertEqual(len(sites), count)
            at = sites[0]
            parsed.b[at] -= 3
            parsed.save(target)
            with TEST.assertRaisesRegex(ValueError, f"expected {count} calls.*{name}.*found {count - 1}"):
                package.GameplayDex(target)
            parsed.b[at] += 3
    parsed.b[at + 1] = 0xff
    parsed.save(target)
    with TEST.assertRaisesRegex(ValueError, "register"):
        package.GameplayDex(target)


def check_package(dex):
    with TemporaryDirectory() as temp:
        output = Path(temp)
        target = output / package.DEX
        shutil.copyfile(dex, target)
        for flags in ((), ("--verify",)):
            result = cli("package_v399s25.py", "--output", temp, *flags)
            TEST.assertEqual(result.returncode, 0, result.stderr)
            TEST.assertIn(package.PATCH, result.stdout)
        TEST.assertEqual({p.name for p in output.iterdir()}, {package.DEX, package.PATCH, package.MANIFEST})
        raw = (output / package.PATCH).read_bytes()
        data = target.read_bytes()
        TEST.assertEqual(raw, package.archive_bytes(data))
        with ZipFile(BytesIO(raw)) as archive:
            TEST.assertEqual(archive.namelist(), ["classes.dex"])
            TEST.assertEqual(archive.read("classes.dex"), data)
        hashes = "".join(f"{hashlib.sha256(b).hexdigest()}  {n}\n" for n, b in
                         (("classes.dex", data), ("AoC2_v399s25_DEX.zip", raw)))
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), hashes.encode("ascii"))
        (output / package.MANIFEST).write_bytes(b"")
        result = cli("package_v399s25.py", "--output", temp, "--verify")
        TEST.assertNotEqual(result.returncode, 0)
        TEST.assertIn("SHA256SUMS.txt mismatch", result.stderr)
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), b"")
        check_mutations(dex, target)
    for owner in sorted(ADDED):
        check_definition(dex, package.GameplayDex, owner)


class BuildTests(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.s24.main()
            previous = main.call_args.kwargs
            build.main()
            options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s25")
        self.assertIs(options["post_overlay"], build.post_overlay)
        old = previous["extra_sources"]
        sources = options["extra_sources"]
        self.assertEqual(sources[:len(old)], old)
        self.assertCountEqual(sources[len(old):], [build.GAMEPLAY / (name + ".java") for name in ADDED])
        overrides = previous["source_overrides"].copy()
        original = ROOT / "src/v399s20-gameplay/AiBreakthrough399s20.java"
        overrides[original] = build.GAMEPLAY / original.name
        self.assertEqual(options["source_overrides"], overrides)
        inputs = [p for p in overrides if p not in sources] + sources
        selected = build.base.apply_source_overrides(inputs, overrides)
        self.assertTrue(all(p.is_file() for p in selected))
        self.assertEqual([p for p in selected if p.name == original.name], [overrides[original]])

    def test_release_guards(self):
        with self.assertRaisesRegex(ValueError, "Missing v399s25 class definitions"):
            package.GameplayDex(OLD / package.DEX)
        self.assertTrue(build.base.historical_release(OLD / package.DEX, "v399s25"))
        result = cli("package_v399s25.py", "--verify", "--output", OLD)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Refusing a different release directory", result.stderr)

    def test_archive_guards(self):
        data = b"test payload"
        valid = package.archive_bytes(data)
        self.assertEqual(valid, package.archive_bytes(data))
        with TemporaryDirectory() as temp:
            root = Path(temp)

            def verify(raw):
                (root / package.PATCH).write_bytes(raw)
                (root / package.MANIFEST).write_bytes(package.manifest(data, raw))
                package.verify(root, data, valid)

            verify(valid)
            bad_crc = bytearray(valid)
            bad_crc[valid.index(b"PK\x01\x02") + 16] ^= 1
            with self.assertRaises(BadZipFile):
                verify(bad_crc)
            for names in (("classes.dex", "classes.dex"), ("classes.dex", "extra"), ("dir/classes.dex",)):
                buf = BytesIO()
                with ZipFile(buf, "w") as archive, warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    for name in names:
                        archive.writestr(name, data)
                with self.assertRaisesRegex(ValueError, "ZIP root"):
                    verify(buf.getvalue())
            for raw in (valid + b"trailer", package.archive_bytes(data[::-1])):
                with self.assertRaises(ValueError):
                    verify(raw)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    if bool(args.baseline) != bool(args.smali):
        parser.error("Supply both --baseline s24 and --smali s25")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        for check in (check_boundary, check_hooks):
            suite.addTest(unittest.FunctionTestCase(lambda check=check: check(args.baseline, args.smali)))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_package(args.dex)))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
