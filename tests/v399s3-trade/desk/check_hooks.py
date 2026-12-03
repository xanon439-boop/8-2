#!/usr/bin/env python3
"""核对面板挂钩：每个输入入口的第一条调用都是 TradeDesk400，绘制在 PartyHold.draw 之后，入口改调 enter。"""

import re
import subprocess
import sys
import tempfile
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
HOOK = PKG + "TradeDesk400;->"


def methods(text):
    return {m.group(1): m.group(0) for m in re.finditer(r"^\.method [^\n]*? ([\w$<>]+\([^\n]*)\n.*?^\.end method", text, re.M | re.S)}


def first_call(body):
    for line in body.splitlines()[1:]:
        line = line.strip()
        if line.startswith("invoke-"):
            return line
        if line.startswith((".registers", ".locals", ".line", ".param", ".annotation")) or not line:
            continue
    return ""


def main():
    dex = Path(sys.argv[1]).resolve()
    tools = Path(sys.argv[2])
    jars = tools / "jars"
    if not jars.is_dir():
        print("跳过挂钩核对：找不到 baksmali 工具目录", jars)
        return
    with tempfile.TemporaryDirectory(prefix="aoc2-desk-hooks-") as work:
        subprocess.run(["java", "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(dex), "-o", work], check=True, stdout=subprocess.DEVNULL)
        root = Path(work) / "age/of/civilizations2/jakowski/lukasz"
        game = (root / "AoCGame.smali").read_text(encoding="utf-8")
        found = methods(game)
        expected = {
            "touchDown(IIII)Z": "down(III)Z",
            "touchDragged(III)Z": "move(III)Z",
            "touchUp(IIII)Z": "up(III)Z",
            "touchCancelled(IIII)Z": "cancel(I)Z",
            "scrolled(FF)Z": "scrolled(F)Z",
            "keyDown(I)Z": "keyDown(I)Z",
            "keyUp(I)Z": "keyUp(I)Z",
        }
        for signature, hook in expected.items():
            body = found[signature]
            call = first_call(body)
            assert HOOK + hook in call, f"{signature} 的第一条调用不是面板：{call}"
            # 返回值为真时立即返回，不再走地图
            assert re.search(r"move-result v0\n\n\s+if-eqz v0, :\w+\n\n\s+return v0", body), signature
        order = [m.start() for m in re.finditer(re.escape(PKG + "PartyHold;->draw("), game)]
        mine = [m.start() for m in re.finditer(re.escape(HOOK + "draw("), game)]
        assert len(order) == 1 and len(mine) == 1 and 0 < mine[0] - order[0] < 400, "面板应紧跟 PartyHold.draw 绘制"
        for name in ("Top397w", "CampaignTrade"):
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            assert HOOK + "enter(" in text and PKG + "Trade339;->main(" not in text, name + " 入口应改调 enter"
        trade = (root / "Trade339.smali").read_text(encoding="utf-8")
        assert ".method static legacy400(" in trade and HOOK + "route(" in trade
        print("挂钩核对通过：触控、滚轮、返回键在地图之前，面板紧随 PartyHold 绘制，入口改调 enter")


if __name__ == "__main__":
    main()
