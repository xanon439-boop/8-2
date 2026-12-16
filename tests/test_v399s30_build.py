"""Check the exact s29 upgrade, reversible smali edit, DEX and phone archive."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import shutil
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import build_v399s30 as build
import package_v399s30 as package
from test_v399s19_build import cli

OLD = ROOT / "release/v399s29"
OCC = build.occupation
OWNERS = {"Occ340", "OccMap340", "Alert352"}
ARGS = None


class Build(unittest.TestCase):
    def test_input(self):
        with patch.object(build.s29.base, "main") as start:
            build.s29.main()
            old = start.call_args.kwargs
            build.main()
            new = start.call_args.kwargs
        self.assertEqual(new["version"], "v399s30")
        self.assertIs(new["post_overlay"], build.post_overlay)
        for key in ("extra_sources", "source_overrides"):
            self.assertEqual(old[key], new[key])
        self.assertEqual(set(OCC.TARGETS), OWNERS)
        self.assertEqual(set(OCC.PATCHED), OWNERS)

    def test_release_guard(self):
        with self.assertRaisesRegex(ValueError, "Obsolete occupation"):
            package.GameplayDex(OLD / "classes.dex")
        result = cli("package_v399s30.py", "--output", OLD)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Refusing a different release directory", result.stderr)

    def test_boundary(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply both smali exports")
        old, new = ARGS.baseline, ARGS.smali
        before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")} for tree in (old, new))
        self.assertEqual(before, after)
        changed = {p for p in before if (old / p).read_bytes() != (new / p).read_bytes()}
        self.assertEqual(changed, {Path(OCC.PKG) / (name + ".smali") for name in OWNERS})
        print(len(before - changed), "identical classes, 3 changed, none added or removed")
        code = (new / OCC.PKG / "Occ340.smali").read_text(encoding="utf-8")
        for forbidden in ("->setCivID(", "revolt(", "armyOf(", "iget v1, v9, " +
                          build.s29.P + "Save_Provinces_GameData;->occHigh341:I"):
            self.assertNotIn(forbidden, code)
        build.post_overlay(new)
        build.s29.base.check_visual_calls(new)

    def test_replay(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply both smali exports")
        for eol in (b"\n", b"\r\n"):
            with TemporaryDirectory() as temp:
                stage = Path(temp)
                (stage / OCC.PKG).mkdir(parents=True)
                before, after = {}, {}
                for owner in OWNERS:
                    path = Path(OCC.PKG) / (owner + ".smali")
                    for tree, digests, data in ((ARGS.baseline, OCC.TARGETS, before),
                                                (ARGS.smali, OCC.PATCHED, after)):
                        lf = (tree / path).read_text(encoding="utf-8").encode()
                        self.assertEqual(sha256(lf).hexdigest(), digests[owner])
                        data[stage / path] = lf.replace(b"\n", eol)
                    (stage / path).write_bytes(before[stage / path])
                    self.assertEqual(OCC.restore(owner, after[stage / path].decode()).encode(),
                                     before[stage / path])
                OCC.patch_all(stage)
                with patch.object(Path, "write_bytes", side_effect=AssertionError("rewrote files")):
                    OCC.patch_all(stage)
                self.assertEqual(after, {p: p.read_bytes() for p in after})
                for path, data in after.items():
                    for damaged in (before[path], data + b"#", b"#\n#\r\n" + data):
                        path.write_bytes(damaged)
                        with self.assertRaises(ValueError), patch.object(
                                Path, "write_bytes", side_effect=AssertionError("partial write")):
                            OCC.patch_all(stage)
                        path.write_bytes(data)

    def test_dex(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply the new DEX")
        dex = package.GameplayDex(ARGS.dex)
        with TemporaryDirectory() as temp:
            bad = Path(temp) / "classes.dex"
            for caller in package.HINTS:
                warning = OCC.EDITS[caller[0]][0][1]
                literal = json.loads(warning).encode()
                self.assertEqual(dex.b.count(literal), 1)
                pos = dex.b.index(literal) + len(literal) - 1
                dex.b[pos] ^= 1
                dex.save(bad)  # Valid DEX header with a stale warning.
                with self.assertRaisesRegex(ValueError, "Missing occupation warning"):
                    package.GameplayDex(bad)
                dex.b[pos] ^= 1

    def test_archive(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply the new DEX")
        with TemporaryDirectory() as temp:
            folder = Path(temp)
            shutil.copyfile(ARGS.dex, folder / "classes.dex")
            for flags in ((), ("--verify",)):
                result = cli("package_v399s30.py", "--output", folder, *flags)
                self.assertEqual(result.returncode, 0, result.stderr)
            with ZipFile(OLD / package.previous.PATCH) as old, ZipFile(folder / package.PATCH) as new:
                self.assertEqual(len(new.namelist()), 22)
                self.assertEqual(new.namelist(), old.namelist())
                self.assertEqual([p for p in new.namelist() if new.read(p) != old.read(p)], ["classes.dex"])
                self.assertEqual(new.read("classes.dex"), ARGS.dex.read_bytes())
            entries = (*package.previous.ENTRIES, package.PATCH)
            sums = "".join(f"{sha256((folder / p).read_bytes()).hexdigest()}  {p}\n" for p in entries)
            self.assertEqual((folder / "SHA256SUMS.txt").read_bytes(), sums.encode())
            with ZipFile(folder / package.PATCH, "a") as archive:
                archive.writestr("obsolete", b"")
            result = cli("package_v399s30.py", "--output", folder, "--verify")
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Unexpected ZIP entries", result.stderr)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "dex"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest], warnings="ignore")
