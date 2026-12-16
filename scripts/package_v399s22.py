#!/usr/bin/env python3
"""Package or verify the v399s22 spectator chart and its 3 MiB parts."""
from build_v399s22 import ENTRY_POINTS, P, VISUAL
from package_v399s18 import main as package_main
from package_v399s21 import GameplayDex as PreviousDex


class GameplayDex(PreviousDex):
    version = "v399s22"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(VISUAL)
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s22" in descriptor:
                required.add(descriptor[len(P):-1])
        return required

    def _load_classes(self):
        super()._load_classes()
        for owner, name, proto in ENTRY_POINTS:
            if not self.has_static_method(P + owner + ";", name, proto):
                raise ValueError(f"Missing accessible static {owner}.{name}{proto}")


if __name__ == "__main__":
    package_main(GameplayDex, __doc__)
