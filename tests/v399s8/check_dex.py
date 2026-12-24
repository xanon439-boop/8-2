#!/usr/bin/env python3
"""v399s8 静态核对：反汇编候选 DEX 与 v399s7 基线 DEX，确认
1. 类集合只多出预期的 3 个新类（SpiritOps400s8、KrSpirit400s8、KrIdeas400s8），没有少类；
2. 所有已有类的 .field 与基线完全相同（含存档类 CivBonus_GameData / Civilization / Save_Civ_GameData / Event_Outcome* / Kr398g$State）；
3. 只有 4 个已有类的 smali 与基线不同：SpiritRules（addBeforeMarket399s、removeName）、Kr398g（spirit）、
   ScenarioContent398j（get）、EventEditorUi$Editor（removeFields）；被改方法与预期一致，其余方法逐字相同
   （允许少掉被换空后无人调用的死方法，会逐个列出）；
4. 钩子：removeName / spirit 只剩一条静态调用；addBeforeMarket399s 出现 3 处 instance-of Event_Outcome_AddNationalSpirit；
   ScenarioContent398j.get 调 KrIdeas400s8.fallback 一次；新类只被预期的类引用；
5. 不改项：SpiritRules.detail、MenuManager.showNationalSpirits/showNationalSpiritDetail、Civilization.removeNationalSpirit 逐字相同；
   旧签名都还在（removeName、spirit、get、addBeforeMarket399s）；
6. 新类不可序列化，没有任何可序列化类引用新类；
7. 候选 DEX 里所有指向 app 类的 invoke 都能解析；data/v399s6k_classes2_method_refs.txt 的 classes2 引用全部可解析。
用法：check_dex.py 候选DEX 基线DEX(v399s7) 工具包目录"""

import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

FIELD = re.compile(r"^\.field [^\n]*$", re.M)
METHOD = re.compile(r"^\.method [^\n]*?([^\s(]+\([^)\n]*\)\S+)$", re.M)
SUPER = re.compile(r"^\.super (L[^;]+;)", re.M)
IMPL = re.compile(r"^\.implements (L[^;]+;)", re.M)
INVOKE = re.compile(r"invoke-\S+ \{[^}]*\}, (L[^;]+;)->([^\s(:]+\([^)\n]*\)\S+)")
REF = re.compile(r"(L[^;]+;)->([^\s(:]+\([^)\n]*\)\S+)")
P = "Lage/of/civilizations2/jakowski/lukasz/"

NEW_CLASSES = {P + n + ";" for n in ("SpiritOps400s8", "KrSpirit400s8", "KrIdeas400s8")}
CHANGED = {
    P + "SpiritRules;": {"addBeforeMarket399s(" + P + "Civilization;" + P + "CivBonus_GameData;)Z",
                         "removeName(" + P + "Civilization;Ljava/lang/String;)V"},
    P + "Kr398g;": {"spirit(ILjava/lang/String;IZ)V"},
    P + "ScenarioContent398j;": {"get()Ljava/lang/String;"},
    P + "EventEditorUi$Editor;": {"removeFields()V"},
}
# 新类允许被哪些类引用。
REFERRERS = {
    "SpiritOps400s8": {"SpiritRules"},
    "KrSpirit400s8": {"Kr398g"},
    "KrIdeas400s8": {"ScenarioContent398j"},
}


def disassemble(dex, out, tools):
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
    subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                    "--jobs", "4", str(dex), "-o", str(out)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def methods(text):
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
    out = []
    for line in method_text.split("\n")[1:-1]:
        s = line.strip()
        if s and not s.startswith((".line", ".registers", "#")):
            out.append(s)
    return out


