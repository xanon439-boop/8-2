#!/usr/bin/env python3
"""从固定的 v399s5 发行 DEX 构建 v399s6。"""

import argparse
import hashlib
import importlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble


BASE = ROOT / "release/v399s5/classes.dex"
DIGEST = "d96eb75f6f9fc97190cfafe944248faaf478e338bb8390b2a0bbe9853c9bebe2"
MODULES = ("command", "economy", "party", "runtime", "scenario")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--modules", choices=MODULES, nargs="+", default=MODULES)
    args = parser.parse_args()
    original = args.base.read_bytes()
    if hashlib.sha256(original).hexdigest() != DIGEST:
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s5 发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要 Android SDK 的 android.jar")

    selected = set(args.modules)
    modules = [importlib.import_module("v399s6_" + name) for name in MODULES if name in selected]
    sources = [ROOT / path for module in modules for path in getattr(module, "SOURCES", ())]
    obsolete = [pattern for module in modules for pattern in getattr(module, "OBSOLETE", ())]
    if len(sources) != len(set(sources)):
        parser.error("补丁重复声明同一 Java 源文件")

    def apply(tree):
        for module in modules:
            module.apply(tree)

    args.compile_only = (args.android_jar.resolve(),)
    args.declared_exceptions = True
    with TemporaryDirectory(prefix="aoc2-v399s6-") as stage:
        assemble(args, Path(stage), original, apply, sources, obsolete)


if __name__ == "__main__":
    main()
