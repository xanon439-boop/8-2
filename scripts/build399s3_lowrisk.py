#!/usr/bin/env python3
"""从 v399s3 开局归属修复版构建独立的规则和触控修复。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile
from zipfile import ZipFile, is_zipfile

from build388 import assemble
from v399s3_lowrisk import ai, economy, front, military, touch, war_queue


ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "release/v399s3-kr-owners/AoC2_v399s3_Earth6596_开局归属修复.zip"
BASE_HASH = "d3e8c85372c867e9f127cec6c68e64569f93e43de2eeb8d5ea8acc6f589b8da1"


def patch_methods(tree):
    ai.patch(tree)
    economy.patch(tree)
    military.patch(tree)
    front.patch(tree)
    war_queue.patch(tree)
    touch.patch(tree)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path, help="JDK 21 安装目录")
    parser.add_argument("--base", type=Path, default=BASE, help="归属修复版 ZIP 或 classes.dex")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            data = archive.read("classes.dex")
    else:
        data = args.base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_HASH:
        raise ValueError("基础 DEX 应为 v399s3 的 Earth 归属修复版")
    helper = ROOT / "src/v399s3-lowrisk/economy/EmergencyFuel399.java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s3-lowrisk-") as temporary:
        assemble(args, Path(temporary), data, patch_methods, [helper], [])


if __name__ == "__main__":
    main()
