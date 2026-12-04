#!/usr/bin/env python3
"""v400 法律与政党面板静态挂钩核对：反汇编候选 DEX 与基线 DEX（release/v399s6a/classes.dex），
确认输入守卫顺序、绘制与清理、入口改道、旧回调改道、电脑规则方法体不变、存档字段不变、面板类不可序列化，并核对字库。"""

import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
LAW = PKG + "LawDesk400;->"
DIP = PKG + "DipDesk400;->"
TRADE = PKG + "TradeDesk400;->"

# 字库需要核对的外部类（面板里直接显示它们的文字）
# 与 scripts/v399s6b_law.py 的 EXTERNAL 逐项一致（那边带 .smali 后缀）；check_font 之后另有一条断言守住这一点。
EXTERNAL = ("Law341", "TradeLaw399s", "TradeMarket399s", "PartyDecisions", "PartyDecisions$Action",
            "PartyDecisions$Preview", "PartyRoutes", "PartyRoutes$Route", "PartyGovernment", "PartyPolitics",
            "PartyElections", "Dip345", "Equipment")


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF or c == "·"


def check_font(root, repo):
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = {}
    for source in sorted((repo / "src/v399s6b-law").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, source.name)
    script = (repo / "scripts/v399s6b_law.py").read_text(encoding="utf-8")
    block = re.search(r"^EXTERNAL = \((.*?)\)\n", script, re.M | re.S)
    assert block, "找不到构建脚本里的 EXTERNAL"
    built = tuple(re.findall(r'"([^"]+)\.smali"', block.group(1)))
    assert built == EXTERNAL, f"构建脚本与静态核对扫描的外部类不一致：{built} / {EXTERNAL}"
    for name in EXTERNAL:
        text = (root / f"{name}.smali").read_text(encoding="utf-8")
        for m in re.finditer(r'const-string(?:/jumbo)? \w+, "((?:[^"\\\n]|\\.)*)"', text):
            for c in decode(m.group(1)):
                if cjk(c):
                    need.setdefault(c, name + ".smali")
    missing = {c: s for c, s in need.items() if c not in have}
    assert not missing, "字库缺字：" + "，".join(f"{c}（{s}）" for c, s in sorted(missing.items()))
    print(f"字库核对通过：{len(need)} 个汉字和符号全部在字库中")


def fields(text):
    """字段集合（忽略 private/public/protected：前序补丁为跨类访问把个别静态字段放宽到包内可见，不影响存档）。"""
    return Counter(re.sub(r"^\.field (?:(?:private|public|protected) )?", ".field ", m.group(0).strip())
                   for m in re.finditer(r"^\.field [^\n]*", text, re.M))


