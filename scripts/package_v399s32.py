#!/usr/bin/env python3
"""Package or verify the v399s32 retreat and pursuit update and complete 1936 phone patch."""
from build_v399s32 import ADDED, TARGETS, CALLS, P
from package_v399s31 import GameplayDex as PreviousDex, previous

PATCH = "AoC2_v399s32_PATCH.zip"


class GameplayDex(PreviousDex):
    version = "v399s32"

    @property
    def required_classes(self):
        required = super().required_classes.union(ADDED, TARGETS)
        required.update(("Rally399s32$Leg", "RetreatPaths399s32$Exit"))
        required.update(owner for owner, _, _ in set(CALLS).union(*CALLS.values()))
        for index in range(self.tids):
            name = self.type(index).lstrip("[")
            if name.startswith(P) and "399s32" in name:
                required.add(name[len(P):-1])
        return required

    def _load_classes(self):
        super()._load_classes()
        for caller, expected in CALLS.items():
            for target, count in expected.items():
                self.check_static_calls(caller, target, count)


def main():
    previous.main(dex_type=GameplayDex, patch_name=PATCH, description=__doc__)


if __name__ == "__main__":
    main()
