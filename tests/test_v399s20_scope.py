"""Compare exported s19/s20 smali and replay all s20 patches twice.

Run with python -B tests/test_v399s20_scope.py --baseline OLD --smali NEW.
"""
import argparse
from pathlib import Path
import re
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
from test_v399s19_scope import LAMBDA, SERIAL, read, reject_write, split_class
import build_v399s20 as build

PACKAGE = Path(build.PKG)
P = build.P
LIST = "Ljava/util/List;"
STATE = P + "DivisionModel$State;"
BATCH = "Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;"
ALLOWED = {
    "AiAssault288": {f"attack(I{LIST})I"},
    "AiFront399s19": {f"prepareAttack(I{LIST})Ljava/util/Set;"},
    "BattlePlans": {
        "coordinated(IILjava/util/Set;Ljava/util/Set;Ljava/util/Map;D)I",
        f"executeCore(I{P}BattlePlans$Plan;Z)V", f"issue(III{LIST})Z",
    },
    "CombatPreview399q": {f"evaluate({LIST * 3}II){P}CombatPreview399q;"},
    "CountryPanelLive399s9": {"openFocusTree(I)V"},
    "Daily398t": {f"defense({LIST}IIIDDDD)V"},
    "DivisionAi": {f"organizationRatio(I{LIST}I)D"},
    "DivisionCombat": {
        f"turnlogBody_casualties({LIST}IIIDDDDZ)V",
        f"widthEstimate({LIST * 2}IDDI){P}DivisionCombat$CombatEstimate;",
    },
    "DivisionModel": {
        f"order({STATE}Ljava/util/Collection;I{P}DivisionModel$Resources;){P}DivisionModel$Order;",
    },
    "FocusTrees": {"open()V"},
    "IntelPanel399s9": {f"open({P}SliderMenu;)V", "openForCiv(I)Z"},
    "MenuManager": {"setVisible_InGame_CivInfo(Z)V", f"draw({BATCH}II)V"},
    "Menu_InGame": {"clickFlagAction()V"},
    "Menu_InGame_Messages": {"<init>()V", "actionElement(I)V", f"draw({BATCH}IIZ)V"},
    "Menu_InGame_ProvinceInfo": {"actionElement(I)V"},
    "Rail398t": {f"advance(I{STATE})V"},
    "Rules397k": {f"hold({P}DivisionCombat$Job;{LIST * 2}I)Z"},
}
NEW_CLASSES = {
    "AiBreakthrough399s20", "AiBreakthrough399s20$Origin", "AiBreakthrough399s20$Wave",
    "ArmyStock399s20", "CombatWear399s20", "LandBalance399s20", "ObserverCountry399s20",
    "ObserverEconomy399s20", "ObserverForces399s20", "Pace399s20", "PlayerAdvance399s20",
    "Spectator399s20", "Spectator399s20$Cell",
}
OLD_HELPER = "AiLandEnhancer399s11$$ExternalSyntheticBackport0"
NEW_HELPER = "AiBreakthrough399s20$$ExternalSyntheticBackport0"
CALLERS = {"AiLandEnhancer399s11", "BreakthroughCombat399s12"}
BASELINE = SMALI = None


def relative(owner):
    return PACKAGE / (owner + ".smali")


class ScopeTests(unittest.TestCase):
    def check_changed(self, owner, before, after):
        old, old_meta = split_class(before)
        new, new_meta = split_class(after)
        self.assertEqual(old_meta, new_meta, owner)
        self.assertEqual(old.keys(), new.keys(), owner)
        changed = {key for key in old if old[key] != new[key]}
        self.assertEqual(changed, ALLOWED[owner], owner)
        for key in changed:
            self.assertEqual(old[key].partition("\n")[0], new[key].partition("\n")[0], owner)
        self.assertEqual(LAMBDA.findall(before), LAMBDA.findall(after), owner)
        return len(changed)

    def test_scope(self):
        if BASELINE is None:
            self.skipTest("Supply --baseline and --smali for exported tree checks")
        old = {p.relative_to(BASELINE) for p in BASELINE.rglob("*.smali")}
        new = {p.relative_to(SMALI) for p in SMALI.rglob("*.smali")}
        self.assertEqual(len(old), 9648)
        self.assertEqual(old - new, {relative(OLD_HELPER)})
        self.assertEqual(new - old, {relative(name) for name in NEW_CLASSES | {NEW_HELPER}})
        for name in sorted(NEW_CLASSES):
            source = (SMALI / relative(name)).read_text(encoding="utf-8")
            declarations = re.findall(r"(?m)^\.class (.+)$", source)
            self.assertEqual([line.split()[-1] for line in declarations], [P + name + ";"])
            self.assertNotRegex(source, SERIAL)
            self.assertNotRegex(source, LAMBDA)
            self.assertNotIn(OLD_HELPER, source)

        # D8 moves the shared backport. Only the exact descriptor may change in
        # the generated class and its two pre-existing callers.
        for owner in sorted(CALLERS | {OLD_HELPER}):
            target = NEW_HELPER if owner == OLD_HELPER else owner
            before = read(BASELINE / relative(owner))
            after = read(SMALI / relative(target))
            descriptor = (P + OLD_HELPER + ";").encode()
            self.assertIn(descriptor, before)
            self.assertTrue(before.replace(descriptor, (P + NEW_HELPER + ";").encode()) == after, owner)

        changed = set()
        methods = 0
        for path in sorted((old & new) - {relative(name) for name in CALLERS}):
            before, after = read(BASELINE / path), read(SMALI / path)
            if before == after:
                continue
            self.assertEqual(path.parent, PACKAGE, path)
            self.assertIn(path.stem, ALLOWED)
            self.assertNotIn(OLD_HELPER.encode(), after)
            methods += self.check_changed(path.stem, before.decode(), after.decode())
            changed.add(path.stem)
        self.assertEqual(changed, set(ALLOWED))
        with patch.object(Path, "write_bytes", reject_write), patch.object(Path, "write_text", reject_write):
            for _ in range(2):
                build.patch_all(SMALI)
        print(f"baseline={len(old)} total={len(new)} added={len(NEW_CLASSES)} "
              f"changed_classes={len(changed)} changed_methods={methods} "
              f"renamed_backports=1 updated_callers={len(CALLERS)} replays=2")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--smali", type=Path)
    args = parser.parse_args()
    BASELINE, SMALI = args.baseline, args.smali
    if (BASELINE is None) != (SMALI is None):
        parser.error("Supply both --baseline and --smali")
    unittest.main(argv=[sys.argv[0]])
