#!/usr/bin/env python3
"""使用固定 v389 基线构建三天制和地图指挥修正版。"""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile
from types import SimpleNamespace

import build388
import clock390
import operational390
import rules390
import tension390
import ui390
from patch388 import PKG

ROOT = Path(__file__).resolve().parents[1]
BASE_SHA256 = "b59109435453a8628c9a153aec83f8c33205a2115306b0a9579b2dbedbe056d4"
JAVA_FILES = ["ArmyLimit389.java", "Hud390.java", "Marshal389.java", "Marshal389Ui.java", "Tempo390.java", "Tension390.java"]


def patch(tree):
    root = tree / PKG
    ui390.patch(root)
    rules390.patch(root)
    tension390.patch(root)
    clock390.patch(root)
    operational390.patch(root)


def build(args, work):
    base = args.base or ROOT / "base/v389.dex"
    if not args.base and not base.is_file():
        base = ROOT / "release/classes.dex"
        if not base.is_file() or hashlib.sha256(base.read_bytes()).hexdigest() != BASE_SHA256:
            import build389
            old = work / "v389"
            old.mkdir()
            base = old / "v389.dex"
            build389.build(SimpleNamespace(base=None, jdk=args.jdk, tools=args.tools, output=base), old)
    data = base.read_bytes()
    if hashlib.sha256(data).hexdigest() != BASE_SHA256:
        raise ValueError("需要已发布的 v389 DEX，SHA-256 不匹配")
    src = ROOT / "src/v390/java" / PKG
    build388.assemble(args, work, data, patch, [src / name for name in JAVA_FILES],
                      ["ArmyLimit389$*.smali", "Marshal389$*.smali", "Marshal389Ui$*.smali"])


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--base", type=Path, help="指定 v389 的 classes.dex")
    cli.add_argument("--tools", type=Path, default=Path(os.environ.get("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    cli.add_argument("--jdk", type=Path, help="指定 JDK，默认工具包中的 Temurin 21")
    cli.add_argument("--output", type=Path, default=ROOT / "release/classes.dex")
    args = cli.parse_args()
    with tempfile.TemporaryDirectory(prefix="aoc2-build390-") as tmp:
        build(args, Path(tmp))
