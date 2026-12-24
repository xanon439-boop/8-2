#!/usr/bin/env python3
"""从固定 v391 游戏代码生成紧张度、中文国策、图集和旧国策退出补丁。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile

import build388
import focus392
from patch388 import PKG
import tension392
import zetvl392

ROOT=Path(__file__).resolve().parents[1]
BASE_SHA256="2943b058459c0ff9cdb113d5c20582ae4a3aefe3358fccdaa7dafd242c1eb697"

def patch(tree):
    package=tree/PKG
    tension392.patch(package)
    zetvl392.patch(package)
    focus392.patch(package)

def build(args,work):
    base=args.base or ROOT/"base/v391.dex"
    data=base.read_bytes()
    if hashlib.sha256(data).hexdigest()!=BASE_SHA256:
        raise ValueError("需要 v391 的原始 classes.dex")
    java=ROOT/"src/v392/java"/PKG
    build388.assemble(args,work,data,patch,[java/"Tension392.java",java/"FocusPresentation392.java"],[])

if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--base",type=Path)
    cli.add_argument("--tools",type=Path,default=Path(os.environ.get("AOC2_TOOLCHAIN","/workspace/aoc2-toolchain")))
    cli.add_argument("--jdk",type=Path)
    cli.add_argument("--output",type=Path,default=ROOT/"release/classes.dex")
    args=cli.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-build392-") as tmp:build(args,Path(tmp))
