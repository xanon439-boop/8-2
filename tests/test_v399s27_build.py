"""Test v399s27 source selection, layer replay, actual DEX calls and the phone ZIP."""
import argparse
import hashlib
from io import BytesIO
from pathlib import Path
import re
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
import build_v399s27 as build
import package_v399s27 as package
from test_v399s19_build import check_definition, cli

PKG = Path(build.PKG)
OLD = ROOT / "release/v399s26"
ADDED = {"BattleViewer399s27", "OffensiveGuard399s27"}
AI = "AiBreakthrough399s20"
NEW_CLASSES = ADDED | {AI + "$Ranked"}
TEST = unittest.TestCase()


def paths(owners):
    return {PKG / (owner + ".smali") for owner in owners}


def check_boundary(baseline, smali):
    targets, _ = build.declarations(build.modules())
    before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")}
                     for tree in (baseline, smali))
    TEST.assertTrue(paths(set(targets) | {"AoCGame", "FrontWave399s25", AI}) <= before)
    TEST.assertFalse(before - after, "Removed smali files")
    TEST.assertEqual(paths(NEW_CLASSES), after - before)
    changed = {p for p in before if (baseline / p).read_bytes() != (smali / p).read_bytes()}
    TEST.assertEqual(changed, paths(set(targets) | {AI, AI + "$Origin", AI + "$Wave"}))
    print(f"{len(before) - len(changed)} byte-identical smali files, "
          f"{len(changed)} changed, {len(after - before)} added")


def check_hooks(baseline, smali):
    targets, _ = build.declarations(build.modules())
    owners = NEW_CLASSES | set(targets) | set(build.s26.ADDED)
    for table in (build.final_calls(), build.s25.CALLS):
        owners.update(key[0] for key in set(table).union(*table.values()))
    with TemporaryDirectory() as temp:
        staging = Path(temp)
        (staging / PKG).mkdir(parents=True)
        for path in paths(owners):
            shutil.copyfile(smali / path, staging / path)
        for newline in (b"\r\n", b"\n"):
            for path in paths(targets):
                original = (baseline / path).read_text(encoding="utf-8")
                (staging / path).write_bytes(original.encode().replace(b"\n", newline))
            build.patch_all(staging)
            build.patch_all(staging)
            for name, module in targets.items():
                path = PKG / (name + ".smali")
                source = (smali / path).read_text(encoding="utf-8")
                original = (baseline / path).read_text(encoding="utf-8")
                TEST.assertTrue((staging / path).read_bytes() == source.encode().replace(b"\n", newline), name)
                TEST.assertTrue(module.restore(name, source) == original, name)
                TEST.assertEqual(hashlib.sha256(original.encode()).hexdigest(), module.TARGETS[name])
                damaged = source.replace("399s27", "399s00", 1) if "399s27" in source else source + "# drift"
                (staging / path).write_bytes(damaged.encode())
                with TEST.assertRaises(ValueError, msg=name):
                    build.patch_all(staging)
                (staging / path).write_bytes(source.encode().replace(b"\n", newline))

        # Keep one s27 patch absent. Replay must reject it without repairing the input.
        path = next(iter(sorted(paths(targets))))
        shutil.copyfile(baseline / path, staging / path)
        with TEST.assertRaises(ValueError):
            build.post_overlay(staging)
        TEST.assertTrue((staging / path).read_bytes() == (baseline / path).read_bytes())

    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Unexpected replay write to {path}")

    with patch.object(Path, "write_text", reject_write), patch.object(Path, "write_bytes", reject_write):
        build.patch_all(smali)
    for _ in range(2):
        build.post_overlay(smali)
    build.base.check_visual_calls(smali)


