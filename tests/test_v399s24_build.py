"""Check source selection, s23-to-s24 replay, DEX hooks and the single-file patch."""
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
import build_v399s24 as build
import package_v399s24 as package
from test_v399s19_build import check_definition, cli

PKG = Path(build.PKG)
OLD = ROOT / "release/v399s23"
ADDED = {"ManpowerBatch399s24", "Cities399s24", "WidthBatch399s24", "SaveBuffer399s24"}
COMPILED = {"AiBreakthrough399s20", "AiBreakthrough399s20$Wave", "AiBreakthrough399s20$Origin"}
PATCHED = {"ManpowerSupport", "MaintenanceSteps", "ArmyAutomation", "Vol343", "CombatWidth",
           "Turn_NewTurn", "Game_NextTurnUpdate", "TurnWork370", "Game", "ArmyStrategy",
           "SaveManager", "PBSaveData", "Game_Action"}
TEST = unittest.TestCase()


def paths(owners):
    return {PKG / (owner + ".smali") for owner in owners}


def check_boundary(baseline, smali):
    before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")}
                     for tree in (baseline, smali))
    TEST.assertTrue(paths(PATCHED | COMPILED | {"AoCGame", "AiRefit399s23"}) <= before)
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
        for path in paths(PATCHED | COMPILED | ADDED):
            source = baseline if path in native else smali
            shutil.copyfile(source / path, staging / path)
        build.patch_all(staging)
        for path in paths(PATCHED | COMPILED | ADDED):
            TEST.assertTrue((staging / path).read_bytes() == (smali / path).read_bytes(), str(path))

        # Mutate an installed hook while leaving the static target present.
        target = staging / PKG / "CombatWidth.smali"
        text = target.read_text(encoding="utf-8")
        bad = text.replace("WidthBatch399s24;->potentialWidth", "CombatWidth;->potentialWidth", 1)
        TEST.assertNotEqual(text, bad)
        target.write_text(bad, encoding="utf-8")
        with TEST.assertRaises(ValueError):
            build.patch_all(staging)

    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Unexpected replay write to {path}")

    with patch.object(Path, "write_text", reject_write), patch.object(Path, "write_bytes", reject_write):
        for _ in range(2):
            build.post_overlay(smali)
    build.base.check_visual_calls(smali)


def check_package(dex):
    with TemporaryDirectory() as temp:
        output = Path(temp)
        target = output / package.DEX
        shutil.copyfile(dex, target)
        for flags in ((), ("--verify",)):
            result = cli("package_v399s24.py", "--output", temp, *flags)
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
                         ((package.DEX, data), (package.PATCH, raw)))
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), hashes.encode("ascii"))
        (output / package.MANIFEST).write_bytes(b"")
        result = cli("package_v399s24.py", "--output", temp, "--verify")
        TEST.assertNotEqual(result.returncode, 0)
        TEST.assertIn("SHA256SUMS.txt mismatch", result.stderr)
        TEST.assertEqual((output / package.MANIFEST).read_bytes(), b"")

        # Keep the class definitions and method IDs and repair both DEX checksums.
        # A virtual call in place of one of the three static queries must still fail.
        parsed = package.GameplayDex(target)
        caller = ("Game_NextTurnUpdate", "updateCities", "(I)V")
        for at, op in parsed.instructions(caller):
            if op in (0x71, 0x77):
                method = parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0])
                if method[0] == build.P + build.CITIES + ";" and method[1] == "value":
                    parsed.b[at] = op - 3
                    break
        else:
            raise AssertionError("Missing city query")
        parsed.save(target)
        with TEST.assertRaisesRegex(ValueError, "expected 3 calls"):
            package.GameplayDex(target)

        # Preserve copyQueued itself and its other callers. Only the Wave
        # constructor's virtual call is removed or converted to invoke-static.
        parsed = package.GameplayDex(dex)
        caller = (package.WAVE, "<init>", f"(IID{build.P}{build.WIDTH};)V")
        queued = (build.P + build.WIDTH + ";", "copyQueued", "()Ljava/util/List;")
        for at, op in parsed.instructions(caller):
            if op in (0x6e, 0x74) and parsed.method(struct.unpack_from("<H", data, at + 2)[0]) == queued:
                break
        else:
            raise AssertionError("Missing Wave.copyQueued invocation")
        for replacement in (bytes(6), bytes([op + 3]) + data[at + 1:at + 6]):
            parsed.b[at:at + 6] = replacement
            parsed.save(target)
            with TEST.assertRaisesRegex(ValueError, "expected 1 calls.*copyQueued.*found 0"):
                package.GameplayDex(target)
        check_periodic_mutations(dex, target)
    for owner in sorted(ADDED):
        check_definition(dex, package.GameplayDex, owner)


def check_periodic_mutations(dex, target):
    parsed = package.GameplayDex(dex)
    for caller, name, count in (
        (package.RELATIONS, "getCivRelation_OfCivB", 2),
        (package.OCCUPATION, "getProvince", 22),
    ):
        sites = [at for at, op in parsed.instructions(caller) if op in (0x6e, 0x74)
                 and parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0])[1] == name]
        TEST.assertEqual(len(sites), count)
        at = sites[0]
        original = parsed.b[at:at + 6]
        parsed.b[at:at + 6] = bytes(6)
        parsed.save(target)
        with TEST.assertRaisesRegex(ValueError, f"expected {count} calls.*{name}.*found {count - 1}"):
            package.GameplayDex(target)
        if caller == package.RELATIONS:
            # Same count, but the reverse direction is read twice.
            parsed.b[at:at + 6] = parsed.b[sites[1]:sites[1] + 6]
            parsed.save(target)
            with TEST.assertRaisesRegex(ValueError, "both directions"):
                package.GameplayDex(target)
        parsed.b[at:at + 6] = original


class BuildTests(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.s23.main()
            previous = main.call_args.kwargs
            build.main()
            options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s24")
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
        with self.assertRaisesRegex(ValueError, "Missing v399s24 class definitions"):
            package.GameplayDex(OLD / package.DEX)
        self.assertTrue(build.base.historical_release(OLD / package.DEX, "v399s24"))
        result = cli("package_v399s24.py", "--verify", "--output", OLD)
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
        parser.error("Supply both --baseline s23 and --smali s24")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        for check in (check_boundary, check_hooks):
            suite.addTest(unittest.FunctionTestCase(lambda check=check: check(args.baseline, args.smali)))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_package(args.dex)))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
