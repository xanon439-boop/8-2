"""Test s22 guards and optionally compare --baseline s21 with --smali s22 and check --dex."""
import argparse
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / "scripts"), str(ROOT / "tests")]
import build_v399s22 as build
from package_v399s22 import GameplayDex
from test_v399s19_build import check_definition, cli

PACKAGE = Path(build.PKG)


def check_boundary(baseline, smali):
    def inventory(tree):
        files = {path.relative_to(tree) for path in tree.rglob("*.smali")}
        for name in ("AoCGame", "Spectator399s21"):
            if PACKAGE / (name + ".smali") not in files:
                raise AssertionError(f"Incomplete export {tree}: missing {name}")
        return files

    before, after = inventory(baseline), inventory(smali)
    if any(PACKAGE / (name + ".smali") in before for name in (build.CHART, build.DATA)):
        raise AssertionError("Expected a pre-chart s21 baseline")
    unchanged = 0
    for path in sorted(before | after):
        if path.parent == PACKAGE and path.stem.split("$", 1)[0] in build.VISUAL:
            continue
        if path not in before or path not in after or (baseline / path).read_bytes() != (smali / path).read_bytes():
            raise AssertionError(f"Unexpected smali change: {path}")
        unchanged += 1
    print(f"{unchanged} smali files outside the spectator chart are byte-identical")


def check_export(smali):
    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Patch replay attempted to write {path}")

    with patch.object(Path, "write_bytes", reject_write), patch.object(Path, "write_text", reject_write):
        for _ in range(2):
            build.post_overlay(smali)


class BuildTests(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.main()
        options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s22")
        self.assertIs(options["post_overlay"], build.post_overlay)
        src = ROOT / "src"
        self.assertEqual(options["extra_sources"], sorted([
            *(src / "v399s19-gameplay").glob("*.java"),
            *(src / "v399s20-gameplay" / (owner + ".java") for _, owner in build.s21.COMBAT),
            *(src / "v399s22-visual" / (owner + ".java") for owner in
              ("Spectator399s21", "CountryChart399s22", "CountryData399s22")),
        ]))

    def test_release_guards(self):
        for version in ("v399s9", "v399s15", "v399s18", "v399s19", "v399s20", "v399s21"):
            dest = ROOT / "release" / version
            self.assertTrue(build.base.historical_release(dest / "classes.dex", "v399s22"))
            result = cli("package_v399s22.py", "--verify", "--output", dest)
            self.assertIn("Refusing a different release directory", result.stderr)
            self.assertNotEqual(result.returncode, 0)
        result = cli("package_v399s21.py", "--verify")
        self.assertEqual(result.returncode, 0, result.stderr)
        with self.assertRaisesRegex(ValueError, "Missing v399s22 class definitions") as error:
            GameplayDex(ROOT / "release/v399s21/classes.dex")
        for owner in (build.CHART, build.DATA):
            self.assertIn(owner, str(error.exception))

    def test_boundary(self):
        with TemporaryDirectory() as temp:
            baseline, smali = Path(temp) / "baseline", Path(temp) / "candidate"
            for tree in (baseline, smali):
                (tree / PACKAGE).mkdir(parents=True)
                for owner in ("AoCGame", "Spectator399s21"):
                    (tree / PACKAGE / (owner + ".smali")).write_bytes(b"original")
            (smali / PACKAGE / "CountryChart399s22$Cell.smali").write_bytes(b"new")
            with patch("builtins.print"):
                check_boundary(baseline, smali)
            for target in (smali / PACKAGE / "CountryChart399s22Extra.smali",
                           smali / "Spectator399s21.smali", smali / PACKAGE / "AoCGame.smali"):
                target.write_bytes(b"changed")
                with self.assertRaisesRegex(AssertionError, "Unexpected smali change"):
                    check_boundary(baseline, smali)
                target.unlink()

    def test_chart_calls(self):
        with TemporaryDirectory() as temp:
            root = Path(temp) / PACKAGE
            root.mkdir(parents=True)
            country = build.P + "CountryData399s22;"
            calls = (f"    invoke-static {{v0}}, {country}->read(I){country}\n"
                     f"    invoke-static/range {{v0 .. v4}}, {build.P}CountryChart399s22;"
                     f"->build({country}IIII)Ljava/util/List;\n")
            for owner, name, proto in build.ENTRY_POINTS:
                (root / (owner + ".smali")).write_text(
                    f".class final {build.P}{owner};\n.method static {name}{proto}\n"
                    + (calls if owner == build.OVERVIEW else "") + ".end method\n", encoding="utf-8")
            build.check_chart(Path(temp))
            entry = root / (build.OVERVIEW + ".smali")
            original = entry.read_text(encoding="utf-8")
            for owner in (build.CHART, build.DATA):
                entry.write_text(original.replace(owner + ";->", "Wrong;->"), encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "Missing spectator fill call.*" + owner):
                    build.check_chart(Path(temp))
                entry.write_text(original, encoding="utf-8")
                target = root / (owner + ".smali")
                text = target.read_text(encoding="utf-8")
                target.write_text(text.replace(".method static", ".method private static"), encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "Missing accessible static.*" + owner):
                    build.check_chart(Path(temp))
                target.write_text(text, encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    if bool(args.baseline) != bool(args.smali):
        parser.error("Supply both --baseline and --smali for a boundary check")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        suite.addTest(unittest.FunctionTestCase(lambda: check_boundary(args.baseline, args.smali)))
        suite.addTest(unittest.FunctionTestCase(lambda: check_export(args.smali)))
    if args.dex:
        dex = GameplayDex(args.dex)
        for owner in sorted(name for name in dex.required_classes if "399s22" in name):
            suite.addTest(unittest.FunctionTestCase(
                lambda owner=owner: check_definition(args.dex, GameplayDex, owner)))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
