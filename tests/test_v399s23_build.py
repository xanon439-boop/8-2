"""Check v399s23 source selection, s22/s23 smali boundaries, replay and packaging."""
import argparse
from pathlib import Path
import shutil
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / "scripts"), str(ROOT / "tests")]
import build_v399s23 as build
import v399s20_pace as pace
import v399s23_assault as assault
from package_v399s23 import GameplayDex
from test_v399s19_build import check_definition, cli

PKG = Path(build.PKG)
JAVA = {
    "StartupScenario399s10": "v399s10-startup",
    "AiSupplyBudget399s13": "v399s13-supply-ai",
    "AiForceProd399s15": "v399s15-complete",
    "TurnPerf399s15": "v399s15-complete",
    "AiBreakthrough399s20": "v399s20-gameplay",
    "ArmyStock399s20": "v399s20-gameplay",
}
PATCHED = {"CountryChart399s22", "CountryData399s22", "CampaignTrade$Market",
           "TradeInfluence399s", "MaterialAllocation", "ResearchSettlement",
           "Ai318", "DivisionAi", "AiAssault288", "Menu_Games", "CFG",
           "Menu_CreateNewGame_Top", "Menu_CreateNewGame_Options_v2", "Menu_InitGame"}
ADDED = "AiRefit399s23"
COMPILED = JAVA.keys() | {ADDED}
THRESHOLD = "openingThreshold399s23()D"


def check_boundary(baseline, smali):
    before, after = ({p.relative_to(tree) for p in tree.rglob("*.smali")}
                     for tree in (baseline, smali))
    required = {PKG / (owner + ".smali") for owner in JAVA.keys() | PATCHED | {"AoCGame"}}
    missing = required - (before & after)
    if missing:
        raise AssertionError(f"Incomplete smali exports: {sorted(missing)}")
    if any(path.parent == PKG and path.stem.split("$", 1)[0] == ADDED for path in before):
        raise AssertionError("Expected a pre-refit s22 baseline")
    changed = set()
    for path in sorted(before | after):
        if (path in before and path in after
                and (baseline / path).read_bytes() == (smali / path).read_bytes()):
            continue
        if path.parent != PKG or (path.stem not in PATCHED and path.stem.split("$", 1)[0] not in COMPILED):
            raise AssertionError(f"Unexpected smali change: {path}")
        changed.add(path.stem)
    unchanged = (COMPILED | PATCHED) - changed
    if unchanged:
        raise AssertionError(f"Missing s23 changes: {sorted(unchanged)}")
    print(f"{len(before | after) - len(changed)} byte-identical files, changed: {sorted(changed)}")


def check_hooks(baseline, smali):
    # Recreate the smali edits from s22 with the new Java implementations.
    with TemporaryDirectory() as temp:
        staging = Path(temp)
        (staging / PKG).mkdir(parents=True)
        for owner in PATCHED | COMPILED:
            path = PKG / (owner + ".smali")
            source = baseline if owner in PATCHED else smali
            shutil.copyfile(source / path, staging / path)
        build.patch_all(staging)
        for owner in PATCHED:
            path = PKG / (owner + ".smali")
            if (staging / path).read_bytes() != (smali / path).read_bytes():
                raise AssertionError(f"Unexpected patch output: {path}")

    def reject_write(path, *args, **kwargs):
        raise AssertionError(f"Patch replay attempted to write {path}")

    with patch.object(Path, "write_text", reject_write), patch.object(Path, "write_bytes", reject_write):
        for _ in range(2):
            build.post_overlay(smali)
    build.base.check_visual_calls(smali)


def check_icons(baseline, smali):
    path = PKG / "Menu_InitGame.smali"
    previous = (baseline / path).read_text(encoding="utf-8")
    current = (smali / path).read_text(encoding="utf-8")
    before = "Images;->nuclear_weapons:I"
    after = "Images;->Bunker:I"
    test = unittest.TestCase()
    for text in (previous, current):
        test.assertEqual(text.count(before), 1)
        test.assertEqual(text.count(after), 1)
    test.assertEqual(previous.partition(before)[0], current.partition(before)[0])
    test.assertEqual(previous.partition(after)[2], current.partition(after)[2])
    block = current.partition(before)[2].partition(after)[0]
    legacy, alternate, fallback = '"icons/b_bunker.png"', '"icons/bBunker.png"', '"icons/b_fort.png"'
    test.assertNotIn(alternate, previous)
    test.assertEqual(current.count(alternate), 1)
    test.assertEqual(block.count(legacy), 2)
    test.assertEqual(block.count(fallback), 1)
    test.assertLess(block.rindex(legacy), block.index(alternate))
    test.assertLess(block.index(alternate), block.index(fallback))
    # The s10 cold loading hook in draw() must remain installed and replayable.
    test.assertEqual(build.base.v399s10_startup.init_game(current), current)


