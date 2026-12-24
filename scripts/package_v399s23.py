#!/usr/bin/env python3
"""Package or verify the v399s23 gameplay overlay and its 3 MiB parts."""
from build_v399s23 import ENTRY_POINTS, P, REFIT, REPLACEMENTS
from package_v399s18 import main as package_main
from package_v399s22 import GameplayDex as PreviousDex


class GameplayDex(PreviousDex):
    version = "v399s23"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(owner for _, owner in REPLACEMENTS)
        required.update(owner for owner, _, _ in ENTRY_POINTS)
        required.update(caller for callers in ENTRY_POINTS.values() for caller in callers)
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P + REFIT + "$"):
                required.add(descriptor[len(P):-1])
        return required

    def _load_classes(self):
        super()._load_classes()
        for owner, name, proto in ENTRY_POINTS:
            if not self.has_static_method(P + owner + ";", name, proto):
                raise ValueError(f"Missing accessible static {owner}.{name}{proto}")


if __name__ == "__main__":
    package_main(GameplayDex, __doc__)
