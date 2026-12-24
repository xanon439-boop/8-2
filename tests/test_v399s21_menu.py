"""Headless native menu regression. Supply --smali, --jar (converted DEX) and --gdx."""
import argparse
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from zipfile import ZipFile

PACKAGE = "age/of/civilizations2/jakowski/lukasz"
PROBE = Path(__file__).resolve().parent / "v399s21/MenuProbe.java"
SMALI = JAR = GDX = None


def method(name, signature):
    source = (SMALI / (name + ".smali")).read_text(encoding="utf-8")
    body = re.search(r"(?ms)^\.method [^\n]* " + re.escape(signature) + r"\s*$(.*?)^\.end method", source)
    if not body:
        raise AssertionError(f"missing {name}.{signature}")
    return body[1].replace("L" + PACKAGE + "/", "")


class NativeMenu(unittest.TestCase):
    def test_native_wiring(self):
        """Check the entry points outside the isolated JVM fixture."""
        if SMALI is None:
            self.skipTest("requires --smali")
        hud = method("Menu_InGame", "<init>()V")
        flag, suffix = hud.split("new-instance v0, Menu_InGame$4;")
        self.assertEqual(flag.count("ArrayList;->add(Ljava/lang/Object;)Z"), 7)
        self.assertIn("Menu_InGame$4;-><init>(Menu_InGame;IIZ)V", suffix.split("ArrayList;->add", 1)[0])
        self.assertIn("Map_TouchManager$11;-><init>(Map_TouchManager;)V",
                      method("Map_TouchManager", "update_ExtraAction()V"))
        manager = (SMALI / "MenuManager.smali").read_text(encoding="utf-8").replace("L" + PACKAGE + "/", "")
        for name, field in (("FlagAction", "FLAG_ACTION"), ("Options", "OPTIONS"), ("Outliner", "OUTLINER")):
            self.assertRegex(manager, rf"Menu_InGame_{name};-><init>\(\)V\s+"
                             r"invoke-virtual \{p0, p1, v0\}, MenuManager;->addNextMenuToView\(ISliderMenu;\)I\s+"
                             rf"move-result p1\s+iput p1, p0, MenuManager;->INGAME_{field}:I")
        for name in ("Menu_InGame", "Menu_InGame_ProvinceInfo"):
            self.assertNotIn("Spectator399s20;", method(name, "actionElement(I)V"))
        flag_click = method("Menu_InGame", "clickFlagAction()V")
        self.assertNotIn("Spectator399s20;", flag_click)
        self.assertIn("MenuManager;->setVisible_InGame_FlagAction(Z)V", flag_click)

    def test_dex_taps(self):
        if JAR is None or GDX is None:
            self.skipTest("requires --jar and --gdx")
        with ZipFile(JAR) as jar:
            # The s19 control still updates spending on open. Starting in s21
            # only the player path should call this routine.
            legacy = f"{PACKAGE}/LandBalance399s20.class" not in jar.namelist()
            if SMALI is not None:
                for name in ("LandBalance399s20", "Spectator399s20", "Spectator399s21"):
                    self.assertEqual(f"{PACKAGE}/{name}.class" in jar.namelist(),
                                     (SMALI / (name + ".smali")).is_file(), "jar/smali version mismatch")
        with tempfile.TemporaryDirectory(prefix="menu21-") as tmp:
            # CFG references the optional font extension. No GL or font resources are loaded.
            stub = Path(tmp) / "FreeTypeFontGenerator.java"
            stub.write_text("package com.badlogic.gdx.graphics.g2d.freetype; "
                            "public class FreeTypeFontGenerator { public static class FreeTypeFontParameter {} }",
                            encoding="utf-8")
            cp = os.pathsep.join(map(str, [JAR, GDX]))
            subprocess.run(["javac", "--release", "8", "-encoding", "UTF-8", "-cp", cp,
                            "-d", tmp, str(PROBE), str(stub)], check=True, cwd=tmp)
            for spectator in ("true", "false"):
                for scenario in ("command", "menus"):
                    with self.subTest(spectator=spectator, scenario=scenario):
                        cmd = ["java", "-ea", "-cp", tmp + os.pathsep + cp,
                               PACKAGE.replace("/", ".") + ".MenuProbe", str(legacy).lower(), spectator, scenario]
                        result = subprocess.run(cmd, cwd=tmp, capture_output=True, text=True,
                                                errors="replace", timeout=30)
                        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                        self.assertIn(f"PASS {scenario} spectator={spectator}", result.stdout)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--smali", type=Path)
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--gdx", type=Path)
    args, other = parser.parse_known_args()
    if bool(args.jar) != bool(args.gdx):
        parser.error("--jar and --gdx must be supplied together")
    SMALI = args.smali / PACKAGE if args.smali else None
    JAR = args.jar.resolve() if args.jar else None
    GDX = args.gdx.resolve() if args.gdx else None
    unittest.main(argv=[sys.argv[0], *other])
