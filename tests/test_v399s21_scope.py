"""Check exported s21 smali against both s19 and s20, then replay patches twice.

Run with python -B tests/test_v399s21_scope.py --baseline S19 --s20 S20 --smali S21.
"""
import argparse
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import test_v399s20_scope as previous
from test_v399s20_scope import P, read, relative
import build_v399s21 as build
import v399s21_spectator as spectator

COMBAT = {
    "AiAssault288", "AiFront399s19", "BattlePlans", "CombatPreview399q",
    "Daily398t", "DivisionAi", "DivisionCombat", "DivisionModel", "Rail398t", "Rules397k",
}
COMBAT_ADDED = {
    "AiBreakthrough399s20", "AiBreakthrough399s20$Origin", "AiBreakthrough399s20$Wave",
    "ArmyStock399s20", "CombatWear399s20", "LandBalance399s20", "Pace399s20", "PlayerAdvance399s20",
}
MESSAGES = "Menu_InGame_Messages"
ALLOWED = {owner: previous.ALLOWED[owner] for owner in COMBAT | {MESSAGES, "Menu_InGame"}}
ALLOWED["Decide358"] = {"build(I)Ljava/util/List;"}
ALLOWED["NoMoney291"] = {f"ui({P}SliderMenu;)V"}
ALLOWED["Panel307"] = {f"sync({P}SliderMenu;)V"}
ALLOWED["MenuManager"] = {"actionUp(II)Z"}
NEW_CLASSES = COMBAT_ADDED | {"Spectator399s21", "Spectator399s21$Row"}
BASELINE = S20 = SMALI = None


class ScopeTests(previous.ScopeTests):
    def test_scope(self):
        if BASELINE is None:
            self.skipTest("Supply --baseline, --s20 and --smali for exported tree checks")

        for owner in sorted(COMBAT | COMBAT_ADDED):
            path = relative(owner)
            self.assertTrue(read(S20 / path) == read(SMALI / path), f"s20 combat drift in {owner}")

        path = relative(MESSAGES)
        old_hook = (P + "Spectator399s20;->").encode()
        new_hook = (P + "Spectator399s21;->").encode()
        messages = read(S20 / path)
        self.assertIn(old_hook, messages)
        self.assertTrue(messages.replace(old_hook, new_hook) == read(SMALI / path), MESSAGES)

        original = {owner: read(BASELINE / relative(owner)).decode() for owner in ALLOWED.keys() - COMBAT}
        for owner, source in spectator.transform(original).items():
            self.assertTrue(source.encode() == read(SMALI / relative(owner)), f"s19 patch drift in {owner}")

        # Reuse the complete s19 tree comparison, exact D8 rename and caller
        # checks, method allowlist enforcement and write-protected replay.
        with patch.multiple(previous, BASELINE=BASELINE, SMALI=SMALI, ALLOWED=ALLOWED,
                            NEW_CLASSES=NEW_CLASSES, build=build):
            super().test_scope()
        print(f"s20_combat_unchanged={len(COMBAT | COMBAT_ADDED)} messages_owner_only=1")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--baseline", type=Path, required=True)
    parser.add_argument("--s20", type=Path, required=True)
    parser.add_argument("--smali", type=Path, required=True)
    args = parser.parse_args()
    BASELINE, S20, SMALI = args.baseline, args.s20, args.smali
    unittest.main(argv=[sys.argv[0]])
