#!/usr/bin/env python3
"""从固定 v399s4 成品 DEX 构建支持制作台空白剧本一次导入的游戏 DEX。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import ROOT, assemble

BASE = ROOT / "release/v399s4-studio-1.13/AoC2-v399s4-Game.zip"
BASE_SHA = "865a5773cbd95d4e65c73ceed27f0dd7946cb9015497466ad06da34337a5c045"
SOURCES = (
    ROOT / "src/v399s3-editor-interop/exchange/ScenarioStudioImport.java",
    ROOT / "src/v399s3-editor-interop/exchange/ScenarioStudioData.java",
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.declared_exceptions = True
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            dex = archive.read("classes.dex")
    else:
        dex = args.base.read_bytes()
    if hashlib.sha256(dex).hexdigest() != BASE_SHA:
        parser.error("基础 DEX 与 v399s4 正式版不符")
    with TemporaryDirectory(prefix="aoc2-studio114-exchange-") as work:
        assemble(args, Path(work), dex, lambda _: None, SOURCES, ())


if __name__ == "__main__":
    main()
