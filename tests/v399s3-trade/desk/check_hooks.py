#!/usr/bin/env python3
"""核对面板挂钩：每个输入入口的第一条调用都是 TradeDesk400，绘制在 PartyHold.draw 之后，入口改调 enter。"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
HOOK = PKG + "TradeDesk400;->"


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def first_call(body):
    for line in body.splitlines()[1:]:
        line = line.strip()
        if line.startswith("invoke-"):
            return line
        if line.startswith((".registers", ".locals", ".line", ".param", ".annotation")) or not line:
            continue
    return ""


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF


def check_font(root):
    """字库必须覆盖 src/v399s3-trade 全部 .java 字符串字面量，以及面板显示的外部类（贸易法名、资源名等）文字。"""
    repo = Path(__file__).resolve().parents[3]
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = {}
    for source in sorted((repo / "src/v399s3-trade").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, source.name)
    for name in ("Law341", "CampaignTrade", "Dip345"):
        text = (root / f"{name}.smali").read_text(encoding="utf-8")
        for m in re.finditer(r'const-string(?:/jumbo)? \w+, "((?:[^"\\\n]|\\.)*)"', text):
            for c in decode(m.group(1)):
                if cjk(c):
                    need.setdefault(c, name + ".smali")
    missing = {c: s for c, s in need.items() if c not in have}
    assert not missing, "字库缺字：" + "，".join(f"{c}（{s}）" for c, s in sorted(missing.items()))
    assert "售" in have, "TradeLaw399s 的“售”必须在字库里"
    print(f"字库核对通过：{len(need)} 个汉字和符号全部在字库中")


def main():
    if not __debug__:
        raise SystemExit("挂钩核对需要启用 Python 断言，请移除 PYTHONOPTIMIZE")
    dex = Path(sys.argv[1]).resolve()
    tools = Path(sys.argv[2])
    jars = tools / "jars"
    if not jars.is_dir():
        raise SystemExit(f"挂钩核对失败：找不到 baksmali 工具目录 {jars}")
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    with tempfile.TemporaryDirectory(prefix="aoc2-desk-hooks-") as work:
        subprocess.run([java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(dex), "-o", work], check=True, stdout=subprocess.DEVNULL)
        root = Path(work) / "age/of/civilizations2/jakowski/lukasz"
        game = (root / "AoCGame.smali").read_text(encoding="utf-8")
        found = methods(game)
        expected = {
            "touchDown(IIII)Z": "down(IIII)Z",
            "touchDragged(III)Z": "move(III)Z",
            "touchUp(IIII)Z": "up(IIII)Z",
            "touchCancelled(IIII)Z": "cancel(I)Z",
            "scrolled(FF)Z": "scrolled(F)Z",
            "keyDown(I)Z": "keyDown(I)Z",
            "keyUp(I)Z": "keyUp(I)Z",
            "keyTyped(C)Z": "modal()Z",
            "mouseMoved(II)Z": "modal()Z",
        }
        for signature, hook in expected.items():
            body = found[signature]
            call = first_call(body)
            assert HOOK + hook in call, f"{signature} 的第一条调用不是面板：{call}"
            # 返回值为真时立即返回，不再走地图
            assert re.search(r"move-result v0\n\n\s+if-eqz v0, :\w+\n\n\s+"
                             r"invoke-direct/range .*clearTradeMapMove400\(\)V\n\n\s+return v0", body), signature
        for signature, hook in (("pause()V", "cancelInteraction()V"), ("resize(II)V", "cancelInteraction()V"),
                                ("dispose()V", "dispose()V")):
            assert HOOK + hook in first_call(found[signature]), signature
        gesture = methods((root / "Gesture379a.smali").read_text(encoding="utf-8"))
        assert HOOK + "cancelInteraction()V" in first_call(gesture["systemCancel()V"])
        order = [m.start() for m in re.finditer(re.escape(PKG + "PartyHold;->draw("), game)]
        mine = [m.start() for m in re.finditer(re.escape(HOOK + "draw("), game)]
        assert len(order) == 1 and len(mine) == 1 and 0 < mine[0] - order[0] < 400, "面板应紧跟 PartyHold.draw 绘制"
        for name in ("Top397w", "CampaignTrade"):
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            assert HOOK + "enter(" in text and PKG + "Trade339;->main(" not in text, name + " 入口应改调 enter"
        trade = (root / "Trade339.smali").read_text(encoding="utf-8")
        assert HOOK + "enter(" in first_call(methods(trade)[f"main({PKG}CampaignTrade$Desk;)V"])
        assert "legacy400(" not in trade and all(not (root / f"Trade339${i}.smali").exists() for i in range(2, 8))
        desk = methods((root / "CampaignTrade$Desk.smali").read_text(encoding="utf-8"))
        assert HOOK + "advancedBack(" in desk["overview()V"]
        assert "refresh400(Z)Z" in desk["refresh()Z"] and "->preview(" in desk["refresh400(Z)Z"]
        for direction in ("LEFT", "RIGHT", "TOP", "BOT"):
            assert "MAP_MOVE_" + direction in found["clearTradeMapMove400()V"]
        check_font(root)
        print("挂钩核对通过：触控、滚轮、返回键在地图之前，面板紧随 PartyHold 绘制，入口改调 enter")


if __name__ == "__main__":
    main()
