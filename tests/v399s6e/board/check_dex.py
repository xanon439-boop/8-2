#!/usr/bin/env python3
"""v400 看板（政治、建设、海军）静态挂钩核对：反汇编候选 DEX 与基线 DEX（release/v399s6a/classes.dex），
入口方法另与上一个发行版 release/v399s6d 比较，确认五个整屏面板的输入守卫顺序、绘制与清理、三个入口改道、放宽可见性的方法体不变、存档字段不变、看板类不可序列化，并核对字库。"""

import os
import re
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

PKG = "Lage/of/civilizations2/jakowski/lukasz/"
BOARD = PKG + "Board400;->"
ARMY = PKG + "ArmyDesk400;->"
LAW = PKG + "LawDesk400;->"
DIP = PKG + "DipDesk400;->"
TRADE = PKG + "TradeDesk400;->"
CLASSES = ("Board400", "BoardData400", "BoardLayout400")
# 与 scripts/v399s6e_board.py 的 EXTERNAL 逐项一致（那边带 .smali 后缀）。
EXTERNAL = ("ConstructionOverview", "IndustryRules", "Naval338", "FocusClock391", "FocusTrees", "EconomyRules",
            "ManpowerSupport", "Advisors", "Top397w", "PartyPolitics", "PoliticalPower", "Law341")


def methods(text):
    pattern = r"^\.method (?:[^\s(]+ )*([\w$<>]+\([^\n]*)\n.*?^\.end method"
    return {m.group(1): m.group(0) for m in re.finditer(pattern, text, re.M | re.S)}


def decode(text):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), text)


def cjk(c):
    o = ord(c)
    return 0x2000 <= o <= 0x2BFF or 0x3000 <= o <= 0x9FFF or 0xFF00 <= o <= 0xFFEF or c == "·"


def fields(text):
    return Counter(re.sub(r"^\.field (?:(?:private|public|protected) )?", ".field ", m.group(0).strip())
                   for m in re.finditer(r"^\.field [^\n]*", text, re.M))


def body_without_header(text):
    return text.split("\n", 1)[1]


def check_font(root, repo):
    lang = (root / "LanguageManager.smali").read_text(encoding="utf-8")
    found = re.findall(r'const-string v0, "(\\u4eba\\u529b\\u5de5\\u5382[^"]*)"', lang)
    assert len(found) == 1, "找不到字库字符串"
    have = set(decode(found[0]))
    need = {}
    for source in sorted((repo / "src/v399s6d-board").glob("*.java")):
        for literal in re.findall(r'"(?:[^"\\\n]|\\.)*"', source.read_text(encoding="utf-8")):
            for c in literal:
                if cjk(c):
                    need.setdefault(c, source.name)
    script = (repo / "scripts/v399s6e_board.py").read_text(encoding="utf-8")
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


