#!/usr/bin/env python3
"""从固定的 v399s6a 发行 DEX 构建 v399s6e（开发构建）：v399s6d 的整条补丁链（v399s6b 链、军队调拨面板、手机实测修复），
并在军队调拨面板之后挂入政治、建设、海军三页的钢4式“看板”整屏面板 Board400。

Java 源码沿用 src/v399s6b、src/v399s6b-dip、src/v399s6b-law、src/v399s6c-army 里的文件，新增 src/v399s6d-board，
不在旧版 DEX 上再并一次，避免重复类。v399s6d 发行版由提交 f902f5c 上的 build_v399s6c.py 构建。"""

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
import v399s6e_board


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
               + v399s6c_army.SOURCES + v399s6e_board.SOURCES]
    dip_sources = [ROOT / path for path in v399s6b_dip.SOURCES]
    law_sources = [ROOT / path for path in v399s6b_law.SOURCES]
    army_sources = [ROOT / path for path in v399s6c_army.SOURCES]
    board_sources = [ROOT / path for path in v399s6e_board.SOURCES]

    def patch(tree):
        v399s6b_ui.apply(tree)
        v399s6b_dip.apply(tree, dip_sources)
        # 法律面板的钩子锚定在外交面板生成的标签上，必须在 dip.apply 之后。
        v399s6b_law.apply(tree, law_sources)
        # 军队调拨面板的钩子锚定在法律面板生成的标签上，必须在 law.apply 之后；它与 v399s6c_ui 改的位置互不相干，
        # 放在 c_ui 之前，使四个整屏面板的钩子（贸易 → 外交 → 法律 → 军队）连在一起，c_ui 的手机实测修复仍留在链尾。
        v399s6c_army.apply(tree, army_sources)
        # 看板的钩子锚定在军队调拨面板生成的标签上，必须紧跟 army.apply。
        v399s6e_board.apply(tree, board_sources)
        v399s6c_ui.apply(tree)

    with TemporaryDirectory(prefix="aoc2-v399s6e-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
