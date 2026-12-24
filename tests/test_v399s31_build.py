"""Check the s30 upgrade boundary, reversible advance edits, DEX and phone archive."""
import argparse
from hashlib import sha256
from pathlib import Path
import shutil
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import build_v399s31 as build
import package_v399s31 as package
from test_v399s19_build import check_definition, cli

OLD = ROOT / "release/v399s30"
OWNERS = {"PlanOrders", "BattlePlans", "Pace399s20", "Land397l", "Advance399s19", "CampaignOps"}
ADDED = {"PlayerMomentum399s31", "PlayerMomentum399s31$Garrison", "AiVacancy399s28$Survey"}
MODIFIED = OWNERS | {"AiGap399s28", "AiVacancy399s28", "AiVacancy399s28$Scout",
                     "AiVacancy399s28$Post", "AiVacancy399s28$Target"}
ARGS = None


class Build(unittest.TestCase):
    def test_input(self):
        with patch.object(build.s29.base, "main") as start:
            build.s30.main()
            old = start.call_args.kwargs
            build.main()
            new = start.call_args.kwargs
        self.assertEqual(new["version"], "v399s31")
        self.assertIs(new["post_overlay"], build.post_overlay)
        self.assertEqual(set(build.TARGETS), OWNERS)
        self.assertEqual(new["extra_sources"], old["extra_sources"] +
                         [build.GAMEPLAY / "PlayerMomentum399s31.java"])
        expected = dict(old["source_overrides"])
        for name in ("AiGap399s28.java", "AiVacancy399s28.java"):
            expected[build.s29.s28.GAMEPLAY / name] = build.GAMEPLAY / name
        self.assertEqual(expected, new["source_overrides"])
        sources = new["extra_sources"]
        results = build.s29.base.apply_source_overrides([p for p in expected if p not in sources]
                                                        + sources, expected)
        self.assertEqual(len(results), len({p.name for p in results}))
        self.assertTrue(all(p.is_file() for p in results))

    def test_release_guard(self):
        with self.assertRaisesRegex(ValueError, "Missing v399s31 class definitions"):
            package.GameplayDex(OLD / "classes.dex")
        result = cli("package_v399s31.py", "--output", OLD)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Refusing a different release directory", result.stderr)

    def test_boundary(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply both smali exports")
        old, new = ARGS.baseline, ARGS.smali
        before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")} for tree in (old, new))
        def paths(names):
            return {Path(build.PKG) / (name + ".smali") for name in names}
        self.assertFalse(before - after)
        self.assertEqual(after - before, paths(ADDED))
        changed = {p for p in before if (old / p).read_bytes() != (new / p).read_bytes()}
        self.assertEqual(changed, paths(MODIFIED))
        print(len(before - changed), "identical classes,", len(changed), "changed,", len(ADDED), "added")
        build.post_overlay(new)
        build.s29.base.check_visual_calls(new)

    def test_replay(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply both smali exports")
        for eol in (b"\n", b"\r\n"):
            with TemporaryDirectory() as temp:
                stage = Path(temp)
                (stage / build.PKG).mkdir(parents=True)
                before, after = {}, {}
                for owner, module in build.TARGETS.items():
                    path = Path(build.PKG) / (owner + ".smali")
                    for tree, digests, data in ((ARGS.baseline, module.TARGETS, before),
                                                (ARGS.smali, module.PATCHED, after)):
                        lf = (tree / path).read_text(encoding="utf-8").encode()
                        self.assertEqual(sha256(lf).hexdigest(), digests[owner])
                        data[stage / path] = lf.replace(b"\n", eol)
                    (stage / path).write_bytes(before[stage / path])
                    self.assertEqual(module.restore(owner, after[stage / path].decode()).encode(),
                                     before[stage / path])
                build.patch_all(stage)
                with patch.object(Path, "write_bytes", side_effect=AssertionError("rewrote files")):
                    build.patch_all(stage)
                self.assertEqual(after, {p: p.read_bytes() for p in after})
                for path, data in after.items():
                    for damaged in (before[path], data + b"#", b"#\n#\r\n" + data):
                        path.write_bytes(damaged)
                        with self.assertRaises(ValueError), patch.object(
                                Path, "write_bytes", side_effect=AssertionError("partial write")):
                            build.patch_all(stage)
                        path.write_bytes(data)

    def test_dex(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply the new DEX")
        for name in sorted(ADDED):
            check_definition(ARGS.dex, package.GameplayDex, name)
        # Keep the method ID and code but remove the static flag on a required hook.
        dex = package.GameplayDex(ARGS.dex)
        with TemporaryDirectory() as temp:
            bad = Path(temp) / "classes.dex"
            pos = dex.direct_flags_offset((build.player.H, "follow", build.player.FOLLOW))
            self.assertTrue(dex.b[pos] & 8)
            dex.b[pos] ^= 8
            dex.save(bad)
            with self.assertRaisesRegex(ValueError, "Missing static implementation"):
                package.GameplayDex(bad)

    def test_archive(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply the new DEX")
        with TemporaryDirectory() as temp:
            folder = Path(temp)
            shutil.copyfile(ARGS.dex, folder / "classes.dex")
            for flags in ((), ("--verify",)):
                result = cli("package_v399s31.py", "--output", folder, *flags)
                self.assertEqual(result.returncode, 0, result.stderr)
            with ZipFile(OLD / "AoC2_v399s30_PATCH.zip") as old, ZipFile(folder / package.PATCH) as new:
                self.assertEqual(len(new.namelist()), 22)
                self.assertEqual(new.namelist(), old.namelist())
                self.assertEqual([p for p in new.namelist() if new.read(p) != old.read(p)], ["classes.dex"])
                self.assertEqual(new.read("classes.dex"), ARGS.dex.read_bytes())
            entries = (*package.previous.ENTRIES, package.PATCH)
            sums = "".join(f"{sha256((folder / p).read_bytes()).hexdigest()}  {p}\n" for p in entries)
            self.assertEqual((folder / "SHA256SUMS.txt").read_bytes(), sums.encode())
            with ZipFile(folder / package.PATCH, "a") as archive:
                archive.writestr("obsolete", b"")
            result = cli("package_v399s31.py", "--output", folder, "--verify")
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Unexpected ZIP entries", result.stderr)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "dex"):
        parser.add_argument("--" + name, type=Path, required=True)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest], warnings="ignore")
