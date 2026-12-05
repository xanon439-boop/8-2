#!/usr/bin/env python3
"""v400 军队调拨面板静态挂钩核对：反汇编候选 DEX 与基线 DEX（release/v399s6a/classes.dex），
确认输入守卫顺序、绘制与清理、四个入口改道、旧调拨规则与电脑规则方法体不变、存档字段不变、面板类不可序列化，并核对字库。"""

import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
ARMY = PKG + "ArmyDesk400;->"
LAW = PKG + "LawDesk400;->"
DIP = PKG + "DipDesk400;->"
TRADE = PKG + "TradeDesk400;->"

# 字库需要核对的外部类（面板里直接显示它们的文字）
# 与 scripts/v399s6c_army.py 的 EXTERNAL 逐项一致（那边带 .smali 后缀）；check_font 之后另有一条断言守住这一点。
EXTERNAL = ("Command375", "ArmyLimit389", "Generals", "Army382", "Army378Ops", "ArmyGroups", "Unassigned391")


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
    for source in sorted((repo / "src/v399s6c-army").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, source.name)
    script = (repo / "scripts/v399s6c_army.py").read_text(encoding="utf-8")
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
    with tempfile.TemporaryDirectory(prefix="aoc2-v400-army-check-") as work:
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

        def head_hook(name, signature, call):
            """入口钩子必须紧跟 .registers，形态是 invoke → move-result → if-eqz → return-void 或回落旧逻辑。"""
            body = has(name, signature, ARMY + call)
            lines = [l.strip() for l in body.splitlines() if l.strip() and not l.strip().startswith((".param", ".end param", ".annotation", ".line"))]
            registers = next(i for i, l in enumerate(lines) if l.startswith(".registers"))
            assert ARMY + call in lines[registers + 1], f"{name}.{signature} 入口钩子必须紧跟 .registers"
            return body

        game = read("AoCGame")
        # 1. 输入守卫：贸易 → 外交 → 法律 → 军队，每个入口各一处，且都在 Dept397y 之前
        for signature in ("touchDown(IIII)Z", "touchDragged(III)Z", "touchUp(IIII)Z", "touchCancelled(IIII)Z", "scrolled(FF)Z",
                          "keyDown(I)Z", "keyUp(I)Z", "keyTyped(C)Z", "mouseMoved(II)Z"):
            body = game[signature]
            assert body.count(ARMY) == 1, f"AoCGame.{signature} 军队面板守卫应恰好一处"
            assert body.index(TRADE) < body.index(DIP) < body.index(LAW) < body.index(ARMY), \
                f"AoCGame.{signature} 守卫顺序必须是 贸易、外交、法律、军队"
            if PKG + "Dept397y;->" in body:
                assert body.index(ARMY) < body.index(PKG + "Dept397y;->"), f"AoCGame.{signature} 军队守卫必须在 Dept397y 之前"
        draws = [b for s, b in game.items() if ARMY + "draw(" in b]
        assert len(draws) == 1, "军队面板 draw 只能挂一处"
        d = draws[0]
        assert d.index(TRADE + "draw(") < d.index(DIP + "draw(") < d.index(LAW + "draw(") < d.index(ARMY + "draw("), \
            "绘制顺序必须是 贸易、外交、法律、军队"
        for call in ("cancelInteraction()V", "dispose()V"):
            hit = [s for s, b in game.items() if ARMY + call in b]
            assert len(hit) == 1, f"AoCGame 里 {call} 应只挂一处"
            assert game[hit[0]].count(ARMY + call) == 1
            assert game[hit[0]].index(LAW + call) < game[hit[0]].index(ARMY + call), f"{call} 先法律后军队"
        assert "pause" in [s for s, b in game.items() if ARMY + "cancelInteraction()V" in b][0], "暂停时清理交互"
        assert "dispose" in [s for s, b in game.items() if ARMY + "dispose()V" in b][0], "销毁时释放面板"
        pan = [b for s, b in game.items() if ARMY + "modal()Z" in b and LAW + "modal()Z" in b and s.startswith("render(")]
        assert pan, "地图平移处缺少军队面板的 modal 判断"
        assert pan[0].count(ARMY + "modal()Z") == 1, "地图平移的军队 modal 判断应只有一处"
        assert pan[0].index(LAW + "modal()Z") < pan[0].index(ARMY + "modal()Z"), "平移 modal 判断先法律后军队"
        assert re.search(re.escape(ARMY + "modal()Z") + r"\n\n    move-result v0\n\n    if-nez v0, :", pan[0]), "地图平移的跳转形态"
        # 2. 地图手势与 HUD 拦截
        route = has("HudInput399s", "route(IIII)Z", ARMY + "modal()Z")
        assert route.index(TRADE + "modal()Z") < route.index(DIP + "modal()Z") < route.index(LAW + "modal()Z") < route.index(ARMY + "modal()Z"), \
            "route 放行顺序 贸易、外交、法律、军队"
        has("HudInput399s", "cancel()V", ARMY + "cancelInteraction()V")
        has("Gesture379a", "systemCancel()V", ARMY + "cancelInteraction()V")
        # 3. 互斥：贸易、外交、法律面板打开前先关军队面板
        show = [b for s, b in read("TradeDesk400").items() if s.startswith("show(")]
        assert len(show) == 1 and show[0].count(ARMY + "exclusive()V") == 1, "TradeDesk400.show 必须先关军队面板"
        assert show[0].index(LAW + "exclusive()V") < show[0].index(ARMY + "exclusive()V"), "先法律后军队"
        for name in ("DipDesk400", "LawDesk400"):
            shows = [b for s, b in read(name).items() if s.startswith("show(")]
            assert len(shows) == 1 and shows[0].count(ARMY + "exclusive()V") == 1, f"{name}.show 必须先关军队面板"
        # 4. 入口改道：四个入口各一处，都落回旧逻辑
        head_hook("Unassigned391$1", "run()V", "openPool()Z")
        body = has("FormationDockUi", "createFromDock()V", ARMY + "openCreate()Z")
        toast = "\\u5148\\u5728\\u5730\\u56fe\\u4e0a\\u70b9\\u9009\\u6216\\u6846\\u9009\\u8981\\u7f16\\u7ec4\\u7684\\u5e08"
        assert toast in body and body.index(ARMY + "openCreate()Z") < body.index(toast), "createFromDock 必须在“先在地图上点选”提示之前尝试打开面板"
        more = read("ArmyDesk")["more()V"]
        assert more.count(ARMY + "menuLabel()Ljava/lang/String;") == 1 and more.count(ARMY + "desk()Ljava/lang/Runnable;") == 1, \
            "命令台“集团军与将领”菜单应恰好新增一行调拨面板入口"
        detail = read("Army378Detail")
        draw_hits = [b for s, b in detail.items() if ARMY + "detailLabel()Ljava/lang/String;" in b]
        assert len(draw_hits) == 1 and draw_hits[0].count(ARMY + "detailLabel()") == 1, "详情卡应恰好新增一个调拨面板按钮"
        # 详情卡按钮数仍不超过三个：按钮数由 detailButtons(picked, 内宽, 间距) 决定，没有框选时每格不小于 48 dp 且放得下文字才加调拨面板按钮。
        # 这里的几何（Army378Detail 的静态像素状态依赖整套 GL 字库）无法离线实测，由 ArmyUiProbe 对同一公式逐屏核对，这里只核对字节码结构。
        draw = [b for s, b in detail.items() if s.startswith("draw(")]
        assert len(draw) == 1, "Army378Detail.draw 只应有一个"
        assert draw[0].count(ARMY + "detailButtons(III)I") == 1, "详情卡按钮数应由 detailButtons 决定且只调一次"
        assert "invoke-static/range {v1 .. v3}, " + ARMY + "detailButtons(III)I" in draw[0], "detailButtons 的参数应为 picked、内宽、间距"
        assert "add-int/lit8 v7, v7, 0x1" not in draw[0], "不能再把按钮数加一（会变成四个按钮）"
        assert draw[0].count("sget-boolean v12, " + ARMY + "detailPanel:Z") == 1 and "if-lez v0, :cond_" in draw[0], \
            "调拨面板按钮只在 detailPanel 为真时画，编入已选只在 picked > 0 时画"
        at = [b for s, b in detail.items() if s.startswith("buttonAt(")]
        assert len(at) == 1 and at[0].count(ARMY + "detailPanel:Z") == 1, "buttonAt 应按 detailPanel 把中间一格映射为调拨面板"
        up_hits = [s for s, b in detail.items() if ARMY + "openFromDetail()V" in b]
        assert up_hits == ["up(II)V"], f"详情卡按钮回调只应在 up(II)V：{up_hits}"
        other = sum(text.count(ARMY + "openFromDetail()V") for text in (b for s, b in detail.items()))
        assert other == 1
        # 全局：每个入口调用在全部类里各自只出现预期次数
        expected = {"openPool()Z": 1, "openCreate()Z": 1, "openFromDetail()V": 1, "menuLabel()Ljava/lang/String;": 1,
                    "desk()Ljava/lang/Runnable;": 1, "detailLabel()Ljava/lang/String;": 1, "detailButtons(III)I": 1}
        counts = Counter()
        for path in sorted(root.glob("*.smali")):
            if path.name.startswith(("ArmyDesk400", "ArmyView400", "ArmyLayout400", "ArmyData400", "Army400")):
                continue
            text = path.read_text(encoding="utf-8")
            for call in expected:
                counts[call] += text.count(ARMY + call)
        assert dict(counts) == expected, f"入口调用次数不符：{dict(counts)}"
        # 5. 旧调拨规则、集团军规则、编制规则与电脑方法体逐字不变
        verbatim = (("Army378Ops", ("commit(Lage/of/civilizations2/jakowski/lukasz/Army378Ops$Selection;J)I",)),
                    ("ArmyGroups", ("remove(Lage/of/civilizations2/jakowski/lukasz/DivisionModel$State;J)Z",)),
                    ("Create379a", ("empty(Lage/of/civilizations2/jakowski/lukasz/DivisionModel$State;)J",)),
                    ("ArmySlots", ("appoint(ILage/of/civilizations2/jakowski/lukasz/DivisionModel$State;JLjava/lang/String;)Z",)),
                    ("Unassigned391", ("roster(I)Ljava/util/Set;",)))
        for name, signatures in verbatim:
            old, new = read(name, base), read(name)
            for sig in signatures:
                assert sig in old and sig in new, f"{name}.{sig} 消失"
                assert new[sig] == old[sig], f"{name}.{sig} 被改动"
        # ArmyGroups.locked 只放宽可见性，方法体不变
        old, new = read("ArmyGroups", base), read("ArmyGroups")
        sig = "locked(Lage/of/civilizations2/jakowski/lukasz/DivisionModel$State;J)Z"
        assert body_without_header(new[sig]) == body_without_header(old[sig]), "ArmyGroups.locked 方法体被改动"
        # ArmyLimit389、DivisionAi、FrontlineAi、AI_* 整个类的方法集合与方法体不变
        checked = 0
        names = ["ArmyLimit389", "DivisionAi", "FrontlineAi"] + sorted(p.stem for p in base.glob("AI_*.smali"))
        for name in names:
            if not (base / f"{name}.smali").exists():
                continue
            old, new = read(name, base), read(name)
            assert old.keys() == new.keys(), f"{name} 的方法集合变了"
            for sig, text in old.items():
                assert new[sig] == text, f"{name}.{sig} 被改动"
                checked += 1
        assert checked > 50, f"只核对了 {checked} 个方法"
        # 6. 存档：面板类只有静态字段，不可序列化；所有基线类的 .field 集合不变
        for name in ("Army400", "ArmyDesk400", "ArmyView400", "ArmyLayout400", "ArmyData400"):
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            for m in re.finditer(r"^\.field ((?:\w+ )*)([\w$]+):", text, re.M):
                assert "static " in m.group(1), f"{name}.{m.group(2)} 不应是实例字段"
            assert "Ljava/io/Serializable;" not in text, f"{name} 不应可序列化"
        for pattern in ("ArmyData400$*.smali", "ArmyDesk400$*.smali", "ArmyView400$*.smali", "ArmyLayout400$*.smali"):
            for path in sorted(root.glob(pattern)):
                assert "Ljava/io/Serializable;" not in path.read_text(encoding="utf-8"), f"{path.stem} 不应可序列化"
        compared = 0
        for path in sorted(base.glob("*.smali")):
            now = root / path.name
            assert now.exists(), f"基线类 {path.stem} 消失"
            a, b = fields(path.read_text(encoding="utf-8")), fields(now.read_text(encoding="utf-8"))
            assert a == b, f"{path.stem} 的 .field 集合与基线不同（不允许新增或删除存档字段）：删 {dict(a - b)} 增 {dict(b - a)}"
            compared += 1
        for name in ("DivisionModel$State", "DivisionModel$Division", "BattlePlans$Plan", "Command375$State", "Command375$Group", "Save_Civ_GameData"):
            assert (root / f"{name}.smali").exists()
        print(f".field 集合核对通过：基线 {compared} 个类的字段与基线完全一致")
        check_font(root, repo)
    print("军队调拨面板静态挂钩核对通过")


if __name__ == "__main__":
    main()
