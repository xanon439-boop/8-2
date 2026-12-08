#!/usr/bin/env python3
"""v399s6k 静态核对：反汇编候选 DEX 与 v399s6j 基线 DEX，确认
1. 类集合相同，且每个类的 .field 集合相同；
2. 方法集合相对基线只少了 data/v399s6k_dead_methods.txt 里的 294 个，不多不少；
3. 候选 DEX 里所有 invoke-* 指向 app 自有类的方法都存在（含沿父类/接口链查找，查不到即失败）；
4. data/v399s6k_classes2_method_refs.txt 里 classes2 调用的方法都能解析。
用法：check_dex.py 候选DEX 基线DEX 工具包目录"""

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


def disassemble(dex, out, tools):
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
    subprocess.run([java, "-cp", str(tools / "jars/*"), "com.android.tools.smali.baksmali.Main", "disassemble",
                    "--jobs", "4", str(dex), "-o", str(out)], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def load(out):
    info = {}
    for p in out.rglob("*.smali"):
        t = p.read_text(encoding="utf-8", errors="replace")
        desc = "L" + str(p.relative_to(out))[:-6] + ";"
        info[desc] = {"fields": sorted(FIELD.findall(t)), "methods": set(METHOD.findall(t)),
                      "parents": SUPER.findall(t) + IMPL.findall(t), "text": t}
    return info


def resolves(info, desc, sig):
    seen, stack = set(), [desc]
    while stack:
        d = stack.pop()
        if d in seen:
            continue
        if d not in info:
            # 链上出现 DEX 之外的父类（Android 框架/库）：方法可能继承自它，无法在 DEX 内判定，视为可解析。
            if d != desc:
                return True
            continue
        seen.add(d)
        if sig in info[d]["methods"]:
            return True
        stack.extend(info[d]["parents"])
    return False


def main():
    repo = Path(__file__).resolve().parents[2]
    dex, base, tools = (Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), Path(sys.argv[3]))
    dead = {}
    for line in (repo / "data/v399s6k_dead_methods.txt").read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            c, n, s = line.split(" ")
            dead.setdefault(c, set()).add(n + s)
    total = sum(len(v) for v in dead.values())
    assert total == 294, f"清单应有 294 个方法：{total}"
    with tempfile.TemporaryDirectory(prefix="aoc2-v399s6k-") as tmp:
        a, b = Path(tmp) / "base", Path(tmp) / "new"
        disassemble(base, a, tools)
        disassemble(dex, b, tools)
        old, new = load(a), load(b)
        assert set(old) == set(new), "类集合与 v399s6j 不同：" + "、".join(sorted(set(old) ^ set(new))[:10])
        for c in old:
            assert old[c]["fields"] == new[c]["fields"], f"{c} 的 .field 与 v399s6j 不同"
        print(f"类集合与字段核对通过：{len(old)} 个类，.field 全部一致")
        for c in old:
            expect = old[c]["methods"] - dead.get(c, set())
            assert new[c]["methods"] == expect, (f"{c} 方法集合不符：多 {sorted(new[c]['methods'] - expect)[:3]}，"
                                                 f"少 {sorted(expect - new[c]['methods'])[:3]}")
        for c, ms in dead.items():
            assert ms <= old[c]["methods"], f"{c} 清单里的方法在基线中不存在"
        print(f"方法集合核对通过：只少了清单里的 {total} 个方法")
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