def main():
    if not __debug__:
        raise SystemExit("静态核对需要启用 Python 断言")
    dex = Path(sys.argv[1]).resolve()
    jars = Path(sys.argv[2]) / "jars"
    repo = Path(__file__).resolve().parents[3]
    base_dex = repo / "release/v399s6a/classes.dex"
    # 入口方法与放宽可见性的方法和上一个发行版（v399s6d）比：只允许多出入口钩子或修饰符变化。
    prev_dex = repo / "release/v399s6d/classes.dex"
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else "java"
    with tempfile.TemporaryDirectory(prefix="aoc2-v400-board-check-") as work:
        out = {}
        for tag, path in (("new", dex), ("base", base_dex), ("prev", prev_dex)):
            target = Path(work) / tag
            subprocess.run([java, "-cp", str(jars / "*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                            "--jobs", "4", str(path), "-o", str(target)], check=True, stdout=subprocess.DEVNULL)
            out[tag] = target / "age/of/civilizations2/jakowski/lukasz"
        root, base, prev = out["new"], out["base"], out["prev"]

        def read(name, where=None):
            return methods(((where or root) / f"{name}.smali").read_text(encoding="utf-8"))

        def has(name, signature, needle, count=1):
            body = read(name)[signature]
            assert body.count(needle) == count, f"{name}.{signature} 应含 {count} 处 {needle}，实际 {body.count(needle)}"
            return body

        def head_hook(name, signature, call):
            body = has(name, signature, BOARD + call)
            lines = [l.strip() for l in body.splitlines() if l.strip() and not l.strip().startswith((".param", ".end param", ".annotation", ".line"))]
            registers = next(i for i, l in enumerate(lines) if l.startswith(".registers"))
            assert BOARD + call in lines[registers + 1], f"{name}.{signature} 入口钩子必须紧跟 .registers"
            label = lines[registers + 3].split(", ")[-1] if len(lines) > registers + 5 else ""
            assert lines[registers + 2] == "move-result v0" and lines[registers + 3].startswith("if-eqz v0, :") \
                and lines[registers + 4] == "return-void" and lines[registers + 5] == label, f"{name}.{signature} 入口钩子形态不对"
            return body

        game = read("AoCGame")
        # 1. 输入守卫：贸易 → 外交 → 法律 → 军队 → 看板，每个入口各一处，且都在 Dept397y 之前，逐项核对调用指令、寄存器和收手块
        input_hooks = (
            ("touchDown(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {BOARD}down(IIII)Z"),
            ("touchDragged(III)Z", f"invoke-static {{p1, p2, p3}}, {BOARD}move(III)Z"),
            ("touchUp(IIII)Z", f"invoke-static {{p1, p2, p3, p4}}, {BOARD}up(IIII)Z"),
            ("touchCancelled(IIII)Z", f"invoke-static {{p3}}, {BOARD}cancel(I)Z"),
            ("scrolled(FF)Z", f"invoke-static {{p2}}, {BOARD}scrolled(F)Z"),
            ("keyDown(I)Z", f"invoke-static {{p1}}, {BOARD}keyDown(I)Z"),
            ("keyUp(I)Z", f"invoke-static/range {{p1 .. p1}}, {BOARD}keyUp(I)Z"),
            ("keyTyped(C)Z", f"invoke-static {{}}, {BOARD}modal()Z"),
            ("mouseMoved(II)Z", f"invoke-static {{}}, {BOARD}modal()Z"),
        )
        clear_move = PKG + "AoCGame;->clearTradeMapMove400()V"
        for signature, call in input_hooks:
            body = game[signature]
            assert body.count(BOARD) == 1, f"AoCGame.{signature} 看板守卫应恰好一处"
            assert body.index(TRADE) < body.index(DIP) < body.index(LAW) < body.index(ARMY) < body.index(BOARD), \
                f"AoCGame.{signature} 守卫顺序必须是 贸易、外交、法律、军队、看板"
            if PKG + "Dept397y;->" in body:
                assert body.index(BOARD) < body.index(PKG + "Dept397y;->"), f"AoCGame.{signature} 看板守卫必须在 Dept397y 之前"
            assert re.search(
                r"    " + re.escape(call)
                + r"\n\s*move-result v0"
                + r"\n\s*if-eqz v0, :\w+"
                + r"\n\s*invoke-direct/range \{p0 \.\. p0\}, " + re.escape(clear_move)
                + r"\n\s*return v0\b",
                body,
            ), f"AoCGame.{signature} 看板输入钩子指令或收手块形态不对"
        draws = [b for s, b in game.items() if BOARD + "draw(" in b]
        assert len(draws) == 1 and draws[0].count(BOARD + "draw(") == 1, "看板 draw 只能挂一处"
        assert draws[0].index(ARMY + "draw(") < draws[0].index(BOARD + "draw("), "看板在军队面板之后绘制"
        draw_call = f"invoke-static {{v6}}, {BOARD}draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;)V"
        assert draw_call in draws[0], f"看板 draw 钩子形态不对：{draw_call}"
        for call, where in (("cancelInteraction()V", "pause"), ("dispose()V", "dispose")):
            hit = [s for s, b in game.items() if BOARD + call in b]
            assert len(hit) == 1 and hit[0].startswith(where), f"AoCGame 里 {call} 应只挂在 {where}"
            assert game[hit[0]].count(BOARD + call) == 1
            assert game[hit[0]].index(ARMY + call) < game[hit[0]].index(BOARD + call), f"{call} 先军队后看板"
        pan = [b for s, b in game.items() if BOARD + "modal()Z" in b and s.startswith("render(")]
        assert len(pan) == 1 and pan[0].count(BOARD + "modal()Z") == 1, "地图平移处应有一处看板 modal 判断"
        assert pan[0].index(ARMY + "modal()Z") < pan[0].index(BOARD + "modal()Z")
        assert re.search(re.escape(BOARD + "modal()Z") + r"\n\n    move-result v0\n\n    if-nez v0, :", pan[0]), "地图平移的跳转形态"
        # 2. HUD 放行与取消手势
        route = has("HudInput399s", "route(IIII)Z", BOARD + "modal()Z")
        assert route.index(ARMY + "modal()Z") < route.index(BOARD + "modal()Z"), "route 放行先军队后看板"
        assert re.search(
            r"    invoke-static \{\}, " + re.escape(BOARD + "modal()Z")
            + r"\n\s*move-result v0"
            + r"\n\s*if-eqz v0, :\w+"
            + r"\n\s*invoke-static \{p3\}, " + re.escape(PKG + "HudInput399s;->cancelPointer399s6a(I)V")
            + r"\n\s*const/4 v0, 0x0"
            + r"\n\s*return v0\b",
            route,
        ), "HudInput399s.route 看板放行块形态不对"
        has("HudInput399s", "cancel()V", BOARD + "cancelInteraction()V")
        has("Gesture379a", "systemCancel()V", BOARD + "cancelInteraction()V")
        # 3. 互斥：其余四个整屏面板打开前先关看板，看板打开前关其余四个
        show = [b for s, b in read("TradeDesk400").items() if s.startswith("show(")]
        assert len(show) == 1 and show[0].count(BOARD + "exclusive()V") == 1, "TradeDesk400.show 必须先关看板"
        assert show[0].index(ARMY + "exclusive()V") < show[0].index(BOARD + "exclusive()V")
        for name in ("DipDesk400", "LawDesk400", "ArmyDesk400"):
            shows = [b for s, b in read(name).items() if s.startswith("show(")]
            assert len(shows) == 1 and shows[0].count(BOARD + "exclusive()V") == 1, f"{name}.show 必须先关看板"
        bshow = read("Board400")["show(I)Z"]
        for desk in (DIP, LAW, ARMY):
            assert bshow.count(desk + "exclusive()V") == 1, f"Board400.show 必须先关 {desk}"
        assert bshow.count(TRADE + "close()V") == 1, "Board400.show 必须先关贸易面板"
        # 4. 入口改道：三个入口各一处，都落回旧逻辑；全局只出现这三处
        head_hook("DomesticDesk", "open()V", "openPolitics()Z")
        head_hook("Top397w", "buildTab()V", "openIndustry()Z")
        head_hook("Naval338", "open()V", "openNavy()Z")
        counts = Counter()
        for path in sorted(root.glob("*.smali")):
            if path.name.startswith(CLASSES):
                continue
            text = path.read_text(encoding="utf-8")
            for call in ("openPolitics()Z", "openIndustry()Z", "openNavy()Z"):
                counts[call] += text.count(BOARD + call)
        assert dict(counts) == {"openPolitics()Z": 1, "openIndustry()Z": 1, "openNavy()Z": 1}, f"入口调用次数不符：{dict(counts)}"
        # 入口方法去掉钩子后与基线逐字一致
        hook = re.compile(r"\n    invoke-static \{\}, " + re.escape(BOARD) + r"open\w+\(\)Z\n\n    move-result v0\n\n"
                          r"    if-eqz v0, (:\w+)\n\n    return-void\n\n    \1\n")

        def norm(text):
            # 重新汇编后标签按偏移重新编号、调试行号也会变：只比较指令序列和标签种类。
            text = re.sub(r"^    \.line \d+\n", "", text, flags=re.M)
            return re.sub(r":(\w+?)_[0-9a-f]+\b", r":\1", text)
        for name, sig in (("DomesticDesk", "open()V"), ("Top397w", "buildTab()V"), ("Naval338", "open()V")):
            new, n = hook.subn("\n", re.sub(r"^    \.line \d+\n", "", read(name)[sig], flags=re.M), count=1)
            assert n == 1, f"{name}.{sig} 找不到入口钩子"
            assert norm(new) == norm(read(name, prev)[sig]), f"{name}.{sig} 除入口钩子外被改动"
        # 看板的按钮只调原窗口，不调三个入口（避免绕回看板）
        board_files = sorted(set(root.glob("Board*.smali")) | set(root.glob("Board*$*.smali")))
        assert board_files, "找不到看板 smali 文件"
        for path in board_files:
            text = path.read_text(encoding="utf-8")
            for entry in ("DomesticDesk;->open()V", "Top397w;->buildTab()V", "Naval338;->open()V"):
                assert PKG + entry not in text, f"{path.stem} 不应调用入口 {entry}"
        # Board400.openNavy 在调用 enter 之前先检查 FleetDesk.ready()
        open_navy = read("Board400")["openNavy()Z"]
        ready_call = PKG + "FleetDesk;->ready()Z"
        enter_call = BOARD + "enter(I)Z"
        assert ready_call in open_navy and enter_call in open_navy, "Board400.openNavy 必须调用 FleetDesk.ready 与 enter"
        assert open_navy.index(ready_call) < open_navy.index(enter_call), "Board400.openNavy 必须在 enter 之前调用 FleetDesk.ready"
        # 5. 放宽可见性的方法只改修饰符，方法体不变
        for name, sigs in (("DomesticDesk", ("openChild(Lage/of/civilizations2/jakowski/lukasz/Game;IILjava/lang/Runnable;)V",)),
                           ("Naval338", ("fleet(ILage/of/civilizations2/jakowski/lukasz/NavalRules$SavedState;Lage/of/civilizations2/jakowski/lukasz/Naval338$Item;)V",
                                         "line(Lage/of/civilizations2/jakowski/lukasz/Naval338$Item;)Ljava/lang/String;"))):
            old, new = read(name, prev), read(name)
            for sig in sigs:
                assert sig in old and sig in new, f"{name}.{sig} 消失"
                old_hdr = old[sig].splitlines()[0]
                new_hdr = new[sig].splitlines()[0]
                assert ".method private" in old_hdr and ".method private" not in new_hdr
                assert " static " in new_hdr, f"{name}.{sig} 应保持 static"
                assert old_hdr.replace(" private ", " ", 1) == new_hdr, f"{name}.{sig} 方法头改动超出预期：{old_hdr} -> {new_hdr}"
                assert body_without_header(new[sig]) == body_without_header(old[sig]), f"{name}.{sig} 方法体被改动"
        # 6. 存档：看板类只有静态字段（版式与数据的内部类除外，它们不进存档），全部不可序列化；基线类 .field 集合不变
        for name in CLASSES:
            text = (root / f"{name}.smali").read_text(encoding="utf-8")
            for m in re.finditer(r"^\.field ((?:\w+ )*)([\w$]+):", text, re.M):
                assert "static " in m.group(1), f"{name}.{m.group(2)} 不应是实例字段"
        for path in sorted(root.glob("Board*.smali")):
            assert "Ljava/io/Serializable;" not in path.read_text(encoding="utf-8"), f"{path.stem} 不应可序列化"
        compared = 0
        for path in sorted(base.glob("*.smali")):
            now = root / path.name
            assert now.exists(), f"基线类 {path.stem} 消失"
            a, b = fields(path.read_text(encoding="utf-8")), fields(now.read_text(encoding="utf-8"))
            assert a == b, f"{path.stem} 的 .field 集合与基线不同：删 {dict(a - b)} 增 {dict(b - a)}"
            compared += 1
        print(f".field 集合核对通过：基线 {compared} 个类的字段与基线完全一致")
        check_font(root, repo)
    print("看板静态挂钩核对通过")


if __name__ == "__main__":
    main()
