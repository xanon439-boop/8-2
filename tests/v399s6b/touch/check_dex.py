#!/usr/bin/env python3
"""v399s6b 静态挂钩核对：反汇编 DEX，确认每个改动点都挂上 Touch399s6b，且顺序正确。"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
TOUCH = PKG + "Touch399s6b;->"


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    jars = Path(sys.argv[2]) / "jars"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6b-check-") as work:
        subprocess.run([java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(dex), "-o", work], check=True, stdout=subprocess.DEVNULL)
        root = Path(work) / "age/of/civilizations2/jakowski/lukasz"

        def read(name):
            return methods((root / f"{name}.smali").read_text(encoding="utf-8"))

        def has(name, signature, needle, count=1):
            body = read(name)[signature]
            assert body.count(needle) == count, f"{name}.{signature} 应含 {count} 处 {needle}，实际 {body.count(needle)}"
            return body

        lift = TOUCH + "atLeastTouch(I)I"
        # 1. 48 dp 触控下限
        has("Army378", "rowH()I", lift)
        has("Army382", "place()Z", lift)
        has("Army378Detail", "fits(I)Z", lift)
        has("Army378Detail", "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;JI)V", lift)
        has("Command376", "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V", lift)
        has("Outline340", "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V", lift, 2)
        has("Hoi4Hud", f"syncAlertBar({PKG}MenuManager;I)V", lift)
        touch_size = has("FrontRoster", "touchSize(Landroid/app/Activity;)I", "0x42400000")
        assert "0x42300000" not in touch_size, "FrontRoster.touchSize 仍是 44 dp"
        has("Dept397y", "title(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;Ljava/lang/String;IIIILcom/badlogic/gdx/graphics/Color;Z)V",
            TOUCH + "strip(III)I")
        # 3. 点击容差
        for name, signature in (("FieldTouch", "slop()I"), ("Army378Input", "slop()I"), ("Gesture379a", "close(II)Z")):
            has(name, signature, TOUCH + "slop(I)I")
        # 2. 地图模式条
        route = has("HudInput399s", "route(IIII)Z", TOUCH + "gate(IIII)I")
        assert route.index(PKG + "TradeDesk400;->modal()Z") < route.index(TOUCH + "gate("), "模式条手势在面板放行之后才判断"
        has("HudInput399s", f"captureResult(Z{PKG}MenuManager;)Z", TOUCH + "passing()Z")
        has("HudInput399s", "cancelPointer399s6a(I)V", TOUCH + "cancelPointer(I)V")
        has("HudInput399s", "clearPointers399s6()V", TOUCH + "reset()V")
        hud = (root / "HudInput399s.smali").read_text(encoding="utf-8")
        for name in ("captured", "outside", "modeOwner"):
            assert not re.search(rf"^\.field private static {name}[:\s]", hud, re.M), f"{name} 应为包内可见"
        game = read("AoCGame")
        for signature in ("touchDown(IIII)Z", "touchDragged(III)Z"):
            body = game[signature]
            assert body.count(TOUCH + "replay(") == 1, signature
            assert body.index(PKG + "HudInput399s;->route(") < body.index(TOUCH + "replay(") < body.index(PKG + "TradeDesk400;->"), signature
        for signature, hook in (("keyDown(I)Z", "keyDown(I)Z"), ("keyUp(I)Z", "keyUp(I)Z")):
            body = game[signature]
            assert body.count(TOUCH + hook) == 1, signature
            assert body.index(PKG + "TradeDesk400;->" + hook) < body.index(TOUCH + hook), signature
        # 4. 集团军详情
        for name, target in (("down", "armyDown"), ("move", "armyMove"), ("up", "armyUp")):
            has("Army378", f"{name}(III)Z", TOUCH + f"{target}(III)Z")
        up = read("Touch")["actionUp399s6bBase(III)V"]
        assert up.count(TOUCH + "closeDetailOnTap()Z") == 1
        assert up.index(PKG + "MenuManager;->actionUp(II)Z") < up.index(TOUCH + "closeDetailOnTap()Z") < up.index(
            PKG + "Map_TouchManager;->actionUp(II)V"), "关详情应在菜单之后、地图抬起之前"
        # 修复：集团军台预留用放大前的行高；收尾清掉关闭标记；紧凑卖家行按压缩比去次要项
        place = has("Army378", "placeBar()V", TOUCH + "deskRow()I")
        assert place.count(PKG + "Army378;->rowH()I") == 1, "placeBar 里只剩命令条自己的 rowH"
        up_shell = read("Touch")["actionUp(III)V"]
        assert up_shell.count(TOUCH + "clearClose()V") == 1 and "actionUp399s6bBase(III)V" in up_shell, "actionUp 收尾清关闭标记"
        base_up = read("Touch")["actionUp399s6bBase(III)V"]
        assert base_up.count(TOUCH + "closeDetailOnTap()Z") == 1, "关详情挂钩在基础方法里"
        has("Touch", "resetAllModes()V", TOUCH + "clearClose()V")
        has("TradeDeskView400", f"drawCompactSellers(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;{PKG}TradeDeskLayout400$Layout;IZ)V",
            TOUCH + "compactLine(")
        # 5. 提醒块
        has("Alert352", "drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V", TOUCH + "dimAlert(")
        # 贸易面板
        has("TradeDeskView400", f"fitOrderLine({PKG}TradeDeskData400$Seller;I)Ljava/lang/String;", TOUCH + "fitLimit(")
    print("静态挂钩核对通过：48 dp、模式条、容差、集团军详情、提醒块与贸易行均已挂接")


if __name__ == "__main__":
    main()
