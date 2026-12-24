#!/usr/bin/env python3
"""Verify the built DEX's Android, rendering and input call sites after baksmali."""
import argparse
import re
from pathlib import Path


ROOT = "age/of/civilizations2/jakowski/lukasz/"
BACKEND = "com/badlogic/gdx/backends/android/"


def method(root, file, signature):
    source = (root / (file + ".smali")).read_text()
    match = re.search(r"^\.method [^\n]*\b" + re.escape(signature) + r"\n(.*?)^\.end method$", source, re.M | re.S)
    if not match:
        raise AssertionError(f"{file} is missing {signature}")
    return match.group(1)


def ordered(body, *markers):
    offset = 0
    for marker in markers:
        next_offset = body.find(marker, offset)
        if next_offset < 0:
            raise AssertionError(f"Missing or out-of-order DEX instruction {marker!r}")
        offset = next_offset + len(marker)


def check(root, screen2=False):
    launch = method(root, ROOT + "AndroidLauncher", "onCreate(Landroid/os/Bundle;)V")
    ordered(launch, "Landroid/os/Build$VERSION;->SDK_INT:I", "0x1c", "if-lt", "layoutInDisplayCutoutMode:I",
            "0x1", "iput", "layoutInDisplayCutoutMode:I", "->setAttributes(")
    layout = method(root, BACKEND + "surfaceview/GLSurfaceView20", "surfaceChanged(Landroid/view/SurfaceHolder;III)V")
    ordered(layout, "Margin358;->beforeSurfaceChanged(", "invoke-super", "->surfaceChanged(")
    create = method(root, ROOT + "AoCGame", "create()V")
    ordered(create, "Margin358;->initialSize(II)V", "->setToOrtho(")
    size = method(root, ROOT + "Margin358", "initialSize(II)V")
    ordered(size, "->takeBaseline(", "CFG;->GAME_WIDTH:I", "CFG;->GAME_HEIGHT:I")
    ordered(method(root, ROOT + "AoCGame", "resize(II)V"), "Margin358;->resize(")
    ordered(method(root, ROOT + "AoCGame", "render()V"), "Margin358;->clear()V")
    scissor = method(root, "com/badlogic/gdx/scenes/scene2d/utils/ScissorStack", "pushGame(Lcom/badlogic/gdx/math/Rectangle;)Z")
    ordered(scissor, "MenuSurface;->project(", "->pushScissors(")
    touch = method(root, BACKEND + "AndroidTouchHandler", "onTouch(Landroid/view/MotionEvent;Lcom/badlogic/gdx/backends/android/DefaultAndroidInput;)V")
    ordered(touch, "MenuSurface;->begin(IFF)Z", "MenuSurface;->dragX(F)F", "MenuSurface;->dragY(F)F")
    for member in ("touchDown(IIII)Z", "touchDragged(III)Z", "touchUp(IIII)Z"):
        dispatch = method(root, ROOT + "AoCGame", member)
        ordered(dispatch, "HudInput399s;->route(IIII)Z", "move-result", "if-eqz", "return")
    print("PASS built SDK cutout guard, surface-before-create dimensions, frame and touch integration")
    if screen2:
        menu_draw = "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V"
        background = "CFG_Zetvl;->drawBG(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;I)V"
        ordered(method(root, ROOT + "Menu_Main", menu_draw), background, "->setColor(", background)
        ordered(method(root, ROOT + "Menu_zLoadingScreen", menu_draw), background, "->drawTNOLoadingscreen(")
        shared = method(root, ROOT + "CFG_Zetvl", "drawBG(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;I)V")
        ordered(shared, "ScreenBackground;->draw(", "return-void")
        print("PASS main-menu layers and loading-screen background use the shipped cover calculation")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("smali_root", type=Path, help="baksmali output root containing age/ and com/")
    parser.add_argument("--screen2", action="store_true", help="also verify the shared menu and loading-screen cover hook")
    arguments = parser.parse_args()
    check(arguments.smali_root, arguments.screen2)
