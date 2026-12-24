#!/usr/bin/env python3
"""在制作台 1.14 配套游戏 DEX 上构建屏幕适配补丁。"""

import argparse
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile, is_zipfile

from build388 import ROOT, assemble
from patch388 import P, PKG, once
from v399s4.edit import edit

BASE = ROOT / "release/v399s4-studio-1.14/classes.dex"
DIGEST = "9e2659c5267d81d82c6a60bf158431568f56429cc8623efa468bff1310349c2f"
SOURCES = (
    ROOT / "src/v399s4-screen/Margin358.java",
    ROOT / "src/v399s4-screen/MenuSurface.java",
)
OBSOLETE = ("Margin358$*.smali", "MenuSurface$*.smali")


def apply(tree):
    super_create = "    invoke-super {p0, p1}, Landroid/app/Activity;->onCreate(Landroid/os/Bundle;)V\n"
    # LibGDX already supplies the layout and immersive flags. Only allow the short-edge cutout.
    allow_short_edges = """
    sget v0, Landroid/os/Build$VERSION;->SDK_INT:I
    const/16 v2, 0x1c
    if-lt v0, v2, :cutout_configured

    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;
    move-result-object v0
    invoke-virtual {v0}, Landroid/view/Window;->getAttributes()Landroid/view/WindowManager$LayoutParams;
    move-result-object v2
    iget v3, v2, Landroid/view/WindowManager$LayoutParams;->layoutInDisplayCutoutMode:I
    const/4 v4, 0x1
    if-eq v3, v4, :cutout_configured
    const/4 v5, 0x3
    if-eq v3, v5, :cutout_configured
    iput v4, v2, Landroid/view/WindowManager$LayoutParams;->layoutInDisplayCutoutMode:I
    invoke-virtual {v0, v2}, Landroid/view/Window;->setAttributes(Landroid/view/WindowManager$LayoutParams;)V

    :cutout_configured
"""
    initial_writes = f"""    sput v1, {P}CFG;->GAME_WIDTH:I

    invoke-static {{}}, {P}Margin358;->init()V

    sput v2, {P}CFG;->GAME_HEIGHT:I
"""
    initial_size = f"""    invoke-static {{v1, v2}}, {P}Margin358;->initialSize(II)V

    invoke-static {{}}, {P}Margin358;->init()V
"""
    edit(tree / PKG, "AndroidLauncher", "onCreate(Landroid/os/Bundle;)V", lambda source:
         once(source, super_create, super_create + allow_short_edges))
    edit(tree / PKG, "AoCGame", "create()V", lambda source: once(source, initial_writes, initial_size))

    surface = tree / "com/badlogic/gdx/backends/android/surfaceview/GLSurfaceView20.smali"
    source = surface.read_text(encoding="utf-8")
    parent = "Landroid/opengl/GLSurfaceView;"
    callback = "surfaceChanged(Landroid/view/SurfaceHolder;III)V"
    if f".super {parent}\n" not in source or callback in source:
        raise ValueError("GLSurfaceView20 的继承与尺寸回调和发行基线不符")
    surface.write_text(source + f"""
.method public {callback}
    .locals 0

    invoke-static {{p0, p3, p4}}, {P}Margin358;->beforeSurfaceChanged(Landroid/view/View;II)V
    invoke-super {{p0, p1, p2, p3, p4}}, {parent}->{callback}

    return-void
.end method
""", encoding="utf-8")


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
        parser.error("基础游戏 DEX 的 SHA-256 与制作台 1.14 配套发行版不符")
    if not args.android_jar.is_file():
        parser.error("需要包含 Android 12 圆角 API 的 Android SDK android.jar")
    args.compile_only = (args.android_jar,)
    with TemporaryDirectory(prefix="aoc2-v399s4-screen-") as stage:
        assemble(args, Path(stage), original, apply, SOURCES, OBSOLETE)


if __name__ == "__main__":
    main()
