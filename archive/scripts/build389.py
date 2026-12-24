#!/usr/bin/env python3
"""由固定的 v388 DEX 建立含原生框选、元帅线和线性超编的 v389。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile
from types import SimpleNamespace

import box389
import build388
import limit389
import marshal389
from patch388 import PKG

ROOT = Path(__file__).resolve().parents[1]
BASE_SHA256 = "747163a939889025f3d08735ee5e342730532a327f0556063535f7dd21176edf"
JAVA_FILES = ["ArmyLimit389.java", "ProvinceBox389.java", "Marshal389.java", "Marshal389Ui.java"]


def patch(tree):
    root = tree / PKG
    box389.patch(root)
    limit389.patch(root)
    marshal389.patch(root)


def build(args, work):
    base = args.base or ROOT / "base/v388.dex"
    if not args.base and not base.is_file():
        base = ROOT / "release/classes.dex"
        if not base.is_file() or hashlib.sha256(base.read_bytes()).hexdigest() != BASE_SHA256:
            old = work / "v388"
            old.mkdir()
            base = old / "v388.dex"
            build388.build(SimpleNamespace(base=None, jdk=args.jdk, tools=args.tools, output=base), old)
    data = base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_SHA256:
        raise ValueError("需要 v388 发布 DEX，SHA-256 不匹配")
    build388.assemble(args, work, data, patch, JAVA_FILES, [])


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--base", type=Path, help="指定原版 v388 的 classes.dex")
    cli.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    cli.add_argument("--jdk", type=Path, help="JDK 目录，默认工具包内的 Temurin 21")
    cli.add_argument("--output", type=Path, default=ROOT / "release/classes.dex")
    args = cli.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-v389-") as tmp:
        build(args, Path(tmp))