def main():
    repo = Path(__file__).resolve().parents[2]
    dex, base, tools = (Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), Path(sys.argv[3]))
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s8-") as tmp:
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
            assert old[c]["fields"] == new[c]["fields"], f"{c} 的 .field 与 v399s7 不同"
        print(f"字段核对通过：{len(old)} 个旧类的 .field 全部一致（含存档类与 Kr398g$State）")

        # 3. 变动的类与方法
        diff = {c for c in old if old[c]["text"] != new[c]["text"]}
        assert diff == set(CHANGED), "被改的已有类与预期不符：多 " + "、".join(sorted(diff - set(CHANGED))) + "；少 " + "、".join(sorted(set(CHANGED) - diff))
        for c, expected in CHANGED.items():
            dead = set(old[c]["methods"]) - set(new[c]["methods"])
            assert not (set(new[c]["methods"]) - set(old[c]["methods"])), f"{c} 不应新增方法"
            changed = {s for s in new[c]["methods"] if old[c]["methods"][s] != new[c]["methods"][s]}
            assert changed == expected, f"{c} 被改的方法与预期不符：{sorted(changed)}"
            if dead:
                print(f"  {c[len(P):-1]} 少掉的死方法（换空后无人调用）：" + "、".join(sorted(dead)))
        print("被改方法核对通过：SpiritRules.addBeforeMarket399s/removeName、Kr398g.spirit、ScenarioContent398j.get、"
              "EventEditorUi$Editor.removeFields，其余方法逐字相同")

        # 4. 钩子
        rules = new[P + "SpiritRules;"]["methods"]
        kr = new[P + "Kr398g;"]["methods"]
        for text, call in ((rules["removeName(" + P + "Civilization;Ljava/lang/String;)V"], P + "SpiritOps400s8;->removeName("),
                            (kr["spirit(ILjava/lang/String;IZ)V"], P + "KrSpirit400s8;->apply(")):
            assert text.count(call) == 1 and len(body_lines(text)) == 2, "方法体应只有一条静态调用 " + call
        add = rules["addBeforeMarket399s(" + P + "Civilization;" + P + "CivBonus_GameData;)Z"]
        assert add.count("instance-of v3, v1, " + P + "Event_Outcome_AddNationalSpirit;") == 3, "addBeforeMarket399s 应有 3 处 instance-of"
        content = new[P + "ScenarioContent398j;"]["methods"]["get()Ljava/lang/String;"]
        assert content.count(P + "KrIdeas400s8;->fallback()Ljava/lang/String;") == 1
        for cls, allowed in REFERRERS.items():
            token = P + cls + ";"
            users = {k[len(P):-1] for k, v in new.items() if k != token and token in v["text"]}
            assert users == allowed, f"{cls} 的引用方应是 {sorted(allowed)}，实际 {sorted(users)}"
        print("钩子核对通过：removeName / spirit 各一条静态调用；addBeforeMarket399s 三处 instance-of；get 调 fallback 一次；新类只被预期的类引用")

        # 5. 不改项与旧签名
        for sig in ("showNationalSpirits(I)V", "showNationalSpiritDetail(I)V"):
            assert new[P + "MenuManager;"]["methods"][sig] == old[P + "MenuManager;"]["methods"][sig], sig
        assert (new[P + "Civilization;"]["methods"]["removeNationalSpirit(Ljava/lang/String;)V"]
                == old[P + "Civilization;"]["methods"]["removeNationalSpirit(Ljava/lang/String;)V"])
        detail = "detail(" + P + "CivBonus_GameData;)Ljava/lang/String;"
        assert new[P + "SpiritRules;"]["methods"][detail] == old[P + "SpiritRules;"]["methods"][detail], "SpiritRules.detail 不应改"
        print("不改项核对通过：MenuManager.showNationalSpirits/showNationalSpiritDetail、Civilization.removeNationalSpirit、SpiritRules.detail 逐字相同")

        # 6. 不可序列化
        def chain(desc):
            seen, stack = set(), [desc]
            while stack:
                d = stack.pop()
                if d in seen or d not in new:
                    continue
                seen.add(d)
                stack.extend(new[d]["parents"])
            return seen

        for c in NEW_CLASSES:
            assert "Ljava/io/Serializable;" not in chain(c), f"{c} 不应可序列化"
        for k, v in new.items():
            if "Ljava/io/Serializable;" in chain(k):
                for n in NEW_CLASSES:
                    assert n not in v["text"], f"存档类 {k} 引用了新类 {n}"
        print("序列化核对通过：新类不可序列化，没有任何可序列化类引用新类")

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


if __name__ == "__main__":
    main()
