#!/usr/bin/env python3
"""Package the v399s33 pursuit and map update and the complete 1936 scenario."""
from build_v399s33 import BUBBLE, BATCH, DIV, TARGETS, ADDED
from package_v399s32 import GameplayDex as PreviousDex, previous

PATCH = "AoC2_v399s33_PATCH.zip"


class GameplayDex(PreviousDex):
    version = 'v399s33'

    @property
    def required_classes(self):
        return super().required_classes.union(TARGETS, ADDED)

    def _load_classes(self):
        super()._load_classes()
        self.check_static_calls(('DivisionManeuver', 'advanceCost', f'({DIV}I)D'),
                                ('MoveCost399s28', 'plain', f'({DIV})D'), 1)
        for method, signature in (('advanced', f'({DIV}I)D'), ('status', f'({DIV})Ljava/lang/String;')):
            self.check_static_calls(('DivisionManeuver', method, signature),
                                    ('MoveCost399s28', 'pressure', '(DI)D'), 1)
        caller = ('BattleArt397q', 'bubble', f'({BATCH}F{BUBBLE}I)V')
        self.check_static_calls(caller, ("BattleLayer399s33", "defer", f"(F{BUBBLE}I)Z"), 1)
        self.check_static_calls(caller, ("BattleLayer399s33", "center", "(II)J"), 1)
        self.check_static_calls(caller, ('Markers397r', 'reportBadge', f'({BATCH}F{BUBBLE})V'), 0)
        self.check_static_calls(caller, ('CampaignOps', 'bubble', '(IIII)V'), 1)
        self.check_static_calls(('ObserverBattle399s26', 'tap', '(II)Z'),
                                ('BattleViewer399s27', 'open', f'({BUBBLE})Z'), 1)


if __name__ == '__main__':
    previous.main(dex_type=GameplayDex, patch_name=PATCH, description=__doc__)
