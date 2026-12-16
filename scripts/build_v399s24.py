#!/usr/bin/env python3
"""Build v399s24 on the pinned v399s9 base with all v399s23 overlays."""
from importlib import import_module

import build_v399s23 as s23
from v399s10_startup import P, PKG

base = s23.base
SRC = base.ROOT / "src"
GAMEPLAY = SRC / "v399s24-gameplay"
MANPOWER = "ManpowerBatch399s24"
WIDTH = "WidthBatch399s24"
CITIES = "Cities399s24"
SAVE = "SaveBuffer399s24"
ADDED = (MANPOWER, WIDTH, CITIES, SAVE)
REPLACED = "AiBreakthrough399s20"
ENTRY_POINTS = {
    (MANPOWER, "core", f"({P}Civilization;)J"): ("ManpowerSupport",),
    (MANPOWER, "replenish", f"({P}DivisionModel$State;{P}DivisionModel$Resources;)V"): ("MaintenanceSteps",),
    (MANPOWER, "turn", "(I)V"): ("ArmyAutomation",),
    (MANPOWER, "refit0", "(I)I"): ("Vol343",),
    (WIDTH, "potentialWidth", "(III)I"): ("CombatWidth",),
    (SAVE, "serialize", "(Ljava/lang/Object;)[B"): ("SaveManager", "PBSaveData"),
    (CITIES, "update", f"({P}Game_NextTurnUpdate;)V"): ("Turn_NewTurn",),
    (CITIES, "value", f"({P}Game;I)I"): ("Game_NextTurnUpdate", "TurnWork370", "Game"),
}


def source_overrides():
    overrides = s23.source_overrides()
    # Override the original compiler input directly, bypassing its s23 replacement.
    original = SRC / "v399s20-gameplay" / (REPLACED + ".java")
    if overrides[original] != SRC / "v399s23-gameplay" / original.name:
        raise ValueError(f"Unexpected s23 replacement for {original}")
    overrides[original] = GAMEPLAY / original.name
    return overrides


def patch_all(smali):
    for module in ("manpower", "width", "cities", "strategy", "save"):
        import_module("v399s24_" + module).patch_all(smali)
    for entry, callers in ENTRY_POINTS.items():
        s23.check_entry(smali, *entry, callers)


def post_overlay(smali):
    s23.post_overlay(smali)
    patch_all(smali)


def main():
    s22 = s23.s22
    sources = sorted((SRC / "v399s19-gameplay").glob("*.java"))
    sources.extend(sorted(SRC / "v399s20-gameplay" / (owner + ".java") for _, owner in s22.s21.COMBAT))
    sources.extend(sorted(SRC / "v399s22-visual" / (owner + ".java") for owner in s22.VISUAL))
    sources.append(SRC / "v399s23-gameplay" / (s23.REFIT + ".java"))
    sources.extend(GAMEPLAY / (owner + ".java") for owner in ADDED)
    base.main(version="v399s24", extra_sources=sources, source_overrides=source_overrides(),
              post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
