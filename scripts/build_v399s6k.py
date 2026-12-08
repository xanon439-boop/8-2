#!/usr/bin/env python3
"""从固定的 v399s6a 发行 DEX 构建 v399s6k（开发构建）：沿用 v399s6j 的整条构建链（含 src/v399s6j-perf 覆盖），
在编入 Java 源码时用 src/v399s6j-perf 里的同名类覆盖旧实现（性能优化，纯显示层，不新增存档字段），
并在最终汇编前由 scripts/prune_dead.py 删除 data/v399s6j_dead_classes.txt 里的冗余 app 类，
再由 scripts/prune_dead_methods.py 删除 data/v399s6k_dead_methods.txt 里 304 个从不被调用的方法。

覆盖机制：各旧补丁模块的 SOURCES 里，凡是 src/v399s6j-perf 下有同名文件的条目，整条换成 perf 目录里的文件；
旧版本目录的源码一字不动，旧版本仍可原样复现。被覆盖的类只编译一次，不会重复。

v399s6j-perf 覆盖的类（缓存状态集中在新增的 Perf400s6j，已有类不新增、不修改任何字段）：DipView400/DipDesk400（fit/wrap 与头部点数缓存）、LawDesk400/LawView400（详情缓存）、
ArmyDesk400/ArmyData400/Army400（缓存键与节流）、Board400（刷新间隔）、AssignBar400（布局缓存）。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble
import prune_dead
import prune_dead_methods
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
PERF = ROOT / "src/v399s6j-perf"
# 新增的辅助类：不覆盖任何旧类，直接编入（缓存状态都放在这里，已有类不新增字段）。
NEW = ("Perf400s6j.java",)


def overlay(paths):
    """把 SOURCES 里与 v399s6j-perf 同名的条目换成 perf 目录里的文件。"""
    out = []
    for path in paths:
        name = Path(path).name
        out.append(f"src/v399s6j-perf/{name}" if (PERF / name).is_file() else path)
    return out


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
    dip_sources = [ROOT / path for path in overlay(v399s6b_dip.SOURCES)]
    law_sources = [ROOT / path for path in overlay(v399s6b_law.SOURCES)]
    army_sources = [ROOT / path for path in overlay(v399s6c_army.SOURCES)]
    board_sources = [ROOT / path for path in overlay(v399s6e_board.SOURCES)]
    trade_sources = [ROOT / path for path in overlay(v399s6f_trade.SOURCES)]
    editor_sources = [ROOT / path for path in overlay(v399s6g_editor.SOURCES)]
    focus_sources = [ROOT / path for path in overlay(v399s6i_focus.SOURCES)]
    sources = [ROOT / path for path in ["src/v399s6j-perf/" + name for name in NEW] + overlay(v399s6b_ui.SOURCES + v399s6b_dip.SOURCES + v399s6b_law.SOURCES
                                               + v399s6c_army.SOURCES + v399s6e_board.SOURCES
                                               + v399s6f_trade.SOURCES + v399s6g_editor.SOURCES
                                               + v399s6i_focus.SOURCES)]
    # perf 目录里的每个文件都必须真的覆盖了某个旧类，否则说明文件名写错，直接报错。
    used = {path.name for path in sources}
    missing = sorted(p.name for p in PERF.glob("*.java") if p.name not in used)  # NEW 里的已在 sources 中
    if missing:
        parser.error("v399s6j-perf 里的文件没有对应的旧类可覆盖：" + "、".join(missing))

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

    # 最终汇编前删除冗余类并核对悬空引用（见 scripts/prune_dead.py）。
    def pre_assemble(smali):
        prune_dead.prune(smali)
        # v399s6k：再删除从不被调用的死方法（见 scripts/prune_dead_methods.py）。
        prune_dead_methods.prune(smali)

    args.pre_assemble = pre_assemble

    with TemporaryDirectory(prefix="aoc2-v399s6k-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
