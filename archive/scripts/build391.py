#!/usr/bin/env python3
"""从 v390 生成三天制、八国国策、燃油账目和未编组提醒补丁。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile

import build388
import focusclock391
import fuel391
import game391
import settings391
from patch388 import PKG

ROOT = Path(__file__).resolve().parents[1]
BASE_SHA256 = "cb95bf21bde4a40033fa364fa4d679bde3ca25c616f71ab030b00ae1672a634a"
JAVA_FILES = ("FocusClock391.java", "Fuel391.java", "KrFocus391.java", "Settings391.java", "Unassigned391.java")


def patch(tree):
    root = tree / PKG
    fuel391.patch(root)
    settings391.patch(root)
    focusclock391.patch(root)
    game391.patch(root)


def build(args, work):
    base = args.base or ROOT/"base/v390.dex"
    if not base.is_file() and args.base is None: base = ROOT/"release/classes.dex"
    data = base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_SHA256: raise ValueError("需要固定的 v390 基线 DEX")
    src = ROOT/"src/v391/java"/PKG
    build388.assemble(args, work, data, patch, [src/f for f in JAVA_FILES], [])


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--base",type=Path)
    cli.add_argument("--tools",type=Path,default=Path(os.environ.get("AOC2_TOOLCHAIN","/workspace/aoc2-toolchain")))
    cli.add_argument("--jdk",type=Path)
    cli.add_argument("--output",type=Path,default=ROOT/"release/classes.dex")
    args = cli.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-build391-") as work:
        build(args, Path(work))
