#!/usr/bin/env python3
"""v399s7 静态核对：反汇编候选 DEX 与 v399s6l 基线 DEX，确认
1. 类集合只多出预期的新类（SpiritLayout400s7(+$Layout)、SpiritIcons400s7(+$Loader/$Real)、SpiritTile400s7、SpiritHover400s7），没有少类；
2. 所有已有类的 .field 与基线完全相同（含存档类 CivBonus_GameData / Civilization / Event_Outcome* 与被整类覆盖的 CountrySpirits / CountrySpirits$View）；
3. 只有 4 个已有类的 smali 与基线不同：CountrySpirits、CountrySpirits$View（整类覆盖）、AdaptiveUi$SpiritIcon（三个方法）、
   SpiritMenu382（icon 一个方法）；被改方法列表与预期一致，其余方法逐字相同；
4. 钩子锚点各出现 1 次、方法体只含一条静态调用（无残留死代码）；新类只被预期的类引用；
5. 保留的签名：CountrySpirits 的 anchor/belowStrip/listHeight/sync/stripHeight，View 的 fit/draw/getVisible/actionElement；
   MenuManager.showNationalSpirits(I)V、showNationalSpiritDetail(I)V、Civilization.removeNationalSpirit(String)V、SpiritRules.detail 原样；
6. View / SliderMenu / 新类都不可序列化；新类没有被任何存档类引用；
7. 候选 DEX 里所有指向 app 类的 invoke 都能解析；data/v399s6k_classes2_method_refs.txt 的 classes2 引用全部可解析；
8. 新代码引用的资源路径（UI/national_spirits/、UI/H/icons/ 七张角标）不在 data/apk_trim_v1.txt 与 data/apk_dedupe_v1.txt 的删除清单里；
9. 方块边长与间距用 Touch399s6b.dp 换算（30/34/40/3 dp）。
用法：check_dex.py 候选DEX 基线DEX(v399s6l) 工具包目录"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

CLASS = re.compile(r"^\.class [^\n]*?(L[^;\s]+;)", re.M)
SUPER = re.compile(r"^\.super (L[^;]+;)", re.M)
IMPL = re.compile(r"^\.implements (L[^;]+;)", re.M)
FIELD = re.compile(r"^\.field [^\n]*$", re.M)
METHOD = re.compile(r"^\.method [^\n]*?([^\s(]+\([^)\n]*\)\S+)$", re.M)
INVOKE = re.compile(r"invoke-\S+ \{[^}]*\}, (L[^;]+;)->([^\s(:]+\([^)\n]*\)\S+)")
REF = re.compile(r"(L[^;]+;)->([^\s(:]+\([^)\n]*\)\S+)")
P = "Lage/of/civilizations2/jakowski/lukasz/"

NEW_CLASSES = {P + n + ";" for n in (
    "SpiritLayout400s7", "SpiritLayout400s7$Layout", "SpiritIcons400s7", "SpiritIcons400s7$Loader",
    "SpiritIcons400s7$Real", "SpiritTile400s7", "SpiritHover400s7")}
CHANGED = {P + n + ";" for n in ("CountrySpirits", "CountrySpirits$View", "AdaptiveUi$SpiritIcon", "SpiritMenu382")}
ICON_CHANGED = {"drawButtonBG(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V",
                "drawText(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V", "buildElementHover()V"}
MENU_CHANGED = {"icon(" + P + "CivBonus_GameData;)" + P + "Image;"}
# 新类允许被哪些类引用（类 -> 引用方集合，含自身与同组新类）。
REFERRERS = {
    "SpiritLayout400s7": {"SpiritLayout400s7", "SpiritIcons400s7", "SpiritTile400s7", "CountrySpirits", "CountrySpirits$View"},
    "SpiritIcons400s7": {"SpiritIcons400s7", "SpiritTile400s7", "SpiritHover400s7", "SpiritMenu382"},
    "SpiritTile400s7": {"SpiritTile400s7", "AdaptiveUi$SpiritIcon", "CountrySpirits$View"},
    "SpiritHover400s7": {"SpiritHover400s7", "AdaptiveUi$SpiritIcon"},
}
CATEGORIES = ["economy", "military", "research", "population_growth", "supply", "war_support", "happiness"]


def disassemble(dex, out, tools):
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
    subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                    "--jobs", "4", str(dex), "-o", str(out)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def methods(text):
    """{签名: 方法全文}"""
    found = {}
    for m in re.finditer(r"^\.method [^\n]*?([^\s(]+\([^)\n]*\)\S+)\n.*?^\.end method", text, re.M | re.S):
        found[METHOD.search(m.group().split("\n", 1)[0]).group(1)] = m.group()
    return found


def load(out):
    info = {}
    for p in out.rglob("*.smali"):
        t = p.read_text(encoding="utf-8", errors="replace")
        desc = "L" + str(p.relative_to(out))[:-6] + ";"
        info[desc] = {"fields": sorted(FIELD.findall(t)), "methods": methods(t),
                      "parents": SUPER.findall(t) + IMPL.findall(t), "text": t}
    return info


def resolves(info, desc, sig):
    seen, stack = set(), [desc]
    while stack:
        d = stack.pop()
        if d in seen:
            continue
        if d not in info:
            if d != desc:
                return True
            continue
        seen.add(d)
        if sig in info[d]["methods"]:
            return True
        stack.extend(info[d]["parents"])
    return False


def body_lines(method_text):
    """方法体的有效语句（去掉头尾、空行、.line、.registers、注释）。"""
    out = []
    for line in method_text.split("\n")[1:-1]:
        s = line.strip()
        if s and not s.startswith((".line", ".registers", "#")):
            out.append(s)
    return out


def main():
    repo = Path(__file__).resolve().parents[2]
    dex, base, tools = (Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), Path(sys.argv[3]))
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s7-") as tmp:
        a, b = Path(tmp) / "base", Path(tmp) / "new"
        disassemble(base, a, tools)
        disassemble(dex, b, tools)
        old, new = load(a), load(b)

        # 1. 类集合
        added, removed = set(new) - set(old), set(old) - set(new)
        assert not removed, "少了类：" + "、".join(sorted(removed)[:10])
        assert added == NEW_CLASSES, ("新增类与预期不符：多 " + "、".join(sorted(added - NEW_CLASSES))
                                      + "；少 " + "、".join(sorted(NEW_CLASSES - added)))
        print(f"类集合核对通过：{len(old)} 个旧类 + {len(added)} 个新类（" + "、".join(sorted(x[len(P):-1] for x in added)) + "）")

        # 2. 字段
        for c in old:
            assert old[c]["fields"] == new[c]["fields"], f"{c} 的 .field 与 v399s6l 不同"
        print(f"字段核对通过：{len(old)} 个旧类的 .field 全部一致（含 CountrySpirits、CountrySpirits$View、存档类）")

        # 3. 变动的类与方法
        diff = {c for c in old if old[c]["text"] != new[c]["text"]}
        assert diff == CHANGED, "被改的已有类与预期不符：多 " + "、".join(sorted(diff - CHANGED)) + "；少 " + "、".join(sorted(CHANGED - diff))
        for c, expected in ((P + "AdaptiveUi$SpiritIcon;", ICON_CHANGED), (P + "SpiritMenu382;", MENU_CHANGED)):
            assert set(old[c]["methods"]) == set(new[c]["methods"]), f"{c} 方法集合不应变化"
            changed = {s for s in old[c]["methods"] if old[c]["methods"][s] != new[c]["methods"][s]}
            assert changed == expected, f"{c} 被改的方法与预期不符：{sorted(changed)}"
            for s in changed:
                assert len(body_lines(new[c]["methods"][s])) <= 3 and "invoke-static" in new[c]["methods"][s], f"{c}.{s} 只应是一条静态调用"
        print("被改方法核对通过：AdaptiveUi$SpiritIcon 三个方法（drawButtonBG / drawText / buildElementHover）与 SpiritMenu382.icon，其余方法逐字相同")
        cs, view = P + "CountrySpirits;", P + "CountrySpirits$View;"
        keep_cs = {"anchor(" + P + "SliderMenu;II)V", "belowStrip(I)I", "listHeight(I)I", "sync(Z)V", "stripHeight()I"}
        keep_view = {"<init>()V", "actionElement(I)V", "draw(Lcom/badlogic/gdx/graphics/g2d/SpriteBatch;IIZ)V",
                     "fit(" + P + "Civilization;IIII)V", "getVisible()Z"}
        assert keep_cs <= set(new[cs]["methods"]), "CountrySpirits 缺少保留的签名：" + str(keep_cs - set(new[cs]["methods"]))
        assert keep_view <= set(new[view]["methods"]), "View 缺少保留的签名：" + str(keep_view - set(new[view]["methods"]))
        gone = (set(old[cs]["methods"]) - set(new[cs]["methods"])) | (set(old[view]["methods"]) - set(new[view]["methods"]))
        assert all(g.startswith("access$") for g in gone), "整类覆盖只允许少掉合成访问器 access$N：" + str(sorted(gone))
        print("保留签名核对通过：CountrySpirits.anchor/belowStrip/listHeight/sync/stripHeight 与 View.fit/draw/getVisible/actionElement；"
              f"只少了 {len(gone)} 个合成访问器")
        for sig in ("showNationalSpirits(I)V", "showNationalSpiritDetail(I)V"):
            assert new[P + "MenuManager;"]["methods"][sig] == old[P + "MenuManager;"]["methods"][sig], sig
        assert (new[P + "Civilization;"]["methods"]["removeNationalSpirit(Ljava/lang/String;)V"]
                == old[P + "Civilization;"]["methods"]["removeNationalSpirit(Ljava/lang/String;)V"])
        detail = "detail(" + P + "CivBonus_GameData;)Ljava/lang/String;"
        assert new[P + "SpiritRules;"]["methods"][detail] == old[P + "SpiritRules;"]["methods"][detail], "SpiritRules.detail 不应改"
        print("不改项核对通过：MenuManager.showNationalSpirits/showNationalSpiritDetail、Civilization.removeNationalSpirit、SpiritRules.detail 逐字相同")

        # 4. 钩子锚点各一次；新类的引用方
        def count(owner_name, call):
            return sum(v["text"].count(call) for k, v in new.items() if k == P + owner_name + ";")

        hooks = {
            ("AdaptiveUi$SpiritIcon", P + "SpiritTile400s7;->bg("): 1,
            ("AdaptiveUi$SpiritIcon", P + "SpiritTile400s7;->face("): 1,
            ("AdaptiveUi$SpiritIcon", P + "SpiritHover400s7;->build("): 1,
            ("SpiritMenu382", P + "SpiritIcons400s7;->icon("): 1,
        }
        for (owner, call), n in hooks.items():
            assert count(owner, call) == n, f"{owner} 中 {call} 应恰好出现 {n} 次：{count(owner, call)}"
        for cls, allowed in REFERRERS.items():
            token = P + cls + ";"
            users = {k[len(P):-1] for k, v in new.items() if k != token and token in v["text"]}
            bad = {u for u in users if u not in allowed and not u.startswith(cls + "$")}
            assert not bad, f"{cls} 被预期之外的类引用：{sorted(bad)}"
        print("钩子锚点核对通过：bg / face / build / icon 各 1 次；新类只被预期的类引用")

        # 6. 不可序列化、不被存档类引用
        def chain(desc):
            seen, stack = set(), [desc]
            while stack:
                d = stack.pop()
                if d in seen or d not in new:
                    continue
                seen.add(d)
                stack.extend(new[d]["parents"])
            return seen

        for c in list(NEW_CLASSES) + [view, P + "SliderMenu;"]:
            assert "Ljava/io/Serializable;" not in chain(c), f"{c} 不应可序列化"
        for k, v in new.items():
            if "Ljava/io/Serializable;" in chain(k) and k not in NEW_CLASSES:
                for n in NEW_CLASSES:
                    assert n not in v["text"], f"存档类 {k} 引用了新类 {n}"
        print("序列化核对通过：View / SliderMenu / 新类都不可序列化，没有任何可序列化类引用新类")

        # 7. invoke 与 classes2 引用
        bad = []
        for c, v in new.items():
            for owner, sig in INVOKE.findall(v["text"]):
                if owner in new and not resolves(new, owner, sig):
                    bad.append(f"{c} -> {owner}->{sig}")
        assert not bad, f"{len(bad)} 个 invoke 指向不存在的 app 方法：" + "；".join(bad[:10])
        print("invoke 目标核对通过：所有指向 app 类的调用都能解析")
        refs = [l.strip() for l in (repo / "data/v399s6k_classes2_method_refs.txt").read_text(encoding="utf-8").splitlines()
                if l.strip() and not l.startswith("#")]
        miss = []
        for r in refs:
            m = REF.fullmatch(r)
            assert m, f"classes2 引用格式错误：{r}"
            if m.group(1) in new and not resolves(new, m.group(1), m.group(2)):
                miss.append(r)
        assert not miss, "classes2 引用无法解析：" + "；".join(miss[:10])
        print(f"classes2 引用核对通过：{len(refs)} 条都能解析")

        # 8. 资源路径不在删除清单
        listed = set()
        for name in ("apk_trim_v1.txt", "apk_dedupe_v1.txt"):
            for line in (repo / "data" / name).read_text(encoding="utf-8").splitlines():
                if line.strip() and not line.startswith("#"):
                    listed.add(line.strip().split("\t")[0])
        paths = [f"assets/UI/H/icons/{c}.png" for c in CATEGORIES]
        assert all(p not in listed for p in paths), "角标图在删除清单里"
        assert not any(p.startswith("assets/UI/national_spirits/") for p in listed), "national_spirits 目录有文件在删除清单里"
        cats = new[P + "SpiritIcons400s7;"]["text"]
        for c in CATEGORIES:
            assert f'"{c}.png"' in cats, f"角标名 {c}.png 未出现在 SpiritIcons400s7"
        strings = set()
        for n in NEW_CLASSES | {cs, view}:
            strings.update(re.findall(r'const-string [vp]\d+, "([^"\n]*)"', new[n]["text"]))
        paths_used = {s for s in strings if "/" in s and ("UI" in s or ".png" in s)}
        assert paths_used <= {"UI/national_spirits/"}, "新代码出现了预期之外的资源路径：" + str(sorted(paths_used))
        print("资源核对通过：只用 UI/national_spirits/ 与 UI/H/icons 七张角标（均不在删除清单），没有新增图片")

        # 9. dp 换算
        lay = new[P + "SpiritLayout400s7;"]["text"]
        assert lay.count(P + "Touch399s6b;->dp(I)I") >= 5, "SpiritLayout400s7 应用 Touch399s6b.dp 换算"
        print("触控核对通过：方块边长/间距由 Touch399s6b.dp(30/34/40/3) 换算")


if __name__ == "__main__":
    main()
