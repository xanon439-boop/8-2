#!/usr/bin/env python3
"""从固定的 screen-2 发行 DEX 构建 v399s5。"""
import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble
import v399s5_command
import v399s5_economy
import v399s5_scenario
import v399s5_screen

BASE = ROOT / "release/v399s4-screen-2/classes.dex"
DIGEST = "95cee3d94097d82545d602ed489644e213f035475bfd68472552fe39a5912083"
MODULES = (v399s5_command, v399s5_economy, v399s5_scenario, v399s5_screen)


def apply(tree):
    for module in MODULES:
        module.apply(tree)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    args = parser.parse_args()
    original = args.base.read_bytes()
    if hashlib.sha256(original).hexdigest() != DIGEST:
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s4-screen-2 发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要 Android SDK 34 的 android.jar")
    args.compile_only = (args.android_jar.resolve(),)
    args.declared_exceptions = True
    sources = [ROOT / path for module in MODULES for path in getattr(module, "SOURCES", ())]
    obsolete = [pattern for module in MODULES for pattern in getattr(module, "OBSOLETE", ())]
    with TemporaryDirectory(prefix="aoc2-v399s5-") as stage:
        assemble(args, Path(stage), original, apply, sources, obsolete)


if __name__ == "__main__":
    main()
