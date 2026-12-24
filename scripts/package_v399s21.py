#!/usr/bin/env python3
"""Package or verify the v399s21 native spectator overlay and its 3 MiB parts."""
from build_v399s21 import OWNERS, P, RETIRED_REFERENCE, VERSIONS
from package_v399s18 import main as package_main
from package_v399s19 import GameplayDex as PreviousDex


class GameplayDex(PreviousDex):
    version = "v399s21"

    @property
    def required_classes(self):
        required = super().required_classes
        required.update(OWNERS)
        for index in range(self.tids):
            descriptor = self.type(index).lstrip("[")
            if not descriptor.startswith(P):
                continue
            if RETIRED_REFERENCE.match(descriptor):
                raise ValueError(f"Found retired spectator type {descriptor}")
            if any(version in descriptor for version in VERSIONS):
                required.add(descriptor[len(P):-1])
        return required


def main():
    package_main(GameplayDex, __doc__)


if __name__ == "__main__":
    main()
