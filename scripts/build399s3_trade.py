#!/usr/bin/env python3
"""从最后的 Earth 省份资源修复版构建钢4原料贸易补丁。"""

import argparse
from hashlib import sha256
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from patch388 import PKG
from v399s3_trade import budget, convoys, desk, influence, law, market, panels, subject

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "release/v399s3-resources/AoC2_v399s3_省份资源修复.zip"
BASE_SHA = "661dec3a7625207dcd7d7c84e0edf50f9cb795cd7b86e6d525a3e3b29ef9147d"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            baseline = archive.read("classes.dex")
    else:
        baseline = args.base.read_bytes()
    if sha256(baseline).hexdigest() != BASE_SHA:
        raise ValueError("需要 v399s3 的省份资源修复版")
    sources = sorted((ROOT / "src/v399s3-trade").glob("TradeDesk*400.java"))

    def patch(tree):
        root = tree / PKG
        market.apply(root)
        influence.apply(root)
        law.apply(root)
        panels.apply(root)
        convoys.apply(root)
        budget.apply(root)
        subject.apply(root)
        desk.apply(root, sources)
    with TemporaryDirectory(prefix="aoc2-v399s3-trade-") as folder:
        assemble(args, Path(folder), baseline, patch, sorted((ROOT / "src/v399s3-trade").glob("*.java")), [])


if __name__ == "__main__":
    main()