def check_mutations(dex, target):
    # Each mutation retains the lookup tables and recomputes both header digests.
    parsed = package.GameplayDex(dex)
    current = build.declarations(build.modules())[1] | build.JAVA_CALLS
    for caller, expected in current.items():
        for (owner, name, proto), count in expected.items():
            method = (build.P + owner + ";", name, proto)
            sites = [at for at, op in parsed.instructions(caller) if op in (0x71, 0x77)
                     and parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0]) == method]
            TEST.assertEqual(len(sites), count)
            at = sites[0]
            parsed.b[at] -= 3  # invoke-static -> invoke-virtual, including /range
            parsed.save(target)
            pattern = f"expected {count} calls.*{re.escape(name)}.*found {count - 1}"
            with TEST.assertRaisesRegex(ValueError, pattern):
                package.GameplayDex(target)
            parsed.b[at] += 3

    for at, op in parsed.instructions(build.OPEN):
        if op in (0x70, 0x6e) and parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0])[0] == (
                build.P + build.MARKER + ";"):
            parsed.b[at] = 0x71
            parsed.save(target)
            with TEST.assertRaisesRegex(ValueError, "call or implementation"):
                package.GameplayDex(target)
            parsed.b[at] = op

    flags_at = parsed.direct_flags_offset(method)
    TEST.assertTrue(parsed.b[flags_at] & 0x08)
    parsed.b[flags_at] &= ~0x08
    parsed.save(target)
    with TEST.assertRaisesRegex(ValueError, "Missing static implementation"):
        package.GameplayDex(target)
    parsed.b[flags_at] |= 0x08
    parsed.b[sites[0] + 1] = 0xff
    parsed.save(target)
    with TEST.assertRaisesRegex(ValueError, "register"):
        package.GameplayDex(target)


def check_package(dex):
    with TemporaryDirectory() as temp:
        output = Path(temp)
        target = output / package.DEX
        shutil.copyfile(dex, target)
        for flags in ((), ("--verify",)):
            result = cli("package_v399s27.py", "--output", temp, *flags)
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
                         (("classes.dex", data), ("AoC2_v399s27_DEX.zip", raw)))
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), hashes.encode("ascii"))
        (output / package.MANIFEST).write_bytes(b"")
        result = cli("package_v399s27.py", "--output", temp, "--verify")
        TEST.assertNotEqual(result.returncode, 0)
        TEST.assertIn("SHA256SUMS.txt mismatch", result.stderr)
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), b"")
        check_mutations(dex, target)
    for owner in sorted(NEW_CLASSES):
        check_definition(dex, package.GameplayDex, owner)


class BuildTests(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.s26.main()
            previous = main.call_args.kwargs
            build.main()
            options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s27")
        self.assertIs(options["post_overlay"], build.post_overlay)
        old = previous["extra_sources"]
        sources = options["extra_sources"]
        self.assertEqual(sources[:len(old)], old)
        self.assertCountEqual(sources[len(old):], [build.GAMEPLAY / (name + ".java") for name in ADDED])
        overrides = previous["source_overrides"]
        original = build.SRC / "v399s20-gameplay" / (AI + ".java")
        overrides[original] = build.GAMEPLAY / original.name
        self.assertEqual(options["source_overrides"], overrides)
        inputs = [p for p in overrides if p not in sources] + sources
        selected = build.base.apply_source_overrides(inputs, overrides)
        self.assertTrue(all(p.is_file() for p in selected))
        self.assertEqual(len(selected), len({p.name for p in selected}))

    def test_declarations(self):
        self.assertEqual(build.MODULES, ("bubble", "ai"))
        patches = build.modules()
        with self.assertRaisesRegex(ValueError, "Conflicting"):
            build.declarations(patches + patches)
        _, calls = build.declarations(patches)
        self.assertTrue(ADDED <= {owner for edges in calls.values() for owner, _, _ in edges})
        previous, old = build.s26.declarations(build.s26.modules())
        self.assertEqual(set(build.previous_targets()), previous.keys() - {AI})
        self.assertEqual(old.pop(build.TAP), {build.MENU: 1})
        self.assertEqual(build.final_calls()[build.TAP], {build.OPEN: 1})
        calls = build.final_calls()
        self.assertEqual(calls[build.s25.SEND][("OffensiveGuard399s27", "blocked", "(II)Z")], 1)
        for caller, targets in old.items():
            self.assertTrue(targets.items() <= calls[caller].items())

    def test_source_whitelist(self):
        with TemporaryDirectory() as temp, patch.object(build, "GAMEPLAY", Path(temp)):
            for name in ADDED | {AI}:
                (Path(temp) / (name + ".java")).touch()
            (Path(temp) / "Extra.java").touch()
            with self.assertRaisesRegex(ValueError, "Expected exactly"):
                build.main()

    def test_release_guards(self):
        with self.assertRaisesRegex(ValueError, "Missing v399s27 class definitions"):
            package.GameplayDex(OLD / package.DEX)
        self.assertTrue(build.base.historical_release(OLD / package.DEX, "v399s27"))
        result = cli("package_v399s27.py", "--verify", "--output", OLD)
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
        parser.error("Supply both --baseline s26 and --smali s27")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        for check in (check_boundary, check_hooks):
            suite.addTest(unittest.FunctionTestCase(lambda check=check: check(args.baseline, args.smali)))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_package(args.dex)))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
