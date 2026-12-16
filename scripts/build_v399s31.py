#!/usr/bin/env python3
"""Build v399s31 continuous land advances on the complete s30 phone release."""
from hashlib import sha256
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory

import build_v399s30 as s30
import v399s31_player as player
import v399s31_retreat as retreat
from v399s10_startup import PKG, P

s29 = s30.s29
GAMEPLAY = s29.SRC / "v399s31-gameplay"
ADDED = ("PlayerMomentum399s31",)
REPLACED = {"AiVacancy399s28": s29.s28.GAMEPLAY, "AiGap399s28": s29.s28.GAMEPLAY}
MODULES = (player, retreat)
TARGETS = {owner: module for module in MODULES for owner in module.TARGETS}
if len(TARGETS) != sum(len(module.TARGETS) for module in MODULES):
    raise ValueError("Overlapping advance patches")

FORCED = ("Land397l", "forced", f"({retreat.FORCE}II)V")
CALLS = {
    **player.CALLS,
    ("AiVacancy399s28", "claim", "(ILjava/util/List;Ljava/util/Set;)V"): {
        ("AiVacancy399s28", "prepare", f"({P}AiVacancy399s28$Survey;{P}AiVacancy399s28$Post;D)V"): 1,
    },
    ("AiGap399s28", "rearDepth", f"({P}AiLineCoverage290$Fill;{P}AiLineCoverage290$Sector;)I"): {
        ("AiEmergencyRetreat", "threat", f"(I{P}Province;)D"): 2,
    },
    ("AiGap399s28", "arrival", f"({retreat.DIVISION}I){retreat.DIVISION}"): {
        ("BattleViewer399s27", "copy", f"({retreat.DIVISION}){retreat.DIVISION}"): 1,
        ("MoveCost399s28", "step", f"({retreat.DIVISION}I)V"): 1,
    },
    FORCED: {
        ("Land397l", "legal", "(III)Z"): 1,
        ("Land397l", "start", f"({retreat.STATE}{retreat.DIVISION}II)V"): 1,
        ("DivisionManeuver", "retreated", f"({retreat.DIVISION}II)V"): 1,
        ("Land397l", "clear", f"({retreat.DIVISION})V"): 1,
    },
}


def source_overrides():
    overrides = s29.source_overrides()
    for name, folder in REPLACED.items():
        original = folder / (name + ".java")
        previous = s29.GAMEPLAY / original.name if name == "AiGap399s28" else None
        if overrides.get(original) != previous or original in overrides.values():
            raise ValueError(f"Unexpected prior override of {name}")
        overrides[original] = GAMEPLAY / original.name
    return overrides


def installed(smali):
    status = set()
    for owner, module in TARGETS.items():
        raw = (smali / PKG / (owner + ".smali")).read_bytes().decode()
        source = raw.replace("\r\n", "\n")
        if "\r" in source or ("\r\n" in raw and "\n" in raw.replace("\r\n", "")):
            raise ValueError(f"Mixed line endings for {owner}")
        changed = sha256(source.encode()).hexdigest() != module.TARGETS[owner]
        if changed:
            s29.s27.restore_source(module, owner, source)
        status.add(changed)
    if len(status) != 1:
        raise ValueError("Partial s31 advance patch")
    return status.pop()


def patch_all(smali):
    if not installed(smali):
        for module in MODULES:
            module.patch_all(smali)
    if not installed(smali):
        raise ValueError("Missing s31 advance patch")


def post_overlay(smali):
    # BattlePlans, Pace and Land397l are also patched by older releases. A replay
    # must let those validators see their exact input, without editing the caller.
    root = smali / PKG
    if not any(sha256((root / (name + ".smali")).read_text(encoding="utf-8").encode()).hexdigest()
               == module.PATCHED[name] for name, module in TARGETS.items()):
        s30.post_overlay(smali)
        patch_all(smali)
        return
    if not installed(smali):
        raise ValueError("Incomplete s31 installation")
    with TemporaryDirectory(prefix="s31-replay-") as temp:
        tree = Path(temp) / "tree"
        shutil.copytree(smali, tree)
        for owner, module in TARGETS.items():
            s29.s27.transform(tree, module, owner, restore=True)
        s30.post_overlay(tree)
        patch_all(tree)
        for owner in TARGETS:
            path = Path(PKG) / (owner + ".smali")
            if (tree / path).read_bytes() != (smali / path).read_bytes():
                raise ValueError(f"Non-idempotent replay of {owner}")
    s29.check_calls(smali)


def main():
    if {p.stem for p in GAMEPLAY.glob("*.java")} != set(ADDED).union(REPLACED):
        raise ValueError("Unexpected v399s31 Java sources")
    sources = s29.gameplay_sources() + [GAMEPLAY / (name + ".java") for name in ADDED]
    s29.base.main(version="v399s31", extra_sources=sources, source_overrides=source_overrides(),
                  post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
