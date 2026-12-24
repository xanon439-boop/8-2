#!/usr/bin/env python3
"""Package or verify the v399s30 occupation fix and complete 1936 phone patch."""
import json
import struct

from build_v399s29 import P
import package_v399s29 as previous
from v399s30_occupation import EDITS, TARGETS

PATCH = "AoC2_v399s30_PATCH.zip"
PROVINCE = ("Occ340", "province", f"({P}Game;I" + "Ljava/util/Map;" * 3 + "I)V")
HINTS = (("OccMap340", "getProvinceInformations", f"(){P}MenuElement_Hover;"),
         ("Alert352", "resistance", "(Ljava/util/Map;I)V"))


class GameplayDex(previous.GameplayDex):
    version = "v399s30"

    @property
    def required_classes(self):
        return super().required_classes.union(TARGETS, {"Rifles350", "GarrisonFix"})

    def _load_classes(self):
        super()._load_classes()
        if any(owner == P + "Occ340;" and name in ("armyOf", "revolt")
               for owner, name, _ in self.methods):
            raise ValueError("Obsolete occupation revolt code")
        for caller in ("lambda$province$5", "lambda$province$6"):
            self.check_static_calls(("Rifles350", caller, PROVINCE[2]), PROVINCE, 1)
        self.check_static_calls(PROVINCE, ("Occ340", "hitDivisions", "(IID)V"), 1)
        self.check_static_calls(PROVINCE, ("GarrisonFix", "reinforce", f"({P}Province;I[D)I"), 1)
        accesses = []
        for at, op in self.instructions(PROVINCE):
            if op in (0x52, 0x59):
                field = self.field(struct.unpack_from("<H", self.b, at + 2)[0])
                if field == (P + "Save_Provinces_GameData;", "occHigh341", "I"):
                    accesses.append(op)
            if op in (0x6e, 0x74):
                method = self.method(struct.unpack_from("<H", self.b, at + 2)[0])
                if method[:2] == (P + "Province;", "setCivID"):
                    raise ValueError("Occupation still changes province control")
        if accesses != [0x59] * 4:  # Four existing reset sites, no counter reads.
            raise ValueError("Unexpected occupation counter accesses")
        for caller in HINTS:
            old, new = map(json.loads, EDITS[caller[0]][0])
            strings = [self.string(struct.unpack_from("<H" if op == 0x1a else "<I", self.b, at + 2)[0])
                       for at, op in self.instructions(caller) if op in (0x1a, 0x1b)]
            if old in strings or strings.count(new) != 1:
                raise ValueError(f"Missing occupation warning in {caller[0]}")


def main():
    previous.main(dex_type=GameplayDex, patch_name=PATCH, description=__doc__)


if __name__ == "__main__":
    main()
