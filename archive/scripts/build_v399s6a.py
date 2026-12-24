#!/usr/bin/env python3
"""从固定的 v399s6 发行 DEX 构建 v399s6a。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble
import v399s6a_fixes


BASE = ROOT / "release/v399s6/classes.dex"
DIGEST = "874229e913ff5f4e2a5f7e0057b2e364c5d838ec06da576c933e39d506d1e828"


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
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s6 发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要 Android SDK 的 android.jar")
    args.compile_only = (args.android_jar.resolve(),)
    args.declared_exceptions = True
    with TemporaryDirectory(prefix="aoc2-v399s6a-") as stage:
        assemble(args, Path(stage), original, v399s6a_fixes.apply, list(v399s6a_fixes.SOURCES), [])


if __name__ == "__main__":
    main()
