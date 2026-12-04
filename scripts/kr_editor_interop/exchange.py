"""Expose the existing DTO columns required to verify native scenario files."""

from patch388 import once
from . import country_opening, global_install, map_layout, province_stats


def apply(root):
    columns = {
        "Scenario_GameData": (
            "lCivsTags:Ljava/util/List;", "lTechnologyByContinents:Ljava/util/List;",
            "lCivsCapitals:Ljava/util/List;", "lHappiness:Ljava/util/List;",
            "lStartingMoney:Ljava/util/List;", "lTechnologyLevels:Ljava/util/List;",
        ),
        "Scenario_GameData_Province2": ("lProvinceOwners:Ljava/util/List;",),
        "Scenario_GameData_Diplomacy2": tuple("l" + name + ":Ljava/util/List;" for name in (
            "Alliances", "DefensivePacts", "Guarantee", "MilitaryAccess", "Pacts", "Relations", "Truces", "Vassals",
        )),
        "HolyRomanEmpire_GameData": (
            "iEmperorID:I", "lElectors:Ljava/util/List;", "lPrinces:Ljava/util/List;", "lProvinces:Ljava/util/List;",
        ),
        "Scenario_WastelandProvinces_GameData": ("lWastelandProvincesIDs:Ljava/util/List;",),
    }
    for name, fields in columns.items():
        path = root / (name + ".smali")
        source = path.read_text(encoding="utf-8")
        for field in fields:
            source = once(source, ".field private " + field, ".field " + field)
        path.write_text(source, encoding="utf-8")
    country_opening.apply(root)
    global_install.apply(root)
    map_layout.apply(root)
    province_stats.apply(root)
