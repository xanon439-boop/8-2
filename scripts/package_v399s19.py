#!/usr/bin/env python3
"""Package or verify the v399s19 gameplay overlay and its 3 MiB parts."""
from build_v399s19 import OWNERS, P
from package_v399s18 import VisualDex, main as package_main


class GameplayDex(VisualDex):
    version = "v399s19"

    @property
    def required_classes(self):
        # Keep the entry points mandatory even when their type IDs are absent.
        # Include generated inner classes and array component types from this DEX.
        required = set(VisualDex.required_classes + OWNERS)
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if descriptor.startswith(P) and "399s19" in descriptor:
                required.add(descriptor[len(P):-1])
        return required


def main():
    package_main(GameplayDex, __doc__)


if __name__ == "__main__":
    main()