def body_without_header(text):
    return text.split("\n", 1)[1]


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    jars = Path(sys.argv[2]) / "jars"
    repo = Path(__file__).resolve().parents[3]
    base_dex = repo / "release/v399s6a/classes.dex"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v400-law-check-") as work:
        out = {}
        for tag, path in (("new", dex), ("base", base_dex)):
            target = Path(work) / tag
            subprocess.run([java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                            "--jobs", "4", str(path), "-o", str(target)], check=True, stdout=subprocess.DEVNULL)
            out[tag] = target / "age/of/civilizations2/jakowski/lukasz"
        root, base = out["new"], out["base"]

        def read(name, where=None):
            return methods(((where or root) / f"{name}.smali").read_text(encoding="utf-8"))

        def has(name, signature, needle, count=1):
            body = read(name)[signature]
            assert body.count(needle) == count, f"{name}.{signature} 应含 {count} 处 {needle}，实际 {body.count(needle)}"
            return body

        game = read("AoCGame")
        # 1. 输入守卫：贸易 → 外交 → 法律，每个入口各一处
        for signature in ("touchDown(IIII)Z", "touchDragged(III)Z", "touchUp(IIII)Z", "touchCancelled(IIII)Z", "scrolled(FF)Z",
                          "keyDown(I)Z", "keyUp(I)Z", "keyTyped(C)Z", "mouseMoved(II)Z"):
            body = game[signature]
            assert body.count(LAW) == 1, f"AoCGame.{signature} 法律面板守卫应恰好一处"
            assert body.index(TRADE) < body.index(DIP) < body.index(LAW), f"AoCGame.{signature} 守卫顺序必须是 贸易、外交、法律"
        draws = [b for s, b in game.items() if LAW + "draw(" in b]
        assert len(draws) == 1, "法律面板 draw 只能挂一处"
        d = draws[0]
        assert d.index(TRADE + "draw(") < d.index(DIP + "draw(") < d.index(LAW + "draw("), "绘制顺序必须是 贸易、外交、法律"
        for call in ("cancelInteraction()V", "dispose()V"):
            hit = [s for s, b in game.items() if LAW + call in b]
            assert len(hit) == 1, f"AoCGame 里 {call} 应只挂一处"
            assert game[hit[0]].index(DIP + call) < game[hit[0]].index(LAW + call), f"{call} 先外交后法律"
        assert "pause" in [s for s, b in game.items() if LAW + "cancelInteraction()V" in b][0], "暂停时清理交互"
        assert "dispose" in [s for s, b in game.items() if LAW + "dispose()V" in b][0], "销毁时释放面板"
        pan = [b for s, b in game.items() if LAW + "modal()Z" in b and DIP + "modal()Z" in b and s.startswith("render(")]
        assert pan, "地图平移处缺少法律面板的 modal 判断"
        assert re.search(re.escape(LAW + "modal()Z") + r"\n\n    move-result v0\n\n    if-nez v0, :", pan[0]), "地图平移的跳转形态"
        # 2. 地图手势与 HUD 拦截
        route = has("HudInput399s", "route(IIII)Z", LAW + "modal()Z")
        assert route.index(TRADE + "modal()Z") < route.index(DIP + "modal()Z") < route.index(LAW + "modal()Z"), "route 放行顺序 贸易、外交、法律"
        has("HudInput399s", "cancel()V", LAW + "cancelInteraction()V")
        has("Gesture379a", "systemCancel()V", LAW + "cancelInteraction()V")
        # 3. 互斥：贸易面板、外交面板打开前先关法律面板
        show = [b for s, b in read("TradeDesk400").items() if s.startswith("show(")]
        assert len(show) == 1 and show[0].count(LAW + "exclusive()V") == 1, "TradeDesk400.show 必须先关法律面板"
        assert show[0].index(DIP + "exclusive()V") < show[0].index(LAW + "exclusive()V"), "先外交后法律"
        dip_show = [b for s, b in read("DipDesk400").items() if s.startswith("show(")]
        assert len(dip_show) == 1 and dip_show[0].count(LAW + "exclusive()V") == 1, "DipDesk400.show 必须先关法律面板"
        # 4. 入口改道：方法头先尝试打开面板，放不下回落旧菜单
        for name, signature, call in (("PartyDecisions", "open()V", "openParties()Z"),
                                      ("PartyDecisions", "openParty(Ljava/lang/String;)V", "openParty(Ljava/lang/String;)Z"),
                                      ("Law341", "occMenu(ILjava/lang/Runnable;)V", "openOcc(ILjava/lang/Runnable;)Z")):
            body = has(name, signature, LAW + call)
            lines = [l.strip() for l in body.splitlines() if l.strip() and not l.strip().startswith((".param", ".end param", ".annotation"))]
            registers = next(i for i, l in enumerate(lines) if l.startswith(".registers"))
            assert LAW + call in lines[registers + 1], f"{name}.{signature} 入口钩子必须紧跟 .registers"
            assert re.search(re.escape(LAW + call) + r"\n\n    move-result v0\n\n    if-eqz v0, :\w+\n\n    return-void", body), f"{name}.{signature} 入口钩子形态"
        decide = (root / "Decide358.smali").read_text(encoding="utf-8")
        assert "法律与政党 · " in decode(decide) and "政党决议 · " not in decode(decide), "政党菜单入口文案"
        assert "—— 法律与政党 ——" in decode(decide) and "—— 政党决议 ——" not in decode(decide), "政党菜单分隔条文案"
        # 5. 旧确认回调 lambda$6 改道到 Law400.partyLegacy，规则只有一份
        pd = read("PartyDecisions")
        lam = [b for s, b in pd.items() if s.startswith("lambda$6(")]
        assert len(lam) == 1, "找不到 PartyDecisions.lambda$6"
        assert PKG + "Law400;->partyLegacy(" in lam[0], "lambda$6 未改道到 Law400.partyLegacy"
        assert "PoliticalPower;->spend" not in lam[0] and "PartyDecisions;->apply(" not in lam[0], "lambda$6 不应再自己扣点或 apply"
        assert PKG + "PartyDecisions;->current(" in lam[0] and PKG + "PartyDecisions;->open()V" in lam[0], "lambda$6 保留跨回合检查并回到 open()"
        # 6. 电脑与结算方法体逐字不变（方法头的可见性修饰除外）
        for name, wanted in (("PartyDecisions", ("ai", "aiRepeal", "apply", "readyCount")), ("Law341", ("ai",))):
            old = read(name, base)
            new = read(name)
            checked = 0
            for sig, text in old.items():
                if sig.split("(")[0] in wanted:
                    assert sig in new, f"{name}.{sig} 消失"
                    assert body_without_header(new[sig]) == body_without_header(text), f"{name}.{sig} 方法体被改动"
                    checked += 1
            assert checked >= len(wanted), f"{name} 只核对了 {checked} 个方法"
        # 7. 存档：面板类只有静态字段，不可序列化；所有基线类的 .field 集合不变
        for name in ("Law400", "LawDesk400", "LawView400", "LawLayout400", "LawData400"):
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            for m in re.finditer(r"^\.field ((?:\w+ )*)([\w$]+):", text, re.M):
                assert "static " in m.group(1), f"{name}.{m.group(2)} 不应是实例字段"
            assert "Ljava/io/Serializable;" not in text, f"{name} 不应可序列化"
        for path in sorted(root.glob("LawData400$*.smali")):
            assert "Ljava/io/Serializable;" not in path.read_text(encoding="utf-8"), f"{path.stem} 不应可序列化"
        compared = 0
        for path in sorted(base.glob("*.smali")):
            now = root / path.name
            assert now.exists(), f"基线类 {path.stem} 消失"
            a, b = fields(path.read_text(encoding="utf-8")), fields(now.read_text(encoding="utf-8"))
            assert a == b, f"{path.stem} 的 .field 集合与基线不同（不允许新增或删除存档字段）：删 {dict(a - b)} 增 {dict(b - a)}"
            compared += 1
        for name in ("IndustryRules$Country", "PartyPolitics$State", "Save_Civ_GameData"):
            assert (root / f"{name}.smali").exists()
        print(f".field 集合核对通过：基线 {compared} 个类的字段与基线完全一致")
        check_font(root, repo)
    print("法律与政党面板静态挂钩核对通过")


if __name__ == "__main__":
    main()
