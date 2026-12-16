"""Replay the s22 scenario patch, then run a full DEX export with Noto Sans CJK SC.

Use --baseline and --smali for the two --keep-smali directories. --jar is
the game-only export produced by tests/v399s20/Convert.java.
"""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import v399s23_scenario as scenario

ARGS = None
PACKAGE = Path(scenario.PKG)
TARGETS = ("Menu_Games", "CFG", "Menu_CreateNewGame_Top", "Menu_CreateNewGame_Options_v2")
UNTOUCHED = ("Game", "Game_Scenarios", "ScenarioIndex399s", "ScenarioMapFiles", "SaveManager",
             "Menu_LoadGame", "StartupSave399s10", "StartupMenu399s10", "Pick368", "Kr373", "StartupFlow399s10")


def bodies(root, names):
    return {name: (root / PACKAGE / (name + ".smali")).read_bytes() for name in names}


class Scenario(unittest.TestCase):
    def test_packaged_opening(self):
        root = ROOT / "assets/map/Earth/scenarios/kaissreich"
        info = json.loads((root / "kaissreich_INFO.json").read_text(encoding="utf-8"))["Data_Scenario_Info"][0]
        bookmark = json.loads((root / "kaissreich_BOOKMARK.json").read_text(encoding="utf-8"))
        self.assertEqual((info["Name"], info["Year"], info["Month"], info["Day"]),
                         ("世界大战的遗产", 1936, 1, 1))
        self.assertEqual((bookmark["title"], bookmark["date"]), (info["Name"], "1936年1月1日"))
        self.assertTrue((root / "kaissreich").stat().st_size)

    def test_patch(self):
        if ARGS is None:
            self.skipTest("Supply s22 and s23 --keep-smali directories")
        before = bodies(ARGS.baseline, TARGETS)
        after = bodies(ARGS.smali, TARGETS)
        for name in UNTOUCHED:
            self.assertEqual(bodies(ARGS.baseline, [name]), bodies(ARGS.smali, [name]), name)
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / PACKAGE
            folder.mkdir(parents=True)
            paths = {name: folder / (name + ".smali") for name in TARGETS}
            for name, path in paths.items():
                self.assertNotEqual(before[name], after[name])
                path.write_bytes(before[name])
            scenario.patch_all(Path(tmp))
            self.assertEqual(bodies(Path(tmp), TARGETS), after)
            scenario.patch_all(folder)
            self.assertEqual(bodies(Path(tmp), TARGETS), after)
            # Reject a mixed tree and either generation with a drifted method.
            # No earlier file may have been committed on failure.
            for source in (before, after):
                for name, path in paths.items():
                    for entry, content in source.items():
                        paths[entry].write_bytes(content)
                    bad = source[name].replace(b".registers ", b".registers 1", 1)
                    self.assertNotEqual(bad, source[name])
                    for replacement in (bad, (before if source is after else after)[name]):
                        path.write_bytes(replacement)
                        saved = bodies(Path(tmp), TARGETS)
                        with self.assertRaises(ValueError):
                            scenario.patch_all(Path(tmp))
                        self.assertEqual(bodies(Path(tmp), TARGETS), saved)
        self.assertEqual(after["CFG"].count(b"->prepareNewGame(Z)Z"), 1)
        self.assertEqual(after["Menu_CreateNewGame_Options_v2"].count(b"->setClickable(Z)V"), 2)
        chooser = bodies(ARGS.smali, ["StartupScenario399s10"])["StartupScenario399s10"]
        for stale in (b"->libraryTitle:", b"->sandboxTitle:", b"->eCHOOSE_SCENARIO:", b"->eSELECT_MAP_TYPE:"):
            self.assertNotIn(stale, chooser)

    def test_export(self):
        if ARGS is None:
            self.skipTest("Supply --jar, --api, --gdx and --output")
        jdk = Path(os.environ.get("JAVA_HOME", ROOT.parent / "aoc2_tools/jdk-17.0.21.1+2")) / "bin"
        ARGS.output.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="scenario23-", dir=ARGS.output) as tmp:
            # The Android-only font generator is referenced by unrelated methods of CFG.
            font = Path(tmp) / "FreeTypeFontGenerator.java"
            font.write_text("package com.badlogic.gdx.graphics.g2d.freetype; "
                            "public class FreeTypeFontGenerator { public static class FreeTypeFontParameter {} }",
                            encoding="utf-8")
            cp = os.pathsep.join(map(str, (ARGS.gdx, ARGS.jar, ARGS.api)))
            sources = [ROOT / "tests/v399s23" / name for name in ("ScenarioProbe.java", "ScenarioRender.java")]
            subprocess.run([shutil.which("javac", path=str(jdk)) or "javac", "--release", "8",
                            "-encoding", "UTF-8", "-cp", cp, "-d", tmp, *sources, font], check=True)
            command = [shutil.which("java", path=str(jdk)) or "java", "-ea", "-Xverify:all",
                       "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-cp",
                       os.pathsep.join(map(str, (tmp, ARGS.jar, ARGS.gdx)))]
            prefix = scenario.PKG.replace("/", ".") + "."
            subprocess.run([*command, prefix + "ScenarioProbe", tmp, ROOT / "assets"], check=True, timeout=90)
            (Path(tmp) / PACKAGE / "CFG.class").unlink()
            subprocess.run([*command, prefix + "ScenarioConfirmation"], check=True, timeout=60)
            image = Path(tmp) / "1280x588-scenario.png"
            image.replace(ARGS.output / image.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("baseline", "smali", "jar", "api", "gdx", "output"):
        parser.add_argument("--" + name, required=True, type=Path)
    ARGS, rest = parser.parse_known_args()
    unittest.main(argv=[sys.argv[0], *rest])
