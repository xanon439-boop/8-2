"""Verify source selection, exact s27 upgrade, DEX hook sites and ZIP contents."""
import argparse
import hashlib
from pathlib import Path
import re
import shutil
import struct
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import build_v399s28 as build
import package_v399s28 as package
from test_v399s19_build import check_definition, cli
from test_v399s27_build import paths

OLD = ROOT / "release/v399s27"
FRONTLINE = "assets/frontline/research.json"
RESEARCH = "assets/map/Earth/scenarios/kaissreich/kaissreich_RESEARCH.json"
ASSETS = (FRONTLINE, RESEARCH)
NEW = set(build.ADDED) | {"AiVacancy399s28$" + suffix for suffix in ("Post", "Scout", "Target")}
NEW.add("AiCommit399s28$Opposition")
ARGS = None


class Build(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.s27.main()
            before = main.call_args.kwargs
            build.main()
            after = main.call_args.kwargs
        self.assertEqual(after["version"], "v399s28")
        self.assertIs(after["post_overlay"], build.post_overlay)
        sources = after["extra_sources"]
        n = len(before["extra_sources"])
        self.assertEqual(sources[:n], before["extra_sources"])
        self.assertCountEqual(sources[n:], [build.GAMEPLAY / (name + ".java") for name in build.ADDED])
        overrides = before["source_overrides"]
        original = build.SRC / "v399s20-gameplay" / (build.STOCK + ".java")
        overrides[original] = build.GAMEPLAY / original.name
        for num, name in ((26, build.STATS), (24, build.WIDTH)):
            file = build.SRC / f"v399s{num}-gameplay" / (name + ".java")
            overrides[file] = build.GAMEPLAY / file.name
        self.assertEqual(after["source_overrides"], overrides)
        inputs = [p for p in overrides if p not in sources] + sources
        selected = build.base.apply_source_overrides(inputs, overrides)
        self.assertTrue(all(p.is_file() for p in selected))
        self.assertEqual(len(selected), len({p.name for p in selected}))
        with TemporaryDirectory() as temp, patch.object(build, "GAMEPLAY", Path(temp)):
            for name in set(build.ADDED) | {build.STOCK, "Extra"}:
                (Path(temp) / (name + ".java")).touch()
            with self.assertRaisesRegex(ValueError, "Unexpected Java"):
                build.main()

    def test_previous_release(self):
        with self.assertRaisesRegex(ValueError, "Missing v399s28 class definitions"):
            package.GameplayDex(OLD / package.DEX)
        self.assertTrue(build.base.historical_release(OLD / package.DEX, "v399s28"))
        result = cli("package_v399s28.py", "--verify", "--output", OLD)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Refusing a different release directory", result.stderr)

    def test_boundary(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply s27 and s28 smali")
        old, new = ARGS.baseline, ARGS.smali
        before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")} for tree in (old, new))
        self.assertTrue(paths(set(build.TARGETS) | {"Rules397k", build.STOCK}) <= before)
        self.assertFalse(before - after)
        self.assertEqual(paths(NEW), after - before)
        changed = {p for p in before if (old / p).read_bytes() != (new / p).read_bytes()}
        self.assertEqual(changed, paths(set(build.TARGETS) | {build.STOCK, build.STATS, build.WIDTH}))
        print(f"{len(before) - len(changed)} byte-identical smali files, "
              f"{len(changed)} changed, {len(after - before)} added")

    def test_hooks(self):
        if not ARGS or not ARGS.smali:
            self.skipTest("Supply s27 and s28 smali")
        old, new = ARGS.baseline, ARGS.smali
        with self.assertRaisesRegex(ValueError, "Conflicting"):
            build.s27.declarations(build.MODULES * 2)
        owners = NEW | set(build.TARGETS) | set(build.s27.NEW_CLASSES) | set(build.s27.s26.ADDED)
        owners.update(key[0] for key in build.s27.INSTANCE_CALLS)
        for table in (build.CALLS, build.s27.final_calls(), build.s27.s25.CALLS):
            owners.update(key[0] for key in set(table).union(*table.values()))
        with TemporaryDirectory() as temp:
            stage = Path(temp)
            (stage / build.PKG).mkdir(parents=True)
            for path in paths(owners):
                shutil.copyfile(new / path, stage / path)
            for newline in (b"\r\n", b"\n"):
                for path in paths(build.TARGETS):
                    original = (old / path).read_text(encoding="utf-8").encode()
                    (stage / path).write_bytes(original.replace(b"\n", newline))
                build.patch_all(stage)
                with patch.object(Path, "write_bytes", side_effect=AssertionError("rewrote patched tree")):
                    build.patch_all(stage)
                for name, module in build.TARGETS.items():
                    path = Path(build.PKG) / (name + ".smali")
                    source = (new / path).read_text(encoding="utf-8")
                    original = (old / path).read_text(encoding="utf-8")
                    data = source.encode().replace(b"\n", newline)
                    self.assertTrue((stage / path).read_bytes() == data, name)
                    self.assertTrue(build.restore(name, source) == original, name)
                    self.assertEqual(hashlib.sha256(original.encode()).hexdigest(), module.TARGETS[name])
                    for damaged in (data.replace(b".class", b".cless", 1),
                                    (old / path).read_bytes(), b"#\r\n#\n" + data):
                        (stage / path).write_bytes(damaged)
                        with self.assertRaises(ValueError, msg=name):
                            build.patch_all(stage)
                        self.assertTrue((stage / path).read_bytes() == damaged)
                    (stage / path).write_bytes(data)
        build.post_overlay(new)
        build.base.check_visual_calls(new)

    def test_linked_assets(self):
        with TemporaryDirectory() as temp:
            folder = Path(temp)
            linked = folder / "assets/map/Earth"
            linked.parent.mkdir(parents=True)
            other = folder / "other"
            other.mkdir()
            try:
                linked.symlink_to(other, target_is_directory=True)
            except OSError as error:
                self.skipTest(str(error))
            for flags in ((), ("--verify",)):
                result = cli("package_v399s28.py", "--output", folder, *flags)
                self.assertNotEqual(result.returncode, 0)
                self.assertIn("Refusing linked path", result.stderr)
            self.assertFalse(list(other.iterdir()))

    def test_archive(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply a DEX")
        with TemporaryDirectory() as temp:
            folder = Path(temp)
            target = folder / "classes.dex"
            patch_file = folder / "AoC2_v399s28_PATCH.zip"
            sums = folder / "SHA256SUMS.txt"
            files = {"classes.dex": ARGS.dex.read_bytes()}
            files.update({name: (ROOT / name).read_bytes() for name in ASSETS})
            files[package.SCENARIO] = (ROOT / "release/v399s28" / package.SCENARIO).read_bytes()
            with ZipFile(ROOT / "release/v399s28" / package.SCENARIO) as clean:
                self.assertEqual(len(clean.namelist()), 20)
                expanded = {"classes.dex": files["classes.dex"], FRONTLINE: files[FRONTLINE]}
                expanded.update({"assets/map/Earth/scenarios/" + n: clean.read(n) for n in clean.namelist()})
            self.assertEqual(expanded[RESEARCH], files[RESEARCH])
            self.assertFalse(any("FOCUSES" in n or "/events/" in n and n.endswith(".json") for n in expanded))
            shutil.copyfile(ARGS.dex, target)
            for flags in ((), ("--verify",)):
                result = cli("package_v399s28.py", "--output", temp, *flags)
                self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual({p.relative_to(folder).as_posix() for p in folder.rglob("*") if p.is_file()},
                             {*files, patch_file.name, sums.name})
            raw = patch_file.read_bytes()
            self.assertEqual(raw, package.archive_bytes(files))
            with ZipFile(patch_file) as archive:
                self.assertEqual(archive.namelist(), list(expanded))
                for name, data in files.items():
                    self.assertEqual((folder / name).read_bytes(), data)
                for name, data in expanded.items():
                    self.assertEqual(archive.read(name), data)
                    info = archive.getinfo(name)
                    self.assertEqual(info.date_time, (1980, 1, 1, 0, 0, 0))
                    self.assertEqual(info.create_system, 3)
                    self.assertEqual(info.external_attr, 0o100644 << 16)
                    self.assertEqual(info.compress_type, ZIP_DEFLATED)
            hashes = "".join(f"{hashlib.sha256(blob).hexdigest()}  {name}\n"
                             for name, blob in {**files, patch_file.name: raw}.items()).encode("ascii")
            self.assertEqual(sums.read_bytes(), hashes)
            sums.write_bytes(b"broken")
            with self.assertRaisesRegex(ValueError, "SHA256SUMS.txt mismatch"):
                package.verify(folder, files, raw)
            sums.write_bytes(hashes)
            for name in (*ASSETS, package.SCENARIO):
                path = folder / name
                path.unlink()
                with self.assertRaises(FileNotFoundError):
                    package.verify(folder, files, raw)
                path.write_bytes(files[name] + b" ")
                with self.assertRaisesRegex(ValueError, "File mismatch"):
                    package.verify(folder, files, raw)
                path.write_bytes(files[name])
            with ZipFile(patch_file, "a") as archive:
                archive.writestr("unexpected", b"")
            with self.assertRaisesRegex(ValueError, "Unexpected ZIP entries"):
                package.verify(folder, files, raw)
            with ZipFile(patch_file, "w") as archive:
                archive.writestr("classes.dex", files["classes.dex"])
                archive.writestr(FRONTLINE, files[FRONTLINE])
            with self.assertRaisesRegex(ValueError, "Unexpected ZIP entries"):
                package.verify(folder, files, raw)
            with ZipFile(patch_file, "a") as archive:
                for name in list(expanded)[2:]:
                    archive.writestr(name, expanded[name])
            with self.assertRaisesRegex(ValueError, "Noncanonical ZIP bytes"):
                package.verify(folder, files, raw)
            altered = {**files, FRONTLINE: files[FRONTLINE] + b" "}
            wrong = package.archive_bytes(altered)
            patch_file.write_bytes(wrong)
            with self.assertRaisesRegex(ValueError, "ZIP content mismatch"):
                package.verify(folder, files, raw)
            # Even a consistent set of local files must match the repository assets.
            (folder / FRONTLINE).write_bytes(altered[FRONTLINE])
            sums.write_bytes(package.manifest(altered, wrong))
            result = cli("package_v399s28.py", "--output", temp, "--verify")
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("File mismatch", result.stderr)
            self.assertEqual(patch_file.read_bytes(), wrong)
            result = cli("package_v399s28.py", "--output", temp)
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(patch_file.read_bytes(), raw)
            self.assertEqual(sums.read_bytes(), hashes)
            package.verify(folder, files, raw)

    def test_dex(self):
        if not ARGS or not ARGS.dex:
            self.skipTest("Supply a DEX")
        for name in sorted(NEW):
            check_definition(ARGS.dex, package.GameplayDex, name)
        parsed = package.GameplayDex(ARGS.dex)
        with TemporaryDirectory() as temp:
            target = Path(temp) / "classes.dex"
            for caller, expected in build.CALLS.items():
                for (owner, name, proto), count in expected.items():
                    method = (build.P + owner + ";", name, proto)
                    sites = [at for at, op in parsed.instructions(caller) if op in (0x71, 0x77)
                             and parsed.method(struct.unpack_from("<H", parsed.b, at + 2)[0]) == method]
                    self.assertEqual(len(sites), count)
                    if count == 0:
                        continue
                    at = sites[0]
                    parsed.b[at] -= 3
                    parsed.save(target)
                    with self.assertRaisesRegex(ValueError, f"expected {count} calls.*{re.escape(name)}.*found {count-1}"):
                        package.GameplayDex(target)
                    parsed.b[at] += 3
            parsed.b[at + 1] = 0xff
            parsed.save(target)
            with self.assertRaisesRegex(ValueError, "register"):
                package.GameplayDex(target)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "dex"):
        parser.add_argument("--" + name, type=Path)
    ARGS, rest = parser.parse_known_args()
    if bool(ARGS.baseline) != bool(ARGS.smali):
        parser.error("Supply both --baseline s27 and --smali s28")
    unittest.main(argv=[sys.argv[0], *rest], warnings="ignore")
