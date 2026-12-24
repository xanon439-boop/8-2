"""Compare exported v399s18 and v399s19 trees and replay gameplay patches twice.

Run with python -B tests/test_v399s19_scope.py --baseline OLD --smali NEW.
Only relative paths and the current class pair need to be held in memory.
"""
import argparse
from pathlib import Path
import re
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import build_v399s19 as build

PACKAGE = Path(build.PKG)
P = build.P
PLAN = P + "BattlePlans$Plan;"
STATE = P + "DivisionModel$State;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
BUTTON = f"drawButtonBG({BATCH}IIZ)V"
EXTRA_METHOD = "strokeBottom399s19()I"
EXTRA_FIELD = ".field private static line399s19:" + PLAN
ALLOWED = {
    "Army333": {f"allies({P}Army333$Ctx;)V"},
    "Army378": {"lit(I)Z", "prepareDesk()V", "tip()Ljava/lang/String;", EXTRA_METHOD},
    "Army378Input": {"current()Z", "down(III)Z", "release()V"},
    "ArmyDesk": {"action(I)Ljava/lang/String;", "down(III)Z", "move(III)Z", "up(III)Z"},
    "ArmySlots": {f"step(I{PLAN}Z)V"},
    "ArmyTransit": {f"reinforce(I{PLAN}{STATE})V"},
    "BattlePlans": {"aiCore(I)V"},
    "Button_Options_NS_MapModes": {BUTTON},
    "Button_Options_NS_MapModes2": {BUTTON},
    "FrontRoster": {f"march(I{PLAN}{STATE})V"},
    "Game_Render": {f"draw({BATCH})V"},
    "HudPlacement": {"pack(IIIIII[I)[[I"},
    "LandPlanTouch273$ChooseFrontAction": {"choose(I)V"},
    "LandPlanTouch273$Context": {f"open({PLAN}Ljava/util/Set;)V"},
    "LineDesk397u": {"handleDown(II)Z", f"toggle({PLAN})Ljava/lang/String;", "up(III)Z"},
    "Menu_InGame_MapModes$5": {f"draw({BATCH}IIIIZ)V"},
    "SlotStrip": {"count()I", "finishStroke()V", "label(I)Ljava/lang/String;", "tap(I)V"},
    "Top397w": {f"click({P}SliderMenu;I)Z", f"metric({P}MenuElement;)Z", "press(III)V"},
    "WarDiplomacyRules": {"advanceTurn()V"},
}
NEW_CLASSES = set(build.OWNERS) | {
    "AllyRelief399s19$Candidate", "AllyRelief399s19$Route", "TopMetrics399s19$1",
}
METHOD = re.compile(r"^\.method[ \t]+([^\n]+)\n.*?^\.end method$", re.M | re.S)
LAMBDA = re.compile(r"\$\$(?:ExternalSynthetic)?Lambda\$|\$\$Lambda\b|^\.method .*lambda\$", re.M)
SERIAL = re.compile(r"(?m)^\s*\.implements\s+Ljava/io/Serializable;")
BASELINE = SMALI = None


def split_class(source):
    """Key by the final header token, including when there are no access flags."""
    methods = {}
    for match in METHOD.finditer(source):
        signature = match[1].split()[-1]
        if signature in methods:
            raise AssertionError(f"Duplicate method {signature}")
        methods[signature] = match[0]
    remainder = METHOD.sub("", source)
    if re.search(r"(?m)^\s*\.(?:method|end method)\b", remainder):
        raise AssertionError("Unparsed method declaration")
    return methods, [line for line in remainder.splitlines() if line.strip()]


def read(path):
    return path.read_bytes().replace(b"\r\n", b"\n")


def reject_write(path, *args, **kwargs):
    raise AssertionError(f"Patch replay attempted to write {path}")


class ScopeTests(unittest.TestCase):
    def check_changed(self, owner, before, after):
        old, old_meta = split_class(before)
        new, new_meta = split_class(after)
        # Compare all non-method content, including annotations and class hierarchy.
        if owner == "Army378Input" and EXTRA_FIELD in new_meta:
            self.assertNotRegex(after, SERIAL)
            new_meta.remove(EXTRA_FIELD)
        self.assertEqual(old_meta, new_meta, owner)
        self.assertEqual(old.keys() - new.keys(), set(), owner)
        added = new.keys() - old.keys()
        if added:
            self.assertEqual(owner, "Army378")
            self.assertEqual(added, {EXTRA_METHOD})
            self.assertEqual(new[EXTRA_METHOD].splitlines()[0], ".method static " + EXTRA_METHOD)
        changed = {key for key in new if old.get(key) != new[key]}
        self.assertTrue(changed, owner)
        self.assertEqual(changed - ALLOWED[owner], set(), owner)
        for key in changed - added:
            self.assertEqual(old[key].partition("\n")[0], new[key].partition("\n")[0], owner)
        self.assertEqual(LAMBDA.findall(before), LAMBDA.findall(after), owner)
        return len(changed)

    def test_scope(self):
        if BASELINE is None:
            self.skipTest("Supply --baseline and --smali for exported tree checks")
        old = {p.relative_to(BASELINE) for p in BASELINE.rglob("*.smali")}
        new = {p.relative_to(SMALI) for p in SMALI.rglob("*.smali")}
        self.assertEqual(len(old), 9637)
        self.assertEqual(old - new, set())
        self.assertEqual(new - old, {PACKAGE / (name + ".smali") for name in NEW_CLASSES})
        for path in sorted(new - old):
            source = (SMALI / path).read_text(encoding="utf-8")
            declarations = re.findall(r"(?m)^\.class (.+)$", source)
            self.assertEqual([line.split()[-1] for line in declarations], [P + path.stem + ";"])
            self.assertNotRegex(source, SERIAL)
            self.assertNotRegex(source, LAMBDA)
        classes = methods = 0
        for path in sorted(old):
            before, after = read(BASELINE / path), read(SMALI / path)
            if before == after:
                continue
            self.assertEqual(path.parent, PACKAGE, path)
            self.assertIn(path.stem, ALLOWED)
            methods += self.check_changed(path.stem, before.decode(), after.decode())
            classes += 1
        print(f"baseline={len(old)} total={len(new)} added={len(new - old)} "
              f"changed_classes={classes} changed_methods={methods}")
        with patch.object(Path, "write_bytes", reject_write), patch.object(Path, "write_text", reject_write):
            for _ in range(2):
                build.patch_all(SMALI)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--smali", type=Path)
    args = parser.parse_args()
    BASELINE, SMALI = args.baseline, args.smali
    if (BASELINE is None) != (SMALI is None):
        parser.error("Supply both --baseline and --smali")
    unittest.main(argv=[sys.argv[0]])
