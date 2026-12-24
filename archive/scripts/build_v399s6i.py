#!/usr/bin/env python3
"""从固定的 v399s6a 发行 DEX 构建 v399s6i（开发构建）：沿用 v399s6g 的整条补丁链
（v399s6b 链、军队调拨面板、看板面板、手机实测修复、v399s6f 贸易修复、v399s6g 剧本编辑器涂色增强），
并在链尾挂入 v399s6i 国策导入防护与已损坏本地国策只读自动恢复。

Java 源码沿用 src/v399s6b、src/v399s6b-dip、src/v399s6b-law、src/v399s6c-army、src/v399s6d-board、
src/v399s6f-trade、src/v399s6g-editor，新增 src/v399s6i-focus，不在旧版 DEX 上再并一次，避免重复类。"""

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
import v399s6f_trade
import v399s6g_editor
import v399s6i_focus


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
               + v399s6c_army.SOURCES + v399s6e_board.SOURCES + v399s6f_trade.SOURCES
               + v399s6g_editor.SOURCES + v399s6i_focus.SOURCES]
    dip_sources = [ROOT / path for path in v399s6b_dip.SOURCES]
    law_sources = [ROOT / path for path in v399s6b_law.SOURCES]
    army_sources = [ROOT / path for path in v399s6c_army.SOURCES]
    board_sources = [ROOT / path for path in v399s6e_board.SOURCES]
    trade_sources = [ROOT / path for path in v399s6f_trade.SOURCES]
    editor_sources = [ROOT / path for path in v399s6g_editor.SOURCES]
    focus_sources = [ROOT / path for path in v399s6i_focus.SOURCES]

    def patch(tree):
        v399s6b_ui.apply(tree)
        v399s6b_dip.apply(tree, dip_sources)
        # 法律面板的钩子锚定在外交面板生成的标签上，必须在 dip.apply 之后。
        v399s6b_law.apply(tree, law_sources)
        # 军队调拨面板的钩子锚定在法律面板生成的标签上，必须在 law.apply 之后。
        v399s6c_army.apply(tree, army_sources)
        # 看板的钩子锚定在军队调拨面板生成的标签上，必须紧跟 army.apply。
        v399s6e_board.apply(tree, board_sources)
        v399s6c_ui.apply(tree)
        v399s6f_trade.apply(tree, trade_sources)
        v399s6g_editor.apply(tree, editor_sources)
        v399s6i_focus.apply(tree, focus_sources)

    with TemporaryDirectory(prefix="aoc2-v399s6i-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