def check_attack_thresholds(smali):
    text = (smali / PKG / "ArmyStock399s20.smali").read_text(encoding="utf-8")
    methods = {}
    for block in text.split("\n.method ")[1:]:
        header, _, body = block.partition("\n")
        lines = (line.partition("#")[0].strip() for line in body.partition(".end method")[0].splitlines())
        methods[header.split()[-1]] = [line for line in lines if line and not line.startswith(".")]
    owner = build.P + "ArmyStock399s20;->"
    unit = build.P + "DivisionModel$Division;"
    equipped = owner + f"equipped({unit}D)Z"
    if methods[THRESHOLD] != ["const-wide v0, 0x3fe999999999999aL", "return-wide v0"]:
        raise AssertionError("Expected 80% opening threshold")
    ready = methods[f"ready({unit})Z"]
    if ready[:3] != ["invoke-static {}, " + owner + THRESHOLD, "move-result-wide v0",
                     "invoke-static {p0, v0, v1}, " + equipped]:
        raise AssertionError("New attack must check the opening threshold")
    ongoing = methods[f"continueAttack({build.P}DivisionCombat$Job;{build.P}DivisionModel$State;)Z"]
    index = ongoing.index("const-wide v5, 0x3fe6666666666666L")
    if ongoing[index + 1] != "invoke-static {v4, v5, v6}, " + equipped:
        raise AssertionError("Expected 70% for continuing combat")


def check_assault_replay(baseline, smali):
    """Ensure the new scorer cannot hide a damaged or incomplete s20 pace hook."""
    with TemporaryDirectory() as temp:
        root = Path(temp)
        for owner, _, _, _, _ in pace.TARGETS:
            path = PKG / (owner + ".smali")
            shutil.copyfile(baseline / path, root / path.name)
        pace.patch_all(root)
        assault.patch_all(root)
        target = root / "AiAssault288.smali"
        text = target.read_text(encoding="utf-8")
        test = unittest.TestCase()
        test.assertEqual(text, (smali / PKG / target.name).read_text(encoding="utf-8"))
        test.assertEqual(text.count(assault.NEW), 1)
        test.assertEqual(text.count(pace.BEST + pace.SKIP), 1)
        test.assertLess(text.index(assault.NEW), text.index(pace.SKIP))
        with patch.object(Path, "write_bytes", side_effect=AssertionError("unexpected replay write")):
            for _ in range(2):
                pace.patch_all(root)
                assault.patch_all(root)
        for bad in (
            text.replace(assault.EXPANDED, assault.REGISTERS),
            text.replace(assault.NEW, assault.OLD),
            text.replace("v44, v27", "v44, v28"),
            text.replace(pace.SKIP, ""),
            text.replace(pace.SKIP, pace.SKIP * 2),
            text.replace(pace.BEST + pace.SKIP, pace.SKIP + pace.BEST),
        ):
            test.assertNotEqual(bad, text)
            target.write_text(bad, encoding="utf-8")
            with patch.object(Path, "write_bytes", side_effect=AssertionError("unexpected repair")):
                for module in (pace, assault):
                    with test.assertRaises(ValueError):
                        module.patch_all(root)


def check_package(dex):
    with TemporaryDirectory() as temp:
        shutil.copyfile(dex, Path(temp) / "classes.dex")
        for flags in ((), ("--verify",)):
            result = cli("package_v399s23.py", "--output", temp, *flags)
            if result.returncode or "AoC2_v399s23.zip" not in result.stdout:
                raise AssertionError(result.stderr or result.stdout)
    for owner in sorted(COMPILED | {"Menu_Games", "AiAssault288"}):
        check_definition(dex, GameplayDex, owner)


