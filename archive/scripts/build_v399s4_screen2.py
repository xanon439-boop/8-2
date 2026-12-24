#!/usr/bin/env python3
"""在正式 v399s4-screen-1 游戏字节码上构建屏幕适配第二版。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import ROOT, assemble
from patch388 import P, PKG
from v399s4.edit import body, edit

BASE_COMMIT = "db46d67029178c8bd0322001b271d0b91a11a501"
BASE = ROOT / "release/v399s4-screen-1/classes.dex"
DIGEST = "955465dd8aecaef9b5b8068dc4e4dbab4a675f0749de3e46adc9ce219d348915"
SOURCES = tuple(ROOT / "src/v399s4-screen-2" / (name + ".java")
                for name in ("Margin358", "MenuSurface", "ScreenBackground"))
OBSOLETE = ("Margin358$*.smali", "MenuSurface$*.smali")


def apply(tree):
    draw = "(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;I)V"
    edit(tree / PKG, "CFG_Zetvl", "drawBG" + draw, body(f"""
    invoke-static {{p0, p1}}, {P}ScreenBackground;->draw{draw}
    return-void
"""))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, default=BASE)
    parser.add_argument("--android-jar", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--tools", type=Path, default=Path(os.getenv("AOC2_TOOLCHAIN", "/workspace/aoc2-toolchain")))
    parser.add_argument("--jdk", type=Path)
    args = parser.parse_args()
    if is_zipfile(args.base):
        with ZipFile(args.base) as archive:
            original = archive.read("classes.dex")
    else:
        original = args.base.read_bytes()
    if hashlib.sha256(original).hexdigest() != DIGEST:
        parser.error("基础游戏 DEX 的 SHA-256 与 v399s4-screen-1 正式版不符")
    if not args.android_jar.is_file():
        parser.error("需要含 Android 12 圆角 API 的 Android SDK android.jar")
    args.compile_only = (args.android_jar,)
    with TemporaryDirectory(prefix="aoc2-v399s4-screen2-") as stage:
        assemble(args, Path(stage), original, apply, SOURCES, OBSOLETE)


if __name__ == "__main__":
    main()
