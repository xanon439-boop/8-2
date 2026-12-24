#!/usr/bin/env python3
"""Package or verify the v399s20 land combat and spectator overlay and its 3 MiB parts."""
from build_v399s20 import OWNERS, P
from package_v399s18 import main as package_main
from package_v399s19 import GameplayDex as PreviousDex


class GameplayDex(PreviousDex):
    version = "v399s20"

    @property
    def required_classes(self):
        # Require all hooks and spectator providers even when absent from type IDs.
        required = super().required_classes
        required.update(OWNERS)
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s20" in descriptor:
                required.add(descriptor[len(P):-1])
        return required


def main():
    package_main(GameplayDex, __doc__)


if __name__ == "__main__":
    main()
