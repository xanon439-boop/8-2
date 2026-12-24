#!/usr/bin/env python3
"""从固定的 v399s6a 发行 DEX 构建 v399s8（开发构建）：沿用 v399s7 的整条构建链（v399s6l 的 v399s6j 性能覆盖、冗余类与死方法清理、
资源路径别名，以及 v399s7 的民族精神界面），在最终补丁阶段追加事件添加/删除民族精神的 7 项修复
（scripts/v399s8_spirit_rules.py：SpiritRules.addBeforeMarket399s、removeName，Kr398g.spirit，ScenarioContent398j.get，删除精神的编辑器说明）。

v399s7 的构建脚本与产物不变；本脚本另行装配。已有类不新增、不删除字段，不改任何存档相关类；
新增类 SpiritOps400s8 / KrSpirit400s8 / KrIdeas400s8（状态只放静态变量）。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory

from build388 import ROOT, assemble
import build_v399s6k as K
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
import v399s6l_alias
import v399s7_spirit
import v399s8_spirit_rules


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=K.BASE)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    args = parser.parse_args()
    original = args.base.read_bytes()
    if hashlib.sha256(original).hexdigest() != K.DIGEST:
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s6a 发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要 Android SDK 的 android.jar")
    args.compile_only = (args.android_jar.resolve(),)
    args.declared_exceptions = True
    overlay = K.overlay
    dip_sources = [ROOT / path for path in overlay(v399s6b_dip.SOURCES)]
    law_sources = [ROOT / path for path in overlay(v399s6b_law.SOURCES)]
    army_sources = [ROOT / path for path in overlay(v399s6c_army.SOURCES)]
    board_sources = [ROOT / path for path in overlay(v399s6e_board.SOURCES)]
    trade_sources = [ROOT / path for path in overlay(v399s6f_trade.SOURCES)]
    editor_sources = [ROOT / path for path in overlay(v399s6g_editor.SOURCES)]
    focus_sources = [ROOT / path for path in overlay(v399s6i_focus.SOURCES)]
    sources = [ROOT / path for path in ["src/v399s6j-perf/" + name for name in K.NEW] + overlay(
        v399s6b_ui.SOURCES + v399s6b_dip.SOURCES + v399s6b_law.SOURCES + v399s6c_army.SOURCES
        + v399s6e_board.SOURCES + v399s6f_trade.SOURCES + v399s6g_editor.SOURCES + v399s6i_focus.SOURCES)]
    # v399s6l：新增别名表类（纯新增，不覆盖任何旧类）。
    sources += [ROOT / path for path in v399s6l_alias.SOURCES]
    # v399s7：民族精神界面（新增 4 个类 + 整类覆盖 CountrySpirits / CountrySpirits$View）。
    sources += [ROOT / path for path in v399s7_spirit.SOURCES]
    # v399s8：事件添加/删除民族精神修复（新增 3 个类，不覆盖任何旧类）。
    sources += [ROOT / path for path in v399s8_spirit_rules.SOURCES]
    used = {path.name for path in sources}
    missing = sorted(p.name for p in K.PERF.glob("*.java") if p.name not in used)
    if missing:
        parser.error("v399s6j-perf 里的文件没有对应的旧类可覆盖：" + "、".join(missing))

    def patch(tree):
        v399s6b_ui.apply(tree)
        v399s6b_dip.apply(tree, dip_sources)
        v399s6b_law.apply(tree, law_sources)
        v399s6c_army.apply(tree, army_sources)
        v399s6e_board.apply(tree, board_sources)
        v399s6c_ui.apply(tree)
        v399s6f_trade.apply(tree, trade_sources)
        v399s6g_editor.apply(tree, editor_sources)
        v399s6i_focus.apply(tree, focus_sources)
        # v399s6l：资源路径别名。与上面各补丁锚点互不相交（只改 DefaultAndroidFiles）。
        v399s6l_alias.apply(tree)
        # v399s7：民族精神界面。只改 AdaptiveUi$SpiritIcon 与 SpiritMenu382，与上面各补丁互不相交。
        v399s7_spirit.apply(tree)
        # v399s8：只改 SpiritRules、Kr398g.spirit、ScenarioContent398j.get 与 EventEditorUi$Editor.removeFields，与上面各补丁互不相交。
        v399s8_spirit_rules.apply(tree)

    def pre_assemble(smali):
        prune_dead.prune(smali)
        prune_dead_methods.prune(smali)

    args.pre_assemble = pre_assemble

    with TemporaryDirectory(prefix="aoc2-v399s8-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
