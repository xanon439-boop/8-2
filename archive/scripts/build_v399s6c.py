#!/usr/bin/env python3
"""从固定的 v399s6a 发行 DEX 构建 v399s6c：v399s6b 的整条补丁链，链尾追加手机实测修复（小地图偏移、命令菜单页签条、外交页签直达面板），
并在法律面板之后挂入钢4式“军队调拨”整屏面板 ArmyDesk400（开发构建，尚未发布）。

Java 源码沿用 src/v399s6b、src/v399s6b-dip、src/v399s6b-law 里的文件，新增 src/v399s6c-army，不在 v399s6b 的 DEX 上再并一次，避免重复类。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble
import v399s6b_dip
import v399s6b_law
import v399s6b_ui
import v399s6c_army
import v399s6c_ui


BASE = ROOT / "release/v399s6a/classes.dex"
DIGEST = "2597c67870237d975bbf8072206b2e824fe735c9a83557f6532a430af07cfb3a"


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
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s6a 发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要 Android SDK 的 android.jar")
    args.compile_only = (args.android_jar.resolve(),)
    args.declared_exceptions = True
    sources = [ROOT / path for path in v399s6b_ui.SOURCES + v399s6b_dip.SOURCES + v399s6b_law.SOURCES
               + v399s6c_army.SOURCES]
    dip_sources = [ROOT / path for path in v399s6b_dip.SOURCES]
    law_sources = [ROOT / path for path in v399s6b_law.SOURCES]
    army_sources = [ROOT / path for path in v399s6c_army.SOURCES]

    def patch(tree):
        v399s6b_ui.apply(tree)
        v399s6b_dip.apply(tree, dip_sources)
        # 法律面板的钩子锚定在外交面板生成的标签上，必须在 dip.apply 之后。
        v399s6b_law.apply(tree, law_sources)
        # 军队调拨面板的钩子锚定在法律面板生成的标签上，必须在 law.apply 之后；它与 v399s6c_ui 改的位置互不相干，
        # 放在 c_ui 之前，使四个整屏面板的钩子（贸易 → 外交 → 法律 → 军队）连在一起，c_ui 的手机实测修复仍留在链尾。
        v399s6c_army.apply(tree, army_sources)
        v399s6c_ui.apply(tree)

    with TemporaryDirectory(prefix="aoc2-v399s6c-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
