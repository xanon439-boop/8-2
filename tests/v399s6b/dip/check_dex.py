#!/usr/bin/env python3
"""v400 外交面板静态挂钩核对：反汇编 DEX，确认每个入口、互斥、拦截与旧回调改道都挂上，并核对字库。"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
DESK = PKG + "DipDesk400;->"
TRADE = PKG + "TradeDesk400;->"


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF or c == "\u00b7"


def check_font(root, repo):
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = {}
    for source in sorted((repo / "src/v399s6b-dip").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, source.name)
    for name in ("Law341", "CampaignTrade", "Dip345", "Equipment"):
        text = (root / f"{name}.smali").read_text(encoding="utf-8")
        for m in re.finditer(r'const-string(?:/jumbo)? \w+, "((?:[^"\\\n]|\\.)*)"', text):
            for c in decode(m.group(1)):
                if cjk(c):
                    need.setdefault(c, name + ".smali")
    missing = {c: s for c, s in need.items() if c not in have}
    assert not missing, "字库缺字：" + "，".join(f"{c}（{s}）" for c, s in sorted(missing.items()))
    for c in "总览紧张度志愿军":
        assert c in have, f"字库缺新文案用字：{c}"
    print(f"字库核对通过：{len(need)} 个汉字和符号全部在字库中")


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    jars = Path(sys.argv[2]) / "jars"
    repo = Path(__file__).resolve().parents[3]
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v400-dip-check-") as work:
        subprocess.run([java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                        "--jobs", "4", str(dex), "-o", work], check=True, stdout=subprocess.DEVNULL)
        root = Path(work) / "age/of/civilizations2/jakowski/lukasz"

        def read(name):
            return methods((root / f"{name}.smali").read_text(encoding="utf-8"))

        def has(name, signature, needle, count=1):
            body = read(name)[signature]
            assert body.count(needle) == count, f"{name}.{signature} 应含 {count} 处 {needle}，实际 {body.count(needle)}"
            return body

        game = read("AoCGame")
        # 1. 输入守卫：跟在贸易守卫之后，每个入口各一处
        for signature in ("touchDown(IIII)Z", "touchDragged(III)Z", "touchUp(IIII)Z", "touchCancelled(IIII)Z", "scrolled(FF)Z",
                          "keyDown(I)Z", "keyUp(I)Z", "keyTyped(C)Z", "mouseMoved(II)Z"):
            body = game[signature]
            assert body.count(DESK) >= 1, f"AoCGame.{signature} 缺少外交面板守卫"
            assert body.index(TRADE) < body.index(DESK), f"AoCGame.{signature} 外交面板守卫必须在贸易守卫之后"
        draws = [b for s, b in game.items() if DESK + "draw(" in b]
        assert len(draws) == 1, "外交面板 draw 只能挂一处"
        assert draws[0].index(TRADE + "draw(") < draws[0].index(DESK + "draw("), "外交面板在贸易面板之后绘制"
        cancels = [s for s, b in game.items() if DESK + "cancelInteraction()V" in b]
        dispose = [s for s, b in game.items() if DESK + "dispose()V" in b]
        assert cancels and dispose, "暂停、缩放要清理交互，销毁要释放面板"
        # 2. 地图手势与 HUD 拦截
        route = has("HudInput399s", "route(IIII)Z", DESK + "modal()Z")
        assert route.index(TRADE + "modal()Z") < route.index(DESK + "modal()Z"), "route 先放行贸易面板再放行外交面板"
        has("HudInput399s", "cancel()V", DESK + "cancelInteraction()V")
        has("Gesture379a", "systemCancel()V", DESK + "cancelInteraction()V")
        # 3. 与贸易互斥
        show = [b for s, b in read("TradeDesk400").items() if s.startswith("show(")]
        assert len(show) == 1 and show[0].count(DESK + "exclusive()V") == 1, "TradeDesk400.show 必须先关外交面板"
        assert show[0].index(DESK + "exclusive()V") < show[0].index("invoke-static", show[0].index(DESK + "exclusive()V") + 1), "exclusive 必须在最前"
        # 4. 入口
        has("DiplomaticIntel", [s for s in read("DiplomaticIntel") if DESK + "openFor(" in read("DiplomaticIntel")[s]][0], DESK + "openFor(")
        entry = read("Menu_InGame_CivInfo_Stats_Actions")
        assert any(DESK + "extend(" in b for b in entry.values()), "国家页左栏入口缺失"
        assert not any(PKG + "Dip345;->extend(" in b for b in entry.values()), "国家页不应再直接调用 Dip345.extend"
        ui = (root / "Ui366$4.smali").read_text(encoding="utf-8")
        assert ui.count(DESK + "openActive()V") == 1, "部门国家列表入口缺失"
        # 5. 旧回调改道到 Dip400，规则只有一份
        for index, target in ((7, "recallLegacy"), (8, "attacheLegacy"), (9, "liftLegacy"), (10, "embargoLegacy")):
            text = (root / f"Dip345${index}.smali").read_text(encoding="utf-8")
            assert PKG + f"Dip400;->{target}(" in text, f"Dip345${index} 未改道到 Dip400.{target}"
        text = (root / "Dip345$12.smali").read_text(encoding="utf-8")
        assert PKG + "Dip400;->partyLegacy(" in text, "Dip345$12 未改道到 Dip400.partyLegacy"
        # 5b. 顶部 HUD“外交”页签先试面板，打不开才走旧菜单；旧菜单本身不动
        tab = has("Dept314", "diplomacy(I)V", DESK + "openTab(I)Z")
        assert tab.index(DESK + "openTab(I)Z") < tab.index(PKG + "Vol340;->diplomacy(I)V"), "Dept314.diplomacy 必须先试面板"
        assert tab.count(PKG + "Vol340;->diplomacy(I)V") == 1, "Dept314.diplomacy 保留一条回落到旧菜单的路径"
        assert "diplomacy(I)V" in read("Vol340"), "Vol340.diplomacy 仍是回落路径"
        assert PKG + "Vol340;->diplomacy(I)V" in (root / "DipDesk400.smali").read_text(encoding="utf-8"), "“总览 ›”必须打开旧菜单"
        # 6. 存档：面板各类不含实例字段，也不可序列化
        for name in ("Dip400", "DipDesk400", "DipData400", "DipView400", "DipLayout400"):
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            for m in re.finditer(r"^\.field ((?:\w+ )*)([\w$]+):", text, re.M):
                assert "static " in m.group(1), f"{name}.{m.group(2)} 不应是实例字段"
            assert "Ljava/io/Serializable;" not in text, f"{name} 不应可序列化"
        check_font(root, repo)
    print("外交面板静态挂钩核对通过")


if __name__ == "__main__":
    main()
