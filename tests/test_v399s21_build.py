"""Exercise s21 overlay guards and optionally check --smali and --dex exports."""
import argparse
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
sys.path.insert(0, str(ROOT / "tests"))
import build_v399s21 as build
import package_v399s18 as package
from package_v399s21 import GameplayDex
from test_v399s19_build import check_definition, cli, invoke

COMBAT = ("LandBalance399s20", "AiBreakthrough399s20", "Pace399s20",
          "PlayerAdvance399s20", "CombatWear399s20", "ArmyStock399s20")
PANEL = ("Spectator399s20", "ObserverCountry399s20", "ObserverEconomy399s20",
         "ObserverForces399s20")
OVERVIEW = "Spectator399s21"


class BuildTests(unittest.TestCase):
    def test_sources_and_replay_order(self):
        with patch.object(build.previous.base, "main") as main:
            build.main()
        options = main.call_args.kwargs
        src = ROOT / "src"
        self.assertEqual(options["version"], "v399s21")
        self.assertEqual(build.OWNERS, COMBAT + (OVERVIEW,))
        self.assertEqual(options["extra_sources"], sorted([
            *(src / "v399s19-gameplay").glob("*.java"),
            *(src / "v399s20-gameplay" / (owner + ".java") for owner in COMBAT),
            *(src / "v399s21-gameplay").glob("*.java"),
        ]))

        steps = []
        modules = ["v399s20_" + name for name in ("balance", "ai", "pace", "advance", "wear", "stock")]
        replay = modules + ["v399s21_spectator", "check"]
        with patch.object(build.previous, "patch_all", lambda _: steps.append("s19")), \
                patch.object(build, "import_module") as load, \
                patch.object(build, "check_gameplay_calls", lambda _: steps.append("check")):
            load.return_value.patch_all.side_effect = lambda _: steps.append(load.call_args.args[0])
            options["post_overlay"](None)
            build.patch_all(None)
        self.assertEqual(steps, ["s19"] + replay * 2)

    def test_release_guards(self):
        for version in ("v399s9", "v399s15", "v399s18", "v399s19", "v399s20"):
            dest = ROOT / "release" / version
            self.assertTrue(build.previous.base.historical_release(dest / "classes.dex", "v399s21"))
            result = cli("package_v399s21.py", "--verify", "--output", dest)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("Refusing a different release directory", result.stderr)
        self.assertEqual(len(package.ASSETS), 22)
        self.assertEqual(package.PART_SIZE, 3 * 1024 * 1024)
        result = cli("package_v399s20.py", "--verify")
        self.assertEqual(result.returncode, 0, result.stderr)
        with self.assertRaisesRegex(ValueError, "retired spectator type"):
            package.inputs(ROOT / "release/v399s20", GameplayDex)
        with self.assertRaisesRegex(ValueError, "Missing v399s21 class definitions") as error:
            package.inputs(ROOT / "release/v399s19", GameplayDex)
        for owner in build.OWNERS:
            self.assertIn(owner, str(error.exception))

    def test_type_ids_and_arrays(self):
        dex = GameplayDex.__new__(GameplayDex)
        dex.tids = 1
        for owner in ("AllyRelief399s19$Route", COMBAT[0] + "$Item", OVERVIEW + "$Item"):
            dex.type = lambda _: "[[" + build.P + owner + ";"
            self.assertIn(owner, dex.required_classes)
        for owner in PANEL:
            for part in (build.P + owner + ";", "[[" + build.P + owner + "$Inner;"):
                dex.type = lambda _: part
                with self.assertRaisesRegex(ValueError, "retired spectator type.*" + owner):
                    _ = dex.required_classes

    def test_call_graph(self):
        with TemporaryDirectory() as temp:
            smali = Path(temp)
            root = smali / build.PKG
            root.mkdir(parents=True)

            def write(owner, body="", visibility="public", extra=""):
                (root / (owner + ".smali")).write_text(
                    f".class public {build.P}{owner};\n.super Ljava/lang/Object;\n"
                    f".method {visibility} static run()V\n    .registers 1\n"
                    f"    {body}\n    return-void\n.end method\n{extra}", encoding="utf-8")

            # Only the s21 class is called from the game. A private method links to s20.
            first = COMBAT[0]
            write("Game", invoke(OVERVIEW))
            direct = f"invoke-direct/range {{v0 .. v0}}, {build.P}{OVERVIEW};->load()V"
            load = (".method private load()V\n    .registers 1\n    " + invoke(first)
                    + "\n    return-void\n.end method\n")
            write(OVERVIEW, direct, extra=load)
            for caller, target in zip(COMBAT, COMBAT[1:]):
                write(caller, invoke(target))
            write(COMBAT[-1])
            build.check_gameplay_calls(smali)

            write(OVERVIEW, extra=load)
            with self.assertRaisesRegex(ValueError, "No reachable gameplay hook.*" + first):
                build.check_gameplay_calls(smali)
            write(OVERVIEW, direct.replace("direct", "static"), extra=load)
            with self.assertRaisesRegex(ValueError, "missing accessible static.*load"):
                build.check_gameplay_calls(smali)
            write(OVERVIEW, direct, extra=load)
            write("Game", "# " + invoke(OVERVIEW))
            for caller in (COMBAT[0] + "$Inner", OVERVIEW + "$Inner"):
                write(caller, invoke(OVERVIEW))
            with self.assertRaisesRegex(ValueError, "No reachable gameplay hook.*" + OVERVIEW):
                build.check_gameplay_calls(smali)
            write("Game", invoke(OVERVIEW).replace("()V", "(I)V"))
            with self.assertRaisesRegex(ValueError, "missing accessible static"):
                build.check_gameplay_calls(smali)
            write("Game", invoke(OVERVIEW))
            write(OVERVIEW, direct, visibility="private", extra=load)
            with self.assertRaisesRegex(ValueError, "missing accessible static"):
                build.check_gameplay_calls(smali)
            write(OVERVIEW, direct, extra=load)
            for owner in PANEL:
                write("Stale", extra=f".field stale:[[{build.P}{owner}$Inner;\n")
                with self.assertRaisesRegex(ValueError, "retired spectator type.*" + owner):
                    build.check_gameplay_calls(smali)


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
    targets = {"AllyRelief399s19$Route", *build.OWNERS}
    for index in range(dex.tids):
        descriptor = dex.type(index).lstrip("[")
        if descriptor.startswith(build.P) and ("399s20" in descriptor or "399s21" in descriptor):
            targets.add(descriptor[len(build.P):-1])
    for name in sorted(targets):
        check_definition(path, GameplayDex, name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--dex", type=Path)
    args = parser.parse_args()
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(BuildTests)
    if args.smali:
        suite.addTest(unittest.FunctionTestCase(lambda: check_export(args.smali),
                                                description="Check gameplay calls and replay s21 twice"))
    if args.dex:
        suite.addTest(unittest.FunctionTestCase(lambda: check_dex(args.dex),
                                                description="Reject missing gameplay class definitions"))
    sys.exit(not unittest.TextTestRunner().run(suite).wasSuccessful())
