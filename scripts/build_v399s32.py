#!/usr/bin/env python3
"""Build v399s32 screened retreats, timed pursuit and reorganization on s31."""
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory

import build_v399s31 as s31
import v399s32_pursuit as pursuit
from v399s10_startup import PKG, P

GAMEPLAY = s31.s29.SRC / "v399s32-gameplay"
ADDED = ("Pursuit399s32", "RetreatPaths399s32", "Rally399s32")
TARGETS, CALLS = pursuit.TARGETS, pursuit.CALLS


def post_overlay(smali):
    root = smali / PKG
    def patched(name):
        src = (root / (name + ".smali")).read_text(encoding="utf-8")
        return pursuit.digest(src) == pursuit.PATCHED[name]

    if not any(patched(name) for name in TARGETS):
        s31.post_overlay(smali)
        pursuit.patch_all(smali)
        return
    # Run all previous validators on their exact s31 input, without writing
    # into the caller's existing installation.
    pursuit.patch_all(smali)
    with TemporaryDirectory(prefix="s32-replay-") as temp:
        tree = Path(temp) / "tree"
        shutil.copytree(smali, tree)
        for name in TARGETS:
            s31.s29.s27.transform(tree, pursuit, name, restore=True)
        s31.post_overlay(tree)
        pursuit.patch_all(tree)
        for name in TARGETS:
            path = Path(PKG) / (name + ".smali")
            if (tree / path).read_bytes() != (smali / path).read_bytes():
                raise ValueError(f"Non-idempotent replay of {name}")


def main():
    if {p.stem for p in GAMEPLAY.glob("*.java")} != set(ADDED):
        raise ValueError("Unexpected v399s32 sources")
    sources = s31.s29.gameplay_sources() + [s31.GAMEPLAY / (n + ".java") for n in s31.ADDED]
    sources += [GAMEPLAY / (n + ".java") for n in ADDED]
    s31.s29.base.main(version="v399s32", extra_sources=sources, source_overrides=s31.source_overrides(),
                      post_overlay=post_overlay, description=__doc__)


if __name__ == "__main__":
    main()
