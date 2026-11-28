#!/usr/bin/env python3
"""从固定 v392 生成支持 Earth 6× 地貌的游戏 DEX。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile

import build388
import map393
from patch388 import PKG


ROOT = Path(__file__).resolve().parents[1]
BASE_SHA256 = "0946c96dfe75902400bc50194ad7ca2b935b5082683b652fb67e9298be00c355"


def patch(tree):
    map393.patch(tree / PKG)


def build(args, work):
    base = args.base or ROOT / "base/v392.dex"
    if args.base is None and not base.is_file():
        base = ROOT / "release/classes.dex"
    data = base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_SHA256:
        raise ValueError("需要固定 v392 版的 classes.dex")
    runtime = ROOT / "src/v393/java" / PKG / "Map393.java"
    build388.assemble(args, work, data, patch, [runtime], [])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path)
    parser.add_argument("--tools", type=Path,
                        default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--output", type=Path, default=ROOT / "release/classes.dex")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-build393-") as work:
        build(args, Path(work))