class BuildTests(unittest.TestCase):
    def test_sources(self):
        with patch.object(build.base, "main") as main:
            build.s22.main()
            previous = main.call_args.kwargs
            build.main()
            options = main.call_args.kwargs
        self.assertEqual(options["version"], "v399s23")
        self.assertIs(options["post_overlay"], build.post_overlay)
        src = ROOT / "src"
        self.assertEqual(options["extra_sources"], previous["extra_sources"]
                         + [src / "v399s23-gameplay/AiRefit399s23.java"])
        expected = {src / folder / (owner + ".java"): src / "v399s23-gameplay" / (owner + ".java")
                    for owner, folder in JAVA.items()}
        self.assertEqual(options["source_overrides"], expected)
        sources = list(expected)
        apply = build.base.apply_source_overrides
        self.assertEqual(apply(sources, None), sources)
        self.assertEqual(apply(sources, expected), list(expected.values()))

    def test_invalid_overrides(self):
        with TemporaryDirectory() as temp:
            root = Path(temp)
            old, new, other = (root / folder / "Example.java" for folder in ("old", "new", "other"))
            for path in (old, new, other):
                path.parent.mkdir()
                path.touch()
            for inputs, source, replacement in (
                ([old], other, new), ([old], Path(old.name), new), ([old], old, old),
                ([old, old], old, new), ([old, other], old, new), ([old, new], old, new),
                ([old], old, root / new.name), ([old], old, Path(new.name)),
                ([old], old, Path(__file__).resolve()),
            ):
                with self.subTest(inputs=inputs, source=source, replacement=replacement):
                    with self.assertRaises(ValueError):
                        build.base.apply_source_overrides(inputs, {source: replacement})

    def test_threshold(self):
        with TemporaryDirectory() as temp:
            target = Path(temp) / PKG / "ArmyStock399s20.smali"
            target.parent.mkdir(parents=True)
            owner = build.P + "ArmyStock399s20;"
            original = (f".class public final {owner}\n.method static {THRESHOLD}\n"
                        "    .registers 2\n    const-wide/16 v0, 0x0\n    return-wide v0\n.end method\n"
                        ".method static caller()V\n    .registers 0\n"
                        f"    invoke-static {{}}, {owner}->{THRESHOLD}\n    return-void\n.end method\n")
            target.write_text(original, encoding="utf-8")
            entry = ("ArmyStock399s20", "openingThreshold399s23", "()D")
            self.assertIn(entry, build.ENTRY_POINTS)
            build.check_entry(Path(temp), *entry, (entry[0],))
            # Like Menu_Games, a package class may have no access flags at all.
            target.write_text(original.replace(".class public final ", ".class "), encoding="utf-8")
            build.check_entry(Path(temp), *entry, (entry[0],))
            for before, after in ((".method static", ".method private static"),
                                  (".method static", ".method public"),
                                  ("invoke-static", "# invoke-static"),
                                  ("invoke-static", "invoke-direct"), ("->" + THRESHOLD, "->other()D")):
                target.write_text(original.replace(before, after, 1), encoding="utf-8")
                with self.assertRaises(ValueError):
                    build.check_entry(Path(temp), *entry, (entry[0],))

    def test_release_guards(self):
        previous = ROOT / "release/v399s22"
        with self.assertRaisesRegex(ValueError, "Missing v399s23 class definitions.*AiRefit399s23"):
            GameplayDex(previous / "classes.dex")
        self.assertTrue(build.base.historical_release(previous / "classes.dex", "v399s23"))
        result = cli("package_v399s23.py", "--verify", "--output", previous)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Refusing a different release directory", result.stderr)
        result = cli("package_v399s22.py", "--verify")
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_boundary(self):
        with TemporaryDirectory() as temp:
            before, after = Path(temp) / "before", Path(temp) / "after"
            for tree in (before, after):
                (tree / PKG).mkdir(parents=True)
                (tree / PKG / "AoCGame.smali").write_bytes(b"same")
                for owner in JAVA.keys() | PATCHED:
                    (tree / PKG / (owner + ".smali")).write_bytes(tree.name.encode())
            (after / PKG / "AiRefit399s23.smali").touch()
            (after / PKG / "AiRefit399s23$Design.smali").touch()
            (after / PKG / "AiForceProd399s15$Task.smali").touch()
            with patch("builtins.print"):
                check_boundary(before, after)
            for path in (PKG / "CountryData399s22$Extra.smali", PKG / "AiForceProd399s15Extra.smali",
                         PKG / "CampaignTrade.smali", Path("ArmyStock399s20.smali")):
                (after / path).touch()
                with self.assertRaisesRegex(AssertionError, "Unexpected smali change"):
                    check_boundary(before, after)
                (after / path).unlink()
            (after / PKG / "AoCGame.smali").write_bytes(b"mutated")
            with self.assertRaisesRegex(AssertionError, "Unexpected smali change"):
                check_boundary(before, after)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    if bool(args.baseline) != bool(args.smali):
        parser.error("Supply both --baseline s22 and --smali s23")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        for check in (check_boundary, check_hooks, check_assault_replay, check_icons):
            suite.addTest(unittest.FunctionTestCase(lambda check=check: check(args.baseline, args.smali)))
        suite.addTest(unittest.FunctionTestCase(lambda: check_attack_thresholds(args.smali)))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_package(args.dex)))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
