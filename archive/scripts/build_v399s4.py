#!/usr/bin/env python3
"""在已发行的 1.12.1 游戏字节码上，顺序合并本轮修复。"""
import argparse
import hashlib
import importlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import ROOT, assemble
from patch388 import PKG

BASE = ROOT / "release/v399s3-studio-1.12.1/AoC2_v399s3_编辑器互通补丁.zip"
DIGEST = "cc7f0700254e08b4d8beb38ec7d76fd5d70a76863fbd3ecd0d0d277bb01cc020"
MODULES = ("runtime", "economy", "command", "interface", "catalog", "extra", "roster", "authority")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--modules", nargs="+", choices=MODULES, default=MODULES)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            original = archive.read("classes.dex")
    else:
        original = args.base.read_bytes()
    if hashlib.sha256(original).hexdigest() != DIGEST:
        parser.error("基础游戏 DEX 的 SHA-256 与 1.12.1 发行版不符")
    args.compile_only = (args.android_jar,)
    modules = [importlib.import_module("v399s4." + name) for name in MODULES if name in args.modules]
    sources = [ROOT / path for module in modules for path in module.SOURCES]
    shared = ROOT / "src/v399s3-file-authority/opening/ScenarioOpeningFiles.java"
    if shared not in sources and ("authority" in args.modules or "roster" in args.modules):
        sources.append(shared)
    if len(set(sources)) != len(sources):
        raise ValueError("不同模块重复提供 Java 源")
    def patch(tree):
        for module in modules:
            module.apply(tree / PKG)
    with TemporaryDirectory(prefix="aoc2-v399s4-build-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
