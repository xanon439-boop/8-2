#!/usr/bin/env python3
"""Build v399s9a with the v399s9 panel and audit fixes."""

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
import v399s9_panel
import s9fix_dip
import s9fix_editor
import s9fix_peace
import s9fix_rules
import s9fix_touch
import s9fix_trade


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
    panel_sources = [ROOT / path for path in v399s9_panel.SOURCES]
    sources += panel_sources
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
        v399s9_panel.apply(tree, panel_sources)

    def pre_assemble(smali):
        v399s9_panel.apply_post_overlay(smali)
        root = smali / v399s9_panel.PACKAGE
        s9fix_dip.apply(root)
        s9fix_editor.apply(root)
        s9fix_peace.apply(root)
        s9fix_rules.apply(root)
        s9fix_touch.apply(root)
        s9fix_trade.apply(root)
        prune_dead.prune(smali)
        prune_dead_methods.prune(smali)

    args.pre_assemble = pre_assemble

    with TemporaryDirectory(prefix="aoc2-v399s9-") as stage:
        assemble(args, Path(stage), original, patch, sources, [])


if __name__ == "__main__":
    main()
